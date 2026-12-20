package com.danymaxapps.navegadorbro.browser

import android.net.Uri

/**
 * Native AdBlock, dynamic filter-list engine, per-site whitelist, and Anti-Redirect shield.
 * Runs in O(1) per request in WebViewClient with zero network overhead.
 */
object AdBlocker {
    @Volatile var enabled: Boolean = true
    @Volatile var antiRedirectEnabled: Boolean = true
    @Volatile private var extraHosts: Set<String> = emptySet()
    @Volatile private var thirdPartyHosts: Set<String> = emptySet()
    @Volatile private var whitelistedHosts: Set<String> = emptySet()
    private val sessionAllowedRedirectHosts = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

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

    private val MULTI_PART_TLDS = hashSetOf(
        "co.uk", "org.uk", "gov.uk", "ac.uk",
        "com.mx", "org.mx", "gob.mx", "edu.mx",
        "com.ar", "com.br", "com.co", "com.pe", "com.ve", "com.ec",
        "com.uy", "com.py", "com.bo", "com.cl", "com.do",
        "com.es", "nom.es", "org.es",
        "com.au", "net.au", "org.au", "co.nz",
        "co.jp", "co.kr", "co.in", "co.za",
        "com.cn", "com.tw", "com.hk", "com.sg", "com.tr",
    )

    private val REGIONAL_CCTLDS = hashSetOf(
        "com", "org", "net",
        "mx", "es", "ar", "br", "co", "cl", "pe", "uk", "fr", "de", "it",
        "ca", "jp", "au", "in", "us", "pt", "nl", "be", "ch", "at", "pl",
        "se", "no", "dk", "fi", "ie", "nz", "kr", "tw", "hk", "sg",
    )

    private val ECOSYSTEM_GROUPS = mapOf(
        "github.com" to "github",
        "githubusercontent.com" to "github",
        "githubassets.com" to "github",
        "github.io" to "github",
        "gh.io" to "github",
        "google.com" to "google",
        "googleapis.com" to "google",
        "gstatic.com" to "google",
        "googleusercontent.com" to "google",
        "youtube.com" to "google",
        "youtu.be" to "google",
        "ytimg.com" to "google",
        "googlevideo.com" to "google",
        "g.co" to "google",
        "goo.gl" to "google",
        "x.com" to "x",
        "twitter.com" to "x",
        "twimg.com" to "x",
        "t.co" to "x",
        "facebook.com" to "meta",
        "fb.com" to "meta",
        "fb.me" to "meta",
        "fbcdn.net" to "meta",
        "messenger.com" to "meta",
        "instagram.com" to "meta",
        "cdninstagram.com" to "meta",
        "microsoft.com" to "microsoft",
        "live.com" to "microsoft",
        "office.com" to "microsoft",
        "msn.com" to "microsoft",
        "bing.com" to "microsoft",
        "microsoftonline.com" to "microsoft",
        "amazon.com" to "amazon",
        "amzn.to" to "amazon",
        "amzn.eu" to "amazon",
        "media-amazon.com" to "amazon",
        "reddit.com" to "reddit",
        "redd.it" to "reddit",
        "redditstatic.com" to "reddit",
        "redditmedia.com" to "reddit",
        "wikipedia.org" to "wikimedia",
        "wikimedia.org" to "wikimedia",
    )

    fun configure(
        enabled: Boolean,
        antiRedirect: Boolean,
        extraHosts: Set<String>,
        whitelist: Set<String>,
        thirdPartyHosts: Set<String> = emptySet(),
    ) {
        this.enabled = enabled
        this.antiRedirectEnabled = antiRedirect
        this.extraHosts = extraHosts
        this.thirdPartyHosts = thirdPartyHosts
        this.whitelistedHosts = whitelist
    }

    fun setFlags(enabled: Boolean, antiRedirect: Boolean) {
        this.enabled = enabled
        this.antiRedirectEnabled = antiRedirect
    }

    fun setWhitelist(whitelist: Set<String>) {
        this.whitelistedHosts = whitelist
    }

