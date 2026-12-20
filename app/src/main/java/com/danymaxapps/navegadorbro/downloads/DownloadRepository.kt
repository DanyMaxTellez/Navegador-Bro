package com.danymaxapps.navegadorbro.downloads

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.widget.Toast
import com.danymaxapps.navegadorbro.i18n.BroI18n
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import java.io.File
import java.util.concurrent.ConcurrentHashMap

class DownloadRepository private constructor(context: Context) {
    private val appCtx = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val engine = MultiThreadEngine(appCtx)
    private val storeFile = File(appCtx.filesDir, "bro_downloads.json")
    private val jobs = ConcurrentHashMap<String, Job>()
    private val deletedIds = ConcurrentHashMap.newKeySet<String>()

    private val _items = MutableStateFlow(loadInitial())
    val items: StateFlow<List<DownloadItem>> = _items.asStateFlow()

    init {
        registerNetworkCallback()
        // Auto-resume downloads that were active when the process was previously killed
        _items.value.filter { it.autoResume && it.status == DownloadStatus.PAUSED }.forEach { item ->
            upsert(item.copy(status = DownloadStatus.QUEUED, error = "", autoResume = false), saveDisk = true, allowInsert = false)
            startJob(item.id)
        }
    }

    private fun registerNetworkCallback() {
        try {
            val cm = appCtx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    val caps = cm.getNetworkCapabilities(network)
                    if (caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == false) return
                    resumeNetworkFailedDownloads()
                }
            })
        } catch (e: Exception) {
            Log.w(TAG, "registerDefaultNetworkCallback failed", e)
        }
    }

    private fun resumeNetworkFailedDownloads() {
        _items.value
            .filter { it.status == DownloadStatus.FAILED && it.retryableFailure && it.id !in deletedIds && !jobs.containsKey(it.id) }
            .forEach { item ->
                upsert(item.copy(status = DownloadStatus.QUEUED, error = "", retryableFailure = false), saveDisk = true, allowInsert = false)
                startJob(item.id)
            }
    }

    private fun loadInitial(): List<DownloadItem> {
        return try {
            if (!storeFile.exists()) return emptyList()
            val arr = JSONArray(storeFile.readText())
            List(arr.length()) { DownloadItem.fromJson(arr.getJSONObject(it)) }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load downloads store", e)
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
        val trimmedUrl = url.trim()
        // Avoid spawning duplicate active downloads for the exact same URL
        val existingActive = _items.value.firstOrNull {
            it.url == trimmedUrl && (it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.DOWNLOADING)
        }
        if (existingActive != null) return existingActive

        val cleanName = fileNameOverride.trim().ifBlank { URLUtil.guessFileName(trimmedUrl, contentDisposition, mimeType) }
        val cookie = if (isIncognito) {
            ""
        } else {
            try { CookieManager.getInstance().getCookie(trimmedUrl).orEmpty() } catch (_: Exception) { "" }
        }
        val item = DownloadItem(
            id = "dl_${System.nanoTime()}",
            url = trimmedUrl,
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
        upsert(cur.copy(status = DownloadStatus.PAUSED, speedBps = 0L, error = "", retryableFailure = false, autoResume = false), saveDisk = true, allowInsert = false)
    }

    fun resume(id: String) {
        if (id in deletedIds) return
        val cur = _items.value.firstOrNull { it.id == id } ?: return
        if (cur.status == DownloadStatus.DOWNLOADING) return
        val restartingFromZero = !cur.resumable && cur.downloadedBytes > 0L
        val next = if (restartingFromZero) {
            cur.copy(status = DownloadStatus.QUEUED, downloadedBytes = 0L, error = "", retryableFailure = false)
        } else {
            cur.copy(status = DownloadStatus.QUEUED, error = "", retryableFailure = false)
        }
        if (restartingFromZero) {
            mainHandler.post {
                Toast.makeText(
                    appCtx,
                    BroI18n.tr(
                        "El servidor no admite reanudación · Reiniciando desde 0%",
                        "Server does not support resume · Restarting from 0%",
                        "Reprise non prise en charge · Redémarrage à 0 %",
                    ),
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
        upsert(next, saveDisk = true, allowInsert = false)
        startJob(id)
    }

    fun delete(id: String, deleteFile: Boolean = false) {
        deletedIds.add(id)
        val runningJob = jobs.remove(id)
        runningJob?.cancel()
        var target: DownloadItem? = null
        var updated: List<DownloadItem> = emptyList()
        synchronized(this) {
            target = _items.value.firstOrNull { it.id == id }
            updated = _items.value.filterNot { it.id == id }
            _items.value = updated
        }
        persist(updated)
        val fileUri = if (deleteFile) target?.contentUri.orEmpty() else ""
        scope.launch {
            try { runningJob?.join() } catch (_: Exception) {}
            engine.cleanupTemp(id)
            if (fileUri.isNotBlank()) {
                try {
                    appCtx.contentResolver.delete(Uri.parse(fileUri), null, null)
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to delete file from storage: $fileUri", e)
                }
            }
        }
    }

    fun deleteBatch(ids: Collection<String>, deleteFiles: Boolean = false) {
        val idSet = ids.toSet()
        if (idSet.isEmpty()) return
        val runningJobs = ArrayList<Pair<String, Job>>()
        for (id in idSet) {
            deletedIds.add(id)
            val j = jobs.remove(id)
            j?.cancel()
            if (j != null) runningJobs.add(id to j)
        }
        var targets: List<DownloadItem> = emptyList()
        var updated: List<DownloadItem> = emptyList()
        synchronized(this) {
            targets = _items.value.filter { it.id in idSet }
            updated = _items.value.filterNot { it.id in idSet }
            _items.value = updated
        }
        persist(updated)
        val fileUris = if (deleteFiles) targets.mapNotNull { it.contentUri.takeIf(String::isNotBlank) } else emptyList()
        scope.launch {
            for ((_, j) in runningJobs) {
                try { j.join() } catch (_: Exception) {}
            }
            for (id in idSet) {
                engine.cleanupTemp(id)
            }
            for (uriStr in fileUris) {
                try {
                    appCtx.contentResolver.delete(Uri.parse(uriStr), null, null)
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to delete file from storage: $uriStr", e)
                }
            }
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
            try {
                var attempt = 0
                while (true) {
                    if (id in deletedIds) return@launch
                    val startItem = _items.value.firstOrNull { it.id == id } ?: return@launch
                    try {
                        val done = engine.runDownload(startItem) { progressItem ->
                            upsert(progressItem, saveDisk = false, allowInsert = false)
                        }
                        upsert(done, saveDisk = true, allowInsert = false)
                        return@launch
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (id in deletedIds) return@launch
                        val transient = isTransientDownloadError(e)
                        if (transient && attempt < RETRY_DELAYS_MS.size) {
                            val nextRetry = attempt + 1
                            val totalRetries = RETRY_DELAYS_MS.size
                            val cur = _items.value.firstOrNull { it.id == id } ?: startItem
                            upsert(
                                cur.copy(
                                    status = DownloadStatus.QUEUED,
                                    speedBps = 0L,
                                    error = BroI18n.tr(
                                        "Reintentando $nextRetry/$totalRetries...",
                                        "Retrying $nextRetry/$totalRetries...",
                                        "Nouvel essai $nextRetry/$totalRetries...",
                                    ),
                                    retryableFailure = true,
                                ),
                                saveDisk = true,
                                allowInsert = false,
                            )
                            delay(RETRY_DELAYS_MS[attempt])
                            attempt++
                        } else {
                            Log.w(TAG, "Download failed ($id, transient=$transient)", e)
                            val cur = _items.value.firstOrNull { it.id == id } ?: startItem
                            upsert(
                                cur.copy(
                                    status = DownloadStatus.FAILED,
                                    speedBps = 0L,
                                    error = e.message ?: BroI18n.tr("Error de red", "Network error", "Erreur réseau"),
                                    retryableFailure = transient,
                                ),
                                saveDisk = true,
                                allowInsert = false,
                            )
                            return@launch
                        }
                    }
                }
            } catch (_: CancellationException) {
                if (id !in deletedIds) {
                    val cur = _items.value.firstOrNull { it.id == id }
                    if (cur != null && cur.status != DownloadStatus.COMPLETED) {
                        upsert(cur.copy(status = DownloadStatus.PAUSED, speedBps = 0L, error = "", retryableFailure = false), saveDisk = true, allowInsert = false)
                    }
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
            } catch (e: Exception) {
                Log.w(TAG, "Failed to persist downloads", e)
            }
        }
    }

    companion object {
        private const val TAG = "DownloadRepository"
        private val RETRY_DELAYS_MS = longArrayOf(2_000L, 5_000L, 15_000L, 30_000L, 30_000L)

        @Volatile
        private var instance: DownloadRepository? = null

        fun getInstance(context: Context): DownloadRepository =
            instance ?: synchronized(this) {
                instance ?: DownloadRepository(context.applicationContext).also { instance = it }
            }
    }
}
