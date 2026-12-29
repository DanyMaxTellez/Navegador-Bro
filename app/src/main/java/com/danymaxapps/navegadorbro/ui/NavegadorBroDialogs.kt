package com.danymaxapps.navegadorbro.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danymaxapps.navegadorbro.browser.BrowserController
import com.danymaxapps.navegadorbro.data.BookmarksRepository
import com.danymaxapps.navegadorbro.data.HistoryRepository
import com.danymaxapps.navegadorbro.downloads.DownloadRepository
import com.danymaxapps.navegadorbro.i18n.BroI18n
import com.danymaxapps.navegadorbro.theme.BroColors
import kotlinx.coroutines.launch

import android.content.Context
import kotlinx.coroutines.CoroutineScope

@Composable
internal fun NavegadorBroDialogs(
    ui: BroAppUiState,
    activeTab: com.danymaxapps.navegadorbro.browser.BrowserTab?,
    controller: BrowserController,
    bookmarksRepo: BookmarksRepository,
    downloadsRepo: DownloadRepository,
    historyRepo: HistoryRepository,
    broFeedRepo: com.danymaxapps.navegadorbro.feed.BroFeedRepository,
    tutorialPrefs: android.content.SharedPreferences,
    wallpaperFile: java.io.File,
    appVersion: String,
    onRequestNotificationPerm: () -> Unit,
    appLaunchers: BroAppLaunchers,
    onRunManualUpdateCheck: () -> Unit,
    ctx: Context,
    scope: CoroutineScope,
) {
    if (ui.showFeedSettings) {
        AlertDialog(
            onDismissRequest = { ui.showFeedSettings = false },
            containerColor = BroColors.SurfaceDark,
            titleContentColor = Color.White,
            textContentColor = Color(0xFFCBD5E1),
            title = {
                Text(
                    BroI18n.tr("Bro Feed (Noticias)", "Bro Feed (News)", "Bro Feed (Actualités)"),
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                BroI18n.tr("Activar en el inicio", "Enable on Home", "Activer sur l'accueil"),
                                color = Color.White,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                BroI18n.tr(
                                    "Muestra Bro Feed al deslizar en la pantalla de inicio",
                                    "Show Bro Feed when swiping on the home screen",
                                    "Afficher Bro Feed en glissant sur l'accueil",
                                ),
                                color = BroColors.TextMuted,
                                fontSize = 12.sp,
                            )
                        }
                        androidx.compose.material3.Switch(
                            checked = ui.feedEnabled,
                            onCheckedChange = { checked ->
                                ui.feedEnabled = checked
                                tutorialPrefs.edit().putBoolean("feed_enabled", checked).apply()
                                if (!checked) ui.showFeed = false
                            },
                        )
                    }
                    if (ui.feedEnabled) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                BroI18n.tr("Posición en la pantalla de inicio", "Position on Home screen", "Position sur l'accueil"),
                                color = Color.White,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                androidx.compose.material3.FilterChip(
                                    selected = !ui.feedOnRight,
                                    onClick = {
                                        ui.feedOnRight = false
                                        tutorialPrefs.edit().putBoolean("feed_on_right", false).apply()
                                    },
                                    label = { Text(BroI18n.tr("Lado izquierdo", "Left side", "Gauche")) },
                                    modifier = Modifier.weight(1f),
                                )
                                androidx.compose.material3.FilterChip(
                                    selected = ui.feedOnRight,
                                    onClick = {
                                        ui.feedOnRight = true
                                        tutorialPrefs.edit().putBoolean("feed_on_right", true).apply()
                                    },
                                    label = { Text(BroI18n.tr("Lado derecho", "Right side", "Droite")) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Text(
                                if (ui.feedOnRight) {
                                    BroI18n.tr(
                                        "Desliza hacia la izquierda en el inicio para abrir Bro Feed.",
                                        "Swipe left on Home to open Bro Feed.",
                                        "Glissez à gauche sur l'accueil pour ouvrir Bro Feed.",
                                    )
                                } else {
                                    BroI18n.tr(
                                        "Desliza hacia la derecha en el inicio para abrir Bro Feed.",
                                        "Swipe right on Home to open Bro Feed.",
                                        "Glissez à droite sur l'accueil pour ouvrir Bro Feed.",
                                    )
                                },
                                color = BroColors.TextMuted,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        ui.showFeedSettings = false
                        controller.goHome()
                        ui.showFeed = true
                        scope.launch { broFeedRepo.refreshIfNeeded(force = false) }
                    },
                ) {
                    Text(BroI18n.tr("Abrir Bro Feed", "Open Bro Feed", "Ouvrir Bro Feed"), color = Color(0xFF38BDF8))
                }
            },
            confirmButton = {
                TextButton(onClick = { ui.showFeedSettings = false }) {
                    Text(BroI18n.tr("Listo", "Done", "Terminé"), color = Color.White)
                }
            },
        )
    }

    val updateRelease = ui.availableUpdate
    if (ui.showUpdateDialog && updateRelease != null) {
        BroUpdateDialog(
            release = updateRelease,
            currentVersion = com.danymaxapps.navegadorbro.data.BroUpdateManager.currentVersionName(ctx),
            onDismiss = { ui.showUpdateDialog = false },
            onIgnoreVersion = {
                com.danymaxapps.navegadorbro.data.BroUpdateManager.ignoreVersion(ctx, updateRelease.tagName)
                ui.showUpdateDialog = false
            },
        )
    }

    ui.actionBookmark?.let { (bm, anchor) ->
        BookmarkActionsSheet(
            bookmark = bm,
            anchor = anchor,
            onDismiss = { ui.actionBookmark = null },
            onToggleHome = {
                if (bookmarksRepo.placeOnHome(bm.id)) {
                    Toast.makeText(
                        ctx,
                        BroI18n.tr("«${bm.title}» añadido a la pantalla de inicio", "«${bm.title}» added to home screen", "«${bm.title}» ajouté à l'accueil"),
                        Toast.LENGTH_SHORT,
                    ).show()
                } else {
                    Toast.makeText(
                        ctx,
                        BroI18n.tr("La pantalla de inicio está llena (4×4)", "Home screen grid is full (4×4)", "L'écran d'accueil est plein (4×4)"),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            },
            onTogglePin = {
                if (!bookmarksRepo.togglePin(bm.id)) {
                    Toast.makeText(ctx, BroI18n.tr("El dock ya tiene 5 accesos fijados", "Dock already has 5 pinned shortcuts"), Toast.LENGTH_SHORT).show()
                }
            },
            onEdit = { ui.editingBookmark = bm },
            onRemoveShortcut = { ui.pendingRemoveShortcut = bm },
            onDeleteBookmark = { ui.pendingDeleteBookmark = bm },
        )
    }
    ui.pendingRemoveShortcut?.let { bm ->
        LauncherConfirmDialog(
            title = BroI18n.tr("¿Quitar acceso directo?", "Remove shortcut?", "Retirer le raccourci ?"),
            message = BroI18n.tr(
                "Se quitará \"${bm.title}\" de la pantalla de inicio (el marcador seguirá guardado en el cajón).",
                "\"${bm.title}\" will be removed from the home screen (the bookmark stays in your drawer).",
                "\"${bm.title}\" sera retiré de l'accueil (le favori restera dans le tiroir).",
            ),
            confirmLabel = BroI18n.tr("Quitar", "Remove", "Retirer"),
            onDismiss = { ui.pendingRemoveShortcut = null },
            onConfirm = {
                if (bm.homeSlot in 0 until 16) bookmarksRepo.removeFromHome(bm.id)
                if (bm.pinned) bookmarksRepo.setPinned(bm.id, false)
            },
        )
    }
    ui.pendingDeleteBookmark?.let { bm ->
        LauncherConfirmDialog(
            title = BroI18n.tr("¿Eliminar marcador?", "Delete bookmark?", "Supprimer le favori ?"),
            message = BroI18n.tr(
                "Se eliminará \"${bm.title}\" por completo de la pantalla de inicio, del dock y del cajón de marcadores.",
                "\"${bm.title}\" will be permanently deleted from your home screen, dock, and bookmarks.",
                "\"${bm.title}\" sera définitivement supprimé de l'accueil, du dock et des favoris.",
            ),
            confirmLabel = BroI18n.tr("Eliminar", "Delete", "Supprimer"),
            onDismiss = { ui.pendingDeleteBookmark = null },
            onConfirm = { bookmarksRepo.remove(bm.id) },
        )
    }
    if (ui.showAddDialog || ui.editingBookmark != null) {
        val cur = ui.editingBookmark
        BookmarkEditorDialog(cur, { ui.showAddDialog = false; ui.editingBookmark = null }) { title, url, category ->
            if (cur == null) bookmarksRepo.add(title, url, category)
            else bookmarksRepo.update(cur.copy(title = title.ifEmpty { cur.title }, url = url, category = category))
        }
    }
    BroBurnConfirmDialog(ui, controller, historyRepo, tutorialPrefs, ctx)
    ui.pendingDownload?.let { req ->
        DownloadConfirmDialog(
            request = req,
            downloadsRepo = downloadsRepo,
            onDismiss = { ui.pendingDownload = null },
            onConfirm = { opts ->
                ui.pendingDownload = null
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
                    !com.danymaxapps.navegadorbro.downloads.DownloadService.hasNotificationPermission(ctx)
                ) {
                    onRequestNotificationPerm()
                }
                val item = downloadsRepo.enqueue(
                    url = req.url,
                    userAgent = req.userAgent,
                    contentDisposition = req.contentDisposition,
                    mimeType = req.mimeType,
                    fileNameOverride = opts.fileName,
                    subFolder = opts.subFolder,
                    wifiOnly = opts.wifiOnly,
                    notifyOnComplete = opts.notifyOnComplete,
                    referer = req.referer,
                    origin = req.origin,
                    extraHeaders = req.extraHeaders,
                    isIncognito = req.isIncognito,
                )
                val toastMsg = if (opts.wifiOnly && !downloadsRepo.isOnWifi()) {
                    BroI18n.tr(
                        "${item.fileName} en espera de Wi-Fi",
                        "${item.fileName} waiting for Wi-Fi",
                        "${item.fileName} en attente du Wi-Fi",
                    )
                } else {
                    BroI18n.tr(
                        "Descargando ${item.fileName} (multi-hilo)",
                        "Downloading ${item.fileName} (multi-thread)",
                        "Téléchargement de ${item.fileName}",
                    )
                }
                Toast.makeText(ctx, toastMsg, Toast.LENGTH_SHORT).show()
            },
        )
    }
    if (ui.showBackup) {
        BackupDialog(
            onDismiss = { ui.showBackup = false },
            onExport = {
                val stamp = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(java.util.Date())
                appLaunchers.exportBackup("NavegadorBro_Backup_$stamp.json")
            },
            onImport = {
                appLaunchers.importBackup()
            },
            onImportExternalBookmarks = {
                appLaunchers.importExternalBookmarks()
            },
            onExportBookmarksHtml = {
                val stamp = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(java.util.Date())
                appLaunchers.exportBookmarksHtml("NavegadorBro_Marcadores_$stamp.html")
            },
        )
    }
    ui.webHitTarget?.let { target ->
        WebLinkContextMenu(
            target = target,
            onDismiss = { ui.webHitTarget = null },
            onOpenNewTab = { url -> controller.openUrl(url, forceNewTab = true) },
            onOpenIncognito = { url -> controller.openUrl(url, forceNewTab = true, incognito = true) },
            onCopyUrl = { url ->
                val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                cm.setPrimaryClip(android.content.ClipData.newPlainText("URL", url))
                Toast.makeText(ctx, BroI18n.tr("Enlace copiado", "Link copied"), Toast.LENGTH_SHORT).show()
            },
            onShareUrl = { url ->
                val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(android.content.Intent.EXTRA_TEXT, url)
                }
                ctx.startActivity(android.content.Intent.createChooser(intent, BroI18n.tr("Compartir enlace", "Share link")))
            },
            onDownloadImage = { imgUrl ->
                val ua = activeTab?.webView?.settings?.userAgentString.orEmpty()
                val item = downloadsRepo.enqueue(
                    url = imgUrl,
                    userAgent = ua,
                    contentDisposition = "",
                    mimeType = "image/*",
                    referer = activeTab?.currentUrl.orEmpty(),
                    isIncognito = activeTab?.isIncognito == true,
                )
                Toast.makeText(ctx, BroI18n.tr("Descargando ${item.fileName}", "Downloading ${item.fileName}"), Toast.LENGTH_SHORT).show()
            },
            onSearchImageWithLens = { imgUrl ->
                val encoded = java.net.URLEncoder.encode(imgUrl, "UTF-8")
                controller.openUrl(com.danymaxapps.navegadorbro.theme.BroUrls.LENS_UPLOAD_BY_URL + encoded, forceNewTab = true)
            },
        )
    }
    if (ui.showWallpaperDialog) {
        val hasCustom = ui.wallpaperVersion > 0 && wallpaperFile.exists()
        AlertDialog(
            onDismissRequest = { ui.showWallpaperDialog = false },
            containerColor = androidx.compose.ui.graphics.Color(0xFF141E30),
            titleContentColor = androidx.compose.ui.graphics.Color.White,
            textContentColor = androidx.compose.ui.graphics.Color(0xFFCBD5E1),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
            title = { Text(BroI18n.tr("Fondo de pantalla", "Wallpaper", "Fond d'écran")) },
            text = {
                Text(
                    BroI18n.tr(
                        "Personaliza el escritorio de Navegador Bro eligiendo una imagen de tu galería o restaura el fondo oficial Familia Bro.",
                        "Customize the Bro Browser home screen with any photo from your gallery or restore the official Familia Bro wallpaper.",
                        "Personnalisez l'écran d'accueil avec une image de votre galerie ou restaurez le fond officiel Familia Bro.",
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    ui.showWallpaperDialog = false
                    appLaunchers.pickWallpaper()
                }) { Text(BroI18n.tr("Elegir de galería", "Choose from gallery", "Choisir dans la galerie"), color = androidx.compose.ui.graphics.Color(0xFF38BDF8)) }
            },
            dismissButton = {
                if (hasCustom) {
                    TextButton(onClick = {
                        ui.showWallpaperDialog = false
                        wallpaperFile.delete()
                        ui.wallpaperVersion = 0
                        Toast.makeText(ctx, BroI18n.tr("Fondo original restaurado", "Default wallpaper restored", "Fond par défaut restauré"), Toast.LENGTH_SHORT).show()
                    }) { Text(BroI18n.tr("Restaurar original", "Restore default", "Restaurer par défaut"), color = androidx.compose.ui.graphics.Color(0xFFF472B6)) }
                } else {
                    TextButton(onClick = { ui.showWallpaperDialog = false }) {
                        Text(BroI18n.tr("Cancelar", "Cancel", "Annuler"), color = com.danymaxapps.navegadorbro.theme.BroColors.TextMuted)
                    }
                }
            },
        )
    }
    if (ui.showAbout) {
        val wvVer = remember(ctx) {
            runCatching { androidx.webkit.WebViewCompat.getCurrentWebViewPackage(ctx)?.versionName }.getOrNull().orEmpty().ifBlank { "?" }
        }
        AlertDialog(
            onDismissRequest = { ui.showAbout = false },
            containerColor = androidx.compose.ui.graphics.Color(0xFF141E30),
            titleContentColor = androidx.compose.ui.graphics.Color.White,
            textContentColor = androidx.compose.ui.graphics.Color(0xFFCBD5E1),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
            title = { Text(BroI18n.tr("Navegador Bro v$appVersion", "Bro Browser v$appVersion", "Navigateur Bro v$appVersion")) },
            text = {
                Text(
                    BroI18n.tr(
                        "Navegador Launcher ligero con Bro AI, descargas multi-hilo y Escudo Web.\nFamilia Bro · DanyMax.\n\nMotor WebView: $wvVer",
                        "Lightweight Browser Launcher with Bro AI, multi-thread downloads & Web Shield.\nFamilia Bro · DanyMax.\n\nWebView engine: $wvVer",
                        "Navigateur Launcher léger avec Bro AI, téléchargements rapides et Bouclier Web.\nFamilia Bro · DanyMax.\n\nMoteur WebView : $wvVer",
                    ),
                )
            },
            confirmButton = { TextButton(onClick = { ui.showAbout = false }) { Text(BroI18n.tr("Cerrar", "Close", "Fermer"), color = androidx.compose.ui.graphics.Color(0xFF38BDF8)) } },
        )
    }
}
