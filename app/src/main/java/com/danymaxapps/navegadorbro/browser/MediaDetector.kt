package com.danymaxapps.navegadorbro.browser

import android.net.Uri
import org.json.JSONArray

enum class MediaKind { VIDEO, IMAGE, AUDIO }

data class DetectedMedia(
    val url: String,
    val name: String,
    val extension: String,
    val kind: MediaKind,
    val quality: String = "",
    val mimeType: String = "application/octet-stream",
    val referer: String = "",
    val origin: String = "",
    val subtitle: String = "",
    val extraHeaders: Map<String, String> = emptyMap(),
    val thumbnailUrl: String = "",
)

object MediaDetector {
    private val VIDEO_EXTS = setOf("mp4", "webm", "mkv", "mov", "m4v", "3gp", "m3u8")
    private val AUDIO_EXTS = setOf("mp3", "m4a", "aac", "ogg", "opus", "wav", "flac")
    private val IMAGE_EXTS = setOf("jpg", "jpeg", "png", "webp", "gif")
    private val GENERIC_NAMES = setOf("master", "index", "playlist", "chunklist", "video", "stream", "manifest")

    /** Lightweight DOM scanner returning JSON array of videos (with poster), audio, non-icon images, and page poster metadata. */
    const val DOM_SCAN_JS = """
        (function(){
          try {
            var out = [], seen = {};
            var metaImg = document.querySelector('meta[property="og:image"],meta[name="twitter:image"],meta[property="og:image:secure_url"]');
            var pagePoster = (metaImg && metaImg.content && metaImg.content.indexOf('http') === 0) ? metaImg.content : '';
            function push(u, k, w, h, p) {
              if (!u || u.indexOf('http') !== 0 || seen[u]) return;
              seen[u] = 1;
              out.push({u: u, k: k, w: w || 0, h: h || 0, p: p || ''});
            }
            document.querySelectorAll('video').forEach(function(v){
              var w = v.videoWidth || 0, h = v.videoHeight || 0;
              var p = (v.poster && v.poster.indexOf('http') === 0) ? v.poster : pagePoster;
              if (!pagePoster && p) pagePoster = p;
              push(v.currentSrc || v.src, 'v', w, h, p);
              v.querySelectorAll('source').forEach(function(s){ push(s.src, 'v', w, h, p); });
            });
            if (pagePoster) out.push({u: pagePoster, k: 'meta', w: 0, h: 0, p: pagePoster});
            document.querySelectorAll('audio').forEach(function(a){
              push(a.currentSrc || a.src, 'a', 0, 0, '');
              a.querySelectorAll('source').forEach(function(s){ push(s.src, 'a', 0, 0, ''); });
            });
            document.querySelectorAll('img').forEach(function(i){
              var w = i.naturalWidth || 0, h = i.naturalHeight || 0;
              if (w >= 180 || h >= 180) push(i.currentSrc || i.src, 'i', w, h, '');
            });
            return JSON.stringify(out);
          } catch(e) { return '[]'; }
        })();
    """

    /** Fast network-level classifier for WebViewClient.shouldInterceptRequest. */
    fun inspectNetworkUrl(
        url: String,
        headers: Map<String, String> = emptyMap(),
        pageUrl: String = "",
        pageTitle: String = "",
    ): DetectedMedia? {
        if (!url.startsWith("http://") && !url.startsWith("https://")) return null
        val lower = url.lowercase()
        if (lower.contains("favicon") || lower.contains("s2/favicons") || lower.contains("google-analytics")) return null
        val ext = extractExtension(url)
        val rawName = extractName(url, ext)
        val kind = when {
            ext == "m3u8" && Regex("""(^|[-_])a\d+\b""", RegexOption.IGNORE_CASE).containsMatchIn(rawName) &&
                !Regex("""(^|[-_])v\d+\b""", RegexOption.IGNORE_CASE).containsMatchIn(rawName) -> MediaKind.AUDIO
            ext in VIDEO_EXTS -> MediaKind.VIDEO
            ext in AUDIO_EXTS -> MediaKind.AUDIO
            ext in IMAGE_EXTS -> MediaKind.IMAGE
            else -> return null
        }
        val ref = headers.entries.firstOrNull { it.key.equals("Referer", true) }?.value.orEmpty().ifBlank { pageUrl }
        val orig = headers.entries.firstOrNull { it.key.equals("Origin", true) }?.value.orEmpty()
        val niceName = friendlyName(rawName, ext, kind, pageTitle)
        return DetectedMedia(
            url = url,
            name = niceName,
            extension = ext.uppercase(),
            kind = kind,
            quality = guessQualityFromUrl(url),
            mimeType = mimeFor(ext, kind),
            referer = ref,
            origin = orig,
            subtitle = if (niceName != rawName) rawName else "",
        )
    }

