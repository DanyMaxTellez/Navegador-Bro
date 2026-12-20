package com.danymaxapps.navegadorbro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danymaxapps.navegadorbro.data.BroBookmark
import com.danymaxapps.navegadorbro.data.HistoryEntry
import com.danymaxapps.navegadorbro.theme.BroColors

data class SearchSuggestion(
    val title: String,
    val url: String,
    val isBookmark: Boolean,
)

fun buildSearchSuggestions(
    query: String,
    bookmarks: List<BroBookmark>,
    history: List<HistoryEntry>,
    limit: Int = 5,
): List<SearchSuggestion> {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return emptyList()
    val seen = HashSet<String>()
    val out = ArrayList<SearchSuggestion>(limit)

    fun norm(url: String) = url.lowercase().removePrefix("https://").removePrefix("http://").removePrefix("www.").trimEnd('/')

    for (bm in bookmarks) {
        if (bm.url == BroBookmark.BRO_AI_URL) continue
        if (bm.title.lowercase().contains(q) || bm.url.lowercase().contains(q)) {
            if (seen.add(norm(bm.url))) {
                out.add(SearchSuggestion(bm.title.ifBlank { bm.host }, bm.url, isBookmark = true))
                if (out.size >= limit) return out
            }
        }
    }
    for (h in history) {
        if (h.title.lowercase().contains(q) || h.url.lowercase().contains(q)) {
            if (seen.add(norm(h.url))) {
                out.add(SearchSuggestion(h.title.ifBlank { h.url }, h.url, isBookmark = false))
                if (out.size >= limit) return out
            }
        }
    }
    return out
}

@Composable
fun SearchSuggestionsCard(
    suggestions: List<SearchSuggestion>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (suggestions.isEmpty()) return
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 165.dp)
            .clip(shape)
            .background(Color(0xF5141E30))
            .border(1.dp, BroColors.DockBorder, shape)
            .verticalScroll(rememberScrollState()),
    ) {
        suggestions.forEachIndexed { idx, s ->
            if (idx > 0) HorizontalDivider(color = BroColors.DockBorder, thickness = 0.5.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(s.url) }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (s.isBookmark) Icons.Rounded.Star else Icons.Rounded.History,
                    contentDescription = null,
                    tint = if (s.isBookmark) BroColors.GoldStar else Color(0xFF38BDF8),
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(s.title, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(s.url.removePrefix("https://").removePrefix("http://"), color = BroColors.TextMuted, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Rounded.NorthWest, contentDescription = null, tint = BroColors.TextMuted, modifier = Modifier.size(14.dp))
            }
        }
    }
}
