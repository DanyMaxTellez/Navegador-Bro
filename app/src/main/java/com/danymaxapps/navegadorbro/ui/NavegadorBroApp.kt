package com.danymaxapps.navegadorbro.ui

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.danymaxapps.navegadorbro.browser.BrowserController
import com.danymaxapps.navegadorbro.data.BookmarksRepository
import com.danymaxapps.navegadorbro.data.BroBookmark
import com.danymaxapps.navegadorbro.data.HistoryRepository
import com.danymaxapps.navegadorbro.data.WeatherService
import com.danymaxapps.navegadorbro.downloads.DownloadRepository
import com.danymaxapps.navegadorbro.downloads.DownloadStatus
import com.danymaxapps.navegadorbro.i18n.BroI18n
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
    val historyRepo = remember { HistoryRepository(ctx) }
    val shieldRepo = remember { com.danymaxapps.navegadorbro.data.ShieldRepository(ctx) }
    val broAiRepo = remember { com.danymaxapps.navegadorbro.ai.BroAiRepository(ctx) }
    val broFeedRepo = remember { com.danymaxapps.navegadorbro.feed.BroFeedRepository(ctx) }
    val allBookmarks by bookmarksRepo.items.collectAsState()
    val downloads by downloadsRepo.items.collectAsState()
    val historyEntries by historyRepo.entries.collectAsState()
    val shieldConfig by shieldRepo.config.collectAsState()
    val feedState by broFeedRepo.state.collectAsState()
    val ttsSpeakingId by com.danymaxapps.navegadorbro.browser.BroTtsReader.speakingId.collectAsState()
    val pinned = remember(allBookmarks) { allBookmarks.filter { it.pinned }.take(BookmarksRepository.MAX_PINNED) }
    val activeDls = remember(downloads) { downloads.count { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED } }

    val tutorialPrefs = remember(ctx) { ctx.getSharedPreferences("bro_prefs", android.content.Context.MODE_PRIVATE) }
    val wallpaperFile = remember { java.io.File(ctx.filesDir, "bro_custom_wallpaper.img") }
    val ui = remember(ctx) { BroAppUiState(tutorialPrefs, wallpaperFile) }

    val notifPermLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { }

    androidx.compose.runtime.LaunchedEffect(openFeedRequestCount) {
        if (openFeedRequestCount > 0) {
            ui.showFeed = true
            broFeedRepo.refreshIfNeeded(force = false)
        }
    }
    androidx.compose.runtime.LaunchedEffect(closeFeedRequestCount) {
        if (closeFeedRequestCount > 0) {
            ui.showFeed = false
        }
    }
    androidx.compose.runtime.LaunchedEffect(pendingAiFeedRequestCount) {
        if (pendingAiFeedRequestCount > 0 && pendingAiFeedContext != null) {
            ui.showFeed = false
            ui.broAiPageContext = pendingAiFeedContext
            controller.openBroAiTab()
        }
    }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (!ui.showTutorial) {
            val res = com.danymaxapps.navegadorbro.data.BroUpdateManager.checkForUpdate(ctx, force = false)
            if (res is com.danymaxapps.navegadorbro.data.UpdateCheckResult.Available) {
                ui.availableUpdate = res.release
                ui.showUpdateDialog = true
            }
        }
    }
    val dismissTutorial: () -> Unit = {
        ui.showTutorial = false
        tutorialPrefs.edit().putBoolean("tutorial_v1_seen", true).apply()
    }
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
            ui.broAiPageContext = null
            controller.openBroAiTab()
        } else {
            controller.openUrl(url)
        }
    }

    val appLaunchers = rememberBroAppLaunchers(ctx, ui, bookmarksRepo, historyRepo, shieldRepo, broAiRepo, wallpaperFile, scope)

    val activeTab = controller.activeTab
    val anyOverlay = ui.showTutorial || ui.showFeed || ui.showBookmarks || ui.showTabs || ui.showDownloads || ui.showMedia || ui.showHistory || ui.showShield || ui.showShieldFilters || ui.showPageMenu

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
        ui.showFindInPage = false
        ui.showMedia = false
        ui.showPageMenu = false
    }

    androidx.compose.runtime.LaunchedEffect(ui.blockedRedirectUrl) {
        if (ui.blockedRedirectUrl != null) {
            kotlinx.coroutines.delay(5000L)
            ui.blockedRedirectUrl = null
        }
    }

    androidx.compose.runtime.LaunchedEffect(ui.httpsFallbackUrl) {
        if (ui.httpsFallbackUrl != null) {
            kotlinx.coroutines.delay(8000L)
            ui.httpsFallbackUrl = null
        }
    }

    BackHandler(enabled = true) {
        when {
            ui.customVideoView != null -> {
                ui.customVideoCallback?.onCustomViewHidden()
                ui.customVideoView = null
                ui.customVideoCallback = null
                onFullscreenVideoChanged(false)
            }
            ui.showTutorial -> dismissTutorial()
            ui.showMedia && activeTab != null -> ui.showMedia = false
            ui.showShieldFilters -> ui.showShieldFilters = false
            ui.showShield -> ui.showShield = false
            ui.showHistory -> ui.showHistory = false
            ui.showDownloads -> ui.showDownloads = false
            ui.showTabs -> ui.showTabs = false
            ui.showFeed -> ui.showFeed = false
            ui.showBookmarks -> ui.showBookmarks = false
            ui.showPageMenu -> ui.showPageMenu = false
            ui.showSettings -> ui.showSettings = false
            ui.showFindInPage && activeTab != null -> ui.showFindInPage = false
            controller.handleBack() -> Unit
            else -> (ctx as? Activity)?.finish()
        }
    }

    val runManualUpdateCheck: () -> Unit = {
        scope.launch {
            if (ui.checkingUpdate) return@launch
            ui.checkingUpdate = true
            Toast.makeText(
                ctx,
                BroI18n.tr("Buscando actualizaciones...", "Checking for updates...", "Vérification des mises à jour..."),
                Toast.LENGTH_SHORT,
            ).show()
            val res = com.danymaxapps.navegadorbro.data.BroUpdateManager.checkForUpdate(ctx, force = true)
            ui.checkingUpdate = false
            when (res) {
                is com.danymaxapps.navegadorbro.data.UpdateCheckResult.Available -> {
                    ui.availableUpdate = res.release
                    ui.showUpdateDialog = true
                }
                is com.danymaxapps.navegadorbro.data.UpdateCheckResult.UpToDate -> {
                    ui.availableUpdate = null
                    Toast.makeText(
                        ctx,
                        BroI18n.tr(
                            "Ya tienes la última versión (v${res.currentVersion})",
                            "You're up to date (v${res.currentVersion})",
                            "Vous avez la dernière version (v${res.currentVersion})",
                        ),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
                is com.danymaxapps.navegadorbro.data.UpdateCheckResult.Error -> {
                    Toast.makeText(ctx, res.message, Toast.LENGTH_SHORT).show()
                }
                com.danymaxapps.navegadorbro.data.UpdateCheckResult.Skipped -> Unit
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (activeTab == null) {
            val activeDownloadItem = remember(downloads) {
                downloads.firstOrNull { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED }
            }
            val homeBookmarks = remember(allBookmarks) {
                allBookmarks.filter { it.homeSlot in 0 until 16 }
            }
            HomeScreen(
                weatherService = weatherService,
                pinnedBookmarks = pinned,
                homeBookmarks = homeBookmarks,
                allBookmarks = allBookmarks,
                historyEntries = historyEntries,
                customWallpaperFile = if (ui.wallpaperVersion > 0) wallpaperFile else null,
                wallpaperVersion = ui.wallpaperVersion,
                incognitoMode = controller.incognitoMode,
                shieldEnabled = !shieldConfig.standardMode && shieldConfig.adBlockEnabled,
                tabCount = controller.tabs.size,
                activeDownload = activeDownloadItem,
                activeDownloadsCount = activeDls,
                isTtsSpeaking = ttsSpeakingId != null,
                feedEnabled = ui.feedEnabled,
                feedOnRight = ui.feedOnRight,
                dropState = ui.homeDropState,
                externalDragBookmark = ui.drawerDragBookmark,
                externalDragCenter = ui.drawerDragCenter,
                onSearchOrUrl = openUrlOrBroAi,
                onVoiceSearch = onVoiceSearch,
                onLens = onOpenLens,
                onOpenBookmarksDrawer = { ui.showBookmarks = true },
                onOpenTabs = { ui.showTabs = true },
                onOpenFeed = {
                    ui.showFeed = true
                    scope.launch { broFeedRepo.refreshIfNeeded(force = false) }
                },
                onOpenSideMenu = { ui.showSettings = true },
                onOpenDownloads = { ui.showDownloads = true },
                onOpenHistory = { ui.showHistory = true },
                onToggleIncognito = {
                    val enabled = controller.toggleIncognitoMode()
                    Toast.makeText(
                        ctx,
                        if (enabled) {
                            BroI18n.tr("Modo incógnito activado", "Incognito mode enabled", "Mode privé activé")
                        } else {
                            BroI18n.tr("Modo normal activado", "Normal mode enabled", "Mode normal activé")
                        },
                        Toast.LENGTH_SHORT,
                    ).show()
                },
                onOpenShield = { ui.showShield = true },
                onOpenBroAi = {
                    ui.broAiPageContext = null
                    controller.openBroAiTab()
                },
                onOpenWallpaper = { ui.showWallpaperDialog = true },
                onBurnSession = { ui.showBurnConfirm = true },
                onStopTts = { com.danymaxapps.navegadorbro.browser.BroTtsReader.stop() },
                onPauseDownload = { id -> downloadsRepo.pause(id) },
                onResumeDownload = { id -> downloadsRepo.resume(id) },
                onLongPressBookmark = { bm, pos -> ui.actionBookmark = bm to pos },
                onReorderPinned = { from, to -> bookmarksRepo.reorderPinned(from, to) },
                onMoveHomeBookmark = { id, targetSlot ->
                    bookmarksRepo.moveOnHome(id, targetSlot)
                },
                onMoveHomeToDock = { id, dockSlot ->
                    val replaced = bookmarksRepo.moveHomeToDock(id, dockSlot)
                    if (replaced != null) {
                        Toast.makeText(
                            ctx,
                            BroI18n.tr("Fijado en el dock (reemplazó a «$replaced»)", "Pinned to dock (replaced «$replaced»)", "Épinglé au dock (remplacé «$replaced»)"),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                },
                onMoveDockToHome = { id, targetSlot ->
                    if (!bookmarksRepo.moveDockToHome(id, targetSlot)) {
                        Toast.makeText(
                            ctx,
                            BroI18n.tr("La pantalla de inicio está llena (4×4)", "Home screen grid is full (4×4)", "L'écran d'accueil est plein (4×4)"),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                },
            )
            } else if (activeTab.isBroAi) {
                Column(modifier = Modifier.fillMaxSize().imePadding()) {
                    BroAiScreen(
                        repo = broAiRepo,
                        bridge = broBridge,
                        pageContext = ui.broAiPageContext,
                        onClearPageContext = { ui.broAiPageContext = null },
                        onOpenUrl = { url -> controller.openUrl(url, forceNewTab = true) },
                        onBack = { controller.goHome() },
                        tabCount = controller.tabs.size,
                        onOpenTabs = { ui.showTabs = true },
                        embeddedInTab = true,
                        feedRepo = broFeedRepo,
                        modifier = Modifier.weight(1f),
                    )
                    if (!isInPipMode) {
                        WebToolbar(
                            canGoForward = false,
                            leftAction = ui.toolbarLeftAction,
                            isSpeaking = false,
                            onLeftAction = {
                                when (ui.toolbarLeftAction) {
                                    ToolbarLeftAction.DOWNLOADS -> ui.showDownloads = true
                                    ToolbarLeftAction.BRO_FEED -> {
                                        ui.showFeed = true
                                        scope.launch { broFeedRepo.refreshIfNeeded(force = false) }
                                    }
                                    else -> Unit
                                }
                            },
                            onBack = { controller.goHome() },
                            onHome = { controller.goHome() },
                            onForward = {},
                            onOpenPageMenu = { ui.showSettings = true },
                            onOpenTabs = { ui.showTabs = true },
                        )
                    }
                }
            } else {
                NavegadorBroWebTab(
                    ui = ui,
                    activeTab = activeTab,
                    controller = controller,
                    bookmarksRepo = bookmarksRepo,
                    historyRepo = historyRepo,
                    downloadsRepo = downloadsRepo,
                    shieldRepo = shieldRepo,
                    broFeedRepo = broFeedRepo,
                    allBookmarks = allBookmarks,
                    historyEntries = historyEntries,
                    shieldConfig = shieldConfig,
                    ttsSpeakingId = ttsSpeakingId,
                    activeDls = activeDls,
                    isInPipMode = isInPipMode,
                    onVoiceSearch = onVoiceSearch,
                    onFullscreenVideoChanged = onFullscreenVideoChanged,
                    ctx = ctx,
                    scope = scope,
                )
            }

            NavegadorBroOverlays(
                ui = ui,
                activeTab = activeTab,
                controller = controller,
                bookmarksRepo = bookmarksRepo,
                downloadsRepo = downloadsRepo,
                historyRepo = historyRepo,
                shieldRepo = shieldRepo,
                broFeedRepo = broFeedRepo,
                broAiRepo = broAiRepo,
                allBookmarks = allBookmarks,
                pinned = pinned,
                downloads = downloads,
                historyEntries = historyEntries,
                shieldConfig = shieldConfig,
                feedState = feedState,
                activeDls = activeDls,
                tutorialPrefs = tutorialPrefs,
                openUrlOrBroAi = openUrlOrBroAi,
                runManualUpdateCheck = runManualUpdateCheck,
                dismissTutorial = dismissTutorial,
                ctx = ctx,
                scope = scope,
            )
        }

    NavegadorBroDialogs(
        ui = ui,
        activeTab = activeTab,
        controller = controller,
        bookmarksRepo = bookmarksRepo,
        downloadsRepo = downloadsRepo,
        historyRepo = historyRepo,
        broFeedRepo = broFeedRepo,
        tutorialPrefs = tutorialPrefs,
        wallpaperFile = wallpaperFile,
        appVersion = appVersion,
        onRequestNotificationPerm = {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                notifPermLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        },
        appLaunchers = appLaunchers,
        onRunManualUpdateCheck = runManualUpdateCheck,
        ctx = ctx,
        scope = scope,
    )
}
