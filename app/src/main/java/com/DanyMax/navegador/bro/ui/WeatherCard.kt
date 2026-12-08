package com.DanyMax.navegador.bro.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.DanyMax.navegador.bro.R
import com.DanyMax.navegador.bro.data.WeatherData
import com.DanyMax.navegador.bro.data.WeatherService
import com.DanyMax.navegador.bro.theme.BroColors
import com.DanyMax.navegador.bro.theme.BroDimens
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun WeatherCard(service: WeatherService, modifier: Modifier = Modifier) {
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

    val shape = RoundedCornerShape(BroDimens.CardRadius)
    Column(
        modifier = modifier
            .height(112.dp)
            .shadow(8.dp, shape)
            .clip(shape)
            .background(BroColors.WeatherGreen)
            .clickable { showCityDialog = true }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Text(
                text = data?.let { "${it.tempC.roundToInt()}°C" } ?: "--°C",
                color = Color.White,
                fontSize = 28.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            Image(
                painter = painterResource(data?.iconRes ?: R.drawable.weather_03),
                contentDescription = data?.conditionEs ?: "Clima",
                modifier = Modifier.size(30.dp),
            )
        }
        Column {
            Text(
                text = data?.city?.ifBlank { null } ?: if (loading) com.DanyMax.navegador.bro.i18n.BroI18n.tr("Cargando...", "Loading...", "Chargement...") else com.DanyMax.navegador.bro.i18n.BroI18n.tr("Tocar para ciudad", "Tap for city", "Toucher pour ville"),
                color = Color(0xE6FFFFFF),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = data?.conditionEs ?: com.DanyMax.navegador.bro.i18n.BroI18n.tr("CLIMA", "WEATHER", "MÉTÉO"),
                color = Color.White,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }

    if (showCityDialog) {
        var cityText by remember { mutableStateOf(data?.city.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showCityDialog = false },
            containerColor = Color(0xFF141E30),
            titleContentColor = Color.White,
            textContentColor = Color(0xFFCBD5E1),
            shape = RoundedCornerShape(20.dp),
            title = { Text(com.DanyMax.navegador.bro.i18n.BroI18n.tr("Ciudad del clima", "Weather city", "Ville météo"), fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = cityText,
                    onValueChange = { cityText = it },
                    placeholder = { Text(com.DanyMax.navegador.bro.i18n.BroI18n.tr("Ej. Madrid, París, New York...", "e.g. New York, London, Madrid...", "Ex. Paris, Montréal, Madrid..."), color = BroColors.TextMuted) },
                    singleLine = true,
                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF38BDF8),
                        unfocusedBorderColor = BroColors.DockBorder,
                        cursorColor = Color(0xFF38BDF8),
                    ),
                )
            },
            dismissButton = {
                TextButton(onClick = {
                    showCityDialog = false
                    scope.launch {
                        loading = true
                        service.fetch(null)?.let { data = it }
                        loading = false
                    }
                }) { Text(com.DanyMax.navegador.bro.i18n.BroI18n.tr("Automático", "Automatic", "Automatique"), color = BroColors.TextMuted) }
            },
            confirmButton = {
                TextButton(onClick = {
                    showCityDialog = false
                    scope.launch {
                        loading = true
                        service.fetch(cityText.trim().ifEmpty { null })?.let { data = it }
                        loading = false
                    }
                }) { Text(com.DanyMax.navegador.bro.i18n.BroI18n.tr("Actualizar", "Update", "Mettre à jour"), color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold) }
            },
        )
    }
}
