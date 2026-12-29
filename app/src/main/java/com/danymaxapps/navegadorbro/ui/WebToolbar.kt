package com.danymaxapps.navegadorbro.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.danymaxapps.navegadorbro.i18n.BroI18n
import com.danymaxapps.navegadorbro.theme.BroColors

enum class ToolbarLeftAction(val prefKey: String) {
    SHARE("share"),
    BRO_AI("bro_ai"),
    DOWNLOADS("downloads"),
    BRO_FEED("bro_feed"),
    RELOAD("reload"),
    TTS("tts");

    fun localizedLabel(): String = when (this) {
        SHARE -> BroI18n.tr("Compartir página", "Share page", "Partager la page")
        BRO_AI -> BroI18n.tr("Bro AI (página actual)", "Bro AI (current page)", "Bro AI (page actuelle)")
        DOWNLOADS -> BroI18n.tr("Descargas", "Downloads", "Téléchargements")
        BRO_FEED -> "Bro Feed"
        RELOAD -> BroI18n.tr("Recargar página", "Reload page", "Recharger la page")
        TTS -> BroI18n.tr("Leer en voz alta", "Read aloud", "Lire à voix haute")
    }

    fun icon(isSpeaking: Boolean = false): ImageVector = when (this) {
        SHARE -> Icons.Rounded.Share
        BRO_AI -> Icons.Rounded.AutoAwesome
        DOWNLOADS -> Icons.Rounded.Download
        BRO_FEED -> Icons.Rounded.Newspaper
        RELOAD -> Icons.Rounded.Refresh
        TTS -> if (isSpeaking) Icons.Rounded.StopCircle else Icons.AutoMirrored.Rounded.VolumeUp
    }

    companion object {
        fun fromKey(key: String?): ToolbarLeftAction =
            entries.firstOrNull { it.prefKey == key } ?: SHARE
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WebToolbar(
    canGoForward: Boolean = true,
    leftAction: ToolbarLeftAction = ToolbarLeftAction.SHARE,
    isSpeaking: Boolean = false,
    onLeftAction: () -> Unit = {},
    onLeftActionLongPress: () -> Unit = {},
    onBack: () -> Unit,
    onHome: () -> Unit,
    onForward: () -> Unit,
    onOpenPageMenu: () -> Unit,
    onOpenTabs: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(18.dp)
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val swipeUpDistPx = with(density) { 44.dp.toPx() }
    val swipeUpFlickDistPx = with(density) { 18.dp.toPx() }
    val swipeUpFlickVelPx = with(density) { 450.dp.toPx() }
    val highlightLeft = leftAction == ToolbarLeftAction.TTS && isSpeaking
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(BroColors.BgDark)
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .shadow(12.dp, shape)
                .clip(shape)
                .background(BroColors.DrawerSurface)
                .border(1.dp, BroColors.DockBorder, shape)
                .pointerInput(swipeUpDistPx) {
                    var dragY = 0f
                    val velocityTracker = VelocityTracker()
                    detectVerticalDragGestures(
                        onDragStart = {
                            dragY = 0f
                            velocityTracker.resetTracking()
                        },
                        onVerticalDrag = { change, dy ->
                            dragY += dy
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                        },
                        onDragEnd = {
                            val velY = velocityTracker.calculateVelocity().y
                            if (dragY < -swipeUpDistPx || (dragY < -swipeUpFlickDistPx && velY < -swipeUpFlickVelPx)) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenTabs()
                            }
                        },
                    )
                }
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (highlightLeft) BroColors.AccentCyan.copy(alpha = 0.18f) else Color.Transparent)
                    .combinedClickable(
                        onClick = onLeftAction,
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLeftActionLongPress()
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = leftAction.icon(isSpeaking = isSpeaking),
                    contentDescription = if (highlightLeft) {
                        BroI18n.tr("Detener lectura", "Stop reading", "Arrêter la lecture")
                    } else {
                        leftAction.localizedLabel()
                    },
                    tint = if (highlightLeft) BroColors.AccentCyan else Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = BroI18n.tr("Atrás", "Back", "Retour"), tint = Color.White, modifier = Modifier.size(22.dp))
            }
            IconButton(onClick = onHome) {
                Icon(Icons.Rounded.Home, contentDescription = BroI18n.tr("Inicio", "Home", "Accueil"), tint = Color.White, modifier = Modifier.size(24.dp))
            }
            IconButton(onClick = onForward, enabled = canGoForward) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = BroI18n.tr("Adelante", "Forward", "Suivant"),
                    tint = if (canGoForward) Color.White else Color(0xFF475569),
                    modifier = Modifier.size(22.dp),
                )
            }
            IconButton(onClick = onOpenPageMenu) {
                Icon(Icons.Rounded.MoreVert, contentDescription = BroI18n.tr("Opciones de página", "Page options", "Options de page"), tint = Color.White, modifier = Modifier.size(23.dp))
            }
        }
    }
}
