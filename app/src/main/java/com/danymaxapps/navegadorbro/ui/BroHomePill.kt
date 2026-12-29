package com.danymaxapps.navegadorbro.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danymaxapps.navegadorbro.downloads.DownloadItem
import com.danymaxapps.navegadorbro.i18n.BroI18n

/**
 * Interactive Bro Pill positioned 6dp above the Home Dock (exact Launcher Bro dimensions).
 * - Collapsed: ultra-compact capsule ("Bro Pill" when idle, or live download % / TTS indicator).
 * - Expanded: reveals live download/TTS card (if active) + 2 rows of quick browser actions.
 */
@Composable
fun BroHomePill(
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onCollapse: () -> Unit,
    activeDownload: DownloadItem?,
    activeDownloadsCount: Int,
    incognitoMode: Boolean,
    shieldEnabled: Boolean,
    isTtsSpeaking: Boolean,
    onStopTts: () -> Unit,
    onPauseDownload: (String) -> Unit,
    onResumeDownload: (String) -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenHistory: () -> Unit,
    onToggleIncognito: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenShield: () -> Unit,
    onOpenBroAi: () -> Unit,
    onOpenWallpaper: () -> Unit,
    onBurnSession: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedContent(
        targetState = expanded,
        transitionSpec = {
            (fadeIn(tween(180)) + scaleIn(initialScale = 0.92f, animationSpec = tween(180)))
                .togetherWith(fadeOut(tween(140)) + scaleOut(targetScale = 0.92f, animationSpec = tween(140)))
        },
        contentAlignment = Alignment.BottomCenter,
        label = "bro_home_pill",
        modifier = modifier,
    ) { isExpanded ->
        if (!isExpanded) {
            CollapsedBroPill(
                activeDownload = activeDownload,
                incognitoMode = incognitoMode,
                isTtsSpeaking = isTtsSpeaking,
                onClick = onToggleExpanded,
            )
        } else {
            ExpandedBroPillCard(
                activeDownload = activeDownload,
                activeDownloadsCount = activeDownloadsCount,
                incognitoMode = incognitoMode,
                shieldEnabled = shieldEnabled,
                isTtsSpeaking = isTtsSpeaking,
                onCollapse = onCollapse,
                onStopTts = onStopTts,
                onPauseDownload = onPauseDownload,
                onResumeDownload = onResumeDownload,
                onOpenDownloads = { onCollapse(); onOpenDownloads() },
                onOpenHistory = { onCollapse(); onOpenHistory() },
                onToggleIncognito = { onToggleIncognito() },
                onOpenSettings = { onCollapse(); onOpenSettings() },
                onOpenShield = { onCollapse(); onOpenShield() },
                onOpenBroAi = { onCollapse(); onOpenBroAi() },
                onOpenWallpaper = { onCollapse(); onOpenWallpaper() },
                onBurnSession = { onCollapse(); onBurnSession() },
            )
        }
    }
}

@Composable
private fun CollapsedBroPill(
    activeDownload: DownloadItem?,
    incognitoMode: Boolean,
    isTtsSpeaking: Boolean,
    onClick: () -> Unit,
) {
    val isLargeScreen = LocalConfiguration.current.screenWidthDp >= 600
    val pillHeight = if (isLargeScreen) 24.dp else 20.dp
    val pillRadius = if (isLargeScreen) 12.dp else 10.dp
    val minW = if (isLargeScreen) 44.dp else 36.dp
    val maxW = if (isLargeScreen) 184.dp else 140.dp
    val padStart = if (isLargeScreen) 8.dp else 6.dp
    val padEnd = if (isLargeScreen) 10.dp else 8.dp
    val iconSize = if (isLargeScreen) 18.dp else 16.dp
    val iconGap = if (isLargeScreen) 5.dp else 4.dp
    val textSize = if (isLargeScreen) 13.sp else 12.sp
    val textMaxW = if (isLargeScreen) 128.dp else 86.dp

    val pillShape = RoundedCornerShape(pillRadius)
    val borderBrush = when {
        activeDownload != null -> Brush.horizontalGradient(listOf(Color(0xFF38BDF8), Color(0xFF22C55E)))
        isTtsSpeaking -> Brush.horizontalGradient(listOf(Color(0xFF38BDF8), Color(0xFFA855F7)))
        incognitoMode -> Brush.horizontalGradient(listOf(Color(0xFFA855F7), Color(0xFFEC4899)))
        else -> Brush.horizontalGradient(listOf(Color(0xAA38BDF8), Color(0xAA818CF8)))
    }

    val liveIcon: Pair<ImageVector, Color>? = when {
        activeDownload != null -> Icons.Rounded.Download to Color(0xFF38BDF8)
        isTtsSpeaking -> Icons.AutoMirrored.Rounded.VolumeUp to Color(0xFFC084FC)
        else -> null
    }
    val label = when {
        activeDownload != null -> if (activeDownload.totalBytes > 0L) "${(activeDownload.progress * 100).toInt()}%" else "..."
        isTtsSpeaking -> BroI18n.tr("Leyendo", "Reading", "Lecture")
        incognitoMode -> BroI18n.tr("Incógnito", "Incognito", "Privé")
        else -> "Bro Pill"
    }

    Row(
        modifier = Modifier
            .height(pillHeight)
            .widthIn(min = minW, max = maxW)
            .shadow(8.dp, pillShape)
            .clip(pillShape)
            .background(Color(0xD9111B2E))
            .border(1.dp, borderBrush, pillShape)
            .clickable(onClick = onClick)
            .padding(
                start = if (liveIcon != null) padStart else padEnd,
                end = padEnd,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (liveIcon != null) {
            Icon(
                imageVector = liveIcon.first,
                contentDescription = label,
                tint = liveIcon.second,
                modifier = Modifier.size(iconSize),
            )
            Spacer(Modifier.width(iconGap))
        }
        Text(
            text = label,
            color = Color.White,
            fontSize = textSize,
            lineHeight = textSize,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .widthIn(max = textMaxW)
                .basicMarquee(iterations = Int.MAX_VALUE),
        )
    }
}

