package com.danymaxapps.navegadorbro.browser

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.os.Build
import android.util.LruCache
import android.webkit.CookieManager
import com.danymaxapps.navegadorbro.downloads.HttpHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

/**
 * Extracts and caches lightweight video preview frames off the main thread using Android's
 * native MediaMetadataRetriever. Supports both direct videos (MP4/WebM/MKV) and HLS (.m3u8)
 * streams by sampling a single unencrypted segment into a short-lived cache file.
 */
object VideoThumbnailLoader {
    private const val MAX_SEGMENT_BYTES = 768 * 1024 // 768 KB cap for fast sampling
    private val cache = object : LruCache<String, Bitmap>(28) {}
    private val failedUrls = ConcurrentHashMap.newKeySet<String>()
    private val semaphore = Semaphore(2)

    fun cached(url: String): Bitmap? = cache.get(url)

    fun clearFailed() {
        failedUrls.clear()
    }

    suspend fun loadFrame(
        context: Context,
        media: DetectedMedia,
        userAgent: String,
        isIncognito: Boolean,
    ): Bitmap? {
        cache.get(media.url)?.let { return it }
        if (media.url in failedUrls) return null
        val isHls = media.extension.equals("M3U8", ignoreCase = true) ||
            media.url.substringBefore('?').endsWith(".m3u8", ignoreCase = true)
        return withContext(Dispatchers.IO) {
            semaphore.withPermit {
                cache.get(media.url)?.let { return@withPermit it }
                if (media.url in failedUrls) return@withPermit null
                val frame = if (isHls) {
                    extractHlsFrame(context, media, userAgent, isIncognito)
                } else {
                    extractDirectFrame(media, userAgent, isIncognito)
                }
                if (frame != null) {
                    cache.put(media.url, frame)
                } else {
                    failedUrls.add(media.url)
                }
                frame
            }
        }
    }

