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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VisibilityOff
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.danymaxapps.navegadorbro.theme.BroColors

data class WebHitTarget(
    val linkUrl: String? = null,
    val imageUrl: String? = null,
)

@Composable
fun WebLinkContextMenu(
    target: WebHitTarget,
    onDismiss: () -> Unit,
    onOpenNewTab: (String) -> Unit,
    onOpenIncognito: (String) -> Unit,
    onCopyUrl: (String) -> Unit,
    onShareUrl: (String) -> Unit,
    onDownloadImage: (String) -> Unit,
    onSearchImageWithLens: (String) -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    val previewUrl = target.linkUrl ?: target.imageUrl.orEmpty()
    val headerIcon = if (target.linkUrl != null) Icons.Rounded.Link else Icons.Rounded.Image
    val headerTitle = when {
        target.linkUrl != null && target.imageUrl != null -> com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Enlace e imagen", "Link & image", "Lien et image")
        target.linkUrl != null -> com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Enlace", "Link", "Lien")
        else -> com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Imagen", "Image", "Image")
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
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
                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(BroColors.DrawerSurface),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(headerIcon, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(headerTitle, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                    Text(previewUrl, color = BroColors.TextMuted, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color(0xFFB7C5E3), modifier = Modifier.size(18.dp))
                }
            }
            HorizontalDivider(color = BroColors.DockBorder, thickness = 1.dp)
            Spacer(Modifier.height(4.dp))

            target.linkUrl?.let { link ->
                HitMenuRow(Icons.AutoMirrored.Rounded.OpenInNew, com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Abrir en nueva pestaña", "Open in new tab", "Ouvrir dans un nouvel onglet"), Color.White) {
                    onDismiss(); onOpenNewTab(link)
                }
                HitMenuRow(Icons.Rounded.VisibilityOff, com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Abrir en incógnito", "Open in incognito", "Ouvrir en navigation privée"), Color(0xFFC084FC)) {
                    onDismiss(); onOpenIncognito(link)
                }
                HitMenuRow(Icons.Rounded.ContentCopy, com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Copiar enlace", "Copy link", "Copier le lien"), Color.White) {
                    onDismiss(); onCopyUrl(link)
                }
                HitMenuRow(Icons.Rounded.Share, com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Compartir enlace", "Share link", "Partager le lien"), Color.White) {
                    onDismiss(); onShareUrl(link)
                }
            }
            target.imageUrl?.let { img ->
                if (target.linkUrl != null) {
                    HorizontalDivider(color = BroColors.DockBorder, modifier = Modifier.padding(vertical = 4.dp))
                }
                HitMenuRow(
                    Icons.Rounded.ImageSearch,
                    com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Buscar imagen con Google Lens", "Search image with Google Lens", "Rechercher avec Google Lens"),
                    Color(0xFF38BDF8),
                ) {
                    onDismiss(); onSearchImageWithLens(img)
                }
                HitMenuRow(Icons.Rounded.Download, com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Descargar imagen", "Download image", "Télécharger l'image"), Color(0xFF34D399)) {
                    onDismiss(); onDownloadImage(img)
                }
                HitMenuRow(Icons.Rounded.Image, com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Abrir imagen en nueva pestaña", "Open image in new tab", "Ouvrir l'image dans un onglet"), Color.White) {
                    onDismiss(); onOpenNewTab(img)
                }
                if (target.linkUrl == null) {
                    HitMenuRow(Icons.Rounded.ContentCopy, com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Copiar enlace de imagen", "Copy image link", "Copier le lien de l'image"), Color.White) {
                        onDismiss(); onCopyUrl(img)
                    }
                }
            }
        }
    }
}

@Composable
private fun HitMenuRow(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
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
