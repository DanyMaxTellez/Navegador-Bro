package com.danymaxapps.navegadorbro.cast

import android.content.Context
import android.net.wifi.WifiManager
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.URL
import java.util.Locale
import java.util.concurrent.TimeUnit

data class DlnaRenderer(
    val id: String,
    val name: String,
    val avTransportUrl: String,
    val renderingControlUrl: String?,
)

data class DlnaPlaybackStatus(
    val isPlaying: Boolean,
    val isBuffering: Boolean,
    val positionMs: Long,
    val durationMs: Long,
)

/**
 * Pure-Kotlin UPnP/DLNA SSDP discovery & SOAP control engine for Sony Bravia, Samsung, LG,
 * Kodi, VLC, and any DLNA MediaRenderer on the local Wi-Fi network (zero external libraries).
 */
class DlnaCastEngine(private val context: Context) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    suspend fun discover(timeoutMs: Long = 2800L): List<DlnaRenderer> = withContext(Dispatchers.IO) {
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val lock = runCatching { wifi?.createMulticastLock("bro_dlna_ssdp")?.apply { setReferenceCounted(false); acquire() } }.getOrNull()
        val locations = LinkedHashSet<String>()
        var socket: DatagramSocket? = null
        try {
            socket = DatagramSocket()
            socket.soTimeout = 450
            val group = InetAddress.getByName("239.255.255.250")
            val targets = listOf(
                "urn:schemas-upnp-org:device:MediaRenderer:1",
                "urn:schemas-upnp-org:service:AVTransport:1",
            )
            for (st in targets) {
                val msg = buildString {
                    append("M-SEARCH * HTTP/1.1\r\n")
                    append("HOST: 239.255.255.250:1900\r\n")
                    append("MAN: \"ssdp:discover\"\r\n")
                    append("MX: 2\r\n")
                    append("ST: $st\r\n\r\n")
                }.toByteArray(Charsets.UTF_8)
                val packet = DatagramPacket(msg, msg.size, group, 1900)
                runCatching { socket.send(packet) }
            }
            val deadline = System.currentTimeMillis() + timeoutMs
            val buf = ByteArray(4096)
            while (System.currentTimeMillis() < deadline) {
                val rx = DatagramPacket(buf, buf.size)
                try {
                    socket.receive(rx)
                    val text = String(rx.data, 0, rx.length, Charsets.UTF_8)
                    val loc = Regex("""(?im)^LOCATION:\s*(\S+)""").find(text)?.groupValues?.get(1)?.trim()
                    if (!loc.isNullOrBlank()) locations.add(loc)
                } catch (_: Exception) {
                    // socket timeout slice; keep listening until deadline
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "SSDP discovery error: ${e.message}")
        } finally {
            runCatching { socket?.close() }
            runCatching { if (lock?.isHeld == true) lock.release() }
        }

        val renderers = ArrayList<DlnaRenderer>()
        val seenIds = HashSet<String>()
        for (loc in locations) {
            fetchDeviceDescription(loc)?.let { r ->
                if (seenIds.add(r.id)) renderers.add(r)
            }
        }
        renderers
    }

