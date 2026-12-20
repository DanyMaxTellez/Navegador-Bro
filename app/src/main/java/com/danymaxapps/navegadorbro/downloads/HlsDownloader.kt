package com.danymaxapps.navegadorbro.downloads

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.URL
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Multi-threaded HLS (.m3u8) stream downloader with Referer/Origin headers,
 * fMP4 (#EXT-X-MAP) support, and per-segment AES-128 decryption.
 */
class HlsDownloader {
    private data class HlsKey(val bytes: ByteArray, val iv: ByteArray?)
    private data class HlsSegment(val url: String, val seq: Long, val key: HlsKey?)
    private data class ParsedPlaylist(val segments: List<HlsSegment>, val initMapUrl: String?)

    suspend fun download(
        item: DownloadItem,
        outFile: File,
        onUpdate: (DownloadItem) -> Unit,
    ): DownloadItem = withContext(Dispatchers.IO) {
        var playlistUrl = item.url
        var (text, profile) = fetchTextWithFallback(playlistUrl, item)

        // If master playlist, pick the highest-bandwidth variant
        if (text.contains("#EXT-X-STREAM-INF")) {
            val best = pickBestVariant(playlistUrl, text)
            if (best != null) {
                playlistUrl = best
                val res = fetchTextWithFallback(playlistUrl, item)
                text = res.first
                profile = res.second
            }
        }

        val parsed = parseMediaPlaylist(playlistUrl, text, item, profile)
        val segments = parsed.segments
        if (segments.isEmpty()) throw IllegalStateException("Playlist HLS vacía")

        val totalSegs = segments.size
        val tmpSegDir = File(outFile.parentFile, "${item.id}_hls").apply { mkdirs() }

        val initFile = if (!parsed.initMapUrl.isNullOrBlank()) {
            val f = File(tmpSegDir, "init.mp4")
            if (!f.exists() || f.length() == 0L) {
                val initBytes = fetchBytesWithRetry(parsed.initMapUrl, item, profile)
                f.writeBytes(initBytes)
            }
            f
        } else null

        // Resume support: count already-downloaded segments on disk
        var alreadyDone = 0
        var alreadyBytes = initFile?.length() ?: 0L
        for (i in 0 until totalSegs) {
            val f = File(tmpSegDir, "%06d.ts".format(i))
            if (f.exists() && f.length() > 0L) {
                alreadyDone++
                alreadyBytes += f.length()
            }
        }
        val doneCount = AtomicInteger(alreadyDone)
        val totalBytes = AtomicLong(alreadyBytes)
        val sessionBytes = AtomicLong(0L)
        val startMs = System.currentTimeMillis()
        var lastEmitMs = 0L
        val emitLock = Any()
        val semaphore = Semaphore(6)

        fun emitProgress(d: Int, bytes: Long, force: Boolean = false) {
            val now = System.currentTimeMillis()
            synchronized(emitLock) {
                if (!force && now - lastEmitMs < 350L && d < totalSegs) return
                lastEmitMs = now
                val elapsed = (now - startMs).coerceAtLeast(1L)
                val speed = sessionBytes.get() * 1000L / elapsed
                val estTotal = if (d > 0) (bytes * totalSegs / d) else -1L
                val segBar = List(6) { b ->
                    val segProg = ((d.toFloat() / totalSegs) * 6f - b).coerceIn(0f, 1f)
                    SegmentState(b, 0L, 100L, (segProg * 100f).toLong())
                }
                onUpdate(
                    item.copy(
                        downloadedBytes = bytes,
                        totalBytes = estTotal,
                        speedBps = speed,
                        segments = segBar,
                        status = DownloadStatus.DOWNLOADING,
                    )
                )
            }
        }

        if (alreadyDone > 0) emitProgress(alreadyDone, alreadyBytes, force = true)

        coroutineScope {
            segments.mapIndexed { idx, seg ->
                async(Dispatchers.IO) {
                    val segFile = File(tmpSegDir, "%06d.ts".format(idx))
                    if (segFile.exists() && segFile.length() > 0L) return@async
                    semaphore.withPermit {
                        coroutineContext.ensureActive()
                        val raw = fetchBytesWithRetry(seg.url, item, profile)
                        val data = if (seg.key != null) decryptAes128(raw, seg.key, seg.seq) else raw
                        val tmpSeg = File(tmpSegDir, "%06d.tmp".format(idx))
                        tmpSeg.writeBytes(data)
                        if (!tmpSeg.renameTo(segFile)) segFile.writeBytes(data)
                        val d = doneCount.incrementAndGet()
                        sessionBytes.addAndGet(data.size.toLong())
                        val bytes = totalBytes.addAndGet(data.size.toLong())
                        emitProgress(d, bytes)
                    }
                }
            }.awaitAll()
        }

        coroutineContext.ensureActive()
        FileOutputStream(outFile).use { out ->
            if (initFile != null && initFile.exists()) {
                initFile.inputStream().use { it.copyTo(out) }
            }
            for (i in 0 until totalSegs) {
                val f = File(tmpSegDir, "%06d.ts".format(i))
                if (f.exists()) f.inputStream().use { it.copyTo(out) }
            }
        }
        tmpSegDir.deleteRecursively()
        item.copy(downloadedBytes = outFile.length(), totalBytes = outFile.length())
    }

    private suspend fun fetchBytesWithRetry(url: String, item: DownloadItem, profile: HeaderProfile): ByteArray {
        val backoffMs = longArrayOf(1500L, 3000L, 6000L)
        var lastErr: Exception? = null
        for (attempt in 0..backoffMs.size) {
            try {
                return fetchBytes(url, item, profile)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                lastErr = e
                if (attempt < backoffMs.size && isTransientDownloadError(e)) {
                    kotlinx.coroutines.delay(backoffMs[attempt])
                } else {
                    throw e
                }
            }
        }
        throw (lastErr ?: IllegalStateException("Error de red"))
    }

    private fun pickBestVariant(baseUrl: String, m3u8: String): String? {
        val lines = m3u8.lines().map { it.trim() }
        var bestBw = -1L
        var bestUrl: String? = null
        var i = 0
        while (i < lines.size) {
            val l = lines[i]
            if (l.startsWith("#EXT-X-STREAM-INF")) {
                val bw = Regex("""BANDWIDTH=(\d+)""").find(l)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
                val next = lines.drop(i + 1).firstOrNull { it.isNotEmpty() && !it.startsWith("#") }
                if (next != null && bw >= bestBw) {
                    bestBw = bw
                    bestUrl = resolveUrl(baseUrl, next)
                }
            }
            i++
        }
        return bestUrl
    }

    private fun parseMediaPlaylist(
        baseUrl: String,
        m3u8: String,
        item: DownloadItem,
        profile: HeaderProfile,
    ): ParsedPlaylist {
        val segs = mutableListOf<HlsSegment>()
        var currentKey: HlsKey? = null
        var mediaSeq = 0L
        var initMapUrl: String? = null
        val keyCache = HashMap<String, ByteArray>()

        for (raw in m3u8.lines()) {
            val l = raw.trim()
            if (l.isEmpty()) continue
            when {
                l.startsWith("#EXT-X-MEDIA-SEQUENCE:") -> {
                    mediaSeq = l.substringAfter(':').trim().toLongOrNull() ?: 0L
                }
                l.startsWith("#EXT-X-MAP:") -> {
                    val uri = Regex("""URI="([^"]+)"""").find(l)?.groupValues?.get(1)
                    if (!uri.isNullOrBlank() && initMapUrl == null) {
                        initMapUrl = resolveUrl(baseUrl, uri)
                    }
                }
                l.startsWith("#EXT-X-KEY:") -> {
                    if (l.contains("METHOD=NONE", ignoreCase = true)) {
                        currentKey = null
                    } else if (l.contains("METHOD=AES-128", ignoreCase = true)) {
                        val uri = Regex("""URI="([^"]+)"""").find(l)?.groupValues?.get(1)
                        if (!uri.isNullOrBlank()) {
                            val resolved = resolveUrl(baseUrl, uri)
                            val keyBytes = keyCache.getOrPut(resolved) { fetchBytes(resolved, item, profile) }
                            val ivHex = Regex("""IV=0x([0-9a-fA-F]+)""").find(l)?.groupValues?.get(1)
                            val iv = ivHex?.let { hexToBytes(it) }
                            currentKey = HlsKey(keyBytes, iv)
                        }
                    }
                }
                !l.startsWith("#") -> {
                    segs.add(HlsSegment(resolveUrl(baseUrl, l), mediaSeq + segs.size, currentKey))
                }
            }
        }
        return ParsedPlaylist(segs, initMapUrl)
    }

    private fun decryptAes128(data: ByteArray, key: HlsKey, seq: Long): ByteArray {
        val iv = key.iv ?: ByteArray(16).apply {
            for (i in 0 until 8) {
                this[15 - i] = ((seq ushr (i * 8)) and 0xFF).toByte()
            }
        }
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key.bytes, "AES"), IvParameterSpec(iv))
        return cipher.doFinal(data)
    }

    private fun resolveUrl(base: String, rel: String): String =
        if (rel.startsWith("http://") || rel.startsWith("https://")) rel else URL(URL(base), rel).toString()

    private fun hexToBytes(hex: String): ByteArray {
        val padded = hex.padStart(32, '0').takeLast(32)
        return ByteArray(16) { i -> padded.substring(i * 2, i * 2 + 2).toInt(16).toByte() }
    }

    private fun fetchTextWithFallback(url: String, item: DownloadItem): Pair<String, HeaderProfile> {
        com.danymaxapps.navegadorbro.browser.HlsManifestCache.get(url)?.let { cached ->
            return cached to HeaderProfile(item.referer, item.origin.ifBlank { HttpHelper.originOf(item.referer) })
        }
        val (resp, profile) = HttpHelper.executeWithFallback(
            url, item.userAgent, item.cookie, item.referer, item.origin, extraHeaders = item.extraHeaders
        )
        return resp.use { r ->
            if (!r.isSuccessful) throw HttpStatusException(r.code)
            (r.body?.string().orEmpty()) to profile
        }
    }

    private fun fetchBytes(url: String, item: DownloadItem, profile: HeaderProfile): ByteArray {
        val first = HttpHelper.executeSingle(url, item.userAgent, item.cookie, profile, extraHeaders = item.extraHeaders)
        val resp = if (first.code == 403 || first.code == 401) {
            first.close()
            HttpHelper.executeWithFallback(url, item.userAgent, item.cookie, item.referer, item.origin, extraHeaders = item.extraHeaders).first
        } else first
        return resp.use { r ->
            if (!r.isSuccessful) throw HttpStatusException(r.code)
            r.body?.bytes() ?: ByteArray(0)
        }
    }
}
