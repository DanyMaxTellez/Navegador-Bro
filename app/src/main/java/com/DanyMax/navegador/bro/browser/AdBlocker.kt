package com.DanyMax.navegador.bro.browser

import android.net.Uri

/**
 * Native AdBlock, dynamic filter-list engine, per-site whitelist, and Anti-Redirect shield.
 * Runs in O(1) per request in WebViewClient with zero network overhead.
 */
object AdBlocker {
    @Volatile var enabled: Boolean = true
    @Volatile var antiRedirectEnabled: Boolean = true
    @Volatile private var extraHosts: Set<String> = emptySet()
    @Volatile private var whitelistedHosts: Set<String> = emptySet()

    private val CORE_HOSTS = hashSetOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com",
        "adservice.google.com", "pagead2.googlesyndication.com", "tpc.googlesyndication.com",
        "adnxs.com", "adsrvr.org", "amazon-adsystem.com", "criteo.com", "criteo.net",
        "pubmatic.com", "rubiconproject.com", "openx.net", "casalemedia.com",
        "taboola.com", "outbrain.com", "mgid.com", "revcontent.com", "zedo.com",
        "media.net", "bidswitch.net", "sharethrough.com", "teads.tv", "smartadserver.com",
        "popads.net", "popcash.net", "propellerads.com", "propellerclick.com",
        "exoclick.com", "exosrv.com", "juicyads.com", "trafficjunky.net", "trafficstars.com",
        "adsterra.com", "highperformanceformat.com", "profitablegatecpm.com",
        "plugrush.com", "hilltopads.net", "clickadu.com", "monetag.com", "a-ads.com",
        "onclickads.net", "onclickmax.com", "pushame.com", "notifpush.com",
        "acscdn.com", "dtscout.com", "adskeeper.co.uk", "adskeeper.com",
        "tsyndicate.com", "realsrv.com", "magsrv.com", "betterbanners.org",
        "google-analytics.com", "googletagmanager.com", "analytics.google.com",
        "scorecardresearch.com", "quantserve.com", "hotjar.com", "hotjar.io",
        "fullstory.com", "mouseflow.com", "crazyegg.com", "mixpanel.com",
        "segment.io", "segment.com", "amplitude.com", "clarity.ms",
        "connect.facebook.net", "pixel.facebook.com", "analytics.tiktok.com",
        "ads.twitter.com", "static.ads-twitter.com", "bat.bing.com",
        "newrelic.com", "bam.nr-data.net", "bugsnag.com", "sentry.io",
        "branch.io", "appsflyer.com", "adjust.com", "kochava.com",
        "onesignal.com", "gravitec.net", "pushengage.com",
    )

    fun configure(enabled: Boolean, antiRedirect: Boolean, extraHosts: Set<String>, whitelist: Set<String>) {
        this.enabled = enabled
        this.antiRedirectEnabled = antiRedirect
        this.extraHosts = extraHosts
        this.whitelistedHosts = whitelist
    }

    fun activeRuleCount(): Int = CORE_HOSTS.size + extraHosts.size

    fun isWhitelisted(pageUrl: String): Boolean {
        val host = hostOf(pageUrl)
        if (host.isEmpty()) return false
        return matchesSet(host, whitelistedHosts)
    }

    fun isBlocked(url: String, pageUrl: String = ""): Boolean {
        if (!enabled) return false
        if (pageUrl.isNotBlank() && isWhitelisted(pageUrl)) return false
        val host = hostOf(url)
        if (host.isEmpty()) return false
        return isBlockedHost(host)
    }

    fun isBlockedHost(host: String): Boolean {
        val h = host.lowercase()
        return matchesSet(h, CORE_HOSTS) || matchesSet(h, extraHosts)
    }

    /**
     * Anti-Redirect Shield for shouldOverrideUrlLoading:
     * 1. Always blocks navigation to known ad/popunder/malware domains (even if triggered on tap).
     * 2. Blocks automatic cross-domain redirects (!hasGesture) when antiRedirectEnabled is true.
     */
    fun shouldBlockNavigation(currentUrl: String, targetUrl: String, hasGesture: Boolean): Boolean {
        val targetHost = hostOf(targetUrl)
        if (targetHost.isEmpty()) return false
        if (enabled && !isWhitelisted(currentUrl) && isBlockedHost(targetHost)) return true
        if (!antiRedirectEnabled || hasGesture) return false
        val curHost = hostOf(currentUrl)
        if (curHost.isEmpty() || isWhitelisted(currentUrl)) return false
        return rootDomain(curHost) != rootDomain(targetHost)
    }

    private fun hostOf(url: String): String =
        try { Uri.parse(url).host?.lowercase()?.removePrefix("www.").orEmpty() } catch (_: Exception) { "" }

    private fun rootDomain(host: String): String {
        val parts = host.split('.')
        return if (parts.size >= 2) "${parts[parts.size - 2]}.${parts.last()}" else host
    }

    private fun matchesSet(host: String, set: Set<String>): Boolean {
        if (set.isEmpty()) return false
        var cur = host
        while (cur.isNotEmpty()) {
            if (cur in set) return true
            val dot = cur.indexOf('.')
            if (dot < 0) break
            cur = cur.substring(dot + 1)
        }
        return false
    }
}