    fun setFilterSets(extraHosts: Set<String>, thirdPartyHosts: Set<String>) {
        this.extraHosts = extraHosts
        this.thirdPartyHosts = thirdPartyHosts
    }

    fun activeRuleCount(): Int = CORE_HOSTS.size + extraHosts.size + thirdPartyHosts.size

    fun allowRedirectHostForSession(url: String) {
        val host = hostOf(url)
        if (host.isEmpty()) return
        sessionAllowedRedirectHosts.add(host)
        sessionAllowedRedirectHosts.add(rootDomain(host))
    }

    fun clearSessionExceptions() {
        sessionAllowedRedirectHosts.clear()
    }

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
        val pageHost = if (pageUrl.isNotBlank()) hostOf(pageUrl) else ""
        if (pageHost.isNotEmpty() && rootDomain(host) == rootDomain(pageHost)) {
            return host != pageHost && (matchesSet(host, CORE_HOSTS) || matchesSet(host, extraHosts))
        }
        return isBlockedHost(host) || matchesSet(host, thirdPartyHosts)
    }

    fun isBlockedHost(host: String): Boolean {
        val h = host.lowercase()
        return matchesSet(h, CORE_HOSTS) || matchesSet(h, extraHosts)
    }

    /**
     * Anti-Redirect Shield for main-frame navigations:
     * 1. Respects whitelist on either source or target URL and per-session "Permitir" exceptions.
     * 2. Always blocks navigation to known CORE ad/popunder/malware domains; blocks extraHosts on non-gesture redirects.
     * 3. Blocks automatic cross-domain redirects (!hasGesture && !isInitialLoad) outside the same site/ecosystem.
     */
    fun shouldBlockNavigation(
        currentUrl: String,
        targetUrl: String,
        hasGesture: Boolean,
        isInitialLoad: Boolean = false,
    ): Boolean {
        val targetHost = hostOf(targetUrl)
        if (targetHost.isEmpty()) return false
        if (isWhitelisted(currentUrl) || isWhitelisted(targetUrl)) return false
        if (matchesSet(targetHost, sessionAllowedRedirectHosts)) return false
        if (enabled) {
            if (matchesSet(targetHost, CORE_HOSTS)) return true
            if (!hasGesture && matchesSet(targetHost, extraHosts)) return true
        }
        if (!antiRedirectEnabled || hasGesture || isInitialLoad) return false
        val curHost = hostOf(currentUrl)
        if (curHost.isEmpty()) return false
        return !isSameSiteOrEcosystem(curHost, targetHost)
    }

    private fun hostOf(url: String): String =
        try { Uri.parse(url).host?.lowercase()?.removePrefix("www.").orEmpty() } catch (_: Exception) { "" }

    private fun rootDomain(host: String): String {
        val parts = host.split('.')
        if (parts.size <= 2) return host
        val lastTwo = "${parts[parts.size - 2]}.${parts.last()}"
        if (lastTwo in MULTI_PART_TLDS && parts.size >= 3) {
            return "${parts[parts.size - 3]}.$lastTwo"
        }
        return lastTwo
    }

    private fun isSameSiteOrEcosystem(hostA: String, hostB: String): Boolean {
        val rootA = rootDomain(hostA)
        val rootB = rootDomain(hostB)
        if (rootA == rootB) return true
        val groupA = ECOSYSTEM_GROUPS[rootA]
        if (groupA != null && groupA == ECOSYSTEM_GROUPS[rootB]) return true
        val brandA = rootA.substringBefore('.')
        val brandB = rootB.substringBefore('.')
        val tldA = rootA.substringAfter('.', "")
        val tldB = rootB.substringAfter('.', "")
        return brandA == brandB && brandA.length >= 4 && isStandardRegionalTld(tldA) && isStandardRegionalTld(tldB)
    }

    private fun isStandardRegionalTld(tld: String): Boolean =
        tld in MULTI_PART_TLDS || tld in REGIONAL_CCTLDS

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
