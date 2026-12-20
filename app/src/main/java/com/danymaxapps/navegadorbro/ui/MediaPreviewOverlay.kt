package com.danymaxapps.navegadorbro.ui

import android.view.TextureView
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import coil.compose.SubcomposeAsyncImage
import com.danymaxapps.navegadorbro.browser.DetectedMedia
import com.danymaxapps.navegadorbro.browser.MediaKind
import com.danymaxapps.navegadorbro.browser.createPreviewPlayer
import com.danymaxapps.navegadorbro.browser.formatMediaTime
import com.danymaxapps.navegadorbro.i18n.BroI18n
import com.danymaxapps.navegadorbro.theme.BroColors
import kotlinx.coroutines.delay

@Composable
fun MediaPreviewOverlay(
    media: DetectedMedia,
    userAgent: String,
    isIncognito: Boolean = false,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
) {
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isPlayable = media.kind == MediaKind.VIDEO || media.kind == MediaKind.AUDIO
    var fullscreen by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }
    var showTvRemote by remember { mutableStateOf(false) }

    val player = remember(media.url, isIncognito) {
        if (isPlayable) createPreviewPlayer(ctx, media, userAgent, isIncognito) else null
    }
    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(isPlayable) }
    var videoAspect by remember(media.url) { mutableFloatStateOf(16f / 9f) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var dragging by remember { mutableStateOf(false) }
    var dragFrac by remember { mutableFloatStateOf(0f) }

    BackHandler(enabled = true) {
        if (fullscreen) fullscreen = false else onDismiss()
    }

    DisposableEffect(lifecycleOwner, player) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                player?.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = state == Player.STATE_BUFFERING
                if (player != null && player.duration > 0L) durationMs = player.duration
            }
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    videoAspect = (videoSize.width.toFloat() * videoSize.pixelWidthHeightRatio / videoSize.height)
                        .coerceIn(0.4f, 3f)
                }
            }
        }
        player?.addListener(listener)
        onDispose {
            player?.removeListener(listener)
            player?.release()
        }
    }

    LaunchedEffect(player) {
        while (player != null) {
            if (!dragging) {
                positionMs = player.currentPosition.coerceAtLeast(0L)
                if (player.duration > 0L) durationMs = player.duration
            }
            delay(400L)
        }
    }

    val mediaBody: @Composable (Modifier) -> Unit = { mod ->
        Box(
            modifier = mod
                .background(Color.Black)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { if (fullscreen) showControls = !showControls },
            contentAlignment = Alignment.Center,
        ) {
            when (media.kind) {
                MediaKind.VIDEO -> {
                    player?.let { exo ->
                        AndroidView(
                            modifier = Modifier.aspectRatio(videoAspect),
                            factory = { c ->
                                TextureView(c).apply {
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                    )
                                    exo.setVideoTextureView(this)
                                }
                            },
                        )
                    }
                    if (isBuffering) CircularProgressIndicator(color = Color(0xFF22D3EE), strokeWidth = 3.dp)
                }
                MediaKind.AUDIO -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                        Icon(Icons.Rounded.Audiotrack, null, tint = Color(0xFFF472B6), modifier = Modifier.size(56.dp))
                        Spacer(Modifier.height(8.dp))
                        Text(
                            if (isBuffering) BroI18n.tr("Cargando audio...", "Loading audio...", "Chargement audio...") else media.name,
                            color = Color.White,
                            fontSize = 14.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                MediaKind.IMAGE -> {
                    SubcomposeAsyncImage(
                        model = media.url,
                        contentDescription = media.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                        error = { Icon(Icons.Rounded.Image, null, tint = Color(0xFF34D399), modifier = Modifier.size(48.dp)) },
                    )
                }
            }
        }
    }

    val topHeader: @Composable (Modifier) -> Unit = { mod ->
        Row(
            modifier = mod.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(media.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            IconButton(onClick = {
                player?.pause()
                fullscreen = false
                showTvRemote = true
            }) {
                Icon(Icons.Rounded.Cast, contentDescription = BroI18n.tr("Enviar a TV", "Cast to TV", "Diffuser sur TV"), tint = Color(0xFF38BDF8))
            }
            IconButton(onClick = { fullscreen = !fullscreen; showControls = true }) {
                Icon(if (fullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen, contentDescription = "Pantalla completa", tint = Color.White)
            }
            IconButton(onClick = onDownload) {
                Icon(Icons.Rounded.Download, contentDescription = "Descargar", tint = Color(0xFF22D3EE))
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "Cerrar", tint = Color.White)
            }
        }
    }

    val playbackBar: @Composable (Modifier) -> Unit = { mod ->
        if (isPlayable && player != null) {
            val shownFrac = if (dragging) dragFrac else if (durationMs > 0L) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
            Column(modifier = mod.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
                Slider(
                    value = shownFrac,
                    onValueChange = { dragging = true; dragFrac = it },
                    onValueChangeFinished = {
                        if (durationMs > 0L) player.seekTo((dragFrac * durationMs).toLong())
                        dragging = false
                    },
                    colors = SliderDefaults.colors(thumbColor = Color(0xFF22D3EE), activeTrackColor = Color(0xFF22D3EE)),
                    modifier = Modifier.fillMaxWidth().height(28.dp),
                )
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(formatMediaTime(if (dragging) (dragFrac * durationMs).toLong() else positionMs), color = BroColors.TextMuted, fontSize = 11.5.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { player.seekTo((player.currentPosition - 10_000L).coerceAtLeast(0L)) }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Rounded.Replay10, contentDescription = "-10s", tint = Color.White)
                        }
                        IconButton(onClick = { if (player.isPlaying) player.pause() else player.play() }, modifier = Modifier.size(40.dp)) {
                            Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = "Reproducir", tint = Color(0xFF22D3EE), modifier = Modifier.size(28.dp))
                        }
                        IconButton(onClick = { player.seekTo(player.currentPosition + 10_000L) }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Rounded.Forward10, contentDescription = "+10s", tint = Color.White)
                        }
                    }
                    Text(if (durationMs > 0L) formatMediaTime(durationMs) else "--:--", color = BroColors.TextMuted, fontSize = 11.5.sp)
                }
            }
        }
    }

    if (showTvRemote) {
        TvRemoteScreen(
            media = media,
            userAgent = userAgent,
            isIncognito = isIncognito,
            onClose = { showTvRemote = false },
        )
    } else if (fullscreen) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            mediaBody(Modifier.fillMaxSize())
            if (showControls) {
                topHeader(Modifier.align(Alignment.TopCenter).background(Color(0xAA000000)).statusBarsPadding())
                playbackBar(Modifier.align(Alignment.BottomCenter).background(Color(0xAA000000)).navigationBarsPadding())
            }
        }
    } else {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xB8000000))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            val shape = RoundedCornerShape(22.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .clip(shape)
                    .background(BroColors.SurfaceDark)
                    .border(1.dp, BroColors.DockBorder, shape)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
            ) {
                topHeader(Modifier)
                val bodyMod = if (media.kind == MediaKind.AUDIO) {
                    Modifier.fillMaxWidth().height(150.dp)
                } else {
                    Modifier.fillMaxWidth().weight(1f, fill = false).aspectRatio(16f / 10f)
                }
                mediaBody(bodyMod)
                playbackBar(Modifier)
            }
        }
    }
}
