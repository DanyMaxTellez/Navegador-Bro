package com.danymaxapps.navegadorbro.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wallpaper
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danymaxapps.navegadorbro.R
import com.danymaxapps.navegadorbro.i18n.BroI18n
import com.danymaxapps.navegadorbro.theme.BroColors

/**
 * Unified Settings & Tools screen (replaces the old left hamburger drawer so
 * Bro Feed can live organically on the left of Home like a native launcher).
 */
@Composable
fun SettingsScreen(
    activeDownloads: Int,
    hasUpdate: Boolean,
    toolbarLeftAction: ToolbarLeftAction = ToolbarLeftAction.SHARE,
    onSelectToolbarLeftAction: (ToolbarLeftAction) -> Unit = {},
    onBack: () -> Unit,
    onDownloads: () -> Unit,
    onHistory: () -> Unit,
    onBookmarks: () -> Unit,
    onBroAi: () -> Unit,
    onShield: () -> Unit,
    onFeedSettings: () -> Unit,
    onWallpaper: () -> Unit,
    onBackup: () -> Unit,
    onCheckUpdates: () -> Unit,
    onTutorial: () -> Unit,
    onAbout: () -> Unit,
) {
    var showToolbarActionDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BroColors.BgDark)
            .consumeClicks()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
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
            Text(
                text = BroI18n.tr("Ajustes y herramientas", "Settings & tools", "Paramètres et outils"),
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Brand header card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(BroColors.SurfaceDark)
                    .border(1.dp, BroColors.DockBorder, RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(BroColors.DrawerSurface),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null, modifier = Modifier.size(50.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(BroI18n.tr("Navegador Bro", "Bro Browser", "Navigateur Bro"), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                    Text(BroI18n.tr("Familia Bro · Rápido y ligero", "Familia Bro · Fast & light", "Familia Bro · Rapide et léger"), color = BroColors.TextMuted, fontSize = 12.sp)
                }
            }

            // Quick shortcuts row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                QuickActionTile(
                    icon = Icons.Rounded.Download,
                    label = BroI18n.tr("Descargas", "Downloads", "Téléch."),
                    tint = BroColors.SuccessGreen,
                    badge = if (activeDownloads > 0) "$activeDownloads" else null,
                    onClick = onDownloads,
                    modifier = Modifier.weight(1f),
                )
                QuickActionTile(
                    icon = Icons.Rounded.History,
                    label = BroI18n.tr("Historial", "History", "Historique"),
                    tint = BroColors.AccentCyan,
                    onClick = onHistory,
                    modifier = Modifier.weight(1f),
                )
                QuickActionTile(
                    icon = Icons.Rounded.Bookmark,
                    label = BroI18n.tr("Marcadores", "Bookmarks", "Favoris"),
                    tint = BroColors.WarningAmber,
                    onClick = onBookmarks,
                    modifier = Modifier.weight(1f),
                )
                QuickActionTile(
                    icon = Icons.Rounded.AutoAwesome,
                    label = "Bro AI",
                    tint = Color(0xFF818CF8),
                    onClick = onBroAi,
                    modifier = Modifier.weight(1f),
                )
            }

            SettingsSectionLabel(BroI18n.tr("Personalización y privacidad", "Privacy & personalization", "Vie privée et personnalisation"))
            SettingsRowCard(
                icon = Icons.Rounded.Shield,
                title = BroI18n.tr("Escudo Web", "Web Shield", "Bouclier Web"),
                subtitle = BroI18n.tr("Bloqueador de anuncios, rastreadores y modo estándar", "Ad blocker, trackers & standard mode", "Bloqueur de pubs et mode standard"),
                tint = Color(0xFF34D399),
                onClick = onShield,
            )
            SettingsRowCard(
                icon = Icons.Rounded.Newspaper,
                title = "Bro Feed",
                subtitle = BroI18n.tr("Activar noticias Discover y elegir lado en inicio", "Toggle Discover news & choose Home side", "Activer Discover et choisir le côté"),
                tint = BroColors.AccentCyan,
                onClick = onFeedSettings,
            )
            SettingsRowCard(
                icon = Icons.Rounded.Tune,
                title = BroI18n.tr("Botón rápido de la barra", "Toolbar quick button", "Bouton rapide de la barre"),
                subtitle = "${BroI18n.tr("Actual", "Current", "Actuel")}: ${toolbarLeftAction.localizedLabel()}",
                tint = Color(0xFF818CF8),
                onClick = { showToolbarActionDialog = true },
            )
            SettingsRowCard(
                icon = Icons.Rounded.Wallpaper,
                title = BroI18n.tr("Fondo de pantalla", "Wallpaper", "Fond d'écran"),
                subtitle = BroI18n.tr("Personaliza el fondo de tu pantalla de inicio", "Customize your Home screen background", "Personnalisez l'arrière-plan d'accueil"),
                tint = Color(0xFFEC4899),
                onClick = onWallpaper,
            )

            SettingsSectionLabel(BroI18n.tr("Datos y aplicación", "Data & app", "Données et application"))
            SettingsRowCard(
                icon = Icons.Rounded.Backup,
                title = BroI18n.tr("Copia de seguridad", "Backup & Restore", "Sauvegarde"),
                subtitle = BroI18n.tr("Exportar o importar marcadores y ajustes", "Export or import bookmarks & settings", "Exporter ou importer favoris et réglages"),
                tint = BroColors.AccentCyan,
                onClick = onBackup,
            )
            SettingsRowCard(
                icon = Icons.Rounded.SystemUpdate,
                title = BroI18n.tr("Actualizaciones", "Updates", "Mises à jour"),
                subtitle = if (hasUpdate) {
                    BroI18n.tr("Hay una nueva versión lista para instalar", "A new version is ready to install", "Nouvelle version disponible")
                } else {
                    BroI18n.tr("Comprobar nuevas versiones desde GitHub", "Check for new releases on GitHub", "Vérifier les mises à jour sur GitHub")
                },
                tint = BroColors.AccentCyan,
                badge = if (hasUpdate) BroI18n.tr("Nueva", "New", "Nouv.") else null,
                onClick = onCheckUpdates,
            )
            SettingsRowCard(
                icon = Icons.AutoMirrored.Rounded.HelpOutline,
                title = BroI18n.tr("Guía y gestos", "Guide & gestures", "Guide et gestes"),
                subtitle = BroI18n.tr("Aprende todos los gestos de Navegador Bro", "Learn all Bro Browser gestures", "Découvrez tous les gestes"),
                tint = Color(0xFF38BDF8),
                onClick = onTutorial,
            )
            SettingsRowCard(
                icon = Icons.Rounded.Info,
                title = BroI18n.tr("Acerca de", "About", "À propos"),
                subtitle = BroI18n.tr("Versión, licencia y ecosistema Familia Bro", "Version, license & Familia Bro", "Version et licence"),
                tint = Color(0xFFF472B6),
                onClick = onAbout,
            )
            Spacer(Modifier.height(10.dp))
        }
    }

    if (showToolbarActionDialog) {
        AlertDialog(
            onDismissRequest = { showToolbarActionDialog = false },
            containerColor = BroColors.SurfaceDark,
            titleContentColor = Color.White,
            textContentColor = Color(0xFFCBD5E1),
            shape = RoundedCornerShape(20.dp),
            title = {
                Text(
                    BroI18n.tr("Botón rápido de la barra", "Toolbar quick button", "Bouton rapide de la barre"),
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        BroI18n.tr(
                            "Elige la acción del botón izquierdo en la barra inferior web:",
                            "Choose the left button action in the bottom web toolbar:",
                            "Choisissez l'action du bouton gauche de la barre web :",
                        ),
                        color = BroColors.TextMuted,
                        fontSize = 12.5.sp,
                    )
                    Spacer(Modifier.height(2.dp))
                    ToolbarLeftAction.entries.forEach { action ->
                        val selected = action == toolbarLeftAction
                        val itemShape = RoundedCornerShape(12.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(itemShape)
                                .background(if (selected) Color(0x33818CF8) else BroColors.DrawerSurface)
                                .border(1.dp, if (selected) Color(0xFF818CF8) else BroColors.DockBorder, itemShape)
                                .clickable {
                                    onSelectToolbarLeftAction(action)
                                    showToolbarActionDialog = false
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = action.icon(),
                                contentDescription = null,
                                tint = if (selected) Color(0xFFC084FC) else Color.White,
                                modifier = Modifier.size(19.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = action.localizedLabel(),
                                color = Color.White,
                                fontSize = 13.5.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.weight(1f),
                            )
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = Color(0xFF818CF8),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showToolbarActionDialog = false }) {
                    Text(BroI18n.tr("Cerrar", "Close", "Fermer"), color = BroColors.AccentCyan, fontWeight = FontWeight.Bold)
                }
            },
        )
    }
}

@Composable
private fun SettingsSectionLabel(text: String) {
    Text(
        text = text,
        color = BroColors.TextMuted,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
    )
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    badge: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(BroColors.SurfaceDark)
            .border(1.dp, BroColors.DockBorder, shape)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                color = Color.White,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!badge.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 4.dp, end = 6.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(BroColors.SuccessGreen)
                    .padding(horizontal = 5.dp, vertical = 1.dp),
            ) {
                Text(badge, color = Color(0xFF04140D), fontSize = 9.5.sp, fontWeight = FontWeight.Black)
            }
        }
    }
}

@Composable
private fun SettingsRowCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    badge: String? = null,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(BroColors.SurfaceDark)
            .border(1.dp, BroColors.DockBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = BroColors.TextMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (!badge.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .padding(end = 6.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(BroColors.SuccessGreen.copy(alpha = 0.22f))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(badge, color = BroColors.SuccessGreen, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = BroColors.TextMuted)
    }
}
