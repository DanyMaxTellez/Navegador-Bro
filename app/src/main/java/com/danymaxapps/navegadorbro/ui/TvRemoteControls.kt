package com.danymaxapps.navegadorbro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Forward30
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Replay30
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danymaxapps.navegadorbro.browser.DetectedMedia
import com.danymaxapps.navegadorbro.browser.formatMediaTime
import com.danymaxapps.navegadorbro.cast.TvCastUiState
import com.danymaxapps.navegadorbro.i18n.BroI18n
import com.danymaxapps.navegadorbro.theme.BroColors

@Composable
internal fun RemoteControlBody(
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
    val haptic = LocalHapticFeedback.current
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
        if (state.errorMessage.isNotBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0x33EF4444))
                    .border(1.dp, Color(0x88EF4444), RoundedCornerShape(14.dp))
                    .padding(12.dp),
            ) {
                Text(state.errorMessage, color = Color(0xFFFCA5A5), fontSize = 12.5.sp)
            }
        }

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
            RemoteCircleBtn(Icons.Rounded.Replay30, BroI18n.tr("Retroceder 30 s", "Rewind 30s", "Reculer 30s"), size = 46.dp) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSkipBy(-30_000L)
            }
            RemoteCircleBtn(Icons.Rounded.Replay10, BroI18n.tr("Retroceder 10 s", "Rewind 10s", "Reculer 10s"), size = 50.dp) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSkipBy(-10_000L)
            }
            Box(
                modifier = Modifier
                    .size(74.dp)
                    .shadow(12.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Color(0xFF38BDF8))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onTogglePlayPause()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (state.isPlaying) BroI18n.tr("Pausar", "Pause", "Pause") else BroI18n.tr("Reproducir", "Play", "Lire"),
                    tint = Color(0xFF06111F),
                    modifier = Modifier.size(38.dp),
                )
            }
            RemoteCircleBtn(Icons.Rounded.Forward10, BroI18n.tr("Adelantar 10 s", "Forward 10s", "Avancer 10s"), size = 50.dp) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSkipBy(10_000L)
            }
            RemoteCircleBtn(Icons.Rounded.Forward30, BroI18n.tr("Adelantar 30 s", "Forward 30s", "Avancer 30s"), size = 46.dp) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSkipBy(30_000L)
            }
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
                    tint = if (state.isMuted) BroColors.DangerRed else Color(0xFF38BDF8),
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
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                RemoteCircleBtn(Icons.Rounded.Remove, BroI18n.tr("Bajar volumen", "Volume down", "Baisser le volume"), size = 44.dp) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSetVolume(state.volume - 5)
                }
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
                RemoteCircleBtn(Icons.Rounded.Add, BroI18n.tr("Subir volumen", "Volume up", "Monter le volume"), size = 44.dp) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSetVolume(state.volume + 5)
                }
                RemoteCircleBtn(
                    if (state.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    if (state.isMuted) BroI18n.tr("Activar sonido", "Unmute", "Réactiver le son") else BroI18n.tr("Silenciar", "Mute", "Muet"),
                    size = 44.dp,
                    tint = if (state.isMuted) BroColors.DangerRed else Color.White,
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleMute()
                }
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
                .heightIn(min = 48.dp)
                .border(1.dp, Color(0x88EF4444), RoundedCornerShape(16.dp)),
        ) {
            Icon(Icons.Rounded.Stop, null, tint = BroColors.DangerRed, modifier = Modifier.size(20.dp))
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
