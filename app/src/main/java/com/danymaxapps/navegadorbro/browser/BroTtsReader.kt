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

    private val _speakingId = MutableStateFlow<String?>(null)
    val speakingId: StateFlow<String?> = _speakingId.asStateFlow()

    fun speak(context: Context, id: String, rawText: String) {
        val clean = cleanForSpeech(rawText)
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
        }
        val chunks = splitIntoChunks(cleanText, MAX_CHUNK_CHARS)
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
        val fallback = cleanForSpeech(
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
        val cached = withContext(Dispatchers.IO) { readFromCache(appCtx, url) }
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

        val combined = cleanForSpeech(
            if (extracted.length >= 140) {
                "${fallbackTitle.trim()}. $extracted"
            } else {
                fallback
            },
        )

        if (extracted.length >= 140 && combined.isNotBlank()) {
            withContext(Dispatchers.IO) { writeToCache(appCtx, url, combined) }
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
        if (html.isBlank()) "" else extractParagraphsFromHtml(html)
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
                                        view?.evaluateJavascript(EXTRACT_ARTICLE_JS) { raw ->
                                            val decoded = decodeJsString(raw)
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

    private fun decodeJsString(raw: String?): String {
        if (raw.isNullOrBlank() || raw == "null") return ""
        return runCatching {
            val parsed = JSONTokener(raw).nextValue()
            parsed as? String ?: ""
        }.getOrDefault("")
    }

    private fun cacheDir(appCtx: Context): File = File(appCtx.cacheDir, "tts_cache").apply {
        if (!exists()) mkdirs()
    }

    private fun cacheKey(url: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(url.toByteArray(Charsets.UTF_8))
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }

    private fun readFromCache(appCtx: Context, url: String): String? = runCatching {
        val f = File(cacheDir(appCtx), "${cacheKey(url)}.txt")
        if (f.exists() && f.length() > 40) {
            f.setLastModified(System.currentTimeMillis())
            f.readText(Charsets.UTF_8)
        } else null
    }.getOrNull()

    private fun writeToCache(appCtx: Context, url: String, text: String) {
        runCatching {
            val dir = cacheDir(appCtx)
            File(dir, "${cacheKey(url)}.txt").writeText(text, Charsets.UTF_8)
            val files = dir.listFiles()?.sortedByDescending { it.lastModified() }.orEmpty()
            if (files.size > MAX_CACHE_FILES) {
                files.drop(MAX_CACHE_FILES).forEach { it.delete() }
            }
        }
    }

    private fun extractParagraphsFromHtml(rawHtml: String): String {
        val stripped = rawHtml
            .replace(Regex("""(?is)<(script|style|noscript|svg|nav|aside|footer|header|form)[^>]*>.*?</\1>"""), " ")
        val pRegex = Regex("""(?is)<p[^>]*>(.*?)</p>""")
        val paragraphs = ArrayList<String>(16)
        var totalChars = 0
        for (m in pRegex.findAll(stripped)) {
            val txt = decodeEntities(m.groupValues[1].replace(Regex("""<[^>]+>"""), " "))
                .replace(Regex("""\s+"""), " ")
                .trim()
            if (txt.length < 45) continue
            val low = txt.lowercase(Locale.ROOT)
            if (low.contains("cookie") || low.contains("suscríbete") || low.contains("subscribe") ||
                low.contains("política de privacidad") || low.contains("privacy policy") ||
                low.contains("todos los derechos reservados") || low.contains("all rights reserved")
            ) continue
            paragraphs.add(txt)
            totalChars += txt.length
            if (totalChars >= 3600 || paragraphs.size >= 14) break
        }
        return paragraphs.joinToString("\n")
    }

    /**
     * Optimizes any raw article/web text for natural voice reading:
     * removes URLs, domains, HTML tags, Markdown syntax, bracketed citations, and weird symbols.
     */
    fun cleanForSpeech(raw: String): String {
        if (raw.isBlank()) return ""
        var s = decodeEntities(raw)
        s = s.replace(Regex("""\[([^\]]+)]\((https?://[^)]+)\)"""), "$1")
        s = s.replace(Regex("""https?://\S+""", RegexOption.IGNORE_CASE), " ")
        s = s.replace(Regex("""\bwww\.\S+""", RegexOption.IGNORE_CASE), " ")
        s = s.replace(Regex("""\b[\w.+-]+@[\w-]+\.[\w.-]+\b"""), " ")
        s = s.replace(Regex("""<[^>]+>"""), " ")
        s = s.replace(Regex("""\[\d{1,3}]"""), "")
        s = s.replace(Regex("""[*_`#~^]+"""), " ")
        s = s.replace(Regex("""[|•·▪▫►▶◄◀★☆✓✔✕✖×—–]{1,}"""), ", ")
        s = s.replace(Regex("""-{2,}|={2,}|_{2,}"""), " ")
        s = s.replace(Regex("""[\uD83C-\uDBFF\uDC00-\uDFFF]+"""), " ")
        s = s.replace(Regex("""[ \t]+"""), " ")
        s = s.replace(Regex("""\s*,\s*,\s*"""), ", ")
        s = s.replace(Regex("""\n{2,}"""), "\n")
        return s.trim()
    }

    private fun splitIntoChunks(text: String, maxChars: Int): List<String> {
        val out = ArrayList<String>()
        val paragraphs = text.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
        val current = StringBuilder()
        for (p in paragraphs) {
            if (p.length > maxChars) {
                if (current.isNotEmpty()) {
                    out.add(current.toString().trim())
                    current.clear()
                }
                val sentences = p.split(Regex("""(?<=[.!?])\s+"""))
                val sentBuf = StringBuilder()
                for (sent in sentences) {
                    if (sentBuf.length + sent.length + 1 > maxChars && sentBuf.isNotEmpty()) {
                        out.add(sentBuf.toString().trim())
                        sentBuf.clear()
                    }
                    if (sent.length > maxChars) {
                        out.add(sent.take(maxChars))
                    } else {
                        if (sentBuf.isNotEmpty()) sentBuf.append(' ')
                        sentBuf.append(sent)
                    }
                }
                if (sentBuf.isNotEmpty()) out.add(sentBuf.toString().trim())
            } else {
                if (current.length + p.length + 2 > maxChars && current.isNotEmpty()) {
                    out.add(current.toString().trim())
                    current.clear()
                }
                if (current.isNotEmpty()) current.append(". ")
                current.append(p)
            }
        }
        if (current.isNotEmpty()) out.add(current.toString().trim())
        return out
    }

    private fun decodeEntities(s: String): String = s
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&nbsp;", " ")
        .replace("&#8217;", "'")
        .replace("&#8220;", "\"")
        .replace("&#8221;", "\"")

    private const val EXTRACT_ARTICLE_JS = """
        (function(){
          try {
            function cleanText(node) {
              return ((node && (node.textContent || node.innerText)) || '').replace(/\s+/g, ' ').trim();
            }
            var candidates = Array.prototype.slice.call(document.querySelectorAll('article, main, [role="main"], section, div'));
            var best = null, bestScore = 0;
            for (var i = 0; i < candidates.length; i++) {
              var el = candidates[i];
              if (!el || el === document.body || el === document.documentElement) continue;
              var ps = el.querySelectorAll('p');
              if (ps.length < 2) continue;
              var len = 0;
              for (var j = 0; j < ps.length; j++) {
                var t = cleanText(ps[j]);
                if (t.length >= 30) len += t.length;
              }
              var tagBonus = (el.tagName === 'ARTICLE' || el.tagName === 'MAIN') ? 1.25 : 1.0;
              var depthPenalty = el.querySelectorAll('article, nav, aside').length > 2 ? 0.55 : 1.0;
              var score = len * tagBonus * depthPenalty;
              if (score > bestScore) { bestScore = score; best = el; }
            }
            var root = best || document.querySelector('article') || document.querySelector('main') || document.body;
            var clone = root.cloneNode(true);
            clone.querySelectorAll('script,style,noscript,svg,nav,aside,footer,header,iframe,form,button,input,select,ins,.ads,.ad,[class*="banner"],[class*="popup"],[class*="cookie"],[id*="cookie"],[class*="share"],[class*="related"],[class*="newsletter"]').forEach(function(e){ e.remove(); });
            var parts = [];
            var seen = {};
            var total = 0;
            clone.querySelectorAll('h2,h3,p,blockquote,li').forEach(function(n){
              if (total > 3800) return;
              var txt = cleanText(n);
              if (!txt || txt.length < 30) return;
              var low = txt.toLowerCase();
              if (low.indexOf('cookie') >= 0 || low.indexOf('suscríbete') >= 0 || low.indexOf('subscribe') >= 0 || low.indexOf('privacidad') >= 0 || low.indexOf('privacy policy') >= 0) return;
              var key = txt.slice(0, 70);
              if (seen[key]) return;
              seen[key] = true;
              parts.push(txt);
              total += txt.length;
            });
            return parts.join('\n');
          } catch(e) { return ''; }
        })();
    """
}
