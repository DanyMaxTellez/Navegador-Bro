package com.danymaxapps.navegadorbro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danymaxapps.navegadorbro.data.BroReleaseInfo
import com.danymaxapps.navegadorbro.data.BroUpdateManager
import com.danymaxapps.navegadorbro.downloads.formatBytes
import com.danymaxapps.navegadorbro.i18n.BroI18n
import com.danymaxapps.navegadorbro.theme.BroColors
import com.danymaxapps.navegadorbro.theme.BroDimens
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun BroUpdateDialog(
    release: BroReleaseInfo,
    currentVersion: String,
    onDismiss: () -> Unit,
    onIgnoreVersion: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var downloading by remember(release.tagName) { mutableStateOf(false) }
    var progress by remember(release.tagName) { mutableFloatStateOf(0f) }
    var downloadedApk by remember(release.tagName) { mutableStateOf<File?>(null) }
    var errorMsg by remember(release.tagName) { mutableStateOf<String?>(null) }
    var needsInstallPermission by remember(release.tagName) { mutableStateOf(false) }

    fun triggerInstall(apk: File) {
        if (!BroUpdateManager.canInstallPackages(ctx)) {
            needsInstallPermission = true
            BroUpdateManager.openInstallPermissionSettings(ctx)
        } else {
            needsInstallPermission = false
            val launched = BroUpdateManager.launchInstaller(ctx, apk)
            if (!launched) {
                errorMsg = BroI18n.tr(
                    "No se pudo abrir el instalador del sistema",
                    "Could not open system installer",
                    "Impossible d'ouvrir l'installateur système",
                )
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!downloading) onDismiss() },
        containerColor = BroColors.DialogBg,
        titleContentColor = Color.White,
        textContentColor = Color(0xFFCBD5E1),
        shape = RoundedCornerShape(BroDimens.DialogRadius),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = BroColors.AccentCyan, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        BroI18n.tr("Actualización disponible", "Update available", "Mise à jour disponible"),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp,
                    )
                    Text(
                        "v$currentVersion → v${release.versionName}" +
                            if (release.apkSizeBytes > 0L) " · ${formatBytes(release.apkSizeBytes)}" else "",
                        color = BroColors.AccentCyan,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (release.notes.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 180.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(BroColors.SurfaceDark)
                            .border(1.dp, BroColors.DockBorder, RoundedCornerShape(14.dp))
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp),
                    ) {
                        Text(
                            text = release.notes,
                            color = Color(0xFFE2E8F0),
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = BroColors.SuccessGreen, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        BroI18n.tr(
                            "Verificación de firma digital y paquete antes de instalar",
                            "Digital signature & package verified before installing",
                            "Signature numérique et paquet vérifiés avant l'installation",
                        ),
                        color = BroColors.TextMuted,
                        fontSize = 11.5.sp,
                    )
                }

                if (downloading) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LinearProgressIndicator(
                            progress = { progress },
                            color = BroColors.AccentCyan,
                            trackColor = Color(0x33FFFFFF),
                            drawStopIndicator = {},
                            gapSize = 0.dp,
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        )
                        Text(
                            BroI18n.tr(
                                "Descargando y verificando... ${(progress * 100).toInt()}%",
                                "Downloading & verifying... ${(progress * 100).toInt()}%",
                                "Téléchargement et vérification... ${(progress * 100).toInt()}%",
                            ),
                            color = BroColors.AccentCyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                if (needsInstallPermission) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(BroColors.WarningAmber.copy(alpha = 0.16f))
                            .border(1.dp, BroColors.WarningAmber.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                            .padding(10.dp),
                    ) {
                        Text(
                            BroI18n.tr(
                                "Activa «Permitir desde esta fuente» en Ajustes y vuelve aquí para pulsar «Instalar ahora».",
                                "Enable «Allow from this source» in Settings, then return and tap «Install now».",
                                "Activez «Autoriser depuis cette source» dans les paramètres puis touchez «Installer».",
                            ),
                            color = Color(0xFFFDE68A),
                            fontSize = 12.sp,
                            lineHeight = 16.5.sp,
                        )
                    }
                }

                if (!errorMsg.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(BroColors.DangerRed.copy(alpha = 0.16f))
                            .border(1.dp, BroColors.DangerRed.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                            .padding(10.dp),
                    ) {
                        Text(
                            errorMsg ?: "",
                            color = Color(0xFFFCA5A5),
                            fontSize = 12.sp,
                            lineHeight = 16.5.sp,
                        )
                    }
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!downloading && downloadedApk == null) {
                    TextButton(onClick = onIgnoreVersion) {
                        Text(
                            BroI18n.tr("Omitir", "Skip", "Ignorer"),
                            color = BroColors.TextMuted,
                            fontSize = 13.sp,
                        )
                    }
                }
                TextButton(enabled = !downloading, onClick = onDismiss) {
                    Text(
                        BroI18n.tr("Más tarde", "Later", "Plus tard"),
                        color = BroColors.TextMuted,
                        fontSize = 13.sp,
                    )
                }
            }
        },
        confirmButton = {
            val readyApk = downloadedApk
            TextButton(
                enabled = !downloading,
                onClick = {
                    if (readyApk != null && readyApk.exists()) {
                        triggerInstall(readyApk)
                    } else {
                        errorMsg = null
                        needsInstallPermission = false
                        downloading = true
                        progress = 0f
                        scope.launch {
                            val res = BroUpdateManager.downloadAndVerifyApk(ctx, release) { p ->
                                progress = p
                            }
                            downloading = false
                            res.onSuccess { apk ->
                                downloadedApk = apk
                                triggerInstall(apk)
                            }.onFailure { err ->
                                errorMsg = err.message ?: BroI18n.tr("Error al descargar", "Download failed", "Échec")
                            }
                        }
                    }
                },
            ) {
                Text(
                    text = if (readyApk != null) {
                        BroI18n.tr("Instalar ahora", "Install now", "Installer")
                    } else {
                        BroI18n.tr("Actualizar", "Update", "Mettre à jour")
                    },
                    color = if (downloading) BroColors.TextMuted else BroColors.AccentCyan,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        },
    )
}
