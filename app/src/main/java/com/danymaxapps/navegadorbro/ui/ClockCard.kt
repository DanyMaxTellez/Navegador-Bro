package com.danymaxapps.navegadorbro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danymaxapps.navegadorbro.theme.BroColors
import com.danymaxapps.navegadorbro.theme.BroDimens
import kotlinx.coroutines.delay
import java.util.Calendar

private val DAYS_ES = arrayOf("DOM", "LUN", "MAR", "MIÉ", "JUE", "VIE", "SÁB")
private val MONTHS_ES = arrayOf("ENE", "FEB", "MAR", "ABR", "MAY", "JUN", "JUL", "AGO", "SEP", "OCT", "NOV", "DIC")
private val DAYS_EN = arrayOf("SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT")
private val MONTHS_EN = arrayOf("JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC")
private val DAYS_FR = arrayOf("DIM", "LUN", "MAR", "MER", "JEU", "VEN", "SAM")
private val MONTHS_FR = arrayOf("JAN", "FÉV", "MAR", "AVR", "MAI", "JUIN", "JUIL", "AOÛT", "SEP", "OCT", "NOV", "DÉC")

@Composable
fun ClockCard(modifier: Modifier = Modifier) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var tick by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(5_000L)
            tick = System.currentTimeMillis()
        }
    }

    val cal = remember(tick) { Calendar.getInstance().apply { timeInMillis = tick } }
    val h24 = cal.get(Calendar.HOUR_OF_DAY)
    val h12 = if (h24 % 12 == 0) 12 else h24 % 12
    val min = cal.get(Calendar.MINUTE)
    val is24h = android.text.format.DateFormat.is24HourFormat(ctx)
    val lang = com.danymaxapps.navegadorbro.i18n.BroI18n.currentLang()
    val timeStr = if (is24h) {
        "%02d:%02d".format(h24, min)
    } else {
        when (lang) {
            com.danymaxapps.navegadorbro.i18n.BroLang.FR -> "%02d:%02d".format(h24, min)
            com.danymaxapps.navegadorbro.i18n.BroLang.EN -> "%02d:%02d %s".format(h12, min, if (h24 >= 12) "P.M." else "A.M.")
            com.danymaxapps.navegadorbro.i18n.BroLang.ES -> "%02d:%02d %s".format(h12, min, if (h24 >= 12) "P.M." else "A.M.")
        }
    }
    val days = when (lang) {
        com.danymaxapps.navegadorbro.i18n.BroLang.FR -> DAYS_FR
        com.danymaxapps.navegadorbro.i18n.BroLang.EN -> DAYS_EN
        com.danymaxapps.navegadorbro.i18n.BroLang.ES -> DAYS_ES
    }
    val months = when (lang) {
        com.danymaxapps.navegadorbro.i18n.BroLang.FR -> MONTHS_FR
        com.danymaxapps.navegadorbro.i18n.BroLang.EN -> MONTHS_EN
        com.danymaxapps.navegadorbro.i18n.BroLang.ES -> MONTHS_ES
    }
    val dateStr = "${days[cal.get(Calendar.DAY_OF_WEEK) - 1]}, ${cal.get(Calendar.DAY_OF_MONTH)} ${months[cal.get(Calendar.MONTH)]}"
        .uppercase(java.util.Locale.getDefault())

    val shape = RoundedCornerShape(28.dp)
    Column(
        modifier = modifier
            .height(94.dp)
            .shadow(8.dp, shape)
            .clip(shape)
            .background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(Color(0xFFFF2400), Color(0xFFE61B00)),
                ),
            )
            .border(1.dp, Color(0x28FFFFFF), shape)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = timeStr,
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = dateStr,
            color = Color(0xEEFFFFFF),
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.3.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
