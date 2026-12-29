package com.danymaxapps.navegadorbro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.NotInterested
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.danymaxapps.navegadorbro.feed.BroFeedCategories
import com.danymaxapps.navegadorbro.feed.BroFeedPalette
import com.danymaxapps.navegadorbro.feed.FeedArticle
import com.danymaxapps.navegadorbro.i18n.BroI18n

@Composable
internal fun DailyBriefCard(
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
internal fun FeedArticleCard(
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f, fill = false)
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
                    Text(relTime, color = Color(0xE6FFFFFF), fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1)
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
                            .padding(horizontal = 11.dp, vertical = 7.dp),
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
                        .size(36.dp)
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
                            modifier = Modifier.size(18.dp),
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
internal fun CardActionBubble(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(Color(0x33000000))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = Color.White, modifier = Modifier.size(18.dp))
    }
}

internal fun categoryLabel(cat: String): String = when (cat) {
    BroFeedCategories.FOR_YOU -> BroI18n.tr("Para ti", "For you", "Pour vous")
    BroFeedCategories.TOP -> BroI18n.tr("Portada", "Top", "À la une")
    BroFeedCategories.TECH -> BroI18n.tr("Tecnología", "Tech", "Tech")
    BroFeedCategories.WORLD -> BroI18n.tr("Mundo", "World", "Monde")
    BroFeedCategories.SPORTS -> BroI18n.tr("Deportes", "Sports", "Sports")
    BroFeedCategories.SCIENCE -> BroI18n.tr("Ciencia", "Science", "Science")
    BroFeedCategories.ENTERTAINMENT -> BroI18n.tr("Cine y TV", "Entertainment", "Culture")
    else -> cat
}

internal fun formatRelativeTime(tsMs: Long): String {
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
