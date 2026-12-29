package com.danymaxapps.navegadorbro.feed

import android.content.Context
import android.net.Uri
import android.util.Log
import com.danymaxapps.navegadorbro.ai.BroAiConfig
import com.danymaxapps.navegadorbro.ai.BroAiMemory
import com.danymaxapps.navegadorbro.ai.BroGeminiCloudEngine
import com.danymaxapps.navegadorbro.i18n.BroI18n
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.io.StringReader
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Lightweight RSS + Bro AI daily news feed repository.
 * Refreshes automatically at most twice a day (morning / afternoon slots), caches to
 * filesDir/bro_feed_cache.json (also shared with Launcher Bro via BroFeedProvider),
 * and syncs followed & muted topics directly with BroAiMemory.
 */
class BroFeedRepository(context: Context) {
    private val appContext = context.applicationContext
    private val cacheFile = File(appContext.filesDir, CACHE_FILE_NAME)
    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val _state = MutableStateFlow(
        loadCache().copy(hasAiKey = hasConfiguredApiKey()),
    )
    val state: StateFlow<BroFeedState> = _state.asStateFlow()

    private fun hasConfiguredApiKey(): Boolean =
        runCatching { BroAiConfig(appContext).apiKey.isNotBlank() }.getOrDefault(false)

    fun refreshAiKeyStatus() {
        val hasKey = hasConfiguredApiKey()
        if (_state.value.hasAiKey != hasKey) {
            _state.update { it.copy(hasAiKey = hasKey) }
        }
    }

    fun currentSlotKey(): String {
        val cal = Calendar.getInstance()
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        val slot = if (cal.get(Calendar.HOUR_OF_DAY) < 14) "AM" else "PM"
        return String.format(Locale.US, "%04d-%02d-%02d-%s", y, m, d, slot)
    }

