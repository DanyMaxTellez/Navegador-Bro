package com.DanyMax.navegador.bro.ai

import android.webkit.WebView
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONTokener
import kotlin.coroutines.resume

/**
 * Extracts clean readable article/page text from the active WebView so Bro AI
 * can summarize, explain, or answer questions about the open webpage.
 */
object BroPageExtractor {
    private const val EXTRACT_JS = """(function(){
      try {
        var root = document.querySelector('article') || document.querySelector('main') || document.body;
        var text = (root && root.innerText ? root.innerText : '').replace(/\s+/g, ' ').trim();
        return text.slice(0, 6000);
      } catch(e) { return ''; }
    })();"""

    suspend fun extract(webView: WebView?, title: String, url: String): BroAiPageContext {
        if (webView == null) return BroAiPageContext(title, url, "")
        val text = suspendCancellableCoroutine<String> { cont ->
            webView.evaluateJavascript(EXTRACT_JS) { raw ->
                val decoded = try {
                    if (raw == null || raw == "null") ""
                    else JSONTokener(raw).nextValue()?.toString().orEmpty()
                } catch (_: Exception) {
                    ""
                }
                if (cont.isActive) cont.resume(decoded)
            }
        }
        return BroAiPageContext(
            title = title.ifBlank { url },
            url = url,
            content = text.trim(),
        )
    }
}
