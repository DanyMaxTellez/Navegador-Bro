package com.danymaxapps.navegadorbro.browser

import android.webkit.JavascriptInterface
import com.danymaxapps.navegadorbro.downloads.HttpHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/** Caches already-fetched #EXTM3U playlists captured directly from WebView XHR/fetch. */
object HlsManifestCache {
    private val map = ConcurrentHashMap<String, String>()
    fun put(url: String, text: String) {
        if (map.size > 60) map.clear()
        map[url] = text
    }
    fun get(url: String): String? = map[url]
    fun clear() { map.clear() }
}

/**
 * @JavascriptInterface bridge receiving XHR/fetch responses from the main page and
 * cross-origin video player iframes. Parses #EXTM3U resolutions directly without extra requests.
 */
class MediaSnifferBridge(private val tab: BrowserTab) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun close() {
        BroTtsReader.stopIfId("reader:${tab.id}")
        scope.cancel()
    }

    @JavascriptInterface
    fun setPullBlocked(blocked: Boolean) {
        tab.blockPullRefreshForTouch = blocked
    }

    @JavascriptInterface
    fun speakReaderText(text: String) {
        val ctx = tab.webView?.context ?: return
        BroTtsReader.speak(ctx, "reader:${tab.id}", text)
    }

    @JavascriptInterface
    fun stopReaderTts() {
        BroTtsReader.stopIfId("reader:${tab.id}")
    }

    @JavascriptInterface
    fun onNetworkResponse(jsonPayload: String) {
        if (jsonPayload.isBlank() || jsonPayload.length > 700_000) return
        val gen = tab.navigationGen
        scope.launch {
            try {
                handlePayload(JSONObject(jsonPayload), gen)
            } catch (_: Exception) {}
        }
    }

    private fun handlePayload(obj: JSONObject, gen: Long) {
        if (gen != tab.navigationGen) return
        val url = obj.optString("url").trim()
        if (!url.startsWith("http://") && !url.startsWith("https://")) return
        val frameUrl = obj.optString("frameUrl").trim()
        val ct = obj.optString("contentType").lowercase()
        val body = obj.optString("body")
        val customHdrs = parseHeaders(obj.optJSONObject("headers"))
        val ref = frameUrl.ifBlank { tab.currentUrl }
        val orig = HttpHelper.originOf(ref)

        // 1. HLS manifest (#EXTM3U) captured directly from player's own 200 OK response!
        val trimmedBody = body.trimStart()
        if (trimmedBody.startsWith("#EXTM3U") || url.substringBefore('?').endsWith(".m3u8", true)) {
            if (trimmedBody.startsWith("#EXTM3U")) {
                if (!tab.isIncognito) HlsManifestCache.put(url, trimmedBody)
                processHlsManifest(url, trimmedBody, ref, orig, customHdrs, gen)
            } else {
                registerSingleMedia(url, "m3u8", MediaKind.VIDEO, "", ref, orig, customHdrs, gen)
            }
            return
        }

        // 2. Direct video/audio response (skip .ts/.m4s segments)
        val cleanPath = url.substringBefore('?').lowercase()
        if ((ct.startsWith("video/") || ct.startsWith("audio/")) &&
            !cleanPath.endsWith(".ts") && !cleanPath.endsWith(".m4s")
        ) {
            val isAudio = ct.startsWith("audio/")
            val ext = cleanPath.substringAfterLast('.', "").takeIf { it.length in 2..4 }
                ?: if (isAudio) "mp3" else "mp4"
            registerSingleMedia(url, ext, if (isAudio) MediaKind.AUDIO else MediaKind.VIDEO, "", ref, orig, customHdrs, gen)
            return
        }

        // 3. JSON API response containing embedded .m3u8 or .mp4 URLs
        if (body.length in 10..200_000 && (ct.contains("json") || trimmedBody.startsWith("{") || trimmedBody.startsWith("["))) {
            val unescaped = body.replace("\\/", "/").replace("\\u0026", "&")
            val regex = Regex("""https?://[^\s"'<>\\]+\.(?:m3u8|mp4)(?:\?[^\s"'<>\\]*)?""", RegexOption.IGNORE_CASE)
            regex.findAll(unescaped).take(6).forEach { m ->
                val found = m.value
                val ext = if (found.substringBefore('?').endsWith(".m3u8", true)) "m3u8" else "mp4"
                registerSingleMedia(found, ext, MediaKind.VIDEO, "", ref, orig, customHdrs, gen)
            }
        }
    }

    private fun processHlsManifest(
        url: String,
        m3u8: String,
        referer: String,
        origin: String,
        extraHeaders: Map<String, String>,
        gen: Long,
    ) {
        val hostFallback = try { android.net.Uri.parse(tab.currentUrl).host.orEmpty() } catch (_: Exception) { "" }
        val baseTitle = tab.currentTitle.ifBlank { hostFallback }
        if (m3u8.contains("#EXT-X-STREAM-INF")) {
            val variants = HlsProber.parseMasterVariants(url, m3u8)
            val maxLabel = variants.maxByOrNull { it.height * 10_000_000L + it.bandwidth }?.label.orEmpty()
            registerSingleMedia(
                url = url,
                ext = "m3u8",
                kind = MediaKind.VIDEO,
                quality = if (maxLabel.isNotBlank()) "$maxLabel · Auto" else "",
                referer = referer,
                origin = origin,
                extraHeaders = extraHeaders,
                gen = gen,
            )
            variants.forEach { v ->
                val segName = v.url.substringBefore('?').substringAfterLast('/').ifBlank { "stream.m3u8" }
                val nice = MediaDetector.friendlyNamePublic(segName, "m3u8", MediaKind.VIDEO, baseTitle)
                tab.addOrUpdateMedia(
                    DetectedMedia(
                        url = v.url,
                        name = nice,
                        extension = "M3U8",
                        kind = MediaKind.VIDEO,
                        quality = v.label,
                        mimeType = "application/vnd.apple.mpegurl",
                        referer = referer,
                        origin = origin,
                        subtitle = segName,
                        extraHeaders = extraHeaders,
                    ),
                    gen,
                )
            }
        } else {
            val rawName = url.substringBefore('?').substringAfterLast('/').ifBlank { "stream.m3u8" }
            val isAudioOnly = Regex("""(^|[-_])a\d+\b""", RegexOption.IGNORE_CASE).containsMatchIn(rawName) &&
                !Regex("""(^|[-_])v\d+\b""", RegexOption.IGNORE_CASE).containsMatchIn(rawName)
            registerSingleMedia(
                url = url,
                ext = "m3u8",
                kind = if (isAudioOnly) MediaKind.AUDIO else MediaKind.VIDEO,
                quality = "",
                referer = referer,
                origin = origin,
                extraHeaders = extraHeaders,
                gen = gen,
            )
        }
    }

    private fun registerSingleMedia(
        url: String,
        ext: String,
        kind: MediaKind,
        quality: String,
        referer: String,
        origin: String,
        extraHeaders: Map<String, String>,
        gen: Long,
    ) {
        val rawName = url.substringBefore('?').substringAfterLast('/').ifBlank { "video.$ext" }
        val nice = MediaDetector.friendlyNamePublic(rawName, ext, kind, tab.currentTitle)
        tab.addOrUpdateMedia(
            DetectedMedia(
                url = url,
                name = nice,
                extension = ext.uppercase(),
                kind = kind,
                quality = quality,
                mimeType = mimeForExt(ext, kind),
                referer = referer,
                origin = origin,
                subtitle = if (nice != rawName) rawName else "",
                extraHeaders = extraHeaders,
            ),
            gen,
        )
    }

    private fun mimeForExt(ext: String, kind: MediaKind): String = when (ext.lowercase()) {
        "m3u8" -> "application/vnd.apple.mpegurl"
        "mp4", "m4v" -> "video/mp4"
        "webm" -> if (kind == MediaKind.AUDIO) "audio/webm" else "video/webm"
        "mkv" -> "video/x-matroska"
        "mov" -> "video/quicktime"
        "mp3" -> "audio/mpeg"
        "m4a", "aac" -> "audio/mp4"
        "ogg", "opus" -> "audio/ogg"
        "wav" -> "audio/wav"
        "flac" -> "audio/flac"
        else -> if (kind == MediaKind.AUDIO) "audio/*" else "video/mp4"
    }

    private fun parseHeaders(obj: JSONObject?): Map<String, String> {
        if (obj == null) return emptyMap()
        val out = mutableMapOf<String, String>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = obj.optString(k)
            if (v.isNotBlank()) out[k] = v
        }
        return out
    }
}
