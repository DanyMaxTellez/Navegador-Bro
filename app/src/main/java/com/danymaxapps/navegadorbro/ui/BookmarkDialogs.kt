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
import androidx.compose.material.icons.automirrored.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.danymaxapps.navegadorbro.data.BroBookmark
import com.danymaxapps.navegadorbro.i18n.BroI18n
import com.danymaxapps.navegadorbro.theme.BroColors

@Composable
fun BookmarkActionsSheet(
    bookmark: BroBookmark,
    anchor: androidx.compose.ui.unit.IntOffset,
    onDismiss: () -> Unit,
    onToggleHome: () -> Unit,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onRemoveShortcut: () -> Unit,
    onDeleteBookmark: () -> Unit,
) {
    val isBroAi = bookmark.url == BroBookmark.BRO_AI_URL
    val isOnHome = bookmark.homeSlot in 0 until 16
    val canRemoveShortcut = isOnHome || bookmark.pinned
    val shape = RoundedCornerShape(22.dp)
    val density = androidx.compose.ui.platform.LocalDensity.current
    val marginPx = with(density) { 14.dp.roundToPx() }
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
                val belowY = anchor.y + gapPx * 4
                val aboveY = anchor.y - popupContentSize.height - gapPx
                val maxY = (windowSize.height - popupContentSize.height - bottomSafePx).coerceAtLeast(topSafePx)
                val y = if (belowY <= maxY) belowY else aboveY.coerceIn(topSafePx, maxY)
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
                .width(248.dp)
                .shadow(18.dp, shape)
                .clip(shape)
                .background(Color(0xEB151E2E))
                .border(1.dp, Color(0x2EFFFFFF), shape)
                .padding(vertical = 6.dp),
        ) {
            if (!isBroAi) {
                ActionRow(
                    icon = Icons.Rounded.Edit,
                    label = BroI18n.tr("Editar / Renombrar", "Edit / Rename", "Modifier / Renommer"),
                    onClick = { onDismiss(); onEdit() },
                )
                HorizontalDivider(color = Color(0x16FFFFFF), modifier = Modifier.padding(horizontal = 14.dp))
            }
            if (!isOnHome) {
                ActionRow(
                    icon = Icons.AutoMirrored.Rounded.AddToHomeScreen,
                    label = BroI18n.tr("Añadir al inicio", "Add to home", "Ajouter à l'accueil"),
                    onClick = { onDismiss(); onToggleHome() },
                )
                HorizontalDivider(color = Color(0x16FFFFFF), modifier = Modifier.padding(horizontal = 14.dp))
            }
            if (!bookmark.pinned) {
                ActionRow(
                    icon = Icons.Rounded.PushPin,
                    label = BroI18n.tr("Fijar en el dock", "Pin to dock", "Épingler au dock"),
                    onClick = { onDismiss(); onTogglePin() },
                )
                if (canRemoveShortcut || !isBroAi) {
                    HorizontalDivider(color = Color(0x16FFFFFF), modifier = Modifier.padding(horizontal = 14.dp))
                }
            }
            if (canRemoveShortcut) {
                DestructiveActionRow(
                    icon = Icons.Rounded.Close,
                    label = BroI18n.tr("Quitar", "Remove", "Retirer"),
                    onClick = { onDismiss(); onRemoveShortcut() },
                )
            }
            if (!isBroAi) {
                if (canRemoveShortcut) {
                    Spacer(Modifier.height(4.dp))
                }
                DestructiveActionRow(
                    icon = Icons.Rounded.Delete,
                    label = BroI18n.tr("Eliminar marcador", "Delete bookmark", "Supprimer le favori"),
                    onClick = { onDismiss(); onDeleteBookmark() },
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
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, color = tint, fontSize = 14.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun DestructiveActionRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    val rowShape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .clip(rowShape)
            .background(Color(0x1CEF4444))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = label, tint = Color(0xFFEF4444), modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, color = Color(0xFFFFD4D4), fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * Confirmation dialog styled after Launcher Bro (dark translucent rounded card, centered red title,
 * descriptive message, and two full-width pill buttons: Cancel + Confirm).
 */
@Composable
fun LauncherConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val cardShape = RoundedCornerShape(26.dp)
    val pillShape = RoundedCornerShape(999.dp)
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(20.dp, cardShape)
                .clip(cardShape)
                .background(Color(0xF0182232))
                .border(1.dp, Color(0x2AFFFFFF), cardShape)
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = title,
                color = Color(0xFFEF4444),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = message,
                color = Color(0xFFDCE4F2),
                fontSize = 14.sp,
                lineHeight = 20.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .clip(pillShape)
                        .background(Color(0xFF4B5563))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = BroI18n.tr("Cancelar", "Cancel", "Annuler"),
                        color = Color.White,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .clip(pillShape)
                        .background(Color(0xFFE53935))
                        .clickable {
                            onConfirm()
                            onDismiss()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = confirmLabel,
                        color = Color.White,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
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
