package com.danymaxapps.navegadorbro.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danymaxapps.navegadorbro.downloads.DownloadItem
import com.danymaxapps.navegadorbro.downloads.DownloadStatus
import com.danymaxapps.navegadorbro.downloads.formatBytes
import com.danymaxapps.navegadorbro.downloads.formatSpeed
import com.danymaxapps.navegadorbro.i18n.BroI18n
import com.danymaxapps.navegadorbro.theme.BroColors

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DownloadCard(
    item: DownloadItem,
    selectionMode: Boolean,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onLongPress: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    val accent = when (item.status) {
        DownloadStatus.COMPLETED -> BroColors.SuccessGreen
        DownloadStatus.FAILED -> BroColors.DangerRed
        DownloadStatus.PAUSED -> BroColors.WarningAmber
        else -> BroColors.AccentCyan
    }
    val statusText = when (item.status) {
        DownloadStatus.DOWNLOADING -> "${item.segments.size.coerceAtLeast(1)} ${BroI18n.tr("hilos", "threads", "flux")} · ${formatSpeed(item.speedBps)}"
        DownloadStatus.QUEUED -> item.error.ifBlank { BroI18n.tr("En cola...", "Queued...", "En attente...") }
        DownloadStatus.PAUSED -> BroI18n.tr("En pausa", "Paused", "En pause")
        DownloadStatus.COMPLETED -> BroI18n.tr("Completado", "Completed", "Terminé")
        DownloadStatus.FAILED -> item.error.ifBlank { BroI18n.tr("Error", "Error", "Erreur") }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (isSelected) Color(0xFF182A46) else BroColors.SurfaceDark)
            .border(1.2.dp, if (isSelected) BroColors.AccentBlue else BroColors.DockBorder, shape)
            .combinedClickable(
                onClick = {
                    if (selectionMode) onToggleSelect()
                    else if (item.status == DownloadStatus.COMPLETED) onOpen()
                },
                onLongClick = onLongPress,
            )
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (selectionMode) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onToggleSelect() },
                    colors = CheckboxDefaults.colors(
                        checkedColor = BroColors.AccentBlue,
                        uncheckedColor = BroColors.TextMuted,
                        checkmarkColor = Color.White,
                    ),
                )
                Spacer(Modifier.width(4.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(item.fileName, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                val sizeInfo = if (item.totalBytes > 0) "${formatBytes(item.downloadedBytes)} / ${formatBytes(item.totalBytes)}" else formatBytes(item.downloadedBytes)
                Text("$sizeInfo · $statusText", color = accent, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (!selectionMode) {
                when (item.status) {
                    DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> IconButton(onClick = onPause) {
                        Icon(Icons.Rounded.Pause, contentDescription = BroI18n.tr("Pausar", "Pause", "Pause"), tint = Color.White)
                    }
                    DownloadStatus.PAUSED -> IconButton(onClick = onResume) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = BroI18n.tr("Reanudar", "Resume", "Reprendre"), tint = BroColors.AccentCyan)
                    }
                    DownloadStatus.FAILED -> IconButton(onClick = onResume) {
                        Icon(Icons.Rounded.Refresh, contentDescription = BroI18n.tr("Reintentar", "Retry", "Réessayer"), tint = BroColors.WarningAmber)
                    }
                    DownloadStatus.COMPLETED -> IconButton(onClick = onOpen) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = BroI18n.tr("Abrir", "Open", "Ouvrir"), tint = BroColors.SuccessGreen)
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = BroI18n.tr("Eliminar", "Delete", "Supprimer"), tint = BroColors.TextMuted)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        // 1DM-style segmented progress bar (one bar per active thread!)
        if (item.segments.size > 1 && item.status != DownloadStatus.COMPLETED) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                item.segments.forEach { seg ->
                    LinearProgressIndicator(
                        progress = { seg.progress },
                        color = accent,
                        trackColor = Color(0x33FFFFFF),
                        drawStopIndicator = {},
                        gapSize = 0.dp,
                        modifier = Modifier.weight(1f).height(5.dp).clip(RoundedCornerShape(3.dp)),
                    )
                }
            }
        } else {
            LinearProgressIndicator(
                progress = { if (item.status == DownloadStatus.COMPLETED) 1f else item.progress },
                color = accent,
                trackColor = Color(0x33FFFFFF),
                drawStopIndicator = {},
                gapSize = 0.dp,
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
            )
        }
    }
}
