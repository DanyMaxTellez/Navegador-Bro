package com.danymaxapps.navegadorbro.cast

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.mediarouter.media.MediaRouteSelector
import androidx.mediarouter.media.MediaRouter
import com.google.android.gms.cast.CastMediaControlIntent
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaLoadRequestData
import com.google.android.gms.cast.MediaMetadata
import com.google.android.gms.cast.MediaSeekOptions
import com.google.android.gms.cast.MediaStatus
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.SessionManagerListener
import com.google.android.gms.common.images.WebImage
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

data class GoogleCastRoute(
    val id: String,
    val name: String,
    val routeInfo: MediaRouter.RouteInfo,
)

data class GoogleCastPlaybackStatus(
    val isPlaying: Boolean,
    val isBuffering: Boolean,
    val positionMs: Long,
    val durationMs: Long,
    val volumePercent: Int,
    val isMuted: Boolean,
)

/**
 * Google Cast (Chromecast / Google TV / Android TV) discovery and playback control engine.
 * Safely degrades to unavailable on devices without Google Play Services (e.g. de-Googled tablets).
 */
class GoogleCastEngine(context: Context) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var castContext: CastContext? = null
    private var mediaRouter: MediaRouter? = null
    private var routeCallback: MediaRouter.Callback? = null
    private var sessionListener: SessionManagerListener<CastSession>? = null
    private var onRoutesChanged: ((List<GoogleCastRoute>) -> Unit)? = null
    private var pendingConnectResume: ((CastSession?) -> Unit)? = null

    private val selector: MediaRouteSelector = MediaRouteSelector.Builder()
        .addControlCategory(CastMediaControlIntent.categoryForCast(CastMediaControlIntent.DEFAULT_MEDIA_RECEIVER_APPLICATION_ID))
        .build()

    fun startDiscovery(onRoutes: (List<GoogleCastRoute>) -> Unit) {
        onRoutesChanged = onRoutes
        mainHandler.post {
            try {
                CastContext.getSharedInstance(appContext, ContextCompat.getMainExecutor(appContext))
                    .addOnSuccessListener { cc ->
                        castContext = cc
                        registerSessionListener(cc)
                        startMediaRouter()
                    }
                    .addOnFailureListener { e ->
                        Log.w(TAG, "Google Cast unavailable: ${e.message}")
                        onRoutes(emptyList())
                    }
            } catch (e: Exception) {
                Log.w(TAG, "Google Cast init failed: ${e.message}")
                onRoutes(emptyList())
            }
        }
    }

    private fun startMediaRouter() {
        val router = MediaRouter.getInstance(appContext)
        mediaRouter = router
        routeCallback?.let { router.removeCallback(it) }
        val cb = object : MediaRouter.Callback() {
            override fun onRouteAdded(r: MediaRouter, route: MediaRouter.RouteInfo) { emitRoutes(r) }
            override fun onRouteRemoved(r: MediaRouter, route: MediaRouter.RouteInfo) { emitRoutes(r) }
            override fun onRouteChanged(r: MediaRouter, route: MediaRouter.RouteInfo) { emitRoutes(r) }
        }
        routeCallback = cb
        router.addCallback(selector, cb, MediaRouter.CALLBACK_FLAG_REQUEST_DISCOVERY)
        emitRoutes(router)
    }

    private fun emitRoutes(router: MediaRouter) {
        val list = router.routes
            .filter { !it.isDefault && it.isEnabled && it.matchesSelector(selector) }
            .map { GoogleCastRoute(id = "cast:${it.id}", name = it.name, routeInfo = it) }
        onRoutesChanged?.invoke(list)
    }

    private fun registerSessionListener(cc: CastContext) {
        val mgr = cc.sessionManager
        sessionListener?.let { mgr.removeSessionManagerListener(it, CastSession::class.java) }
        val listener = object : SessionManagerListener<CastSession> {
            override fun onSessionStarted(session: CastSession, sessionId: String) {
                pendingConnectResume?.invoke(session)
                pendingConnectResume = null
            }
            override fun onSessionStartFailed(session: CastSession, error: Int) {
                pendingConnectResume?.invoke(null)
                pendingConnectResume = null
            }
            override fun onSessionResumed(session: CastSession, wasSuspended: Boolean) {
                pendingConnectResume?.invoke(session)
                pendingConnectResume = null
            }
            override fun onSessionStarting(session: CastSession) {}
            override fun onSessionEnding(session: CastSession) {}
            override fun onSessionEnded(session: CastSession, error: Int) {}
            override fun onSessionResuming(session: CastSession, sessionId: String) {}
            override fun onSessionResumeFailed(session: CastSession, error: Int) {}
            override fun onSessionSuspended(session: CastSession, reason: Int) {}
        }
        sessionListener = listener
        mgr.addSessionManagerListener(listener, CastSession::class.java)
    }

    suspend fun connectAndLoad(
        route: GoogleCastRoute,
        mediaUrl: String,
        title: String,
        mimeType: String,
        thumbnailUrl: String,
    ): Boolean {
        val session = withTimeoutOrNull(14_000L) {
            suspendCancellableCoroutine<CastSession?> { cont ->
                mainHandler.post {
                    try {
                        val router = mediaRouter ?: MediaRouter.getInstance(appContext)
                        val existing = castContext?.sessionManager?.currentCastSession
                        if (existing != null && existing.isConnected && router.selectedRoute.id == route.routeInfo.id) {
                            if (cont.isActive) cont.resume(existing)
                            return@post
                        }
                        pendingConnectResume = { s ->
                            if (cont.isActive) cont.resume(s)
                        }
                        router.selectRoute(route.routeInfo)
                    } catch (_: Exception) {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
        } ?: return false

        return withTimeoutOrNull(14_000L) {
            suspendCancellableCoroutine<Boolean> { cont ->
                mainHandler.post {
                    try {
                        val client = session.remoteMediaClient
                        if (client == null) {
                            if (cont.isActive) cont.resume(false)
                            return@post
                        }
                        val isHls = mediaUrl.substringBefore('?').endsWith(".m3u8", true) ||
                            mimeType.contains("mpegurl", ignoreCase = true)
                        val contentType = when {
                            isHls -> "application/x-mpegurl"
                            mimeType.isNotBlank() && !mimeType.equals("application/octet-stream", true) -> mimeType
                            else -> "video/mp4"
                        }
                        val metaType = when {
                            contentType.startsWith("audio/") -> MediaMetadata.MEDIA_TYPE_MUSIC_TRACK
                            contentType.startsWith("image/") -> MediaMetadata.MEDIA_TYPE_PHOTO
                            else -> MediaMetadata.MEDIA_TYPE_MOVIE
                        }
                        val meta = MediaMetadata(metaType).apply {
                            putString(MediaMetadata.KEY_TITLE, title.ifBlank { "Video" })
                            if (thumbnailUrl.startsWith("http")) {
                                addImage(WebImage(Uri.parse(thumbnailUrl)))
                            }
                        }
                        val infoBuilder = MediaInfo.Builder(mediaUrl)
                            .setStreamType(MediaInfo.STREAM_TYPE_BUFFERED)
                            .setContentType(contentType)
                            .setMetadata(meta)
                        if (isHls) {
                            infoBuilder.setHlsSegmentFormat(com.google.android.gms.cast.HlsSegmentFormat.TS)
                        }
                        val loadReq = MediaLoadRequestData.Builder()
                            .setMediaInfo(infoBuilder.build())
                            .setAutoplay(true)
                            .build()
                        client.load(loadReq).setResultCallback { result ->
                            val ok = result.status.isSuccess
                            if (!ok) {
                                Log.w(TAG, "Cast load rejected: code=${result.status.statusCode} msg=${result.status.statusMessage}")
                            }
                            if (cont.isActive) cont.resume(ok)
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "Cast load failed: ${e.message}")
                        if (cont.isActive) cont.resume(false)
                    }
                }
            }
        } ?: false
    }

    fun play() = mainHandler.post { runCatching { activeSession()?.remoteMediaClient?.play() } }
    fun pause() = mainHandler.post { runCatching { activeSession()?.remoteMediaClient?.pause() } }
    fun stop() = mainHandler.post { runCatching { activeSession()?.remoteMediaClient?.stop() } }

    fun seekTo(positionMs: Long) = mainHandler.post {
        runCatching {
            val opts = MediaSeekOptions.Builder().setPosition(positionMs.coerceAtLeast(0L)).build()
            activeSession()?.remoteMediaClient?.seek(opts)
        }
    }

    fun setVolume(volumePercent: Int) = mainHandler.post {
        runCatching { activeSession()?.setVolume((volumePercent.coerceIn(0, 100)) / 100.0) }
    }

    fun setMute(muted: Boolean) = mainHandler.post {
        runCatching { activeSession()?.setMute(muted) }
    }

    fun getStatus(): GoogleCastPlaybackStatus? {
        val session = activeSession() ?: return null
        val client = session.remoteMediaClient ?: return null
        val state = client.playerState
        return GoogleCastPlaybackStatus(
            isPlaying = state == MediaStatus.PLAYER_STATE_PLAYING,
            isBuffering = state == MediaStatus.PLAYER_STATE_BUFFERING || state == MediaStatus.PLAYER_STATE_LOADING,
            positionMs = client.approximateStreamPosition.coerceAtLeast(0L),
            durationMs = client.streamDuration.coerceAtLeast(0L),
            volumePercent = (session.volume * 100.0).toInt().coerceIn(0, 100),
            isMuted = session.isMute,
        )
    }

    fun disconnect() = mainHandler.post {
        runCatching { castContext?.sessionManager?.endCurrentSession(true) }
    }

    fun stopDiscovery() = mainHandler.post {
        routeCallback?.let { cb -> runCatching { mediaRouter?.removeCallback(cb) } }
        routeCallback = null
        sessionListener?.let { l -> runCatching { castContext?.sessionManager?.removeSessionManagerListener(l, CastSession::class.java) } }
        sessionListener = null
    }

    private fun activeSession(): CastSession? =
        runCatching { castContext?.sessionManager?.currentCastSession?.takeIf { it.isConnected } }.getOrNull()

    companion object {
        private const val TAG = "GoogleCastEngine"
    }
}
