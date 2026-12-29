package com.danymaxapps.navegadorbro.data

import android.net.Uri
import org.json.JSONObject

data class BroBookmark(
    val id: String,
    val title: String,
    val url: String,
    val category: String,
    val pinned: Boolean = false,
    val colorArgb: Long = 0xFF1D4ED8,
    val homeSlot: Int = -1,
) {
    val host: String
        get() = try {
            Uri.parse(url).host.orEmpty()
        } catch (_: Exception) {
            ""
        }

    val faviconUrl: String
        get() = if (host.isEmpty()) "" else "https://www.google.com/s2/favicons?sz=128&domain=$host"

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("url", url)
        put("category", category)
        put("pinned", pinned)
        put("color", colorArgb)
        put("homeSlot", homeSlot)
    }

    companion object {
        const val BRO_AI_URL = "bro://ai"

        fun fromJson(j: JSONObject): BroBookmark = BroBookmark(
            id = j.optString("id"),
            title = j.optString("title"),
            url = j.optString("url"),
            category = j.optString("category", "Herramientas"),
            pinned = j.optBoolean("pinned", false),
            colorArgb = j.optLong("color", 0xFF1D4ED8),
            homeSlot = j.optInt("homeSlot", -1),
        )
    }
}

val kBroCategories = listOf(
    "Todos", "IA", "Dev", "Video", "Redes", "Compras", "Noticias", "Herramientas"
)

/** 20 popular default bookmarks (first 5 pinned to the dock, with Bro AI centered in slot #3). */
val kDefaultBroBookmarks = listOf(
    // 5 pinned dock shortcuts
    BroBookmark("gh", "GitHub", "https://github.com", "Dev", true, 0xFF1E293B),
    BroBookmark("yt", "YouTube", "https://m.youtube.com", "Video", true, 0xFFDC2626),
    BroBookmark("bro_ai", "Bro AI", BroBookmark.BRO_AI_URL, "IA", true, 0xFF818CF8),
    BroBookmark("ais", "AI Studio", "https://aistudio.google.com", "IA", true, 0xFF4F46E5),
    BroBookmark("ddg", "DuckDuckGo", "https://duckduckgo.com", "Herramientas", true, 0xFFEA580C),
    // IA
    BroBookmark("vt", "VirusTotal", "https://www.virustotal.com", "Herramientas", false, 0xFF2563EB),
    BroBookmark("gem", "Gemini", "https://gemini.google.com", "IA", false, 0xFF2563EB),
    BroBookmark("gpt", "ChatGPT", "https://chatgpt.com", "IA", false, 0xFF0F766E),
    // Dev
    BroBookmark("so", "Stack Overflow", "https://stackoverflow.com", "Dev", false, 0xFFD97706),
    BroBookmark("gl", "GitLab", "https://gitlab.com", "Dev", false, 0xFFEA580C),
    // Video & Música
    BroBookmark("tw", "Twitch", "https://m.twitch.tv", "Video", false, 0xFF7C3AED),
    BroBookmark("sp", "Spotify", "https://open.spotify.com", "Video", false, 0xFF16A34A),
    // Redes
    BroBookmark("fb", "Facebook", "https://m.facebook.com", "Redes", false, 0xFF1D4ED8),
    BroBookmark("ig", "Instagram", "https://www.instagram.com", "Redes", false, 0xFFDB2777),
    BroBookmark("x", "X", "https://x.com", "Redes", false, 0xFF0F172A),
    // Compras
    BroBookmark("az", "Amazon", "https://www.amazon.com", "Compras", false, 0xFFF59E0B),
    BroBookmark("ml", "MercadoLibre", "https://www.mercadolibre.com", "Compras", false, 0xFFEAB308),
    // Noticias & Referencia
    BroBookmark("wk", "Wikipedia", "https://es.wikipedia.org", "Noticias", false, 0xFF475569),
    BroBookmark("gn", "Google News", "https://news.google.com", "Noticias", false, 0xFF0284C7),
    // Herramientas
    BroBookmark("gd", "Google Drive", "https://drive.google.com", "Herramientas", false, 0xFF15803D),
    BroBookmark("tr", "Traductor", "https://translate.google.com", "Herramientas", false, 0xFF2563EB),
)
