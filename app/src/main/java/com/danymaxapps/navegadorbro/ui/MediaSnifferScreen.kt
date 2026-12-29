package com.danymaxapps.navegadorbro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.danymaxapps.navegadorbro.browser.DetectedMedia
import com.danymaxapps.navegadorbro.browser.MediaKind
import com.danymaxapps.navegadorbro.i18n.BroI18n
import com.danymaxapps.navegadorbro.theme.BroColors
import kotlinx.coroutines.delay

@Composable
fun MediaSnifferScreen(
    items: List<DetectedMedia>,
    userAgent: String,
    isIncognito: Boolean = false,
    pagePosterUrl: String = "",
    onBack: () -> Unit,
    onRescan: () -> Unit,
    onDownload: (DetectedMedia) -> Unit,
) {
    var filter by remember { mutableStateOf<MediaKind?>(null) }
    var previewMedia by remember { mutableStateOf<DetectedMedia?>(null) }
    var scanNonce by remember { mutableIntStateOf(0) }
    var scanning by remember { mutableStateOf(true) }

    LaunchedEffect(scanNonce) {
        scanning = true
        onRescan()
        delay(650L)
        scanning = false
    }
    LaunchedEffect(items.size) {
        if (items.isNotEmpty()) scanning = false
    }

    val filtered = remember(items, filter) {
        if (filter == null) items else items.filter { it.kind == filter }
    }
    val videos = items.count { it.kind == MediaKind.VIDEO }
    val images = items.count { it.kind == MediaKind.IMAGE }
    val audios = items.count { it.kind == MediaKind.AUDIO }

    Box(modifier = Modifier.fillMaxSize().consumeClicks()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(BroColors.BgDark)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = BroI18n.tr("Volver", "Back", "Retour"),
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Text("${BroI18n.tr("Medios", "Media", "Médias")} (${items.size})", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.weight(1f))
                if (scanning) {
                    CircularProgressIndicator(
                        color = BroColors.AccentCyan,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.padding(10.dp).size(20.dp),
                    )
                } else {
                    IconButton(onClick = { scanNonce++ }) {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = BroI18n.tr("Volver a escanear", "Rescan", "Réanalyser"),
                            tint = BroColors.AccentCyan,
                        )
                    }
                }
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val chips = listOf(
                    null to "${BroI18n.tr("Todos", "All", "Tous")} (${items.size})",
                    MediaKind.VIDEO to "${BroI18n.tr("Videos", "Videos", "Vidéos")} ($videos)",
                    MediaKind.IMAGE to "${BroI18n.tr("Fotos", "Photos", "Photos")} ($images)",
                    MediaKind.AUDIO to "Audio ($audios)",
                )
                items(chips) { (kind, label) ->
                    FilterChip(
                        selected = filter == kind,
                        onClick = { filter = kind },
                        label = { Text(label, fontSize = 12.5.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BroColors.AccentBlue,
                            selectedLabelColor = Color.White,
                            containerColor = BroColors.DrawerSurface,
                            labelColor = Color.White,
                        ),
                    )
                }
            }
            if (filtered.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (scanning && items.isEmpty()) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = BroColors.AccentCyan, strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.height(10.dp))
                            Text(
                                BroI18n.tr("Buscando medios en la página...", "Scanning page for media...", "Recherche de médias..."),
                                color = BroColors.TextMuted,
                                fontSize = 13.5.sp,
                            )
                        }
                    } else {
                        Text(
                            BroI18n.tr("No hay archivos en esta categoría", "No files in this category", "Aucun fichier dans cette catégorie"),
                            color = BroColors.TextMuted,
                            fontSize = 14.sp,
                        )
                    }
                }
            } else {
                val pageFallbackThumb = remember(items, pagePosterUrl) {
                    pagePosterUrl.ifBlank { items.firstOrNull { it.thumbnailUrl.isNotBlank() }?.thumbnailUrl.orEmpty() }
                }
                LazyColumn(
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    items(filtered, key = { it.url }) { media ->
                        MediaRowCard(
                            media = media,
                            userAgent = userAgent,
                            isIncognito = isIncognito,
                            fallbackThumbUrl = pageFallbackThumb,
                            onPreview = { previewMedia = media },
                            onDownload = { onDownload(media) },
                        )
                    }
                }
            }
        }

        previewMedia?.let { selected ->
            MediaPreviewOverlay(
                media = selected,
                userAgent = userAgent,
                isIncognito = isIncognito,
                onDismiss = { previewMedia = null },
                onDownload = { onDownload(selected) },
            )
        }
    }
}

