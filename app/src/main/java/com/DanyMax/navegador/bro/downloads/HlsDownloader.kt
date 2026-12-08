package com.DanyMax.navegador.bro.downloads

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Multi-threaded HLS (.m3u8) stream downloader with Referer/Origin headers
 * and optional AES-128 segment decryption.
 */
class HlsDownloader {
    private data class HlsKey(val bytes: ByteArray, val iv: ByteArray?)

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

        val (segments, aesKey) = parseMediaPlaylist(playlistUrl, text, item, profile)
        if (segments.isEmpty()) throw IllegalStateException("Playlist HLS vacía")

        val totalSegs = segments.size
        val tmpSegDir = File(outFile.parentFile, "${item.id}_hls").apply { mkdirs() }

        // Resume support: count already-downloaded segments on disk
        var alreadyDone = 0
        var alreadyBytes = 0L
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
            segments.mapIndexed { idx, segUrl ->
                async(Dispatchers.IO) {
                    val segFile = File(tmpSegDir, "%06d.ts".format(idx))
                    if (segFile.exists() && segFile.length() > 0L) return@async
                    semaphore.withPermit {
                        if (!isActive) return@withPermit
                        val raw = fetchBytesWithRetry(segUrl, item, profile)
                        val data = if (aesKey != null) decryptAes128(raw, aesKey, idx) else raw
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

        FileOutputStream(outFile).use { out ->
            for (i in 0 until totalSegs) {
                val f = File(tmpSegDir, "%06d.ts".format(i))
                if (f.exists()) f.inputStream().use { it.copyTo(out) }
            }
        }
        tmpSegDir.deleteRecursively()
        item.copy(downloadedBytes = outFile.length(), totalBytes = outFile.length())
    }

    private suspend fun fetchBytesWithRetry(url: String, item: DownloadItem, profile: HeaderProfile): ByteArray {
        var lastErr: Exception? = null
        repeat(3) { attempt ->
            try {
                return fetchBytes(url, item, profile)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                lastErr = e
                if (attempt < 2) kotlinx.coroutines.delay((attempt + 1) * 700L)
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
    ): Pair<List<String>, HlsKey?> {
        val segs = mutableListOf<String>()
        var key: HlsKey? = null
        for (raw in m3u8.lines()) {
            val l = raw.trim()
            if (l.isEmpty()) continue
            if (l.startsWith("#EXT-X-KEY") && l.contains("METHOD=AES-128")) {
                val uri = Regex("""URI="([^"]+)"""").find(l)?.groupValues?.get(1)
                if (!uri.isNullOrBlank()) {
                    val keyBytes = fetchBytes(resolveUrl(baseUrl, uri), item, profile)
                    val ivHex = Regex("""IV=0x([0-9a-fA-F]+)""").find(l)?.groupValues?.get(1)
                    val iv = ivHex?.let { hexToBytes(it) }
                    key = HlsKey(keyBytes, iv)
                }
            } else if (!l.startsWith("#")) {
                segs.add(resolveUrl(baseUrl, l))
            }
        }
        return segs to key
    }

    private fun decryptAes128(data: ByteArray, key: HlsKey, seq: Int): ByteArray {
        val iv = key.iv ?: ByteArray(16).apply {
            this[12] = (seq ushr 24).toByte()
            this[13] = (seq ushr 16).toByte()
            this[14] = (seq ushr 8).toByte()
            this[15] = seq.toByte()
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
        com.DanyMax.navegador.bro.browser.HlsManifestCache.get(url)?.let { cached ->
            return cached to HeaderProfile(item.referer, item.origin.ifBlank { HttpHelper.originOf(item.referer) })
        }
        val (resp, profile) = HttpHelper.executeWithFallback(
            url, item.userAgent, item.cookie, item.referer, item.origin, extraHeaders = item.extraHeaders
        )
        return resp.use { r ->
            if (!r.isSuccessful) throw IllegalStateException("HTTP ${r.code}")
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
            if (!r.isSuccessful) throw IllegalStateException("HTTP ${r.code}")
            r.body?.bytes() ?: ByteArray(0)
        }
    }
}
