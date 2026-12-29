package com.danymaxapps.navegadorbro.browser

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.danymaxapps.navegadorbro.i18n.BroI18n
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONTokener
import java.io.File
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/**
 * Lightweight native Android TTS reader optimized for news & web articles.
 * - Always runs TextToSpeech on the main thread (prevents silent failures from WebView JavaBridge threads).
 * - Resolves Google News JS redirects using a tiny image-free offscreen WebView when needed,
 *   extracts the real readable article body, and caches it under cacheDir/tts_cache/.
 * - Strips URLs, domains, HTML/Markdown formatting, citations, and emojis before chunking for smooth playback.
 */
object BroTtsReader {
    private const val TAG = "BroTtsReader"
    private const val MAX_CHUNK_CHARS = 850
    private const val MAX_CACHE_FILES = 40

    private val mainHandler = Handler(Looper.getMainLooper())
    private val http = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(7, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    @Volatile private var tts: TextToSpeech? = null
    @Volatile private var ttsReady = false
    @Volatile private var pendingSpeak: Pair<String, String>? = null
    @Volatile private var speechRate: Float = 1.0f

    private val _speakingId = MutableStateFlow<String?>(null)
    val speakingId: StateFlow<String?> = _speakingId.asStateFlow()

    fun currentSpeechRate(): Float = speechRate

    fun cycleSpeechRate(): Float {
        speechRate = when {
            speechRate < 1.15f -> 1.25f
            speechRate < 1.4f -> 1.5f
            else -> 1.0f
        }
        mainHandler.post {
            runCatching { tts?.setSpeechRate(speechRate) }
        }
        return speechRate
    }

    /**
     * Extracts clean readable article text directly from a live WebView (works on both
     * normal web pages and Reader Mode without needing to refetch the URL).
     */
    fun extractReadableTextFromWebView(
        webView: WebView?,
        fallbackTitle: String = "",
        onReady: (String) -> Unit,
    ) {
        if (webView == null) {
            onReady(fallbackTitle)
            return
        }
        val js = """
            (function(){
              try {
                var reader = document.getElementById('bro-reader-root');
                if (reader) {
                  var rText = (reader.innerText || '').trim();
                  if (rText.length > 40) return rText.slice(0, 12000);
                }
                var root = document.querySelector('article, [role="main"], main, .article-body, .post-content, .entry-content') || document.body;
                if (!root) return document.title || '';
                var clone = root.cloneNode(true);
                var junk = clone.querySelectorAll('script,style,noscript,nav,header,footer,aside,form,button,iframe,svg,[aria-hidden="true"]');
                for (var i = 0; i < junk.length; i++) junk[i].remove();
                var blocks = clone.querySelectorAll('h1,h2,h3,p,li,blockquote');
                var parts = [];
                for (var j = 0; j < blocks.length; j++) {
                  var t = (blocks[j].innerText || blocks[j].textContent || '').replace(/\s+/g, ' ').trim();
                  if (t.length >= 20) parts.push(t);
                  if (parts.join(' ').length > 10000) break;
                }
                var out = parts.length >= 2 ? parts.join('. ') : (clone.innerText || '').replace(/\s+/g, ' ').trim();
                var title = (document.title || '').trim();
                if (title && out.indexOf(title) !== 0) out = title + '. ' + out;
                return out.slice(0, 12000);
              } catch(e) {
                return (document.title || '');
              }
            })();
        """.trimIndent()
        mainHandler.post {
            try {
                webView.evaluateJavascript(js) { raw ->
                    val decoded = try {
                        if (raw.isNullOrBlank() || raw == "null") ""
                        else JSONTokener(raw).nextValue()?.toString().orEmpty()
                    } catch (_: Exception) {
                        raw.orEmpty().trim('"')
                    }
                    onReady(decoded.ifBlank { fallbackTitle })
                }
            } catch (_: Exception) {
                onReady(fallbackTitle)
            }
        }
    }

    fun speak(context: Context, id: String, rawText: String) {
        val clean = BroTtsTextHelper.cleanForSpeech(rawText)
        if (clean.isBlank()) {
            stop()
            return
        }
        val appCtx = context.applicationContext
        mainHandler.post {
            if (tts == null) {
                pendingSpeak = id to clean
                _speakingId.value = id
                tts = TextToSpeech(appCtx) { status ->
                    mainHandler.post {
                        ttsReady = status == TextToSpeech.SUCCESS
                        if (ttsReady) {
                            val pending = pendingSpeak
                            pendingSpeak = null
                            if (pending != null) {
                                dispatchSpeechOnMain(pending.first, pending.second)
                            }
                        } else {
                            Log.w(TAG, "TTS init failed: status=$status")
                            pendingSpeak = null
                            runCatching { tts?.shutdown() }
                            tts = null
                            _speakingId.value = null
                        }
                    }
                }
                return@post
            }
            if (!ttsReady) {
                pendingSpeak = id to clean
                _speakingId.value = id
                return@post
            }
            dispatchSpeechOnMain(id, clean)
        }
    }

    fun stop() {
        mainHandler.post {
            pendingSpeak = null
            runCatching { tts?.stop() }
            _speakingId.value = null
        }
    }

    fun stopIfId(id: String) {
        if (_speakingId.value == id) stop()
    }

    private fun dispatchSpeechOnMain(id: String, cleanText: String) {
        val engine = tts ?: return
        runCatching {
            engine.language = BroI18n.locale()
            engine.setSpeechRate(speechRate)
        }
        val chunks = BroTtsTextHelper.splitIntoChunks(cleanText, MAX_CHUNK_CHARS)
        if (chunks.isEmpty()) {
            _speakingId.value = null
            return
        }
        val finalUtteranceId = "done:$id:${System.nanoTime()}"
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                if (utteranceId == finalUtteranceId && _speakingId.value == id) {
                    _speakingId.value = null
                }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                if (_speakingId.value == id) _speakingId.value = null
            }
            override fun onError(utteranceId: String?, errorCode: Int) {
                if (_speakingId.value == id) _speakingId.value = null
            }
        })
        _speakingId.value = id
        chunks.forEachIndexed { idx, chunk ->
            val queueMode = if (idx == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            val uttId = if (idx == chunks.lastIndex) finalUtteranceId else "part:$id:$idx"
            val rc = engine.speak(chunk, queueMode, null, uttId)
            if (rc != TextToSpeech.SUCCESS) {
                _speakingId.value = null
                return
            }
        }
    }

    /**
     * Loads and caches the clean readable body of a news article for voice playback.
     * 1) Checks cacheDir/tts_cache/ first for instant playback.
     * 2) For direct publisher URLs, tries fast OkHttp HTML extraction first.
     * 3) For Google News JS redirects (or JS-rendered pages), uses a lightweight offscreen
     *    image-free WebView to follow the redirect and extract the real article body.
     */
    suspend fun fetchCleanArticleText(
        context: Context,
        url: String,
        fallbackTitle: String,
        fallbackSummary: String,
    ): String {
        val appCtx = context.applicationContext
        val fallback = BroTtsTextHelper.cleanForSpeech(
            buildString {
                append(fallbackTitle.trim())
                if (fallbackSummary.isNotBlank()) {
                    append(". ")
                    append(fallbackSummary.trim())
                }
            },
        )
        if (!url.startsWith("http", ignoreCase = true)) return fallback

        // 1. Disk cache hit -> instant
        val cached = withContext(Dispatchers.IO) { BroTtsTextHelper.readFromCache(appCtx, url) }
        if (!cached.isNullOrBlank()) return cached

        val isGoogleNewsRedirect = url.contains("news.google.com/", ignoreCase = true)

        // 2. Fast HTTP fetch for non-Google-News direct URLs
        var extracted = if (!isGoogleNewsRedirect) {
            withContext(Dispatchers.IO) { fetchViaHttp(url) }
        } else {
            ""
        }

        // 3. Offscreen WebView fallback (resolves Google News JS redirects & JS-rendered news sites)
        if (extracted.length < 180) {
            val webExtracted = extractViaOffscreenWebView(appCtx, url)
            if (webExtracted.length > extracted.length) {
                extracted = webExtracted
            }
        }

        val combined = BroTtsTextHelper.cleanForSpeech(
            if (extracted.length >= 140) {
                "${fallbackTitle.trim()}. $extracted"
            } else {
                fallback
            },
        )

        if (extracted.length >= 140 && combined.isNotBlank()) {
            withContext(Dispatchers.IO) { BroTtsTextHelper.writeToCache(appCtx, url, combined) }
        }
        return combined.ifBlank { fallback }
    }

    private fun fetchViaHttp(url: String): String = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/131.0 Mobile Safari/537.36")
            .header("Accept", "text/html,application/xhtml+xml")
            .build()
        val html = http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching ""
            val ct = resp.header("Content-Type").orEmpty().lowercase(Locale.ROOT)
            if (ct.isNotEmpty() && !ct.contains("html")) return@runCatching ""
            resp.body?.string().orEmpty().take(350_000)
        }
        if (html.isBlank()) "" else BroTtsTextHelper.extractParagraphsFromHtml(html)
    }.getOrDefault("")

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun extractViaOffscreenWebView(appCtx: Context, url: String): String {
        return withTimeoutOrNull(8_000L) {
            suspendCancellableCoroutine { cont ->
                var webView: WebView? = null
                var finished = false

                fun finishWith(result: String) {
                    if (finished) return
                    finished = true
                    mainHandler.post {
                        runCatching {
                            webView?.stopLoading()
                            webView?.destroy()
                        }
                        webView = null
                    }
                    if (cont.isActive) cont.resume(result)
                }

                cont.invokeOnCancellation {
                    mainHandler.post {
                        runCatching {
                            webView?.stopLoading()
                            webView?.destroy()
                        }
                        webView = null
                    }
                }

                mainHandler.post {
                    try {
                        val wv = WebView(appCtx)
                        webView = wv
                        wv.settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            loadsImagesAutomatically = false
                            blockNetworkImage = true
                            mediaPlaybackRequiresUserGesture = true
                            cacheMode = WebSettings.LOAD_DEFAULT
                            userAgentString = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/131.0 Mobile Safari/537.36"
                        }
                        var extractScheduled = false
                        wv.webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, loadedUrl: String?) {
                                val current = loadedUrl.orEmpty()
                                // Still on Google News redirect hop -> wait for the real publisher page
                                if (current.contains("news.google.com/", ignoreCase = true) ||
                                    current.contains("consent.google.com/", ignoreCase = true)
                                ) {
                                    return
                                }
                                if (extractScheduled || finished) return
                                extractScheduled = true
                                // Give JS-rendered news sites ~550ms to hydrate article paragraphs
                                mainHandler.postDelayed({
                                    if (finished) return@postDelayed
                                    runCatching {
                                        view?.evaluateJavascript(BroTtsTextHelper.EXTRACT_ARTICLE_JS) { raw ->
                                            val decoded = BroTtsTextHelper.decodeJsString(raw)
                                            finishWith(decoded)
                                        }
                                    }.onFailure { finishWith("") }
                                }, 550L)
                            }
                        }
                        wv.loadUrl(url)
                    } catch (e: Exception) {
                        Log.w(TAG, "Offscreen TTS WebView failed: ${e.message}")
                        finishWith("")
                    }
                }
            }
        }.orEmpty()
    }

    fun cleanForSpeech(raw: String): String = BroTtsTextHelper.cleanForSpeech(raw)
}