    /** Extracts the page-level poster (og:image / video poster) from a DOM_SCAN_JS result, if any. */
    fun extractPagePoster(rawJsResult: String?): String {
        if (rawJsResult.isNullOrBlank() || rawJsResult == "null") return ""
        return try {
            val unquoted = if (rawJsResult.startsWith("\"") && rawJsResult.endsWith("\"")) {
                org.json.JSONTokener(rawJsResult).nextValue() as? String ?: return ""
            } else rawJsResult
            val arr = JSONArray(unquoted)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                if (o.optString("k") == "meta") {
                    val p = o.optString("p")
                    if (p.startsWith("http")) return p
                }
            }
            ""
        } catch (_: Exception) {
            ""
        }
    }

    /** Parses the JSON string returned by WebView.evaluateJavascript(DOM_SCAN_JS). */
    fun parseDomResult(rawJsResult: String?, pageUrl: String = "", pageTitle: String = ""): List<DetectedMedia> {
        if (rawJsResult.isNullOrBlank() || rawJsResult == "null") return emptyList()
        val orig = originOf(pageUrl)
        return try {
            val unquoted = if (rawJsResult.startsWith("\"") && rawJsResult.endsWith("\"")) {
                org.json.JSONTokener(rawJsResult).nextValue() as? String ?: return emptyList()
            } else rawJsResult
            val arr = JSONArray(unquoted)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val kRaw = o.optString("k")
                    if (kRaw == "meta") continue
                    val url = o.optString("u")
                    if (!url.startsWith("http")) continue
                    val k = when (kRaw) {
                        "v" -> MediaKind.VIDEO
                        "a" -> MediaKind.AUDIO
                        else -> MediaKind.IMAGE
                    }
                    val ext = extractExtension(url).ifBlank {
                        when (k) { MediaKind.VIDEO -> "mp4"; MediaKind.AUDIO -> "mp3"; MediaKind.IMAGE -> "jpg" }
                    }
                    val rawName = extractName(url, ext)
                    val niceName = friendlyName(rawName, ext, k, pageTitle)
                    val poster = o.optString("p").takeIf { it.startsWith("http") }.orEmpty()
                    add(
                        DetectedMedia(
                            url = url,
                            name = niceName,
                            extension = ext.uppercase(),
                            kind = k,
                            quality = formatQuality(k, o.optInt("w", 0), o.optInt("h", 0), url),
                            mimeType = mimeFor(ext, k),
                            referer = pageUrl,
                            origin = orig,
                            subtitle = if (niceName != rawName) rawName else "",
                            thumbnailUrl = poster,
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun extractExtension(url: String): String {
        val path = try { Uri.parse(url).path.orEmpty() } catch (_: Exception) { "" }
        val seg = path.substringAfterLast('/', "")
        val dot = seg.lastIndexOf('.')
        if (dot <= 0 || dot >= seg.lastIndex) return ""
        return seg.substring(dot + 1).lowercase().take(5)
    }

    private fun extractName(url: String, ext: String): String {
        val seg = try { Uri.parse(url).lastPathSegment.orEmpty() } catch (_: Exception) { "" }
        val clean = seg.substringBefore('?').substringBefore('#').trim()
        return if (clean.isNotEmpty()) clean else "archivo.$ext"
    }

    private fun formatQuality(kind: MediaKind, w: Int, h: Int, url: String): String {
        if (kind == MediaKind.VIDEO && h > 0) return "${h}p"
        if (kind == MediaKind.IMAGE && w > 0 && h > 0) return "${w}×${h}"
        return guessQualityFromUrl(url)
    }

    private fun guessQualityFromUrl(url: String): String {
        val m = Regex("""\b(2160|1440|1080|720|480|360)p\b""", RegexOption.IGNORE_CASE).find(url)
        return m?.value?.lowercase().orEmpty()
    }

    fun friendlyNamePublic(rawName: String, ext: String, kind: MediaKind, pageTitle: String): String =
        friendlyName(rawName, ext, kind, pageTitle)

    private fun friendlyName(rawName: String, ext: String, kind: MediaKind, pageTitle: String): String {
        val base = rawName.substringBeforeLast('.').lowercase()
        val isGeneric = kind != MediaKind.IMAGE && (
            GENERIC_NAMES.any { base == it || base.startsWith("$it-") || base.startsWith("${it}_") } ||
                base.length <= 4
            )
        val cleanTitle = pageTitle
            .replace(Regex("""[\\/:*?"<>|]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .take(70)
        if (isGeneric && cleanTitle.isNotEmpty()) {
            val outExt = if (ext == "m3u8") "mp4" else ext
            return "$cleanTitle.$outExt"
        }
        return rawName
    }

    private fun originOf(url: String): String {
        return try {
            val u = Uri.parse(url)
            if (!u.scheme.isNullOrBlank() && !u.host.isNullOrBlank()) "${u.scheme}://${u.host}" else ""
        } catch (_: Exception) {
            ""
        }
    }

    private fun mimeFor(ext: String, kind: MediaKind): String = when (ext) {
        "mp4", "m4v" -> "video/mp4"
        "webm" -> "video/webm"
        "mkv" -> "video/x-matroska"
        "m3u8" -> "application/vnd.apple.mpegurl"
        "mp3" -> "audio/mpeg"
        "m4a", "aac" -> "audio/mp4"
        "ogg", "opus" -> "audio/ogg"
        "wav" -> "audio/wav"
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        else -> when (kind) {
            MediaKind.VIDEO -> "video/*"
            MediaKind.AUDIO -> "audio/*"
            MediaKind.IMAGE -> "image/*"
        }
    }
}
