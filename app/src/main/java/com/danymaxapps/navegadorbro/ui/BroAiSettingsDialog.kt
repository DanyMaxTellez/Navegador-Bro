package com.danymaxapps.navegadorbro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Memory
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.danymaxapps.navegadorbro.ai.AiEngineMode
import com.danymaxapps.navegadorbro.ai.BroAiConfig
import com.danymaxapps.navegadorbro.ai.BroGeminiNanoEngine
import com.danymaxapps.navegadorbro.ai.BroGeminiNanoEngine.NanoStatus
import com.danymaxapps.navegadorbro.theme.BroColors
import kotlinx.coroutines.launch

@Composable
fun BroAiSettingsDialog(
    config: BroAiConfig,
    onDismiss: () -> Unit,
    onOpenApiKeyPage: () -> Unit,
    onSaved: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(config.engineMode) }
    var apiKey by remember { mutableStateOf(config.apiKey) }
    var webSearch by remember { mutableStateOf(config.webSearchEnabled) }
    var nanoStatus by remember { mutableStateOf(NanoStatus.CHECKING) }
    var downloadPct by remember { mutableStateOf<Int?>(null) }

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
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = Color(0xFF818CF8), modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text(com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Ajustes de Bro AI", "Bro AI Settings", "Paramètres Bro AI"), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.Close, "Close", tint = Color(0xFFB7C5E3), modifier = Modifier.size(18.dp))
                }
            }
            HorizontalDivider(color = BroColors.DockBorder)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EngineChip(
                    label = com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Gemini Nube", "Gemini Cloud", "Gemini Cloud"),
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
                    label = { Text(com.danymaxapps.navegadorbro.i18n.BroI18n.tr("API Key de Gemini", "Gemini API Key", "Clé API Gemini"), fontSize = 12.sp) },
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
                        com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Obtener API Key gratis en Google AI Studio", "Get a free API Key on Google AI Studio", "Obtenir une clé API gratuite sur Google AI Studio"),
                        color = Color(0xFF38BDF8),
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                    )
                }
            } else {
                val statusLabel = when (nanoStatus) {
                    NanoStatus.CHECKING -> com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Comprobando compatibilidad con Android AICore...", "Checking Android AICore compatibility...", "Vérification de la compatibilité Android AICore...")
                    NanoStatus.AVAILABLE -> com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Gemini Nano disponible y listo (offline)", "Gemini Nano available and ready (offline)", "Gemini Nano disponible et prêt (hors ligne)")
                    NanoStatus.DOWNLOADABLE -> com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Compatible · Falta descargar modelo en el dispositivo", "Compatible · Model download required", "Compatible · Téléchargement du modèle requis")
                    NanoStatus.DOWNLOADING -> com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Descargando modelo${downloadPct?.let { " ($it%)" }.orEmpty()}...", "Downloading model${downloadPct?.let { " ($it%)" }.orEmpty()}...", "Téléchargement du modèle${downloadPct?.let { " ($it%)" }.orEmpty()}...")
                    NanoStatus.UNAVAILABLE -> {
                        val err = BroGeminiNanoEngine.lastError
                        if (err.isNullOrBlank()) com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Este dispositivo no tiene soporte para Gemini Nano (usa Gemini Nube)", "This device does not support Gemini Nano (use Gemini Cloud)", "Cet appareil ne prend pas en charge Gemini Nano (utilisez Gemini Cloud)")
                        else com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Gemini Nano no disponible ($err)", "Gemini Nano unavailable ($err)", "Gemini Nano indisponible ($err)")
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
                    ) { Text(com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Descargar Gemini Nano", "Download Gemini Nano", "Télécharger Gemini Nano"), color = Color.White) }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Búsqueda en internet", "Web search", "Recherche web"), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Permite a Bro AI buscar noticias y datos actuales", "Allows Bro AI to search live news and facts", "Permet à Bro AI de rechercher des actualités"), color = BroColors.TextMuted, fontSize = 11.5.sp, lineHeight = 16.sp)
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
                Text(com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Guardar", "Save", "Enregistrer"), color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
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
