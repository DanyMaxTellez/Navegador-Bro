package com.danymaxapps.navegadorbro.browser

import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.webkit.WebView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.danymaxapps.navegadorbro.data.BroBookmark
import com.danymaxapps.navegadorbro.theme.BroUrls
import java.net.URLEncoder

private val mainHandler = Handler(Looper.getMainLooper())

class BrowserTab(
    val id: Long,
    initialUrl: String,
    val isIncognito: Boolean = false,
    initialDesktopMode: Boolean = false,
    val isBroAi: Boolean = false,
) {
    var url by mutableStateOf(initialUrl)
    var title by mutableStateOf(if (isBroAi) "Bro AI" else "")
    var progress by mutableIntStateOf(if (isBroAi) 100 else 10)
    var canGoBack by mutableStateOf(false)
    var canGoForward by mutableStateOf(false)
    var desktopMode by mutableStateOf(initialDesktopMode)
    var darkWebMode by mutableStateOf(false)
    var readerMode by mutableStateOf(false)
    val detectedMedia = mutableStateListOf<DetectedMedia>()
    @Volatile var currentUrl: String = initialUrl
    @Volatile var currentTitle: String = if (isBroAi) "Bro AI" else ""
    @Volatile var currentUa: String = ""
    @Volatile var lastIframeUrl: String = ""
    @Volatile var awaitingInitialLoad: Boolean = !isBroAi
    @Volatile var navigationGen: Long = 0L
    @Volatile var pendingGeminiPrefill: String? = null
    @Volatile var blockPullRefreshForTouch: Boolean = false
    internal var snifferBridge: MediaSnifferBridge? = null
    var webView: WebView? = null
    private var defaultUa: String = ""

    val host: String
        get() = if (isBroAi) "bro://ai" else try { Uri.parse(url).host.orEmpty() } catch (_: Exception) { "" }

    val faviconUrl: String
        get() = if (isBroAi || isIncognito || host.isEmpty()) "" else "https://www.google.com/s2/favicons?sz=128&domain=$host"

    fun toggleReaderMode() {
        readerMode = !readerMode
        ReaderMode.apply(webView, readerMode)
    }

    fun applyInitialDesktopUserAgent(wv: WebView) {
        if (defaultUa.isBlank()) defaultUa = wv.settings.userAgentString.orEmpty()
        if (desktopMode) {
            wv.settings.userAgentString = DESKTOP_UA
        }
        currentUa = wv.settings.userAgentString.orEmpty()
    }

    fun toggleDesktopMode() {
        val wv = webView ?: return
        if (defaultUa.isBlank()) defaultUa = wv.settings.userAgentString.orEmpty()
        desktopMode = !desktopMode
        wv.settings.userAgentString = if (desktopMode) DESKTOP_UA else defaultUa
        currentUa = wv.settings.userAgentString.orEmpty()
        wv.settings.useWideViewPort = true
        wv.settings.loadWithOverviewMode = true
        val cur = wv.url.orEmpty().ifBlank { url }
        val rewritten = if (desktopMode) toDesktopUrl(cur) else cur
        clearMedia()
        if (rewritten.isNotBlank() && rewritten != cur) {
            url = rewritten
            currentUrl = rewritten
            awaitingInitialLoad = true
            wv.loadUrl(rewritten)
        } else {
            wv.reload()
        }
    }

    companion object {
        const val DESKTOP_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    }

    fun applyPageModes(wv: WebView?) {
        if (wv == null) return
        if (desktopMode) {
            wv.evaluateJavascript(
                """(function(){var m=document.querySelector('meta[name="viewport"]');if(!m){m=document.createElement('meta');m.name='viewport';(document.head||document.documentElement).appendChild(m);}m.setAttribute('content','width=1280, initial-scale=0.35, user-scalable=yes');})();""",
                null,
            )
        }
        if (darkWebMode) DarkWebMode.apply(wv, true)
    }

    fun toggleDarkWebMode() {
        val wv = webView ?: return
        darkWebMode = !darkWebMode
        DarkWebMode.apply(wv, darkWebMode)
    }

    private fun toDesktopUrl(raw: String): String = try {
        val u = Uri.parse(raw)
        val h = u.host.orEmpty()
        val newHost = when {
            h.startsWith("m.", ignoreCase = true) -> "www." + h.substring(2)
            h.startsWith("mobile.", ignoreCase = true) -> "www." + h.substring(7)
            h.contains(".m.", ignoreCase = true) -> h.replace(".m.", ".", ignoreCase = true)
            else -> h
        }
        if (newHost != h) u.buildUpon().authority(newHost).build().toString() else raw
    } catch (_: Exception) {
        raw
    }

    fun addOrUpdateMedia(item: DetectedMedia, expectedGen: Long = navigationGen) {
        val action = Runnable {
            if (expectedGen != navigationGen) return@Runnable
            val idx = detectedMedia.indexOfFirst { it.url == item.url }
            if (idx >= 0) {
                val cur = detectedMedia[idx]
                val merged = cur.copy(
                    quality = item.quality.ifBlank { cur.quality },
                    referer = item.referer.ifBlank { cur.referer },
                    origin = item.origin.ifBlank { cur.origin },
                    extraHeaders = if (item.extraHeaders.isNotEmpty()) cur.extraHeaders + item.extraHeaders else cur.extraHeaders,
                    thumbnailUrl = item.thumbnailUrl.ifBlank { cur.thumbnailUrl },
                )
                if (merged != cur) detectedMedia[idx] = merged
            } else if (detectedMedia.size < 80) {
                detectedMedia.add(0, item)
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) action.run() else mainHandler.post(action)
    }

    var pagePosterUrl by mutableStateOf("")

    fun clearMedia() {
        navigationGen++
        detectedMedia.clear()
        lastIframeUrl = ""
        pagePosterUrl = ""
        readerMode = false
    }

    fun scanDomMedia() {
        val ua = currentUa.ifBlank { webView?.settings?.userAgentString.orEmpty() }
        val gen = navigationGen
        detectedMedia.filter { it.kind == MediaKind.VIDEO && it.quality.isBlank() }.forEach {
            HlsProber.probeAsync(it, ua, this, force = true)
        }
        webView?.evaluateJavascript(MediaDetector.DOM_SCAN_JS) { raw ->
            val poster = MediaDetector.extractPagePoster(raw)
            if (poster.isNotBlank() && gen == navigationGen) {
                pagePosterUrl = poster
            }
            MediaDetector.parseDomResult(raw, currentUrl, currentTitle).forEach { addOrUpdateMedia(it, gen) }
        }
    }

    fun destroy() {
        snifferBridge?.close()
        snifferBridge = null
        val wv = webView
        webView = null
        if (wv != null) {
            try { wv.removeJavascriptInterface(SnifferJsHook.BRIDGE_NAME) } catch (_: Exception) {}
            if (isIncognito) {
                runCatching {
                    wv.clearCache(true)
                    wv.clearFormData()
                    wv.clearHistory()
                }
            }
            wv.stopLoading()
            wv.loadUrl("about:blank")
            (wv.parent as? android.view.ViewGroup)?.removeView(wv)
            wv.destroy()
        }
        if (isIncognito) {
            IncognitoProfileManager.destroyTab(id, null)
            HttpsOnlyGuard.clearSessionExceptions()
        }
    }
}

/**
 * Launcher-style browser controller:
 * HomeScreen is separate from open web tabs (never appears as a tab in TabsSwitcher).
 */
class BrowserController {
    private var nextId = 1L
    val tabs = mutableStateListOf<BrowserTab>()
    var activeIndex by mutableIntStateOf(-1)
        private set
    var isOnHome by mutableStateOf(true)
        private set
    var incognitoMode by mutableStateOf(false)
        private set

    val activeTab: BrowserTab?
        get() = if (!isOnHome && activeIndex in tabs.indices) tabs[activeIndex] else null

    /** Opens or switches to the native Bro AI tab. */
    fun openBroAiTab() {
        val existingIdx = tabs.indexOfFirst { it.isBroAi }
        if (existingIdx >= 0) {
            activeIndex = existingIdx
            isOnHome = false
            return
        }
        if (tabs.size >= 15) closeTab(0)
        val tab = BrowserTab(nextId++, BroBookmark.BRO_AI_URL, isIncognito = false, isBroAi = true)
        tabs.add(tab)
        activeIndex = tabs.lastIndex
        isOnHome = false
    }

    /** Opens gemini.google.com in a new tab and queues [pageUrl] to be pre-filled in Gemini's prompt input. */
    fun openInGeminiWithUrl(pageUrl: String) {
        if (tabs.size >= 15) {
            val evictIdx = tabs.indexOfFirst { !it.isBroAi }.takeIf { it >= 0 } ?: 0
            closeTab(evictIdx)
        }
        val tab = BrowserTab(nextId++, BroUrls.GEMINI, isIncognito = incognitoMode).apply {
            pendingGeminiPrefill = pageUrl
        }
        tabs.add(tab)
        activeIndex = tabs.lastIndex
        isOnHome = false
    }

    /** Opens multiple URLs in separate tabs, preserving any Bro AI tab, and optionally switching to the first one. */
    fun openUrlsInNewTabs(
        urls: List<String>,
        incognito: Boolean = false,
        switchToFirst: Boolean = true,
    ): Int {
        var firstAddedId: Long? = null
        var opened = 0
        for (raw in urls) {
            val rawTarget = toUrlOrGoogleSearch(raw) ?: continue
            val target = HttpsOnlyGuard.upgradeIfNeeded(TrackingCleaner.cleanUrl(rawTarget))
            if (tabs.size >= 15) {
                val evictIdx = tabs.indexOfFirst { !it.isBroAi && it.id != firstAddedId }.takeIf { it >= 0 } ?: 0
                closeTab(evictIdx)
            }
            val tab = BrowserTab(nextId++, target, isIncognito = incognito)
            tabs.add(tab)
            if (firstAddedId == null) firstAddedId = tab.id
            opened++
        }
        if (switchToFirst && firstAddedId != null) {
            val idx = tabs.indexOfFirst { it.id == firstAddedId }
            if (idx >= 0) {
                activeIndex = idx
                isOnHome = false
            }
        }
        return opened
    }

    /** Opens a URL: creates a new tab when launched from Home or from Bro AI, or navigates the active tab. */
    fun openUrl(
        raw: String,
        forceNewTab: Boolean = false,
        incognito: Boolean = incognitoMode,
        desktopMode: Boolean = false,
    ) {
        if (raw.trim() == BroBookmark.BRO_AI_URL) {
            openBroAiTab()
            return
        }
        val rawTarget = toUrlOrGoogleSearch(raw) ?: return
        val target = HttpsOnlyGuard.upgradeIfNeeded(TrackingCleaner.cleanUrl(rawTarget))
        val activeMismatch = activeIndex in tabs.indices &&
            (tabs[activeIndex].isBroAi || tabs[activeIndex].isIncognito != incognito || (desktopMode && !tabs[activeIndex].desktopMode))
        if (isOnHome || forceNewTab || activeIndex !in tabs.indices || activeMismatch) {
            if (tabs.size >= 15) {
                val evictIdx = tabs.indexOfFirst { !it.isBroAi }.takeIf { it >= 0 } ?: 0
                closeTab(evictIdx)
            }
            val tab = BrowserTab(nextId++, target, isIncognito = incognito, initialDesktopMode = desktopMode)
            tabs.add(tab)
            activeIndex = tabs.lastIndex
            isOnHome = false
        } else {
            val tab = tabs[activeIndex]
            tab.clearMedia()
            tab.url = target
            tab.currentUrl = target
            tab.progress = 10
            tab.awaitingInitialLoad = true
            tab.webView?.loadUrl(target)
        }
    }

    /** Toggles Incognito Mode ON/OFF. Turning it OFF closes and wipes all open incognito tabs. */
    fun toggleIncognitoMode(): Boolean {
        if (!incognitoMode) {
            incognitoMode = true
            return true
        }
        incognitoMode = false
        val activeTabId = if (activeIndex in tabs.indices) tabs[activeIndex].id else -1L
        val activeWasIncognito = activeIndex in tabs.indices && tabs[activeIndex].isIncognito
        val iterator = tabs.iterator()
        while (iterator.hasNext()) {
            val t = iterator.next()
            if (t.isIncognito) {
                t.destroy()
                iterator.remove()
            }
        }
        when {
            tabs.isEmpty() -> {
                activeIndex = -1
                isOnHome = true
            }
            activeWasIncognito -> {
                activeIndex = tabs.lastIndex
                isOnHome = true
            }
            else -> {
                val newIdx = tabs.indexOfFirst { it.id == activeTabId }
                activeIndex = if (newIdx >= 0) newIdx else tabs.lastIndex
            }
        }
        return false
    }

    fun openIncognitoTab(raw: String = "https://www.google.com") {
        incognitoMode = true
        openUrl(raw, forceNewTab = true, incognito = true)
    }

    fun selectTab(index: Int) {
        if (index in tabs.indices) {
            activeIndex = index
            isOnHome = false
        }
    }

    fun closeTab(index: Int) {
        if (index !in tabs.indices) return
        tabs.removeAt(index).destroy()
        when {
            tabs.isEmpty() -> {
                activeIndex = -1
                isOnHome = true
            }
            activeIndex >= tabs.size -> activeIndex = tabs.lastIndex
            index < activeIndex -> activeIndex--
        }
    }

    fun closeAllTabs() {
        tabs.forEach { it.destroy() }
        tabs.clear()
        activeIndex = -1
        isOnHome = true
    }

    fun goHome() {
        isOnHome = true
    }

    fun reload() {
        activeTab?.webView?.reload()
    }

    fun goForward() {
        activeTab?.webView?.takeIf { it.canGoForward() }?.goForward()
    }

    /** Back on web: history -> close current tab -> Home. Back on Home: exit (false). */
    fun handleBack(): Boolean {
        if (isOnHome) return false
        val tab = activeTab ?: run { isOnHome = true; return true }
        val wv = tab.webView
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
            return true
        }
        closeTab(activeIndex)
        return true
    }

    companion object {
        fun toUrlOrGoogleSearch(raw: String): String? {
            val t = raw.trim()
            if (t.isEmpty()) return null
            if (t.startsWith("http://", ignoreCase = true) || t.startsWith("https://", ignoreCase = true)) {
                return t
            }
            if (t.contains("://")) {
                return BroUrls.GOOGLE_SEARCH + URLEncoder.encode(t, "UTF-8")
            }
            return if (t.contains(".") && !t.contains(" ")) "https://$t"
            else BroUrls.GOOGLE_SEARCH + URLEncoder.encode(t, "UTF-8")
        }
    }
}
