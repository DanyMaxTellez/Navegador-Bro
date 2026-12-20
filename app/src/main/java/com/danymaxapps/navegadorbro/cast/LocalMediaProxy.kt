package com.danymaxapps.navegadorbro.cast

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Base64
import android.util.Log
import com.danymaxapps.navegadorbro.browser.DetectedMedia
import com.danymaxapps.navegadorbro.downloads.HttpHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URL

/**
 * Lightweight local HTTP media proxy bound to the phone's active Wi-Fi IPv4 address.
 * Forwards Referer, Origin, User-Agent, and Cookies with automatic 403 fallback,
 * adds CORS + Private Network Access headers required by modern Chromecast receivers,
 * adds DLNA Streaming headers required by Sony Bravia / Smart TVs, and preserves real
 * segment extensions (.m3u8, .ts, .m4s, .mp4) when rewriting HLS playlists.
 */
class LocalMediaProxy(context: Context) {
    private val appContext = context.applicationContext
    private var serverSocket: ServerSocket? = null
    private var scope: CoroutineScope? = null

    @Volatile private var targetMedia: DetectedMedia? = null
    @Volatile private var targetUa: String = ""
    @Volatile private var targetIncognito: Boolean = false
    @Volatile private var activeReferer: String = ""
    @Volatile private var activeOrigin: String = ""
    @Volatile private var activeCookie: String = ""

    fun start(media: DetectedMedia, userAgent: String, isIncognito: Boolean): String? {
        stop()
        val ip = findLocalWifiIpv4(appContext) ?: return null
        val ss = runCatching {
            ServerSocket(0).apply { reuseAddress = true }
        }.getOrNull() ?: return null
        serverSocket = ss
        targetMedia = media
        targetUa = userAgent
        targetIncognito = isIncognito
        activeReferer = media.referer
        activeOrigin = media.origin
        activeCookie = if (!isIncognito) {
            runCatching { android.webkit.CookieManager.getInstance().getCookie(media.url) }.getOrNull().orEmpty()
        } else ""

        val s = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope = s
        s.launch {
            while (isActive && !ss.isClosed) {
                val clientSock = try { ss.accept() } catch (_: Exception) { break }
                launch { handleClient(clientSock, ip, ss.localPort) }
            }
        }

        val ext = when {
            isHlsMedia(media) -> "m3u8"
            media.extension.isNotBlank() -> media.extension.lowercase()
            else -> "mp4"
        }
        return "http://$ip:${ss.localPort}/media.$ext"
    }

    private fun isHlsMedia(media: DetectedMedia): Boolean =
        media.extension.equals("m3u8", ignoreCase = true) ||
            media.mimeType.contains("mpegurl", ignoreCase = true) ||
            media.url.substringBefore('?').endsWith(".m3u8", ignoreCase = true)

    fun stop() {
        runCatching { serverSocket?.close() }
        serverSocket = null
        scope?.cancel()
        scope = null
        targetMedia = null
    }

    private fun handleClient(sock: Socket, hostIp: String, port: Int) {
        sock.use { s ->
            runCatching {
                s.soTimeout = 25_000
                s.tcpNoDelay = true
            }
            try {
                val input = BufferedInputStream(s.getInputStream())
                val out = BufferedOutputStream(s.getOutputStream(), 64 * 1024)
                val reqLines = readHeaderLines(input)
                if (reqLines.isEmpty()) return
                val firstParts = reqLines[0].split(' ')
                if (firstParts.size < 2) return
                val method = firstParts[0].uppercase()
                val rawPath = firstParts[1]
                val headers = HashMap<String, String>()
                for (i in 1 until reqLines.size) {
                    val colon = reqLines[i].indexOf(':')
                    if (colon > 0) {
                        headers[reqLines[i].substring(0, colon).trim().lowercase()] =
                            reqLines[i].substring(colon + 1).trim()
                    }
                }

                if (method == "OPTIONS") {
                    writeSimpleResponse(out, "204 No Content", "text/plain", ByteArray(0))
                    return
                }

                val media = targetMedia ?: run {
                    writeSimpleResponse(out, "404 Not Found", "text/plain", ByteArray(0))
                    return
                }

                val isSegmentReq = rawPath.startsWith("/seg") && rawPath.contains("?u=")
                val upstreamUrl = if (isSegmentReq) {
                    val encoded = rawPath.substringAfter("?u=").substringBefore('&')
                    String(Base64.decode(encoded, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING), Charsets.UTF_8)
                } else {
                    media.url
                }

                val isPlaylist = (!isSegmentReq && isHlsMedia(media)) ||
                    upstreamUrl.substringBefore('?').endsWith(".m3u8", ignoreCase = true) ||
                    rawPath.substringBefore('?').endsWith(".m3u8", ignoreCase = true)
                val rangeHeader = headers["range"]

                if (isPlaylist) {
                    servePlaylist(out, upstreamUrl, hostIp, port, method == "HEAD")
                } else {
                    serveBinaryStream(out, upstreamUrl, rangeHeader, media.mimeType, method == "HEAD")
                }
            } catch (e: Exception) {
                Log.d(TAG, "Client stream ended: ${e.message}")
            }
        }
    }

