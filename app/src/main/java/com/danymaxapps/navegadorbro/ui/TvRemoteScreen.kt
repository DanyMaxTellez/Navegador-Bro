package com.danymaxapps.navegadorbro.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Forward30
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Replay30
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danymaxapps.navegadorbro.browser.DetectedMedia
import com.danymaxapps.navegadorbro.browser.formatMediaTime
import com.danymaxapps.navegadorbro.cast.TvCastController
import com.danymaxapps.navegadorbro.cast.TvCastUiState
import com.danymaxapps.navegadorbro.cast.TvDevice
import com.danymaxapps.navegadorbro.cast.TvProtocol
import com.danymaxapps.navegadorbro.i18n.BroI18n
import com.danymaxapps.navegadorbro.theme.BroColors

@Composable
fun TvRemoteScreen(
    media: DetectedMedia,
    userAgent: String,
    isIncognito: Boolean,
    onClose: () -> Unit,
) {
    val ctx = LocalContext.current
    val castController = remember(ctx) { TvCastController(ctx) }
    val state by castController.state.collectAsState()

    LaunchedEffect(castController) {
        castController.startDiscovery()
    }
    DisposableEffect(castController) {
        onDispose { castController.release() }
    }
    BackHandler(enabled = true) {
        castController.stopAndDisconnect()
        onClose()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0A1224), BroColors.BgDark, Color(0xFF060B16)),
                ),
            )
            .consumeClicks()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Top bar
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = {
                castController.stopAndDisconnect()
                onClose()
            }) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBackIos, contentDescription = "Volver", tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Icon(
                if (state.connectedDevice != null) Icons.Rounded.CastConnected else Icons.Rounded.Cast,
                contentDescription = null,
                tint = Color(0xFF38BDF8),
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = state.connectedDevice?.name ?: BroI18n.tr("Enviar a TV", "Cast to TV", "Diffuser sur TV"),
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (state.connectedDevice == null) {
                if (state.scanning) {
                    CircularProgressIndicator(color = Color(0xFF38BDF8), strokeWidth = 2.5.dp, modifier = Modifier.padding(10.dp).size(20.dp))
                } else {
                    IconButton(onClick = { castController.startDiscovery() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Buscar TVs", tint = Color(0xFF38BDF8))
                    }
                }
            }
        }

        if (state.connectedDevice == null) {
            DevicePickerBody(
                state = state,
                media = media,
                onSelect = { dev -> castController.castTo(dev, media, userAgent, isIncognito) },
                onRescan = { castController.startDiscovery() },
                modifier = Modifier.weight(1f),
            )
        } else {
            RemoteControlBody(
                state = state,
                media = media,
                onTogglePlayPause = { castController.togglePlayPause() },
                onSkipBy = { castController.skipBy(it) },
                onSeekTo = { castController.seekTo(it) },
                onSetVolume = { castController.setVolume(it) },
                onToggleMute = { castController.toggleMute() },
                onDisconnect = { castController.stopAndDisconnect() },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun DevicePickerBody(
    state: TvCastUiState,
    media: DetectedMedia,
    onSelect: (TvDevice) -> Unit,
    onRescan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        // Video pill preview
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(BroColors.SurfaceDark)
                .border(1.dp, BroColors.DockBorder, RoundedCornerShape(16.dp))
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(11.dp)).background(Color(0xFF38BDF8).copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Tv, null, tint = Color(0xFF38BDF8), modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(media.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOf(media.extension, media.quality).filter { it.isNotBlank() }.joinToString(" · "),
                    color = BroColors.TextMuted,
                    fontSize = 12.sp,
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        Text(
            text = BroI18n.tr("Dispositivos en tu Wi-Fi (Chromecast y DLNA)", "Devices on your Wi-Fi (Chromecast & DLNA)", "Appareils sur votre Wi-Fi (Chromecast et DLNA)"),
            color = BroColors.TextMuted,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(8.dp))

        if (state.errorMessage.isNotBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0x33EF4444))
                    .border(1.dp, Color(0x88EF4444), RoundedCornerShape(14.dp))
                    .padding(12.dp),
            ) {
                Text(state.errorMessage, color = Color(0xFFFCA5A5), fontSize = 12.5.sp)
            }
        }

        if (state.devices.isEmpty()) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                    if (state.scanning) {
                        CircularProgressIndicator(color = Color(0xFF38BDF8), strokeWidth = 3.dp)
                        Spacer(Modifier.height(14.dp))
                        Text(
                            BroI18n.tr("Buscando Chromecast y Smart TVs...", "Searching for Chromecast & Smart TVs...", "Recherche de Chromecast et Smart TV..."),
                            color = Color.White,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    } else {
                        Icon(Icons.Rounded.Tv, null, tint = BroColors.TextMuted, modifier = Modifier.size(44.dp))
                        Spacer(Modifier.height(10.dp))
                        Text(
                            BroI18n.tr(
                                "No se encontraron TVs.\nAsegúrate de estar en el mismo Wi-Fi que tu Chromecast o Sony Bravia.",
                                "No TVs found.\nMake sure you are on the same Wi-Fi as your Chromecast or Smart TV.",
                                "Aucune TV trouvée.\nVérifiez que vous êtes sur le même Wi-Fi.",
                            ),
                            color = BroColors.TextMuted,
                            fontSize = 13.5.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 19.sp,
                        )
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = onRescan,
                            colors = ButtonDefaults.buttonColors(containerColor = BroColors.AccentBlue),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Rounded.Refresh, null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(BroI18n.tr("Buscar de nuevo", "Scan again", "Rechercher"), color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                items(state.devices, key = { it.id }) { dev ->
                    val isCast = dev.protocol == TvProtocol.GOOGLE_CAST
                    val badgeColor = if (isCast) Color(0xFF38BDF8) else Color(0xFF34D399)
                    val badgeText = if (isCast) "Chromecast" else "DLNA"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(BroColors.SurfaceDark)
                            .border(1.dp, BroColors.DockBorder, RoundedCornerShape(18.dp))
                            .clickable { onSelect(dev) }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(badgeColor.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(if (isCast) Icons.Rounded.Cast else Icons.Rounded.Tv, null, tint = badgeColor, modifier = Modifier.size(22.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(dev.name, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(3.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(badgeColor.copy(alpha = 0.18f))
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            ) {
                                Text(badgeText, color = badgeColor, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RemoteControlBody(
    state: TvCastUiState,
    media: DetectedMedia,
    onTogglePlayPause: () -> Unit,
    onSkipBy: (Long) -> Unit,
    onSeekTo: (Long) -> Unit,
    onSetVolume: (Int) -> Unit,
    onToggleMute: () -> Unit,
    onDisconnect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var draggingSeek by remember { mutableStateOf(false) }
    var dragSeekFrac by remember { mutableFloatStateOf(0f) }
    val shownFrac = if (draggingSeek) {
        dragSeekFrac
    } else if (state.durationMs > 0L) {
        (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f)
    } else 0f

    val statusText = when {
        state.connecting -> BroI18n.tr("Conectando con la TV...", "Connecting to TV...", "Connexion à la TV...")
        state.isBuffering -> BroI18n.tr("Cargando en TV...", "Buffering on TV...", "Chargement sur TV...")
        state.isPlaying -> BroI18n.tr("Reproduciendo en TV", "Playing on TV", "Lecture sur TV")
        else -> BroI18n.tr("En pausa", "Paused", "En pause")
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Now playing card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(BroColors.SurfaceDark)
                .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.35f), RoundedCornerShape(22.dp))
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF38BDF8).copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                if (state.connecting || state.isBuffering) {
                    CircularProgressIndicator(color = Color(0xFF38BDF8), strokeWidth = 3.dp, modifier = Modifier.size(28.dp))
                } else {
                    Icon(Icons.Rounded.Tv, null, tint = Color(0xFF38BDF8), modifier = Modifier.size(30.dp))
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = media.name,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(statusText, color = Color(0xFF38BDF8), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            if (state.proxyActive) {
                Spacer(Modifier.height(4.dp))
                Text(
                    BroI18n.tr("Proxy Wi-Fi activo · No cierres Navegador Bro", "Wi-Fi proxy active · Keep Bro Browser open", "Proxy Wi-Fi actif · Gardez Bro ouvert"),
                    color = BroColors.TextMuted,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        // Seek timeline
        Column(modifier = Modifier.fillMaxWidth()) {
            Slider(
                value = shownFrac,
                onValueChange = { draggingSeek = true; dragSeekFrac = it },
                onValueChangeFinished = {
                    if (state.durationMs > 0L) onSeekTo((dragSeekFrac * state.durationMs).toLong())
                    draggingSeek = false
                },
                enabled = state.durationMs > 0L,
                colors = SliderDefaults.colors(
                    thumbColor = Color(0xFF38BDF8),
                    activeTrackColor = Color(0xFF38BDF8),
                    inactiveTrackColor = Color(0x33FFFFFF),
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    formatMediaTime(if (draggingSeek) (dragSeekFrac * state.durationMs).toLong() else state.positionMs),
                    color = BroColors.TextMuted,
                    fontSize = 12.sp,
                )
                Text(
                    if (state.durationMs > 0L) formatMediaTime(state.durationMs) else "--:--",
                    color = BroColors.TextMuted,
                    fontSize = 12.sp,
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        // Main remote playback controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RemoteCircleBtn(Icons.Rounded.Replay30, "-30s", size = 46.dp) { onSkipBy(-30_000L) }
            RemoteCircleBtn(Icons.Rounded.Replay10, "-10s", size = 50.dp) { onSkipBy(-10_000L) }
            Box(
                modifier = Modifier
                    .size(74.dp)
                    .shadow(12.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Color(0xFF38BDF8))
                    .clickable(onClick = onTogglePlayPause),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Play/Pause",
                    tint = Color(0xFF06111F),
                    modifier = Modifier.size(38.dp),
                )
            }
            RemoteCircleBtn(Icons.Rounded.Forward10, "+10s", size = 50.dp) { onSkipBy(10_000L) }
            RemoteCircleBtn(Icons.Rounded.Forward30, "+30s", size = 46.dp) { onSkipBy(30_000L) }
        }

        Spacer(Modifier.height(24.dp))

        // TV Volume control card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(BroColors.SurfaceDark)
                .border(1.dp, BroColors.DockBorder, RoundedCornerShape(20.dp))
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Icon(
                    if (state.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = null,
                    tint = if (state.isMuted) Color(0xFFF87171) else Color(0xFF38BDF8),
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    BroI18n.tr("Volumen de la TV", "TV Volume", "Volume TV"),
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Text("${state.volume}%", color = Color(0xFF38BDF8), fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RemoteCircleBtn(Icons.Rounded.Remove, "Vol-", size = 38.dp) { onSetVolume(state.volume - 5) }
                Slider(
                    value = state.volume / 100f,
                    onValueChange = { onSetVolume((it * 100f).toInt()) },
                    colors = SliderDefaults.colors(
                        thumbColor = Color(0xFF38BDF8),
                        activeTrackColor = Color(0xFF38BDF8),
                        inactiveTrackColor = Color(0x33FFFFFF),
                    ),
                    modifier = Modifier.weight(1f),
                )
                RemoteCircleBtn(Icons.Rounded.Add, "Vol+", size = 38.dp) { onSetVolume(state.volume + 5) }
                RemoteCircleBtn(
                    if (state.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    "Mute",
                    size = 38.dp,
                    tint = if (state.isMuted) Color(0xFFF87171) else Color.White,
                ) { onToggleMute() }
            }
        }

        Spacer(Modifier.height(20.dp))

        // Stop & disconnect button
        Button(
            onClick = onDisconnect,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0x33EF4444)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .border(1.dp, Color(0x88EF4444), RoundedCornerShape(16.dp)),
        ) {
            Icon(Icons.Rounded.Stop, null, tint = Color(0xFFF87171), modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                BroI18n.tr("Detener y desconectar TV", "Stop & disconnect TV", "Arrêter et déconnecter"),
                color = Color(0xFFFCA5A5),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun RemoteCircleBtn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    desc: String,
    size: androidx.compose.ui.unit.Dp,
    tint: Color = Color.White,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(BroColors.DrawerSurface)
            .border(1.dp, BroColors.DockBorder, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = desc, tint = tint, modifier = Modifier.size(size * 0.52f))
    }
}
