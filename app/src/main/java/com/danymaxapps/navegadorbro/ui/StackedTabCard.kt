package com.danymaxapps.navegadorbro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import coil.compose.SubcomposeAsyncImage
import com.danymaxapps.navegadorbro.R
import com.danymaxapps.navegadorbro.browser.BrowserTab
import com.danymaxapps.navegadorbro.i18n.BroI18n
import com.danymaxapps.navegadorbro.theme.BroColors
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun StackedTabCard(
    tab: BrowserTab,
    active: Boolean,
    tint: Color,
    onTap: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var dragX by remember(tab.id) { mutableFloatStateOf(0f) }
    val animatedDragX by androidx.compose.animation.core.animateFloatAsState(targetValue = dragX, label = "tabDrag")
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val currentOnClose by rememberUpdatedState(onClose)
    val swipeThresholdPx = with(LocalDensity.current) { 110.dp.toPx() }
    val shape = RoundedCornerShape(24.dp)
    val effectiveTint = when {
        tab.isBroAi -> Color(0xFF6366F1)
        tab.isIncognito -> Color(0xFF7E22CE)
        else -> tint
    }
    val cardColor = lerp(BroColors.SurfaceDark, effectiveTint, 0.36f)
    val borderColor = when {
        active && tab.isBroAi -> Color(0xFF818CF8)
        active && tab.isIncognito -> Color(0xFFC084FC)
        active -> BroColors.AccentBlue
        tab.isBroAi -> Color(0x99818CF8)
        tab.isIncognito -> Color(0x99A855F7)
        else -> Color(0x44FFFFFF)
    }

    Column(
        modifier = modifier
            .offset { IntOffset(animatedDragX.roundToInt(), 0) }
            .shadow(12.dp, shape)
            .clip(shape)
            .background(cardColor)
            .border(if (active) 2.2.dp else 1.2.dp, borderColor, shape)
            .pointerInput(tab.id, swipeThresholdPx) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { _, dx -> dragX += dx },
                    onDragEnd = {
                        if (abs(dragX) > swipeThresholdPx) {
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                            currentOnClose()
                        } else {
                            dragX = 0f
                        }
                    },
                    onDragCancel = { dragX = 0f },
                )
            }
            .clickable(onClick = onTap),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TabFavicon(tab, effectiveTint, 22.dp)
            Spacer(Modifier.width(10.dp))
            Text(
                text = tab.title.ifBlank { tab.host.ifBlank { tab.url } },
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (tab.isBroAi) {
                Text(
                    text = "AI",
                    color = Color(0xFFE0E7FF),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0x666366F1))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                )
            } else if (tab.isIncognito) {
                Text(
                    text = BroI18n.tr("Incógnito", "Incognito", "Privé"),
                    color = Color(0xFFE9D5FF),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0x66A855F7))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            IconButton(onClick = onClose, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = BroI18n.tr("Cerrar", "Close", "Fermer"), tint = Color(0xCCFFFFFF), modifier = Modifier.size(18.dp))
            }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(start = 8.dp, end = 8.dp, bottom = 8.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF0B1324)),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 16.dp)) {
                TabFavicon(tab, effectiveTint, 42.dp)
                Spacer(Modifier.height(10.dp))
                Text(
                    if (tab.isBroAi) "Bro AI" else tab.host.ifBlank { tab.url },
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (tab.isBroAi) BroI18n.tr("Asistente IA · Navegador Bro", "AI Assistant · Bro Browser", "Assistant IA · Navigateur Bro") else tab.url,
                    color = BroColors.TextMuted,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun TabFavicon(tab: BrowserTab, tint: Color, size: Dp) {
    if (tab.isBroAi) {
        Image(
            painter = painterResource(R.drawable.ic_bro_ai_app),
            contentDescription = "Bro AI",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(size * 0.28f)),
        )
        return
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.3f))
            .background(Color.White)
            .padding(size * 0.14f),
        contentAlignment = Alignment.Center,
    ) {
        if (tab.faviconUrl.isNotEmpty()) {
            SubcomposeAsyncImage(
                model = tab.faviconUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                error = { Icon(Icons.Rounded.Language, null, tint = tint) },
            )
        } else {
            Icon(Icons.Rounded.Language, null, tint = tint)
        }
    }
}
