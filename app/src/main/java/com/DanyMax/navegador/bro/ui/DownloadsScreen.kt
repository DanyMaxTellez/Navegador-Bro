package com.DanyMax.navegador.bro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.clickable
import com.DanyMax.navegador.bro.downloads.DownloadItem
import com.DanyMax.navegador.bro.downloads.DownloadStatus
import com.DanyMax.navegador.bro.downloads.formatBytes
import com.DanyMax.navegador.bro.downloads.formatSpeed
import com.DanyMax.navegador.bro.i18n.BroI18n
import com.DanyMax.navegador.bro.theme.BroColors

@Composable
fun DownloadsScreen(
    items: List<DownloadItem>,
    onBack: () -> Unit,
    onAddUrl: (String) -> Unit,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onOpen: (DownloadItem) -> Unit,
    onDelete: (String, Boolean) -> Unit,
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var pendingDeleteItem by remember { mutableStateOf<DownloadItem?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BroColors.BgDark)
            .consumeClicks()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBackIos, contentDescription = "Volver", tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Text(BroI18n.tr("Descargas", "Downloads", "Téléchargements"), color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Rounded.Add, contentDescription = "Add link", tint = BroColors.AccentBlue)
            }
        }
        if (items.isEmpty()) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 28.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = BroI18n.tr(
                        "Sin descargas todavía · Pulsa + o descarga desde cualquier web",
                        "No downloads yet · Tap + or download from any website",
                        "Aucun téléchargement · Appuyez sur + ou téléchargez depuis le web",
                    ),
                    color = BroColors.TextMuted,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f),
            ) {
                items(items, key = { it.id }) { item ->
                    DownloadCard(
                        item = item,
                        onPause = { onPause(item.id) },
                        onResume = { onResume(item.id) },
                        onOpen = { onOpen(item) },
                        onDelete = {
                            if (item.status == DownloadStatus.COMPLETED && item.contentUri.isNotBlank()) {
                                pendingDeleteItem = item
                            } else {
                                onDelete(item.id, false)
                            }
                        },
                    )
                }
            }
        }
    }

    pendingDeleteItem?.let { target ->
        var alsoDeleteFile by remember(target.id) { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { pendingDeleteItem = null },
            containerColor = Color(0xFF141E30),
            titleContentColor = Color.White,
            textContentColor = Color(0xFFCBD5E1),
            shape = RoundedCornerShape(20.dp),
            title = {
                Text(
                    BroI18n.tr("Eliminar descarga", "Delete download", "Supprimer le téléchargement"),
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        target.fileName,
                        color = Color.White,
                        fontSize = 13.5.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { alsoDeleteFile = !alsoDeleteFile }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = alsoDeleteFile,
                            onCheckedChange = { alsoDeleteFile = it },
                            colors = CheckboxDefaults.colors(
                                checkedColor = Color(0xFFEF4444),
                                uncheckedColor = BroColors.TextMuted,
                                checkmarkColor = Color.White,
                            ),
                        )
                        Text(
                            BroI18n.tr(
                                "Eliminar también el archivo del almacenamiento",
                                "Also delete file from device storage",
                                "Supprimer aussi le fichier du stockage",
                            ),
                            color = Color(0xFFCBD5E1),
                            fontSize = 13.sp,
                            lineHeight = 17.sp,
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteItem = null }) {
                    Text(BroI18n.tr("Cancelar", "Cancel", "Annuler"), color = BroColors.TextMuted)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val id = target.id
                    val deleteFromStorage = alsoDeleteFile
                    pendingDeleteItem = null
                    onDelete(id, deleteFromStorage)
                }) {
                    Text(
                        BroI18n.tr("Eliminar", "Delete", "Supprimer"),
                        color = Color(0xFFEF4444),
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
        )
    }

    if (showAddDialog) {
        var urlText by remember { mutableStateOf("https://") }
        val trimmedUrl = urlText.trim()
        val isValidUrl = (trimmedUrl.startsWith("http://", ignoreCase = true) || trimmedUrl.startsWith("https://", ignoreCase = true)) &&
            trimmedUrl.substringAfter("://").substringBefore('/').isNotBlank()
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = Color(0xFF141E30),
            titleContentColor = Color.White,
            textContentColor = Color(0xFFCBD5E1),
            shape = RoundedCornerShape(20.dp),
            title = { Text(BroI18n.tr("Nueva descarga multi-hilo", "New multi-thread download", "Nouveau téléchargement rapide"), fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = urlText,
                    onValueChange = { urlText = it },
                    label = { Text(BroI18n.tr("Enlace directo (HTTP/HTTPS)", "Direct link (HTTP/HTTPS)", "Lien direct (HTTP/HTTPS)")) },
                    singleLine = true,
                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF38BDF8),
                        unfocusedBorderColor = BroColors.DockBorder,
                        focusedLabelColor = Color(0xFF38BDF8),
                        unfocusedLabelColor = BroColors.TextMuted,
                        cursorColor = Color(0xFF38BDF8),
                    ),
                )
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text(BroI18n.tr("Cancelar", "Cancel", "Annuler"), color = BroColors.TextMuted) } },
            confirmButton = {
                TextButton(
                    enabled = isValidUrl,
                    onClick = {
                        onAddUrl(trimmedUrl)
                        showAddDialog = false
                    },
                ) {
                    Text(
                        BroI18n.tr("Descargar", "Download", "Télécharger"),
                        color = if (isValidUrl) Color(0xFF38BDF8) else BroColors.TextMuted,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
        )
    }
}

@Composable
private fun DownloadCard(
    item: DownloadItem,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    val accent = when (item.status) {
        DownloadStatus.COMPLETED -> Color(0xFF10B981)
        DownloadStatus.FAILED -> Color(0xFFFF6B6B)
        DownloadStatus.PAUSED -> Color(0xFFF59E0B)
        else -> Color(0xFF22D3EE)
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
            .background(BroColors.SurfaceDark)
            .border(1.dp, BroColors.DockBorder, shape)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(item.fileName, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                val sizeInfo = if (item.totalBytes > 0) "${formatBytes(item.downloadedBytes)} / ${formatBytes(item.totalBytes)}" else formatBytes(item.downloadedBytes)
                Text("$sizeInfo · $statusText", color = accent, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            when (item.status) {
                DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> IconButton(onClick = onPause) {
                    Icon(Icons.Rounded.Pause, contentDescription = "Pausar", tint = Color.White)
                }
                DownloadStatus.PAUSED -> IconButton(onClick = onResume) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Reanudar", tint = Color(0xFF22D3EE))
                }
                DownloadStatus.FAILED -> IconButton(onClick = onResume) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Reintentar", tint = Color(0xFFF59E0B))
                }
                DownloadStatus.COMPLETED -> IconButton(onClick = onOpen) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = "Abrir", tint = Color(0xFF10B981))
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Eliminar", tint = BroColors.TextMuted)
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
