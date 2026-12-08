package com.DanyMax.navegador.bro.downloads

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicLongArray

/** 1DM-style parallel HTTP Range download engine using MediaStore (Google Play safe). */
class MultiThreadEngine(private val context: Context) {
    private val tmpDir = File(context.filesDir, "bro_dl_tmp").apply { mkdirs() }
    private val hls = HlsDownloader()

    fun tempFileFor(id: String): File = File(tmpDir, "$id.part")

    fun cleanupTemp(id: String) {
        tempFileFor(id).delete()
        File(tmpDir, "${id}_hls").deleteRecursively()
    }

    suspend fun runDownload(
        initial: DownloadItem,
        onUpdate: (DownloadItem) -> Unit,
    ): DownloadItem = withContext(Dispatchers.IO) {
        val partFile = tempFileFor(initial.id)
        var item = initial

        // 0. HLS (.m3u8) stream path -> parallel segment download
        if (isHls(item)) {
            item = item.copy(status = DownloadStatus.DOWNLOADING, error = "")
            onUpdate(item)
            item = hls.download(item, partFile, onUpdate)
            val finalName = if (item.fileName.endsWith(".m3u8", true)) item.fileName.dropLast(5) + ".mp4" else item.fileName
            val savedUri = publishToDownloads(partFile, finalName, "video/mp4")
            partFile.delete()
            return@withContext item.copy(
                fileName = finalName,
                mimeType = "video/mp4",
                status = DownloadStatus.COMPLETED,
                speedBps = 0L,
                contentUri = savedUri,
                error = "",
            )
        }

        // 1. Probe file size and Range support if not yet probed
        if (item.totalBytes <= 0L || item.segments.isEmpty()) {
            val probe = probeUrl(item)
            val count = if (probe.resumable && probe.totalBytes > 0L) smartThreads(probe.totalBytes, item.threads) else 1
            val segs = if (probe.resumable && probe.totalBytes > 0L) buildSegments(probe.totalBytes, count) else emptyList()
            item = item.copy(
                totalBytes = probe.totalBytes,
                resumable = probe.resumable,
                segments = segs,
                status = DownloadStatus.DOWNLOADING,
                error = "",
            )
            onUpdate(item)
        } else {
            item = item.copy(status = DownloadStatus.DOWNLOADING, error = "")
            onUpdate(item)
        }

        // 2. Download either multi-threaded (Range) or single stream
        if (item.resumable && item.segments.isNotEmpty() && item.totalBytes > 0L) {
            item = downloadMultiSegment(item, partFile, onUpdate)
        } else {
            item = downloadSingleStream(item, partFile, onUpdate)
        }

        // 3. Publish finished file into public Downloads/Navegador Bro via MediaStore
        val savedUri = publishToDownloads(partFile, item.fileName, item.mimeType)
        partFile.delete()
        item.copy(
            status = DownloadStatus.COMPLETED,
            downloadedBytes = if (item.totalBytes > 0L) item.totalBytes else item.downloadedBytes,
            speedBps = 0L,
            contentUri = savedUri,
            error = "",
        )
    }

    private suspend fun downloadMultiSegment(
        item: DownloadItem,
        partFile: File,
        onUpdate: (DownloadItem) -> Unit,
    ): DownloadItem = coroutineScope {
        val raf = RandomAccessFile(partFile, "rw")
        if (raf.length() != item.totalBytes) raf.setLength(item.totalBytes)
        val channel = raf.channel
        val progressArr = AtomicLongArray(item.segments.size)
        item.segments.forEachIndexed { idx, s -> progressArr.set(idx, s.downloadedBytes) }

        var lastReportMs = System.currentTimeMillis()
        var lastTotal = item.segments.sumOf { it.downloadedBytes }
        val reportLock = Any()

        fun maybeEmit(force: Boolean = false) {
            val now = System.currentTimeMillis()
            synchronized(reportLock) {
                if (!force && now - lastReportMs < 350L) return
                val dt = (now - lastReportMs).coerceAtLeast(1L)
                val segs = item.segments.mapIndexed { i, s -> s.copy(downloadedBytes = progressArr.get(i)) }
                val totalDone = segs.sumOf { it.downloadedBytes }
                val speed = ((totalDone - lastTotal) * 1000L / dt).coerceAtLeast(0L)
                lastReportMs = now
                lastTotal = totalDone
                onUpdate(item.copy(downloadedBytes = totalDone, speedBps = speed, segments = segs, status = DownloadStatus.DOWNLOADING))
            }
        }

        try {
            item.segments.mapIndexed { idx, seg ->
                async(Dispatchers.IO) {
                    if (seg.isComplete) return@async
                    val startFrom = seg.startByte + seg.downloadedBytes
                    openResp(item, "bytes=$startFrom-${seg.endByte}").use { resp ->
                        if (resp.code != 206 && resp.code != 200) throw IllegalStateException("HTTP ${resp.code}")
                        val buf = ByteArray(32 * 1024)
                        var written = seg.downloadedBytes
                        resp.body?.byteStream()?.use { input ->
                            while (isActive) {
                                val n = input.read(buf)
                                if (n < 0) break
                                val pos = seg.startByte + written
                                val bb = ByteBuffer.wrap(buf, 0, n)
                                var offset = 0
                                while (bb.hasRemaining()) {
                                    offset += channel.write(bb, pos + offset)
                                }
                                written += n
                                progressArr.set(idx, written)
                                maybeEmit()
                            }
                        }
                    }
                }
            }.awaitAll()
            maybeEmit(force = true)
            val finalSegs = item.segments.mapIndexed { i, s -> s.copy(downloadedBytes = progressArr.get(i)) }
            item.copy(downloadedBytes = finalSegs.sumOf { it.downloadedBytes }, segments = finalSegs)
        } catch (e: CancellationException) {
            maybeEmit(force = true)
            throw e
        } finally {
            try { channel.close() } catch (_: Exception) {}
            try { raf.close() } catch (_: Exception) {}
        }
    }

