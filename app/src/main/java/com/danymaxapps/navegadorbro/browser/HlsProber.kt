package com.danymaxapps.navegadorbro.browser

import com.danymaxapps.navegadorbro.downloads.HttpHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.net.URL
import java.util.Collections

/**
 * Lightweight background prober for HLS (.m3u8) master playlists.
 * Extracts real video resolutions (1080p, 720p, 480p, etc.) and registers each variant
 * so the Media Sniffer displays exact qualities alongside format chips.
 */
object HlsProber {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val probedUrls = Collections.synchronizedSet(mutableSetOf<String>())

    fun clear() {
        probedUrls.clear()
    }

    fun probeAsync(media: DetectedMedia, userAgent: String, tab: BrowserTab, force: Boolean = false) {
        if (!media.url.substringBefore('?').endsWith(".m3u8", ignoreCase = true)) return
        val isIncognito = tab.isIncognito
        val gen = tab.navigationGen
        if (!isIncognito) {
            if (probedUrls.size > 200) probedUrls.clear()
            if (!force && !probedUrls.add(media.url)) return
        }

        scope.launch {
            try {
                val (resp, winning) = HttpHelper.executeWithFallback(
                    url = media.url,
                    userAgent = userAgent,
                    cookie = "",
                    referer = media.referer,
                    origin = media.origin,
                    allowDefaultCookieJar = !isIncognito,
                )
                val text = resp.use { r ->
                    if (!r.isSuccessful) {
                        if (!isIncognito) probedUrls.remove(media.url)
                        return@launch
                    }
                    r.body?.string().orEmpty()
                }

                if (gen != tab.navigationGen) return@launch
                if (!text.contains("#EXT-X-STREAM-INF")) return@launch
                val variants = parseMasterVariants(media.url, text)
                if (variants.isEmpty()) return@launch

                val maxLabel = variants.maxByOrNull { it.height * 10_000_000L + it.bandwidth }?.label.orEmpty()
                if (maxLabel.isNotBlank()) {
                    tab.addOrUpdateMedia(
                        media.copy(
                            quality = "$maxLabel · Auto",
                            referer = winning.referer,
                            origin = winning.origin,
                        ),
                        gen,
                    )
                }

                for (v in variants) {
                    val segName = v.url.substringBefore('?').substringAfterLast('/').ifBlank { "stream.m3u8" }
                    tab.addOrUpdateMedia(
                        DetectedMedia(
                            url = v.url,
                            name = media.name,
                            extension = "M3U8",
                            kind = MediaKind.VIDEO,
                            quality = v.label,
                            mimeType = "application/vnd.apple.mpegurl",
                            referer = winning.referer,
                            origin = winning.origin,
                            subtitle = segName,
                        ),
                        gen,
                    )
                }
            } catch (_: Exception) {
                if (!isIncognito) probedUrls.remove(media.url)
            }
        }
    }

    internal data class Variant(val url: String, val height: Int, val bandwidth: Long, val label: String)

    internal fun parseMasterVariants(baseUrl: String, m3u8: String): List<Variant> {
        val lines = m3u8.lines().map { it.trim() }
        val out = mutableListOf<Variant>()
        var i = 0
        while (i < lines.size) {
            val l = lines[i]
            if (l.startsWith("#EXT-X-STREAM-INF")) {
                val res = Regex("""RESOLUTION=(\d+)x(\d+)""", RegexOption.IGNORE_CASE).find(l)
                val w = res?.groupValues?.get(1)?.toIntOrNull() ?: 0
                val h = res?.groupValues?.get(2)?.toIntOrNull() ?: 0
                val bw = Regex("""BANDWIDTH=(\d+)""", RegexOption.IGNORE_CASE).find(l)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
                val next = lines.drop(i + 1).firstOrNull { it.isNotEmpty() && !it.startsWith("#") }
                if (next != null) {
                    val resolved = if (next.startsWith("http://") || next.startsWith("https://")) next else URL(URL(baseUrl), next).toString()
                    val label = when {
                        h > 0 -> "${h}p"
                        w > 0 -> "${w}w"
                        bw >= 1_000_000L -> String.format(java.util.Locale.US, "%.1f Mbps", bw / 1_000_000.0)
                        bw > 0L -> "${bw / 1000} kbps"
                        else -> ""
                    }
                    out.add(Variant(resolved, h, bw, label))
                }
            }
            i++
        }
        return out
    }
}
