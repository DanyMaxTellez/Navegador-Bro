package com.danymaxapps.navegadorbro.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.danymaxapps.navegadorbro.R
import com.danymaxapps.navegadorbro.data.BroBookmark
import com.danymaxapps.navegadorbro.data.WeatherService
import com.danymaxapps.navegadorbro.theme.BroColors
import com.danymaxapps.navegadorbro.theme.BroDimens
import com.danymaxapps.navegadorbro.theme.BroUrls
import kotlin.math.abs

@Composable
fun HomeScreen(
    weatherService: WeatherService,
    pinnedBookmarks: List<BroBookmark>,
    allBookmarks: List<BroBookmark> = emptyList(),
    historyEntries: List<com.danymaxapps.navegadorbro.data.HistoryEntry> = emptyList(),
    customWallpaperFile: java.io.File? = null,
    wallpaperVersion: Int = 0,
    incognitoMode: Boolean = false,
    feedEnabled: Boolean = true,
    feedOnRight: Boolean = false,
    onSearchOrUrl: (String) -> Unit,
    onVoiceSearch: () -> Unit,
    onLens: () -> Unit,
    onOpenBookmarksDrawer: () -> Unit,
    onOpenTabs: () -> Unit,
    onOpenFeed: () -> Unit,
    onOpenSideMenu: () -> Unit = {},
    onLongPressBookmark: (BroBookmark, androidx.compose.ui.unit.IntOffset) -> Unit,
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val density = LocalDensity.current
    val swipeUpDistPx = with(density) { 44.dp.toPx() }
    val swipeUpFlickDistPx = with(density) { 18.dp.toPx() }
    val swipeUpFlickVelPx = with(density) { 450.dp.toPx() }
    val swipeHorizDistPx = with(density) { 52.dp.toPx() }
    val swipeHorizFlickDistPx = with(density) { 20.dp.toPx() }
    val swipeHorizFlickVelPx = with(density) { 450.dp.toPx() }
    val dockShape = RoundedCornerShape(BroDimens.CardRadius)
    val hasCustomWp = customWallpaperFile != null && customWallpaperFile.exists()
    Box(
        modifier = Modifier
            .fillMaxSize()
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
                            onOpenBookmarksDrawer()
                        } else if (feedEnabled && !feedOnRight && swipedRight) {
                            onOpenFeed()
                        } else if (feedEnabled && feedOnRight && swipedLeft) {
                            onOpenFeed()
                        } else if ((!feedEnabled || feedOnRight) && swipedRight) {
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
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                WeatherCard(service = weatherService, modifier = Modifier.weight(1f))
                ClockCard(modifier = Modifier.weight(1f))
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .imePadding()
                    .fillMaxWidth()
                    .shadow(16.dp, dockShape)
                    .clip(dockShape)
                    .background(if (incognitoMode) Color(0xCC1E1036) else BroColors.DockGlass)
                    .border(1.2.dp, if (incognitoMode) Color(0xBB9333EA) else BroColors.DockBorder, dockShape)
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
                                    onOpenTabs()
                                } else if (feedEnabled && !feedOnRight && swipedRight) {
                                    onOpenFeed()
                                } else if (feedEnabled && feedOnRight && swipedLeft) {
                                    onOpenFeed()
                                } else if ((!feedEnabled || feedOnRight) && swipedRight) {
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
                        onOpen = { onSearchOrUrl(it.url) },
                        onLongPress = onLongPressBookmark,
                    )
                }
            }
        }
    }
}