@Composable
private fun MediaRowCard(
    media: DetectedMedia,
    userAgent: String,
    isIncognito: Boolean,
    fallbackThumbUrl: String,
    onPreview: () -> Unit,
    onDownload: () -> Unit,
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val shape = RoundedCornerShape(18.dp)
    val accent = when (media.kind) {
        MediaKind.VIDEO -> Color(0xFFA78BFA)
        MediaKind.AUDIO -> Color(0xFFF472B6)
        MediaKind.IMAGE -> Color(0xFF34D399)
    }

    var loadedQuality by remember(media.url) { mutableStateOf("") }
    val displayQuality = media.quality.ifBlank { loadedQuality }

    var videoFrame by remember(media.url) {
        mutableStateOf(
            if (media.kind == MediaKind.VIDEO) com.danymaxapps.navegadorbro.browser.VideoThumbnailLoader.cached(media.url) else null,
        )
    }
    androidx.compose.runtime.LaunchedEffect(media.url, media.thumbnailUrl) {
        if (media.kind == MediaKind.VIDEO && media.thumbnailUrl.isBlank() && videoFrame == null) {
            videoFrame = com.danymaxapps.navegadorbro.browser.VideoThumbnailLoader.loadFrame(ctx, media, userAgent, isIncognito)
        }
    }

    val thumbModifier = if (media.kind == MediaKind.VIDEO) {
        Modifier.width(72.dp).height(48.dp)
    } else {
        Modifier.size(48.dp)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(BroColors.SurfaceDark)
            .border(1.dp, BroColors.DockBorder, shape)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = thumbModifier.clip(RoundedCornerShape(12.dp)).background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            when (media.kind) {
                MediaKind.IMAGE -> {
                    SubcomposeAsyncImage(
                        model = media.url,
                        contentDescription = media.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        onSuccess = { state ->
                            if (media.quality.isBlank()) {
                                val d = state.result.drawable
                                if (d.intrinsicWidth > 0 && d.intrinsicHeight > 0) {
                                    loadedQuality = "${d.intrinsicWidth}×${d.intrinsicHeight}"
                                }
                            }
                        },
                        error = { Icon(Icons.Rounded.Image, null, tint = accent) },
                    )
                }
                MediaKind.VIDEO -> {
                    val remoteThumb = media.thumbnailUrl.ifBlank { if (videoFrame == null) fallbackThumbUrl else "" }
                    val bmp = videoFrame
                    if (bmp != null) {
                        androidx.compose.foundation.Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = media.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else if (remoteThumb.isNotBlank()) {
                        val req = remember(remoteThumb, userAgent, media.referer) {
                            coil.request.ImageRequest.Builder(ctx)
                                .data(remoteThumb)
                                .apply {
                                    if (userAgent.isNotBlank()) addHeader("User-Agent", userAgent)
                                    if (media.referer.isNotBlank()) addHeader("Referer", media.referer)
                                }
                                .crossfade(true)
                                .build()
                        }
                        SubcomposeAsyncImage(
                            model = req,
                            contentDescription = media.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                            error = { Icon(Icons.Rounded.Movie, null, tint = accent, modifier = Modifier.size(24.dp)) },
                        )
                    } else {
                        Icon(Icons.Rounded.Movie, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
                    }
                    if (bmp != null || remoteThumb.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(3.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(Color(0xB3000000))
                                .padding(horizontal = 4.dp, vertical = 1.dp),
                        ) {
                            Text("▶", color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                MediaKind.AUDIO -> {
                    Icon(Icons.Rounded.Audiotrack, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(media.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (media.subtitle.isNotBlank()) {
                Text(media.subtitle, color = BroColors.TextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                MetaChip(media.extension, accent)
                if (media.kind != MediaKind.AUDIO && displayQuality.isNotBlank()) {
                    MetaChip(displayQuality, Color(0xFF22D3EE))
                }
            }
        }
        IconButton(onClick = onPreview, modifier = Modifier.size(42.dp)) {
            Icon(
                Icons.Rounded.Visibility,
                contentDescription = BroI18n.tr("Vista previa", "Preview", "Aperçu"),
                tint = Color(0xFFB7C5E3),
                modifier = Modifier.size(21.dp),
            )
        }
        IconButton(onClick = onDownload, modifier = Modifier.size(42.dp)) {
            Icon(
                Icons.Rounded.Download,
                contentDescription = BroI18n.tr("Descargar", "Download", "Télécharger"),
                tint = BroColors.AccentCyan,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun MetaChip(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.18f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(text, color = color, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
    }
}
