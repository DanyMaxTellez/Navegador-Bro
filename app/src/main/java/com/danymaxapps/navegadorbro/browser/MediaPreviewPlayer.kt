package com.danymaxapps.navegadorbro.browser

import android.content.Context
import android.webkit.CookieManager
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.danymaxapps.navegadorbro.downloads.HttpHelper
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

private const val FALLBACK_UA =
    "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

private val basePreviewClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()
}

/**
 * Creates a Media3 ExoPlayer backed by OkHttp with the detected media's exact
 * Referer, Origin, Cookie, User-Agent, and custom XHR/fetch headers so HLS (.m3u8)
 * and direct streams play smoothly without HTTP 403.
 */
@OptIn(UnstableApi::class)
fun createPreviewPlayer(
    context: Context,
    media: DetectedMedia,
    userAgent: String,
    isIncognito: Boolean = false,
): ExoPlayer {
    val ua = userAgent.ifBlank { FALLBACK_UA }
    val effOrigin = media.origin.ifBlank { HttpHelper.originOf(media.referer) }
    val forbidden = setOf("host", "content-length", "connection", "accept-encoding", "cookie", "referer", "origin", "user-agent")

    val client = basePreviewClient.newBuilder()
        .addInterceptor { chain ->
            val origReq = chain.request()
            val reqUrl = origReq.url.toString()
            val cookie = if (isIncognito) "" else try { CookieManager.getInstance().getCookie(reqUrl).orEmpty() } catch (_: Exception) { "" }
            val builder = origReq.newBuilder()
                .header("User-Agent", ua)
                .header("Accept", "*/*")
                .header("Accept-Language", "es-ES,es;q=0.9,en;q=0.8")
            media.extraHeaders.forEach { (k, v) ->
                if (k.lowercase() !in forbidden && v.isNotBlank()) runCatching { builder.header(k, v) }
            }
            if (cookie.isNotBlank()) runCatching { builder.header("Cookie", cookie) }
            if (media.referer.isNotBlank()) runCatching { builder.header("Referer", media.referer) }
            if (effOrigin.isNotBlank()) runCatching { builder.header("Origin", effOrigin) }
            chain.proceed(builder.build())
        }
        .build()

    val dsFactory = OkHttpDataSource.Factory(client).setUserAgent(ua)
    return ExoPlayer.Builder(context)
        .setMediaSourceFactory(DefaultMediaSourceFactory(dsFactory))
        .build()
        .apply {
            setMediaItem(MediaItem.fromUri(media.url))
            prepare()
            playWhenReady = true
        }
}

fun formatMediaTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
