package com.danymaxapps.navegadorbro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danymaxapps.navegadorbro.ai.BroAiMessage
import com.danymaxapps.navegadorbro.ai.BroAiPageContext
import com.danymaxapps.navegadorbro.i18n.BroI18n
import com.danymaxapps.navegadorbro.theme.BroColors

@Composable
internal fun PageContextBanner(ctx: BroAiPageContext, onClear: () -> Unit, onQuickPrompt: (String) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF132238))
            .border(1.dp, Color(0x5538BDF8), RoundedCornerShape(14.dp))
            .padding(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Language, null, tint = Color(0xFF38BDF8), modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Web: ${ctx.title}", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text(
                BroI18n.tr("Quitar", "Remove", "Retirer"),
                color = Color(0xFF38BDF8),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onClear)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                BroI18n.tr("Resumir página", "Summarize page", "Résumer la page") to
                    BroI18n.tr("Resume esta página en puntos clave claros.", "Summarize this page in clear bullet points.", "Résume cette page en points clés clairs."),
                BroI18n.tr("Explicar sencillo", "Explain simply", "Expliquer simplement") to
                    BroI18n.tr("Explícame el contenido de esta página de forma sencilla.", "Explain the content of this page simply.", "Explique-moi le contenu de cette page simplement."),
                BroI18n.tr("Pasos / datos", "Steps / facts", "Étapes / faits") to
                    BroI18n.tr("Extrae los pasos, requisitos o datos más importantes de esta página.", "Extract the most important steps, requirements, or facts from this page.", "Extrais les étapes, exigences ou données les plus importantes de cette page."),
                BroI18n.tr("Investigar más", "Research more", "Rechercher plus") to
                    BroI18n.tr("Busca en internet más información actualizada sobre el tema de esta página.", "Search the web for more up-to-date information on this page's topic.", "Recherche sur Internet des informations plus récentes sur le sujet de cette page."),
            ).forEach { (label, prompt) ->
                Text(
                    text = label,
                    color = Color(0xFFE0F2FE),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0x3338BDF8))
                        .clickable { onQuickPrompt(prompt) }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }
    }
}

@Composable
internal fun ChatBubble(
    msg: BroAiMessage,
    isSpeaking: Boolean,
    onCopy: () -> Unit,
    onSpeak: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (msg.isUser) Alignment.End else Alignment.Start,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 310.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (msg.isUser) Color(0xFF2563EB) else Color(0xFF141E30))
                .border(1.dp, if (msg.isUser) Color(0x44FFFFFF) else BroColors.DockBorder, RoundedCornerShape(16.dp))
                .padding(12.dp),
        ) {
            val renderedText = remember(msg.text, msg.isUser, onOpenUrl) {
                if (msg.isUser) androidx.compose.ui.text.AnnotatedString(msg.text) else formatBroMarkdown(msg.text, onOpenUrl)
            }
            Text(renderedText, color = Color.White, fontSize = 14.sp, lineHeight = 20.sp)
            if (!msg.isUser) {
                if (msg.sources.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        msg.sources.forEach { src ->
                            Text(
                                text = "↗ ${src.title}",
                                color = Color(0xFF38BDF8),
                                fontSize = 11.sp,
                                maxLines = 1,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0x2238BDF8))
                                    .clickable { onOpenUrl(src.url) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
                Row(modifier = Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onCopy),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.ContentCopy, BroI18n.tr("Copiar", "Copy", "Copier"), tint = BroColors.TextMuted, modifier = Modifier.size(17.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onSpeak),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isSpeaking) androidx.compose.material.icons.Icons.Rounded.StopCircle else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = if (isSpeaking) BroI18n.tr("Detener lectura", "Stop reading") else BroI18n.tr("Leer", "Read aloud"),
                            tint = if (isSpeaking) Color(0xFF818CF8) else BroColors.TextMuted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}