    suspend fun refreshIfNeeded(force: Boolean = false) {
        refreshAiKeyStatus()
        val cur = _state.value
        val slot = currentSlotKey()
        if (!force && cur.articles.isNotEmpty() && cur.lastSlotKey == slot) {
            // Even when RSS is fresh, generate daily brief if missing and API key is configured.
            if (cur.hasAiKey && cur.dailyBrief.isBlank() && !cur.briefLoading) {
                generateDailyBrief(force = false)
            }
            return
        }
        if (cur.loading) return

        _state.update { it.copy(loading = true, error = "") }
        val loadedArticles: List<FeedArticle> = withContext(Dispatchers.IO) {
            try {
                val (hl, gl, ceid) = BroFeedParser.localeParams()
                val baseFeeds = listOf(
                    BroFeedCategories.TOP to "https://news.google.com/rss?hl=$hl&gl=$gl&ceid=$ceid",
                    BroFeedCategories.TECH to "https://news.google.com/rss/headlines/section/topic/TECHNOLOGY?hl=$hl&gl=$gl&ceid=$ceid",
                    BroFeedCategories.WORLD to "https://news.google.com/rss/headlines/section/topic/WORLD?hl=$hl&gl=$gl&ceid=$ceid",
                    BroFeedCategories.SPORTS to "https://news.google.com/rss/headlines/section/topic/SPORTS?hl=$hl&gl=$gl&ceid=$ceid",
                    BroFeedCategories.SCIENCE to "https://news.google.com/rss/headlines/section/topic/SCIENCE?hl=$hl&gl=$gl&ceid=$ceid",
                    BroFeedCategories.ENTERTAINMENT to "https://news.google.com/rss/headlines/section/topic/ENTERTAINMENT?hl=$hl&gl=$gl&ceid=$ceid",
                )
                val followed = _state.value.followedTopics.take(10)
                val topicFeeds = followed.map { topic ->
                    val q = URLEncoder.encode(topic, "UTF-8")
                    BroFeedCategories.FOLLOWED to ("https://news.google.com/rss/search?q=$q&hl=$hl&gl=$gl&ceid=$ceid" to topic)
                }

                val fetched = coroutineScope {
                    val baseDeferred = baseFeeds.map { (cat, url) ->
                        async(Dispatchers.IO) { fetchRss(url, category = cat, topicLabel = "", limit = 10) }
                    }
                    val topicDeferred = topicFeeds.map { (cat, pair) ->
                        async(Dispatchers.IO) { fetchRss(pair.first, category = cat, topicLabel = pair.second, limit = 8) }
                    }
                    (topicDeferred.awaitAll().flatten() + baseDeferred.awaitAll().flatten())
                }

                val hiddenIds = _state.value.hiddenArticleIds
                val mutedLower = _state.value.mutedTopics.map { it.lowercase(Locale.ROOT) }
                val deduped = LinkedHashMap<String, FeedArticle>()
                for (a in fetched) {
                    if (a.id in hiddenIds) continue
                    if (isArticleMuted(a, mutedLower)) continue
                    val key = a.title.lowercase(Locale.ROOT).take(60)
                    if (key !in deduped) deduped[key] = a
                }
                val sorted = deduped.values.sortedByDescending { it.publishedAtMs }.take(80)
                BroFeedPalette.assignColors(sorted)
            } catch (e: Exception) {
                Log.w(TAG, "Feed refresh failed: ${e.message}")
                emptyList()
            }
        }

        if (loadedArticles.isNotEmpty()) {
            val prevSlot = _state.value.lastSlotKey
            val next = _state.value.copy(
                articles = loadedArticles,
                loading = false,
                lastSlotKey = slot,
                lastUpdatedMs = System.currentTimeMillis(),
                error = "",
                hasAiKey = hasConfiguredApiKey(),
            )
            _state.value = next
            withContext(Dispatchers.IO) { saveCache(next) }

            // Generate daily brief asynchronously without blocking the RSS list display.
            val shouldUpdateBrief = force || prevSlot != slot || next.dailyBrief.isBlank()
            if (next.hasAiKey && shouldUpdateBrief) {
                generateDailyBrief(force = force)
            }
        } else {
            _state.update {
                it.copy(
                    loading = false,
                    error = BroI18n.tr(
                        "No se pudieron cargar noticias. Revisa tu conexión.",
                        "Could not load news. Check your connection.",
                        "Impossible de charger les actualités.",
                    ),
                )
            }
        }
    }

