package com.danymaxapps.navegadorbro.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danymaxapps.navegadorbro.data.BroBookmark
import com.danymaxapps.navegadorbro.data.FaviconCache
import com.danymaxapps.navegadorbro.theme.BroDimens

/** Fixed-size symmetric 5-slot dock shortcuts row (keeps constant icon size when < 5). */
@Composable
fun DockShortcuts(
    shortcuts: List<BroBookmark>,
    draggingId: String? = null,
    onOpen: (BroBookmark) -> Unit,
    onLongPress: (BroBookmark, IntOffset) -> Unit,
    onDragStart: (BroBookmark, Offset, Float) -> Unit = { _, _, _ -> },
    onDragMove: (Offset, Boolean) -> Unit = { _, _ -> },
    onDragEnd: () -> Unit = {},
    onDragCancel: () -> Unit = {},
    onSlotCenterX: (Int, Float) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    val items = shortcuts.take(5)
    if (items.isEmpty()) return
    val density = LocalDensity.current
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val tileSize = ((maxWidth - 40.dp) / 5).coerceIn(46.dp, 62.dp)
        val tileSizePx = with(density) { tileSize.toPx() }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { idx, bm ->
                val isDraggingThis = draggingId == bm.id
                Box(
                    modifier = Modifier
                        .size(tileSize)
                        .onGloballyPositioned { coords ->
                            val pos = coords.positionInRoot()
                            onSlotCenterX(idx, pos.x + coords.size.width / 2f)
                        }
                        .alpha(if (isDraggingThis) 0.22f else 1f),
                ) {
                    BookmarkTile(
                        bookmark = bm,
                        showLabel = false,
                        onTap = { onOpen(bm) },
                        onLongPress = { pos -> onLongPress(bm, pos) },
                        dragEnabled = true,
                        onDragStart = { centerInRoot -> onDragStart(bm, centerInRoot, tileSizePx) },
                        onDragMove = onDragMove,
                        onDragEnd = onDragEnd,
                        onDragCancel = onDragCancel,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BookmarkTile(
    bookmark: BroBookmark,
    showLabel: Boolean,
    onTap: () -> Unit,
    onLongPress: (IntOffset) -> Unit,
    modifier: Modifier = Modifier,
    iconSize: androidx.compose.ui.unit.Dp? = null,
    dragEnabled: Boolean = false,
    onDragStart: (Offset) -> Unit = {},
    onDragMove: (Offset, Boolean) -> Unit = { _, _ -> },
    onDragEnd: () -> Unit = {},
    onDragCancel: () -> Unit = {},
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val moveSlopPx = with(density) { 10.dp.toPx() }
    val shape = RoundedCornerShape(BroDimens.ShortcutRadius)
    val outerClip = if (showLabel) RoundedCornerShape(8.dp) else shape
    var anchorPos by remember { mutableStateOf(IntOffset.Zero) }
    var centerInRoot by remember { mutableStateOf(Offset.Zero) }

    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnLongPress by rememberUpdatedState(onLongPress)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDragMove by rememberUpdatedState(onDragMove)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnDragCancel by rememberUpdatedState(onDragCancel)

    val interactionMod = if (dragEnabled) {
        Modifier
            .clip(outerClip)
            .clickable { currentOnTap() }
            .pointerInput(bookmark.id) {
                var moved = false
                var accum = Offset.Zero
                detectDragGesturesAfterLongPress(
                    onDragStart = {
                        moved = false
                        accum = Offset.Zero
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        currentOnDragStart(centerInRoot)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        accum += dragAmount
                        if (!moved && accum.getDistance() >= moveSlopPx) {
                            moved = true
                        }
                        currentOnDragMove(dragAmount, moved)
                    },
                    onDragEnd = {
                        if (!moved) {
                            currentOnDragCancel()
                            currentOnLongPress(anchorPos)
                        } else {
                            currentOnDragEnd()
                        }
                    },
                    onDragCancel = {
                        currentOnDragCancel()
                    },
                )
            }
    } else {
        Modifier
            .clip(outerClip)
            .combinedClickable(
                onClick = onTap,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress(anchorPos)
                },
            )
    }

    Column(
        modifier = modifier
            .semantics(mergeDescendants = true) {
                contentDescription = bookmark.title
            }
            .onGloballyPositioned { coords ->
                val p = coords.positionInWindow()
                anchorPos = IntOffset((p.x + coords.size.width / 2f).toInt(), p.y.toInt())
                val root = coords.positionInRoot()
                val iconPx = iconSize?.let { with(density) { it.toPx() } } ?: coords.size.width.toFloat()
                val iconCenterY = if (showLabel) root.y + iconPx / 2f else root.y + coords.size.height / 2f
                centerInRoot = Offset(root.x + coords.size.width / 2f, iconCenterY)
            }
            .then(interactionMod),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BookmarkTileIcon(
            bookmark = bookmark,
            modifier = if (iconSize != null) Modifier.size(iconSize) else Modifier.fillMaxWidth(),
        )
        if (showLabel) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = bookmark.title,
                color = Color.White,
                fontSize = 11.5.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                style = androidx.compose.ui.text.TextStyle(
                    shadow = androidx.compose.ui.graphics.Shadow(
                        color = Color(0xAA000000),
                        offset = Offset(0f, 1.5f),
                        blurRadius = 4f,
                    ),
                ),
            )
        }
    }
}

@Composable
fun BookmarkTileIcon(
    bookmark: BroBookmark,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val bg = Color(bookmark.colorArgb)
    val letter = bookmark.title.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    val shape = RoundedCornerShape(BroDimens.ShortcutRadius)

    if (bookmark.url == BroBookmark.BRO_AI_URL) {
        Image(
            painter = androidx.compose.ui.res.painterResource(com.danymaxapps.navegadorbro.R.drawable.ic_bro_ai_app),
            contentDescription = bookmark.title,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .aspectRatio(1f)
                .clip(shape),
        )
    } else {
        val host = bookmark.host
        var favicon by remember(host) { mutableStateOf(FaviconCache.cachedInMemory(host)) }
        androidx.compose.runtime.LaunchedEffect(host) {
            if (host.isNotEmpty() && favicon == null) {
                favicon = FaviconCache.load(ctx, host)
            }
        }
        Box(
            modifier = modifier
                .aspectRatio(1f)
                .clip(shape)
                .background(bg)
                .border(0.8.dp, Color(0x22FFFFFF), shape)
                .padding(8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(Color(0xF2FFFFFF))
                    .padding(5.dp),
                contentAlignment = Alignment.Center,
            ) {
                val icon = favicon
                if (icon != null) {
                    Image(
                        bitmap = icon.bitmap.asImageBitmap(),
                        contentDescription = bookmark.title,
                        contentScale = ContentScale.Fit,
                        colorFilter = if (icon.isLightOnTransparent) androidx.compose.ui.graphics.ColorFilter.tint(bg) else null,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    FallbackLetter(letter, bg)
                }
            }
        }
    }
}

@Composable
private fun FallbackLetter(letter: String, color: Color) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = letter,
            color = color,
            fontSize = 17.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
        )
    }
}