    private fun servePlaylist(
        out: BufferedOutputStream,
        playlistUrl: String,
        hostIp: String,
        port: Int,
        headOnly: Boolean,
    ) {
        val (resp, win) = HttpHelper.executeWithFallback(
            url = playlistUrl,
            userAgent = targetUa,
            cookie = activeCookie,
            referer = activeReferer,
            origin = activeOrigin,
            extraHeaders = targetMedia?.extraHeaders.orEmpty(),
            allowDefaultCookieJar = !targetIncognito,
        )
        val bodyText = resp.use { r ->
            if (!r.isSuccessful) {
                writeSimpleResponse(out, "${r.code} Error", "text/plain", ByteArray(0))
                return
            }
            r.body?.string().orEmpty()
        }
        activeReferer = win.referer
        activeOrigin = win.origin

        val base = URL(playlistUrl)
        val proxyBase = "http://$hostIp:$port"
        val rewritten = rewriteM3u8(bodyText, base, proxyBase).toByteArray(Charsets.UTF_8)
        val hdr = buildString {
            append("HTTP/1.1 200 OK\r\n")
            append("Content-Type: application/vnd.apple.mpegurl\r\n")
            append("Content-Length: ${rewritten.size}\r\n")
            appendCommonHeaders()
            append("Cache-Control: no-cache\r\n")
            append("Connection: close\r\n\r\n")
        }
        out.write(hdr.toByteArray(Charsets.US_ASCII))
        if (!headOnly) out.write(rewritten)
        out.flush()
    }

