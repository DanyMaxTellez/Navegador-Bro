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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.NotInterested
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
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
                if (state.followedTopics.isEmpty()) {
                    emptyList()
                } else if (!selectedKeyword.isNullOrBlank()) {
                    val q = selectedKeyword!!.lowercase()
                    state.articles.filter { a ->
                        a.topic.equals(selectedKeyword, ignoreCase = true) ||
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
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Rounded.Newspaper,
                                contentDescription = null,
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(26.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Bro Feed",
                                    color = Color.White,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                )
                                Text(
                                    BroI18n.tr("Discover · Familia Bro", "Discover · Familia Bro", "Discover · Familia Bro"),
                                    color = Color(0xC8E2E8F0),
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        // Category chips with Inbox-style "Seguidos" tab to the left of "Para ti"
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            item(key = "followed_inbox_tab") {
                                val countSuffix = if (state.followedTopics.isNotEmpty()) " (${state.followedTopics.size})" else ""
                                val isFollowedSelected = selectedCategory == BroFeedCategories.FOLLOWED
                                FilterChip(
                                    selected = isFollowedSelected,
                                    onClick = {
                                        selectedCategory = BroFeedCategories.FOLLOWED
                                        selectedKeyword = null
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Rounded.Inbox,
                                            contentDescription = null,
                                            tint = if (isFollowedSelected) Color(0xFF001E36) else Color(0xFF7DD3FC),
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                    label = {
                                        Text(
                                            BroI18n.tr("Seguidos$countSuffix", "Following$countSuffix", "Suivis$countSuffix"),
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Color(0xFF38BDF8),
                                        selectedLabelColor = Color(0xFF001E36),
                                        containerColor = Color(0x3DFFFFFF),
                                        labelColor = Color.White,
                                    ),
                                )
                            }
                            items(BroFeedCategories.ALL) { cat ->
                                FilterChip(
                                    selected = selectedCategory == cat,
                                    onClick = {
                                        selectedCategory = cat
                                        selectedKeyword = null
                                    },
                                    label = { Text(categoryLabel(cat), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Color(0xFF38BDF8),
                                        selectedLabelColor = Color(0xFF001E36),
                                        containerColor = Color(0x33FFFFFF),
                                        labelColor = Color.White,
                                    ),
                                )
                            }
                        }

                        // Keyword filter bar inside "Seguidos" tab
                        if (selectedCategory == BroFeedCategories.FOLLOWED) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                item(key = "manage_keywords_btn") {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(Color(0x4438BDF8))
                                            .border(1.dp, Color(0x887DD3FC), RoundedCornerShape(999.dp))
                                            .clickable { showTopicsDialog = true }
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(Icons.Rounded.Add, null, tint = Color.White, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            BroI18n.tr("Gestionar", "Manage", "Gérer"),
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                                if (state.followedTopics.isNotEmpty()) {
                                    item(key = "kw_all") {
                                        val allSel = selectedKeyword == null
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(if (allSel) Color(0xFFFFFFFF) else Color(0x28FFFFFF))
                                                .clickable { selectedKeyword = null }
                                                .padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                BroI18n.tr("Todas", "All", "Tous"),
                                                color = if (allSel) Color(0xFF001E36) else Color.White,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                    items(state.followedTopics) { kw ->
                                        val sel = selectedKeyword.equals(kw, ignoreCase = true)
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(if (sel) Color(0xFFFFFFFF) else Color(0x28FFFFFF))
                                                .clickable { selectedKeyword = if (sel) null else kw }
                                                .padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                kw,
                                                color = if (sel) Color(0xFF001E36) else Color.White,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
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
                                        else -> state.error.ifBlank {
                                            BroI18n.tr(
                                                "Desliza hacia abajo para cargar las noticias del día",
                                                "Pull down to load today's news",
                                                "Tirez vers le bas pour charger les actualités",
                                            )
                                        }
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
        var newTopicText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showTopicsDialog = false },
            containerColor = Color(0xFF0A223D),
            titleContentColor = Color.White,
            textContentColor = Color(0xFFE2E8F0),
            shape = RoundedCornerShape(22.dp),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Inbox, null, tint = Color(0xFF38BDF8), modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        BroI18n.tr("Mis seguidos", "My following", "Mes suivis"),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp,
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Add a custom keyword manually
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = newTopicText,
                            onValueChange = { newTopicText = it },
                            placeholder = {
                                Text(
                                    BroI18n.tr("Ej: Google Antigravity, IA, Samsung...", "e.g. Google Antigravity, AI...", "Ex: Google Antigravity, IA..."),
                                    fontSize = 13.sp,
                                    color = Color(0x99CBD5E1),
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color(0xFF38BDF8),
                                unfocusedBorderColor = Color(0x55FFFFFF),
                                cursorColor = Color(0xFF38BDF8),
                            ),
                        )
                        val trimmed = newTopicText.trim()
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (trimmed.isNotEmpty()) Color(0xFF38BDF8) else Color(0x28FFFFFF))
                                .clickable(enabled = trimmed.isNotEmpty()) {
                                    val alreadyFollowed = state.followedTopics.any { it.equals(trimmed, ignoreCase = true) }
                                    if (!alreadyFollowed) {
                                        onToggleFollow(trimmed)
                                    }
                                    newTopicText = ""
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.Add,
                                contentDescription = BroI18n.tr("Seguir palabra clave", "Follow keyword", "Suivre"),
                                tint = if (trimmed.isNotEmpty()) Color(0xFF001E36) else Color(0x88FFFFFF),
                            )
                        }
                    }

                    // Followed keywords list
                    Text(
                        BroI18n.tr(
                            "Palabras clave seguidas (${state.followedTopics.size})",
                            "Followed keywords (${state.followedTopics.size})",
                            "Mots-clés suivis (${state.followedTopics.size})",
                        ),
                        color = Color(0xFF7DD3FC),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    if (state.followedTopics.isEmpty()) {
                        Text(
                            BroI18n.tr(
                                "Aún no sigues ninguna palabra clave. Añade una arriba (ej. Google Antigravity) o pulsa «Seguir» en cualquier noticia.",
                                "You are not following any keywords yet. Add one above or tap «Follow» on any article.",
                                "Vous ne suivez aucun mot-clé. Ajoutez-en un ci-dessus.",
                            ),
                            color = Color(0xB8CBD5E1),
                            fontSize = 12.5.sp,
                            lineHeight = 17.sp,
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.followedTopics.forEach { topic ->
                                val isActiveFilter = selectedCategory == BroFeedCategories.FOLLOWED &&
                                    selectedKeyword.equals(topic, ignoreCase = true)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (isActiveFilter) Color(0x4438BDF8) else Color(0x22FFFFFF))
                                        .border(
                                            1.dp,
                                            if (isActiveFilter) Color(0x997DD3FC) else Color(0x33FFFFFF),
                                            RoundedCornerShape(14.dp),
                                        )
                                        .clickable {
                                            selectedCategory = BroFeedCategories.FOLLOWED
                                            selectedKeyword = if (isActiveFilter) null else topic
                                            showTopicsDialog = false
                                            scope.launch { listState.animateScrollToItem(0) }
                                        }
                                        .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Rounded.Check, null, tint = Color(0xFF7DD3FC), modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(topic, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            BroI18n.tr("Tocar para ver sus noticias", "Tap to filter its news", "Toucher pour filtrer"),
                                            color = Color(0x99CBD5E1),
                                            fontSize = 11.sp,
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            if (selectedKeyword.equals(topic, ignoreCase = true)) {
                                                selectedKeyword = null
                                            }
                                            onToggleFollow(topic)
                                        },
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = BroI18n.tr("Dejar de seguir", "Unfollow", "Ne plus suivre"),
                                            tint = Color(0xFFFCA5A5),
                                            modifier = Modifier.size(17.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Muted topics section (if any)
                    if (state.mutedTopics.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            BroI18n.tr(
                                "Temas ocultos (${state.mutedTopics.size})",
                                "Muted topics (${state.mutedTopics.size})",
                                "Sujets masqués (${state.mutedTopics.size})",
                            ),
                            color = Color(0xFFFCA5A5),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.mutedTopics.forEach { muted ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0x22EF4444))
                                        .padding(start = 12.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Rounded.Block, null, tint = Color(0xFFFCA5A5), modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        muted,
                                        color = Color(0xFFE2E8F0),
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(onClick = { onUnmuteTopic(muted) }) {
                                        Text(
                                            BroI18n.tr("Restaurar", "Restore", "Restaurer"),
                                            color = Color(0xFF7DD3FC),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTopicsDialog = false }) {
                    Text(BroI18n.tr("Listo", "Done", "Terminé"), color = Color(0xFF7DD3FC), fontWeight = FontWeight.Bold)
                }
            },
        )
    }

    notInterestedTarget?.let { target ->
        val topicKey = target.topic.ifBlank { target.source }
        AlertDialog(
            onDismissRequest = { notInterestedTarget = null },
            containerColor = Color(0xFF0A223D),
            titleContentColor = Color.White,
            textContentColor = Color(0xFFE2E8F0),
            icon = { Icon(Icons.Rounded.NotInterested, null, tint = Color(0xFFFCA5A5)) },
            title = {
                Text(
                    BroI18n.tr("No me interesa", "Not interested", "Pas intéressé"),
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        BroI18n.tr(
                            "Elige cómo ajustar tu Bro Feed (también se sincroniza con Bro AI):",
                            "Choose how to tune your Bro Feed (also synced with Bro AI):",
                            "Choisissez comment ajuster Bro Feed (synchronisé avec Bro AI) :",
                        ),
                        fontSize = 13.sp,
                        color = Color(0xFFCBD5E1),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0x26FFFFFF))
                            .clickable {
                                notInterestedTarget = null
                                onHideArticle(target)
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.VisibilityOff, null, tint = Color(0xFF7DD3FC), modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            BroI18n.tr("Ocultar solo esta noticia", "Hide only this article", "Masquer cet article"),
                            color = Color.White,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0x33EF4444))
                            .border(1.dp, Color(0x55FCA5A5), RoundedCornerShape(14.dp))
                            .clickable {
                                notInterestedTarget = null
                                onMuteTopic(topicKey)
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Block, null, tint = Color(0xFFFCA5A5), modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            BroI18n.tr(
                                "No mostrar más de «$topicKey»",
                                "Show less from «$topicKey»",
                                "Ne plus afficher «$topicKey»",
                            ),
                            color = Color.White,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { notInterestedTarget = null }) {
                    Text(BroI18n.tr("Cancelar", "Cancel", "Annuler"), color = Color(0xFF7DD3FC))
                }
            },
        )
    }
}

@Composable
private fun DailyBriefCard(
    brief: String,
    loading: Boolean,
    error: String,
    onCopy: () -> Unit,
    onAskBroAi: () -> Unit,
    onRegenerate: () -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    var expanded by remember(brief) { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF4F46E5), Color(0xFF312E81)),
                ),
            )
            .border(1.dp, Color(0x4DFFFFFF), shape)
            .clickable(enabled = brief.isNotBlank()) { expanded = !expanded }
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.AutoAwesome, null, tint = Color(0xFFFDE68A), modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                BroI18n.tr("Resumen del día · Bro AI", "Daily Brief · Bro AI", "Résumé du jour · Bro AI"),
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.weight(1f),
            )
            if (brief.isNotBlank() && !loading) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color(0x33FFFFFF))
                        .clickable(onClick = onCopy),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.ContentCopy,
                        contentDescription = BroI18n.tr("Copiar resumen", "Copy summary", "Copier"),
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Spacer(Modifier.width(6.dp))
            }
            if (loading) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(20.dp),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color(0x33FFFFFF))
                        .clickable(onClick = onRegenerate),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = BroI18n.tr("Regenerar resumen", "Regenerate summary", "Régénérer"),
                        tint = Color.White,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        when {
            loading && brief.isBlank() -> {
                Text(
                    BroI18n.tr(
                        "Bro AI está resumiendo las noticias más importantes de hoy...",
                        "Bro AI is summarizing today's top stories...",
                        "Bro AI résume les actualités du jour...",
                    ),
                    color = Color(0xE6E0E7FF),
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
            }
            brief.isNotBlank() -> {
                val formatted = remember(brief) { formatBroMarkdown(brief, onOpenUrl = {}) }
                Text(
                    text = formatted,
                    color = Color(0xFFF8FAFC),
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                    maxLines = if (expanded) Int.MAX_VALUE else 4,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0x33FFFFFF))
                            .border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(999.dp))
                            .clickable { expanded = !expanded }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (expanded) {
                                BroI18n.tr("Contraer", "Show less", "Réduire")
                            } else {
                                BroI18n.tr("Ver completo", "Read more", "Lire plus")
                            },
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0x5538BDF8))
                            .border(1.dp, Color(0x887DD3FC), RoundedCornerShape(999.dp))
                            .clickable(onClick = onAskBroAi)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, null, tint = Color(0xFFFDE68A), modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = BroI18n.tr("Preguntar a Bro AI", "Ask Bro AI", "Demander à Bro AI"),
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            else -> {
                Text(
                    text = error.ifBlank {
                        BroI18n.tr(
                            "Genera un resumen rápido de las noticias de hoy con Bro AI.",
                            "Generate a quick summary of today's news with Bro AI.",
                            "Générez un résumé rapide des actualités avec Bro AI.",
                        )
                    },
                    color = Color(0xE6E0E7FF),
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0x33FFFFFF))
                        .border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(999.dp))
                        .clickable(onClick = onRegenerate)
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = Color(0xFFFDE68A), modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        BroI18n.tr("Generar resumen", "Generate summary", "Générer le résumé"),
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun FeedArticleCard(
    article: FeedArticle,
    topicLabel: String,
    isFollowed: Boolean,
    isSpeaking: Boolean,
    isLoadingTts: Boolean,
    onOpen: () -> Unit,
    onToggleFollow: () -> Unit,
    onToggleSpeak: () -> Unit,
    onNotInterested: () -> Unit,
    onBookmark: () -> Unit,
    onShare: () -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    val relTime = remember(article.publishedAtMs) { formatRelativeTime(article.publishedAtMs) }
    val baseColor = remember(article.colorArgb, article.id) {
        val raw = if (article.colorArgb != 0L) article.colorArgb else BroFeedPalette.colorForKey(article.source.ifBlank { article.id })
        Color(raw)
    }
    val darkerColor = remember(baseColor) { lerp(baseColor, Color.Black, 0.24f) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.verticalGradient(listOf(baseColor, darkerColor)))
            .border(1.dp, Color(0x38FFFFFF), shape)
            .clickable(onClick = onOpen),
    ) {
        if (article.imageUrl.startsWith("http")) {
            SubcomposeAsyncImage(
                model = article.imageUrl,
                contentDescription = article.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(168.dp),
            )
        }
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0x33000000))
                        .padding(horizontal = 9.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = article.source,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.weight(1f))
                if (relTime.isNotBlank()) {
                    Text(relTime, color = Color(0xE6FFFFFF), fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = article.title,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 21.5.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            if (article.summary.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = article.summary,
                    color = Color(0xEBFFFFFF),
                    fontSize = 12.5.sp,
                    lineHeight = 17.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Follow topic pill -> syncs directly to BroAiMemory!
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (isFollowed) Color(0x55FFFFFF) else Color(0x38000000))
                            .border(
                                1.dp,
                                if (isFollowed) Color(0xBBFFFFFF) else Color(0x44FFFFFF),
                                RoundedCornerShape(999.dp),
                            )
                            .clickable(onClick = onToggleFollow)
                            .padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            if (isFollowed) Icons.Rounded.Check else Icons.Rounded.Add,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (isFollowed) {
                                BroI18n.tr("Siguiendo", "Following", "Suivi")
                            } else {
                                BroI18n.tr("Seguir · $topicLabel", "Follow · $topicLabel", "Suivre · $topicLabel")
                            },
                            color = Color.White,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                // TTS speak/stop button right to the left of Not Interested
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(if (isSpeaking || isLoadingTts) Color(0x66FFFFFF) else Color(0x33000000))
                        .clickable(onClick = onToggleSpeak),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isLoadingTts) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(15.dp),
                        )
                    } else {
                        Icon(
                            if (isSpeaking) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = BroI18n.tr("Escuchar noticia", "Read aloud", "Lire à voix haute"),
                            tint = Color.White,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
                CardActionBubble(
                    icon = Icons.Rounded.NotInterested,
                    contentDescription = BroI18n.tr("No me interesa", "Not interested", "Pas intéressé"),
                    onClick = onNotInterested,
                )
                CardActionBubble(
                    icon = Icons.Rounded.BookmarkAdd,
                    contentDescription = BroI18n.tr("Guardar", "Save", "Enregistrer"),
                    onClick = onBookmark,
                )
                CardActionBubble(
                    icon = Icons.Rounded.Share,
                    contentDescription = BroI18n.tr("Compartir", "Share", "Partager"),
                    onClick = onShare,
                )
            }
        }
    }
}

