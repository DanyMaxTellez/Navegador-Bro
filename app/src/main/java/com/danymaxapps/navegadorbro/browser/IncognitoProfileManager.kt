package com.danymaxapps.navegadorbro.browser

import android.view.View
import android.webkit.CookieManager
import android.webkit.WebView
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

/**
 * Isolated WebView profile manager for Incognito tabs (inspired by mi-browser's IncognitoProfiles).
 * Every incognito tab gets its own ProfileStore profile so cookies, storage, cache, and permissions
 * never cross into normal tabs or other incognito tabs, and are wiped immediately when that tab closes.
 */
object IncognitoProfileManager {
    private const val PROFILE_PREFIX = "bro_incognito_"
    private val tabToProfile = HashMap<Long, String>()

    val isMultiProfileSupported: Boolean
        get() = WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)

    /** Attaches a dedicated isolated profile to [wv] BEFORE any page or cookie touches it. */
    fun attach(tabId: Long, wv: WebView) {
        wv.importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
        if (!isMultiProfileSupported) return
        val profileName = "${PROFILE_PREFIX}${tabId}_${System.currentTimeMillis()}"
        runCatching {
            ProfileStore.getInstance().getOrCreateProfile(profileName)
            WebViewCompat.setProfile(wv, profileName)
            tabToProfile[tabId] = profileName
        }
    }

    /** Returns the right CookieManager for [wv]: the isolated profile's jar if incognito. */
    fun cookieManagerFor(wv: WebView, isIncognito: Boolean): CookieManager {
        if (isIncognito && isMultiProfileSupported) {
            runCatching { return WebViewCompat.getProfile(wv).cookieManager }
        }
        return CookieManager.getInstance()
    }

    /** Wipes all storage, cookies, cache, and permissions for an incognito tab on close. */
    fun destroyTab(tabId: Long, wv: WebView?) {
        runCatching {
            wv?.clearCache(true)
            wv?.clearFormData()
            wv?.clearHistory()
        }
        val profileName = tabToProfile.remove(tabId)
        if (profileName != null && isMultiProfileSupported) {
            runCatching {
                val store = ProfileStore.getInstance()
                store.getProfile(profileName)?.run {
                    cookieManager.removeAllCookies(null)
                    cookieManager.flush()
                    webStorage.deleteAllData()
                    geolocationPermissions.clearAll()
                }
                runCatching { store.deleteProfile(profileName) }
            }
        } else if (!isMultiProfileSupported) {
            runCatching {
                val cm = CookieManager.getInstance()
                cm.removeAllCookies(null)
                cm.flush()
                android.webkit.WebStorage.getInstance().deleteAllData()
            }
        }
    }

    /** Deletes leftover incognito profile directories from previous app runs on startup. */
    fun cleanupOrphanedProfiles() {
        if (!isMultiProfileSupported) return
        runCatching {
            val store = ProfileStore.getInstance()
            val active = tabToProfile.values.toSet()
            store.allProfileNames
                .filter { it.startsWith(PROFILE_PREFIX) && it !in active }
                .forEach { name -> runCatching { store.deleteProfile(name) } }
        }
    }
}
