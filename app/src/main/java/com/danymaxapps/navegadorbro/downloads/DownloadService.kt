package com.danymaxapps.navegadorbro.downloads

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.danymaxapps.navegadorbro.MainActivity
import com.danymaxapps.navegadorbro.R
import com.danymaxapps.navegadorbro.i18n.BroI18n
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Foreground service that keeps active multi-thread downloads alive in the background
 * and shows live progress + completion notifications in the Android notification shade.
 */
class DownloadService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var lastNotifyMs = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannels(this)
        val repo = DownloadRepository.getInstance(applicationContext)
        serviceScope.launch {
            repo.items.collectLatest { list ->
                val active = list.filter { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED }
                if (active.isEmpty()) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                } else {
                    val now = System.currentTimeMillis()
                    if (now - lastNotifyMs >= 450L || lastNotifyMs == 0L) {
                        lastNotifyMs = now
                        updateForegroundNotification(active)
                    }
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_PAUSE_ALL) {
            DownloadRepository.getInstance(applicationContext).pauseAllActive()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val active = DownloadRepository.getInstance(applicationContext).items.value
            .filter { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED }
        if (active.isEmpty()) {
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildProgressNotification(active)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIF_ID_PROGRESS,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
                )
            } else {
                startForeground(NOTIF_ID_PROGRESS, notification)
            }
        } catch (e: Exception) {
            Log.w(TAG, "startForeground failed", e)
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun updateForegroundNotification(active: List<DownloadItem>) {
        if (!hasNotificationPermission(this)) return
        try {
            NotificationManagerCompat.from(this).notify(NOTIF_ID_PROGRESS, buildProgressNotification(active))
        } catch (e: Exception) {
            Log.w(TAG, "notify progress failed", e)
        }
    }

    private fun buildProgressNotification(active: List<DownloadItem>): Notification {
        val primary = active.firstOrNull { it.status == DownloadStatus.DOWNLOADING } ?: active.first()
        val totalSpeed = active.sumOf { it.speedBps }
        val title = if (active.size == 1) {
            primary.fileName
        } else {
            BroI18n.tr(
                "${active.size} descargas activas",
                "${active.size} active downloads",
                "${active.size} téléchargements actifs",
            )
        }

        val determinate = active.size == 1 && primary.totalBytes > 0L
        val pct = if (determinate) (primary.progress * 100f).toInt().coerceIn(0, 100) else 0
        val text = buildString {
            if (active.size == 1) {
                if (primary.status == DownloadStatus.QUEUED) {
                    append(primary.error.ifBlank { BroI18n.tr("Preparando descarga...", "Preparing download...", "Préparation...") })
                } else {
                    if (determinate) append("$pct% · ")
                    append(formatBytes(primary.downloadedBytes))
                    if (primary.totalBytes > 0L) append(" / ${formatBytes(primary.totalBytes)}")
                    if (totalSpeed > 0L) append(" · ${formatSpeed(totalSpeed)}")
                }
            } else {
                append(primary.fileName)
                if (totalSpeed > 0L) append(" · ${formatSpeed(totalSpeed)}")
            }
        }

        val openIntent = Intent(this, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val openPi = PendingIntent.getActivity(
            this,
            101,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val pauseIntent = Intent(this, DownloadService::class.java).apply { action = ACTION_PAUSE_ALL }
        val pausePi = PendingIntent.getService(
            this,
            102,
            pauseIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_PROGRESS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setProgress(100, pct, !determinate)
            .setContentIntent(openPi)
            .addAction(
                0,
                BroI18n.tr("Pausar", "Pause", "Pause"),
                pausePi,
            )
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    companion object {
        private const val TAG = "DownloadService"
        private const val ACTION_PAUSE_ALL = "com.danymaxapps.navegadorbro.action.PAUSE_ALL_DOWNLOADS"
        const val CHANNEL_PROGRESS = "bro_downloads_progress"
        const val CHANNEL_COMPLETE = "bro_downloads_complete"
        private const val NOTIF_ID_PROGRESS = 4101

        fun start(context: Context) {
            val appCtx = context.applicationContext
            ensureChannels(appCtx)
            val intent = Intent(appCtx, DownloadService::class.java)
            try {
                ContextCompat.startForegroundService(appCtx, intent)
            } catch (e: Exception) {
                Log.w(TAG, "Could not start DownloadService in foreground", e)
            }
        }

        fun notifyCompleted(context: Context, item: DownloadItem) {
            if (!item.notifyOnComplete) return
            val appCtx = context.applicationContext
            if (!hasNotificationPermission(appCtx)) return
            ensureChannels(appCtx)

            val openIntent = if (item.contentUri.isNotBlank()) {
                Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(Uri.parse(item.contentUri), item.mimeType.ifBlank { "*/*" })
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            } else {
                Intent(appCtx, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
            }
            val pi = PendingIntent.getActivity(
                appCtx,
                item.id.hashCode(),
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val folderLabel = if (item.subFolder.isBlank()) {
                "Download/Navegador Bro"
            } else {
                "Download/Navegador Bro/${item.subFolder}"
            }
            val sizeStr = if (item.totalBytes > 0L) " · ${formatBytes(item.totalBytes)}" else ""
            val notif = NotificationCompat.Builder(appCtx, CHANNEL_COMPLETE)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(BroI18n.tr("Descarga completada", "Download complete", "Téléchargement terminé"))
                .setContentText("${item.fileName}$sizeStr")
                .setSubText(folderLabel)
                .setAutoCancel(true)
                .setContentIntent(pi)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()

            try {
                NotificationManagerCompat.from(appCtx).notify(item.id.hashCode(), notif)
            } catch (e: Exception) {
                Log.w(TAG, "notifyCompleted failed", e)
            }
        }

        fun hasNotificationPermission(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            } else true
        }

        fun ensureChannels(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.getNotificationChannel(CHANNEL_PROGRESS) == null) {
                val progressCh = NotificationChannel(
                    CHANNEL_PROGRESS,
                    BroI18n.tr("Progreso de descargas", "Download progress", "Progression des téléchargements"),
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    setShowBadge(false)
                    enableVibration(false)
                }
                nm.createNotificationChannel(progressCh)
            }
            if (nm.getNotificationChannel(CHANNEL_COMPLETE) == null) {
                val completeCh = NotificationChannel(
                    CHANNEL_COMPLETE,
                    BroI18n.tr("Descargas completadas", "Completed downloads", "Téléchargements terminés"),
                    NotificationManager.IMPORTANCE_DEFAULT,
                )
                nm.createNotificationChannel(completeCh)
            }
        }
    }
}
