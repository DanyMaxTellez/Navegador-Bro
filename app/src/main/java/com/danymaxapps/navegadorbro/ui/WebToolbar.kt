package com.danymaxapps.navegadorbro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.danymaxapps.navegadorbro.theme.BroColors

@Composable
fun WebToolbar(
    canGoForward: Boolean = true,
    onOpenMenu: () -> Unit,
    onBack: () -> Unit,
    onHome: () -> Unit,
    onForward: () -> Unit,
    onOpenPageMenu: () -> Unit,
    onOpenTabs: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(18.dp)
    val density = LocalDensity.current
    val swipeUpDistPx = with(density) { 44.dp.toPx() }
    val swipeUpFlickDistPx = with(density) { 18.dp.toPx() }
    val swipeUpFlickVelPx = with(density) { 450.dp.toPx() }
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
                                onOpenTabs()
                            }
                        },
                    )
                }
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onOpenMenu) {
                Icon(Icons.Rounded.Menu, contentDescription = "Feed", tint = Color.White, modifier = Modifier.size(23.dp))
            }
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBackIos, contentDescription = "Atrás", tint = Color.White, modifier = Modifier.size(19.dp))
            }
            IconButton(onClick = onHome) {
                Icon(Icons.Rounded.Home, contentDescription = "Inicio", tint = Color.White, modifier = Modifier.size(24.dp))
            }
            IconButton(onClick = onForward, enabled = canGoForward) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowForwardIos,
                    contentDescription = "Adelante",
                    tint = if (canGoForward) Color.White else Color(0xFF475569),
                    modifier = Modifier.size(19.dp),
                )
            }
            IconButton(onClick = onOpenPageMenu) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "Opciones de página", tint = Color.White, modifier = Modifier.size(23.dp))
            }
        }
    }
}
