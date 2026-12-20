package com.danymaxapps.navegadorbro.browser

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

import androidx.swiperefreshlayout.widget.SwipeRefreshLayout

/**
 * Native Android WebView host for the active BrowserTab with native pull-to-refresh.
 * Reuses the tab's WebView instance so switching tabs or visiting Home never reloads pages.
 */
@Composable
fun BroWebViewHost(
    tab: BrowserTab,
    onDownloadRequest: (url: String, userAgent: String, contentDisposition: String, mimeType: String) -> Unit,
    onPageVisited: (url: String, title: String) -> Unit = { _, _ -> },
    onRedirectBlocked: (targetUrl: String) -> Unit = {},
    onHttpsFallback: (httpUrl: String) -> Unit = {},
    onCustomViewChanged: (view: android.view.View?, callback: WebChromeClient.CustomViewCallback?) -> Unit = { _, _ -> },
    onLongPressTarget: (com.danymaxapps.navegadorbro.ui.WebHitTarget) -> Unit = {},
    onShowFileChooser: (
        callback: android.webkit.ValueCallback<Array<android.net.Uri>>,
        params: WebChromeClient.FileChooserParams?,
    ) -> Boolean = { _, _ -> false },
    onOpenNewTab: (url: String) -> Unit = {},
    pullToRefreshEnabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    key(tab.id) {
        AndroidView(
            modifier = modifier.fillMaxSize(),
            factory = { ctx ->
                val wv = tab.webView ?: createConfiguredWebView(
                    ctx, tab, onDownloadRequest, onPageVisited, onRedirectBlocked,
                    onHttpsFallback, onCustomViewChanged, onLongPressTarget, onShowFileChooser, onOpenNewTab,
                ).also {
                    tab.webView = it
                    if (tab.url.isNotBlank()) it.loadUrl(tab.url)
                }
                (wv.parent as? ViewGroup)?.removeView(wv)
                SwipeRefreshLayout(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    setProgressBackgroundColorSchemeColor(0xFF141E30.toInt())
                    setColorSchemeColors(0xFF38BDF8.toInt(), 0xFF6366F1.toInt())
                    setDistanceToTriggerSync((130f * ctx.resources.displayMetrics.density).toInt())
                    setOnChildScrollUpCallback { _, _ ->
                        val cur = tab.webView
                        cur == null || cur.scrollY > 0 || cur.canScrollVertically(-1) || tab.blockPullRefreshForTouch
                    }
                    setOnRefreshListener {
                        val cur = tab.webView
                        if (cur == null) {
                            isRefreshing = false
                        } else if (cur.url.isNullOrBlank() && tab.url.isNotBlank()) {
                            cur.loadUrl(tab.url)
                        } else {
                            cur.reload()
                        }
                    }
                    isEnabled = pullToRefreshEnabled
                    addView(
                        wv,
                        ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        ),
                    )
                }
            },
            update = { swipe ->
                swipe.isEnabled = pullToRefreshEnabled
                if (swipe.isRefreshing && tab.progress >= 95) {
                    swipe.isRefreshing = false
                }
                val wv = tab.webView
                if (wv != null && tab.url.isNotBlank() && wv.url.isNullOrBlank()) {
                    wv.loadUrl(tab.url)
                }
            },
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun createConfiguredWebView(
    context: Context,
    tab: BrowserTab,
    onDownloadRequest: (url: String, userAgent: String, contentDisposition: String, mimeType: String) -> Unit,
    onPageVisited: (url: String, title: String) -> Unit,
    onRedirectBlocked: (targetUrl: String) -> Unit,
    onHttpsFallback: (httpUrl: String) -> Unit,
    onCustomViewChanged: (view: android.view.View?, callback: WebChromeClient.CustomViewCallback?) -> Unit,
    onLongPressTarget: (com.danymaxapps.navegadorbro.ui.WebHitTarget) -> Unit,
    onShowFileChooser: (
        callback: android.webkit.ValueCallback<Array<android.net.Uri>>,
        params: WebChromeClient.FileChooserParams?,
    ) -> Boolean,
    onOpenNewTab: (url: String) -> Unit,
): WebView {
    return WebView(context).apply {
        if (tab.isIncognito) {
            IncognitoProfileManager.attach(tab.id, this)
        }
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        )
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, true)
        }
        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            @Suppress("DEPRECATION")
            databaseEnabled = true
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = true
            displayZoomControls = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = false
            allowContentAccess = true
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(true)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                safeBrowsingEnabled = true
            }
        }
        tab.applyInitialDesktopUserAgent(this)
        val cm = IncognitoProfileManager.cookieManagerFor(this, tab.isIncognito)
        cm.setAcceptCookie(true)
        cm.setAcceptThirdPartyCookies(this, !tab.isIncognito)
        val bridge = MediaSnifferBridge(tab)
        tab.snifferBridge = bridge
        addJavascriptInterface(bridge, SnifferJsHook.BRIDGE_NAME)
        val hasDocStart = androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.DOCUMENT_START_SCRIPT)
        if (hasDocStart) {
            androidx.webkit.WebViewCompat.addDocumentStartJavaScript(this, SnifferJsHook.SCRIPT, setOf("*"))
        }

        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val targetUrl = request?.url?.toString().orEmpty()
                val scheme = request?.url?.scheme?.lowercase().orEmpty()
                if (scheme == "about" || scheme == "blob" || scheme == "data") return false
                if (scheme == "mailto" || scheme == "tel") {
                    runCatching {
                        context.startActivity(
                            android.content.Intent(android.content.Intent.ACTION_VIEW, request?.url),
                        )
                    }
                    return true
                }
                if (scheme != "http" && scheme != "https") return true
                val isMainFrame = request?.isForMainFrame != false
                if (isMainFrame &&
                    AdBlocker.shouldBlockNavigation(
                        tab.currentUrl,
                        targetUrl,
                        request?.hasGesture() == true,
                        isInitialLoad = tab.awaitingInitialLoad,
                    )
                ) {
                    tab.progress = 100
                    post { onRedirectBlocked(targetUrl) }
                    return true
                }
                if (isMainFrame) {
                    val upgraded = HttpsOnlyGuard.upgradeIfNeeded(targetUrl)
                    if (upgraded != targetUrl) {
                        view?.loadUrl(upgraded)
                        return true
                    }
                }
                return false
            }

            override fun onRenderProcessGone(view: WebView?, detail: android.webkit.RenderProcessGoneDetail?): Boolean {
                if (view != null && tab.webView === view) {
                    val parent = view.parent as? SwipeRefreshLayout
                    parent?.isRefreshing = false
                    (view.parent as? ViewGroup)?.removeView(view)
                    tab.webView = null
                    runCatching { view.destroy() }
                    val recoverUrl = tab.currentUrl.ifBlank { tab.url }
                    if (parent != null && recoverUrl.isNotBlank()) {
                        val fresh = createConfiguredWebView(
                            context, tab, onDownloadRequest, onPageVisited, onRedirectBlocked,
                            onHttpsFallback, onCustomViewChanged, onLongPressTarget, onShowFileChooser, onOpenNewTab,
                        )
                        tab.webView = fresh
                        parent.addView(
                            fresh,
                            ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            ),
                        )
                        fresh.loadUrl(recoverUrl)
                    }
                }
                return true
            }

            override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): android.webkit.WebResourceResponse? {
                val reqUrl = request?.url?.toString()
                if (!reqUrl.isNullOrBlank()) {
                    val pageUrl = tab.currentUrl
                    if (!request.isForMainFrame && AdBlocker.isBlocked(reqUrl, pageUrl)) {
                        return android.webkit.WebResourceResponse("text/plain", "utf-8", java.io.ByteArrayInputStream(ByteArray(0)))
                    }
                    val hdrs = request.requestHeaders ?: emptyMap()
                    val accept = hdrs.entries.firstOrNull { it.key.equals("Accept", true) }?.value.orEmpty()
                    if (!request.isForMainFrame && accept.contains("text/html", ignoreCase = true)) {
                        tab.lastIframeUrl = reqUrl
                    }
                    val fallbackRef = tab.lastIframeUrl.ifBlank { pageUrl }
                    val gen = tab.navigationGen
                    MediaDetector.inspectNetworkUrl(reqUrl, hdrs, fallbackRef, tab.currentTitle)?.let { detected ->
                        tab.addOrUpdateMedia(detected, gen)
                        HlsProber.probeAsync(detected, tab.currentUa, tab)
                    }
                }
                return null
            }

            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: android.webkit.WebResourceError?) {
                if (request?.isForMainFrame == true) {
                    (view?.parent as? SwipeRefreshLayout)?.isRefreshing = false
                }
                val failUrl = request?.url?.toString().orEmpty()
                if (request?.isForMainFrame == true && HttpsOnlyGuard.wasUpgraded(failUrl)) {
                    post { onHttpsFallback(HttpsOnlyGuard.toHttpFallback(failUrl)) }
                }
            }

            override fun onReceivedSslError(view: WebView?, handler: android.webkit.SslErrorHandler?, error: android.net.http.SslError?) {
                handler?.cancel()
                (view?.parent as? SwipeRefreshLayout)?.isRefreshing = false
                val failUrl = error?.url.orEmpty()
                if (HttpsOnlyGuard.wasUpgraded(failUrl)) {
                    post { onHttpsFallback(HttpsOnlyGuard.toHttpFallback(failUrl)) }
                }
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                if (!url.isNullOrBlank() && url != tab.url) {
                    tab.clearMedia()
                    tab.url = url
                }
                if (!url.isNullOrBlank()) tab.currentUrl = url
                tab.progress = 15
                tab.canGoBack = view?.canGoBack() == true
                tab.canGoForward = view?.canGoForward() == true
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                (view?.parent as? SwipeRefreshLayout)?.isRefreshing = false
                if (!url.isNullOrBlank()) {
                    tab.url = url
                    tab.currentUrl = url
                    if (url != "about:blank") tab.awaitingInitialLoad = false
                }
                val pageTitle = view?.title.orEmpty()
                tab.title = pageTitle
                tab.currentTitle = pageTitle
                tab.progress = 100
                tab.canGoBack = view?.canGoBack() == true
                tab.canGoForward = view?.canGoForward() == true
                if (!url.isNullOrBlank() && !tab.isIncognito) onPageVisited(url, pageTitle)
                tab.applyPageModes(view)
                CosmeticAndScriptlets.applyIfAllowed(view, tab.currentUrl)
                view?.evaluateJavascript(SnifferJsHook.PULL_GUARD_JS, null)
                tab.scanDomMedia()
                val geminiPrefill = tab.pendingGeminiPrefill
                if (geminiPrefill != null && !url.isNullOrBlank()) {
                    val h = try { android.net.Uri.parse(url).host.orEmpty().lowercase() } catch (_: Exception) { "" }
                    if (h == "gemini.google.com" || h.endsWith(".gemini.google.com")) {
                        tab.pendingGeminiPrefill = null
                        val quoted = org.json.JSONObject.quote("$geminiPrefill\n")
                        val js = """
                            (function(){
                              var txt = $quoted;
                              var tries = 0;
                              var timer = setInterval(function(){
                                tries++;
                                var ed = document.querySelector('rich-textarea .ql-editor[contenteditable="true"]')
                                  || document.querySelector('.ql-editor[contenteditable="true"]')
                                  || document.querySelector('[role="textbox"][contenteditable="true"]');
                                if (ed) {
                                  clearInterval(timer);
                                  try {
                                    ed.focus();
                                    var sel = window.getSelection();
                                    var range = document.createRange();
                                    range.selectNodeContents(ed);
                                    range.collapse(false);
                                    sel.removeAllRanges();
                                    sel.addRange(range);
                                    var ok = document.execCommand && document.execCommand('insertText', false, txt);
                                    if (!ok || (ed.textContent || '').trim().length === 0) {
                                      ed.innerHTML = '';
                                      var p1 = document.createElement('p');
                                      p1.textContent = txt.trim();
                                      var p2 = document.createElement('p');
                                      p2.appendChild(document.createElement('br'));
                                      ed.appendChild(p1);
                                      ed.appendChild(p2);
                                      ed.dispatchEvent(new Event('input', { bubbles: true }));
                                      var r2 = document.createRange();
                                      r2.setStart(p2, 0);
                                      r2.collapse(true);
                                      sel.removeAllRanges();
                                      sel.addRange(r2);
                                    }
                                  } catch(_) {}
                                } else if (tries >= 24) {
                                  clearInterval(timer);
                                }
                              }, 350);
                            })();
                        """.trimIndent()
                        view?.evaluateJavascript(js, null)
                    }
                }
            }
        }

        webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                tab.progress = newProgress
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (!title.isNullOrBlank()) tab.title = title
            }

            override fun onShowCustomView(view: android.view.View?, callback: CustomViewCallback?) {
                post { onCustomViewChanged(view, callback) }
            }

            override fun onHideCustomView() {
                post { onCustomViewChanged(null, null) }
            }

            override fun onPermissionRequest(request: android.webkit.PermissionRequest?) {
                request?.deny()
            }

            override fun onGeolocationPermissionsShowPrompt(
                origin: String?,
                callback: android.webkit.GeolocationPermissions.Callback?,
            ) {
                callback?.invoke(origin, false, false)
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: android.webkit.ValueCallback<Array<android.net.Uri>>?,
                fileChooserParams: FileChooserParams?,
            ): Boolean {
                if (filePathCallback == null) return false
                return onShowFileChooser(filePathCallback, fileChooserParams)
            }

            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: android.os.Message?,
            ): Boolean {
                if (!isUserGesture || resultMsg == null) return false
                val transport = resultMsg.obj as? WebView.WebViewTransport ?: return false
                val tmp = WebView(context)
                tmp.webViewClient = object : WebViewClient() {
                    private var handled = false
                    private fun route(targetUrl: String) {
                        if (handled) return
                        handled = true
                        if (targetUrl.startsWith("http://", true) || targetUrl.startsWith("https://", true)) {
                            if (AdBlocker.shouldBlockNavigation(tab.currentUrl, targetUrl, hasGesture = true)) {
                                post { onRedirectBlocked(targetUrl) }
                            } else {
                                post { onOpenNewTab(targetUrl) }
                            }
                        }
                        post { runCatching { tmp.stopLoading(); tmp.destroy() } }
                    }

                    override fun shouldOverrideUrlLoading(v: WebView?, req: WebResourceRequest?): Boolean {
                        route(req?.url?.toString().orEmpty())
                        return true
                    }

                    override fun onPageStarted(v: WebView?, url: String?, favicon: Bitmap?) {
                        if (!url.isNullOrBlank() && url != "about:blank") route(url)
                    }
                }
                transport.webView = tmp
                resultMsg.sendToTarget()
                return true
            }
        }

        setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                android.view.MotionEvent.ACTION_POINTER_DOWN -> tab.blockPullRefreshForTouch = true
                android.view.MotionEvent.ACTION_UP,
                android.view.MotionEvent.ACTION_CANCEL -> tab.blockPullRefreshForTouch = false
            }
            if (ev.pointerCount > 1) tab.blockPullRefreshForTouch = true
            false
        }

        setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            onDownloadRequest(url, userAgent.orEmpty(), contentDisposition.orEmpty(), mimeType.orEmpty())
        }

        setOnLongClickListener {
            val hit = hitTestResult
            when (hit.type) {
                WebView.HitTestResult.SRC_ANCHOR_TYPE -> {
                    val link = hit.extra?.takeIf { it.startsWith("http", ignoreCase = true) }
                    if (link != null) {
                        onLongPressTarget(com.danymaxapps.navegadorbro.ui.WebHitTarget(linkUrl = link))
                        true
                    } else false
                }
                WebView.HitTestResult.IMAGE_TYPE -> {
                    val img = hit.extra?.takeIf { it.startsWith("http", ignoreCase = true) }
                    if (img != null) {
                        onLongPressTarget(com.danymaxapps.navegadorbro.ui.WebHitTarget(imageUrl = img))
                        true
                    } else false
                }
                WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE -> {
                    val fallbackImg = hit.extra?.takeIf { it.startsWith("http", ignoreCase = true) }
                    val handler = android.os.Handler(android.os.Looper.getMainLooper()) { m ->
                        val link = m.data.getString("url")?.takeIf { it.startsWith("http", ignoreCase = true) }
                        val src = m.data.getString("src")?.takeIf { it.startsWith("http", ignoreCase = true) } ?: fallbackImg
                        if (link != null || src != null) {
                            onLongPressTarget(com.danymaxapps.navegadorbro.ui.WebHitTarget(linkUrl = link, imageUrl = src))
                        }
                        true
                    }
                    requestFocusNodeHref(android.os.Message.obtain(handler))
                    true
                }
                else -> false
            }
        }
    }
}
