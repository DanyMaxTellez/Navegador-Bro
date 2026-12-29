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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.NotInterested
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danymaxapps.navegadorbro.feed.BroFeedCategories
import com.danymaxapps.navegadorbro.feed.BroFeedState
import com.danymaxapps.navegadorbro.feed.FeedArticle
import com.danymaxapps.navegadorbro.i18n.BroI18n
import kotlinx.coroutines.launch

@Composable
internal fun BroFeedTopicsDialog(
    state: BroFeedState,
    selectedCategory: String,
    selectedKeyword: String?,
    onToggleFollow: (String) -> Unit,
    onUnmuteTopic: (String) -> Unit,
    onSelectTopic: (topic: String, wasActiveFilter: Boolean) -> Unit,
    onClearKeywordIfMatch: (String) -> Unit,
    onDismiss: () -> Unit,
) {
        var newTopicText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = onDismiss,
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
                                            onSelectTopic(topic, isActiveFilter)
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
                                            onClearKeywordIfMatch(topic)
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
                TextButton(onClick = onDismiss) {
                    Text(BroI18n.tr("Listo", "Done", "Terminé"), color = Color(0xFF7DD3FC), fontWeight = FontWeight.Bold)
                }
            },
        )
}

@Composable
internal fun BroFeedNotInterestedDialog(
    target: FeedArticle,
    onHideArticle: (FeedArticle) -> Unit,
    onMuteTopic: (String) -> Unit,
    onDismiss: () -> Unit,
) {
        val topicKey = target.topic.ifBlank { target.source }
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = Color(0xFF0A223D),
            titleContentColor = Color.White,
            textContentColor = Color(0xFFE2E8F0),
            shape = RoundedCornerShape(com.danymaxapps.navegadorbro.theme.BroDimens.DialogRadius),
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
                                onDismiss()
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
                                onDismiss()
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
                TextButton(onClick = onDismiss) {
                    Text(BroI18n.tr("Cancelar", "Cancel", "Annuler"), color = Color(0xFF7DD3FC))
                }
            },
        )
}
