package com.danymaxapps.navegadorbro.ui

import android.widget.Toast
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
                fontSize = 27.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Image(
                painter = painterResource(data?.iconRes ?: R.drawable.weather_03),
                contentDescription = localizedCondition,
                modifier = Modifier.size(30.dp),
            )
        }
        Column {
            Text(
                text = data?.city?.ifBlank { null } ?: if (loading) BroI18n.tr("Cargando...", "Loading...", "Chargement...") else BroI18n.tr("Tocar para ciudad", "Tap for city", "Toucher pour ville"),
                color = Color(0xE6FFFFFF),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = localizedCondition,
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
            title = { Text(BroI18n.tr("Ciudad del clima", "Weather city", "Ville météo"), fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = cityText,
                    onValueChange = { cityText = it },
                    placeholder = { Text(BroI18n.tr("Ej. Madrid, París, New York...", "e.g. New York, London, Madrid...", "Ex. Paris, Montréal, Madrid..."), color = BroColors.TextMuted) },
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
                        val fresh = service.fetch(null)
                        if (fresh != null) {
                            data = fresh
                        } else {
                            Toast.makeText(ctx, BroI18n.tr("No se pudo actualizar el clima", "Could not update weather"), Toast.LENGTH_SHORT).show()
                        }
                        loading = false
                    }
                }) { Text(BroI18n.tr("Automático", "Automatic", "Automatique"), color = BroColors.TextMuted) }
            },
            confirmButton = {
                TextButton(onClick = {
                    showCityDialog = false
                    val query = cityText.trim().ifEmpty { null }
                    scope.launch {
                        loading = true
                        val fresh = service.fetch(query)
                        if (fresh != null) {
                            data = fresh
                        } else {
                            Toast.makeText(ctx, BroI18n.tr("Ciudad no encontrada o sin conexión", "City not found or offline"), Toast.LENGTH_SHORT).show()
                        }
                        loading = false
                    }
                }) { Text(BroI18n.tr("Actualizar", "Update", "Mettre à jour"), color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold) }
            },
        )
    }
}
