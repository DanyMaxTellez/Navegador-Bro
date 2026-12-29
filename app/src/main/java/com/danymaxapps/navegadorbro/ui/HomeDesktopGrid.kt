package com.danymaxapps.navegadorbro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.danymaxapps.navegadorbro.data.BroBookmark
import kotlin.math.abs

/**
 * Fixed 4x4 launcher-style desktop grid occupying the center area of the Home screen
 * (between the Weather/Clock widgets at the top and Bro Pill + Dock at the bottom).
 * Adapts icon size and labels automatically to both full-screen and split-screen heights.
 */
@Composable
fun HomeDesktopGrid(
    homeBookmarks: List<BroBookmark>,
    draggingId: String?,
    hoveredSlot: Int?,
    onCellCenter: (slot: Int, centerInRoot: Offset) -> Unit,
    onOpen: (BroBookmark) -> Unit,
    onLongPress: (BroBookmark, IntOffset) -> Unit,
    onDragStart: (BroBookmark, centerInRoot: Offset, tileSizePx: Float) -> Unit,
    onDragMove: (delta: Offset, moved: Boolean) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val slotMap = homeBookmarks.associateBy { it.homeSlot }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        val cellW = maxWidth / 4
        val cellH = maxHeight / 4
        val showLabels = cellH >= 70.dp
        val labelReserve = if (showLabels) 24.dp else 6.dp
        val iconSizeDp = min(cellW - 18.dp, cellH - labelReserve).coerceIn(32.dp, 58.dp)
        val iconSizePx = with(density) { iconSizeDp.toPx() }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.SpaceEvenly,
        ) {
            for (row in 0 until 4) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    for (col in 0 until 4) {
                        val slot = row * 4 + col
                        val bm = slotMap[slot]
                        val isHovered = hoveredSlot == slot
                        val isDraggingThis = bm != null && draggingId == bm.id
                        val cellShape = RoundedCornerShape(18.dp)

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(2.dp)
                                .onGloballyPositioned { coords ->
                                    val pos = coords.positionInRoot()
                                    onCellCenter(
                                        slot,
                                        Offset(
                                            pos.x + coords.size.width / 2f,
                                            pos.y + coords.size.height / 2f,
                                        ),
                                    )
                                }
                                .then(
                                    if (isHovered) {
                                        Modifier
                                            .clip(cellShape)
                                            .background(Color(0x2838BDF8))
                                            .border(1.4.dp, Color(0xAA38BDF8), cellShape)
                                    } else {
                                        Modifier
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (bm != null) {
                                BookmarkTile(
                                    bookmark = bm,
                                    showLabel = showLabels,
                                    iconSize = iconSizeDp,
                                    onTap = { onOpen(bm) },
                                    onLongPress = { pos -> onLongPress(bm, pos) },
                                    dragEnabled = true,
                                    onDragStart = { centerInRoot -> onDragStart(bm, centerInRoot, iconSizePx) },
                                    onDragMove = onDragMove,
                                    onDragEnd = onDragEnd,
                                    onDragCancel = onDragCancel,
                                    modifier = Modifier
                                        .width((cellW - 6.dp).coerceAtLeast(iconSizeDp))
                                        .alpha(if (isDraggingThis) 0.22f else 1f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

class HomeDropState {
    val homeCellCenters = mutableMapOf<Int, Offset>()
    val dockSlotCentersX = mutableMapOf<Int, Float>()
    var dockTopInRoot: Float = 0f

    fun isOverDock(point: Offset): Boolean = dockTopInRoot > 0f && point.y >= dockTopInRoot

    fun nearestDockSlot(x: Float, fallback: Int): Int {
        return (0 until 5).minByOrNull { i ->
            val cx = dockSlotCentersX[i] ?: return@minByOrNull Float.MAX_VALUE
            abs(x - cx)
        } ?: fallback.coerceIn(0, 4)
    }

    fun nearestHomeSlot(point: Offset): Int? {
        if (homeCellCenters.isEmpty()) return null
        return homeCellCenters.entries.minByOrNull { (_, center) ->
            val dx = point.x - center.x
            val dy = point.y - center.y
            dx * dx + dy * dy
        }?.key
    }
}
