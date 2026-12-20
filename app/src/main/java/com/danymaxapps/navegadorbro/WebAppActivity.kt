package com.danymaxapps.navegadorbro

import android.annotation.SuppressLint
import android.app.PictureInPictureParams
import android.graphics.Color
import android.os.Bundle
import android.util.Rational
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.danymaxapps.navegadorbro.browser.AdBlocker
import com.danymaxapps.navegadorbro.browser.CosmeticAndScriptlets
import com.danymaxapps.navegadorbro.browser.HttpsOnlyGuard
import com.danymaxapps.navegadorbro.browser.TrackingCleaner
import com.danymaxapps.navegadorbro.data.ShieldRepository
import java.io.ByteArrayInputStream

/**
 * Standalone fullscreen Web App window launched from pinned home-screen shortcuts.
 * Runs with zero browser toolbars while keeping Shield AdBlock, scriptlets, and PiP.
 */
class WebAppActivity : ComponentActivity() {
    private var webView: WebView? = null
    private var customView: View? = null
    private var customCallback: WebChromeClient.CustomViewCallback? = null
    private lateinit var rootContainer: FrameLayout
    @Volatile private var currentPageUrl: String = ""
    @Volatile private var awaitingInitialLoad: Boolean = true

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(Color.BLACK),
        )
        ShieldRepository(this)
        val rawUrl = intent?.dataString.orEmpty().trim()
        val scheme = try { android.net.Uri.parse(rawUrl).scheme?.lowercase().orEmpty() } catch (_: Exception) { "" }
        if (rawUrl.isBlank() || (scheme != "http" && scheme != "https")) {
            finish()
            return
        }
        val startUrl = HttpsOnlyGuard.upgradeIfNeeded(TrackingCleaner.cleanUrl(rawUrl))
        currentPageUrl = startUrl

        rootContainer = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#0A0F1C"))
        }
        val wv = WebView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                useWideViewPort = true
                loadWithOverviewMode = true
                builtInZoomControls = true
                displayZoomControls = false
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                mediaPlaybackRequiresUserGesture = false
                allowFileAccess = false
                allowContentAccess = false
                javaScriptCanOpenWindowsAutomatically = false
                setSupportMultipleWindows(false)
                safeBrowsingEnabled = true
            }
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val u = request?.url?.toString().orEmpty()
                    val reqScheme = request?.url?.scheme?.lowercase().orEmpty()
                    if (reqScheme != "http" && reqScheme != "https") return true
                    val isMainFrame = request?.isForMainFrame != false
                    if (isMainFrame) {
                        val upgraded = HttpsOnlyGuard.upgradeIfNeeded(u)
                        if (upgraded != u) {
                            view?.loadUrl(upgraded)
                            return true
                        }
                    }
                    return isMainFrame &&
                        AdBlocker.shouldBlockNavigation(
                            currentPageUrl,
                            u,
                            request?.hasGesture() == true,
                            isInitialLoad = awaitingInitialLoad,
                        )
                }

                override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                    val reqUrl = request?.url?.toString()
                    if (!reqUrl.isNullOrBlank() && !request.isForMainFrame && AdBlocker.isBlocked(reqUrl, currentPageUrl)) {
                        return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                    }
                    return null
                }

                override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                    if (!url.isNullOrBlank()) currentPageUrl = url
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    if (!url.isNullOrBlank()) {
                        currentPageUrl = url
                        if (url != "about:blank") awaitingInitialLoad = false
                    }
                    CosmeticAndScriptlets.applyIfAllowed(view, currentPageUrl)
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                    if (view == null) return
                    customView?.let { rootContainer.removeView(it) }
                    customView = view
                    customCallback = callback
                    rootContainer.addView(view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                }

                override fun onHideCustomView() {
                    customView?.let { rootContainer.removeView(it) }
                    customView = null
                    val cb = customCallback
                    customCallback = null
                    cb?.onCustomViewHidden()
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
            }
            loadUrl(startUrl)
        }
        webView = wv
        rootContainer.addView(wv)
        ViewCompat.setOnApplyWindowInsetsListener(rootContainer) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            val lp = wv.layoutParams as FrameLayout.LayoutParams
            lp.setMargins(bars.left, bars.top, bars.right, bars.bottom)
            wv.layoutParams = lp
            insets
        }
        setContentView(rootContainer)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    customView != null -> {
                        val cb = customCallback
                        customCallback = null
                        cb?.onCustomViewHidden()
                    }
                    webView?.canGoBack() == true -> webView?.goBack()
                    else -> finish()
                }
            }
        })
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (customView != null) {
            runCatching {
                enterPictureInPictureMode(
                    PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build(),
                )
            }
        }
    }

    override fun onDestroy() {
        webView?.let { wv ->
            wv.stopLoading()
            wv.loadUrl("about:blank")
            (wv.parent as? ViewGroup)?.removeView(wv)
            wv.destroy()
        }
        webView = null
        super.onDestroy()
    }

    companion object {
        const val EXTRA_TITLE = "webapp_title"
    }
}
