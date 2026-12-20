package com.danymaxapps.navegadorbro.browser

import android.webkit.WebView

/**
 * Cosmetic ad/cookie-banner CSS filter + YouTube anti-ad scriptlet.
 * Injected only when AdBlocker is enabled and the current site is not whitelisted.
 */
object CosmeticAndScriptlets {
    private const val COSMETIC_JS = """
        (function(){
          try {
            if (document.getElementById('__bro_cosmetic')) return;
            var css =
              'ins.adsbygoogle,[id^="google_ads_"],[id^="div-gpt-ad"],' +
              '.adsbygoogle,.ad-banner,.ad-slot,.ad-container,.sponsored-content,' +
              'ytd-ad-slot-renderer,ytd-in-feed-ad-layout-renderer,ytd-display-ad-renderer,' +
              'ytd-promoted-sparkles-web-renderer,ytm-promoted-sparkles-web-renderer,' +
              'ad-slot-renderer,#player-ads,.ytp-ad-overlay-container,.ytp-ad-module,' +
              '[id*="cookie-banner"],[class*="cookie-banner"],[id*="cookieConsent"],[class*="cookie-consent"]' +
              '{display:none!important;visibility:hidden!important;height:0!important;min-height:0!important;}';
            var s = document.createElement('style');
            s.id = '__bro_cosmetic';
            s.textContent = css;
            (document.head || document.documentElement).appendChild(s);
          } catch(e) {}
        })();
    """

    private const val YOUTUBE_AD_JS = """
        (function(){
          try {
            if (window.__broYtAdSkip) return;
            window.__broYtAdSkip = true;
            if (window.ytInitialPlayerResponse) {
              delete window.ytInitialPlayerResponse.adPlacements;
              delete window.ytInitialPlayerResponse.playerAds;
              delete window.ytInitialPlayerResponse.adSlots;
            }
            setInterval(function(){
              try {
                if (document.hidden) return;
                var skip = document.querySelector('.ytp-ad-skip-button,.ytp-ad-skip-button-modern,.ytp-skip-ad-button');
                if (skip) skip.click();
                var player = document.querySelector('.html5-video-player');
                var video = document.querySelector('video');
                var isAd = !!(player && (player.classList.contains('ad-showing') || player.classList.contains('ad-interrupting')));
                if (video && isAd) {
                  if (!video.muted) {
                    window.__broMutedByAd = true;
                    video.muted = true;
                  }
                  if (isFinite(video.duration) && video.duration > 0) video.currentTime = video.duration;
                } else if (video && window.__broMutedByAd) {
                  video.muted = false;
                  window.__broMutedByAd = false;
                }
              } catch(_) {}
            }, 600);
          } catch(e) {}
        })();
    """

    fun applyIfAllowed(webView: WebView?, pageUrl: String) {
        if (webView == null || !AdBlocker.enabled || AdBlocker.isWhitelisted(pageUrl)) return
        webView.evaluateJavascript(COSMETIC_JS, null)
        val host = try { android.net.Uri.parse(pageUrl).host?.lowercase().orEmpty() } catch (_: Exception) { "" }
        if (host == "youtube.com" || host.endsWith(".youtube.com") || host == "youtu.be") {
            webView.evaluateJavascript(YOUTUBE_AD_JS, null)
        }
    }
}