    private fun serveBinaryStream(
        out: BufferedOutputStream,
        upstreamUrl: String,
        rangeHeader: String?,
        fallbackMime: String,
        headOnly: Boolean,
    ) {
        val (resp, win) = HttpHelper.executeWithFallback(
            url = upstreamUrl,
            userAgent = targetUa,
            cookie = activeCookie,
            referer = activeReferer,
            origin = activeOrigin,
            range = rangeHeader,
            extraHeaders = targetMedia?.extraHeaders.orEmpty(),
            allowDefaultCookieJar = !targetIncognito,
        )
        activeReferer = win.referer
        activeOrigin = win.origin

        resp.use { r ->
            val statusLine = when (r.code) {
                200 -> "200 OK"
                206 -> "206 Partial Content"
                416 -> "416 Range Not Satisfiable"
                else -> "${r.code} ${r.message.ifBlank { "Error" }}"
            }
            val rawCt = r.header("Content-Type")?.substringBefore(';')?.trim().orEmpty()
            val ct = normalizeMime(rawCt, upstreamUrl, fallbackMime)
            val cl = r.header("Content-Length")?.takeIf { it.isNotBlank() && it != "-1" }
            val cr = r.header("Content-Range")
            val ar = r.header("Accept-Ranges") ?: "bytes"
            val useChunked = !headOnly && r.isSuccessful && cl == null

            val hdr = buildString {
                append("HTTP/1.1 $statusLine\r\n")
                append("Content-Type: $ct\r\n")
                if (cl != null) {
                    append("Content-Length: $cl\r\n")
                } else if (useChunked) {
                    append("Transfer-Encoding: chunked\r\n")
                }
                if (!cr.isNullOrBlank()) append("Content-Range: $cr\r\n")
                append("Accept-Ranges: $ar\r\n")
                appendCommonHeaders()
                append("Connection: close\r\n\r\n")
            }
            out.write(hdr.toByteArray(Charsets.US_ASCII))
            if (!headOnly && r.isSuccessful) {
                val stream = r.body?.byteStream()
                if (stream != null) {
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = stream.read(buf)
                        if (n <= 0) break
                        if (useChunked) {
                            out.write("${Integer.toHexString(n)}\r\n".toByteArray(Charsets.US_ASCII))
                            out.write(buf, 0, n)
                            out.write("\r\n".toByteArray(Charsets.US_ASCII))
                        } else {
                            out.write(buf, 0, n)
                        }
                    }
                    if (useChunked) {
                        out.write("0\r\n\r\n".toByteArray(Charsets.US_ASCII))
                    }
                }
            }
            out.flush()
        }
    }

    private fun StringBuilder.appendCommonHeaders() {
        append("Access-Control-Allow-Origin: *\r\n")
        append("Access-Control-Allow-Private-Network: true\r\n")
        append("Access-Control-Allow-Methods: GET, HEAD, OPTIONS\r\n")
        append("Access-Control-Allow-Headers: *\r\n")
        append("Access-Control-Expose-Headers: Content-Length, Content-Range, Accept-Ranges, Content-Type\r\n")
        append("transferMode.dlna.org: Streaming\r\n")
        append("contentFeatures.dlna.org: DLNA.ORG_OP=01;DLNA.ORG_CI=0;DLNA.ORG_FLAGS=01700000000000000000000000000000\r\n")
    }

    private fun normalizeMime(rawCt: String, url: String, fallbackMime: String): String {
        val lower = rawCt.lowercase()
        val isGeneric = lower.isEmpty() ||
            lower == "application/octet-stream" ||
            lower == "binary/octet-stream" ||
            lower == "text/plain"
        if (!isGeneric) return rawCt
        val path = url.substringBefore('?').lowercase()
        return when {
            path.endsWith(".m3u8") -> "application/vnd.apple.mpegurl"
            path.endsWith(".ts") -> "video/mp2t"
            path.endsWith(".m4s") || path.endsWith(".mp4") || path.endsWith(".m4v") -> "video/mp4"
            path.endsWith(".webm") -> "video/webm"
            path.endsWith(".mkv") -> "video/x-matroska"
            path.endsWith(".mp3") -> "audio/mpeg"
            path.endsWith(".aac") || path.endsWith(".m4a") -> "audio/mp4"
            fallbackMime.isNotBlank() && !fallbackMime.equals("application/octet-stream", true) -> fallbackMime
            else -> "video/mp4"
        }
    }

    private fun rewriteM3u8(raw: String, base: URL, proxyBase: String): String {
        val sb = StringBuilder(raw.length + 512)
        val uriRegex = Regex("""URI="([^"]+)"""")
        for (line in raw.lineSequence()) {
            val t = line.trim()
            when {
                t.isEmpty() -> sb.append('\n')
                t.startsWith("#") -> {
                    val replaced = uriRegex.replace(t) { m ->
                        val abs = resolveUrl(base, m.groupValues[1])
                        """URI="${proxyUrlFor(proxyBase, abs)}""""
                    }
                    sb.append(replaced).append('\n')
                }
                else -> {
                    val abs = resolveUrl(base, t)
                    sb.append(proxyUrlFor(proxyBase, abs)).append('\n')
                }
            }
        }
        return sb.toString()
    }

    private fun proxyUrlFor(proxyBase: String, absUrl: String): String {
        val b64 = Base64.encodeToString(absUrl.toByteArray(Charsets.UTF_8), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        val path = absUrl.substringBefore('?').lowercase()
        val ext = when {
            path.endsWith(".m3u8") -> ".m3u8"
            path.endsWith(".ts") -> ".ts"
            path.endsWith(".m4s") -> ".m4s"
            path.endsWith(".mp4") -> ".mp4"
            path.endsWith(".aac") -> ".aac"
            path.endsWith(".key") -> ".key"
            else -> ".ts"
        }
        return "$proxyBase/seg$ext?u=$b64"
    }

    private fun resolveUrl(base: URL, ref: String): String =
        if (ref.startsWith("http://", true) || ref.startsWith("https://", true)) ref else URL(base, ref).toString()

    private fun readHeaderLines(input: BufferedInputStream): List<String> {
        val lines = ArrayList<String>(16)
        val buf = ByteArrayOutputStream(256)
        while (true) {
            val b = input.read()
            if (b < 0) break
            if (b == '\n'.code) {
                val line = buf.toString("ISO-8859-1").trimEnd('\r')
                buf.reset()
                if (line.isEmpty()) break
                lines.add(line)
                if (lines.size > 64) break
            } else {
                buf.write(b)
            }
        }
        return lines
    }

    private fun writeSimpleResponse(out: BufferedOutputStream, status: String, contentType: String, body: ByteArray) {
        val hdr = buildString {
            append("HTTP/1.1 $status\r\n")
            append("Content-Type: $contentType\r\n")
            append("Content-Length: ${body.size}\r\n")
            appendCommonHeaders()
            append("Connection: close\r\n\r\n")
        }
        out.write(hdr.toByteArray(Charsets.US_ASCII))
        if (body.isNotEmpty()) out.write(body)
        out.flush()
    }

    companion object {
        private const val TAG = "LocalMediaProxy"

        fun findLocalWifiIpv4(context: Context): String? {
            // 1. Prefer the active Wi-Fi network's IPv4 address from ConnectivityManager (avoids VPN/cellular IPs)
            runCatching {
                val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                val active = cm?.activeNetwork
                val caps = active?.let { cm.getNetworkCapabilities(it) }
                if (caps != null && (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))) {
                    val lp = cm.getLinkProperties(active)
                    lp?.linkAddresses?.forEach { la ->
                        val addr = la.address
                        if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                            return addr.hostAddress
                        }
                    }
                }
            }
            // 2. Fallback to NetworkInterface scan, preferring wlan/eth and skipping tun/rmnet/cellular
            return try {
                val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
                var fallback: String? = null
                for (ni in interfaces) {
                    if (!ni.isUp || ni.isLoopback || ni.isVirtual) continue
                    val name = ni.name.lowercase()
                    if (name.startsWith("tun") || name.startsWith("rmnet") || name.startsWith("ccmni") || name.startsWith("ppp")) continue
                    for (addr in ni.inetAddresses) {
                        if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                            val ip = addr.hostAddress ?: continue
                            if (name.startsWith("wlan") || name.startsWith("eth") || name.startsWith("ap")) {
                                return ip
                            }
                            if (fallback == null) fallback = ip
                        }
                    }
                }
                fallback
            } catch (_: Exception) {
                null
            }
        }
    }
}
