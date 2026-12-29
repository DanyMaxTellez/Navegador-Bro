package com.danymaxapps.navegadorbro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.danymaxapps.navegadorbro.ai.AiEngineMode
import com.danymaxapps.navegadorbro.ai.BroAiConfig
import com.danymaxapps.navegadorbro.ai.BroGeminiNanoEngine
import com.danymaxapps.navegadorbro.ai.BroGeminiNanoEngine.NanoStatus
import com.danymaxapps.navegadorbro.i18n.BroI18n
import com.danymaxapps.navegadorbro.theme.BroColors
import kotlinx.coroutines.launch

@Composable
fun BroAiSettingsDialog(
    config: BroAiConfig,
    notes: List<String>,
    onAddNote: (text: String, isNewsTopic: Boolean) -> Unit,
    onDeleteNote: (Int) -> Unit,
    onDismiss: () -> Unit,
    onOpenApiKeyPage: () -> Unit,
    onSaved: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(0) } // 0 = General, 1 = Memoria
    var mode by remember { mutableStateOf(config.engineMode) }
    var apiKey by remember { mutableStateOf(config.apiKey) }
    var webSearch by remember { mutableStateOf(config.webSearchEnabled) }
    var nanoStatus by remember { mutableStateOf(NanoStatus.CHECKING) }
    var downloadPct by remember { mutableStateOf<Int?>(null) }
    var memoryDraft by remember { mutableStateOf("") }
    var isNewsTopic by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        nanoStatus = BroGeminiNanoEngine.checkAvailability()
    }

    val shape = RoundedCornerShape(20.dp)
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(Color(0xFF141E30))
                .border(1.dp, BroColors.DockBorder, shape)
                .padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = Color(0xFF818CF8), modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    BroI18n.tr("Ajustes de Bro AI", "Bro AI Settings", "Paramètres Bro AI"),
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.Close, BroI18n.tr("Cerrar", "Close", "Fermer"), tint = Color(0xFFB7C5E3), modifier = Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingsTabPill(
                    label = BroI18n.tr("General", "General", "Général"),
                    selected = tab == 0,
                    icon = Icons.Rounded.Tune,
                    modifier = Modifier.weight(1f),
                    onClick = { tab = 0 },
                )
                SettingsTabPill(
                    label = "${BroI18n.tr("Memoria", "Memory", "Mémoire")} (${notes.size})",
                    selected = tab == 1,
                    icon = Icons.Rounded.Psychology,
                    modifier = Modifier.weight(1f),
                    onClick = { tab = 1 },
                )
            }
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = BroColors.DockBorder)
            Spacer(Modifier.height(10.dp))

            if (tab == 0) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        EngineChip(
                            label = BroI18n.tr("Gemini Nube", "Gemini Cloud", "Gemini Cloud"),
                            selected = mode == AiEngineMode.CLOUD,
                            icon = Icons.Rounded.Cloud,
                            modifier = Modifier.weight(1f),
                            onClick = { mode = AiEngineMode.CLOUD },
                        )
                        EngineChip(
                            label = "Gemini Nano",
                            selected = mode == AiEngineMode.NANO,
                            icon = Icons.Rounded.Memory,
                            modifier = Modifier.weight(1f),
                            onClick = { mode = AiEngineMode.NANO },
                        )
                    }

                    if (mode == AiEngineMode.CLOUD) {
                        OutlinedTextField(
                            value = apiKey,
                            onValueChange = { apiKey = it },
                            label = { Text(BroI18n.tr("API Key de Gemini", "Gemini API Key", "Clé API Gemini"), fontSize = 12.sp) },
                            placeholder = { Text("AIza...", color = BroColors.TextMuted) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color(0xFF818CF8),
                                unfocusedBorderColor = BroColors.DockBorder,
                                focusedLabelColor = Color(0xFF818CF8),
                                unfocusedLabelColor = BroColors.TextMuted,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        TextButton(
                            onClick = { onDismiss(); onOpenApiKeyPage() },
                            contentPadding = PaddingValues(0.dp),
                        ) {
                            Text(
                                BroI18n.tr("Obtener API Key gratis en Google AI Studio", "Get a free API Key on Google AI Studio", "Obtenir une clé API gratuite sur Google AI Studio"),
                                color = Color(0xFF38BDF8),
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                            )
                        }
                    } else {
                        val statusLabel = when (nanoStatus) {
                            NanoStatus.CHECKING -> BroI18n.tr("Comprobando compatibilidad con Android AICore...", "Checking Android AICore compatibility...", "Vérification de la compatibilité Android AICore...")
                            NanoStatus.AVAILABLE -> BroI18n.tr("Gemini Nano disponible y listo (offline)", "Gemini Nano available and ready (offline)", "Gemini Nano disponible et prêt (hors ligne)")
                            NanoStatus.DOWNLOADABLE -> BroI18n.tr("Compatible · Falta descargar modelo en el dispositivo", "Compatible · Model download required", "Compatible · Téléchargement du modèle requis")
                            NanoStatus.DOWNLOADING -> BroI18n.tr("Descargando modelo${downloadPct?.let { " ($it%)" }.orEmpty()}...", "Downloading model${downloadPct?.let { " ($it%)" }.orEmpty()}...", "Téléchargement du modèle${downloadPct?.let { " ($it%)" }.orEmpty()}...")
                            NanoStatus.UNAVAILABLE -> {
                                val err = BroGeminiNanoEngine.lastError
                                if (err.isNullOrBlank()) BroI18n.tr("Este dispositivo no tiene soporte para Gemini Nano (usa Gemini Nube)", "This device does not support Gemini Nano (use Gemini Cloud)", "Cet appareil ne prend pas en charge Gemini Nano (utilisez Gemini Cloud)")
                                else BroI18n.tr("Gemini Nano no disponible ($err)", "Gemini Nano unavailable ($err)", "Gemini Nano indisponible ($err)")
                            }
                        }
                        Text(statusLabel, color = Color(0xFFCBD5E1), fontSize = 12.5.sp, lineHeight = 18.sp)
                        if (nanoStatus == NanoStatus.DOWNLOADABLE) {
                            Button(
                                onClick = {
                                    nanoStatus = NanoStatus.DOWNLOADING
                                    scope.launch {
                                        val ok = BroGeminiNanoEngine.downloadModel { downloadPct = it }
                                        nanoStatus = if (ok) NanoStatus.AVAILABLE else BroGeminiNanoEngine.checkAvailability()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF818CF8)),
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text(BroI18n.tr("Descargar Gemini Nano", "Download Gemini Nano", "Télécharger Gemini Nano"), color = Color.White) }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(BroI18n.tr("Búsqueda en internet", "Web search", "Recherche web"), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(BroI18n.tr("Permite a Bro AI buscar noticias y datos actuales", "Allows Bro AI to search live news and facts", "Permet à Bro AI de rechercher des actualités"), color = BroColors.TextMuted, fontSize = 11.5.sp, lineHeight = 16.sp)
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = webSearch,
                            onCheckedChange = { webSearch = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Color(0xFF818CF8)),
                        )
                    }

                    Button(
                        onClick = {
                            config.engineMode = mode
                            config.apiKey = apiKey
                            config.webSearchEnabled = webSearch
                            onSaved()
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BroColors.AccentBlue),
                        modifier = Modifier.fillMaxWidth().height(44.dp),
                    ) {
                        Text(BroI18n.tr("Guardar", "Save", "Enregistrer"), color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                val submitNote = {
                    val clean = memoryDraft.trim()
                    if (clean.isNotEmpty()) {
                        onAddNote(clean, isNewsTopic)
                        memoryDraft = ""
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MemoryTypeChip(
                        label = BroI18n.tr("Tema de noticias", "News topic", "Sujet d'actualité"),
                        selected = isNewsTopic,
                        icon = Icons.Rounded.Newspaper,
                        modifier = Modifier.weight(1f),
                        onClick = { isNewsTopic = true },
                    )
                    MemoryTypeChip(
                        label = BroI18n.tr("Nota personal", "Personal note", "Note personnelle"),
                        selected = !isNewsTopic,
                        icon = Icons.Rounded.Psychology,
                        modifier = Modifier.weight(1f),
                        onClick = { isNewsTopic = false },
                    )
                }
                Spacer(Modifier.height(8.dp))
                val canAdd = memoryDraft.isNotBlank()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(BroColors.DrawerSurface)
                        .border(1.dp, BroColors.DockBorder, RoundedCornerShape(12.dp))
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (memoryDraft.isEmpty()) {
                            Text(
                                text = if (isNewsTopic) {
                                    BroI18n.tr("Ej: Fórmula 1, Android 16...", "e.g., Formula 1, Android 16...", "Ex : Formule 1, Android 16...")
                                } else {
                                    BroI18n.tr("Ej: Prefiero respuestas cortas...", "e.g., I prefer short answers...", "Ex : Je préfère des réponses courtes...")
                                },
                                color = BroColors.TextMuted,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = memoryDraft,
                            onValueChange = { if (it.length <= 160) memoryDraft = it },
                            singleLine = true,
                            textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                            cursorBrush = SolidColor(Color(0xFF818CF8)),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { submitNote() }),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    IconButton(
                        onClick = submitNote,
                        enabled = canAdd,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (canAdd) Color(0xFF818CF8) else Color(0x22818CF8)),
                    ) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = BroI18n.tr("Añadir", "Add", "Ajouter"),
                            tint = if (canAdd) Color.White else BroColors.TextMuted.copy(alpha = 0.5f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (notes.isEmpty()) {
                    Text(
                        BroI18n.tr(
                            "Añade temas de interés o notas personales arriba, o dile a Bro AI \"Recuerda que...\".",
                            "Add topics of interest or personal notes above, or tell Bro AI \"Remember that...\".",
                            "Ajoutez des sujets d'intérêt ou des notes ci-dessus, ou dites à Bro AI \"Retiens que...\".",
                        ),
                        color = BroColors.TextMuted,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 260.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                                    Icon(Icons.Rounded.DeleteOutline, BroI18n.tr("Olvidar", "Forget", "Oublier"), tint = Color(0xFFF87171), modifier = Modifier.size(18.dp))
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
private fun SettingsTabPill(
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

@Composable
private fun MemoryTypeChip(
    label: String,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(if (selected) Color(0x33818CF8) else BroColors.DrawerSurface)
            .border(1.dp, if (selected) Color(0xFF818CF8) else BroColors.DockBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (selected) Color(0xFFC084FC) else BroColors.TextMuted, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(5.dp))
        Text(
            label,
            color = if (selected) Color.White else BroColors.TextMuted,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun EngineChip(
    label: String,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(if (selected) Color(0x33818CF8) else BroColors.DrawerSurface)
            .border(1.2.dp, if (selected) Color(0xFF818CF8) else BroColors.DockBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, tint = if (selected) Color(0xFFC084FC) else BroColors.TextMuted, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