    private fun extractDirectFrame(
        media: DetectedMedia,
        userAgent: String,
        isIncognito: Boolean,
    ): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            val headers = HashMap<String, String>()
            if (userAgent.isNotBlank()) headers["User-Agent"] = userAgent
            if (media.referer.isNotBlank()) headers["Referer"] = media.referer
            if (media.origin.isNotBlank()) headers["Origin"] = media.origin
            media.extraHeaders.forEach { (k, v) -> if (v.isNotBlank()) headers[k] = v }
            if (!isIncognito) {
                val cookie = runCatching { CookieManager.getInstance().getCookie(media.url) }.getOrNull().orEmpty()
                if (cookie.isNotBlank()) headers["Cookie"] = cookie
            }
            retriever.setDataSource(media.url, headers)
            decodeScaledFrame(retriever)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun extractHlsFrame(
        context: Context,
        media: DetectedMedia,
        userAgent: String,
        isIncognito: Boolean,
    ): Bitmap? {
        var tmpFile: File? = null
        val retriever = MediaMetadataRetriever()
        return try {
            val (resp1, win1) = HttpHelper.executeWithFallback(
                url = media.url,
                userAgent = userAgent,
                cookie = "",
                referer = media.referer,
                origin = media.origin,
                allowDefaultCookieJar = !isIncognito,
            )
            var playlistUrl = media.url
            var playlistText = resp1.use { r ->
                if (!r.isSuccessful) return null
                r.body?.string().orEmpty()
            }
            var activeReferer = win1.referer
            var activeOrigin = win1.origin

            // If this is a master playlist, pick the lightest variant for fastest thumbnail download.
            if (playlistText.contains("#EXT-X-STREAM-INF")) {
                val variants = HlsProber.parseMasterVariants(playlistUrl, playlistText)
                val chosen = variants.minByOrNull {
                    val h = if (it.height > 0) it.height.toLong() else 9999L
                    h * 10_000_000L + it.bandwidth
                } ?: return null
                playlistUrl = chosen.url
                val (resp2, win2) = HttpHelper.executeWithFallback(
                    url = playlistUrl,
                    userAgent = userAgent,
                    cookie = "",
                    referer = activeReferer,
                    origin = activeOrigin,
                    allowDefaultCookieJar = !isIncognito,
                )
                playlistText = resp2.use { r ->
                    if (!r.isSuccessful) return null
                    r.body?.string().orEmpty()
                }
                activeReferer = win2.referer
                activeOrigin = win2.origin
            }

            // Skip encrypted HLS streams (AES-128 / SAMPLE-AES) — fallback to page poster instead.
            if (playlistText.contains("#EXT-X-KEY", ignoreCase = true) &&
                !playlistText.contains("METHOD=NONE", ignoreCase = true)
            ) {
                return null
            }

            val base = URL(playlistUrl)
            var initMapUrl: String? = null
            val segments = ArrayList<String>(4)
            for (rawLine in playlistText.lineSequence()) {
                val line = rawLine.trim()
                if (line.isEmpty()) continue
                if (line.startsWith("#EXT-X-MAP", ignoreCase = true)) {
                    val uri = Regex("""URI="([^"]+)"""").find(line)?.groupValues?.get(1)
                    if (!uri.isNullOrBlank()) {
                        initMapUrl = resolveUrl(base, uri)
                    }
                    continue
                }
                if (line.startsWith("#")) continue
                segments.add(resolveUrl(base, line))
                if (segments.size >= 3) break
            }
            if (segments.isEmpty()) return null
            // Prefer 2nd segment when available to avoid black intro frames.
            val segUrl = if (segments.size >= 2) segments[1] else segments[0]
            val ext = if (initMapUrl != null || segUrl.substringBefore('?').endsWith(".m4s", true)) ".mp4" else ".ts"
            tmpFile = File.createTempFile("bro_vthumb_", ext, context.cacheDir)

            FileOutputStream(tmpFile).use { fos ->
                var written = 0
                if (initMapUrl != null) {
                    val (initResp, _) = HttpHelper.executeWithFallback(
                        url = initMapUrl,
                        userAgent = userAgent,
                        cookie = "",
                        referer = activeReferer,
                        origin = activeOrigin,
                        allowDefaultCookieJar = !isIncognito,
                    )
                    initResp.use { r ->
                        if (!r.isSuccessful) return null
                        val body = r.body?.byteStream() ?: return null
                        val buf = ByteArray(16 * 1024)
                        while (written < MAX_SEGMENT_BYTES) {
                            val n = body.read(buf)
                            if (n <= 0) break
                            fos.write(buf, 0, n)
                            written += n
                        }
                    }
                }
                val (segResp, _) = HttpHelper.executeWithFallback(
                    url = segUrl,
                    userAgent = userAgent,
                    cookie = "",
                    referer = activeReferer,
                    origin = activeOrigin,
                    allowDefaultCookieJar = !isIncognito,
                )
                segResp.use { r ->
                    if (!r.isSuccessful) return null
                    val body = r.body?.byteStream() ?: return null
                    val buf = ByteArray(16 * 1024)
                    while (written < MAX_SEGMENT_BYTES) {
                        val n = body.read(buf)
                        if (n <= 0) break
                        fos.write(buf, 0, n)
                        written += n
                    }
                }
            }

            if (tmpFile.length() < 4096L) return null
            retriever.setDataSource(tmpFile.absolutePath)
            decodeScaledFrame(retriever)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
            runCatching { tmpFile?.delete() }
        }
    }

    private fun decodeScaledFrame(retriever: MediaMetadataRetriever): Bitmap? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            retriever.getScaledFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 280, 180)
                ?: retriever.getScaledFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 280, 180)
        } else {
            retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        }
    }

    private fun resolveUrl(base: URL, ref: String): String =
        if (ref.startsWith("http://", true) || ref.startsWith("https://", true)) ref else URL(base, ref).toString()
}
