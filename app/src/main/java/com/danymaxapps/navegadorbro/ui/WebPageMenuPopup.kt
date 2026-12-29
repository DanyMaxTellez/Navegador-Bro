package com.danymaxapps.navegadorbro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.AddToHomeScreen
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.danymaxapps.navegadorbro.i18n.BroI18n
import com.danymaxapps.navegadorbro.theme.BroColors

/**
 * Floating contextual menu for active web page actions + quick access to Downloads, History & Settings.
 */
@Composable
fun WebPageMenuPopup(
    title: String,
    host: String,
    faviconUrl: String,
    readerMode: Boolean,
    desktopMode: Boolean,
    darkWebMode: Boolean,
    activeDownloads: Int = 0,
    hasUpdate: Boolean = false,
    onDismiss: () -> Unit,
    onReload: () -> Unit,
    onDownloads: () -> Unit = {},
    onHistory: () -> Unit = {},
    onSettings: () -> Unit = {},
    onOpenWithBroAi: () -> Unit,
    onOpenWithGemini: () -> Unit,
    onTranslate: () -> Unit,
    onToggleReader: () -> Unit,
    onFindInPage: () -> Unit,
    onToggleDesktop: () -> Unit,
    onToggleDarkWeb: () -> Unit,
    onInstallApp: () -> Unit,
    onShare: () -> Unit,
    onCopyUrl: () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x66000000))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(top = 12.dp, end = 14.dp, bottom = 78.dp),
        contentAlignment = Alignment.BottomEnd,
    ) {
        Column(
            modifier = Modifier
                .width(276.dp)
                .heightIn(max = 468.dp)
                .clip(shape)
                .background(BroColors.DialogBg)
                .border(1.dp, BroColors.DockBorder, shape)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).background(BroColors.DrawerSurface),
                    contentAlignment = Alignment.Center,
                ) {
                    SubcomposeAsyncImage(
                        model = faviconUrl,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        error = { Icon(Icons.Rounded.Language, null, tint = BroColors.AccentBlue, modifier = Modifier.size(19.dp)) },
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        title.ifBlank { host.ifBlank { BroI18n.tr("Página web", "Web page", "Page web") } },
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (host.isNotBlank()) {
                        Text(host, color = BroColors.TextMuted, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = BroI18n.tr("Cerrar", "Close", "Fermer"), tint = Color(0xFFB7C5E3), modifier = Modifier.size(18.dp))
                }
            }
            HorizontalDivider(color = BroColors.DockBorder, thickness = 1.dp)

            // Compact 4-icon quick row: Reload, Downloads, History, Settings
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PopupQuickIcon(
                    icon = Icons.Rounded.Refresh,
                    label = BroI18n.tr("Recargar", "Reload", "Actualiser"),
                    tint = Color.White,
                    onClick = { onDismiss(); onReload() },
                )
                PopupQuickIcon(
                    icon = Icons.Rounded.Download,
                    label = BroI18n.tr("Descargas", "Downloads", "Téléch."),
                    tint = BroColors.SuccessGreen,
                    showDot = activeDownloads > 0,
                    onClick = { onDismiss(); onDownloads() },
                )
                PopupQuickIcon(
                    icon = Icons.Rounded.History,
                    label = BroI18n.tr("Historial", "History", "Historique"),
                    tint = BroColors.AccentCyan,
                    onClick = { onDismiss(); onHistory() },
                )
                PopupQuickIcon(
                    icon = Icons.Rounded.Settings,
                    label = BroI18n.tr("Ajustes", "Settings", "Paramètres"),
                    tint = Color(0xFFC4B5FD),
                    showDot = hasUpdate,
                    onClick = { onDismiss(); onSettings() },
                )
            }

            HorizontalDivider(color = BroColors.DockBorder, thickness = 1.dp)

            // Scrollable page actions list
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 4.dp),
            ) {
                ContextRow(Icons.Rounded.AutoAwesome, BroI18n.tr("Abrir con Bro AI", "Open with Bro AI", "Ouvrir avec Bro AI"), active = false) { onDismiss(); onOpenWithBroAi() }
                ContextDrawableRow(R.drawable.ic_google_gemini, BroI18n.tr("Abrir con Gemini", "Open with Gemini", "Ouvrir avec Gemini")) { onDismiss(); onOpenWithGemini() }
                ContextRow(Icons.Rounded.Translate, BroI18n.tr("Traducir página", "Translate page", "Traduire la page"), active = false) { onDismiss(); onTranslate() }
                ContextRow(Icons.AutoMirrored.Rounded.MenuBook, BroI18n.tr("Modo lectura", "Reader mode", "Mode lecture"), active = readerMode) { onDismiss(); onToggleReader() }
                ContextRow(Icons.Rounded.FindInPage, BroI18n.tr("Buscar en la página", "Find in page", "Rechercher dans la page"), active = false) { onDismiss(); onFindInPage() }
                ContextRow(Icons.Rounded.DesktopWindows, BroI18n.tr("Versión de escritorio", "Desktop site", "Version ordinateur"), active = desktopMode) { onDismiss(); onToggleDesktop() }
                ContextRow(Icons.Rounded.DarkMode, BroI18n.tr("Modo oscuro en web", "Web dark mode", "Mode sombre web"), active = darkWebMode) { onDismiss(); onToggleDarkWeb() }
                ContextRow(Icons.AutoMirrored.Rounded.AddToHomeScreen, BroI18n.tr("Instalar como app", "Install as app", "Installer en tant qu'app"), active = false) { onDismiss(); onInstallApp() }
                ContextRow(Icons.Rounded.Share, BroI18n.tr("Compartir", "Share", "Partager"), active = false) { onDismiss(); onShare() }
                ContextRow(Icons.Rounded.ContentCopy, BroI18n.tr("Copiar enlace", "Copy link", "Copier le lien"), active = false) { onDismiss(); onCopyUrl() }
            }
        }
    }
}

@Composable
private fun PopupQuickIcon(
    icon: ImageVector,
    label: String,
    tint: Color,
    showDot: Boolean = false,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(21.dp))
            if (showDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(BroColors.SuccessGreen),
                )
            }
        }
        Spacer(Modifier.height(3.dp))
        Text(label, color = Color(0xFFDDE6F7), fontSize = 10.5.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun ContextRow(icon: ImageVector, label: String, active: Boolean, onClick: () -> Unit) {
    val tint = if (active) Color(0xFF22D3EE) else Color.White
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, color = tint, fontSize = 14.5.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, modifier = Modifier.weight(1f))
        if (active) {
            Text("ON", color = Color(0xFF22D3EE), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun ContextDrawableRow(resId: Int, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(resId),
            contentDescription = label,
            tint = Color.White,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(14.dp))
        Text(label, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
    }
}