@Composable
private fun CardActionBubble(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(Color(0x33000000))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = Color.White, modifier = Modifier.size(17.dp))
    }
}

private fun categoryLabel(cat: String): String = when (cat) {
    BroFeedCategories.FOR_YOU -> BroI18n.tr("Para ti", "For you", "Pour vous")
    BroFeedCategories.TOP -> BroI18n.tr("Portada", "Top", "À la une")
    BroFeedCategories.TECH -> BroI18n.tr("Tecnología", "Tech", "Tech")
    BroFeedCategories.WORLD -> BroI18n.tr("Mundo", "World", "Monde")
    BroFeedCategories.SPORTS -> BroI18n.tr("Deportes", "Sports", "Sports")
    BroFeedCategories.SCIENCE -> BroI18n.tr("Ciencia", "Science", "Science")
    BroFeedCategories.ENTERTAINMENT -> BroI18n.tr("Cine y TV", "Entertainment", "Culture")
    else -> cat
}

private fun formatRelativeTime(tsMs: Long): String {
    if (tsMs <= 0L) return ""
    val diffMin = ((System.currentTimeMillis() - tsMs) / 60_000L).coerceAtLeast(0L)
    return when {
        diffMin < 2 -> BroI18n.tr("ahora", "now", "maintenant")
        diffMin < 60 -> BroI18n.tr("hace ${diffMin} min", "${diffMin}m ago", "il y a ${diffMin} min")
        diffMin < 24 * 60 -> {
            val h = diffMin / 60
            BroI18n.tr("hace ${h} h", "${h}h ago", "il y a ${h} h")
        }
        else -> {
            val d = diffMin / (24 * 60)
            BroI18n.tr("hace ${d} d", "${d}d ago", "il y a ${d} j")
        }
    }
}
