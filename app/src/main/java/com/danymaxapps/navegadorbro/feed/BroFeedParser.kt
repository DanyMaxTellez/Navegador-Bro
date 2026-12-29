package com.danymaxapps.navegadorbro.feed

import android.net.Uri
import android.util.Log
import com.danymaxapps.navegadorbro.i18n.BroI18n
import com.danymaxapps.navegadorbro.i18n.BroLang
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Locale

internal object BroFeedParser {
    private const val TAG = "BroFeedParser"
    fun parseRssXml(xml: String, category: String, topicLabel: String, limit: Int): List<FeedArticle> {
        val out = ArrayList<FeedArticle>(limit)
        try {
            val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
            val parser = factory.newPullParser()
            parser.setInput(StringReader(xml))

            var inItem = false
            var tag = ""
            var title = ""
            var link = ""
            var desc = ""
            var source = ""
            var pubDate = ""
            var image = ""

            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT && out.size < limit) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        tag = parser.name.lowercase(Locale.ROOT)
                        if (tag == "item") {
                            inItem = true
                            title = ""; link = ""; desc = ""; source = ""; pubDate = ""; image = ""
                        } else if (inItem && (tag == "media:content" || tag == "media:thumbnail" || tag == "enclosure")) {
                            val u = parser.getAttributeValue(null, "url").orEmpty()
                            if (image.isEmpty() && u.startsWith("http")) image = u
                        }
                    }
                    XmlPullParser.TEXT -> {
                        if (inItem) {
                            val txt = parser.text.orEmpty()
                            when (tag) {
                                "title" -> title += txt
                                "link" -> link += txt
                                "description" -> desc += txt
                                "source" -> source += txt
                                "pubdate" -> pubDate += txt
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        val endTag = parser.name.lowercase(Locale.ROOT)
                        if (endTag == "item" && inItem) {
                            inItem = false
                            val cleanLink = link.trim()
                            var cleanTitle = decodeHtml(title).trim()
                            var cleanSource = decodeHtml(source).trim()
                            if (cleanSource.isEmpty() && cleanTitle.contains(" - ")) {
                                cleanSource = cleanTitle.substringAfterLast(" - ").trim()
                                cleanTitle = cleanTitle.substringBeforeLast(" - ").trim()
                            } else if (cleanSource.isNotEmpty() && cleanTitle.endsWith(" - $cleanSource")) {
                                cleanTitle = cleanTitle.removeSuffix(" - $cleanSource").trim()
                            }
                            if (image.isEmpty()) {
                                image = Regex("""<img[^>]+src=["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE)
                                    .find(desc)?.groupValues?.get(1).orEmpty()
                            }
                            val cleanSummary = cleanRssDescription(desc, cleanTitle, cleanSource)
                            if (cleanTitle.isNotEmpty() && cleanLink.startsWith("http")) {
                                val resolvedTopic = topicLabel.ifBlank {
                                    cleanSource.ifBlank { categoryDisplayName(category) }
                                }
                                out.add(
                                    FeedArticle(
                                        id = "${cleanLink.hashCode()}_${out.size}",
                                        title = cleanTitle,
                                        summary = cleanSummary,
                                        url = cleanLink,
                                        source = cleanSource.ifBlank { hostOf(cleanLink) },
                                        publishedAtMs = parseRssDate(pubDate),
                                        imageUrl = image,
                                        category = category,
                                        topic = resolvedTopic,
                                    ),
                                )
                            }
                        }
                        tag = ""
                    }
                }
                event = parser.next()
            }
        } catch (e: Exception) {
            Log.w(TAG, "RSS parse error: ${e.message}")
        }
        return out
    }

    /**
     * Cleans Google News RSS <description> HTML which often contains <ol>/<ul> lists of
     * related headlines or simply repeats the article title + source name.
     */
    fun cleanRssDescription(rawDesc: String, cleanTitle: String, cleanSource: String): String {
        if (rawDesc.isBlank()) return ""
        // Google News embeds related-articles lists inside <ol> or <ul>; drop them completely
        // so cards never show concatenated unrelated headlines.
        if (rawDesc.contains("<ol", ignoreCase = true) || rawDesc.contains("<ul", ignoreCase = true)) {
            return ""
        }
        val stripped = stripHtml(rawDesc)
            .replace(cleanTitle, "", ignoreCase = true)
            .replace(cleanSource, "", ignoreCase = true)
            .replace(Regex("""^\s*[-–—|·•:]+\s*"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
        // If nothing meaningful remains after removing title and source, keep summary empty for a cleaner card.
        return if (stripped.length < 24) "" else stripped.take(180)
    }

    fun localeParams(): Triple<String, String, String> {
        val loc = Locale.getDefault()
        return when (loc.language.lowercase(Locale.ROOT)) {
            "es" -> {
                val country = loc.country.uppercase(Locale.ROOT).takeIf { it.length == 2 } ?: "MX"
                Triple("es-419", country, "$country:es-419")
            }
            "fr" -> {
                val country = loc.country.uppercase(Locale.ROOT).takeIf { it.length == 2 } ?: "CA"
                Triple("fr", country, "$country:fr")
            }
            else -> {
                val country = loc.country.uppercase(Locale.ROOT).takeIf { it.length == 2 } ?: "CA"
                Triple("en-$country", country, "$country:en")
            }
        }
    }

    fun parseRssDate(raw: String): Long {
        val clean = raw.trim()
        if (clean.isEmpty()) return System.currentTimeMillis()
        val formats = listOf(
            "EEE, dd MMM yyyy HH:mm:ss Z",
            "EEE, dd MMM yyyy HH:mm:ss z",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
        )
        for (fmt in formats) {
            runCatching {
                val sdf = SimpleDateFormat(fmt, Locale.US)
                sdf.parse(clean)?.time
            }.getOrNull()?.let { return it }
        }
        return System.currentTimeMillis()
    }

    fun stripHtml(raw: String): String =
        decodeHtml(raw.replace(Regex("""<[^>]+>"""), " "))

    fun decodeHtml(s: String): String = s
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&nbsp;", " ")

    fun hostOf(url: String): String =
        runCatching { Uri.parse(url).host.orEmpty().removePrefix("www.") }.getOrDefault("")

    fun categoryDisplayName(cat: String): String = when (cat) {
        BroFeedCategories.TECH -> BroI18n.tr("Tecnología", "Technology", "Technologie")
        BroFeedCategories.WORLD -> BroI18n.tr("Mundo", "World", "Monde")
        BroFeedCategories.SPORTS -> BroI18n.tr("Deportes", "Sports", "Sports")
        BroFeedCategories.SCIENCE -> BroI18n.tr("Ciencia", "Science", "Science")
        BroFeedCategories.ENTERTAINMENT -> BroI18n.tr("Entretenimiento", "Entertainment", "Divertissement")
        else -> BroI18n.tr("Noticias", "News", "Actualités")
    }

}
