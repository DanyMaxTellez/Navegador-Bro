package com.danymaxapps.navegadorbro.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danymaxapps.navegadorbro.R
import com.danymaxapps.navegadorbro.ai.AiEngineMode
import com.danymaxapps.navegadorbro.ai.BroAiMessage
import com.danymaxapps.navegadorbro.ai.BroAiPageContext
import com.danymaxapps.navegadorbro.ai.BroAiRepository
import com.danymaxapps.navegadorbro.i18n.BroI18n
import com.danymaxapps.navegadorbro.theme.BroColors
import kotlinx.coroutines.launch

@Composable
fun BroAiScreen(
    repo: BroAiRepository,
    bridge: com.danymaxapps.navegadorbro.ai.BroBrowserBridge,
    pageContext: BroAiPageContext?,
    onClearPageContext: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onBack: () -> Unit,
    tabCount: Int = 1,
    onOpenTabs: () -> Unit = {},
    embeddedInTab: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val messages by repo.messages.collectAsState()
    val sessions by repo.sessions.collectAsState()
    val activeSessionId by repo.activeSessionId.collectAsState()
    val memoryNotes by repo.memory.notes.collectAsState()
    val thinking by repo.isThinking.collectAsState()
    val pendingAction by repo.pendingAction.collectAsState()
    val speakingMessageId by repo.speakingMessageId.collectAsState()
    val listState = rememberLazyListState()
    var input by remember { mutableStateOf("") }
    var showSettings by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var engineLabel by remember {
        mutableStateOf(if (repo.config.engineMode == AiEngineMode.NANO) "Gemini Nano" else BroI18n.tr("Gemini Nube", "Gemini Cloud", "Gemini Cloud"))
    }

    val voiceLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
    ) { res ->
        if (res.resultCode == android.app.Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                scope.launch { repo.sendMessage(spoken, pageContext, bridge) }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { repo.stopSpeaking() }
    }

    val lastMsgLen = messages.lastOrNull()?.text?.length ?: 0
    LaunchedEffect(messages.size, lastMsgLen, thinking, pendingAction != null) {
        val totalItems = messages.size + (if (pendingAction != null) 1 else 0) + (if (thinking) 1 else 0)
        if (totalItems > 0) listState.animateScrollToItem(totalItems - 1)
    }

    val containerModifier = if (embeddedInTab) {
        modifier
            .fillMaxWidth()
            .background(BroColors.BgDark)
            .statusBarsPadding()
    } else {
        modifier
            .fillMaxSize()
            .background(BroColors.BgDark)
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
            ) {}
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    }

    Column(modifier = containerModifier) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!embeddedInTab) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBackIos, "Volver", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
            Image(
                painterResource(R.drawable.ic_bro_ai_app),
                contentDescription = "Bro AI",
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { showSettings = true },
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Bro AI", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                Text(engineLabel, color = Color(0xFF818CF8), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
            }
            if (embeddedInTab) {
                IconButton(onClick = onOpenTabs, modifier = Modifier.size(36.dp)) {
                    Box(
                        modifier = Modifier
                            .size(21.dp)
                            .border(1.7.dp, Color(0xFFDDE6F7), RoundedCornerShape(6.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (tabCount > 99) "∞" else "$tabCount",
                            style = TextStyle(
                                color = Color.White,
                                fontSize = 11.sp,
                                lineHeight = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
                            ),
                        )
                    }
                }
            }
            IconButton(onClick = { showHistory = true }, modifier = Modifier.size(36.dp)) {
                Icon(androidx.compose.material.icons.Icons.Rounded.History, "Historial y memoria", tint = Color(0xFFB7C5E3), modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = { repo.newChat(); Toast.makeText(ctx, BroI18n.tr("Nuevo chat", "New chat", "Nouveau chat"), Toast.LENGTH_SHORT).show() }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Rounded.AddComment, BroI18n.tr("Nuevo chat", "New chat", "Nouveau chat"), tint = Color(0xFFB7C5E3), modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = { showSettings = true }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Rounded.Settings, BroI18n.tr("Ajustes", "Settings", "Paramètres"), tint = Color(0xFFB7C5E3), modifier = Modifier.size(20.dp))
            }
        }

        if (pageContext != null) {
            PageContextBanner(
                ctx = pageContext,
                onClear = onClearPageContext,
                onQuickPrompt = { prompt -> scope.launch { repo.sendMessage(prompt, pageContext, bridge) } },
            )
        }

        if (messages.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Image(painterResource(R.drawable.ic_bro_ai_app), null, modifier = Modifier.size(64.dp).clip(RoundedCornerShape(18.dp)))
                    Spacer(Modifier.height(14.dp))
                    Text(BroI18n.tr("Hola, soy Bro AI", "Hi, I'm Bro AI", "Bonjour, je suis Bro AI"), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        BroI18n.tr(
                            "Controlo tus marcadores, categorías, Dock, Escudo Web y memoria personal. Prueba:",
                            "I control your bookmarks, categories, Dock, Web Shield, and personal memory. Try:",
                            "Je gère vos favoris, catégories, Dock, Bouclier Web et mémoire personnelle. Essayez :",
                        ),
                        color = BroColors.TextMuted,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(16.dp))
                    listOf(
                        BroI18n.tr("¿Cuántos marcadores tengo?", "How many bookmarks do I have?", "Combien de favoris ai-je ?"),
                        BroI18n.tr("Analiza y organiza todos mis sitios web", "Analyze and organize all my websites", "Analyse et organise tous mes sites web"),
                        BroI18n.tr("Audita mis marcadores (duplicados y caídos)", "Audit my bookmarks (duplicates & dead links)", "Vérifie mes favoris (doublons et liens morts)"),
                        BroI18n.tr("¿Qué guardas en mi memoria personal?", "What is in my personal memory?", "Que gardes-tu dans ma mémoire personnelle ?"),
                    ).forEach { suggestion ->
                        Text(
                            text = suggestion,
                            color = Color(0xFFE0E7FF),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(BroColors.DrawerSurface)
                                .border(1.dp, BroColors.DockBorder, RoundedCornerShape(14.dp))
                                .clickable { scope.launch { repo.sendMessage(suggestion, pageContext, bridge) } }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(messages, key = { it.id }) { msg ->
                    ChatBubble(
                        msg = msg,
                        isSpeaking = speakingMessageId == msg.id,
                        onCopy = {
                            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Bro AI", msg.text))
                            Toast.makeText(ctx, BroI18n.tr("Copiado", "Copied", "Copié"), Toast.LENGTH_SHORT).show()
                        },
                        onSpeak = { repo.speak(msg.id, msg.text) },
                        onOpenUrl = onOpenUrl,
                    )
                }
                pendingAction?.let { act ->
                    item(key = act.id) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF1E1B3A))
                                .border(1.dp, Color(0xFF818CF8), RoundedCornerShape(16.dp))
                                .padding(12.dp),
                        ) {
                            Text(act.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text(act.detail, color = BroColors.TextMuted, fontSize = 12.sp)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                androidx.compose.material3.Button(
                                    onClick = { repo.confirmPendingAction() },
                                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                                    modifier = Modifier.weight(1f),
                                ) { Text(BroI18n.tr("Confirmar", "Confirm", "Confirmer"), color = Color.White, fontSize = 12.5.sp) }
                                androidx.compose.material3.OutlinedButton(
                                    onClick = { repo.cancelPendingAction() },
                                    modifier = Modifier.weight(1f),
                                ) { Text(BroI18n.tr("Cancelar", "Cancel", "Annuler"), color = Color.White, fontSize = 12.5.sp) }
                            }
                        }
                    }
                }
                if (thinking) {
                    item {
                        Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color(0xFF818CF8))
                            Spacer(Modifier.width(8.dp))
                            Text(BroI18n.tr("Bro AI está trabajando...", "Bro AI is thinking...", "Bro AI réfléchit..."), color = BroColors.TextMuted, fontSize = 12.5.sp)
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(BroColors.DrawerSurface)
                .border(1.dp, BroColors.DockBorder, RoundedCornerShape(22.dp))
                .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.weight(1f)) {
                if (input.isEmpty()) Text(BroI18n.tr("Pregunta o da una orden a Bro AI...", "Ask or give Bro AI a command...", "Demandez ou donnez un ordre à Bro AI..."), color = BroColors.TextMuted, fontSize = 14.sp)
                BasicTextField(
                    value = input,
                    onValueChange = { input = it },
                    textStyle = TextStyle(color = Color.White, fontSize = 14.5.sp),
                    cursorBrush = SolidColor(Color(0xFF818CF8)),
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            IconButton(
                onClick = {
                    try {
                        val intent = android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, BroI18n.tr("Habla con Bro AI", "Speak to Bro AI", "Parlez à Bro AI"))
                        }
                        voiceLauncher.launch(intent)
                    } catch (_: Exception) {
                        Toast.makeText(ctx, BroI18n.tr("Dictado por voz no disponible", "Voice input unavailable", "Dictée vocale indisponible"), Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.size(34.dp),
            ) {
                Icon(Icons.Rounded.Mic, "Voz", tint = Color(0xFFB7C5E3), modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(4.dp))
            IconButton(
                onClick = {
                    val q = input.trim()
                    if (q.isNotEmpty() && !thinking) {
                        input = ""
                        scope.launch { repo.sendMessage(q, pageContext, bridge) }
                    }
                },
                modifier = Modifier.size(34.dp),
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.Send,
                    "Enviar",
                    tint = if (input.isNotBlank()) Color(0xFF818CF8) else Color(0xFFB7C5E3),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }

    if (showHistory) {
        BroAiHistoryDialog(
            sessions = sessions,
            activeSessionId = activeSessionId,
            notes = memoryNotes,
            onSelectSession = { repo.selectSession(it) },
            onDeleteSession = { repo.deleteSession(it) },
            onDeleteNote = { repo.memory.removeAt(it) },
            onDismiss = { showHistory = false },
        )
    }

    if (showSettings) {
        BroAiSettingsDialog(
            config = repo.config,
            onDismiss = { showSettings = false },
            onOpenApiKeyPage = { onOpenUrl("https://aistudio.google.com/apikey") },
            onSaved = {
                engineLabel = if (repo.config.engineMode == AiEngineMode.NANO) "Gemini Nano" else BroI18n.tr("Gemini Nube", "Gemini Cloud", "Gemini Cloud")
                Toast.makeText(ctx, BroI18n.tr("Configuración de Bro AI guardada", "Bro AI settings saved", "Paramètres Bro AI enregistrés"), Toast.LENGTH_SHORT).show()
            },
        )
    }
}

@Composable
private fun PageContextBanner(ctx: BroAiPageContext, onClear: () -> Unit, onQuickPrompt: (String) -> Unit) {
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
private fun ChatBubble(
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
