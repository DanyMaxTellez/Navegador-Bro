package com.danymaxapps.navegadorbro.browser

import android.net.Uri
import java.util.concurrent.ConcurrentHashMap

/**
 * Upgrades http:// navigations to https:// when HTTPS-Only mode is enabled,
 * skipping local network addresses, whitelisted sites, and temporary user exceptions.
 */
object HttpsOnlyGuard {
    @Volatile
    var enabled: Boolean = false

    private val allowedHttpHosts = ConcurrentHashMap.newKeySet<String>()
    private val upgradedUrls = ConcurrentHashMap.newKeySet<String>()

    fun upgradeIfNeeded(url: String): String {
        if (!enabled || !url.startsWith("http://", ignoreCase = true)) return url
        val host = extractHost(url)
        if (host.isEmpty() || isLocalHost(host) || host in allowedHttpHosts || AdBlocker.isWhitelisted(url)) {
            return url
        }
        val upgraded = "https://" + url.substring(7)
        if (upgradedUrls.size > 200) upgradedUrls.clear()
        upgradedUrls.add(normalize(upgraded))
        return upgraded
    }

    fun wasUpgraded(url: String): Boolean = normalize(url) in upgradedUrls

    fun toHttpFallback(httpsUrl: String): String =
        if (httpsUrl.startsWith("https://", ignoreCase = true)) "http://" + httpsUrl.substring(8) else httpsUrl

    fun allowHostForSession(url: String) {
        val host = extractHost(url)
        if (host.isNotEmpty()) allowedHttpHosts.add(host)
    }

    fun clearSessionExceptions() {
        allowedHttpHosts.clear()
        upgradedUrls.clear()
    }

    private fun normalize(url: String): String = url.trim().trimEnd('/')

    private fun extractHost(url: String): String = try {
        Uri.parse(url).host.orEmpty().lowercase().removePrefix("www.")
    } catch (_: Exception) {
        ""
    }

    private fun isLocalHost(host: String): Boolean {
        if (host == "localhost" || host == "::1" || host == "[::1]" ||
            host.startsWith("127.") || host.startsWith("10.") ||
            host.startsWith("192.168.") || host.endsWith(".local")
        ) return true
        if (host.startsWith("172.")) {
            val secondOctet = host.substring(4).substringBefore('.').toIntOrNull()
            if (secondOctet != null && secondOctet in 16..31) return true
        }
        return false
    }
}
