package com.danymaxapps.navegadorbro.ui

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import com.danymaxapps.navegadorbro.data.FilterListSource
import com.danymaxapps.navegadorbro.downloads.formatBytes
import com.danymaxapps.navegadorbro.i18n.BroI18n
import com.danymaxapps.navegadorbro.theme.BroColors
import com.danymaxapps.navegadorbro.theme.BroDimens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ShieldFiltersSubScreen(
    lists: List<FilterListSource>,
    updating: Boolean,
    onBack: () -> Unit,
    onUpdateAll: () -> Unit,
    onToggleList: (String) -> Unit,
    onAddCustomList: (name: String, url: String) -> Unit,
    onRemoveCustomList: (String) -> Unit,
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var pendingRemoveSource by remember { mutableStateOf<FilterListSource?>(null) }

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
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = BroI18n.tr("Volver", "Back", "Retour"), tint = Color.White, modifier = Modifier.size(22.dp))
            }
            Text(
                BroI18n.tr("Filtros de anuncios", "Ad filter lists", "Listes de filtres"),
                color = Color.White,
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.weight(1f),
            )
            if (updating) {
                CircularProgressIndicator(color = BroColors.AccentCyan, strokeWidth = 2.5.dp, modifier = Modifier.padding(10.dp).size(22.dp))
            } else {
                IconButton(onClick = onUpdateAll) {
                    Icon(Icons.Rounded.Refresh, contentDescription = BroI18n.tr("Actualizar filtros", "Update filters", "Mettre à jour"), tint = BroColors.AccentCyan)
                }
            }
            IconButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Rounded.Add, contentDescription = BroI18n.tr("Añadir filtro", "Add filter", "Ajouter un filtre"), tint = Color.White)
            }
        }
        LazyColumn(
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
        ) {
            items(lists, key = { it.id }) { src ->
                FilterListRow(
                    src = src,
                    onToggle = { onToggleList(src.id) },
                    onRemove = if (src.custom) ({ pendingRemoveSource = src }) else null,
                )
            }
        }
    }

    pendingRemoveSource?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingRemoveSource = null },
            containerColor = BroColors.DialogBg,
            titleContentColor = Color.White,
            textContentColor = Color(0xFFCBD5E1),
            shape = RoundedCornerShape(BroDimens.DialogRadius),
            title = {
                Text(
                    BroI18n.tr("¿Eliminar lista de filtros?", "Delete filter list?", "Supprimer la liste de filtres ?"),
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    target.name,
                    color = BroColors.TextMuted,
                    fontSize = 13.5.sp,
                )
            },
            dismissButton = {
                TextButton(onClick = { pendingRemoveSource = null }) {
                    Text(BroI18n.tr("Cancelar", "Cancel", "Annuler"), color = BroColors.TextMuted)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val id = target.id
                    pendingRemoveSource = null
                    onRemoveCustomList(id)
                }) {
                    Text(
                        BroI18n.tr("Eliminar", "Delete", "Supprimer"),
                        color = BroColors.DangerRed,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
        )
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("") }
        val isUrlValid = url.trim().isNotEmpty()
        val fieldColors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            focusedBorderColor = Color(0xFF38BDF8),
            unfocusedBorderColor = BroColors.DockBorder,
            focusedLabelColor = Color(0xFF38BDF8),
            unfocusedLabelColor = BroColors.TextMuted,
            cursorColor = Color(0xFF38BDF8),
        )
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = BroColors.DialogBg,
            titleContentColor = Color.White,
            textContentColor = Color(0xFFCBD5E1),
            shape = RoundedCornerShape(BroDimens.DialogRadius),
            title = { Text(BroI18n.tr("Añadir lista de filtros", "Add filter list", "Ajouter une liste de filtres"), fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(BroI18n.tr("Nombre (ej. AdGuard)", "Name (e.g. AdGuard)", "Nom (ex. AdGuard)")) }, singleLine = true, colors = fieldColors)
                    OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text(BroI18n.tr("URL del archivo .txt", "Filter .txt URL", "URL du fichier .txt")) }, singleLine = true, colors = fieldColors)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = isUrlValid,
                    onClick = {
                        if (isUrlValid) {
                            onAddCustomList(name, url.trim())
                            showAddDialog = false
                        }
                    },
                ) {
                    Text(
                        BroI18n.tr("Añadir y descargar", "Add & download", "Ajouter et télécharger"),
                        color = if (isUrlValid) Color(0xFF38BDF8) else BroColors.TextMuted,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text(BroI18n.tr("Cancelar", "Cancel", "Annuler"), color = BroColors.TextMuted) } },
        )
    }
}

@Composable
private fun FilterListRow(src: FilterListSource, onToggle: () -> Unit, onRemove: (() -> Unit)?) {
    val shape = RoundedCornerShape(16.dp)
    val meta = remember(src.lastUpdatedMs, src.sizeBytes, src.ruleCount) {
        if (src.lastUpdatedMs == 0L) {
            BroI18n.tr("Sin descargar · Toca ↻ para actualizar", "Not downloaded · Tap ↻ to update", "Non téléchargée · Appuyez sur ↻")
        } else {
            val d = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(src.lastUpdatedMs))
            "$d · ${formatBytes(src.sizeBytes)} · ${src.ruleCount} ${BroI18n.tr("reglas", "rules", "règles")}"
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(BroColors.SurfaceDark)
            .border(1.dp, BroColors.DockBorder, shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFFEF4444).copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center,
        ) {
            Text("ABP", color = BroColors.DangerRed, fontSize = 10.sp, fontWeight = FontWeight.Black)
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(src.name, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text(meta, color = BroColors.TextMuted, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (onRemove != null) {
            IconButton(onClick = onRemove, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = BroI18n.tr("Eliminar", "Delete", "Supprimer"), tint = BroColors.DangerRed, modifier = Modifier.size(19.dp))
            }
        }
        Switch(
            checked = src.enabled,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = BroColors.AccentBlue),
        )
    }
}
