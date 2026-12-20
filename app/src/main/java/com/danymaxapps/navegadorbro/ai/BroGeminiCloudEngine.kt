package com.danymaxapps.navegadorbro.ai

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class CloudAiReply(val text: String, val sources: List<BroAiSource>)

/**
 * High-speed Gemini Cloud SSE Streaming client:
 * 1) Uses thinkingBudget = 0 on Flash models for ~1s first-token latency.
 * 2) Streams answers word-by-word via :streamGenerateContent?alt=sse.
 * 3) Persists the fastest working model and dynamically rediscovers via GET /v1beta/models if retired.
 */
object BroGeminiCloudEngine {
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    private val VERSION_REGEX = Regex("""\d+(\.\d+)?""")
    private val EXCLUDED_HINTS = listOf(
        "tts", "image", "imagen", "vision", "embedding", "aqa", "bisect",
        "robotics", "computer-use", "veo", "lyria", "audio", "live", "gemma",
    )
    private val http = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()

    @Volatile private var cachedListKey: String? = null
    @Volatile private var cachedModels: List<String> = emptyList()

    suspend fun generateStream(
        apiKey: String,
        preferredModel: String,
        systemInstruction: String,
        history: List<BroAiMessage>,
        userPrompt: String,
        useWebSearch: Boolean,
        onModelSelected: (String) -> Unit,
        onChunk: (partialText: String) -> Unit,
    ): CloudAiReply = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        require(cleanKey.isNotEmpty()) { "Configura tu API Key de Gemini en Ajustes de Bro AI." }

        if (cachedListKey != cleanKey) {
            cachedListKey = cleanKey
            cachedModels = emptyList()
        }

