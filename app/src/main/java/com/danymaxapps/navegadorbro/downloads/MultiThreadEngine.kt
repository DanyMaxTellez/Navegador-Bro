package com.danymaxapps.navegadorbro.downloads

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
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicLongArray

/** 1DM-style parallel HTTP Range download engine using MediaStore (Google Play safe). */
class MultiThreadEngine(private val context: Context) {
    private val tmpDir = File(context.filesDir, "bro_dl_tmp").apply { mkdirs() }
    private val hls = HlsDownloader()

    companion object {
        private const val IO_BUFFER_BYTES = 64 * 1024
        private val SEGMENT_RETRY_DELAYS_MS = longArrayOf(1500L, 3000L)
    }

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
            item = item.copy(status = DownloadStatus.DOWNLOADING, error = "", retryableFailure = false)
            onUpdate(item)
            item = hls.download(item, partFile, onUpdate)
            val finalName = if (item.fileName.endsWith(".m3u8", true)) item.fileName.dropLast(5) + ".mp4" else item.fileName
            val hlsFolder = item.subFolder.ifBlank { DownloadCategory.VIDEOS.folderName }
            val savedUri = publishToDownloads(partFile, finalName, "video/mp4", hlsFolder)
            partFile.delete()
            return@withContext item.copy(
                fileName = finalName,
                mimeType = "video/mp4",
                subFolder = hlsFolder,
                status = DownloadStatus.COMPLETED,
                speedBps = 0L,
                contentUri = savedUri,
                error = "",
                retryableFailure = false,
                autoResume = false,
            )
        }

        // 1. Probe file size and Range support if not yet probed
        if (item.totalBytes <= 0L || (item.resumable && item.segments.isEmpty())) {
            val probe = probeUrl(item)
            val count = if (probe.resumable && probe.totalBytes > 0L) smartThreads(probe.totalBytes, item.threads) else 1
            val segs = if (probe.resumable && probe.totalBytes > 0L) buildSegments(probe.totalBytes, count) else emptyList()
            item = item.copy(
                totalBytes = probe.totalBytes,
                resumable = probe.resumable,
                segments = segs,
                status = DownloadStatus.DOWNLOADING,
                error = "",
                retryableFailure = false,
            )
            onUpdate(item)
        } else {
            item = item.copy(status = DownloadStatus.DOWNLOADING, error = "", retryableFailure = false)
            onUpdate(item)
        }

        // 2. Download either multi-threaded (Range) or single stream (with automatic fallback if server ignores Range)
        if (item.resumable && item.segments.isNotEmpty() && item.totalBytes > 0L) {
            item = try {
                downloadMultiSegment(item, partFile, onUpdate)
            } catch (_: RangeNotSupportedException) {
                partFile.delete()
                val fallback = item.copy(resumable = false, segments = emptyList(), downloadedBytes = 0L, speedBps = 0L)
                onUpdate(fallback)
                downloadSingleStream(fallback, partFile, onUpdate)
            }
        } else {
            item = downloadSingleStream(item, partFile, onUpdate)
        }
        kotlinx.coroutines.currentCoroutineContext().ensureActive()

        // 2.5. Final integrity verification before publishing to MediaStore
        if (item.totalBytes > 0L && (item.downloadedBytes != item.totalBytes || partFile.length() != item.totalBytes)) {
            throw IOException("Descarga incompleta (${item.downloadedBytes}/${item.totalBytes} bytes)")
        }

        // 3. Publish finished file into Downloads via MediaStore (API 29+) or FileProvider (API 26-28)
        val savedUri = publishToDownloads(partFile, item.fileName, item.mimeType, item.subFolder)
        partFile.delete()
        item.copy(
            status = DownloadStatus.COMPLETED,
            downloadedBytes = if (item.totalBytes > 0L) item.totalBytes else item.downloadedBytes,
            speedBps = 0L,
            contentUri = savedUri,
            cookie = "",
            error = "",
            retryableFailure = false,
            autoResume = false,
        )
    }

    private suspend fun downloadMultiSegment(
        initialItem: DownloadItem,
        partFile: File,
        onUpdate: (DownloadItem) -> Unit,
    ): DownloadItem = coroutineScope {
        val partMissingOrMismatched = !partFile.exists() || partFile.length() != initialItem.totalBytes
        val item = if (partMissingOrMismatched && initialItem.segments.any { it.downloadedBytes > 0L }) {
            initialItem.copy(
                downloadedBytes = 0L,
                segments = initialItem.segments.map { it.copy(downloadedBytes = 0L) },
            )
        } else {
            initialItem
        }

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

        var raf: RandomAccessFile? = null
        var channel: java.nio.channels.FileChannel? = null
        try {
            raf = RandomAccessFile(partFile, "rw")
            if (raf.length() != item.totalBytes) raf.setLength(item.totalBytes)
            channel = raf.channel
            val ch = channel
            item.segments.mapIndexed { idx, seg ->
                async(Dispatchers.IO) {
                    var written = seg.downloadedBytes
                    if (written >= seg.length) return@async
                    val buf = ByteArray(IO_BUFFER_BYTES)
                    var attempt = 0
                    while (isActive && written < seg.length) {
                        try {
                            val startFrom = seg.startByte + written
                            openResp(item, "bytes=$startFrom-${seg.endByte}").use { resp ->
                                val ok200 = resp.code == 200 && item.segments.size == 1 && startFrom == 0L
                                if (resp.code == 200 && item.segments.size > 1) {
                                    throw RangeNotSupportedException()
                                }
                                if (resp.code != 206 && !ok200) throw HttpStatusException(resp.code)
                                resp.body?.byteStream()?.use { input ->
                                    while (isActive && written < seg.length) {
                                        val remaining = (seg.length - written).coerceAtMost(buf.size.toLong()).toInt()
                                        val n = input.read(buf, 0, remaining)
                                        if (n < 0) break
                                        val pos = seg.startByte + written
                                        val bb = ByteBuffer.wrap(buf, 0, n)
                                        var offset = 0
                                        while (bb.hasRemaining()) {
                                            offset += ch.write(bb, pos + offset)
                                        }
                                        written += n
                                        progressArr.set(idx, written)
                                        maybeEmit()
                                    }
                                }
                                coroutineContext.ensureActive()
                            }
                            if (written < seg.length) {
                                throw IOException("Segmento incompleto ($written/${seg.length})")
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: RangeNotSupportedException) {
                            throw e
                        } catch (e: Exception) {
                            if (attempt < SEGMENT_RETRY_DELAYS_MS.size && isTransientDownloadError(e)) {
                                delay(SEGMENT_RETRY_DELAYS_MS[attempt])
                                attempt++
                            } else {
                                throw e
                            }
                        }
                    }
                }
            }.awaitAll()
            coroutineContext.ensureActive()
            maybeEmit(force = true)
            val finalSegs = item.segments.mapIndexed { i, s -> s.copy(downloadedBytes = progressArr.get(i)) }
            item.copy(downloadedBytes = finalSegs.sumOf { it.downloadedBytes }, segments = finalSegs)
        } catch (e: CancellationException) {
            maybeEmit(force = true)
            throw e
        } finally {
            try { channel?.close() } catch (_: Exception) {}
            try { raf?.close() } catch (_: Exception) {}
        }
    }

    private suspend fun downloadSingleStream(
        item: DownloadItem,
        partFile: File,
        onUpdate: (DownloadItem) -> Unit,
    ): DownloadItem = withContext(Dispatchers.IO) {
        openResp(item, null).use { resp ->
            if (!resp.isSuccessful) throw HttpStatusException(resp.code)
            val expectedTotal = item.totalBytes.takeIf { it > 0L } ?: (resp.body?.contentLength() ?: -1L)
            var done = 0L
            var lastMs = System.currentTimeMillis()
            var lastBytes = 0L
            val buf = ByteArray(IO_BUFFER_BYTES)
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
                            onUpdate(item.copy(totalBytes = expectedTotal, downloadedBytes = done, speedBps = speed, status = DownloadStatus.DOWNLOADING))
                        }
                    }
                }
            }
            coroutineContext.ensureActive()
            if (expectedTotal > 0L && done < expectedTotal) {
                throw IOException("Descarga incompleta ($done/$expectedTotal bytes)")
            }
            item.copy(totalBytes = expectedTotal, downloadedBytes = done)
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

    private fun publishToDownloads(partFile: File, fileName: String, mimeType: String, subFolder: String = ""): String {
        val safeName = File(fileName).name.ifBlank { "download_${System.currentTimeMillis()}.bin" }
        val cleanSub = subFolder.trim().replace(Regex("[^A-Za-z0-9 _-]"), "").trim()
        val relPath = if (cleanSub.isEmpty()) {
            "${Environment.DIRECTORY_DOWNLOADS}/Navegador Bro"
        } else {
            "${Environment.DIRECTORY_DOWNLOADS}/Navegador Bro/$cleanSub"
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType.ifBlank { "application/octet-stream" })
                put(MediaStore.Downloads.RELATIVE_PATH, relPath)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("MediaStore insert failed")
            try {
                val out = resolver.openOutputStream(uri) ?: throw java.io.IOException("Unable to open MediaStore output stream")
                out.use { output -> FileInputStream(partFile).use { it.copyTo(output) } }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                return uri.toString()
            } catch (t: Throwable) {
                runCatching { resolver.delete(uri, null, null) }
                throw t
            }
        } else {
            val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
            val folderPath = if (cleanSub.isEmpty()) "Navegador Bro" else "Navegador Bro/$cleanSub"
            val dir = File(baseDir, folderPath).apply { mkdirs() }
            val dest = File(dir, safeName)
            partFile.copyTo(dest, overwrite = true)
            return androidx.core.content.FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                dest,
            ).toString()
        }
    }
}
