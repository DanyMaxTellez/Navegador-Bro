package com.danymaxapps.navegadorbro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.window.Dialog
import com.danymaxapps.navegadorbro.ai.BroAiSession
import com.danymaxapps.navegadorbro.theme.BroColors

@Composable
fun BroAiHistoryDialog(
    sessions: List<BroAiSession>,
    activeSessionId: String,
    notes: List<String>,
    onSelectSession: (String) -> Unit,
    onDeleteSession: (String) -> Unit,
    onDeleteNote: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var tab by remember { mutableIntStateOf(0) } // 0 = Chats, 1 = Memoria
    val shape = RoundedCornerShape(20.dp)
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(Color(0xFF141E30))
                .border(1.dp, BroColors.DockBorder, shape)
                .padding(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Bro AI · Historial y Memoria", "Bro AI · History & Memory", "Bro AI · Historique et Mémoire"), color = Color.White, fontSize = 15.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.Close, "Close", tint = Color(0xFFB7C5E3), modifier = Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TabPill("Chats (${sessions.size})", tab == 0, Icons.Rounded.Forum, Modifier.weight(1f)) { tab = 0 }
                TabPill("${com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Memoria", "Memory", "Mémoire")} (${notes.size})", tab == 1, Icons.Rounded.Psychology, Modifier.weight(1f)) { tab = 1 }
            }
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = BroColors.DockBorder)
            Spacer(Modifier.height(8.dp))

            if (tab == 0) {
                if (sessions.isEmpty()) {
                    Text(com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Aún no hay conversaciones guardadas.", "No saved conversations yet.", "Aucune conversation enregistrée."), color = BroColors.TextMuted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 18.dp))
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(sessions, key = { it.id }) { s ->
                            val active = s.id == activeSessionId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) Color(0x33818CF8) else BroColors.DrawerSurface)
                                    .border(1.dp, if (active) Color(0xFF818CF8) else BroColors.DockBorder, RoundedCornerShape(12.dp))
                                    .clickable { onSelectSession(s.id); onDismiss() }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(s.title, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${s.messages.size} ${com.danymaxapps.navegadorbro.i18n.BroI18n.tr("mensajes", "messages", "messages")}", color = BroColors.TextMuted, fontSize = 11.sp)
                                }
                                IconButton(onClick = { onDeleteSession(s.id) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Rounded.DeleteOutline, "Delete", tint = Color(0xFFF87171), modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            } else {
                if (notes.isEmpty()) {
                    Text(
                        com.danymaxapps.navegadorbro.i18n.BroI18n.tr(
                            "Dile a Bro AI \"Recuerda que...\" o \"Guarda esta nota...\" para guardar preferencias privadas aquí.",
                            "Tell Bro AI \"Remember that...\" to save private preferences here.",
                            "Dites à Bro AI \"Retiens que...\" pour enregistrer des préférences privées ici.",
                        ),
                        color = BroColors.TextMuted,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(vertical = 18.dp),
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        itemsIndexed(notes) { idx, note ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(BroColors.DrawerSurface)
                                    .border(1.dp, BroColors.DockBorder, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(note, color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                IconButton(onClick = { onDeleteNote(idx) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Rounded.DeleteOutline, "Olvidar", tint = Color(0xFFF87171), modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabPill(
    label: String,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(if (selected) Color(0x33818CF8) else BroColors.DrawerSurface)
            .border(1.dp, if (selected) Color(0xFF818CF8) else BroColors.DockBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (selected) Color(0xFFC084FC) else BroColors.TextMuted, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