    private suspend fun downloadSingleStream(
        item: DownloadItem,
        partFile: File,
        onUpdate: (DownloadItem) -> Unit,
    ): DownloadItem = withContext(Dispatchers.IO) {
        openResp(item, null).use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            var done = 0L
            var lastMs = System.currentTimeMillis()
            var lastBytes = 0L
            val buf = ByteArray(32 * 1024)
            resp.body?.byteStream()?.use { input ->
                partFile.outputStream().use { out ->
                    while (isActive) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        val now = System.currentTimeMillis()
                        if (now - lastMs >= 350L) {
                            val speed = ((done - lastBytes) * 1000L / (now - lastMs).coerceAtLeast(1L)).coerceAtLeast(0L)
                            lastMs = now; lastBytes = done
                            onUpdate(item.copy(downloadedBytes = done, speedBps = speed, status = DownloadStatus.DOWNLOADING))
                        }
                    }
                }
            }
            item.copy(downloadedBytes = done)
        }
    }

    private data class ProbeResult(val totalBytes: Long, val resumable: Boolean)

    private fun probeUrl(item: DownloadItem): ProbeResult {
        return try {
            openResp(item, "bytes=0-0").use { resp ->
                val cr = resp.header("Content-Range")
                if (resp.code == 206 && cr != null && cr.contains("/")) {
                    val total = cr.substringAfter("/").toLongOrNull() ?: -1L
                    ProbeResult(total, total > 0L)
                } else {
                    val len = resp.body?.contentLength() ?: -1L
                    val acceptRanges = resp.header("Accept-Ranges")?.equals("bytes", true) == true
                    ProbeResult(len, acceptRanges && len > 0L)
                }
            }
        } catch (_: Exception) {
            ProbeResult(-1L, false)
        }
    }

    private fun isHls(item: DownloadItem): Boolean =
        item.url.substringBefore('?').lowercase().endsWith(".m3u8") ||
            item.mimeType.contains("mpegurl", ignoreCase = true)

    private fun openResp(item: DownloadItem, range: String?) =
        HttpHelper.executeWithFallback(item.url, item.userAgent, item.cookie, item.referer, item.origin, range, item.extraHeaders).first

    private fun smartThreads(totalBytes: Long, maxThreads: Int): Int {
        val mb = 1024L * 1024L
        val chosen = when {
            totalBytes < 2 * mb -> 1
            totalBytes < 20 * mb -> 2
            totalBytes < 100 * mb -> 4
            else -> 8
        }
        return chosen.coerceIn(1, maxThreads.coerceIn(1, 16))
    }

    private fun buildSegments(total: Long, count: Int): List<SegmentState> {
        val chunk = total / count
        return List(count) { i ->
            val start = i * chunk
            val end = if (i == count - 1) total - 1 else (start + chunk - 1)
            SegmentState(i, start, end, 0L)
        }
    }

    private fun publishToDownloads(partFile: File, fileName: String, mimeType: String): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType.ifBlank { "application/octet-stream" })
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Navegador Bro")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("MediaStore insert failed")
            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(partFile).use { it.copyTo(out) }
            }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            return uri.toString()
        } else {
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Navegador Bro").apply { mkdirs() }
            val dest = File(dir, fileName)
            partFile.copyTo(dest, overwrite = true)
            return Uri.fromFile(dest).toString()
        }
    }
}
