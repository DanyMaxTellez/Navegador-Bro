package com.danymaxapps.navegadorbro.browser

import android.webkit.WebView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.coroutineContext
import kotlin.coroutines.resume

/**
 * Fast, parallel in-page DOM translator:
 * - Collects only VISIBLE text nodes (up to 800, skipping hidden menus and <code>/<pre>).
 * - Translates via HTTP POST (avoiding GET URL length limits / HTTP 414) with 4 parallel workers.
 * - Patches the DOM progressively batch-by-batch so the whole page translates cleanly in place.
 */
object PageTranslator {
    private val tokenGen = AtomicLong(0L)
    private val http = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .build()

    private fun buildCollectJs(token: Long): String = """
        (function(){
          try {
            var skip = {SCRIPT:1,STYLE:1,NOSCRIPT:1,CODE:1,PRE:1,TEXTAREA:1,INPUT:1,SVG:1,IFRAME:1};
            var nodes = [], texts = [];
            var walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT, null);
            var n;
            while ((n = walker.nextNode()) && nodes.length < 800) {
              var p = n.parentElement;
              if (!p || skip[p.tagName]) continue;
              if (p.closest && p.closest('code,pre,script,style,svg')) continue;
              if (p.getClientRects && p.getClientRects().length === 0) continue;
              var t = (n.nodeValue || '').replace(/\s+/g, ' ').trim();
              if (t.length < 2 || /^[\d\s\W]+$/.test(t)) continue;
              nodes.push(n);
              texts.push(t.slice(0, 700));
            }
            window.__broTrToken = $token;
            window.__broTrNodes = nodes;
            return JSON.stringify(texts);
          } catch(e) { return '[]'; }
        })();
    """

    suspend fun translatePage(webView: WebView, targetLang: String = com.danymaxapps.navegadorbro.i18n.BroI18n.currentLang().code): Int {
        val startUrl = withContext(Dispatchers.Main) { if (webView.isAttachedToWindow) webView.url.orEmpty() else "" }
        if (startUrl.isBlank()) return 0
        val token = tokenGen.incrementAndGet()
        val raw = evalJs(webView, buildCollectJs(token)) ?: return 0
        val texts = parseJsStringArray(raw)
        if (texts.isEmpty()) return 0

        val batches = buildBatches(texts)
        val semaphore = Semaphore(4)
        val translatedCount = AtomicInteger(0)

        coroutineScope {
            batches.map { batchIndices ->
                async(Dispatchers.IO) {
                    semaphore.withPermit {
                        coroutineContext.ensureActive()
                        val origList = batchIndices.map { texts[it] }
                        val trList = translateBatch(origList, targetLang) ?: return@withPermit
                        val patch = JSONObject()
                        batchIndices.forEachIndexed { j, nodeIdx ->
                            val tr = trList.getOrNull(j)?.trim().orEmpty()
                            if (tr.isNotEmpty() && tr != origList[j]) {
                                patch.put(nodeIdx.toString(), tr)
                                translatedCount.incrementAndGet()
                            }
                        }
                        if (patch.length() > 0) {
                            val applyJs = """
                                (function(map){
                                  if (window.__broTrToken !== $token) return;
                                  var nodes = window.__broTrNodes || [];
                                  for (var k in map) {
                                    var i = parseInt(k, 10);
                                    if (nodes[i]) nodes[i].nodeValue = map[k];
                                  }
                                })($patch);
                            """.trimIndent()
                            withContext(Dispatchers.Main) {
                                if (webView.isAttachedToWindow && webView.url.orEmpty() == startUrl) {
                                    webView.evaluateJavascript(applyJs, null)
                                }
                            }
                        }
                    }
                }
            }.awaitAll()
        }
        return translatedCount.get()
    }

    private fun buildBatches(texts: List<String>): List<List<Int>> {
        val out = mutableListOf<List<Int>>()
        var cur = mutableListOf<Int>()
        var chars = 0
        for (i in texts.indices) {
            val len = texts[i].length + 1
            if (cur.isNotEmpty() && (cur.size >= 20 || chars + len > 1400)) {
                out.add(cur)
                cur = mutableListOf()
                chars = 0
            }
            cur.add(i)
            chars += len
        }
        if (cur.isNotEmpty()) out.add(cur)
        return out
    }

    private suspend fun translateBatch(lines: List<String>, targetLang: String): List<String>? {
        val joined = lines.joinToString("\n")
        val tr = requestTranslationPost(joined, targetLang) ?: return null
        val split = tr.split("\n")
        if (split.size == lines.size) return split
        // Fallback if Google merged/split a line
        return lines.map { single ->
            coroutineContext.ensureActive()
            requestTranslationPost(single, targetLang) ?: single
        }
    }

    private fun requestTranslationPost(text: String, targetLang: String): String? = try {
        val form = FormBody.Builder()
            .add("q", text)
            .build()
        val req = Request.Builder()
            .url("https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=$targetLang&dt=t")
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36")
            .post(form)
            .build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val body = resp.body?.string().orEmpty()
            val arr = JSONArray(body).optJSONArray(0) ?: return null
            val sb = StringBuilder()
            for (i in 0 until arr.length()) {
                sb.append(arr.optJSONArray(i)?.optString(0).orEmpty())
            }
            sb.toString()
        }
    } catch (_: Exception) {
        null
    }

    private suspend fun evalJs(webView: WebView, script: String): String? =
        withTimeoutOrNull(3000L) {
            withContext(Dispatchers.Main) {
                if (!webView.isAttachedToWindow) return@withContext null
                suspendCancellableCoroutine { cont ->
                    webView.evaluateJavascript(script) { res ->
                        if (cont.isActive) cont.resume(res)
                    }
                }
            }
        }

    private fun parseJsStringArray(raw: String): List<String> = try {
        val unquoted = if (raw.startsWith("\"") && raw.endsWith("\"")) {
            JSONTokener(raw).nextValue() as? String ?: "[]"
        } else raw
        val arr = JSONArray(unquoted)
        List(arr.length()) { i -> arr.optString(i) }
    } catch (_: Exception) {
        emptyList()
    }
}
