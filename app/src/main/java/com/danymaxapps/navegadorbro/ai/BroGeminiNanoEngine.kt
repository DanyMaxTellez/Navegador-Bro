package com.danymaxapps.navegadorbro.ai

import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext

/**
 * On-device Gemini Nano engine via Android AICore (ML Kit GenAI Prompt API).
 * Adapted from Launcher Bro's BroGeminiNanoEngine with strict releaseClient() cleanup
 * so zero NPU/RAM/battery is consumed when leaving Bro AI.
 */
object BroGeminiNanoEngine {
    enum class NanoStatus { CHECKING, AVAILABLE, DOWNLOADABLE, DOWNLOADING, UNAVAILABLE }

    @Volatile private var cachedClient: GenerativeModel? = null
    @Volatile private var activeJob: Job? = null
    @Volatile var lastError: String? = null
        private set
    private val lock = Any()

    private fun getOrCreateClient(): GenerativeModel = synchronized(lock) {
        cachedClient ?: Generation.getClient().also { cachedClient = it }
    }

    fun releaseClient() {
        synchronized(lock) {
            try { activeJob?.cancel(CancellationException("Bro AI closed")) } catch (_: Throwable) {}
            activeJob = null
            try { cachedClient?.close() } catch (_: Throwable) {}
            cachedClient = null
        }
    }

    suspend fun checkAvailability(): NanoStatus = withContext(Dispatchers.IO) {
        try {
            lastError = null
            when (getOrCreateClient().checkStatus()) {
                FeatureStatus.AVAILABLE -> NanoStatus.AVAILABLE
                FeatureStatus.DOWNLOADABLE -> NanoStatus.DOWNLOADABLE
                FeatureStatus.DOWNLOADING -> NanoStatus.DOWNLOADING
                else -> NanoStatus.UNAVAILABLE
            }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            lastError = t.localizedMessage ?: t.javaClass.simpleName
            NanoStatus.UNAVAILABLE
        }
    }

    suspend fun downloadModel(onProgress: (Int?) -> Unit): Boolean = withContext(Dispatchers.IO) {
        val job = coroutineContext[Job]
        activeJob = job
        try {
            var completed = false
            var totalBytes = 0L
            getOrCreateClient().download().collect { status ->
                when (status) {
                    is DownloadStatus.DownloadStarted -> {
                        totalBytes = status.bytesToDownload
                        onProgress(0)
                    }
                    is DownloadStatus.DownloadProgress -> {
                        val pct = if (totalBytes > 0L) ((status.totalBytesDownloaded * 100L) / totalBytes).toInt().coerceIn(0, 99) else null
                        onProgress(pct)
                    }
                    is DownloadStatus.DownloadCompleted -> {
                        completed = true
                        onProgress(100)
                    }
                    is DownloadStatus.DownloadFailed -> {
                        completed = false
                    }
                }
            }
            completed
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            false
        } finally {
            synchronized(lock) { if (activeJob === job) activeJob = null }
        }
    }

    suspend fun generate(
        prompt: String,
        onPartialText: ((String) -> Unit)? = null,
    ): String = withContext(Dispatchers.IO) {
        val job = coroutineContext[Job]
        activeJob = job
        try {
            val client = getOrCreateClient()
            val req = generateContentRequest(TextPart(prompt.take(9000))) {
                temperature = 0.25f
                topK = 20
            }
            val sb = StringBuilder()
            try {
                client.generateContentStream(req).collect { chunk ->
                    val piece = chunk.candidates.firstOrNull()?.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        sb.append(piece)
                        onPartialText?.invoke(sb.toString())
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                // Fallback to single-shot below if stream isn't supported
            }
            val streamed = sb.toString().trim()
            if (streamed.isNotEmpty()) return@withContext streamed
            val resp = client.generateContent(req)
            resp.candidates.firstOrNull()?.text?.trim().orEmpty()
        } finally {
            synchronized(lock) { if (activeJob === job) activeJob = null }
        }
    }
}
