package com.danymaxapps.navegadorbro.browser

import android.content.Context
import android.util.Log
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebViewDatabase
import com.danymaxapps.navegadorbro.data.HistoryRepository

/**
 * DuckDuckGo-style "Burn Session" wipe: closes all tabs, clears cookies, WebStorage
 * (localStorage/IndexedDB), WebView cache, form data, HLS cache, and browsing history
 * so nothing from untrusted websites remains on the device.
 */
object SessionBurner {
    private const val TAG = "SessionBurner"

    @OptIn(coil.annotation.ExperimentalCoilApi::class)
    fun burnAll(
        context: Context,
        controller: BrowserController,
        historyRepo: HistoryRepository,
        keepAccounts: Boolean = false,
    ): Boolean {
        var allClean = true
        // Clear active WebView caches before destroying tabs
        controller.tabs.forEach { tab ->
            try { tab.webView?.clearCache(true) } catch (e: Exception) { Log.w(TAG, "clearCache failed", e); allClean = false }
            try { tab.webView?.clearFormData() } catch (e: Exception) { Log.w(TAG, "clearFormData failed", e); allClean = false }
            try { tab.webView?.clearHistory() } catch (e: Exception) { Log.w(TAG, "clearHistory failed", e); allClean = false }
        }
        controller.closeAllTabs()

        if (!keepAccounts) {
            try {
                val cm = CookieManager.getInstance()
                cm.removeAllCookies(null)
                cm.flush()
            } catch (e: Exception) {
                Log.w(TAG, "CookieManager wipe failed", e)
                allClean = false
            }

            try {
                WebStorage.getInstance().deleteAllData()
            } catch (e: Exception) {
                Log.w(TAG, "WebStorage wipe failed", e)
                allClean = false
            }
        }

        try {
            val db = WebViewDatabase.getInstance(context)
            if (!keepAccounts) db.clearHttpAuthUsernamePassword()
            @Suppress("DEPRECATION")
            db.clearFormData()
        } catch (e: Exception) {
            Log.w(TAG, "WebViewDatabase wipe failed", e)
            allClean = false
        }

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
        }.onFailure {
            Log.w(TAG, "Coil cache wipe failed", it)
            allClean = false
        }
        runCatching {
            val dir = java.io.File(context.cacheDir, "camera_uploads")
            if (dir.exists() && !dir.deleteRecursively()) allClean = false
        }.onFailure {
            Log.w(TAG, "camera_uploads wipe failed", it)
            allClean = false
        }
        return allClean
    }
}
