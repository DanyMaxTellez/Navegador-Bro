package com.danymaxapps.navegadorbro.ui

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.danymaxapps.navegadorbro.browser.BrowserController
import com.danymaxapps.navegadorbro.data.BookmarksRepository
import com.danymaxapps.navegadorbro.data.BroBookmark
import com.danymaxapps.navegadorbro.data.HistoryRepository
import com.danymaxapps.navegadorbro.downloads.DownloadRepository
import com.danymaxapps.navegadorbro.i18n.BroI18n
import kotlinx.coroutines.launch

import android.content.Context
import kotlinx.coroutines.CoroutineScope

@Composable
internal fun NavegadorBroOverlays(
    ui: BroAppUiState,
    activeTab: com.danymaxapps.navegadorbro.browser.BrowserTab?,
    controller: BrowserController,
    bookmarksRepo: BookmarksRepository,
    downloadsRepo: DownloadRepository,
    historyRepo: HistoryRepository,
    shieldRepo: com.danymaxapps.navegadorbro.data.ShieldRepository,
    broFeedRepo: com.danymaxapps.navegadorbro.feed.BroFeedRepository,
    broAiRepo: com.danymaxapps.navegadorbro.ai.BroAiRepository,
    allBookmarks: List<BroBookmark>,
    pinned: List<BroBookmark>,
    downloads: List<com.danymaxapps.navegadorbro.downloads.DownloadItem>,
    historyEntries: List<com.danymaxapps.navegadorbro.data.HistoryEntry>,
    shieldConfig: com.danymaxapps.navegadorbro.data.ShieldConfig,
    feedState: com.danymaxapps.navegadorbro.feed.BroFeedState,
    activeDls: Int,
    tutorialPrefs: android.content.SharedPreferences,
    openUrlOrBroAi: (String) -> Unit,
    runManualUpdateCheck: () -> Unit,
    dismissTutorial: () -> Unit,
    ctx: Context,
    scope: CoroutineScope,
) {
            AnimatedVisibility(ui.showBookmarks, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
                BookmarksDrawerScreen(
                    bookmarks = allBookmarks,
                    onOpenUrl = openUrlOrBroAi,
                    onAddClick = { ui.showAddDialog = true },
                    onLongPress = { bm, pos -> ui.actionBookmark = bm to pos },
                    onDragToHomeUpdate = { bm, center ->
                        ui.drawerDragBookmark = bm
                        ui.drawerDragCenter = center
                    },
                    onDragToHomeDrop = { bm, center ->
                        ui.drawerDragBookmark = null
                        ui.showBookmarks = false
                        if (ui.homeDropState.isOverDock(center)) {
                            val slot = ui.homeDropState.nearestDockSlot(center.x, pinned.size.coerceAtMost(4))
                            val replaced = bookmarksRepo.pinAtSlot(bm.id, slot)
                            val msg = if (replaced != null) {
                                BroI18n.tr(
                                    "«${bm.title}» fijado en el Dock (reemplazó a «$replaced»)",
                                    "«${bm.title}» pinned to Dock (replaced «$replaced»)",
                                    "«${bm.title}» épinglé au Dock (remplace «$replaced»)",
                                )
                            } else {
                                BroI18n.tr(
                                    "«${bm.title}» fijado en el Dock",
                                    "«${bm.title}» pinned to Dock",
                                    "«${bm.title}» épinglé au Dock",
                                )
                            }
                            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
                        } else {
                            val targetSlot = ui.homeDropState.nearestHomeSlot(center) ?: -1
                            if (!bookmarksRepo.placeOnHome(bm.id, targetSlot)) {
                                Toast.makeText(
                                    ctx,
                                    BroI18n.tr("La pantalla de inicio está llena (4×4)", "Home screen grid is full (4×4)", "L'écran d'accueil est plein (4×4)"),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        }
                    },
                    onDragToHomeCancel = {
                        ui.drawerDragBookmark = null
                    },
                    onOpenSettings = { ui.showBookmarks = false; ui.showSettings = true },
                    onClose = {
                        ui.drawerDragBookmark = null
                        ui.showBookmarks = false
                    },
                )
            }
            AnimatedVisibility(ui.showTabs, enter = slideInVertically { it / 5 } + fadeIn(), exit = slideOutVertically { it / 5 } + fadeOut()) {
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
                    onBack = { ui.showTabs = false },
                )
            }
            AnimatedVisibility(ui.showDownloads, enter = slideInVertically { it / 5 } + fadeIn(), exit = slideOutVertically { it / 5 } + fadeOut()) {
                DownloadsScreen(
                    items = downloads,
                    onBack = { ui.showDownloads = false },
                    onAddUrl = { url -> ui.pendingDownload = PendingDownloadRequest(url = url) },
                    onPause = { downloadsRepo.pause(it) },
                    onResume = { downloadsRepo.resume(it) },
                    onOpen = { downloadsRepo.openFile(ctx, it) },
                    onDelete = { id, deleteFile -> downloadsRepo.delete(id, deleteFile) },
                    onDeleteBatch = { ids, deleteFiles -> downloadsRepo.deleteBatch(ids, deleteFiles) },
                )
            }
            AnimatedVisibility(ui.showHistory, enter = slideInVertically { it / 5 } + fadeIn(), exit = slideOutVertically { it / 5 } + fadeOut()) {
                HistoryScreen(
                    entries = historyEntries,
                    onBack = { ui.showHistory = false },
                    onOpenUrl = { ui.showHistory = false; controller.openUrl(it) },
                    onDeleteEntry = { historyRepo.remove(it) },
                    onClearAll = { historyRepo.clearAll(); Toast.makeText(ctx, BroI18n.tr("Historial borrado", "History cleared"), Toast.LENGTH_SHORT).show() },
                )
            }
            AnimatedVisibility(ui.showShield, enter = slideInVertically { it / 5 } + fadeIn(), exit = slideOutVertically { it / 5 } + fadeOut()) {
                ShieldScreen(
                    config = shieldConfig,
                    currentSiteHost = activeTab?.takeUnless { it.isBroAi }?.host?.removePrefix("www.").orEmpty(),
                    onBack = { ui.showShield = false },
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
                    onOpenFilters = { ui.showShieldFilters = true },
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
            AnimatedVisibility(ui.showShieldFilters, enter = slideInVertically { it / 5 } + fadeIn(), exit = slideOutVertically { it / 5 } + fadeOut()) {
                ShieldFiltersSubScreen(
                    lists = shieldConfig.lists,
                    updating = ui.updatingFilters,
                    onBack = { ui.showShieldFilters = false },
                    onUpdateAll = {
                        if (!ui.updatingFilters) {
                            ui.updatingFilters = true
                            scope.launch {
                                val n = shieldRepo.updateAllEnabled()
                                ui.updatingFilters = false
                                Toast.makeText(ctx, BroI18n.tr("Filtros actualizados ($n listas)", "Filters updated ($n lists)"), Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onToggleList = { id ->
                        val needsDownload = shieldRepo.toggleList(id)
                        if (needsDownload && !ui.updatingFilters) {
                            ui.updatingFilters = true
                            scope.launch {
                                val ok = shieldRepo.updateSingle(id)
                                ui.updatingFilters = false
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
                        } else if (!ui.updatingFilters) {
                            ui.updatingFilters = true
                            scope.launch {
                                val ok = shieldRepo.updateSingle(id)
                                ui.updatingFilters = false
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
            AnimatedVisibility(ui.showMedia && activeTab != null && !activeTab.isBroAi, enter = slideInVertically { it / 5 } + fadeIn(), exit = slideOutVertically { it / 5 } + fadeOut()) {
                activeTab?.let { tab ->
                    MediaSnifferScreen(
                        items = tab.detectedMedia,
                        userAgent = tab.webView?.settings?.userAgentString.orEmpty(),
                        isIncognito = tab.isIncognito,
                        pagePosterUrl = tab.pagePosterUrl,
                        onBack = { ui.showMedia = false },
                        onRescan = {
                            com.danymaxapps.navegadorbro.browser.VideoThumbnailLoader.clearFailed()
                            tab.scanDomMedia()
                        },
                        onDownload = { m ->
                            val ua = tab.webView?.settings?.userAgentString.orEmpty()
                            val ref = m.referer.ifBlank { tab.url }
                            ui.pendingDownload = PendingDownloadRequest(
                                url = m.url,
                                userAgent = ua,
                                mimeType = m.mimeType,
                                fileNameOverride = m.name,
                                referer = ref,
                                origin = m.origin,
                                extraHeaders = m.extraHeaders,
                                isIncognito = tab.isIncognito,
                            )
                        },
                    )
                }
            }
            AnimatedVisibility(
                ui.showFeed,
                enter = androidx.compose.animation.slideInHorizontally { if (ui.feedOnRight) it else -it } + fadeIn(),
                exit = androidx.compose.animation.slideOutHorizontally { if (ui.feedOnRight) it else -it } + fadeOut(),
            ) {
                BroFeedScreen(
                    state = feedState,
                    isRightSide = ui.feedOnRight,
                    onOpenArticle = { article ->
                        ui.showFeed = false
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
                        ui.broAiPageContext = com.danymaxapps.navegadorbro.ai.BroAiPageContext(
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
                        ui.showFeed = false
                        controller.openBroAiTab()
                    },
                    onRegenerateBrief = { scope.launch { broFeedRepo.generateDailyBrief(force = true) } },
                    onRefresh = { scope.launch { broFeedRepo.refreshIfNeeded(force = true) } },
                    onOpenToolsMenu = {
                        ui.showFeed = false
                        ui.showSettings = true
                    },
                    onClose = { ui.showFeed = false },
                )
            }
            AnimatedVisibility(ui.showSettings, enter = slideInVertically { it / 5 } + fadeIn(), exit = slideOutVertically { it / 5 } + fadeOut()) {
                SettingsScreen(
                    activeDownloads = activeDls,
                    hasUpdate = ui.availableUpdate != null,
                    toolbarLeftAction = ui.toolbarLeftAction,
                    onSelectToolbarLeftAction = { action ->
                        ui.toolbarLeftAction = action
                        tutorialPrefs.edit().putString("toolbar_left_action", action.prefKey).apply()
                    },
                    onBack = { ui.showSettings = false },
                    onDownloads = { ui.showSettings = false; ui.showDownloads = true },
                    onHistory = { ui.showSettings = false; ui.showHistory = true },
                    onBookmarks = { ui.showSettings = false; ui.showBookmarks = true },
                    onBroAi = { ui.showSettings = false; ui.broAiPageContext = null; controller.openBroAiTab() },
                    onShield = { ui.showSettings = false; ui.showShield = true },
                    onFeedSettings = { ui.showSettings = false; ui.showFeedSettings = true },
                    onWallpaper = { ui.showSettings = false; ui.showWallpaperDialog = true },
                    onBackup = { ui.showSettings = false; ui.showBackup = true },
                    onCheckUpdates = { ui.showSettings = false; runManualUpdateCheck() },
                    onTutorial = { ui.showSettings = false; ui.showTutorial = true },
                    onAbout = { ui.showSettings = false; ui.showAbout = true },
                )
            }
            AnimatedVisibility(ui.showTutorial, enter = fadeIn(), exit = fadeOut()) {
                GestureTutorialScreen(onFinish = dismissTutorial)
            }
}
