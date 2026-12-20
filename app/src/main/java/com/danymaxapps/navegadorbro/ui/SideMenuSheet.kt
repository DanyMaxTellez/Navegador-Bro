package com.danymaxapps.navegadorbro.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tab
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danymaxapps.navegadorbro.R
import com.danymaxapps.navegadorbro.theme.BroColors

@Composable
fun SideMenuSheet(
    tabCount: Int,
    activeDownloads: Int,
    onHome: () -> Unit,
    onBroAi: () -> Unit,
    onFeedSettings: () -> Unit,
    onBookmarks: () -> Unit,
    onTabs: () -> Unit,
    onDownloads: () -> Unit,
    onHistory: () -> Unit,
    onShield: () -> Unit,
    onWallpaper: () -> Unit,
    onBackup: () -> Unit,
    onTutorial: () -> Unit,
    onAbout: () -> Unit,
) {
    ModalDrawerSheet(
        drawerContainerColor = BroColors.BgDark,
        modifier = Modifier.width(280.dp).fillMaxHeight(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 16.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF0B1528)),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = "Navegador Bro", modifier = Modifier.size(56.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Navegador Bro", "Bro Browser", "Navigateur Bro"), color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Feed · Familia Bro", color = BroColors.TextMuted, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = BroColors.DockBorder, modifier = Modifier.padding(horizontal = 16.dp))
            Spacer(Modifier.height(8.dp))
            MenuRow(Icons.Rounded.Home, com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Inicio", "Home", "Accueil"), BroColors.AccentBlue, onHome)
            MenuRow(Icons.Rounded.AutoAwesome, "Bro AI", Color(0xFF818CF8), onBroAi)
            MenuRow(Icons.Rounded.Newspaper, com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Bro Feed (Noticias)", "Bro Feed (News)", "Bro Feed (Actualités)"), Color(0xFF38BDF8), onFeedSettings)
            MenuRow(Icons.Rounded.Bookmark, com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Marcadores", "Bookmarks", "Favoris"), Color(0xFFF59E0B), onBookmarks)
            MenuRow(Icons.Rounded.Tab, com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Pestañas ($tabCount)", "Tabs ($tabCount)", "Onglets ($tabCount)"), Color(0xFFA78BFA), onTabs)
            val dlLabel = if (activeDownloads > 0) {
                com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Descargas ($activeDownloads activas)", "Downloads ($activeDownloads active)", "Téléchargements ($activeDownloads actifs)")
            } else {
                com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Descargas", "Downloads", "Téléchargements")
            }
            MenuRow(Icons.Rounded.Download, dlLabel, Color(0xFF10B981), onDownloads)
            MenuRow(Icons.Rounded.History, com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Historial", "History", "Historique"), Color(0xFF38BDF8), onHistory)
            MenuRow(Icons.Rounded.Shield, com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Escudo Web", "Web Shield", "Bouclier Web"), Color(0xFF34D399), onShield)
            MenuRow(Icons.Rounded.Wallpaper, com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Fondo de pantalla", "Wallpaper", "Fond d'écran"), Color(0xFFEC4899), onWallpaper)
            MenuRow(Icons.Rounded.Backup, com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Copia de seguridad", "Backup & Restore", "Sauvegarde"), Color(0xFF00B0FF), onBackup)
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = BroColors.DockBorder, modifier = Modifier.padding(horizontal = 16.dp))
            Spacer(Modifier.height(6.dp))
            MenuRow(Icons.AutoMirrored.Rounded.HelpOutline, com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Guía y gestos", "Guide & gestures", "Guide et gestes"), Color(0xFF22D3EE), onTutorial)
            MenuRow(Icons.Rounded.Info, com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Acerca de", "About", "À propos"), Color(0xFFF472B6), onAbout)
        }
    }
}

@Composable
private fun MenuRow(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 3.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(tint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(14.dp))
        Text(label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}