        // 1. Instant path: reuse persisted fastest working model (0ms overhead on cold start)
        if (preferredModel.isNotBlank()) {
            try {
                return@withContext streamWithFallbacks(
                    cleanKey, preferredModel, systemInstruction, history, userPrompt, useWebSearch, onChunk,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {}
        }

        // 2. Dynamic model discovery from Gemini API
        val models = cachedModels.ifEmpty {
            discoverAvailableModels(cleanKey).also { cachedModels = it }
        }
        val candidates = models.ifEmpty { listOf("gemini-flash-latest", "gemini-3.5-flash-lite", "gemini-3.5-flash") }

        var lastError: Exception? = null
        for (model in candidates.take(6)) {
            currentCoroutineContext().ensureActive()
            if (model == preferredModel) continue
            try {
                val res = streamWithFallbacks(
                    cleanKey, model, systemInstruction, history, userPrompt, useWebSearch, onChunk,
                )
                onModelSelected(model)
                return@withContext res
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
            }
        }
        cachedModels = emptyList()
        throw lastError ?: IllegalStateException("No se encontró ningún modelo Gemini disponible.")
    }

    private suspend fun discoverAvailableModels(apiKey: String): List<String> {
        val url = "https://generativelanguage.googleapis.com/v1beta/models?key=$apiKey"
        val call = http.newCall(Request.Builder().url(url).get().build())
        val cancelHandle = currentCoroutineContext()[Job]?.invokeOnCompletion { if (it != null) call.cancel() }
        return try {
            call.execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("models") ?: return emptyList()
                val valid = ArrayList<String>()
                for (i in 0 until arr.length()) {
                    val m = arr.optJSONObject(i) ?: continue
                    val methods = m.optJSONArray("supportedGenerationMethods") ?: continue
                    var ok = false
                    for (j in 0 until methods.length()) {
                        if (methods.optString(j) == "generateContent") { ok = true; break }
                    }
                    if (!ok) continue
                    val name = m.optString("name").removePrefix("models/").trim()
                    val lower = name.lowercase()
                    if (!lower.startsWith("gemini") || EXCLUDED_HINTS.any { lower.contains(it) }) continue
                    valid.add(name)
                }
                val flash = valid.filter { it.contains("flash", ignoreCase = true) }
                    .sortedWith(
                        compareByDescending<String> { extractVersion(it) }
                            .thenByDescending { it.contains("lite", ignoreCase = true) }
                            .thenBy { it.contains("preview", ignoreCase = true) || it.contains("exp", ignoreCase = true) },
                    )
                val other = valid.filterNot { it.contains("flash", ignoreCase = true) }
                    .sortedByDescending { extractVersion(it) }
                (flash + other).distinct()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        } finally {
            cancelHandle?.dispose()
        }
    }

    private fun extractVersion(modelName: String): Double =
        VERSION_REGEX.find(modelName)?.value?.toDoubleOrNull() ?: 0.0

    private suspend fun streamWithFallbacks(
        apiKey: String,
        model: String,
        systemInstruction: String,
        history: List<BroAiMessage>,
        userPrompt: String,
        useWebSearch: Boolean,
        onChunk: (String) -> Unit,
    ): CloudAiReply {
        val tryThinkingZero = model.contains("flash", ignoreCase = true)
        return try {
            callStreamModel(apiKey, model, systemInstruction, history, userPrompt, useWebSearch, tryThinkingZero, onChunk)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Fallback without thinkingConfig or google_search if model rejects optional params
            if (tryThinkingZero || useWebSearch) {
                callStreamModel(apiKey, model, systemInstruction, history, userPrompt, false, false, onChunk)
            } else {
                throw e
            }
        }
    }

    private suspend fun callStreamModel(
        apiKey: String,
        model: String,
        systemInstruction: String,
        history: List<BroAiMessage>,
        userPrompt: String,
        useWebSearch: Boolean,
        disableThinking: Boolean,
        onChunk: (String) -> Unit,
    ): CloudAiReply {
        val contents = JSONArray()
        history.takeLast(8).forEach { msg ->
            contents.put(
                JSONObject().apply {
                    put("role", if (msg.isUser) "user" else "model")
                    put("parts", JSONArray().put(JSONObject().put("text", msg.text.take(2500))))
                },
            )
        }
        contents.put(
            JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))
            },
        )

        val genCfg = JSONObject().apply {
            put("temperature", 0.25)
            put("maxOutputTokens", 1536)
            if (disableThinking) {
                put("thinkingConfig", JSONObject().put("thinkingBudget", 0))
            }
        }
        val payload = JSONObject().apply {
            put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemInstruction))))
            put("contents", contents)
            put("generationConfig", genCfg)
            if (useWebSearch) {
                put("tools", JSONArray().put(JSONObject().put("google_search", JSONObject())))
            }
        }

        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:streamGenerateContent?alt=sse&key=$apiKey"
        val req = Request.Builder().url(url).post(payload.toString().toRequestBody(JSON_MEDIA)).build()

        val fullText = StringBuilder()
        val sources = ArrayList<BroAiSource>()
        val call = http.newCall(req)
        val ctx = currentCoroutineContext()
        val cancelHandle = ctx[Job]?.invokeOnCompletion { if (it != null) call.cancel() }
        try {
            call.execute().use { resp ->
                if (!resp.isSuccessful) {
                    val raw = resp.body?.string().orEmpty()
                    val msg = try { JSONObject(raw).optJSONObject("error")?.optString("message").orEmpty() } catch (_: Exception) { "" }
                    throw IllegalStateException(msg.ifBlank { "Error HTTP ${resp.code}" })
                }
                val reader = resp.body?.charStream()?.buffered() ?: throw IllegalStateException("Stream vacío")
                reader.useLines { lines ->
                    for (line in lines) {
                        ctx.ensureActive()
                        if (!line.startsWith("data:")) continue
                        val data = line.removePrefix("data:").trim()
                        if (data.isEmpty() || data == "[DONE]") continue
                        val json = try { JSONObject(data) } catch (_: Exception) { continue }
                        val cand = json.optJSONArray("candidates")?.optJSONObject(0) ?: continue
                        val parts = cand.optJSONObject("content")?.optJSONArray("parts")
                        var appended = false
                        if (parts != null) {
                            for (i in 0 until parts.length()) {
                                val t = parts.optJSONObject(i)?.optString("text").orEmpty()
                                if (t.isNotEmpty()) {
                                    fullText.append(t)
                                    appended = true
                                }
                            }
                        }
                        if (appended) onChunk(fullText.toString())

                        val chunks = cand.optJSONObject("groundingMetadata")?.optJSONArray("groundingChunks")
                        if (chunks != null) {
                            for (i in 0 until chunks.length()) {
                                val web = chunks.optJSONObject(i)?.optJSONObject("web") ?: continue
                                val u = web.optString("uri").trim()
                                val t = web.optString("title").trim().ifBlank { u }
                                if (u.startsWith("http")) sources.add(BroAiSource(t.take(44), u))
                            }
                        }
                    }
                }
            }
        } finally {
            cancelHandle?.dispose()
        }
        val finalStr = fullText.toString().trim()
        if (finalStr.isEmpty()) throw IllegalStateException("Respuesta vacía de Gemini")
        return CloudAiReply(finalStr, sources.distinctBy { it.url }.take(5))
    }
}
