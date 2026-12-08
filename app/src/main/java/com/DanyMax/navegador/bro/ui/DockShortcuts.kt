package com.DanyMax.navegador.bro.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.DanyMax.navegador.bro.data.BroBookmark
import com.DanyMax.navegador.bro.theme.BroDimens

/** Fixed-size symmetric 5-slot dock shortcuts row (keeps constant icon size when < 5). */
@Composable
fun DockShortcuts(
    shortcuts: List<BroBookmark>,
    onOpen: (BroBookmark) -> Unit,
    onLongPress: (BroBookmark, IntOffset) -> Unit,
    modifier: Modifier = Modifier,
) {
    val items = shortcuts.take(5)
    if (items.isEmpty()) return
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val tileSize = ((maxWidth - 40.dp) / 5).coerceIn(46.dp, 62.dp)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { bm ->
                Box(modifier = Modifier.size(tileSize)) {
                    BookmarkTile(
                        bookmark = bm,
                        showLabel = false,
                        onTap = { onOpen(bm) },
                        onLongPress = { pos -> onLongPress(bm, pos) },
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
) {
    val bg = Color(bookmark.colorArgb)
    val letter = bookmark.title.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    val shape = RoundedCornerShape(BroDimens.ShortcutRadius)
    val outerClip = if (showLabel) RoundedCornerShape(8.dp) else shape
    var anchorPos by remember { mutableStateOf(IntOffset.Zero) }

    Column(
        modifier = modifier
            .onGloballyPositioned { coords ->
                val p = coords.positionInWindow()
                anchorPos = IntOffset((p.x + coords.size.width / 2f).toInt(), p.y.toInt())
            }
            .clip(outerClip)
            .combinedClickable(onClick = onTap, onLongClick = { onLongPress(anchorPos) }),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (bookmark.url == BroBookmark.BRO_AI_URL) {
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(com.DanyMax.navegador.bro.R.drawable.ic_bro_ai_app),
                contentDescription = bookmark.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .shadow(6.dp, shape)
                    .clip(shape),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .shadow(6.dp, shape)
                    .clip(shape)
                    .background(bg)
                    .border(1.dp, Color(0x38FFFFFF), shape)
                    .padding(9.dp),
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
                    if (bookmark.host.isNotEmpty()) {
                        var stage by remember(bookmark.url) { mutableIntStateOf(0) }
                        val iconUrl = when (stage) {
                            0 -> "https://www.google.com/s2/favicons?sz=128&domain=${bookmark.host}"
                            1 -> "https://icons.duckduckgo.com/ip3/${bookmark.host}.ico"
                            2 -> "https://${bookmark.host}/favicon.ico"
                            else -> ""
                        }
                        if (iconUrl.isNotEmpty()) {
                            SubcomposeAsyncImage(
                                model = iconUrl,
                                contentDescription = bookmark.title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize(),
                                onError = { if (stage < 3) stage++ },
                                loading = { FallbackLetter(letter, bg) },
                                error = { FallbackLetter(letter, bg) },
                            )
                        } else {
                            FallbackLetter(letter, bg)
                        }
                    } else {
                        FallbackLetter(letter, bg)
                    }
                }
            }
        }
        if (showLabel) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = bookmark.title,
                color = Color.White,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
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
