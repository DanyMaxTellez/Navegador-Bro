package com.danymaxapps.navegadorbro.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danymaxapps.navegadorbro.data.BookmarksRepository
import com.danymaxapps.navegadorbro.data.BroBookmark
import com.danymaxapps.navegadorbro.data.kBroCategories
import com.danymaxapps.navegadorbro.i18n.BroI18n
import com.danymaxapps.navegadorbro.theme.BroColors
import com.danymaxapps.navegadorbro.theme.BroDimens
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun BookmarksDrawerScreen(
    bookmarks: List<BroBookmark>,
    onOpenUrl: (String) -> Unit,
    onAddClick: () -> Unit,
    onLongPress: (BroBookmark, androidx.compose.ui.unit.IntOffset) -> Unit,
    onDragToHomeUpdate: (BroBookmark, Offset) -> Unit = { _, _ -> },
    onDragToHomeDrop: (BroBookmark, Offset) -> Unit = { _, _ -> },
    onDragToHomeCancel: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onClose: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Todos") }
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    // Live drag-to-home/dock state: when dragActive becomes true, the drawer fades to alpha=0
    // while staying mounted so the pointer stream stays alive over the live HomeScreen underneath.
    var draggingBookmark by remember { mutableStateOf<BroBookmark?>(null) }
    var dragActive by remember { mutableStateOf(false) }
    var droppedToHome by remember { mutableStateOf(false) }
    var dragCenterInRoot by remember { mutableStateOf(Offset.Zero) }

    BackHandler(enabled = query.isNotEmpty()) {
        query = ""
    }

    val showScrollTop by remember {
        derivedStateOf { gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 90 }
    }

    val dynamicCategories = remember(bookmarks) {
        val present = bookmarks.map { it.category.trim() }.filter { it.isNotBlank() && it != "Todos" }.distinct()
        val orderedDefaults = kBroCategories.drop(1).filter { it in present }
        val custom = present.filterNot { it in kBroCategories }.sorted()
        listOf("Todos") + orderedDefaults + custom
    }
    val activeCategory = if (category in dynamicCategories) category else "Todos"

    val filtered = remember(bookmarks, query, activeCategory) {
        val q = query.trim().lowercase()
        val collator = java.text.Collator.getInstance(java.util.Locale.getDefault()).apply {
            strength = java.text.Collator.PRIMARY
        }
        bookmarks
            .filter { b ->
                (activeCategory == "Todos" || b.category == activeCategory) &&
                    (q.isEmpty() || b.title.lowercase().contains(q) || b.url.lowercase().contains(q))
            }
            .sortedWith { a, b -> collator.compare(a.title.trim(), b.title.trim()) }
    }

    val swipeDownToClose = remember(gridState, onClose) {
        var overscroll = 0f
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                val atTop = gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset == 0
                if (atTop && available.y > 0f && source == NestedScrollSource.UserInput) {
                    overscroll += available.y
                    if (overscroll > 130f) {
                        overscroll = 0f
                        onClose()
                    }
                } else if (consumed.y != 0f || available.y < 0f) {
                    overscroll = 0f
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                overscroll = 0f
                return Velocity.Zero
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(if (dragActive || droppedToHome) 0f else 1f)
            .background(BroColors.DrawerBg)
            .consumeClicks()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .nestedScroll(swipeDownToClose),
    ) {
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(4),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                DrawerSearchHeader(
                    query = query,
                    onQueryChange = { query = it },
                    onAddClick = onAddClick,
                    onOpenSettings = onOpenSettings,
                    onClose = onClose,
                )
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(dynamicCategories) { cat ->
                        val chipLabel = if (cat == "Todos") BroI18n.tr("Todos", "All", "Tous") else cat
                        FilterChip(
                            selected = cat == activeCategory,
                            onClick = { category = cat },
                            label = { Text(chipLabel, fontSize = 12.5.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BroColors.AccentBlue,
                                selectedLabelColor = Color.White,
                                containerColor = BroColors.DrawerSurface,
                                labelColor = Color.White,
                            ),
                        )
                    }
                }
            }
            if (filtered.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (query.isNotBlank()) {
                                BroI18n.tr("No se encontraron marcadores", "No bookmarks found", "Aucun favori trouvé")
                            } else {
                                BroI18n.tr("Sin marcadores en esta categoría", "No bookmarks in this category", "Aucun favori dans cette catégorie")
                            },
                            color = BroColors.TextMuted,
                            fontSize = 14.sp,
                        )
                    }
                }
            } else {
                items(filtered, key = { it.id }) { bm ->
                    BookmarkTile(
                        bookmark = bm,
                        showLabel = true,
                        onTap = { onClose(); onOpenUrl(bm.url) },
                        onLongPress = { pos -> onLongPress(bm, pos) },
                        dragEnabled = true,
                        onDragStart = { centerInRoot ->
                            draggingBookmark = bm
                            dragActive = false
                            droppedToHome = false
                            dragCenterInRoot = centerInRoot
                        },
                        onDragMove = { delta, moved ->
                            dragCenterInRoot += delta
                            if (moved) {
                                if (!dragActive) {
                                    dragActive = true
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                draggingBookmark?.let { active ->
                                    onDragToHomeUpdate(active, dragCenterInRoot)
                                }
                            }
                        },
                        onDragEnd = {
                            val dropped = draggingBookmark
                            val wasActive = dragActive
                            val finalCenter = dragCenterInRoot
                            draggingBookmark = null
                            dragActive = false
                            if (wasActive && dropped != null) {
                                droppedToHome = true
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onDragToHomeDrop(dropped, finalCenter)
                            } else {
                                onDragToHomeCancel()
                            }
                        },
                        onDragCancel = {
                            draggingBookmark = null
                            dragActive = false
                            droppedToHome = false
                            onDragToHomeCancel()
                        },
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showScrollTop && !dragActive,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp),
        ) {
            val shape = RoundedCornerShape(16.dp)
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .shadow(10.dp, shape)
                    .clip(shape)
                    .background(Color(0xE6162137))
                    .border(1.2.dp, BroColors.DockBorder, shape)
                    .clickable { scope.launch { gridState.animateScrollToItem(0) } },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.ArrowUpward,
                    contentDescription = BroI18n.tr("Subir al inicio", "Scroll to top", "Haut de page"),
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun DrawerSearchHeader(
    query: String,
    onQueryChange: (String) -> Unit,
    onAddClick: () -> Unit,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        IconButton(onClick = onClose, modifier = Modifier.size(44.dp)) {
            Icon(
                Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = BroI18n.tr("Volver", "Back", "Retour"),
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(4.dp))
        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 44.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(BroColors.DrawerSurface)
                .border(1.dp, BroColors.DockBorder, RoundedCornerShape(22.dp))
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = BroColors.TextMuted, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        BroI18n.tr("Buscar marcadores...", "Search bookmarks...", "Rechercher des favoris..."),
                        color = Color(0x88FFFFFF),
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    cursorBrush = SolidColor(Color.White),
                    textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = BroI18n.tr("Limpiar", "Clear", "Effacer"), tint = BroColors.TextMuted, modifier = Modifier.size(18.dp))
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        IconButton(onClick = onOpenSettings, modifier = Modifier.size(42.dp)) {
            Icon(
                androidx.compose.material.icons.Icons.Rounded.Settings,
                contentDescription = BroI18n.tr("Ajustes", "Settings", "Paramètres"),
                tint = Color(0xFFB7C5E3),
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(4.dp))
        Box(
            modifier = Modifier.size(44.dp).clip(CircleShape).background(BroColors.AccentBlue).clickable(onClick = onAddClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Add, contentDescription = BroI18n.tr("Añadir marcador", "Add bookmark", "Ajouter un favori"), tint = Color.White)
        }
    }
}
