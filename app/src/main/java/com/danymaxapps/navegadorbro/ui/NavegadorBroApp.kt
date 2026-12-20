package com.danymaxapps.navegadorbro.ui

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danymaxapps.navegadorbro.browser.BroWebViewHost
import com.danymaxapps.navegadorbro.browser.BrowserController
import com.danymaxapps.navegadorbro.data.BookmarksRepository
import com.danymaxapps.navegadorbro.data.BroBookmark
import com.danymaxapps.navegadorbro.data.HistoryRepository
import com.danymaxapps.navegadorbro.data.WeatherService
import com.danymaxapps.navegadorbro.downloads.DownloadRepository
import com.danymaxapps.navegadorbro.downloads.DownloadStatus
import com.danymaxapps.navegadorbro.i18n.BroI18n
import com.danymaxapps.navegadorbro.theme.BroColors
import kotlinx.coroutines.launch

@Composable
fun NavegadorBroApp(
    controller: BrowserController,
    bookmarksRepo: BookmarksRepository,
    weatherService: WeatherService,
    downloadsRepo: DownloadRepository,
    isInPipMode: Boolean = false,
    openFeedRequestCount: Int = 0,
    closeFeedRequestCount: Int = 0,
    pendingAiFeedContext: com.danymaxapps.navegadorbro.ai.BroAiPageContext? = null,
    pendingAiFeedRequestCount: Int = 0,
    onFullscreenVideoChanged: (Boolean) -> Unit = {},
    onVoiceSearch: () -> Unit,
    onOpenLens: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val historyRepo = remember { HistoryRepository(ctx) }
    val shieldRepo = remember { com.danymaxapps.navegadorbro.data.ShieldRepository(ctx) }
    val broAiRepo = remember { com.danymaxapps.navegadorbro.ai.BroAiRepository(ctx) }
    val broFeedRepo = remember { com.danymaxapps.navegadorbro.feed.BroFeedRepository(ctx) }
    val allBookmarks by bookmarksRepo.items.collectAsState()
    val downloads by downloadsRepo.items.collectAsState()
    val historyEntries by historyRepo.entries.collectAsState()
    val shieldConfig by shieldRepo.config.collectAsState()
    val feedState by broFeedRepo.state.collectAsState()
    val pinned = remember(allBookmarks) { allBookmarks.filter { it.pinned }.take(BookmarksRepository.MAX_PINNED) }
    val activeDls = remember(downloads) { downloads.count { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED } }

    var showBookmarks by remember { mutableStateOf(false) }
    var showFeed by remember { mutableStateOf(false) }
    var showFeedSettings by remember { mutableStateOf(false) }
    var broAiPageContext by remember { mutableStateOf<com.danymaxapps.navegadorbro.ai.BroAiPageContext?>(null) }

    androidx.compose.runtime.LaunchedEffect(openFeedRequestCount) {
        if (openFeedRequestCount > 0) {
            showFeed = true
            broFeedRepo.refreshIfNeeded(force = false)
        }
    }
    androidx.compose.runtime.LaunchedEffect(closeFeedRequestCount) {
        if (closeFeedRequestCount > 0) {
            showFeed = false
        }
    }
    androidx.compose.runtime.LaunchedEffect(pendingAiFeedRequestCount) {
        if (pendingAiFeedRequestCount > 0 && pendingAiFeedContext != null) {
            showFeed = false
            broAiPageContext = pendingAiFeedContext
            controller.openBroAiTab()
        }
    }

    var showTabs by remember { mutableStateOf(false) }
    var showDownloads by remember { mutableStateOf(false) }
    var showMedia by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var showShield by remember { mutableStateOf(false) }
    var showShieldFilters by remember { mutableStateOf(false) }
    var updatingFilters by remember { mutableStateOf(false) }
    var showBackup by remember { mutableStateOf(false) }
    var showPageMenu by remember { mutableStateOf(false) }
    var showFindInPage by remember { mutableStateOf(false) }
    var showBurnConfirm by remember { mutableStateOf(false) }
    var pendingAutoDl by remember { mutableStateOf<List<String>?>(null) }
    var blockedRedirectUrl by remember { mutableStateOf<String?>(null) }
    var httpsFallbackUrl by remember { mutableStateOf<String?>(null) }
    var customVideoView by remember { mutableStateOf<android.view.View?>(null) }
    var customVideoCallback by remember { mutableStateOf<android.webkit.WebChromeClient.CustomViewCallback?>(null) }
    var actionBookmark by remember { mutableStateOf<Pair<BroBookmark, androidx.compose.ui.unit.IntOffset>?>(null) }
    var editingBookmark by remember { mutableStateOf<BroBookmark?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    val tutorialPrefs = remember(ctx) { ctx.getSharedPreferences("bro_prefs", android.content.Context.MODE_PRIVATE) }
    var feedEnabled by remember { mutableStateOf(tutorialPrefs.getBoolean("feed_enabled", true)) }
    var feedOnRight by remember { mutableStateOf(tutorialPrefs.getBoolean("feed_on_right", false)) }
    var showTutorial by remember { mutableStateOf(!tutorialPrefs.getBoolean("tutorial_v1_seen", false)) }
    val dismissTutorial: () -> Unit = {
        showTutorial = false
        tutorialPrefs.edit().putBoolean("tutorial_v1_seen", true).apply()
    }
    var showWallpaperDialog by remember { mutableStateOf(false) }
    var webHitTarget by remember { mutableStateOf<WebHitTarget?>(null) }
    val wallpaperFile = remember { java.io.File(ctx.filesDir, "bro_custom_wallpaper.img") }
    var wallpaperVersion by remember { mutableIntStateOf(if (wallpaperFile.exists()) 1 else 0) }
    val appVersion = remember(ctx) {
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull().orEmpty().ifBlank { "2.2.0" }
    }

    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { broAiRepo.releaseResources() }
    }

    val broBridge = remember(bookmarksRepo, controller, historyRepo, shieldRepo, downloadsRepo) {
        com.danymaxapps.navegadorbro.ai.BroBrowserBridge(
            bookmarksRepo = bookmarksRepo,
            controller = controller,
            historyRepo = historyRepo,
            shieldRepo = shieldRepo,
            downloadsRepo = downloadsRepo,
            onOpenUrlInBrowser = { url, incog ->
                controller.openUrl(url, forceNewTab = true, incognito = incog)
            },
            onOpenUrlsInTabs = { urls, incog ->
                val opened = controller.openUrlsInNewTabs(urls, incognito = incog, switchToFirst = true)
                if (opened > 0) {
                    Toast.makeText(
                        ctx,
                        BroI18n.tr("$opened pestañas abiertas", "$opened tabs opened", "$opened onglets ouverts"),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
                opened
            },
            onBurnSession = {
                com.danymaxapps.navegadorbro.browser.SessionBurner.burnAll(ctx, controller, historyRepo)
            },
        )
    }

    val openUrlOrBroAi: (String) -> Unit = { url ->
        if (url == BroBookmark.BRO_AI_URL) {
            broAiPageContext = null
            controller.openBroAiTab()
        } else {
            controller.openUrl(url)
        }
    }

    val pickWallpaperLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) {
            try {
                ctx.contentResolver.openInputStream(uri)?.use { input ->
                    wallpaperFile.outputStream().use { output -> input.copyTo(output) }
                }
                wallpaperVersion++
                Toast.makeText(ctx, BroI18n.tr("Fondo de pantalla actualizado", "Wallpaper updated", "Fond d'écran mis à jour"), Toast.LENGTH_SHORT).show()
            } catch (_: Exception) {
                Toast.makeText(ctx, BroI18n.tr("No se pudo cargar la imagen", "Could not load image", "Impossible de charger l'image"), Toast.LENGTH_SHORT).show()
            }
        }
    }

    val exportBackupLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            val ok = com.danymaxapps.navegadorbro.data.BackupManager.exportToUri(ctx, uri)
            Toast.makeText(
                ctx,
                if (ok) BroI18n.tr("Copia de seguridad guardada", "Backup saved", "Sauvegarde enregistrée")
                else BroI18n.tr("Error al guardar la copia", "Failed to save backup", "Erreur lors de la sauvegarde"),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }
    val importBackupLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val ok = com.danymaxapps.navegadorbro.data.BackupManager.importFromUri(
                ctx, uri, bookmarksRepo, historyRepo, shieldRepo, broAiMemory = broAiRepo.memory,
            )
            if (ok && shieldRepo.needsMigrationRefresh) {
                scope.launch { shieldRepo.updateAllEnabled() }
            }
            Toast.makeText(
                ctx,
                if (ok) BroI18n.tr("Copia restaurada correctamente", "Backup restored", "Sauvegarde restaurée")
                else BroI18n.tr("Archivo de copia no válido", "Invalid backup file", "Fichier de sauvegarde invalide"),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }
    val importExternalBookmarksLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val res = com.danymaxapps.navegadorbro.data.BookmarkImporter.importFromUri(ctx, uri, bookmarksRepo)
            val msg = when {
                res == null -> BroI18n.tr("No se pudo leer el archivo de marcadores", "Could not read bookmarks file")
                res.added == 0 && res.skippedDuplicates == 0 -> BroI18n.tr("No se encontraron marcadores en el archivo", "No bookmarks found in file")
                res.skippedDuplicates > 0 -> BroI18n.tr(
                    "${res.added} marcadores importados · ${res.skippedDuplicates} duplicados omitidos",
                    "${res.added} bookmarks imported · ${res.skippedDuplicates} duplicates skipped",
                )
                else -> BroI18n.tr("${res.added} marcadores importados", "${res.added} bookmarks imported")
            }
            Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
        }
    }
    val exportBookmarksHtmlLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/html"),
    ) { uri ->
        if (uri != null) {
            val ok = com.danymaxapps.navegadorbro.data.BookmarkImporter.exportToHtmlUri(ctx, uri, bookmarksRepo.items.value)
            Toast.makeText(ctx, if (ok) "Marcadores exportados a HTML" else "Error al exportar marcadores", Toast.LENGTH_SHORT).show()
        }
    }

    var pendingFileCallback by remember { mutableStateOf<android.webkit.ValueCallback<Array<android.net.Uri>>?>(null) }
    var pendingCameraUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var pendingCameraFile by remember { mutableStateOf<java.io.File?>(null) }
    val webFileChooserLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val cb = pendingFileCallback
        pendingFileCallback = null
        val camUri = pendingCameraUri
        val camFile = pendingCameraFile
        pendingCameraUri = null
        pendingCameraFile = null
        if (cb == null) return@rememberLauncherForActivityResult

        val uris: Array<android.net.Uri>? = if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data
            when {
                data?.clipData != null -> Array(data.clipData!!.itemCount) { i -> data.clipData!!.getItemAt(i).uri }
                data?.data != null -> arrayOf(data.data!!)
                camUri != null && camFile != null && camFile.length() > 0L -> arrayOf(camUri)
                else -> null
            }
        } else {
            null
        }
        if (uris == null || (camUri != null && uris.none { it == camUri })) {
            camFile?.delete()
        }
        cb.onReceiveValue(uris)
    }

    val activeTab = controller.activeTab
    val anyOverlay = showTutorial || showFeed || showBookmarks || showTabs || showDownloads || showMedia || showHistory || showShield || showShieldFilters || showPageMenu

    androidx.compose.runtime.LaunchedEffect(Unit) {
        com.danymaxapps.navegadorbro.browser.IncognitoProfileManager.cleanupOrphanedProfiles()
        if (shieldRepo.needsMigrationRefresh) {
            shieldRepo.updateAllEnabled()
        }
        broFeedRepo.refreshIfNeeded(force = false)
    }

    androidx.compose.runtime.LaunchedEffect(allBookmarks) {
        val hosts = allBookmarks.mapNotNull { bm -> bm.host.takeIf { it.isNotEmpty() } }
        if (hosts.isNotEmpty()) {
            com.danymaxapps.navegadorbro.data.FaviconCache.preloadAll(ctx, hosts)
        }
    }

    androidx.compose.runtime.LaunchedEffect(activeTab?.id) {
        showFindInPage = false
        showMedia = false
        showPageMenu = false
    }

    androidx.compose.runtime.LaunchedEffect(blockedRedirectUrl) {
        if (blockedRedirectUrl != null) {
            kotlinx.coroutines.delay(5000L)
            blockedRedirectUrl = null
        }
    }

    androidx.compose.runtime.LaunchedEffect(httpsFallbackUrl) {
        if (httpsFallbackUrl != null) {
            kotlinx.coroutines.delay(8000L)
            httpsFallbackUrl = null
        }
    }

    BackHandler(enabled = true) {
        when {
            customVideoView != null -> {
                customVideoCallback?.onCustomViewHidden()
                customVideoView = null
                customVideoCallback = null
                onFullscreenVideoChanged(false)
            }
            showTutorial -> dismissTutorial()
            showMedia && activeTab != null -> showMedia = false
            showShieldFilters -> showShieldFilters = false
            showShield -> showShield = false
            showHistory -> showHistory = false
            showDownloads -> showDownloads = false
            showTabs -> showTabs = false
            showFeed -> showFeed = false
            showBookmarks -> showBookmarks = false
            showPageMenu -> showPageMenu = false
            drawerState.isOpen -> scope.launch { drawerState.close() }
            showFindInPage && activeTab != null -> showFindInPage = false
            controller.handleBack() -> Unit
            else -> (ctx as? Activity)?.finish()
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        // Keep drawer gestures active when open; on Home, swipe-right opens Bro Feed Discover instead.
        gesturesEnabled = drawerState.isOpen && !anyOverlay,
        drawerContent = {
            SideMenuSheet(
                tabCount = controller.tabs.size,
                activeDownloads = activeDls,
                onHome = { scope.launch { drawerState.close() }; controller.goHome() },
                onBroAi = { scope.launch { drawerState.close() }; broAiPageContext = null; controller.openBroAiTab() },
                onFeedSettings = { scope.launch { drawerState.close() }; showFeedSettings = true },
                onBookmarks = { scope.launch { drawerState.close() }; showBookmarks = true },
                onTabs = { scope.launch { drawerState.close() }; showTabs = true },
                onDownloads = { scope.launch { drawerState.close() }; showDownloads = true },
                onHistory = { scope.launch { drawerState.close() }; showHistory = true },
                onShield = { scope.launch { drawerState.close() }; showShield = true },
                onWallpaper = { scope.launch { drawerState.close() }; showWallpaperDialog = true },
                onBackup = { scope.launch { drawerState.close() }; showBackup = true },
                onTutorial = { scope.launch { drawerState.close() }; showTutorial = true },
                onAbout = { scope.launch { drawerState.close() }; showAbout = true },
            )
        },
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (activeTab == null) {
                HomeScreen(
                    weatherService = weatherService,
                    pinnedBookmarks = pinned,
                    allBookmarks = allBookmarks,
                    historyEntries = historyEntries,
                    customWallpaperFile = if (wallpaperVersion > 0) wallpaperFile else null,
                    wallpaperVersion = wallpaperVersion,
                    incognitoMode = controller.incognitoMode,
                    feedEnabled = feedEnabled,
                    feedOnRight = feedOnRight,
                    onSearchOrUrl = openUrlOrBroAi,
                    onVoiceSearch = onVoiceSearch,
                    onLens = onOpenLens,
                    onOpenBookmarksDrawer = { showBookmarks = true },
                    onOpenTabs = { showTabs = true },
                    onOpenFeed = {
                        showFeed = true
                        scope.launch { broFeedRepo.refreshIfNeeded(force = false) }
                    },
                    onOpenSideMenu = { scope.launch { drawerState.open() } },
                    onLongPressBookmark = { bm, pos -> actionBookmark = bm to pos },
                )
            } else if (activeTab.isBroAi) {
                Column(modifier = Modifier.fillMaxSize().imePadding()) {
                    BroAiScreen(
                        repo = broAiRepo,
                        bridge = broBridge,
                        pageContext = broAiPageContext,
                        onClearPageContext = { broAiPageContext = null },
                        onOpenUrl = { url -> controller.openUrl(url, forceNewTab = true) },
                        onBack = { controller.goHome() },
                        tabCount = controller.tabs.size,
                        onOpenTabs = { showTabs = true },
                        embeddedInTab = true,
                        modifier = Modifier.weight(1f),
                    )
                    if (!isInPipMode) {
                        WebToolbar(
                            canGoForward = false,
                            onOpenMenu = { scope.launch { drawerState.open() } },
                            onBack = { controller.goHome() },
                            onHome = { controller.goHome() },
                            onForward = {},
                            onOpenPageMenu = { showTabs = true },
                            onOpenTabs = { showTabs = true },
                        )
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize().imePadding()) {
                    val bookmarked = bookmarksRepo.containsUrl(activeTab.url)
                    if (!isInPipMode) {
                        WebTopBar(
                            currentUrl = activeTab.url,
                            isBookmarked = bookmarked,
                            isIncognito = activeTab.isIncognito,
                            tabCount = controller.tabs.size,
                            detectedMediaCount = activeTab.detectedMedia.size,
                            bookmarks = allBookmarks,
                            history = historyEntries,
                            onSubmitUrl = { controller.openUrl(it) },
                            onToggleBookmark = {
                                if (bookmarked) {
                                    bookmarksRepo.removeByUrl(activeTab.url)
                                    Toast.makeText(ctx, BroI18n.tr("Eliminado de marcadores", "Removed from bookmarks"), Toast.LENGTH_SHORT).show()
                                } else {
                                    bookmarksRepo.add(activeTab.title.ifBlank { activeTab.host.ifBlank { activeTab.url } }, activeTab.url)
                                    Toast.makeText(ctx, BroI18n.tr("Guardado en marcadores", "Saved to bookmarks"), Toast.LENGTH_SHORT).show()
                                }
                            },
                            onBurnSession = { showBurnConfirm = true },
                            onOpenTabs = { showTabs = true },
                            onOpenMedia = { showMedia = true },
                            onReload = { controller.reload() },
                        )
                        if (showFindInPage) {
                            FindInPageBar(webView = activeTab.webView, onClose = { showFindInPage = false })
                        }
                        if (activeTab.progress in 1..99) {
                            LinearProgressIndicator(
                                progress = { activeTab.progress / 100f },
                                color = BroColors.AccentBlue,
                                trackColor = Color.Transparent,
                                drawStopIndicator = {},
                                gapSize = 0.dp,
                                modifier = Modifier.fillMaxWidth().height(2.5.dp),
                            )
                        }
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        BroWebViewHost(
                            tab = activeTab,
                            onDownloadRequest = { url, ua, disp, mime ->
                                pendingAutoDl = listOf(url, ua, disp, mime)
                            },
                            onPageVisited = { u, t -> historyRepo.record(u, t) },
                            onRedirectBlocked = { target -> blockedRedirectUrl = target },
                            onHttpsFallback = { httpUrl -> httpsFallbackUrl = httpUrl },
                            onCustomViewChanged = { view, cb ->
                                customVideoView = view
                                customVideoCallback = cb
                                onFullscreenVideoChanged(view != null)
                            },
                            onLongPressTarget = { target -> webHitTarget = target },
                            onShowFileChooser = { callback, params ->
                                pendingFileCallback?.onReceiveValue(null)
                                pendingFileCallback = callback
                                pendingCameraFile?.delete()
                                pendingCameraFile = null
                                pendingCameraUri = null

                                val acceptTypes = params?.acceptTypes?.filter { it.isNotBlank() }.orEmpty()
                                val allowMultiple = params?.mode == android.webkit.WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE
                                val acceptsImages = acceptTypes.isEmpty() || acceptTypes.any {
                                    it.equals("*/*", ignoreCase = true) ||
                                        it.startsWith("image/", ignoreCase = true) ||
                                        it.equals(".jpg", ignoreCase = true) ||
                                        it.equals(".jpeg", ignoreCase = true) ||
                                        it.equals(".png", ignoreCase = true) ||
                                        it.equals(".webp", ignoreCase = true)
                                }
                                val mimeTypes = acceptTypes.filter { it.contains('/') }.distinct()
                                val contentType = when {
                                    mimeTypes.size == 1 && acceptTypes.size == 1 -> mimeTypes[0]
                                    mimeTypes.isNotEmpty() && mimeTypes.all { it.startsWith("image/", ignoreCase = true) } -> "image/*"
                                    else -> "*/*"
                                }
                                val contentIntent = android.content.Intent(android.content.Intent.ACTION_GET_CONTENT).apply {
                                    addCategory(android.content.Intent.CATEGORY_OPENABLE)
                                    type = contentType
                                    if (mimeTypes.size > 1 && contentType == "*/*") {
                                        putExtra(android.content.Intent.EXTRA_MIME_TYPES, mimeTypes.toTypedArray())
                                    }
                                    if (allowMultiple) {
                                        putExtra(android.content.Intent.EXTRA_ALLOW_MULTIPLE, true)
                                    }
                                }

                                val initialIntents = mutableListOf<android.content.Intent>()
                                if (acceptsImages) {
                                    runCatching {
                                        val dir = java.io.File(ctx.cacheDir, "camera_uploads").apply { mkdirs() }
                                        val cutoff = System.currentTimeMillis() - 3_600_000L
                                        dir.listFiles()?.forEach { f -> if (f.lastModified() < cutoff) f.delete() }
                                        val photoFile = java.io.File.createTempFile("lens_cam_", ".jpg", dir)
                                        val photoUri = androidx.core.content.FileProvider.getUriForFile(
                                            ctx,
                                            "${ctx.packageName}.fileprovider",
                                            photoFile,
                                        )
                                        pendingCameraFile = photoFile
                                        pendingCameraUri = photoUri
                                        initialIntents += android.content.Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE).apply {
                                            putExtra(android.provider.MediaStore.EXTRA_OUTPUT, photoUri)
                                            addFlags(
                                                android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                                                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
                                            )
                                        }
                                    }
                                }

                                val chooser = android.content.Intent.createChooser(
                                    contentIntent,
                                    params?.title?.takeIf { it.isNotBlank() }
                                        ?: com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Elegir archivo", "Choose file", "Choisir un fichier"),
                                ).apply {
                                    if (initialIntents.isNotEmpty()) {
                                        putExtra(android.content.Intent.EXTRA_INITIAL_INTENTS, initialIntents.toTypedArray())
                                    }
                                }
                                try {
                                    webFileChooserLauncher.launch(chooser)
                                    true
                                } catch (_: Exception) {
                                    pendingFileCallback = null
                                    pendingCameraUri = null
                                    pendingCameraFile?.delete()
                                    pendingCameraFile = null
                                    false
                                }
                            },
                            onOpenNewTab = { url -> controller.openUrl(url, forceNewTab = true) },
                            pullToRefreshEnabled = !isInPipMode && customVideoView == null,
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (!isInPipMode && (blockedRedirectUrl != null || httpsFallbackUrl != null)) {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
                            ) {
                                blockedRedirectUrl?.let { blockedUrl ->
                                    val bHost = try { android.net.Uri.parse(blockedUrl).host.orEmpty().removePrefix("www.") } catch (_: Exception) { blockedUrl }
                                    ShieldFloatingBanner(
                                        message = com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Bloqueada: $bHost", "Blocked: $bHost", "Bloquée : $bHost"),
                                        actionLabel = com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Permitir", "Allow", "Autoriser"),
                                        accentColor = Color(0xFF22D3EE),
                                        onAction = {
                                            blockedRedirectUrl = null
                                            com.danymaxapps.navegadorbro.browser.AdBlocker.allowRedirectHostForSession(blockedUrl)
                                            controller.openUrl(blockedUrl)
                                        },
                                        onDismiss = { blockedRedirectUrl = null },
                                    )
                                }
                                httpsFallbackUrl?.let { httpUrl ->
                                    val hHost = try { android.net.Uri.parse(httpUrl).host.orEmpty().removePrefix("www.") } catch (_: Exception) { httpUrl }
                                    ShieldFloatingBanner(
                                        message = com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Sin HTTPS: $hHost", "No HTTPS: $hHost", "Sans HTTPS : $hHost"),
                                        actionLabel = com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Abrir igual", "Open anyway", "Ouvrir"),
                                        accentColor = Color(0xFFF59E0B),
                                        onAction = {
                                            httpsFallbackUrl = null
                                            com.danymaxapps.navegadorbro.browser.HttpsOnlyGuard.allowHostForSession(httpUrl)
                                            controller.openUrl(httpUrl)
                                        },
                                        onDismiss = { httpsFallbackUrl = null },
                                    )
                                }
                            }
                        }
                    }
                    if (!isInPipMode) {
                        WebToolbar(
                            canGoForward = activeTab.canGoForward,
                            onOpenMenu = { scope.launch { drawerState.open() } },
                            onBack = { controller.handleBack() },
                            onHome = { showFindInPage = false; controller.goHome() },
                            onForward = { controller.goForward() },
                            onOpenPageMenu = { showPageMenu = true },
                            onOpenTabs = { showTabs = true },
                        )
                    }
                }
            }

            customVideoView?.let { videoView ->
                key(videoView) {
                    androidx.compose.ui.viewinterop.AndroidView(
                        factory = {
                            (videoView.parent as? android.view.ViewGroup)?.removeView(videoView)
                            videoView
                        },
                        modifier = Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black),
                    )
                }
            }

            if (showPageMenu && activeTab != null && !activeTab.isBroAi) {
                WebPageMenuPopup(
                    title = activeTab.title,
                    host = activeTab.host.removePrefix("www."),
                    faviconUrl = activeTab.faviconUrl,
                    readerMode = activeTab.readerMode,
                    desktopMode = activeTab.desktopMode,
                    darkWebMode = activeTab.darkWebMode,
                    onDismiss = { showPageMenu = false },
                    onReload = { controller.reload() },
                    onOpenWithBroAi = {
                        scope.launch {
                            broAiPageContext = com.danymaxapps.navegadorbro.ai.BroPageExtractor.extract(
                                activeTab.webView, activeTab.title, activeTab.url,
                            )
                            controller.openBroAiTab()
                        }
                    },
                    onOpenWithGemini = {
                        val cleanUrl = com.danymaxapps.navegadorbro.browser.TrackingCleaner.cleanUrl(activeTab.url)
                        val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        cm.setPrimaryClip(android.content.ClipData.newPlainText("URL", cleanUrl))
                        controller.openInGeminiWithUrl(cleanUrl)
                        Toast.makeText(
                            ctx,
                            BroI18n.tr(
                                "Abriendo en Gemini · Enlace listo",
                                "Opening in Gemini · Link ready",
                                "Ouverture dans Gemini · Lien prêt",
                            ),
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                    onTranslate = {
                        val wv = activeTab.webView
                        if (wv != null) {
                            Toast.makeText(ctx, BroI18n.tr("Traduciendo página...", "Translating page...", "Traduction en cours..."), Toast.LENGTH_SHORT).show()
                            scope.launch {
                                val count = com.danymaxapps.navegadorbro.browser.PageTranslator.translatePage(wv)
                                Toast.makeText(
                                    ctx,
                                    if (count > 0) BroI18n.tr("Página traducida", "Page translated", "Page traduite")
                                    else BroI18n.tr("No se pudo traducir esta página", "Could not translate this page", "Impossible de traduire cette page"),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        }
                    },
                    onToggleReader = {
                        activeTab.toggleReaderMode()
                        Toast.makeText(
                            ctx,
                            if (activeTab.readerMode) BroI18n.tr("Modo lectura activado", "Reader mode enabled")
                            else BroI18n.tr("Modo lectura desactivado", "Reader mode disabled"),
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                    onFindInPage = { showFindInPage = true },
                    onToggleDesktop = {
                        activeTab.toggleDesktopMode()
                        Toast.makeText(
                            ctx,
                            if (activeTab.desktopMode) BroI18n.tr("Versión de escritorio", "Desktop site")
                            else BroI18n.tr("Versión móvil", "Mobile site"),
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                    onToggleDarkWeb = {
                        activeTab.toggleDarkWebMode()
                        Toast.makeText(
                            ctx,
                            if (activeTab.darkWebMode) BroI18n.tr("Modo oscuro web activado", "Web dark mode enabled")
                            else BroI18n.tr("Modo oscuro web desactivado", "Web dark mode disabled"),
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                    onInstallApp = {
                        scope.launch {
                            com.danymaxapps.navegadorbro.browser.WebAppShortcutHelper.pinWebsite(
                                ctx, activeTab.url, activeTab.title, activeTab.faviconUrl,
                            )
                        }
                    },
                    onShare = {
                        val cleanUrl = com.danymaxapps.navegadorbro.browser.TrackingCleaner.cleanUrl(activeTab.url)
                        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(android.content.Intent.EXTRA_SUBJECT, activeTab.title)
                            putExtra(android.content.Intent.EXTRA_TEXT, cleanUrl)
                        }
                        ctx.startActivity(android.content.Intent.createChooser(intent, BroI18n.tr("Compartir página", "Share page", "Partager la page")))
                    },
                    onCopyUrl = {
                        val cleanUrl = com.danymaxapps.navegadorbro.browser.TrackingCleaner.cleanUrl(activeTab.url)
                        val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        cm.setPrimaryClip(android.content.ClipData.newPlainText("URL", cleanUrl))
                        Toast.makeText(
                            ctx,
                            if (cleanUrl != activeTab.url) BroI18n.tr("Enlace limpio copiado", "Clean link copied")
                            else BroI18n.tr("Enlace copiado", "Link copied"),
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                )
            }

            AnimatedVisibility(showBookmarks, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
                BookmarksDrawerScreen(allBookmarks, openUrlOrBroAi, { showAddDialog = true }, { bm, pos -> actionBookmark = bm to pos }, { showBookmarks = false })
            }
            AnimatedVisibility(showTabs, enter = slideInVertically { it / 5 } + fadeIn(), exit = slideOutVertically { it / 5 } + fadeOut()) {
                TabsSwitcherScreen(
                    tabs = controller.tabs,
                    activeIndex = controller.activeIndex,
                    incognitoMode = controller.incognitoMode,
                    onSelect = { controller.selectTab(it) },
                    onCloseTab = { controller.closeTab(it) },
                    onNewTab = { controller.goHome() },
                    onToggleIncognito = {
                        val enabled = controller.toggleIncognitoMode()
                        val msg = if (enabled) {
                            BroI18n.tr("Modo incógnito activado", "Incognito mode enabled")
                        } else {
                            BroI18n.tr("Modo normal · Pestañas incógnito eliminadas", "Normal mode · Incognito tabs cleared")
                        }
                        Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
                    },
                    onCloseAll = { controller.closeAllTabs() },
                    onBack = { showTabs = false },
                )
            }
            AnimatedVisibility(showDownloads, enter = slideInVertically { it / 5 } + fadeIn(), exit = slideOutVertically { it / 5 } + fadeOut()) {
                DownloadsScreen(
                    items = downloads,
                    onBack = { showDownloads = false },
                    onAddUrl = { downloadsRepo.enqueue(it) },
                    onPause = { downloadsRepo.pause(it) },
                    onResume = { downloadsRepo.resume(it) },
                    onOpen = { downloadsRepo.openFile(ctx, it) },
                    onDelete = { id, deleteFile -> downloadsRepo.delete(id, deleteFile) },
                    onDeleteBatch = { ids, deleteFiles -> downloadsRepo.deleteBatch(ids, deleteFiles) },
                )
            }
            AnimatedVisibility(showHistory, enter = slideInVertically { it / 5 } + fadeIn(), exit = slideOutVertically { it / 5 } + fadeOut()) {
                HistoryScreen(
                    entries = historyEntries,
                    onBack = { showHistory = false },
                    onOpenUrl = { showHistory = false; controller.openUrl(it) },
                    onDeleteEntry = { historyRepo.remove(it) },
                    onClearAll = { historyRepo.clearAll(); Toast.makeText(ctx, BroI18n.tr("Historial borrado", "History cleared"), Toast.LENGTH_SHORT).show() },
                )
            }
            AnimatedVisibility(showShield, enter = slideInVertically { it / 5 } + fadeIn(), exit = slideOutVertically { it / 5 } + fadeOut()) {
                ShieldScreen(
                    config = shieldConfig,
                    currentSiteHost = activeTab?.takeUnless { it.isBroAi }?.host?.removePrefix("www.").orEmpty(),
                    onBack = { showShield = false },
                    onToggleStandardMode = { enabled ->
                        shieldRepo.setStandardMode(enabled)
                        if (activeTab != null && !activeTab.isBroAi) controller.reload()
                    },
                    onToggleAdBlock = {
                        shieldRepo.setAdBlockEnabled(it)
                        if (activeTab != null && !activeTab.isBroAi) controller.reload()
                    },
                    onToggleAntiRedirect = { shieldRepo.setAntiRedirectEnabled(it) },
                    onToggleHttpsOnly = { shieldRepo.setHttpsOnlyEnabled(it) },
                    onOpenFilters = { showShieldFilters = true },
                    onAddWhitelist = { domain ->
                        shieldRepo.addWhitelist(domain)
                        Toast.makeText(ctx, BroI18n.tr("Añadido a lista blanca", "Added to whitelist"), Toast.LENGTH_SHORT).show()
                        val cleanDomain = domain.trim().lowercase().removePrefix("https://").removePrefix("http://")
                            .substringBefore('/').removePrefix("www.")
                        val curHost = activeTab?.takeUnless { it.isBroAi }?.host?.removePrefix("www.").orEmpty().lowercase()
                        if (curHost.isNotEmpty() && cleanDomain.isNotEmpty() && (curHost == cleanDomain || curHost.endsWith(".$cleanDomain"))) {
                            controller.reload()
                        }
                    },
                    onRemoveWhitelist = { domain ->
                        shieldRepo.removeWhitelist(domain)
                        val curHost = activeTab?.takeUnless { it.isBroAi }?.host?.removePrefix("www.").orEmpty().lowercase()
                        if (curHost.isNotEmpty() && (curHost == domain || curHost.endsWith(".$domain"))) {
                            controller.reload()
                        }
                    },
                )
            }
            AnimatedVisibility(showShieldFilters, enter = slideInVertically { it / 5 } + fadeIn(), exit = slideOutVertically { it / 5 } + fadeOut()) {
                ShieldFiltersSubScreen(
                    lists = shieldConfig.lists,
                    updating = updatingFilters,
                    onBack = { showShieldFilters = false },
                    onUpdateAll = {
                        if (!updatingFilters) {
                            updatingFilters = true
                            scope.launch {
                                val n = shieldRepo.updateAllEnabled()
                                updatingFilters = false
                                Toast.makeText(ctx, BroI18n.tr("Filtros actualizados ($n listas)", "Filters updated ($n lists)"), Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onToggleList = { id ->
                        val needsDownload = shieldRepo.toggleList(id)
                        if (needsDownload && !updatingFilters) {
                            updatingFilters = true
                            scope.launch {
                                val ok = shieldRepo.updateSingle(id)
                                updatingFilters = false
                                if (ok) {
                                    Toast.makeText(ctx, BroI18n.tr("Filtro descargado", "Filter downloaded"), Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    },
                    onAddCustomList = { name, url ->
                        val id = shieldRepo.addCustomList(name, url)
                        if (id.isEmpty()) {
                            Toast.makeText(
                                ctx,
                                BroI18n.tr("URL inválida o ya añadida", "Invalid or duplicate URL", "URL invalide ou déjà ajoutée"),
                                Toast.LENGTH_SHORT,
                            ).show()
                        } else if (!updatingFilters) {
                            updatingFilters = true
                            scope.launch {
                                val ok = shieldRepo.updateSingle(id)
                                updatingFilters = false
                                Toast.makeText(
                                    ctx,
                                    if (ok) BroI18n.tr("Filtro descargado", "Filter downloaded")
                                    else BroI18n.tr("No se pudo descargar el filtro", "Could not download filter"),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        }
                    },
                    onRemoveCustomList = { shieldRepo.removeCustomList(it) },
                )
            }
            AnimatedVisibility(showMedia && activeTab != null && !activeTab.isBroAi, enter = slideInVertically { it / 5 } + fadeIn(), exit = slideOutVertically { it / 5 } + fadeOut()) {
                activeTab?.let { tab ->
                    MediaSnifferScreen(
                        items = tab.detectedMedia,
                        userAgent = tab.webView?.settings?.userAgentString.orEmpty(),
                        isIncognito = tab.isIncognito,
                        pagePosterUrl = tab.pagePosterUrl,
                        onBack = { showMedia = false },
                        onRescan = {
                            com.danymaxapps.navegadorbro.browser.VideoThumbnailLoader.clearFailed()
                            tab.scanDomMedia()
                        },
                        onDownload = { m ->
                            val ua = tab.webView?.settings?.userAgentString.orEmpty()
                            val ref = m.referer.ifBlank { tab.url }
                            downloadsRepo.enqueue(
                                url = m.url,
                                userAgent = ua,
                                mimeType = m.mimeType,
                                fileNameOverride = m.name,
                                referer = ref,
                                origin = m.origin,
                                extraHeaders = m.extraHeaders,
                                isIncognito = tab.isIncognito,
                            )
                            Toast.makeText(ctx, BroI18n.tr("Descargando ${m.name}", "Downloading ${m.name}"), Toast.LENGTH_SHORT).show()
                        },
                    )
                }
            }
            AnimatedVisibility(
                showFeed,
                enter = androidx.compose.animation.slideInHorizontally { if (feedOnRight) it else -it } + fadeIn(),
                exit = androidx.compose.animation.slideOutHorizontally { if (feedOnRight) it else -it } + fadeOut(),
            ) {
                BroFeedScreen(
                    state = feedState,
                    isRightSide = feedOnRight,
                    onOpenArticle = { article ->
                        showFeed = false
                        controller.openUrl(article.url, forceNewTab = true)
                    },
                    onToggleFollow = { topic ->
                        val followed = broFeedRepo.toggleFollowTopic(topic, broAiRepo.memory)
                        Toast.makeText(
                            ctx,
                            if (followed) {
                                BroI18n.tr(
                                    "Siguiendo «$topic» · Guardado en Bro AI",
                                    "Following «$topic» · Saved to Bro AI",
                                    "Suivi «$topic» · Enregistré dans Bro AI",
                                )
                            } else {
                                BroI18n.tr(
                                    "Dejaste de seguir «$topic»",
                                    "Unfollowed «$topic»",
                                    "Ne suit plus «$topic»",
                                )
                            },
                            Toast.LENGTH_SHORT,
                        ).show()
                        if (followed) {
                            scope.launch { broFeedRepo.refreshIfNeeded(force = true) }
                        }
                    },
                    onHideArticle = { article ->
                        broFeedRepo.hideArticle(article.id)
                        Toast.makeText(
                            ctx,
                            BroI18n.tr("Noticia ocultada", "Article hidden", "Article masqué"),
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                    onMuteTopic = { topic ->
                        broFeedRepo.muteTopic(topic, broAiRepo.memory)
                        Toast.makeText(
                            ctx,
                            BroI18n.tr(
                                "Ocultado «$topic» · Guardado en Bro AI",
                                "Muted «$topic» · Saved to Bro AI",
                                "Masqué «$topic» · Enregistré dans Bro AI",
                            ),
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                    onUnmuteTopic = { topic ->
                        broFeedRepo.unmuteTopic(topic, broAiRepo.memory)
                        Toast.makeText(
                            ctx,
                            BroI18n.tr("Restaurado «$topic»", "Restored «$topic»", "Restauré «$topic»"),
                            Toast.LENGTH_SHORT,
                        ).show()
                        scope.launch { broFeedRepo.refreshIfNeeded(force = true) }
                    },
                    onBookmarkArticle = { article ->
                        bookmarksRepo.add(article.title.take(60), article.url, "Noticias")
                        Toast.makeText(ctx, BroI18n.tr("Guardado en marcadores", "Saved to bookmarks"), Toast.LENGTH_SHORT).show()
                    },
                    onShareArticle = { article ->
                        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(android.content.Intent.EXTRA_SUBJECT, article.title)
                            putExtra(android.content.Intent.EXTRA_TEXT, article.url)
                        }
                        ctx.startActivity(android.content.Intent.createChooser(intent, BroI18n.tr("Compartir noticia", "Share article", "Partager")))
                    },
                    onAskBroAi = { briefText ->
                        val headlines = feedState.articles.take(10).joinToString("\n") { a ->
                            "- ${a.title} (${a.source}) ${a.url}"
                        }
                        broAiPageContext = com.danymaxapps.navegadorbro.ai.BroAiPageContext(
                            title = BroI18n.tr("Resumen del día · Bro Feed", "Daily Brief · Bro Feed", "Résumé du jour · Bro Feed"),
                            url = "bro://feed",
                            content = buildString {
                                if (briefText.isNotBlank()) {
                                    append("Resumen del día:\n").append(briefText).append("\n\n")
                                }
                                if (headlines.isNotBlank()) {
                                    append("Titulares recientes:\n").append(headlines)
                                }
                            },
                        )
                        showFeed = false
                        controller.openBroAiTab()
                    },
                    onRegenerateBrief = { scope.launch { broFeedRepo.generateDailyBrief(force = true) } },
                    onRefresh = { scope.launch { broFeedRepo.refreshIfNeeded(force = true) } },
                    onOpenToolsMenu = {
                        showFeed = false
                        scope.launch { drawerState.open() }
                    },
                    onClose = { showFeed = false },
                )
            }
            AnimatedVisibility(showTutorial, enter = fadeIn(), exit = fadeOut()) {
                GestureTutorialScreen(onFinish = dismissTutorial)
            }
        }
    }

    if (showFeedSettings) {
        AlertDialog(
            onDismissRequest = { showFeedSettings = false },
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
                            checked = feedEnabled,
                            onCheckedChange = { checked ->
                                feedEnabled = checked
                                tutorialPrefs.edit().putBoolean("feed_enabled", checked).apply()
                                if (!checked) showFeed = false
                            },
                        )
                    }
                    if (feedEnabled) {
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
                                    selected = !feedOnRight,
                                    onClick = {
                                        feedOnRight = false
                                        tutorialPrefs.edit().putBoolean("feed_on_right", false).apply()
                                    },
                                    label = { Text(BroI18n.tr("Lado izquierdo", "Left side", "Gauche")) },
                                    modifier = Modifier.weight(1f),
                                )
                                androidx.compose.material3.FilterChip(
                                    selected = feedOnRight,
                                    onClick = {
                                        feedOnRight = true
                                        tutorialPrefs.edit().putBoolean("feed_on_right", true).apply()
                                    },
                                    label = { Text(BroI18n.tr("Lado derecho", "Right side", "Droite")) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Text(
                                if (feedOnRight) {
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
                        showFeedSettings = false
                        controller.goHome()
                        showFeed = true
                        scope.launch { broFeedRepo.refreshIfNeeded(force = false) }
                    },
                ) {
                    Text(BroI18n.tr("Abrir Bro Feed", "Open Bro Feed", "Ouvrir Bro Feed"), color = Color(0xFF38BDF8))
                }
            },
            confirmButton = {
                TextButton(onClick = { showFeedSettings = false }) {
                    Text(BroI18n.tr("Listo", "Done", "Terminé"), color = Color.White)
                }
            },
        )
    }

    actionBookmark?.let { (bm, anchor) ->
        BookmarkActionsSheet(bm, anchor, { actionBookmark = null }, {
            if (!bookmarksRepo.togglePin(bm.id)) {
                Toast.makeText(ctx, BroI18n.tr("El dock ya tiene 5 accesos fijados", "Dock already has 5 pinned shortcuts"), Toast.LENGTH_SHORT).show()
            }
        }, { editingBookmark = bm }, { bookmarksRepo.remove(bm.id) })
    }
    if (showAddDialog || editingBookmark != null) {
        val cur = editingBookmark
        BookmarkEditorDialog(cur, { showAddDialog = false; editingBookmark = null }) { title, url, category ->
            if (cur == null) bookmarksRepo.add(title, url, category)
            else bookmarksRepo.update(cur.copy(title = title.ifEmpty { cur.title }, url = url, category = category))
        }
    }
    if (showBurnConfirm) {
        var keepAccounts by remember { mutableStateOf(tutorialPrefs.getBoolean("burn_keep_accounts", true)) }
        AlertDialog(
            onDismissRequest = { showBurnConfirm = false },
            containerColor = androidx.compose.ui.graphics.Color(0xFF141E30),
            titleContentColor = androidx.compose.ui.graphics.Color.White,
            textContentColor = androidx.compose.ui.graphics.Color(0xFFCBD5E1),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
            title = { Text(BroI18n.tr("¿Quemar sesión?", "Burn session?", "Brûler la session ?")) },
            text = {
                Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                    Text(
                        if (keepAccounts) {
                            BroI18n.tr(
                                "Se cerrarán todas las pestañas y se borrará el historial, caché y datos temporales, conservando tus cuentas iniciadas (Google, YouTube, etc.).",
                                "All tabs will close and history, cache, and temporary data will be cleared while keeping your signed-in accounts.",
                                "Tous les onglets seront fermés et l'historique/cache effacés en conservant vos comptes connectés.",
                            )
                        } else {
                            BroI18n.tr(
                                "Borrado total: se cerrarán todas las pestañas y se borrarán cookies, cuentas iniciadas, caché, almacenamiento web e historial.",
                                "Full wipe: all tabs will close and cookies, signed-in accounts, cache, web storage, and history will be wiped.",
                                "Effacement total : onglets, cookies, comptes connectés, cache et historique seront supprimés.",
                            )
                        },
                    )
                    androidx.compose.foundation.layout.Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF0E1729))
                            .border(1.dp, BroColors.DockBorder, RoundedCornerShape(12.dp))
                            .clickable {
                                keepAccounts = !keepAccounts
                                tutorialPrefs.edit().putBoolean("burn_keep_accounts", keepAccounts).apply()
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = BroI18n.tr("Conservar cuentas iniciadas", "Keep signed-in accounts", "Conserver les comptes"),
                            color = Color.White,
                            fontSize = androidx.compose.ui.unit.TextUnit(13.5f, androidx.compose.ui.unit.TextUnitType.Sp),
                            modifier = Modifier.weight(1f),
                        )
                        androidx.compose.material3.Switch(
                            checked = keepAccounts,
                            onCheckedChange = {
                                keepAccounts = it
                                tutorialPrefs.edit().putBoolean("burn_keep_accounts", it).apply()
                            },
                            colors = androidx.compose.material3.SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = BroColors.AccentBlue,
                            ),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showBurnConfirm = false
                    val allClean = com.danymaxapps.navegadorbro.browser.SessionBurner.burnAll(
                        ctx, controller, historyRepo, keepAccounts = keepAccounts,
                    )
                    Toast.makeText(
                        ctx,
                        when {
                            !allClean -> BroI18n.tr("Sesión quemada (algunos datos no pudieron limpiarse)", "Session burned (some data could not be cleared)", "Session brûlée (certaines données n'ont pas pu être effacées)")
                            keepAccounts -> BroI18n.tr("Sesión limpiada · Cuentas conservadas", "Session cleared · Accounts kept", "Session nettoyée · Comptes conservés")
                            else -> BroI18n.tr("Sesión quemada · Sin rastros", "Session burned · No traces", "Session brûlée · Aucune trace")
                        },
                        Toast.LENGTH_SHORT,
                    ).show()
                }) { Text(BroI18n.tr("Quemar", "Burn", "Brûler"), color = androidx.compose.ui.graphics.Color(0xFFF97316)) }
            },
            dismissButton = { TextButton(onClick = { showBurnConfirm = false }) { Text(BroI18n.tr("Cancelar", "Cancel", "Annuler"), color = com.danymaxapps.navegadorbro.theme.BroColors.TextMuted) } },
        )
    }
    pendingAutoDl?.let { dl ->
        val (url, ua, disp, mime) = dl
        val guessed = android.webkit.URLUtil.guessFileName(url, disp, mime)
        val host = try { android.net.Uri.parse(url).host.orEmpty() } catch (_: Exception) { "" }
        AlertDialog(
            onDismissRequest = { pendingAutoDl = null },
            containerColor = androidx.compose.ui.graphics.Color(0xFF141E30),
            titleContentColor = androidx.compose.ui.graphics.Color.White,
            textContentColor = androidx.compose.ui.graphics.Color(0xFFCBD5E1),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
            title = { Text(BroI18n.tr("¿Permitir descarga?", "Allow download?", "Autoriser le téléchargement ?")) },
            text = { Text(BroI18n.tr("Archivo: $guessed\nOrigen: $host", "File: $guessed\nSource: $host", "Fichier : $guessed\nSource : $host")) },
            confirmButton = {
                TextButton(onClick = {
                    pendingAutoDl = null
                    val item = downloadsRepo.enqueue(
                        url = url,
                        userAgent = ua,
                        contentDisposition = disp,
                        mimeType = mime,
                        referer = activeTab?.currentUrl.orEmpty(),
                        isIncognito = activeTab?.isIncognito == true,
                    )
                    Toast.makeText(ctx, BroI18n.tr("Descargando ${item.fileName} (multi-hilo)", "Downloading ${item.fileName} (multi-thread)"), Toast.LENGTH_SHORT).show()
                }) { Text(BroI18n.tr("Descargar", "Download", "Télécharger"), color = androidx.compose.ui.graphics.Color(0xFF38BDF8)) }
            },
            dismissButton = { TextButton(onClick = { pendingAutoDl = null }) { Text(BroI18n.tr("Bloquear", "Block", "Bloquer"), color = com.danymaxapps.navegadorbro.theme.BroColors.TextMuted) } },
        )
    }
    if (showBackup) {
        BackupDialog(
            onDismiss = { showBackup = false },
            onExport = {
                val stamp = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(java.util.Date())
                exportBackupLauncher.launch("NavegadorBro_Backup_$stamp.json")
            },
            onImport = {
                importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            },
            onImportExternalBookmarks = {
                importExternalBookmarksLauncher.launch(arrayOf("text/html", "application/json", "*/*"))
            },
            onExportBookmarksHtml = {
                val stamp = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(java.util.Date())
                exportBookmarksHtmlLauncher.launch("NavegadorBro_Marcadores_$stamp.html")
            },
        )
    }
    webHitTarget?.let { target ->
        WebLinkContextMenu(
            target = target,
            onDismiss = { webHitTarget = null },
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
    if (showWallpaperDialog) {
        val hasCustom = wallpaperVersion > 0 && wallpaperFile.exists()
        AlertDialog(
            onDismissRequest = { showWallpaperDialog = false },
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
                    showWallpaperDialog = false
                    pickWallpaperLauncher.launch("image/*")
                }) { Text(BroI18n.tr("Elegir de galería", "Choose from gallery", "Choisir dans la galerie"), color = androidx.compose.ui.graphics.Color(0xFF38BDF8)) }
            },
            dismissButton = {
                if (hasCustom) {
                    TextButton(onClick = {
                        showWallpaperDialog = false
                        wallpaperFile.delete()
                        wallpaperVersion = 0
                        Toast.makeText(ctx, BroI18n.tr("Fondo original restaurado", "Default wallpaper restored", "Fond par défaut restauré"), Toast.LENGTH_SHORT).show()
                    }) { Text(BroI18n.tr("Restaurar original", "Restore default", "Restaurer par défaut"), color = androidx.compose.ui.graphics.Color(0xFFF472B6)) }
                } else {
                    TextButton(onClick = { showWallpaperDialog = false }) {
                        Text(BroI18n.tr("Cancelar", "Cancel", "Annuler"), color = com.danymaxapps.navegadorbro.theme.BroColors.TextMuted)
                    }
                }
            },
        )
    }
    if (showAbout) {
        val wvVer = remember(ctx) {
            runCatching { androidx.webkit.WebViewCompat.getCurrentWebViewPackage(ctx)?.versionName }.getOrNull().orEmpty().ifBlank { "?" }
        }
        AlertDialog(
            onDismissRequest = { showAbout = false },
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
            confirmButton = { TextButton(onClick = { showAbout = false }) { Text(BroI18n.tr("Cerrar", "Close", "Fermer"), color = androidx.compose.ui.graphics.Color(0xFF38BDF8)) } },
        )
    }
}

@Composable
private fun ShieldFloatingBanner(
    message: String,
    actionLabel: String,
    accentColor: Color,
    onAction: () -> Unit,
    onDismiss: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    androidx.compose.foundation.layout.Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(10.dp, shape)
            .clip(shape)
            .background(BroColors.SurfaceDark)
            .border(1.dp, BroColors.DockBorder, shape)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(accentColor.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(16.dp),
            )
        }
        androidx.compose.foundation.layout.Spacer(Modifier.width(10.dp))
        Text(
            text = message,
            color = Color.White,
            fontSize = androidx.compose.ui.unit.TextUnit(13f, androidx.compose.ui.unit.TextUnitType.Sp),
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        androidx.compose.foundation.layout.Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(accentColor.copy(alpha = 0.16f))
                .clickable(onClick = onAction)
                .padding(horizontal = 11.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = actionLabel,
                color = accentColor,
                fontSize = androidx.compose.ui.unit.TextUnit(12.5f, androidx.compose.ui.unit.TextUnitType.Sp),
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                maxLines = 1,
            )
        }
        androidx.compose.foundation.layout.Spacer(Modifier.width(6.dp))
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Cerrar", "Close", "Fermer"),
                tint = BroColors.TextMuted,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
