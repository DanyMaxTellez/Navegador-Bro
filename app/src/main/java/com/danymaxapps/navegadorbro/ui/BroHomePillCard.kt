package com.danymaxapps.navegadorbro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danymaxapps.navegadorbro.downloads.DownloadItem
import com.danymaxapps.navegadorbro.downloads.DownloadStatus
import com.danymaxapps.navegadorbro.downloads.formatBytes
import com.danymaxapps.navegadorbro.i18n.BroI18n

@Composable
internal fun ExpandedBroPillCard(
    activeDownload: DownloadItem?,
    activeDownloadsCount: Int,
    incognitoMode: Boolean,
    shieldEnabled: Boolean,
    isTtsSpeaking: Boolean,
    onCollapse: () -> Unit,
    onStopTts: () -> Unit,
    onPauseDownload: (String) -> Unit,
    onResumeDownload: (String) -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenHistory: () -> Unit,
    onToggleIncognito: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenShield: () -> Unit,
    onOpenBroAi: () -> Unit,
    onOpenWallpaper: () -> Unit,
    onBurnSession: () -> Unit,
) {
    val cardShape = RoundedCornerShape(24.dp)
    val borderColor = if (incognitoMode) Color(0x99A855F7) else Color(0x5538BDF8)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(16.dp, cardShape)
            .clip(cardShape)
            .background(if (incognitoMode) Color(0xF01C1030) else Color(0xF0102236))
            .border(1.2.dp, borderColor, cardShape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Header row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Bro Pill",
                color = Color(0xFFCBD5E1),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onCollapse, modifier = Modifier.size(26.dp)) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = BroI18n.tr("Cerrar", "Close", "Fermer"),
                    tint = Color(0xFF94A3B8),
                    modifier = Modifier.size(17.dp),
                )
            }
        }

        // Live active download section (Launcher Bro style)
        if (activeDownload != null) {
            val pct = if (activeDownload.totalBytes > 0L) "${(activeDownload.progress * 100).toInt()}%" else "..."
            val sizeLabel = if (activeDownload.totalBytes > 0L) {
                formatBytes(activeDownload.totalBytes)
            } else {
                formatBytes(activeDownload.downloadedBytes)
            }
            val speedLabel = if (activeDownload.speedBps > 0L) "${formatBytes(activeDownload.speedBps)}/s" else ""
            val meta = listOf(pct, sizeLabel, speedLabel).filter { it.isNotBlank() }.joinToString(" | ")
            val isPaused = activeDownload.status == DownloadStatus.PAUSED

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0x660B1726))
                    .border(1.dp, Color(0x3338BDF8), RoundedCornerShape(16.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0x3338BDF8)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Download, null, tint = Color(0xFF38BDF8), modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeDownload.fileName,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = meta,
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (activeDownload.totalBytes > 0L) {
                    LinearProgressIndicator(
                        progress = { activeDownload.progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = Color(0xFF38BDF8),
                        trackColor = Color(0x33FFFFFF),
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = Color(0xFF38BDF8),
                        trackColor = Color(0x33FFFFFF),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (isPaused) {
                            BroI18n.tr("REANUDAR", "RESUME", "REPRENDRE")
                        } else {
                            BroI18n.tr("PAUSAR", "PAUSE", "PAUSE")
                        },
                        color = Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                if (isPaused) onResumeDownload(activeDownload.id) else onPauseDownload(activeDownload.id)
                            }
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(14.dp)
                            .background(Color(0x33FFFFFF)),
                    )
                    Text(
                        text = BroI18n.tr("VER DESCARGAS", "DOWNLOADS", "TÉLÉCHARG."),
                        color = Color(0xFF38BDF8),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onOpenDownloads)
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                    )
                }
            }
        }

        // Live TTS bar if speaking
        if (isTtsSpeaking) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0x33A855F7))
                    .border(1.dp, Color(0x55A855F7), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, tint = Color(0xFFD8B4FE), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = BroI18n.tr("Leyendo en voz alta...", "Reading aloud...", "Lecture vocale..."),
                    color = Color.White,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0x44EF4444))
                        .clickable(onClick = onStopTts)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.StopCircle, null, tint = Color(0xFFFCA5A5), modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        BroI18n.tr("Detener", "Stop", "Arrêter"),
                        color = Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // Row 1: Primary quick actions (matching Web ⋮ menu)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PillQuickTile(
                icon = Icons.Rounded.Download,
                label = BroI18n.tr("Descargas", "Downloads", "Télécharg."),
                tint = Color(0xFF38BDF8),
                badge = if (activeDownloadsCount > 0) activeDownloadsCount.toString() else null,
                onClick = onOpenDownloads,
                modifier = Modifier.weight(1f),
            )
            PillQuickTile(
                icon = Icons.Rounded.History,
                label = BroI18n.tr("Historial", "History", "Historique"),
                tint = Color(0xFF60A5FA),
                onClick = onOpenHistory,
                modifier = Modifier.weight(1f),
            )
            PillQuickTile(
                icon = Icons.Rounded.VisibilityOff,
                label = BroI18n.tr("Incógnito", "Incognito", "Privé"),
                tint = if (incognitoMode) Color(0xFFE879F9) else Color(0xFFCBD5E1),
                active = incognitoMode,
                activeBg = Color(0x449333EA),
                onClick = onToggleIncognito,
                modifier = Modifier.weight(1f),
            )
            PillQuickTile(
                icon = Icons.Rounded.Settings,
                label = BroI18n.tr("Ajustes", "Settings", "Réglages"),
                tint = Color(0xFFCBD5E1),
                onClick = onOpenSettings,
                modifier = Modifier.weight(1f),
            )
        }

        HorizontalDivider(color = Color(0x22FFFFFF))

        // Row 2: Shield, Bro AI, Wallpaper, Burn Session
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PillQuickTile(
                icon = Icons.Rounded.Shield,
                label = BroI18n.tr("Escudo", "Shield", "Bouclier"),
                tint = if (shieldEnabled) Color(0xFF4ADE80) else Color(0xFF94A3B8),
                active = shieldEnabled,
                activeBg = Color(0x2822C55E),
                onClick = onOpenShield,
                modifier = Modifier.weight(1f),
            )
            PillQuickTile(
                icon = Icons.Rounded.AutoAwesome,
                label = "Bro AI",
                tint = Color(0xFFA78BFA),
                onClick = onOpenBroAi,
                modifier = Modifier.weight(1f),
            )
            PillQuickTile(
                icon = Icons.Rounded.Wallpaper,
                label = BroI18n.tr("Fondo", "Wallpaper", "Fond"),
                tint = Color(0xFF34D399),
                onClick = onOpenWallpaper,
                modifier = Modifier.weight(1f),
            )
            PillQuickTile(
                icon = Icons.Rounded.LocalFireDepartment,
                label = BroI18n.tr("Quemar", "Burn", "Effacer"),
                tint = Color(0xFFF97316),
                onClick = onBurnSession,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun PillQuickTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    activeBg: Color = Color(0x3338BDF8),
    badge: String? = null,
) {
    val tileShape = RoundedCornerShape(14.dp)
    Box(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(tileShape)
                .background(if (active) activeBg else Color(0x33FFFFFF))
                .border(
                    1.dp,
                    if (active) tint.copy(alpha = 0.65f) else Color(0x1EFFFFFF),
                    tileShape,
                )
                .clickable(onClick = onClick)
                .padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(19.dp))
            Text(
                text = label,
                color = Color.White,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (badge != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF38BDF8)),
                contentAlignment = Alignment.Center,
            ) {
                Text(badge, color = Color(0xFF0B1324), fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}
