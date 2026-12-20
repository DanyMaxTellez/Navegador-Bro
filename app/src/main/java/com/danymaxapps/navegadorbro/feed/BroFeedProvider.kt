package com.danymaxapps.navegadorbro.feed

import android.content.ContentProvider
import android.content.ContentValues
import android.content.UriMatcher
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import org.json.JSONObject
import java.io.File

/**
 * Read-only ContentProvider exposing Navegador Bro's cached RSS news feed & daily AI brief
 * to Launcher Bro (Familia Bro ecosystem):
 *   - content://com.danymaxapps.navegadorbro.feed/articles
 *   - content://com.danymaxapps.navegadorbro.feed/brief
 */
class BroFeedProvider : ContentProvider() {
    private val matcher = UriMatcher(UriMatcher.NO_MATCH)

    override fun onCreate(): Boolean {
        val ctx = context ?: return false
        val auth = "${ctx.packageName}.feed"
        matcher.addURI(auth, "articles", CODE_ARTICLES)
        matcher.addURI(auth, "brief", CODE_BRIEF)
        return true
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? {
        val ctx = context ?: return null
        val file = File(ctx.filesDir, BroFeedRepository.CACHE_FILE_NAME)
        val state = try {
            if (file.exists()) BroFeedState.fromCacheJson(JSONObject(file.readText())) else BroFeedState()
        } catch (_: Exception) {
            BroFeedState()
        }
        return when (matcher.match(uri)) {
            CODE_ARTICLES -> {
                val cols = arrayOf("id", "title", "summary", "url", "source", "published_at", "image_url", "category", "topic", "color_argb")
                val mutedLower = state.mutedTopics.map { it.lowercase() }
                val visible = state.articles.filterNot { a ->
                    a.id in state.hiddenArticleIds || mutedLower.any { m ->
                        m.isNotEmpty() && (a.source.lowercase().contains(m) || a.topic.lowercase() == m)
                    }
                }
                MatrixCursor(cols, visible.size).apply {
                    visible.forEach { a ->
                        addRow(arrayOf<Any?>(a.id, a.title, a.summary, a.url, a.source, a.publishedAtMs, a.imageUrl, a.category, a.topic, a.colorArgb))
                    }
                }
            }
            CODE_BRIEF -> {
                val cols = arrayOf("daily_brief", "last_updated", "followed_topics")
                MatrixCursor(cols, 1).apply {
                    addRow(arrayOf<Any?>(state.dailyBrief, state.lastUpdatedMs, state.followedTopics.joinToString(",")))
                }
            }
            else -> null
        }
    }

    override fun getType(uri: Uri): String? = when (matcher.match(uri)) {
        CODE_ARTICLES -> "vnd.android.cursor.dir/vnd.bro.feed.article"
        CODE_BRIEF -> "vnd.android.cursor.item/vnd.bro.feed.brief"
        else -> null
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0

    companion object {
        private const val CODE_ARTICLES = 1
        private const val CODE_BRIEF = 2
    }
}
