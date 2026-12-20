package com.danymaxapps.navegadorbro.ai

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Lightweight live web & news context fetcher (adapted from Launcher Bro's BroAiWebSearchHelper)
 * used to enrich Gemini Nano on-device answers with up-to-date Google News RSS and Wikipedia ES.
 */
object BroAiWebSearch {
    private val http = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun currentDateSpanish(): String {
        val loc = com.danymaxapps.navegadorbro.i18n.BroI18n.locale()
        val pattern = when (com.danymaxapps.navegadorbro.i18n.BroI18n.currentLang()) {
            com.danymaxapps.navegadorbro.i18n.BroLang.EN -> "EEEE, MMMM d, yyyy, HH:mm"
            com.danymaxapps.navegadorbro.i18n.BroLang.FR -> "EEEE d MMMM yyyy, HH:mm"
            com.danymaxapps.navegadorbro.i18n.BroLang.ES -> "EEEE d 'de' MMMM 'de' yyyy, HH:mm"
        }
        return SimpleDateFormat(pattern, loc).format(Date())
    }

    private val FILLER_REGEX = Regex(
        """\b(dame|dime|busca|buscar|cu[aá]les?\s+son|cu[aá]l\s+es|qu[eé]\s+pas[oó]|noticias?|m[aá]s\s+importantes?|principales?|recientes?|actuales?|de\s+la\s+[uú]ltima\s+semana|de\s+esta\s+semana|esta\s+semana|[uú]ltima\s+semana|de\s+hoy|hoy|ayer|por\s+favor|sobre|acerca\s+de|en|el|la|los|las|de|del|un|una|give\s+me|tell\s+me|search|what\s+are|the\s+latest|most\s+important|news|last\s+week|this\s+week|today|about|donne|dis|cherche|quelles?\s+sont|actualit[eé]s?|nouvelles?|cette\s+semaine|derni[eè]re\s+semaine|aujourd'hui)\b""",
        RegexOption.IGNORE_CASE,
    )

    private fun extractSearchQuery(raw: String): String {
        val cleaned = FILLER_REGEX.replace(raw, " ")
            .replace(Regex("""[¿?¡!.,;:]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        return if (cleaned.length >= 2) cleaned.take(80) else raw.trim().take(80)
    }

    fun fetchContextAndSources(query: String): Pair<String, List<BroAiSource>> {
        val clean = query.trim().take(120)
        if (clean.length < 3) return "" to emptyList()
        val low = clean.lowercase()
        val topic = extractSearchQuery(clean)
        val wantsRecent = listOf("hoy", "semana", "última", "ultima", "reciente", "actual", "noticia", "ahora", "today", "week", "latest", "news", "recent", "semaine", "actualit", "nouvelle", "aujourd").any { low.contains(it) }
        val sources = ArrayList<BroAiSource>()
        val sb = StringBuilder()

        val (hl, gl, ceid, wikiLang) = when (com.danymaxapps.navegadorbro.i18n.BroI18n.currentLang()) {
            com.danymaxapps.navegadorbro.i18n.BroLang.EN -> listOf("en-US", "US", "US:en", "en")
            com.danymaxapps.navegadorbro.i18n.BroLang.FR -> listOf("fr", "FR", "FR:fr", "fr")
            com.danymaxapps.navegadorbro.i18n.BroLang.ES -> listOf("es-419", "US", "US:es-419", "es")
        }

        // 1. Google News RSS with recency filter + newest-first pubDate sort
        try {
            val rssQuery = if (wantsRecent) "$topic when:7d" else topic
            val enc = URLEncoder.encode(rssQuery, "UTF-8")
            val rssUrl = "https://news.google.com/rss/search?q=$enc&hl=$hl&gl=$gl&ceid=$ceid"
            val body = http.newCall(Request.Builder().url(rssUrl).header("User-Agent", "Mozilla/5.0").build())
                .execute().use { if (it.isSuccessful) it.body?.string().orEmpty() else "" }
            if (body.isNotBlank()) {
                val items = parseRss(body).sortedByDescending { it.pubEpochMs }.take(5)
                if (items.isNotEmpty()) {
                    sb.appendLine("Recent news results (newest first):")
                    items.forEach { item ->
                        val dateTag = if (item.dateLabel.isNotBlank()) " [${item.dateLabel}]" else ""
                        sb.appendLine("- ${item.title}$dateTag")
                        if (item.link.startsWith("http")) sources.add(BroAiSource(item.title.take(46), item.link))
                    }
                }
            }
        } catch (_: Exception) {}

        // 2. Wikipedia summary fallback (skip when user specifically asks for breaking news)
        if (!wantsRecent) {
            try {
                val enc = URLEncoder.encode(topic, "UTF-8")
                val apiUrl = "https://$wikiLang.wikipedia.org/w/api.php?action=opensearch&search=$enc&limit=2&namespace=0&format=json"
                val body = http.newCall(Request.Builder().url(apiUrl).header("User-Agent", "NavegadorBro/2.0").build())
                    .execute().use { if (it.isSuccessful) it.body?.string().orEmpty() else "" }
                if (body.startsWith("[")) {
                    val arr = org.json.JSONArray(body)
                    val titles = arr.optJSONArray(1)
                    val links = arr.optJSONArray(3)
                    if (titles != null && links != null && titles.length() > 0) {
                        val wikiTitle = titles.optString(0)
                        val wikiUrl = links.optString(0)
                        val sumUrl = "https://$wikiLang.wikipedia.org/api/rest_v1/page/summary/${URLEncoder.encode(wikiTitle.replace(' ', '_'), "UTF-8")}"
                        val sumBody = http.newCall(Request.Builder().url(sumUrl).header("User-Agent", "NavegadorBro/2.0").build())
                            .execute().use { if (it.isSuccessful) it.body?.string().orEmpty() else "" }
                        val extract = if (sumBody.startsWith("{")) JSONObject(sumBody).optString("extract").take(450) else ""
                        if (extract.isNotBlank()) {
                            sb.appendLine("Wikipedia ($wikiTitle): $extract")
                        }
                        if (wikiUrl.startsWith("http")) sources.add(BroAiSource("Wikipedia · $wikiTitle", wikiUrl))
                    }
                }
            } catch (_: Exception) {}
        }

        return sb.toString().trim() to sources.distinctBy { it.url }.take(5)
    }

    private data class RssItem(val title: String, val link: String, val pubEpochMs: Long, val dateLabel: String)

    private fun parseRssDate(raw: String): Pair<Long, String> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return 0L to ""
        return try {
            val sdf = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US)
            val d = sdf.parse(trimmed) ?: return 0L to ""
            val out = SimpleDateFormat("d MMM yyyy", Locale("es", "ES")).format(d)
            d.time to out
        } catch (_: Exception) {
            0L to ""
        }
    }

    private fun parseRss(xml: String): List<RssItem> {
        val out = ArrayList<RssItem>()
        val parser = XmlPullParserFactory.newInstance().newPullParser()
        parser.setInput(StringReader(xml))
        var inItem = false
        var title = ""
        var link = ""
        var pubDate = ""
        var tag = ""
        var ev = parser.eventType
        while (ev != XmlPullParser.END_DOCUMENT && out.size < 15) {
            when (ev) {
                XmlPullParser.START_TAG -> {
                    tag = parser.name
                    if (tag == "item") { inItem = true; title = ""; link = ""; pubDate = "" }
                }
                XmlPullParser.TEXT -> if (inItem) {
                    when (tag) {
                        "title" -> title += parser.text
                        "link" -> link += parser.text
                        "pubDate" -> pubDate += parser.text
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "item" && inItem) {
                        if (title.isNotBlank()) {
                            val (ms, label) = parseRssDate(pubDate)
                            out.add(RssItem(title.trim(), link.trim(), ms, label))
                        }
                        inItem = false
                    }
                    tag = ""
                }
            }
            ev = parser.next()
        }
        return out
    }
}
