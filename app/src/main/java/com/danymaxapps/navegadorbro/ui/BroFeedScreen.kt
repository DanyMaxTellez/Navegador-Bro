package com.danymaxapps.navegadorbro.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danymaxapps.navegadorbro.browser.BroTtsReader
import com.danymaxapps.navegadorbro.feed.BroFeedCategories
import com.danymaxapps.navegadorbro.feed.BroFeedPalette
import com.danymaxapps.navegadorbro.feed.BroFeedState
import com.danymaxapps.navegadorbro.feed.FeedArticle
import com.danymaxapps.navegadorbro.i18n.BroI18n
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BroFeedScreen(
    state: BroFeedState,
    isRightSide: Boolean = false,
    onOpenArticle: (FeedArticle) -> Unit,
    onToggleFollow: (topic: String) -> Unit,
    onHideArticle: (FeedArticle) -> Unit,
    onMuteTopic: (topic: String) -> Unit,
    onUnmuteTopic: (topic: String) -> Unit = {},
    onBookmarkArticle: (FeedArticle) -> Unit,
    onShareArticle: (FeedArticle) -> Unit,
    onAskBroAi: (briefText: String) -> Unit,
    onRegenerateBrief: () -> Unit,
    onRefresh: () -> Unit,
    onOpenToolsMenu: () -> Unit = {},
    onClose: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var selectedCategory by remember { mutableStateOf(BroFeedCategories.FOR_YOU) }
    var selectedKeyword by remember { mutableStateOf<String?>(null) }
    var showTopicsDialog by remember { mutableStateOf(false) }
    var notInterestedTarget by remember { mutableStateOf<FeedArticle?>(null) }
    var loadingTtsId by remember { mutableStateOf<String?>(null) }
    val speakingId by BroTtsReader.speakingId.collectAsState()
    val density = LocalDensity.current
    val closeDragPx = with(density) { 64.dp.toPx() }

    DisposableEffect(Unit) {
        onDispose { BroTtsReader.stop() }
    }

    val showScrollToTop by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 220
        }
    }

    val filtered = remember(state.articles, selectedCategory, selectedKeyword, state.followedTopics) {
        val raw = when (selectedCategory) {
            BroFeedCategories.FOLLOWED -> {
                val kw = selectedKeyword?.takeIf { it.isNotBlank() }
                if (state.followedTopics.isEmpty()) {
                    emptyList()
                } else if (kw != null) {
                    val q = kw.lowercase()
                    state.articles.filter { a ->
                        a.topic.equals(kw, ignoreCase = true) ||
                            a.topic.lowercase().contains(q) ||
                            a.title.lowercase().contains(q) ||
                            a.source.lowercase().contains(q)
                    }.sortedByDescending { it.publishedAtMs }
                } else {
                    val followedLower = state.followedTopics.map { it.lowercase() }
                    state.articles.filter { a ->
                        a.category == BroFeedCategories.FOLLOWED ||
                            followedLower.any { kw ->
                                a.topic.lowercase().contains(kw) ||
                                    a.title.lowercase().contains(kw) ||
                                    a.source.lowercase().contains(kw)
                            }
                    }.sortedByDescending { it.publishedAtMs }
                }
            }
            BroFeedCategories.FOR_YOU -> {
                val followedLower = state.followedTopics.map { it.lowercase() }.toSet()
                state.articles.sortedByDescending { a ->
                    val boost = if (a.category == BroFeedCategories.FOLLOWED ||
                        a.category == BroFeedCategories.FOR_YOU ||
                        a.topic.lowercase() in followedLower ||
                        a.source.lowercase() in followedLower
                    ) 1 else 0
                    boost * 1_000_000_000_000L + a.publishedAtMs
                }
            }
            else -> state.articles.filter { it.category == selectedCategory }
        }
        // Guarantee no two consecutive visible cards share the same Launcher Bro color.
        BroFeedPalette.assignColors(raw)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(BroFeedPalette.SCREEN_BG_TOP),
                        Color(BroFeedPalette.SCREEN_BG_MID),
                        Color(BroFeedPalette.SCREEN_BG_BOTTOM),
                    ),
                ),
            )
            .consumeClicks()
            .pointerInput(closeDragPx, isRightSide) {
                var dragX = 0f
                detectHorizontalDragGestures(
                    onDragStart = { dragX = 0f },
                    onHorizontalDrag = { _, amt -> dragX += amt },
                    onDragEnd = {
                        if (isRightSide && dragX > closeDragPx) onClose()
                        else if (!isRightSide && dragX < -closeDragPx) onClose()
                    },
                )
            }
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        PullToRefreshBox(
            isRefreshing = state.loading,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(bottom = 86.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                // Clean scrollable top header (no hamburger / refresh / close clutter)
                item(key = "feed_header") {
                    BroFeedHeader(
                        state = state,
                        selectedCategory = selectedCategory,
                        selectedKeyword = selectedKeyword,
                        onSelectCategory = { cat ->
                            selectedCategory = cat
                            selectedKeyword = null
                        },
                        onSelectKeyword = { kw -> selectedKeyword = kw },
                        onOpenTopicsDialog = { showTopicsDialog = true },
                    )
                }

                if (selectedCategory == BroFeedCategories.FOR_YOU &&
                    (state.hasAiKey || state.dailyBrief.isNotBlank())
                ) {
                    item(key = "daily_brief") {
                        Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                            DailyBriefCard(
                                brief = state.dailyBrief,
                                loading = state.briefLoading,
                                error = state.briefError,
                                onCopy = {
                                    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Bro AI Resumen", state.dailyBrief))
                                    Toast.makeText(
                                        ctx,
                                        BroI18n.tr("Resumen copiado al portapapeles", "Summary copied to clipboard", "Résumé copié"),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                },
                                onAskBroAi = { onAskBroAi(state.dailyBrief) },
                                onRegenerate = onRegenerateBrief,
                            )
                        }
                    }
                }

                if (filtered.isEmpty() && !state.loading) {
                    item(key = "feed_empty") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 64.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    if (selectedCategory == BroFeedCategories.FOLLOWED) Icons.Rounded.Inbox else Icons.Rounded.Newspaper,
                                    null,
                                    tint = Color(0x99FFFFFF),
                                    modifier = Modifier.size(44.dp),
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = when {
                                        state.error.isNotBlank() -> state.error
                                        selectedCategory == BroFeedCategories.FOLLOWED && state.followedTopics.isEmpty() ->
                                            BroI18n.tr(
                                                "Añade palabras clave (ej. Google Antigravity) para ver aquí solo sus últimas noticias.",
                                                "Add keywords (e.g. Google Antigravity) to see only their latest news here.",
                                                "Ajoutez des mots-clés pour voir ici leurs dernières actualités.",
                                            )
                                        selectedCategory == BroFeedCategories.FOLLOWED && !selectedKeyword.isNullOrBlank() ->
                                            BroI18n.tr(
                                                "Sin noticias recientes de «$selectedKeyword». Desliza hacia abajo para actualizar.",
                                                "No recent news for «$selectedKeyword». Pull down to refresh.",
                                                "Aucune actualité récente pour «$selectedKeyword».",
                                            )
                                        else -> BroI18n.tr(
                                            "Desliza hacia abajo para cargar las noticias del día",
                                            "Pull down to load today's news",
                                            "Tirez vers le bas pour charger les actualités",
                                        )
                                    },
                                    color = Color(0xCCFFFFFF),
                                    fontSize = 14.sp,
                                )
                                if (selectedCategory == BroFeedCategories.FOLLOWED) {
                                    Spacer(Modifier.height(14.dp))
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(Color(0xFF38BDF8))
                                            .clickable { showTopicsDialog = true }
                                            .padding(horizontal = 16.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(Icons.Rounded.Add, null, tint = Color(0xFF001E36), modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            BroI18n.tr("Añadir palabra clave", "Add keyword", "Ajouter un mot-clé"),
                                            color = Color(0xFF001E36),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { article ->
                        val topicKey = article.topic.ifBlank { article.source }
                        val isFollowed = state.followedTopics.any { it.equals(topicKey, ignoreCase = true) }
                        val ttsKey = "feed:${article.id}"
                        val isSpeakingThis = speakingId == ttsKey
                        val isLoadingTtsThis = loadingTtsId == ttsKey
                        Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                            FeedArticleCard(
                                article = article,
                                topicLabel = topicKey,
                                isFollowed = isFollowed,
                                isSpeaking = isSpeakingThis,
                                isLoadingTts = isLoadingTtsThis,
                                onOpen = { onOpenArticle(article) },
                                onToggleFollow = { onToggleFollow(topicKey) },
                                onToggleSpeak = {
                                    if (isSpeakingThis || isLoadingTtsThis) {
                                        loadingTtsId = null
                                        BroTtsReader.stop()
                                    } else {
                                        BroTtsReader.stop()
                                        loadingTtsId = ttsKey
                                        scope.launch {
                                            val cleanText = BroTtsReader.fetchCleanArticleText(
                                                context = ctx,
                                                url = article.url,
                                                fallbackTitle = article.title,
                                                fallbackSummary = article.summary,
                                            )
                                            if (loadingTtsId == ttsKey) {
                                                loadingTtsId = null
                                                BroTtsReader.speak(ctx, ttsKey, cleanText)
                                            }
                                        }
                                    }
                                },
                                onNotInterested = { notInterestedTarget = article },
                                onBookmark = { onBookmarkArticle(article) },
                                onShare = { onShareArticle(article) },
                            )
                        }
                    }
                }
            }
        }

        // Floating back-to-top button (matching BookmarksDrawer style)
        AnimatedVisibility(
            visible = showScrollToTop,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp),
        ) {
            val btnShape = RoundedCornerShape(16.dp)
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .shadow(10.dp, btnShape)
                    .clip(btnShape)
                    .background(Color(0xE608223D))
                    .border(1.2.dp, Color(0x557DD3FC), btnShape)
                    .clickable { scope.launch { listState.animateScrollToItem(0) } },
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

    if (showTopicsDialog) {
        BroFeedTopicsDialog(
            state = state,
            selectedCategory = selectedCategory,
            selectedKeyword = selectedKeyword,
            onToggleFollow = onToggleFollow,
            onUnmuteTopic = onUnmuteTopic,
            onSelectTopic = { topic, wasActive ->
                selectedCategory = BroFeedCategories.FOLLOWED
                selectedKeyword = if (wasActive) null else topic
                showTopicsDialog = false
                scope.launch { listState.animateScrollToItem(0) }
            },
            onClearKeywordIfMatch = { topic ->
                if (selectedKeyword.equals(topic, ignoreCase = true)) {
                    selectedKeyword = null
                }
            },
            onDismiss = { showTopicsDialog = false },
        )
    }

    notInterestedTarget?.let { target ->
        BroFeedNotInterestedDialog(
            target = target,
            onHideArticle = onHideArticle,
            onMuteTopic = onMuteTopic,
            onDismiss = { notInterestedTarget = null },
        )
    }
}
