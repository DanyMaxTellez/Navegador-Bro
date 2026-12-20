package com.danymaxapps.navegadorbro.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class CachedFavicon(
    val bitmap: Bitmap,
    /** True when the icon's visible pixels are predominantly white/very light (invisible on a white circle). */
    val isLightOnTransparent: Boolean,
)

/**
 * Persistent disk + in-memory favicon cache stored in filesDir/favicons/.
 * Preloads all bookmark icons on startup so the bookmarks drawer scrolls with zero blank icons.
 */
object FaviconCache {
    private const val RETRY_COOLDOWN_MS = 20_000L
    private val memCache = object : LruCache<String, CachedFavicon>(256) {}
    private val failedAt = ConcurrentHashMap<String, Long>()
    private val semaphore = Semaphore(6)
    private val http = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun cachedInMemory(host: String): CachedFavicon? {
        val key = normalizeHost(host)
        return if (key.isEmpty()) null else memCache.get(key)
    }

    /** Preloads all bookmark favicons into memory (disk first, then missing ones from network in parallel). */
    suspend fun preloadAll(context: Context, hosts: List<String>) = withContext(Dispatchers.IO) {
        val unique = hosts.map(::normalizeHost).filter { it.isNotEmpty() }.distinct()
        if (unique.isEmpty()) return@withContext
        val dir = File(context.filesDir, "favicons").apply { mkdirs() }
        val missing = ArrayList<String>()
        // Phase 1: load every cached file from disk first (takes a few ms total).
        for (key in unique) {
            if (memCache.get(key) != null) continue
            val fromDisk = readFromDisk(dir, key)
            if (fromDisk != null) {
                memCache.put(key, fromDisk)
            } else {
                missing.add(key)
            }
        }
        // Phase 2: fetch any uncached favicons in parallel (throttled by semaphore).
        if (missing.isNotEmpty()) {
            coroutineScope {
                missing.map { key ->
                    async(Dispatchers.IO) { downloadAndCache(dir, key) }
                }.awaitAll()
            }
        }
    }

    suspend fun load(context: Context, host: String): CachedFavicon? {
        val key = normalizeHost(host)
        if (key.isEmpty()) return null
        memCache.get(key)?.let { return it }

        return withContext(Dispatchers.IO) {
            memCache.get(key)?.let { return@withContext it }
            val dir = File(context.filesDir, "favicons").apply { mkdirs() }
            readFromDisk(dir, key)?.let {
                memCache.put(key, it)
                return@withContext it
            }
            downloadAndCache(dir, key)
        }
    }

    private fun readFromDisk(dir: File, key: String): CachedFavicon? {
        val file = File(dir, "${sha1Short(key)}.png")
        if (!file.exists() || file.length() <= 64L) return null
        val diskBmp = runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
        val analyzed = diskBmp?.let(::analyzeBitmap)
        if (analyzed != null) return analyzed
        runCatching { file.delete() }
        return null
    }

    private suspend fun downloadAndCache(dir: File, key: String): CachedFavicon? {
        val lastFail = failedAt[key]
        if (lastFail != null && System.currentTimeMillis() - lastFail < RETRY_COOLDOWN_MS) {
            return null
        }
        return semaphore.withPermit {
            memCache.get(key)?.let { return@withPermit it }
            val file = File(dir, "${sha1Short(key)}.png")
            val candidates = listOf(
                "https://www.google.com/s2/favicons?sz=128&domain=$key",
                "https://icons.duckduckgo.com/ip3/$key.ico",
                "https://$key/favicon.ico",
            )
            for (url in candidates) {
                val bmp = downloadBitmap(url) ?: continue
                val scaled = scaleDownIfNeeded(bmp, 96)
                val analyzed = analyzeBitmap(scaled)
                if (analyzed != null) {
                    failedAt.remove(key)
                    memCache.put(key, analyzed)
                    saveToDisk(file, scaled)
                    return@withPermit analyzed
                }
            }
            failedAt[key] = System.currentTimeMillis()
            null
        }
    }

    private fun downloadBitmap(url: String): Bitmap? {
        return try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/131.0 Mobile Safari/537.36")
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val bytes = resp.body?.bytes() ?: return null
                if (bytes.size < 64 || bytes.size > 512 * 1024) return null
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun scaleDownIfNeeded(bmp: Bitmap, maxDim: Int): Bitmap {
        if (bmp.width <= maxDim && bmp.height <= maxDim) return bmp
        val ratio = maxDim.toFloat() / maxOf(bmp.width, bmp.height).toFloat()
        val w = (bmp.width * ratio).toInt().coerceAtLeast(1)
        val h = (bmp.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bmp, w, h, true)
    }

    /**
     * Validates that the bitmap has real visible content (not empty/fully transparent or solid white).
     * Also detects monochrome white-on-transparent logos so the UI can tint/contrast them instead of
     * rendering white-on-white.
     */
    private fun analyzeBitmap(bmp: Bitmap): CachedFavicon? {
        if (bmp.width < 8 || bmp.height < 8) return null
        val stepX = (bmp.width / 10).coerceAtLeast(1)
        val stepY = (bmp.height / 10).coerceAtLeast(1)
        var totalSamples = 0
        var visiblePixels = 0
        var transparentPixels = 0
        var coloredOrDarkPixels = 0
        var y = 0
        while (y < bmp.height) {
            var x = 0
            while (x < bmp.width) {
                totalSamples++
                val px = bmp.getPixel(x, y)
                val a = Color.alpha(px)
                if (a < 32) {
                    transparentPixels++
                } else if (a > 70) {
                    visiblePixels++
                    val r = Color.red(px)
                    val g = Color.green(px)
                    val b = Color.blue(px)
                    val lum = (299 * r + 587 * g + 114 * b) / 1000
                    if (lum < 228) {
                        coloredOrDarkPixels++
                    }
                }
                x += stepX
            }
            y += stepY
        }
        if (visiblePixels < 3) return null
        // Solid opaque white square (no transparency and no dark/colored pixels) -> reject as blank.
        if (coloredOrDarkPixels < 3 && transparentPixels < (totalSamples / 10)) return null
        val isLightOnTransparent = coloredOrDarkPixels < 3 && transparentPixels >= (totalSamples / 10)
        return CachedFavicon(bitmap = bmp, isLightOnTransparent = isLightOnTransparent)
    }

    private fun saveToDisk(target: File, bmp: Bitmap) {
        try {
            val tmp = File(target.parentFile, "${target.name}.tmp")
            FileOutputStream(tmp).use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 92, out)
            }
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
        } catch (_: Exception) {
        }
    }

    private fun normalizeHost(raw: String): String =
        raw.trim().lowercase().removePrefix("www.")

    private fun sha1Short(text: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(text.toByteArray())
        return digest.take(10).joinToString("") { "%02x".format(it) }
    }
}
