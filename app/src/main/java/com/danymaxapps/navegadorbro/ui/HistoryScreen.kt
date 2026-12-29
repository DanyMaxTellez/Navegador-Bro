package com.danymaxapps.navegadorbro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.danymaxapps.navegadorbro.data.HistoryEntry
import com.danymaxapps.navegadorbro.i18n.BroI18n
import com.danymaxapps.navegadorbro.theme.BroColors
import com.danymaxapps.navegadorbro.theme.BroDimens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    entries: List<HistoryEntry>,
    onBack: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onClearAll: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var showClearConfirm by remember { mutableStateOf(false) }
    val filtered = remember(entries, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) entries
        else entries.filter { it.title.lowercase().contains(q) || it.url.lowercase().contains(q) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BroColors.BgDark)
            .consumeClicks()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = BroI18n.tr("Volver", "Back", "Retour"),
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(BroI18n.tr("Historial", "History", "Historique"), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.weight(1f))
            if (entries.isNotEmpty()) {
                IconButton(onClick = { showClearConfirm = true }) {
                    Icon(
                        Icons.Rounded.DeleteSweep,
                        contentDescription = BroI18n.tr("Borrar historial", "Clear history", "Effacer l'historique"),
                        tint = BroColors.DangerRed,
                    )
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp)
                .heightIn(min = 44.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(BroColors.DrawerSurface)
                .border(1.dp, BroColors.DockBorder, RoundedCornerShape(22.dp))
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = BroColors.TextMuted, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(
                        BroI18n.tr("Buscar en el historial...", "Search history...", "Rechercher dans l'historique..."),
                        color = BroColors.TextMuted,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    cursorBrush = SolidColor(Color.White),
                    textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) {
                IconButton(onClick = { query = "" }, modifier = Modifier.size(38.dp)) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = BroI18n.tr("Limpiar", "Clear", "Effacer"),
                        tint = BroColors.TextMuted,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        if (filtered.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    if (entries.isEmpty()) {
                        BroI18n.tr("Aún no hay páginas en el historial", "No browsing history yet", "Aucun historique pour le moment")
                    } else {
                        BroI18n.tr("Sin resultados", "No results", "Aucun résultat")
                    },
                    color = BroColors.TextMuted,
                    fontSize = 14.sp,
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                items(filtered, key = { it.url }) { entry ->
                    HistoryRow(
                        entry = entry,
                        onOpen = { onOpenUrl(entry.url) },
                        onDelete = { onDeleteEntry(entry.url) },
                    )
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = BroColors.DialogBg,
            shape = RoundedCornerShape(BroDimens.DialogRadius),
            title = {
                Text(
                    BroI18n.tr("¿Borrar todo el historial?", "Clear all history?", "Effacer tout l'historique ?"),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    BroI18n.tr(
                        "Se eliminarán ${entries.size} páginas visitadas. Esta acción no se puede deshacer.",
                        "${entries.size} visited pages will be deleted. This action cannot be undone.",
                        "${entries.size} pages visitées seront supprimées. Cette action est irréversible.",
                    ),
                    color = BroColors.TextMuted,
                    fontSize = 13.5.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = { showClearConfirm = false; onClearAll() }) {
                    Text(
                        BroI18n.tr("Borrar todo", "Clear all", "Tout effacer"),
                        color = BroColors.DangerRed,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text(BroI18n.tr("Cancelar", "Cancel", "Annuler"), color = BroColors.TextMuted)
                }
            },
        )
    }
}

@Composable
private fun HistoryRow(entry: HistoryEntry, onOpen: () -> Unit, onDelete: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val timeLabel = remember(entry.timestampMs) {
        SimpleDateFormat("dd MMM · HH:mm", Locale.getDefault()).format(Date(entry.timestampMs))
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(BroColors.SurfaceDark)
            .border(1.dp, BroColors.DockBorder, shape)
            .clickable(onClick = onOpen)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(BroColors.DrawerSurface),
            contentAlignment = Alignment.Center,
        ) {
            SubcomposeAsyncImage(
                model = entry.faviconUrl,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                error = { Icon(Icons.Rounded.Language, null, tint = BroColors.TextMuted, modifier = Modifier.size(20.dp)) },
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(entry.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${entry.host} · $timeLabel", color = BroColors.TextMuted, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
            Icon(
                Icons.Rounded.Close,
                contentDescription = BroI18n.tr("Eliminar", "Delete", "Supprimer"),
                tint = BroColors.TextMuted,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
