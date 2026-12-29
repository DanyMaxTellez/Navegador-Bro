package com.danymaxapps.navegadorbro.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.danymaxapps.navegadorbro.browser.BroWebViewHost
import com.danymaxapps.navegadorbro.browser.BrowserController
import com.danymaxapps.navegadorbro.data.BookmarksRepository
import com.danymaxapps.navegadorbro.data.BroBookmark
import com.danymaxapps.navegadorbro.data.HistoryRepository
import com.danymaxapps.navegadorbro.downloads.DownloadRepository
import com.danymaxapps.navegadorbro.i18n.BroI18n
import com.danymaxapps.navegadorbro.theme.BroColors
import kotlinx.coroutines.launch

import android.content.Context
import kotlinx.coroutines.CoroutineScope

@Composable
internal fun NavegadorBroWebTab(
    ui: BroAppUiState,
    activeTab: com.danymaxapps.navegadorbro.browser.BrowserTab,
    controller: BrowserController,
    bookmarksRepo: BookmarksRepository,
    historyRepo: HistoryRepository,
    downloadsRepo: DownloadRepository,
    shieldRepo: com.danymaxapps.navegadorbro.data.ShieldRepository,
    broFeedRepo: com.danymaxapps.navegadorbro.feed.BroFeedRepository,
    allBookmarks: List<BroBookmark>,
    historyEntries: List<com.danymaxapps.navegadorbro.data.HistoryEntry>,
    shieldConfig: com.danymaxapps.navegadorbro.data.ShieldConfig,
    ttsSpeakingId: String?,
    activeDls: Int,
    isInPipMode: Boolean,
    onVoiceSearch: () -> Unit,
    onFullscreenVideoChanged: (Boolean) -> Unit,
    ctx: Context,
    scope: CoroutineScope,
) {
    val fileChooserHandler = rememberWebFileChooserHandler(ctx)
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
                            onBurnSession = { ui.showBurnConfirm = true },
                            onOpenTabs = { ui.showTabs = true },
                            onOpenMedia = { ui.showMedia = true },
                            onReload = { controller.reload() },
                        )
                        if (ui.showFindInPage) {
                            FindInPageBar(webView = activeTab.webView, onClose = { ui.showFindInPage = false })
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
                                ui.pendingDownload = PendingDownloadRequest(
                                    url = url,
                                    userAgent = ua,
                                    contentDisposition = disp,
                                    mimeType = mime,
                                    referer = activeTab.url,
                                    isIncognito = activeTab.isIncognito,
                                )
                            },
                            onPageVisited = { u, t -> historyRepo.record(u, t) },
                            onRedirectBlocked = { target -> ui.blockedRedirectUrl = target },
                            onHttpsFallback = { httpUrl -> ui.httpsFallbackUrl = httpUrl },
                            onCustomViewChanged = { view, cb ->
                                ui.customVideoView = view
                                ui.customVideoCallback = cb
                                onFullscreenVideoChanged(view != null)
                            },
                            onLongPressTarget = { target -> ui.webHitTarget = target },
                            onShowFileChooser = fileChooserHandler,
                            onOpenNewTab = { url -> controller.openUrl(url, forceNewTab = true) },
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (!isInPipMode && (ui.blockedRedirectUrl != null || ui.httpsFallbackUrl != null)) {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
                            ) {
                                ui.blockedRedirectUrl?.let { blockedUrl ->
                                    val bHost = try { android.net.Uri.parse(blockedUrl).host.orEmpty().removePrefix("www.") } catch (_: Exception) { blockedUrl }
                                    ShieldFloatingBanner(
                                        message = com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Bloqueada: $bHost", "Blocked: $bHost", "Bloquée : $bHost"),
                                        actionLabel = com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Permitir", "Allow", "Autoriser"),
                                        accentColor = Color(0xFF22D3EE),
                                        onAction = {
                                            ui.blockedRedirectUrl = null
                                            com.danymaxapps.navegadorbro.browser.AdBlocker.allowRedirectHostForSession(blockedUrl)
                                            controller.openUrl(blockedUrl)
                                        },
                                        onDismiss = { ui.blockedRedirectUrl = null },
                                    )
                                }
                                ui.httpsFallbackUrl?.let { httpUrl ->
                                    val hHost = try { android.net.Uri.parse(httpUrl).host.orEmpty().removePrefix("www.") } catch (_: Exception) { httpUrl }
                                    ShieldFloatingBanner(
                                        message = com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Sin HTTPS: $hHost", "No HTTPS: $hHost", "Sans HTTPS : $hHost"),
                                        actionLabel = com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Abrir igual", "Open anyway", "Ouvrir"),
                                        accentColor = Color(0xFFF59E0B),
                                        onAction = {
                                            ui.httpsFallbackUrl = null
                                            com.danymaxapps.navegadorbro.browser.HttpsOnlyGuard.allowHostForSession(httpUrl)
                                            controller.openUrl(httpUrl)
                                        },
                                        onDismiss = { ui.httpsFallbackUrl = null },
                                    )
                                }
                            }
                        }
                    }
                    if (!isInPipMode) {
                        val tabTtsId = "tab:${activeTab.id}"
                        val isTabSpeaking = ttsSpeakingId == tabTtsId
                        WebToolbar(
                            canGoForward = activeTab.canGoForward,
                            leftAction = ui.toolbarLeftAction,
                            isSpeaking = isTabSpeaking,
                            onLeftAction = {
                                when (ui.toolbarLeftAction) {
                                    ToolbarLeftAction.SHARE -> {
                                        val cleanUrl = com.danymaxapps.navegadorbro.browser.TrackingCleaner.cleanUrl(activeTab.url)
                                        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(android.content.Intent.EXTRA_SUBJECT, activeTab.title)
                                            putExtra(android.content.Intent.EXTRA_TEXT, cleanUrl)
                                        }
                                        ctx.startActivity(
                                            android.content.Intent.createChooser(
                                                intent,
                                                BroI18n.tr("Compartir página", "Share page", "Partager la page"),
                                            ),
                                        )
                                    }
                                    ToolbarLeftAction.BRO_AI -> {
                                        com.danymaxapps.navegadorbro.browser.BroTtsReader.extractReadableTextFromWebView(
                                            webView = activeTab.webView,
                                            fallbackTitle = activeTab.title,
                                        ) { text ->
                                            ui.broAiPageContext = com.danymaxapps.navegadorbro.ai.BroAiPageContext(
                                                title = activeTab.title,
                                                url = activeTab.url,
                                                content = text.take(4000),
                                            )
                                            controller.openBroAiTab()
                                        }
                                    }
                                    ToolbarLeftAction.DOWNLOADS -> ui.showDownloads = true
                                    ToolbarLeftAction.BRO_FEED -> {
                                        ui.showFeed = true
                                        scope.launch { broFeedRepo.refreshIfNeeded(force = false) }
                                    }
                                    ToolbarLeftAction.RELOAD -> activeTab.webView?.reload()
                                    ToolbarLeftAction.TTS -> {
                                        if (isTabSpeaking) {
                                            com.danymaxapps.navegadorbro.browser.BroTtsReader.stop()
                                        } else {
                                            Toast.makeText(
                                                ctx,
                                                BroI18n.tr("Leyendo página...", "Reading page...", "Lecture en cours..."),
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                            com.danymaxapps.navegadorbro.browser.BroTtsReader.extractReadableTextFromWebView(
                                                webView = activeTab.webView,
                                                fallbackTitle = activeTab.title,
                                            ) { text ->
                                                if (text.isBlank()) {
                                                    Toast.makeText(
                                                        ctx,
                                                        BroI18n.tr("No se encontró texto para leer", "No readable text found", "Aucun texte à lire"),
                                                        Toast.LENGTH_SHORT,
                                                    ).show()
                                                } else {
                                                    com.danymaxapps.navegadorbro.browser.BroTtsReader.speak(ctx, tabTtsId, text)
                                                }
                                            }
                                        }
                                    }
                                }
                            },
                            onLeftActionLongPress = {
                                if (ui.toolbarLeftAction == ToolbarLeftAction.TTS) {
                                    val nextRate = com.danymaxapps.navegadorbro.browser.BroTtsReader.cycleSpeechRate()
                                    val rateLabel = if (nextRate == 1.0f) "1.0x" else "${nextRate}x"
                                    Toast.makeText(
                                        ctx,
                                        BroI18n.tr("Velocidad de lectura: $rateLabel", "Reading speed: $rateLabel", "Vitesse : $rateLabel"),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                } else {
                                    ui.showSettings = true
                                }
                            },
                            onBack = { controller.handleBack() },
                            onHome = {
                                com.danymaxapps.navegadorbro.browser.BroTtsReader.stop()
                                ui.showFindInPage = false
                                controller.goHome()
                            },
                            onForward = { controller.goForward() },
                            onOpenPageMenu = { ui.showPageMenu = true },
                            onOpenTabs = { ui.showTabs = true },
                        )
                    }
                }

            ui.customVideoView?.let { videoView ->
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

            if (ui.showPageMenu && activeTab != null && !activeTab.isBroAi) {
                WebPageMenuPopup(
                    title = activeTab.title,
                    host = activeTab.host.removePrefix("www."),
                    faviconUrl = activeTab.faviconUrl,
                    readerMode = activeTab.readerMode,
                    desktopMode = activeTab.desktopMode,
                    darkWebMode = activeTab.darkWebMode,
                    activeDownloads = activeDls,
                    hasUpdate = ui.availableUpdate != null,
                    onDismiss = { ui.showPageMenu = false },
                    onReload = { controller.reload() },
                    onDownloads = { ui.showDownloads = true },
                    onHistory = { ui.showHistory = true },
                    onSettings = { ui.showSettings = true },
                    onOpenWithBroAi = {
                        scope.launch {
                            ui.broAiPageContext = com.danymaxapps.navegadorbro.ai.BroPageExtractor.extract(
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
                    onFindInPage = { ui.showFindInPage = true },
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
}

