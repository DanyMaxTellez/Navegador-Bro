package com.danymaxapps.navegadorbro.cast

import android.content.Context
import com.danymaxapps.navegadorbro.browser.DetectedMedia
import com.danymaxapps.navegadorbro.i18n.BroI18n
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class TvProtocol { GOOGLE_CAST, DLNA }

data class TvDevice(
    val id: String,
    val name: String,
    val protocol: TvProtocol,
    internal val dlna: DlnaRenderer? = null,
    internal val castRoute: GoogleCastRoute? = null,
)

data class TvCastUiState(
    val scanning: Boolean = false,
    val devices: List<TvDevice> = emptyList(),
    val connectedDevice: TvDevice? = null,
    val connecting: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val volume: Int = 50,
    val isMuted: Boolean = false,
    val errorMessage: String = "",
    val proxyActive: Boolean = false,
)

/**
 * Unified TV casting controller combining Google Cast (Chromecast / Google TV / Android TV)
 * and UPnP/DLNA (Sony Bravia / Samsung / LG / Kodi) backed by LocalMediaProxy.
 */
class TvCastController(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val dlnaEngine = DlnaCastEngine(appContext)
    private val googleCastEngine = GoogleCastEngine(appContext)
    private val proxy = LocalMediaProxy(appContext)

    private val _state = MutableStateFlow(TvCastUiState())
    val state: StateFlow<TvCastUiState> = _state.asStateFlow()

    private var castDevices: List<TvDevice> = emptyList()
    private var dlnaDevices: List<TvDevice> = emptyList()
    private var pollJob: Job? = null
    private var scanJob: Job? = null

    fun startDiscovery() {
        scanJob?.cancel()
        _state.update { it.copy(scanning = true, errorMessage = "") }

        // 1. Google Cast live discovery (Chromecast / Google TV / Bravia Cast)
        googleCastEngine.startDiscovery { routes ->
            castDevices = routes.map {
                TvDevice(id = it.id, name = it.name, protocol = TvProtocol.GOOGLE_CAST, castRoute = it)
            }
            publishDevices()
        }

        // 2. DLNA / UPnP SSDP discovery (Sony Bravia / Samsung / LG / etc.)
        scanJob = scope.launch {
            val found = dlnaEngine.discover(timeoutMs = 2800L)
            dlnaDevices = found.map {
                TvDevice(id = it.id, name = it.name, protocol = TvProtocol.DLNA, dlna = it)
            }
            publishDevices()
            _state.update { it.copy(scanning = false) }
        }
    }

    private fun publishDevices() {
        val merged = (castDevices + dlnaDevices).distinctBy { it.id }
        _state.update { it.copy(devices = merged) }
    }

    fun castTo(device: TvDevice, media: DetectedMedia, userAgent: String, isIncognito: Boolean) {
        scope.launch {
            _state.update {
                it.copy(
                    connectedDevice = device,
                    connecting = true,
                    isBuffering = true,
                    errorMessage = "",
                    positionMs = 0L,
                    durationMs = 0L,
                )
            }
            val proxyUrl = kotlinx.coroutines.withContext(Dispatchers.IO) {
                proxy.start(media, userAgent, isIncognito)
            }
            val streamUrl = proxyUrl ?: media.url
            var ok = when (device.protocol) {
                TvProtocol.GOOGLE_CAST -> {
                    val route = device.castRoute ?: return@launch
                    googleCastEngine.connectAndLoad(route, streamUrl, media.name, media.mimeType, media.thumbnailUrl)
                }
                TvProtocol.DLNA -> {
                    val r = device.dlna ?: return@launch
                    dlnaEngine.loadAndPlay(r, streamUrl, media.name, media.mimeType)
                }
            }
            // If Chromecast rejected the local HTTP proxy (e.g. strict router AP isolation), retry direct HTTPS URL
            if (!ok && device.protocol == TvProtocol.GOOGLE_CAST && proxyUrl != null && media.url.startsWith("http")) {
                val route = device.castRoute
                if (route != null) {
                    ok = googleCastEngine.connectAndLoad(route, media.url, media.name, media.mimeType, media.thumbnailUrl)
                }
            }
            if (ok) {
                _state.update {
                    it.copy(
                        connecting = false,
                        isPlaying = true,
                        isBuffering = false,
                        proxyActive = proxyUrl != null,
                    )
                }
                startPolling(device)
            } else {
                proxy.stop()
                _state.update {
                    it.copy(
                        connectedDevice = null,
                        connecting = false,
                        isBuffering = false,
                        proxyActive = false,
                        errorMessage = BroI18n.tr(
                            "No se pudo conectar con ${device.name}. Verifica que ambos estén en el mismo Wi-Fi.",
                            "Could not connect to ${device.name}. Make sure both are on the same Wi-Fi.",
                            "Impossible de se connecter à ${device.name}. Vérifiez le Wi-Fi.",
                        ),
                    )
                }
            }
        }
    }

    private fun startPolling(device: TvDevice) {
        pollJob?.cancel()
        pollJob = scope.launch {
            if (device.protocol == TvProtocol.DLNA && device.dlna != null) {
                dlnaEngine.getVolume(device.dlna)?.let { v ->
                    _state.update { it.copy(volume = v) }
                }
            }
            while (isActive && _state.value.connectedDevice?.id == device.id) {
                when (device.protocol) {
                    TvProtocol.GOOGLE_CAST -> {
                        googleCastEngine.getStatus()?.let { st ->
                            _state.update {
                                it.copy(
                                    isPlaying = st.isPlaying,
                                    isBuffering = st.isBuffering,
                                    positionMs = st.positionMs,
                                    durationMs = st.durationMs,
                                    volume = st.volumePercent,
                                    isMuted = st.isMuted,
                                )
                            }
                        }
                    }
                    TvProtocol.DLNA -> {
                        val r = device.dlna
                        if (r != null) {
                            dlnaEngine.getStatus(r)?.let { st ->
                                _state.update {
                                    it.copy(
                                        isPlaying = st.isPlaying,
                                        isBuffering = st.isBuffering,
                                        positionMs = st.positionMs,
                                        durationMs = st.durationMs,
                                    )
                                }
                            }
                        }
                    }
                }
                delay(1000L)
            }
        }
    }

    fun togglePlayPause() {
        val dev = _state.value.connectedDevice ?: return
        val nextPlaying = !_state.value.isPlaying
        _state.update { it.copy(isPlaying = nextPlaying) }
        scope.launch {
            when (dev.protocol) {
                TvProtocol.GOOGLE_CAST -> if (nextPlaying) googleCastEngine.play() else googleCastEngine.pause()
                TvProtocol.DLNA -> dev.dlna?.let { if (nextPlaying) dlnaEngine.play(it) else dlnaEngine.pause(it) }
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val dev = _state.value.connectedDevice ?: return
        val clamped = positionMs.coerceAtLeast(0L)
        _state.update { it.copy(positionMs = clamped) }
        scope.launch {
            when (dev.protocol) {
                TvProtocol.GOOGLE_CAST -> googleCastEngine.seekTo(clamped)
                TvProtocol.DLNA -> dev.dlna?.let { dlnaEngine.seekTo(it, clamped) }
            }
        }
    }

    fun skipBy(deltaMs: Long) {
        val dur = _state.value.durationMs
        val target = (_state.value.positionMs + deltaMs).let {
            if (dur > 0L) it.coerceIn(0L, dur) else it.coerceAtLeast(0L)
        }
        seekTo(target)
    }

    fun setVolume(percent: Int) {
        val dev = _state.value.connectedDevice ?: return
        val vol = percent.coerceIn(0, 100)
        _state.update { it.copy(volume = vol, isMuted = vol == 0) }
        scope.launch {
            when (dev.protocol) {
                TvProtocol.GOOGLE_CAST -> googleCastEngine.setVolume(vol)
                TvProtocol.DLNA -> dev.dlna?.let { dlnaEngine.setVolume(it, vol) }
            }
        }
    }

    fun toggleMute() {
        val dev = _state.value.connectedDevice ?: return
        val nextMuted = !_state.value.isMuted
        _state.update { it.copy(isMuted = nextMuted) }
        scope.launch {
            when (dev.protocol) {
                TvProtocol.GOOGLE_CAST -> googleCastEngine.setMute(nextMuted)
                TvProtocol.DLNA -> dev.dlna?.let { dlnaEngine.setMute(it, nextMuted) }
            }
        }
    }

    fun stopAndDisconnect() {
        val dev = _state.value.connectedDevice
        pollJob?.cancel()
        pollJob = null
        scope.launch {
            if (dev != null) {
                when (dev.protocol) {
                    TvProtocol.GOOGLE_CAST -> {
                        googleCastEngine.stop()
                        googleCastEngine.disconnect()
                    }
                    TvProtocol.DLNA -> dev.dlna?.let { dlnaEngine.stop(it) }
                }
            }
            proxy.stop()
            _state.update {
                it.copy(
                    connectedDevice = null,
                    connecting = false,
                    isPlaying = false,
                    isBuffering = false,
                    proxyActive = false,
                )
            }
        }
    }

    fun release() {
        pollJob?.cancel()
        scanJob?.cancel()
        val dev = _state.value.connectedDevice
        if (dev != null && dev.protocol == TvProtocol.GOOGLE_CAST) {
            googleCastEngine.stop()
            googleCastEngine.disconnect()
        }
        googleCastEngine.stopDiscovery()
        proxy.stop()
        scope.cancel()
    }
}
