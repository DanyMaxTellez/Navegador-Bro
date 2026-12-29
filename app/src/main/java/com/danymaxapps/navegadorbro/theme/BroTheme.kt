package com.danymaxapps.navegadorbro.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

object BroColors {
    val BgDark = Color(0xFF0A1224)
    val SurfaceDark = Color(0xFF131F38)
    val DrawerBg = Color(0xF2101B33)
    val DrawerSurface = Color(0xFF1A2948)
    val DockGlass = Color(0xD9162B52)
    val DockBorder = Color(0x33FFFFFF)
    val WeatherGreen = Color(0xFF349D40)
    val ClockRed = Color(0xFFFF2416)
    val SearchBlueStart = Color(0xFF0A8EFF)
    val SearchBlueEnd = Color(0xFF17A2FF)
    val AccentBlue = Color(0xFF3B82F6)
    val GoldStar = Color(0xFFFACC15)
    val TextMuted = Color(0xB3FFFFFF)
    val DialogBg = Color(0xFF131F38)
    val AccentCyan = Color(0xFF38BDF8)
    val DangerRed = Color(0xFFEF4444)
    val SuccessGreen = Color(0xFF10B981)
    val WarningAmber = Color(0xFFF59E0B)
}

object BroDimens {
    val CardRadius = 28.dp
    val DialogRadius = 22.dp
    val CardSmallRadius = 18.dp
    val SearchRadius = 24.dp
    val ShortcutRadius = 18.dp
}

object BroUrls {
    const val GEMINI = "https://gemini.google.com/"
    const val LENS_WEB = "https://www.google.com/?olud"
    const val LENS_UPLOAD_BY_URL = "https://lens.google.com/uploadbyurl?url="
    const val GOOGLE_SEARCH = "https://www.google.com/search?q="
}

private val BroDarkScheme = darkColorScheme(
    primary = BroColors.AccentBlue,
    onPrimary = Color.White,
    background = BroColors.BgDark,
    onBackground = Color.White,
    surface = BroColors.SurfaceDark,
    onSurface = Color.White,
    surfaceVariant = BroColors.DrawerSurface,
    onSurfaceVariant = BroColors.TextMuted,
)

@Composable
fun NavegadorBroTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BroDarkScheme,
        content = content
    )
}
