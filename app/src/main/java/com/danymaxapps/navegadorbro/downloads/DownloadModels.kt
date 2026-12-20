package com.danymaxapps.navegadorbro.downloads

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

enum class DownloadStatus { QUEUED, DOWNLOADING, PAUSED, COMPLETED, FAILED }

class HttpStatusException(val code: Int, message: String = "HTTP $code") : IOException(message)
class RangeNotSupportedException : IOException("Range not supported")

fun isTransientDownloadError(t: Throwable): Boolean {
    if (t is HttpStatusException) {
        return t.code == 408 || t.code == 429 || t.code in 500..599
    }
    if (t is RangeNotSupportedException) return false
    if (t is IOException) return true
    val msg = t.message.orEmpty()
    if (msg.startsWith("HTTP ")) {
        val code = msg.removePrefix("HTTP ").trim().toIntOrNull()
        if (code != null) return code == 408 || code == 429 || code in 500..599
    }
    return false
}

data class SegmentState(
    val index: Int,
    val startByte: Long,
    val endByte: Long,
    val downloadedBytes: Long = 0L,
) {
    val length: Long get() = (endByte - startByte + 1L).coerceAtLeast(0L)
    val isComplete: Boolean get() = length > 0 && downloadedBytes >= length
    val progress: Float get() = if (length <= 0L) 0f else (downloadedBytes.toFloat() / length).coerceIn(0f, 1f)

    fun toJson(): JSONObject = JSONObject().apply {
        put("i", index); put("s", startByte); put("e", endByte); put("d", downloadedBytes)
    }

    companion object {
        fun fromJson(j: JSONObject) = SegmentState(j.optInt("i"), j.optLong("s"), j.optLong("e"), j.optLong("d"))
    }
}

data class DownloadItem(
    val id: String,
    val url: String,
    val fileName: String,
    val mimeType: String = "application/octet-stream",
    val userAgent: String = "",
    val cookie: String = "",
    val referer: String = "",
    val origin: String = "",
    val extraHeaders: Map<String, String> = emptyMap(),
    val totalBytes: Long = -1L,
    val downloadedBytes: Long = 0L,
    val speedBps: Long = 0L,
    val threads: Int = 8,
    val resumable: Boolean = false,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val segments: List<SegmentState> = emptyList(),
    val contentUri: String = "",
    val error: String = "",
    val retryableFailure: Boolean = false,
    val autoResume: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
) {
    val progress: Float
        get() = if (totalBytes <= 0L) 0f else (downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f)

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("url", url); put("name", fileName); put("mime", mimeType)
        put("ua", userAgent); put("cookie", cookie); put("ref", referer); put("orig", origin)
        put("hdrs", JSONObject(extraHeaders))
        put("total", totalBytes); put("done", downloadedBytes); put("threads", threads)
        put("resumable", resumable); put("status", status.name); put("uri", contentUri)
        put("err", error); put("retryable", retryableFailure); put("at", createdAt)
        val arr = JSONArray()
        segments.forEach { arr.put(it.toJson()) }
        put("segs", arr)
    }

    companion object {
        fun fromJson(j: JSONObject): DownloadItem {
            val segsArr = j.optJSONArray("segs")
            val segs = if (segsArr != null) List(segsArr.length()) { SegmentState.fromJson(segsArr.getJSONObject(it)) } else emptyList()
            val hdrsObj = j.optJSONObject("hdrs")
            val hdrs = buildMap {
                if (hdrsObj != null) {
                    val keys = hdrsObj.keys()
                    while (keys.hasNext()) { val k = keys.next(); put(k, hdrsObj.optString(k)) }
                }
            }
            val rawStatus = try { DownloadStatus.valueOf(j.optString("status", "PAUSED")) } catch (_: Exception) { DownloadStatus.PAUSED }
            val wasActive = rawStatus == DownloadStatus.DOWNLOADING || rawStatus == DownloadStatus.QUEUED
            val restoredStatus = if (wasActive) DownloadStatus.PAUSED else rawStatus
            return DownloadItem(
                id = j.optString("id"),
                url = j.optString("url"),
                fileName = j.optString("name"),
                mimeType = j.optString("mime", "application/octet-stream"),
                userAgent = j.optString("ua"),
                cookie = j.optString("cookie"),
                referer = j.optString("ref"),
                origin = j.optString("orig"),
                extraHeaders = hdrs,
                totalBytes = j.optLong("total", -1L),
                downloadedBytes = j.optLong("done", 0L),
                threads = j.optInt("threads", 8),
                resumable = j.optBoolean("resumable", false),
                status = restoredStatus,
                segments = segs,
                contentUri = j.optString("uri"),
                error = j.optString("err"),
                retryableFailure = j.optBoolean("retryable", false),
                autoResume = wasActive,
                createdAt = j.optLong("at", System.currentTimeMillis()),
            )
        }
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes < 0) return "?"
    val units = arrayOf("B", "KB", "MB", "GB")
    var v = bytes.toDouble()
    var i = 0
    while (v >= 1024 && i < units.lastIndex) { v /= 1024; i++ }
    return if (i == 0) "${v.toLong()} B" else "%.1f %s".format(v, units[i])
}

fun formatSpeed(bps: Long): String = if (bps <= 0L) "" else "${formatBytes(bps)}/s"
