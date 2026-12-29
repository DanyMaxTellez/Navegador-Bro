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

@Composable
internal fun BroFeedHeader(
    state: BroFeedState,
    selectedCategory: String,
    selectedKeyword: String?,
    onSelectCategory: (String) -> Unit,
    onSelectKeyword: (String?) -> Unit,
    onOpenTopicsDialog: () -> Unit,
) {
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
                                        onSelectCategory(BroFeedCategories.FOLLOWED)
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
                                        onSelectCategory(cat)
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
                                            .clickable { onOpenTopicsDialog() }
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
                                                .clickable { onSelectKeyword(null) }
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
                                                .clickable { onSelectKeyword(if (sel) null else kw) }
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
