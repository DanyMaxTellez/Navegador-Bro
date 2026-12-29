package com.danymaxapps.navegadorbro.ui

import android.widget.Toast
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danymaxapps.navegadorbro.R
import com.danymaxapps.navegadorbro.data.WeatherData
import com.danymaxapps.navegadorbro.data.WeatherService
import com.danymaxapps.navegadorbro.i18n.BroI18n
import com.danymaxapps.navegadorbro.theme.BroColors
import com.danymaxapps.navegadorbro.theme.BroDimens
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun WeatherCard(service: WeatherService, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    var data by remember { mutableStateOf<WeatherData?>(null) }
    var loading by remember { mutableStateOf(false) }
    var showCityDialog by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        val cached = service.loadCached()
        if (cached != null) data = cached
        loading = true
        service.fetch(cached?.city)?.let { data = it }
        loading = false
    }

    val localizedCondition = data?.let { WeatherService.conditionFromWmo(it.code) }
        ?: BroI18n.tr("CLIMA", "WEATHER", "MÉTÉO")
    val shape = RoundedCornerShape(28.dp)
    Column(
        modifier = modifier
            .height(94.dp)
            .shadow(8.dp, shape)
            .clip(shape)
            .background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(Color(0xFF19A94B), Color(0xFF149440)),
                ),
            )
            .border(1.dp, Color(0x28FFFFFF), shape)
            .clickable { showCityDialog = true }
            .padding(start = 14.dp, top = 8.dp, end = 12.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (loading) {
                    BroI18n.tr("ACTUALIZANDO...", "UPDATING...", "MISE À JOUR...")
                } else {
                    (data?.city?.ifBlank { null } ?: BroI18n.tr("TOCAR CIUDAD", "TAP FOR CITY", "CHOISIR VILLE"))
                        .uppercase(java.util.Locale.getDefault())
                },
                color = Color.White,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.3.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(Color(0x33FFFFFF))
                    .clickable {
                        if (!loading) {
                            scope.launch {
                                loading = true
                                service.fetch(data?.city)?.let { data = it }
                                loading = false
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = androidx.compose.material.icons.Icons.Rounded.Refresh,
                    contentDescription = BroI18n.tr("Actualizar clima", "Refresh weather", "Actualiser la météo"),
                    tint = Color.White,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = data?.let { "${it.tempC.roundToInt()}°" } ?: "--°",
                    color = Color.White,
                    fontSize = 26.sp,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    text = localizedCondition,
                    color = Color(0xECFFFFFF),
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(4.dp))
            Image(
                painter = painterResource(data?.iconRes ?: R.drawable.weather_03),
                contentDescription = localizedCondition,
                modifier = Modifier.size(38.dp),
            )
        }
    }

    if (showCityDialog) {
        var cityText by remember { mutableStateOf(data?.city.orEmpty()) }
        fun submitCity() {
            showCityDialog = false
            val query = cityText.trim().ifEmpty { null }
            scope.launch {
                loading = true
                val fresh = service.fetch(query)
                if (fresh != null) {
                    data = fresh
                } else {
                    Toast.makeText(
                        ctx,
                        BroI18n.tr("Ciudad no encontrada o sin conexión", "City not found or offline", "Ville introuvable ou hors ligne"),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
                loading = false
            }
        }
        AlertDialog(
            onDismissRequest = { showCityDialog = false },
            containerColor = BroColors.DialogBg,
            titleContentColor = Color.White,
            textContentColor = Color(0xFFCBD5E1),
            shape = RoundedCornerShape(BroDimens.DialogRadius),
            title = { Text(BroI18n.tr("Ciudad del clima", "Weather city", "Ville météo"), fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = cityText,
                    onValueChange = { cityText = it },
                    placeholder = { Text(BroI18n.tr("Ej. Madrid, París, New York...", "e.g. New York, London, Madrid...", "Ex. Paris, Montréal, Madrid..."), color = BroColors.TextMuted) },
                    singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { submitCity() }),
                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = BroColors.AccentCyan,
                        unfocusedBorderColor = BroColors.DockBorder,
                        cursorColor = BroColors.AccentCyan,
                    ),
                )
            },
            dismissButton = {
                TextButton(onClick = {
                    showCityDialog = false
                    scope.launch {
                        loading = true
                        val fresh = service.fetch(null)
                        if (fresh != null) {
                            data = fresh
                        } else {
                            Toast.makeText(
                                ctx,
                                BroI18n.tr("No se pudo actualizar el clima", "Could not update weather", "Impossible d'actualiser la météo"),
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                        loading = false
                    }
                }) { Text(BroI18n.tr("Automático", "Automatic", "Automatique"), color = BroColors.TextMuted) }
            },
            confirmButton = {
                TextButton(onClick = { submitCity() }) {
                    Text(BroI18n.tr("Actualizar", "Update", "Mettre à jour"), color = BroColors.AccentCyan, fontWeight = FontWeight.Bold)
                }
            },
        )
    }
}
