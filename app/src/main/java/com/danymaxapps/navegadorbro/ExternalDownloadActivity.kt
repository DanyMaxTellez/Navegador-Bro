package com.danymaxapps.navegadorbro

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import com.danymaxapps.navegadorbro.downloads.DownloadRepository
import com.danymaxapps.navegadorbro.downloads.DownloadService
import com.danymaxapps.navegadorbro.i18n.BroI18n
import com.danymaxapps.navegadorbro.theme.NavegadorBroTheme
import com.danymaxapps.navegadorbro.ui.DownloadConfirmDialog
import com.danymaxapps.navegadorbro.ui.PendingDownloadRequest

/**
 * Translucent floating Activity that lets Navegador Bro act as an external download manager
 * from any other browser or app via Share ("Descargar con Navegador Bro") or direct file links.
 */
class ExternalDownloadActivity : ComponentActivity() {
    private val notifPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* non-blocking: download already starts */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val url = extractDownloadUrl(intent)
        if (url.isNullOrBlank()) {
            Toast.makeText(
                this,
                BroI18n.tr("No se encontró un enlace descargable", "No downloadable link found", "Aucun lien téléchargeable"),
                Toast.LENGTH_SHORT,
            ).show()
            finish()
            return
        }

        val mime = intent?.type?.takeIf { it.isNotBlank() && it != "text/plain" } ?: "application/octet-stream"
        val downloadsRepo = DownloadRepository.getInstance(applicationContext)
        val request = PendingDownloadRequest(
            url = url,
            mimeType = mime,
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !DownloadService.hasNotificationPermission(this)) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            NavegadorBroTheme {
                DownloadConfirmDialog(
                    request = request,
                    downloadsRepo = downloadsRepo,
                    onDismiss = { finish() },
                    onConfirm = { opts ->
                        val item = downloadsRepo.enqueue(
                            url = request.url,
                            mimeType = request.mimeType,
                            fileNameOverride = opts.fileName,
                            subFolder = opts.subFolder,
                            wifiOnly = opts.wifiOnly,
                            notifyOnComplete = opts.notifyOnComplete,
                        )
                        val msg = if (opts.wifiOnly && !downloadsRepo.isOnWifi()) {
                            BroI18n.tr(
                                "${item.fileName} en espera de Wi-Fi",
                                "${item.fileName} waiting for Wi-Fi",
                                "${item.fileName} en attente du Wi-Fi",
                            )
                        } else {
                            BroI18n.tr(
                                "Descargando ${item.fileName}",
                                "Downloading ${item.fileName}",
                                "Téléchargement de ${item.fileName}",
                            )
                        }
                        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                        finish()
                    },
                )
            }
        }
    }

    private fun extractDownloadUrl(intent: Intent?): String? {
        if (intent == null) return null
        val raw = when (intent.action) {
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
            Intent.ACTION_VIEW -> intent.dataString
            else -> intent.dataString ?: intent.getStringExtra(Intent.EXTRA_TEXT)
        }?.trim() ?: return null

        val match = Regex("https?://\\S+", RegexOption.IGNORE_CASE).find(raw)
        return match?.value?.trimEnd('.', ',', ';', ')', ']', '"', '\'')
    }
}
