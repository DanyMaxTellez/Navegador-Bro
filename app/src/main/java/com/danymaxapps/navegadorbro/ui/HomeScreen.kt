package com.danymaxapps.navegadorbro.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.danymaxapps.navegadorbro.R
import com.danymaxapps.navegadorbro.data.BroBookmark
import com.danymaxapps.navegadorbro.data.WeatherService
import com.danymaxapps.navegadorbro.theme.BroColors
import com.danymaxapps.navegadorbro.theme.BroDimens
import com.danymaxapps.navegadorbro.theme.BroUrls
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    weatherService: WeatherService,
    pinnedBookmarks: List<BroBookmark>,
    homeBookmarks: List<BroBookmark> = emptyList(),
    allBookmarks: List<BroBookmark> = emptyList(),
    historyEntries: List<com.danymaxapps.navegadorbro.data.HistoryEntry> = emptyList(),
    customWallpaperFile: java.io.File? = null,
    wallpaperVersion: Int = 0,
    incognitoMode: Boolean = false,
    shieldEnabled: Boolean = true,
    tabCount: Int = 0,
    activeDownload: com.danymaxapps.navegadorbro.downloads.DownloadItem? = null,
    activeDownloadsCount: Int = 0,
    isTtsSpeaking: Boolean = false,
    feedEnabled: Boolean = true,
    feedOnRight: Boolean = false,
    dropState: HomeDropState = remember { HomeDropState() },
    externalDragBookmark: BroBookmark? = null,
    externalDragCenter: Offset = Offset.Zero,
    onSearchOrUrl: (String) -> Unit,
    onVoiceSearch: () -> Unit,
    onLens: () -> Unit,
    onOpenBookmarksDrawer: () -> Unit,
    onOpenTabs: () -> Unit,
    onOpenFeed: () -> Unit,
    onOpenSideMenu: () -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onToggleIncognito: () -> Unit = {},
    onOpenShield: () -> Unit = {},
    onOpenBroAi: () -> Unit = {},
    onOpenWallpaper: () -> Unit = {},
    onBurnSession: () -> Unit = {},
    onStopTts: () -> Unit = {},
    onPauseDownload: (String) -> Unit = {},
    onResumeDownload: (String) -> Unit = {},
    onLongPressBookmark: (BroBookmark, androidx.compose.ui.unit.IntOffset) -> Unit,
    onReorderPinned: (Int, Int) -> Unit = { _, _ -> },
    onMoveHomeBookmark: (bookmarkId: String, targetSlot: Int) -> Unit = { _, _ -> },
    onMoveHomeToDock: (bookmarkId: String, dockSlot: Int) -> Unit = { _, _ -> },
    onMoveDockToHome: (bookmarkId: String, targetSlot: Int) -> Unit = { _, _ -> },
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val swipeUpDistPx = with(density) { 44.dp.toPx() }
    val swipeUpFlickDistPx = with(density) { 18.dp.toPx() }
    val swipeUpFlickVelPx = with(density) { 450.dp.toPx() }
    val swipeHorizDistPx = with(density) { 52.dp.toPx() }
    val swipeHorizFlickDistPx = with(density) { 20.dp.toPx() }
    val swipeHorizFlickVelPx = with(density) { 450.dp.toPx() }
    val dockShape = RoundedCornerShape(BroDimens.CardRadius)
    val hasCustomWp = customWallpaperFile != null && customWallpaperFile.exists()

    var pillExpanded by remember { mutableStateOf(false) }

    androidx.activity.compose.BackHandler(enabled = pillExpanded) {
        pillExpanded = false
    }

    // Unified Home 4x4 + Dock drag-and-drop state
    var draggingBookmark by remember { mutableStateOf<BroBookmark?>(null) }
    var draggingFromHome by remember { mutableStateOf(false) }
    var dragActive by remember { mutableStateOf(false) }
    var dragCenterInRoot by remember { mutableStateOf(Offset.Zero) }
    var dragTileSizePx by remember { mutableFloatStateOf(with(density) { 56.dp.toPx() }) }
    var dockTopInRoot by remember { mutableFloatStateOf(0f) }
    val slotCentersX = remember { mutableStateMapOf<Int, Float>() }
    val homeCellCenters = remember { mutableStateMapOf<Int, Offset>() }

    val anyDragActive = (dragActive && draggingBookmark != null) || externalDragBookmark != null
    val activeDragCenter = if (externalDragBookmark != null) externalDragCenter else dragCenterInRoot
    val hoveringDockTarget = anyDragActive && (externalDragBookmark != null || draggingFromHome) &&
        dockTopInRoot > 0f && activeDragCenter.y >= dockTopInRoot
    val hoveringHomeFromDock = dragActive && !draggingFromHome && draggingBookmark != null &&
        dockTopInRoot > 0f && dragCenterInRoot.y < dockTopInRoot
    val hoveredHomeSlot: Int? = if (
        (externalDragBookmark != null && !hoveringDockTarget) ||
        (dragActive && draggingFromHome && !hoveringDockTarget) ||
        hoveringHomeFromDock
    ) {
        homeCellCenters.entries.minByOrNull { (_, center) ->
            val dx = activeDragCenter.x - center.x
            val dy = activeDragCenter.y - center.y
            dx * dx + dy * dy
        }?.key
    } else null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        if (pillExpanded) pillExpanded = false
                    },
                )
            }
            .pointerInput(swipeUpDistPx, swipeHorizDistPx, feedEnabled, feedOnRight) {
                var totalX = 0f
                var totalY = 0f
                val velocityTracker = VelocityTracker()
                detectDragGestures(
                    onDragStart = {
                        totalX = 0f
                        totalY = 0f
                        velocityTracker.resetTracking()
                    },
                    onDrag = { change, drag ->
                        totalX += drag.x
                        totalY += drag.y
                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                    },
                    onDragEnd = {
                        val vel = velocityTracker.calculateVelocity()
                        val isVertical = abs(totalY) > abs(totalX)
                        val isHorizontal = abs(totalX) > abs(totalY)
                        val swipedRight = isHorizontal && (totalX > swipeHorizDistPx || (totalX > swipeHorizFlickDistPx && vel.x > swipeHorizFlickVelPx))
                        val swipedLeft = isHorizontal && (totalX < -swipeHorizDistPx || (totalX < -swipeHorizFlickDistPx && vel.x < -swipeHorizFlickVelPx))
                        if (isVertical && (totalY < -swipeUpDistPx || (totalY < -swipeUpFlickDistPx && vel.y < -swipeUpFlickVelPx))) {
                            pillExpanded = false
                            onOpenBookmarksDrawer()
                        } else if (feedEnabled && !feedOnRight && swipedRight) {
                            pillExpanded = false
                            onOpenFeed()
                        } else if (feedEnabled && feedOnRight && swipedLeft) {
                            pillExpanded = false
                            onOpenFeed()
                        } else if ((!feedEnabled || feedOnRight) && swipedRight) {
                            pillExpanded = false
                            onOpenSideMenu()
                        }
                    },
                )
            },
    ) {
        if (hasCustomWp) {
            coil.compose.AsyncImage(
                model = coil.request.ImageRequest.Builder(ctx)
                    .data(customWallpaperFile)
                    .memoryCacheKey("bro_wp_$wallpaperVersion")
                    .diskCacheKey("bro_wp_$wallpaperVersion")
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(modifier = Modifier.fillMaxSize().background(Color(0x28000000)))
        } else {
            Image(
                painter = painterResource(R.drawable.bro_default_wallpaper),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    WeatherCard(service = weatherService, modifier = Modifier.weight(1f))
                    ClockCard(modifier = Modifier.weight(1f))
                }

                HomeDesktopGrid(
                    homeBookmarks = homeBookmarks,
                    draggingId = if (dragActive && draggingFromHome) draggingBookmark?.id else null,
                    hoveredSlot = hoveredHomeSlot,
                    onCellCenter = { slot, center ->
                        homeCellCenters[slot] = center
                        dropState.homeCellCenters[slot] = center
                    },
                    onOpen = {
                        pillExpanded = false
                        onSearchOrUrl(it.url)
                    },
                    onLongPress = { bm, pos ->
                        pillExpanded = false
                        onLongPressBookmark(bm, pos)
                    },
                    onDragStart = { bm, centerInRoot, tileSizePx ->
                        pillExpanded = false
                        draggingBookmark = bm
                        draggingFromHome = true
                        dragActive = false
                        dragCenterInRoot = centerInRoot
                        dragTileSizePx = tileSizePx
                    },
                    onDragMove = { delta, moved ->
                        dragCenterInRoot += delta
                        if (moved) dragActive = true
                    },
                    onDragEnd = {
                        val bm = draggingBookmark
                        val dropDock = dragActive && draggingFromHome && bm != null && dockTopInRoot > 0f && dragCenterInRoot.y >= dockTopInRoot
                        val dropSlot = if (dragActive && draggingFromHome && bm != null && !dropDock) hoveredHomeSlot else null
                        draggingBookmark = null
                        draggingFromHome = false
                        dragActive = false
                        if (bm != null) {
                            if (dropDock) {
                                val dockSlot = dropState.nearestDockSlot(dragCenterInRoot.x, pinnedBookmarks.size.coerceAtMost(4))
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onMoveHomeToDock(bm.id, dockSlot)
                            } else if (dropSlot != null && dropSlot != bm.homeSlot) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onMoveHomeBookmark(bm.id, dropSlot)
                            }
                        }
                    },
                    onDragCancel = {
                        draggingBookmark = null
                        draggingFromHome = false
                        dragActive = false
                    },
                    modifier = Modifier.weight(1f),
                )

                // Reserve space for the bottom Bro Pill + Dock so the 4x4 grid sits cleanly above them
                Spacer(Modifier.height(172.dp))
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .imePadding()
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (!anyDragActive) {
                    BroHomePill(
                        expanded = pillExpanded,
                        onToggleExpanded = { pillExpanded = !pillExpanded },
                        onCollapse = { pillExpanded = false },
                        activeDownload = activeDownload,
                        activeDownloadsCount = activeDownloadsCount,
                        incognitoMode = incognitoMode,
                        shieldEnabled = shieldEnabled,
                        isTtsSpeaking = isTtsSpeaking,
                        onStopTts = onStopTts,
                        onPauseDownload = onPauseDownload,
                        onResumeDownload = onResumeDownload,
                        onOpenDownloads = onOpenDownloads,
                        onOpenHistory = onOpenHistory,
                        onToggleIncognito = onToggleIncognito,
                        onOpenSettings = onOpenSideMenu,
                        onOpenShield = onOpenShield,
                        onOpenBroAi = onOpenBroAi,
                        onOpenWallpaper = onOpenWallpaper,
                        onBurnSession = onBurnSession,
                    )
                    Spacer(Modifier.height(6.dp))
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { coords ->
                            val topY = coords.positionInRoot().y
                            dockTopInRoot = topY
                            dropState.dockTopInRoot = topY
                        }
                        .shadow(16.dp, dockShape)
                        .clip(dockShape)
                        .background(if (incognitoMode) Color(0xCC1E1036) else BroColors.DockGlass)
                        .border(
                            width = if (hoveringDockTarget) 2.dp else 1.2.dp,
                            color = when {
                                hoveringDockTarget -> BroColors.AccentCyan
                                incognitoMode -> Color(0xBB9333EA)
                                else -> BroColors.DockBorder
                            },
                            shape = dockShape,
                        )
                        .pointerInput(swipeUpDistPx, swipeHorizDistPx, feedEnabled, feedOnRight) {
                            var dockX = 0f
                            var dockY = 0f
                            val velocityTracker = VelocityTracker()
                            detectDragGestures(
                                onDragStart = {
                                    dockX = 0f
                                    dockY = 0f
                                    velocityTracker.resetTracking()
                                },
                                onDrag = { change, drag ->
                                    dockX += drag.x
                                    dockY += drag.y
                                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                                },
                                onDragEnd = {
                                    val vel = velocityTracker.calculateVelocity()
                                    val isVertical = abs(dockY) > abs(dockX)
                                    val isHorizontal = abs(dockX) > abs(dockY)
                                    val swipedRight = isHorizontal && (dockX > swipeHorizDistPx || (dockX > swipeHorizFlickDistPx && vel.x > swipeHorizFlickVelPx))
                                    val swipedLeft = isHorizontal && (dockX < -swipeHorizDistPx || (dockX < -swipeHorizFlickDistPx && vel.x < -swipeHorizFlickVelPx))
                                    if (isVertical && (dockY < -swipeUpDistPx || (dockY < -swipeUpFlickDistPx && vel.y < -swipeUpFlickVelPx))) {
                                        pillExpanded = false
                                        onOpenTabs()
                                    } else if (feedEnabled && !feedOnRight && swipedRight) {
                                        pillExpanded = false
                                        onOpenFeed()
                                    } else if (feedEnabled && feedOnRight && swipedLeft) {
                                        pillExpanded = false
                                        onOpenFeed()
                                    } else if ((!feedEnabled || feedOnRight) && swipedRight) {
                                        pillExpanded = false
                                        onOpenSideMenu()
                                    }
                                },
                            )
                        }
                        .padding(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .clickable(onClick = onOpenTabs)
                            .padding(vertical = 8.dp, horizontal = 24.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 38.dp, height = 4.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0x66FFFFFF)),
                        )
                    }
                    var dockSuggestionsVisible by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
                    DockSearchBar(
                        bookmarks = allBookmarks,
                        history = historyEntries,
                        onSuggestionsVisibleChange = { dockSuggestionsVisible = it },
                        onSearch = onSearchOrUrl,
                        onVoiceSearch = onVoiceSearch,
                        onGemini = { onSearchOrUrl(BroUrls.GEMINI) },
                        onLens = onLens,
                    )
                    if (!dockSuggestionsVisible && pinnedBookmarks.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        DockShortcuts(
                            shortcuts = pinnedBookmarks,
                            draggingId = if (dragActive && !draggingFromHome) draggingBookmark?.id else null,
                            onOpen = { onSearchOrUrl(it.url) },
                            onLongPress = onLongPressBookmark,
                            onSlotCenterX = { idx, cx ->
                                slotCentersX[idx] = cx
                                dropState.dockSlotCentersX[idx] = cx
                            },
                            onDragStart = { bm, centerInRoot, tileSizePx ->
                                pillExpanded = false
                                draggingBookmark = bm
                                draggingFromHome = false
                                dragActive = false
                                dragCenterInRoot = centerInRoot
                                dragTileSizePx = tileSizePx
                            },
                            onDragMove = { delta, moved ->
                                dragCenterInRoot += delta
                                if (moved) {
                                    dragActive = true
                                    val bm = draggingBookmark
                                    val aboveDock = dockTopInRoot > 0f && dragCenterInRoot.y < dockTopInRoot
                                    if (bm != null && !aboveDock) {
                                        val curIdx = pinnedBookmarks.indexOfFirst { it.id == bm.id }
                                        if (curIdx >= 0 && pinnedBookmarks.size > 1) {
                                            val targetIdx = (0 until pinnedBookmarks.size).minByOrNull { i ->
                                                val cx = slotCentersX[i] ?: return@minByOrNull Float.MAX_VALUE
                                                abs(dragCenterInRoot.x - cx)
                                            }
                                            if (targetIdx != null && targetIdx != curIdx) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onReorderPinned(curIdx, targetIdx)
                                            }
                                        }
                                    }
                                }
                            },
                            onDragEnd = {
                                val bm = draggingBookmark
                                val dropHomeSlot = if (dragActive && bm != null && dockTopInRoot > 0f && dragCenterInRoot.y < dockTopInRoot) {
                                    hoveredHomeSlot
                                } else null
                                draggingBookmark = null
                                dragActive = false
                                if (bm != null && dropHomeSlot != null) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onMoveDockToHome(bm.id, dropHomeSlot)
                                }
                            },
                            onDragCancel = {
                                draggingBookmark = null
                                dragActive = false
                            },
                        )
                    }
                }
            }
        }

        // Floating dragged icon ghost above everything (handles Home 4x4, Dock, and Drawer drags)
        val ghost = externalDragBookmark ?: if (dragActive) draggingBookmark else null
        if (ghost != null) {
            val ghostPx = if (externalDragBookmark != null) with(density) { 58.dp.toPx() } else dragTileSizePx
            val sizeDp = with(density) { ghostPx.toDp() }
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (activeDragCenter.x - ghostPx / 2f).roundToInt(),
                            (activeDragCenter.y - ghostPx / 2f).roundToInt(),
                        )
                    }
                    .size(sizeDp)
                    .scale(1.15f),
            ) {
                BookmarkTileIcon(bookmark = ghost, modifier = Modifier.fillMaxSize())
            }
        }
    }
}
