package com.danymaxapps.navegadorbro.feed

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

data class FeedArticle(
    val id: String,
    val title: String,
    val summary: String,
    val url: String,
    val source: String,
    val publishedAtMs: Long,
    val imageUrl: String = "",
    val category: String = "top",
    val topic: String = "",
    val colorArgb: Long = 0L,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("summary", summary)
        put("url", url)
        put("source", source)
        put("publishedAtMs", publishedAtMs)
        put("imageUrl", imageUrl)
        put("category", category)
        put("topic", topic)
        put("colorArgb", colorArgb)
    }

    companion object {
        fun fromJson(j: JSONObject): FeedArticle = FeedArticle(
            id = j.optString("id"),
            title = j.optString("title"),
            summary = j.optString("summary"),
            url = j.optString("url"),
            source = j.optString("source"),
            publishedAtMs = j.optLong("publishedAtMs", 0L),
            imageUrl = j.optString("imageUrl"),
            category = j.optString("category", "top"),
            topic = j.optString("topic"),
            colorArgb = j.optLong("colorArgb", 0L),
        )
    }
}

data class BroFeedState(
    val articles: List<FeedArticle> = emptyList(),
    val dailyBrief: String = "",
    val followedTopics: List<String> = emptyList(),
    val mutedTopics: List<String> = emptyList(),
    val hiddenArticleIds: Set<String> = emptySet(),
    val loading: Boolean = false,
    val briefLoading: Boolean = false,
    val briefError: String = "",
    val hasAiKey: Boolean = false,
    val lastSlotKey: String = "",
    val lastUpdatedMs: Long = 0L,
    val error: String = "",
) {
    fun toCacheJson(): JSONObject = JSONObject().apply {
        put("dailyBrief", dailyBrief)
        put("lastSlotKey", lastSlotKey)
        put("lastUpdatedMs", lastUpdatedMs)
        put("followedTopics", JSONArray(followedTopics))
        put("mutedTopics", JSONArray(mutedTopics))
        put("hiddenArticleIds", JSONArray(hiddenArticleIds.take(150)))
        val arr = JSONArray()
        articles.forEach { arr.put(it.toJson()) }
        put("articles", arr)
    }

    companion object {
        fun fromCacheJson(j: JSONObject): BroFeedState {
            val topicsArr = j.optJSONArray("followedTopics")
            val topics = buildList {
                if (topicsArr != null) {
                    for (i in 0 until topicsArr.length()) {
                        val t = topicsArr.optString(i).trim()
                        if (t.isNotEmpty()) add(t)
                    }
                }
            }
            val mutedArr = j.optJSONArray("mutedTopics")
            val muted = buildList {
                if (mutedArr != null) {
                    for (i in 0 until mutedArr.length()) {
                        val t = mutedArr.optString(i).trim()
                        if (t.isNotEmpty()) add(t)
                    }
                }
            }
            val hiddenArr = j.optJSONArray("hiddenArticleIds")
            val hidden = buildSet {
                if (hiddenArr != null) {
                    for (i in 0 until hiddenArr.length()) {
                        val id = hiddenArr.optString(i).trim()
                        if (id.isNotEmpty()) add(id)
                    }
                }
            }
            val artArr = j.optJSONArray("articles")
            val articles = buildList {
                if (artArr != null) {
                    for (i in 0 until artArr.length()) {
                        artArr.optJSONObject(i)?.let { add(FeedArticle.fromJson(it)) }
                    }
                }
            }
            return BroFeedState(
                articles = BroFeedPalette.assignColors(articles),
                dailyBrief = j.optString("dailyBrief"),
                followedTopics = topics,
                mutedTopics = muted,
                hiddenArticleIds = hidden,
                lastSlotKey = j.optString("lastSlotKey"),
                lastUpdatedMs = j.optLong("lastUpdatedMs", 0L),
            )
        }
    }
}

object BroFeedCategories {
    const val FOLLOWED = "followed"
    const val FOR_YOU = "for_you"
    const val TOP = "top"
    const val TECH = "tech"
    const val WORLD = "world"
    const val SPORTS = "sports"
    const val SCIENCE = "science"
    const val ENTERTAINMENT = "entertainment"

    val ALL = listOf(FOR_YOU, TOP, TECH, WORLD, SPORTS, SCIENCE, ENTERTAINMENT)
}

/**
 * Official Familia Bro / Launcher Bro vibrant card color palette.
 * Ensures rich contrast with crisp white text and never repeats the same color on adjacent cards.
 */
object BroFeedPalette {
    const val SCREEN_BG_TOP: Long = 0xFF00325A
    const val SCREEN_BG_MID: Long = 0xFF002442
    const val SCREEN_BG_BOTTOM: Long = 0xFF00182E

    val CARD_COLORS: LongArray = longArrayOf(
        0xFF2E9E47, // Launcher Bro Emerald Green
        0xFF3B82F6, // Vibrant Blue
        0xFFEF4444, // Coral Red
        0xFF8B5CF6, // Vivid Purple
        0xFFF97316, // Warm Orange
        0xFF0EA5E9, // Sky Cyan
        0xFFEC4899, // Magenta Pink
        0xFF10B981, // Mint Green
        0xFFD97706, // Deep Amber
        0xFF7C3AED, // Royal Violet
        0xFFF43F5E, // Rose Crimson
        0xFF0891B2, // Deep Teal
    )

    fun colorForKey(key: String, avoidColor: Long = 0L): Long {
        val baseIdx = abs(key.lowercase().hashCode()) % CARD_COLORS.size
        var candidate = CARD_COLORS[baseIdx]
        if (candidate == avoidColor) {
            candidate = CARD_COLORS[(baseIdx + 1) % CARD_COLORS.size]
        }
        return candidate
    }

    fun assignColors(articles: List<FeedArticle>): List<FeedArticle> {
        var prev = 0L
        return articles.map { article ->
            val key = article.source.ifBlank { article.topic.ifBlank { article.id } }
            val chosen = if (article.colorArgb != 0L && article.colorArgb != prev) {
                article.colorArgb
            } else {
                colorForKey(key, avoidColor = prev)
            }
            prev = chosen
            if (article.colorArgb == chosen) article else article.copy(colorArgb = chosen)
        }
    }
}
