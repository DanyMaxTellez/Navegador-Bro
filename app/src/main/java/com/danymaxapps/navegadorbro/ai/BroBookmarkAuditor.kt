package com.danymaxapps.navegadorbro.ai

import com.danymaxapps.navegadorbro.data.BroBookmark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

data class BookmarkAuditReport(
    val totalChecked: Int,
    val duplicates: List<BroBookmark>,
    val deadLinks: List<Pair<BroBookmark, String>>,
    val offlineDetected: Boolean = false,
)

/**
 * Parallel bookmark auditor: detects duplicate URLs and dead/unreachable links (DNS error, 404, 410)
 * while treating Cloudflare/403/405 sites as alive so valid bookmarks are never falsely flagged.
 */
object BroBookmarkAuditor {
    private val http = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun audit(bookmarks: List<BroBookmark>): BookmarkAuditReport = withContext(Dispatchers.IO) {
        val candidates = bookmarks.filter {
            it.url.startsWith("http://", ignoreCase = true) || it.url.startsWith("https://", ignoreCase = true)
        }
        val seen = HashSet<String>()
        val duplicates = ArrayList<BroBookmark>()
        val unique = ArrayList<BroBookmark>()
        for (bm in candidates) {
            val key = bm.url.trim().lowercase().removePrefix("https://").removePrefix("http://").removePrefix("www.").trimEnd('/')
            if (!seen.add(key)) duplicates.add(bm) else unique.add(bm)
        }

        if (unique.isNotEmpty() && !hasInternetConnectivity()) {
            return@withContext BookmarkAuditReport(
                totalChecked = candidates.size,
                duplicates = duplicates,
                deadLinks = emptyList(),
                offlineDetected = true,
            )
        }

        val dead = ArrayList<Pair<BroBookmark, String>>()
        // Check in batches of 8 for fast parallel verification without flooding sockets
        unique.chunked(8).forEach { batch ->
            val results = coroutineScope {
                batch.map { bm ->
                    async {
                        val reason = checkLink(bm.url)
                        if (reason != null) bm to reason else null
                    }
                }.awaitAll()
            }
            results.filterNotNull().forEach { dead.add(it) }
        }
        val allNetworkFailed = unique.size >= 2 && dead.size == unique.size &&
            dead.all { it.second == "Dominio caído" || it.second == "Sin conexión" }
        BookmarkAuditReport(
            totalChecked = candidates.size,
            duplicates = duplicates,
            deadLinks = if (allNetworkFailed) emptyList() else dead,
            offlineDetected = allNetworkFailed,
        )
    }

    private fun hasInternetConnectivity(): Boolean {
        return try {
            val req = Request.Builder().url("https://clients3.google.com/generate_204").head().build()
            http.newCall(req).execute().use { it.code in 200..399 }
        } catch (_: Exception) {
            false
        }
    }

    private fun checkLink(url: String): String? {
        return try {
            val req = Request.Builder()
                .url(url)
                .head()
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/131.0 Mobile Safari/537.36")
                .build()
            http.newCall(req).execute().use { resp ->
                when (resp.code) {
                    404 -> "404 No encontrado"
                    410 -> "410 Eliminado"
                    else -> null // 200, 301, 403 (Cloudflare), 405 (HEAD disabled) => site is alive
                }
            }
        } catch (_: UnknownHostException) {
            "Dominio caído"
        } catch (e: Exception) {
            val msg = e.message.orEmpty().lowercase()
            if (msg.contains("failed to connect") || msg.contains("refused")) "Sin conexión" else null
        }
    }
}
