package com.DanyMax.navegador.bro.browser

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebViewDatabase
import com.DanyMax.navegador.bro.data.HistoryRepository

/**
 * DuckDuckGo-style "Burn Session" wipe: closes all tabs, clears cookies, WebStorage
 * (localStorage/IndexedDB), WebView cache, form data, HLS cache, and browsing history
 * so nothing from untrusted websites remains on the device.
 */
object SessionBurner {
    @OptIn(coil.annotation.ExperimentalCoilApi::class)
    fun burnAll(context: Context, controller: BrowserController, historyRepo: HistoryRepository) {
        // Clear active WebView caches before destroying tabs
        controller.tabs.forEach { tab ->
            try { tab.webView?.clearCache(true) } catch (_: Exception) {}
            try { tab.webView?.clearFormData() } catch (_: Exception) {}
            try { tab.webView?.clearHistory() } catch (_: Exception) {}
        }
        controller.closeAllTabs()

        try {
            val cm = CookieManager.getInstance()
            cm.removeAllCookies(null)
            cm.flush()
        } catch (_: Exception) {}

        try { WebStorage.getInstance().deleteAllData() } catch (_: Exception) {}
        try {
            val db = WebViewDatabase.getInstance(context)
            db.clearHttpAuthUsernamePassword()
            @Suppress("DEPRECATION")
            db.clearFormData()
        } catch (_: Exception) {}

        historyRepo.clearAll()
        HlsManifestCache.clear()
        HlsProber.clear()
        HttpsOnlyGuard.clearSessionExceptions()
        AdBlocker.clearSessionExceptions()
        IncognitoProfileManager.cleanupOrphanedProfiles()
        runCatching {
            val loader = coil.Coil.imageLoader(context)
            loader.memoryCache?.clear()
            loader.diskCache?.clear()
        }
        runCatching { java.io.File(context.cacheDir, "camera_uploads").deleteRecursively() }
    }
}
