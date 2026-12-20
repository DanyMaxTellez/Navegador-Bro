package com.danymaxapps.navegadorbro.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.danymaxapps.navegadorbro.R
import com.danymaxapps.navegadorbro.data.BroBookmark
import com.danymaxapps.navegadorbro.theme.BroColors

@Composable
fun BookmarkActionsSheet(
    bookmark: BroBookmark,
    anchor: androidx.compose.ui.unit.IntOffset,
    onDismiss: () -> Unit,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val isBroAi = bookmark.url == BroBookmark.BRO_AI_URL
    val shape = RoundedCornerShape(20.dp)
    val density = androidx.compose.ui.platform.LocalDensity.current
    val marginPx = with(density) { 12.dp.roundToPx() }
    val gapPx = with(density) { 10.dp.roundToPx() }
    val topSafePx = with(density) { 42.dp.roundToPx() }
    val bottomSafePx = with(density) { 32.dp.roundToPx() }

    val positionProvider = remember(anchor) {
        object : androidx.compose.ui.window.PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: androidx.compose.ui.unit.IntRect,
                windowSize: androidx.compose.ui.unit.IntSize,
                layoutDirection: androidx.compose.ui.unit.LayoutDirection,
                popupContentSize: androidx.compose.ui.unit.IntSize,
            ): androidx.compose.ui.unit.IntOffset {
                val maxX = (windowSize.width - popupContentSize.width - marginPx).coerceAtLeast(marginPx)
                val x = (anchor.x - popupContentSize.width / 2).coerceIn(marginPx, maxX)
                val aboveY = anchor.y - popupContentSize.height - gapPx
                val belowY = anchor.y + gapPx * 6
                val maxY = (windowSize.height - popupContentSize.height - bottomSafePx).coerceAtLeast(topSafePx)
                val y = if (aboveY >= topSafePx) aboveY else belowY.coerceIn(topSafePx, maxY)
                return androidx.compose.ui.unit.IntOffset(x, y)
            }
        }
    }

    androidx.compose.ui.window.Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.PopupProperties(focusable = true),
    ) {
        Column(
            modifier = Modifier
                .width(268.dp)
                .clip(shape)
                .background(Color(0xFF141E30))
                .border(1.dp, BroColors.DockBorder, shape)
                .padding(vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(BroColors.DrawerSurface),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isBroAi) {
                        Image(
                            painter = painterResource(R.drawable.ic_bro_ai_app),
                            contentDescription = "Bro AI",
                            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)),
                        )
                    } else {
                        SubcomposeAsyncImage(
                            model = bookmark.faviconUrl,
                            contentDescription = null,
                            modifier = Modifier.size(21.dp),
                            error = { Icon(Icons.Rounded.Language, null, tint = Color(0xFF00B0FF), modifier = Modifier.size(20.dp)) },
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(bookmark.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (isBroAi) com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Asistente integrado", "Built-in assistant", "Assistant intégré") else bookmark.host.ifBlank { bookmark.url },
                        color = BroColors.TextMuted,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color(0xFFB7C5E3), modifier = Modifier.size(18.dp))
                }
            }
            HorizontalDivider(color = BroColors.DockBorder, thickness = 1.dp)
            Spacer(Modifier.height(4.dp))
            ActionRow(
                icon = Icons.Rounded.PushPin,
                label = if (bookmark.pinned) {
                    com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Quitar del dock", "Unpin from dock", "Retirer du dock")
                } else {
                    com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Fijar en el dock", "Pin to dock", "Épingler au dock")
                },
                onClick = { onDismiss(); onTogglePin() },
            )
            if (!isBroAi) {
                ActionRow(
                    icon = Icons.Rounded.Edit,
                    label = com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Editar acceso", "Edit shortcut", "Modifier le raccourci"),
                    onClick = { onDismiss(); onEdit() },
                )
                ActionRow(
                    icon = Icons.Rounded.Delete,
                    label = com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Eliminar", "Delete", "Supprimer"),
                    tint = Color(0xFFEF4444),
                    onClick = { onDismiss(); onDelete() },
                )
            }
        }
    }
}

@Composable
private fun ActionRow(icon: ImageVector, label: String, tint: Color = Color.White, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, color = tint, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun BookmarkEditorDialog(
    existing: BroBookmark?,
    onDismiss: () -> Unit,
    onSave: (title: String, url: String, category: String) -> Unit,
) {
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var url by remember { mutableStateOf(existing?.url ?: "https://") }
    var category by remember { mutableStateOf(existing?.category ?: "Herramientas") }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedBorderColor = Color(0xFF38BDF8),
        unfocusedBorderColor = BroColors.DockBorder,
        focusedLabelColor = Color(0xFF38BDF8),
        unfocusedLabelColor = BroColors.TextMuted,
        cursorColor = Color(0xFF38BDF8),
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF141E30),
        titleContentColor = Color.White,
        textContentColor = Color(0xFFCBD5E1),
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                if (existing == null) com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Nuevo marcador", "New bookmark", "Nouveau favori")
                else com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Editar marcador", "Edit bookmark", "Modifier le favori"),
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Nombre", "Name", "Nom")) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("URL") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text(com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Categoría", "Category", "Catégorie")) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Cancelar", "Cancel", "Annuler"), color = BroColors.TextMuted) } },
        confirmButton = {
            val cleanUrl = url.trim()
            val normalizedHost = cleanUrl.removePrefix("https://").removePrefix("http://").substringBefore('/').trim()
            val canSave = normalizedHost.isNotEmpty()
            TextButton(
                enabled = canSave,
                onClick = {
                    onSave(title.trim(), cleanUrl, category.trim().ifEmpty { "Herramientas" })
                    onDismiss()
                },
            ) {
                Text(
                    com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Guardar", "Save", "Enregistrer"),
                    color = if (canSave) Color(0xFF38BDF8) else BroColors.TextMuted,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
    )
}
