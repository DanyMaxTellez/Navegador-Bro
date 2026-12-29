package com.danymaxapps.navegadorbro.browser

import android.content.Context
import org.json.JSONTokener
import java.io.File
import java.security.MessageDigest
import java.util.Locale

internal object BroTtsTextHelper {
    fun decodeJsString(raw: String?): String {
        if (raw.isNullOrBlank() || raw == "null") return ""
        return runCatching {
            val parsed = JSONTokener(raw).nextValue()
            parsed as? String ?: ""
        }.getOrDefault("")
    }

    fun cacheDir(appCtx: Context): File = File(appCtx.cacheDir, "tts_cache").apply {
        if (!exists()) mkdirs()
    }

    fun cacheKey(url: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(url.toByteArray(Charsets.UTF_8))
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }

    fun readFromCache(appCtx: Context, url: String): String? = runCatching {
        val f = File(cacheDir(appCtx), "${cacheKey(url)}.txt")
        if (f.exists() && f.length() > 40) {
            f.setLastModified(System.currentTimeMillis())
            f.readText(Charsets.UTF_8)
        } else null
    }.getOrNull()

    fun writeToCache(appCtx: Context, url: String, text: String) {
        runCatching {
            val dir = cacheDir(appCtx)
            File(dir, "${cacheKey(url)}.txt").writeText(text, Charsets.UTF_8)
            val files = dir.listFiles()?.sortedByDescending { it.lastModified() }.orEmpty()
            if (files.size > 25) {
                files.drop(25).forEach { it.delete() }
            }
        }
    }

    fun extractParagraphsFromHtml(rawHtml: String): String {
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

    fun splitIntoChunks(text: String, maxChars: Int): List<String> {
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

    fun decodeEntities(s: String): String = s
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

    const val EXTRACT_ARTICLE_JS = """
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
