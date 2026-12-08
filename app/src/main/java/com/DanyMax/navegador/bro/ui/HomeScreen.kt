package com.DanyMax.navegador.bro.ui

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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.DanyMax.navegador.bro.R
import com.DanyMax.navegador.bro.data.BroBookmark
import com.DanyMax.navegador.bro.data.WeatherService
import com.DanyMax.navegador.bro.theme.BroColors
import com.DanyMax.navegador.bro.theme.BroDimens
import com.DanyMax.navegador.bro.theme.BroUrls
import kotlin.math.abs

@Composable
fun HomeScreen(
    weatherService: WeatherService,
    pinnedBookmarks: List<BroBookmark>,
    allBookmarks: List<BroBookmark> = emptyList(),
    historyEntries: List<com.DanyMax.navegador.bro.data.HistoryEntry> = emptyList(),
    customWallpaperFile: java.io.File? = null,
    wallpaperVersion: Int = 0,
    incognitoMode: Boolean = false,
    onSearchOrUrl: (String) -> Unit,
    onVoiceSearch: () -> Unit,
    onLens: () -> Unit,
    onOpenBookmarksDrawer: () -> Unit,
    onOpenTabs: () -> Unit,
    onOpenSideMenu: () -> Unit,
    onLongPressBookmark: (BroBookmark, androidx.compose.ui.unit.IntOffset) -> Unit,
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val dockShape = RoundedCornerShape(BroDimens.CardRadius)
    val hasCustomWp = customWallpaperFile != null && customWallpaperFile.exists()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                var totalX = 0f
                var totalY = 0f
                detectDragGestures(
                    onDragStart = { totalX = 0f; totalY = 0f },
                    onDrag = { _, drag ->
                        totalX += drag.x
                        totalY += drag.y
                    },
                    onDragEnd = {
                        if (abs(totalY) > abs(totalX) && totalY < -90f) {
                            onOpenBookmarksDrawer()
                        } else if (abs(totalX) > abs(totalY) && totalX > 90f) {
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
                    .pointerInput(Unit) {
                        var dockX = 0f
                        var dockY = 0f
                        detectDragGestures(
                            onDragStart = { dockX = 0f; dockY = 0f },
                            onDrag = { _, drag ->
                                dockX += drag.x
                                dockY += drag.y
                            },
                            onDragEnd = {
                                if (abs(dockY) > abs(dockX) && dockY < -70f) {
                                    onOpenTabs()
                                } else if (abs(dockX) > abs(dockY) && dockX > 90f) {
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
