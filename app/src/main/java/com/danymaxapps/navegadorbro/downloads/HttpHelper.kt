package com.danymaxapps.navegadorbro.downloads

import android.net.Uri
import android.webkit.CookieManager
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.util.concurrent.TimeUnit

data class HeaderProfile(val referer: String, val origin: String, val sendSecFetch: Boolean = true)

/**
 * OkHttp-based HTTP helper (HTTP/2 + real TLS + unrestricted Origin/Referer/Sec-Fetch headers).
 * Automatically retries with fallback Referer/Origin profiles on HTTP 403/401.
 */
object HttpHelper {
    private const val DEFAULT_UA =
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    private val client: OkHttpClient = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    fun executeWithFallback(
        url: String,
        userAgent: String,
        cookie: String,
        referer: String,
        origin: String,
        range: String? = null,
        extraHeaders: Map<String, String> = emptyMap(),
        allowDefaultCookieJar: Boolean = true,
    ): Pair<Response, HeaderProfile> {
        val profiles = buildProfiles(url, referer, origin)
        var lastResp: Response? = null
        var lastProfile = profiles.first()

        try {
            for (profile in profiles) {
                val resp = executeSingle(url, userAgent, cookie, profile, range, extraHeaders, allowDefaultCookieJar)
                val code = resp.code
                if (code in 200..299 || (code != 403 && code != 401)) {
                    lastResp?.close()
                    return resp to profile
                }
                lastResp?.close()
                lastResp = resp
                lastProfile = profile
            }
            return (lastResp ?: executeSingle(url, userAgent, cookie, lastProfile, range, extraHeaders, allowDefaultCookieJar)) to lastProfile
        } catch (t: Throwable) {
            lastResp?.close()
            throw t
        }
    }

    fun executeSingle(
        url: String,
        userAgent: String,
        cookie: String,
        profile: HeaderProfile,
        range: String? = null,
        extraHeaders: Map<String, String> = emptyMap(),
        allowDefaultCookieJar: Boolean = true,
    ): Response {
        val freshCookie = cookie.ifBlank {
            if (!allowDefaultCookieJar) "" else try { CookieManager.getInstance().getCookie(url).orEmpty() } catch (_: Exception) { "" }
        }
        val forbidden = setOf("host", "content-length", "connection", "accept-encoding", "cookie", "referer", "origin", "user-agent")
        val req = Request.Builder().url(url).apply {
            header("User-Agent", userAgent.ifBlank { DEFAULT_UA })
            header("Accept", "*/*")
            header("Accept-Language", "es-ES,es;q=0.9,en;q=0.8")
            extraHeaders.forEach { (k, v) ->
                if (k.lowercase() !in forbidden && v.isNotBlank()) runCatching { header(k, v) }
            }
            if (freshCookie.isNotBlank()) runCatching { header("Cookie", freshCookie) }
            if (profile.referer.isNotBlank()) runCatching { header("Referer", profile.referer) }
            if (profile.origin.isNotBlank()) runCatching { header("Origin", profile.origin) }
            if (profile.sendSecFetch) {
                header("Sec-Fetch-Dest", "empty")
                header("Sec-Fetch-Mode", "cors")
                header("Sec-Fetch-Site", if (originOf(url) == profile.origin) "same-origin" else "cross-site")
            }
            if (range != null) header("Range", range)
        }.build()
        return client.newCall(req).execute()
    }

    private fun buildProfiles(url: String, referer: String, origin: String): List<HeaderProfile> {
        val refOrigin = originOf(referer)
        val effOrigin = origin.ifBlank { refOrigin }
        val selfOrigin = originOf(url)
        val selfRef = if (selfOrigin.isNotBlank()) "$selfOrigin/" else ""
        return listOf(
            HeaderProfile(referer, effOrigin, sendSecFetch = true),
            HeaderProfile(referer, "", sendSecFetch = true),
            HeaderProfile(referer, effOrigin, sendSecFetch = false),
            HeaderProfile("", "", sendSecFetch = false),
            HeaderProfile(selfRef, selfOrigin, sendSecFetch = true),
            HeaderProfile(selfRef, "", sendSecFetch = false),
        ).distinct()
    }

    fun originOf(url: String): String = try {
        val u = Uri.parse(url)
        if (!u.scheme.isNullOrBlank() && !u.host.isNullOrBlank()) "${u.scheme}://${u.host}" else ""
    } catch (_: Exception) {
        ""
    }
}
