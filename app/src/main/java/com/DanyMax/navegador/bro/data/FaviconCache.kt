package com.DanyMax.navegador.bro.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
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

/**
 * Persistent disk + in-memory favicon cache stored in filesDir/favicons/.
 * Prevents blank white bookmark icons on cold starts, offline usage, or expired HTTP cache headers.
 */
object FaviconCache {
    private val memCache = object : LruCache<String, Bitmap>(96) {}
    private val failedHosts = ConcurrentHashMap.newKeySet<String>()
    private val semaphore = Semaphore(4)
    private val http = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun cachedInMemory(host: String): Bitmap? {
        val key = normalizeHost(host)
        return if (key.isEmpty()) null else memCache.get(key)
    }

    suspend fun load(context: Context, host: String): Bitmap? {
        val key = normalizeHost(host)
        if (key.isEmpty()) return null
        memCache.get(key)?.let { return it }

        return withContext(Dispatchers.IO) {
            memCache.get(key)?.let { return@withContext it }

            val dir = File(context.filesDir, "favicons").apply { mkdirs() }
            val file = File(dir, "${sha1Short(key)}.png")

            // 1. Fast persistent disk read (survives app restarts, offline mode & OS cache wipes)
            if (file.exists() && file.length() > 64L) {
                val diskBmp = runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
                if (diskBmp != null && isVisuallyValid(diskBmp)) {
                    memCache.put(key, diskBmp)
                    return@withContext diskBmp
                } else {
                    runCatching { file.delete() }
                }
            }

            if (key in failedHosts) return@withContext null

            // 2. Network download cascade with concurrency cap
            semaphore.withPermit {
                memCache.get(key)?.let { return@withPermit it }
                val candidates = listOf(
                    "https://www.google.com/s2/favicons?sz=128&domain=$key",
                    "https://icons.duckduckgo.com/ip3/$key.ico",
                    "https://$key/favicon.ico",
                )
                for (url in candidates) {
                    val bmp = downloadBitmap(url)
                    if (bmp != null && isVisuallyValid(bmp)) {
                        memCache.put(key, bmp)
                        saveToDisk(file, bmp)
                        return@withPermit bmp
                    }
                }
                failedHosts.add(key)
                null
            }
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

    /** Rejects tiny, fully transparent, or solid-white icons that would look blank on the white circle. */
    private fun isVisuallyValid(bmp: Bitmap): Boolean {
        if (bmp.width < 8 || bmp.height < 8) return false
        val stepX = (bmp.width / 8).coerceAtLeast(1)
        val stepY = (bmp.height / 8).coerceAtLeast(1)
        var visibleNonWhite = 0
        var y = 0
        while (y < bmp.height) {
            var x = 0
            while (x < bmp.width) {
                val px = bmp.getPixel(x, y)
                val a = Color.alpha(px)
                if (a > 40) {
                    val r = Color.red(px)
                    val g = Color.green(px)
                    val b = Color.blue(px)
                    if (r < 245 || g < 245 || b < 245) {
                        visibleNonWhite++
                        if (visibleNonWhite >= 3) return true
                    }
                }
                x += stepX
            }
            y += stepY
        }
        return false
    }

    private fun saveToDisk(target: File, bmp: Bitmap) {
        try {
            val tmp = File(target.parentFile, "${target.name}.tmp")
            FileOutputStream(tmp).use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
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