    private fun fetchDeviceDescription(locationUrl: String): DlnaRenderer? {
        return try {
            val xml = http.newCall(Request.Builder().url(locationUrl).build()).execute().use { resp ->
                if (!resp.isSuccessful) return null
                resp.body?.string().orEmpty()
            }
            if (!xml.contains("AVTransport", ignoreCase = true)) return null
            val friendlyName = Regex("""<friendlyName>(.*?)</friendlyName>""", RegexOption.DOT_MATCHES_ALL)
                .find(xml)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() } ?: "Smart TV"
            val udn = Regex("""<UDN>(.*?)</UDN>""", RegexOption.DOT_MATCHES_ALL)
                .find(xml)?.groupValues?.get(1)?.trim().orEmpty().ifBlank { locationUrl }

            val base = URL(locationUrl)
            val serviceRegex = Regex("""<service>(.*?)</service>""", RegexOption.DOT_MATCHES_ALL)
            var avControl: String? = null
            var rcControl: String? = null
            for (m in serviceRegex.findAll(xml)) {
                val block = m.groupValues[1]
                val sType = Regex("""<serviceType>(.*?)</serviceType>""").find(block)?.groupValues?.get(1).orEmpty()
                val ctrl = Regex("""<controlURL>(.*?)</controlURL>""").find(block)?.groupValues?.get(1)?.trim().orEmpty()
                if (ctrl.isEmpty()) continue
                val abs = resolveControlUrl(base, ctrl)
                if (sType.contains("AVTransport", ignoreCase = true) && avControl == null) {
                    avControl = abs
                } else if (sType.contains("RenderingControl", ignoreCase = true) && rcControl == null) {
                    rcControl = abs
                }
            }
            val av = avControl ?: return null
            DlnaRenderer(id = "dlna:$udn", name = friendlyName, avTransportUrl = av, renderingControlUrl = rcControl)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun loadAndPlay(renderer: DlnaRenderer, mediaUrl: String, title: String, mimeType: String): Boolean =
        withContext(Dispatchers.IO) {
            val safeUrl = xmlEscape(mediaUrl)
            val safeTitle = xmlEscape(title.ifBlank { "Video" })
            val protocolMime = when {
                mediaUrl.substringBefore('?').endsWith(".m3u8", true) -> "application/vnd.apple.mpegurl"
                mimeType.isNotBlank() && !mimeType.equals("application/octet-stream", true) -> mimeType
                else -> "video/mp4"
            }
            val upnpClass = when {
                protocolMime.startsWith("audio/") -> "object.item.audioItem.musicTrack"
                protocolMime.startsWith("image/") -> "object.item.imageItem.photo"
                else -> "object.item.videoItem.movie"
            }
            val dlnaFlags = "DLNA.ORG_OP=01;DLNA.ORG_CI=0;DLNA.ORG_FLAGS=01700000000000000000000000000000"
            val didl = xmlEscape(
                """<DIDL-Lite xmlns="urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:upnp="urn:schemas-upnp-org:metadata-1-0/upnp/">""" +
                    """<item id="0" parentID="-1" restricted="1"><dc:title>$safeTitle</dc:title>""" +
                    """<upnp:class>$upnpClass</upnp:class>""" +
                    """<res protocolInfo="http-get:*:$protocolMime:$dlnaFlags">$safeUrl</res></item></DIDL-Lite>""",
            )
            // Stop previous playback cleanly first (Sony Bravia prefers Stop before SetAVTransportURI)
            soapCall(
                renderer.avTransportUrl,
                AV_TRANSPORT,
                "Stop",
                "<InstanceID>0</InstanceID>",
            )
            val setOk = soapCall(
                renderer.avTransportUrl,
                AV_TRANSPORT,
                "SetAVTransportURI",
                "<InstanceID>0</InstanceID><CurrentURI>$safeUrl</CurrentURI><CurrentURIMetaData>$didl</CurrentURIMetaData>",
            ) != null
            if (!setOk) return@withContext false
            kotlinx.coroutines.delay(250L)
            soapCall(
                renderer.avTransportUrl,
                AV_TRANSPORT,
                "Play",
                "<InstanceID>0</InstanceID><Speed>1</Speed>",
            ) != null
        }

    suspend fun play(renderer: DlnaRenderer): Boolean = withContext(Dispatchers.IO) {
        soapCall(renderer.avTransportUrl, AV_TRANSPORT, "Play", "<InstanceID>0</InstanceID><Speed>1</Speed>") != null
    }

    suspend fun pause(renderer: DlnaRenderer): Boolean = withContext(Dispatchers.IO) {
        soapCall(renderer.avTransportUrl, AV_TRANSPORT, "Pause", "<InstanceID>0</InstanceID>") != null
    }

    suspend fun stop(renderer: DlnaRenderer): Boolean = withContext(Dispatchers.IO) {
        soapCall(renderer.avTransportUrl, AV_TRANSPORT, "Stop", "<InstanceID>0</InstanceID>") != null
    }

    suspend fun seekTo(renderer: DlnaRenderer, positionMs: Long): Boolean = withContext(Dispatchers.IO) {
        val target = formatUpnpTime(positionMs.coerceAtLeast(0L))
        soapCall(
            renderer.avTransportUrl,
            AV_TRANSPORT,
            "Seek",
            "<InstanceID>0</InstanceID><Unit>REL_TIME</Unit><Target>$target</Target>",
        ) != null
    }

    suspend fun getStatus(renderer: DlnaRenderer): DlnaPlaybackStatus? = withContext(Dispatchers.IO) {
        val posXml = soapCall(renderer.avTransportUrl, AV_TRANSPORT, "GetPositionInfo", "<InstanceID>0</InstanceID>")
        val transXml = soapCall(renderer.avTransportUrl, AV_TRANSPORT, "GetTransportInfo", "<InstanceID>0</InstanceID>")
        if (posXml == null && transXml == null) return@withContext null
        val relTime = posXml?.let { extractTag(it, "RelTime") }.orEmpty()
        val trackDur = posXml?.let { extractTag(it, "TrackDuration") }.orEmpty()
        val state = transXml?.let { extractTag(it, "CurrentTransportState") }.orEmpty().uppercase(Locale.US)
        DlnaPlaybackStatus(
            isPlaying = state == "PLAYING",
            isBuffering = state == "TRANSITIONING",
            positionMs = parseUpnpTime(relTime),
            durationMs = parseUpnpTime(trackDur),
        )
    }

    suspend fun getVolume(renderer: DlnaRenderer): Int? = withContext(Dispatchers.IO) {
        val rc = renderer.renderingControlUrl ?: return@withContext null
        val xml = soapCall(rc, RENDERING_CONTROL, "GetVolume", "<InstanceID>0</InstanceID><Channel>Master</Channel>")
            ?: return@withContext null
        extractTag(xml, "CurrentVolume").toIntOrNull()?.coerceIn(0, 100)
    }

    suspend fun setVolume(renderer: DlnaRenderer, volumePercent: Int): Boolean = withContext(Dispatchers.IO) {
        val rc = renderer.renderingControlUrl ?: return@withContext false
        val vol = volumePercent.coerceIn(0, 100)
        soapCall(
            rc,
            RENDERING_CONTROL,
            "SetVolume",
            "<InstanceID>0</InstanceID><Channel>Master</Channel><DesiredVolume>$vol</DesiredVolume>",
        ) != null
    }

    suspend fun setMute(renderer: DlnaRenderer, muted: Boolean): Boolean = withContext(Dispatchers.IO) {
        val rc = renderer.renderingControlUrl ?: return@withContext false
        val flag = if (muted) "1" else "0"
        soapCall(
            rc,
            RENDERING_CONTROL,
            "SetMute",
            "<InstanceID>0</InstanceID><Channel>Master</Channel><DesiredMute>$flag</DesiredMute>",
        ) != null
    }

    private fun soapCall(controlUrl: String, serviceType: String, action: String, innerXml: String): String? {
        val envelope = """<?xml version="1.0" encoding="utf-8"?>""" +
            """<s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">""" +
            """<s:Body><u:$action xmlns:u="$serviceType">$innerXml</u:$action></s:Body></s:Envelope>"""
        val req = Request.Builder()
            .url(controlUrl)
            .header("SOAPACTION", "\"$serviceType#$action\"")
            .header("Content-Type", "text/xml; charset=\"utf-8\"")
            .post(envelope.toRequestBody("text/xml; charset=utf-8".toMediaType()))
            .build()
        return try {
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                resp.body?.string().orEmpty()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun extractTag(xml: String, tag: String): String =
        Regex("""<$tag>(.*?)</$tag>""", RegexOption.DOT_MATCHES_ALL).find(xml)?.groupValues?.get(1)?.trim().orEmpty()

    private fun resolveControlUrl(base: URL, ctrl: String): String =
        if (ctrl.startsWith("http://", true) || ctrl.startsWith("https://", true)) ctrl else URL(base, ctrl).toString()

    private fun xmlEscape(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun formatUpnpTime(ms: Long): String {
        val totalSec = ms / 1000L
        val h = totalSec / 3600L
        val m = (totalSec % 3600L) / 60L
        val s = totalSec % 60L
        return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
    }

    private fun parseUpnpTime(str: String): Long {
        val parts = str.substringBefore('.').split(':')
        if (parts.size != 3) return 0L
        val h = parts[0].toLongOrNull() ?: return 0L
        val m = parts[1].toLongOrNull() ?: return 0L
        val s = parts[2].toLongOrNull() ?: return 0L
        return ((h * 3600L) + (m * 60L) + s) * 1000L
    }

    companion object {
        private const val TAG = "DlnaCastEngine"
        private const val AV_TRANSPORT = "urn:schemas-upnp-org:service:AVTransport:1"
        private const val RENDERING_CONTROL = "urn:schemas-upnp-org:service:RenderingControl:1"
    }
}