    /**
     * Generates or regenerates the Bro AI daily summary from top articles without blocking RSS loading.
     */
    suspend fun generateDailyBrief(force: Boolean = false) {
        refreshAiKeyStatus()
        val cur = _state.value
        if (!cur.hasAiKey) return
        if (cur.briefLoading) return
        if (!force && cur.dailyBrief.isNotBlank()) return
        val topArticles = cur.articles.take(8)
        if (topArticles.size < 3) return

        _state.update { it.copy(briefLoading = true, briefError = "") }
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val cfg = BroAiConfig(appContext)
                val apiKey = cfg.apiKey
                if (apiKey.isBlank()) throw IllegalStateException("No API key")
                val headlines = topArticles.mapIndexed { idx, a ->
                    "${idx + 1}. ${a.title} (${a.source})"
                }.joinToString("\n")
                val prompt = BroI18n.tr(
                    "Resume en 5 puntos informativos las noticias más importantes de hoy. En cada punto pon el tema en **negrita** y 1-2 frases claras con contexto útil (usa viñetas •):\n$headlines",
                    "Summarize today's top news in 5 informative bullet points. Put each topic in **bold** followed by 1-2 clear sentences of useful context (use • bullets):\n$headlines",
                    "Résume les 5 actualités majeures du jour en 5 puces informatives (•) avec le sujet en **gras** et 1-2 phrases de contexte :\n$headlines",
                )
                val res = BroGeminiCloudEngine.generateStream(
                    apiKey = apiKey,
                    preferredModel = cfg.cachedModel,
                    systemInstruction = "Eres el editor de Bro Feed. Responde directamente con 5 viñetas informativas, claras y bien redactadas, sin saludo ni despedida.",
                    history = emptyList(),
                    userPrompt = prompt,
                    useWebSearch = false,
                    onModelSelected = { cfg.cachedModel = it },
                    onChunk = {},
                )
                res.text.trim().take(2400)
            }
        }

        result.onSuccess { text ->
            if (text.length >= 15) {
                val next = _state.value.copy(
                    dailyBrief = text,
                    briefLoading = false,
                    briefError = "",
                )
                _state.value = next
                withContext(Dispatchers.IO) { saveCache(next) }
            } else {
                _state.update {
                    it.copy(
                        briefLoading = false,
                        briefError = BroI18n.tr(
                            "Bro AI devolvió un resumen vacío. Toca ↻ para reintentar.",
                            "Bro AI returned an empty summary. Tap ↻ to retry.",
                            "Bro AI a renvoyé un résumé vide. Appuyez sur ↻.",
                        ),
                    )
                }
            }
        }.onFailure { err ->
            Log.w(TAG, "Daily brief generation failed: ${err.message}")
            _state.update {
                it.copy(
                    briefLoading = false,
                    briefError = BroI18n.tr(
                        "No se pudo generar el resumen ahora. Toca ↻ para reintentar.",
                        "Could not generate summary right now. Tap ↻ to retry.",
                        "Impossible de générer le résumé. Appuyez sur ↻.",
                    ),
                )
            }
        }
    }

    /**
     * Toggles following a topic/source in Bro Feed and syncs it straight into BroAiMemory
     * so Bro AI uses it as context in future searches and conversations.
     * Returns true if now followed, false if unfollowed.
     */
    fun toggleFollowTopic(rawTopic: String, memory: BroAiMemory): Boolean {
        val topic = rawTopic.trim().take(60)
        if (topic.isEmpty()) return false
        val current = _state.value.followedTopics
        val exists = current.any { it.equals(topic, ignoreCase = true) }
        val nextTopics = if (exists) {
            current.filterNot { it.equals(topic, ignoreCase = true) }
        } else {
            (listOf(topic) + current).take(20)
        }
        val nextMuted = if (!exists) {
            _state.value.mutedTopics.filterNot { it.equals(topic, ignoreCase = true) }
        } else {
            _state.value.mutedTopics
        }
        val next = _state.value.copy(followedTopics = nextTopics, mutedTopics = nextMuted)
        _state.value = next
        saveCache(next)

        val memPrefix = "Interés de noticias: $topic"
        if (exists) {
            memory.removeByQuery("interés de noticias: ${topic.lowercase(Locale.ROOT)}")
        } else {
            memory.removeByQuery("no le interesa: ${topic.lowercase(Locale.ROOT)}")
            memory.addNote(memPrefix)
        }
        return !exists
    }

    /** Ensures a topic is followed in Bro Feed and synced into BroAiMemory. */
    fun followTopic(rawTopic: String, memory: BroAiMemory): Boolean {
        val topic = rawTopic.trim().take(60)
        if (topic.isEmpty()) return false
        val current = _state.value.followedTopics
        val exists = current.any { it.equals(topic, ignoreCase = true) }
        if (!exists) {
            val nextTopics = (listOf(topic) + current).take(20)
            val nextMuted = _state.value.mutedTopics.filterNot { it.equals(topic, ignoreCase = true) }
            val next = _state.value.copy(followedTopics = nextTopics, mutedTopics = nextMuted)
            _state.value = next
            saveCache(next)
        }
        memory.removeByQuery("no le interesa: ${topic.lowercase(Locale.ROOT)}")
        memory.addNote("Interés de noticias: $topic")
        return !exists
    }

    /** Removes a topic from Bro Feed followedTopics without touching BroAiMemory (caller already removed it). */
    fun unfollowTopic(rawTopic: String) {
        val topic = rawTopic.trim().take(60)
        if (topic.isEmpty()) return
        val current = _state.value.followedTopics
        if (current.none { it.equals(topic, ignoreCase = true) }) return
        val next = _state.value.copy(
            followedTopics = current.filterNot { it.equals(topic, ignoreCase = true) },
        )
        _state.value = next
        saveCache(next)
    }

    /** Hides a single article from Bro Feed (and persists in cache so it stays hidden). */
    fun hideArticle(articleId: String) {
        if (articleId.isBlank()) return
        val nextHidden = (_state.value.hiddenArticleIds + articleId).toList().takeLast(150).toSet()
        val remaining = BroFeedPalette.assignColors(_state.value.articles.filterNot { it.id == articleId })
        val next = _state.value.copy(
            articles = remaining,
            hiddenArticleIds = nextHidden,
        )
        _state.value = next
        saveCache(next)
    }

    /**
     * Mutes a topic or source ("No me interesa"), removes matching articles immediately,
     * unfollows it if followed, and records the preference in BroAiMemory.
     */
    fun muteTopic(rawTopic: String, memory: BroAiMemory) {
        val topic = rawTopic.trim().take(60)
        if (topic.isEmpty()) return
        val cur = _state.value
        val nextMuted = if (cur.mutedTopics.any { it.equals(topic, ignoreCase = true) }) {
            cur.mutedTopics
        } else {
            (listOf(topic) + cur.mutedTopics).take(40)
        }
        val nextFollowed = cur.followedTopics.filterNot { it.equals(topic, ignoreCase = true) }
        val mutedLower = nextMuted.map { it.lowercase(Locale.ROOT) }
        val remaining = BroFeedPalette.assignColors(
            cur.articles.filterNot { isArticleMuted(it, mutedLower) },
        )
        val next = cur.copy(
            articles = remaining,
            followedTopics = nextFollowed,
            mutedTopics = nextMuted,
        )
        _state.value = next
        saveCache(next)

        memory.removeByQuery("interés de noticias: ${topic.lowercase(Locale.ROOT)}")
        memory.addNote("No le interesa: $topic")
    }

    /** Restores a previously muted topic/source and removes the negative note from BroAiMemory. */
    fun unmuteTopic(rawTopic: String, memory: BroAiMemory) {
        val topic = rawTopic.trim().take(60)
        if (topic.isEmpty()) return
        val cur = _state.value
        val nextMuted = cur.mutedTopics.filterNot { it.equals(topic, ignoreCase = true) }
        val next = cur.copy(mutedTopics = nextMuted)
        _state.value = next
        saveCache(next)
        memory.removeByQuery("no le interesa: ${topic.lowercase(Locale.ROOT)}")
    }

    private fun isArticleMuted(article: FeedArticle, mutedLower: List<String>): Boolean {
        if (mutedLower.isEmpty()) return false
        val src = article.source.lowercase(Locale.ROOT)
        val top = article.topic.lowercase(Locale.ROOT)
        val ttl = article.title.lowercase(Locale.ROOT)
        return mutedLower.any { m ->
            m.isNotEmpty() && (src == m || top == m || src.contains(m) || (m.length >= 4 && ttl.contains(m)))
        }
    }

    private fun fetchRss(url: String, category: String, topicLabel: String, limit: Int): List<FeedArticle> {
        return try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/131.0 Mobile Safari/537.36")
                .build()
            val xml = http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                resp.body?.string().orEmpty()
            }
            if (xml.isBlank()) return emptyList()
            BroFeedParser.parseRssXml(xml, category, topicLabel, limit)
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun loadCache(): BroFeedState = try {
        if (cacheFile.exists()) BroFeedState.fromCacheJson(JSONObject(cacheFile.readText())) else BroFeedState()
    } catch (_: Exception) {
        BroFeedState()
    }

    private fun saveCache(state: BroFeedState) {
        try {
            val json = state.toCacheJson().toString()
            val tmp = File(cacheFile.parentFile, "$CACHE_FILE_NAME.tmp")
            tmp.writeText(json)
            if (!tmp.renameTo(cacheFile)) cacheFile.writeText(json)
        } catch (e: Exception) {
            Log.w(TAG, "Failed saving feed cache: ${e.message}")
        }
    }

    companion object {
        private const val TAG = "BroFeedRepo"
        const val CACHE_FILE_NAME = "bro_feed_cache.json"
    }
}
