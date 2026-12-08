package com.DanyMax.navegador.bro.downloads

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.widget.Toast
import com.DanyMax.navegador.bro.i18n.BroI18n
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import java.io.File
import java.util.concurrent.ConcurrentHashMap

class DownloadRepository(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val engine = MultiThreadEngine(context)
    private val storeFile = File(context.filesDir, "bro_downloads.json")
    private val jobs = ConcurrentHashMap<String, Job>()
    private val deletedIds = ConcurrentHashMap.newKeySet<String>()

    private val _items = MutableStateFlow(loadInitial())
    val items: StateFlow<List<DownloadItem>> = _items.asStateFlow()

    private fun loadInitial(): List<DownloadItem> {
        return try {
            if (!storeFile.exists()) return emptyList()
            val arr = JSONArray(storeFile.readText())
            List(arr.length()) { DownloadItem.fromJson(arr.getJSONObject(it)) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun enqueue(
        url: String,
        userAgent: String = "",
        contentDisposition: String = "",
        mimeType: String = "application/octet-stream",
        threads: Int = 8,
        fileNameOverride: String = "",
        referer: String = "",
        origin: String = "",
        extraHeaders: Map<String, String> = emptyMap(),
        isIncognito: Boolean = false,
    ): DownloadItem {
        val cleanName = fileNameOverride.trim().ifBlank { URLUtil.guessFileName(url, contentDisposition, mimeType) }
        val cookie = if (isIncognito) {
            ""
        } else {
            try { CookieManager.getInstance().getCookie(url).orEmpty() } catch (_: Exception) { "" }
        }
        val item = DownloadItem(
            id = "dl_${System.nanoTime()}",
            url = url.trim(),
            fileName = cleanName,
            mimeType = mimeType.ifBlank { "application/octet-stream" },
            userAgent = userAgent,
            cookie = cookie,
            referer = referer,
            origin = origin,
            extraHeaders = extraHeaders,
            threads = threads.coerceIn(1, 16),
            status = DownloadStatus.QUEUED,
        )
        upsert(item, saveDisk = true, allowInsert = true)
        startJob(item.id)
        return item
    }

    fun pause(id: String) {
        jobs.remove(id)?.cancel()
        val cur = _items.value.firstOrNull { it.id == id } ?: return
        upsert(cur.copy(status = DownloadStatus.PAUSED, speedBps = 0L), saveDisk = true, allowInsert = false)
    }

    fun resume(id: String) {
        if (id in deletedIds) return
        val cur = _items.value.firstOrNull { it.id == id } ?: return
        if (cur.status == DownloadStatus.DOWNLOADING) return
        upsert(cur.copy(status = DownloadStatus.QUEUED, error = ""), saveDisk = true, allowInsert = false)
        startJob(id)
    }

    fun delete(id: String) {
        deletedIds.add(id)
        val runningJob = jobs.remove(id)
        runningJob?.cancel()
        var updated: List<DownloadItem> = emptyList()
        synchronized(this) {
            updated = _items.value.filterNot { it.id == id }
            _items.value = updated
        }
        persist(updated)
        scope.launch {
            try { runningJob?.join() } catch (_: Exception) {}
            engine.cleanupTemp(id)
        }
    }

    fun openFile(ctx: Context, item: DownloadItem) {
        if (item.contentUri.isBlank()) {
            Toast.makeText(ctx, BroI18n.tr("Archivo no disponible", "File unavailable", "Fichier indisponible"), Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse(item.contentUri), item.mimeType.ifBlank { "*/*" })
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            ctx.startActivity(Intent.createChooser(intent, BroI18n.tr("Abrir con", "Open with", "Ouvrir avec")))
        } catch (_: Exception) {
            Toast.makeText(ctx, BroI18n.tr("No hay aplicación para abrir este archivo", "No app available to open this file", "Aucune application pour ouvrir ce fichier"), Toast.LENGTH_SHORT).show()
        }
    }

    private fun startJob(id: String) {
        jobs.remove(id)?.cancel()
        val job = scope.launch {
            val currentJob = coroutineContext[Job]
            val startItem = _items.value.firstOrNull { it.id == id } ?: return@launch
            try {
                val done = engine.runDownload(startItem) { progressItem ->
                    upsert(progressItem, saveDisk = false, allowInsert = false)
                }
                upsert(done, saveDisk = true, allowInsert = false)
            } catch (_: CancellationException) {
                if (id !in deletedIds) {
                    val cur = _items.value.firstOrNull { it.id == id }
                    if (cur != null && cur.status != DownloadStatus.COMPLETED) {
                        upsert(cur.copy(status = DownloadStatus.PAUSED, speedBps = 0L), saveDisk = true, allowInsert = false)
                    }
                }
            } catch (e: Exception) {
                if (id !in deletedIds) {
                    val cur = _items.value.firstOrNull { it.id == id } ?: startItem
                    upsert(
                        cur.copy(
                            status = DownloadStatus.FAILED,
                            speedBps = 0L,
                            error = e.message ?: BroI18n.tr("Error de red", "Network error", "Erreur réseau"),
                        ),
                        saveDisk = true,
                        allowInsert = false,
                    )
                }
            } finally {
                if (currentJob != null) {
                    jobs.remove(id, currentJob)
                } else {
                    jobs.remove(id)
                }
            }
        }
        jobs[id] = job
    }

    private fun upsert(item: DownloadItem, saveDisk: Boolean = true, allowInsert: Boolean = true) {
        if (item.id in deletedIds) return
        var snapshot: List<DownloadItem>? = null
        synchronized(this) {
            if (item.id in deletedIds) return
            val list = _items.value
            val exists = list.any { it.id == item.id }
            if (!exists && !allowInsert) return
            val next = if (exists) {
                list.map { if (it.id == item.id) item else it }
            } else {
                listOf(item) + list
            }
            _items.value = next
            snapshot = next
        }
        if (saveDisk) snapshot?.let { persist(it) }
    }

    private fun persist(list: List<DownloadItem>) {
        synchronized(storeFile) {
            try {
                val arr = JSONArray()
                list.forEach { arr.put(it.toJson()) }
                val tmp = File(storeFile.parentFile, "bro_downloads.tmp")
                tmp.writeText(arr.toString())
                if (!tmp.renameTo(storeFile)) storeFile.writeText(arr.toString())
            } catch (_: Exception) {}
        }
    }
}
