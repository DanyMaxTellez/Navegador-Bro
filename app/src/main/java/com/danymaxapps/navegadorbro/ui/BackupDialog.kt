package com.danymaxapps.navegadorbro.ui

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.danymaxapps.navegadorbro.theme.BroColors

@Composable
fun BackupDialog(
    onDismiss: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onImportExternalBookmarks: () -> Unit,
    onExportBookmarksHtml: () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 320.dp)
                .clip(shape)
                .background(Color(0xFF141E30))
                .border(1.dp, BroColors.DockBorder, shape)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF00B0FF).copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Backup, contentDescription = null, tint = Color(0xFF00B0FF), modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Copia de seguridad", "Backup & Restore", "Sauvegarde"), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Marcadores, dock, escudo, historial y memoria IA", "Bookmarks, dock, shield, history & AI memory", "Favoris, dock, bouclier, historique et mémoire IA"), color = BroColors.TextMuted, fontSize = 11.sp, lineHeight = 15.sp)
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color(0xFFB7C5E3), modifier = Modifier.size(18.dp))
                }
            }
            HorizontalDivider(color = BroColors.DockBorder, thickness = 1.dp)
            Spacer(Modifier.height(4.dp))
            BackupActionRow(
                icon = Icons.Rounded.Upload,
                title = com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Crear copia de seguridad", "Create backup", "Créer une sauvegarde"),
                subtitle = com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Guarda un archivo .json en tu teléfono o Drive", "Save a .json file to your phone or Drive", "Enregistrer un fichier .json sur votre appareil ou Drive"),
                tint = Color(0xFF00B0FF),
                onClick = { onDismiss(); onExport() },
            )
            BackupActionRow(
                icon = Icons.Rounded.Download,
                title = com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Restaurar copia", "Restore backup", "Restaurer la sauvegarde"),
                subtitle = com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Importa un archivo .json guardado antes", "Import a previously saved .json file", "Importer un fichier .json précédemment enregistré"),
                tint = Color(0xFF34D399),
                onClick = { onDismiss(); onImport() },
            )
            HorizontalDivider(color = BroColors.DockBorder, thickness = 1.dp, modifier = Modifier.padding(vertical = 4.dp))
            BackupActionRow(
                icon = Icons.Rounded.BookmarkAdd,
                title = com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Importar marcadores (Chrome / Soul)", "Import bookmarks (Chrome / Soul)", "Importer des favoris (Chrome / Soul)"),
                subtitle = com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Desde archivo .html o Bookmarks de Chrome", "From .html file or Chrome Bookmarks", "Depuis un fichier .html ou Chrome Bookmarks"),
                tint = Color(0xFFF59E0B),
                onClick = { onDismiss(); onImportExternalBookmarks() },
            )
            BackupActionRow(
                icon = Icons.Rounded.Share,
                title = com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Exportar marcadores a HTML", "Export bookmarks to HTML", "Exporter les favoris en HTML"),
                subtitle = com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Compatible con Chrome, Soul, Firefox y Edge", "Compatible with Chrome, Soul, Firefox & Edge", "Compatible avec Chrome, Soul, Firefox et Edge"),
                tint = Color(0xFFA78BFA),
                onClick = { onDismiss(); onExportBookmarksHtml() },
            )
        }
    }
}

@Composable
private fun BackupActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = title, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = BroColors.TextMuted, fontSize = 11.5.sp, lineHeight = 16.sp)
        }
    }
}
