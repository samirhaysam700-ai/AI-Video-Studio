package com.samir.aivideostudio.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.samir.aivideostudio.R

object StudioColors {
    val DeepBlack = Color(0xFF05050A)
    val SurfaceDark = Color(0xFF0E0E18)
    val CardDark = Color(0xFF151524)
    val CardElevated = Color(0xFF1E1E32)
    val PurplePrimary = Color(0xFF8B5CF6)
    val PurpleDeep = Color(0xFF5B21B6)
    val CyanAccent = Color(0xFF00E5FF)
    val CyanMuted = Color(0xFF00B8D4)
    val GoldHighlight = Color(0xFFFFEA00)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFFA3AEC6)
    val BorderSubtle = Color(0xFF282842)
    val SuccessGreen = Color(0xFF10B981)
    val DangerRed = Color(0xFFEF4444)
    val WarningAmber = Color(0xFFF59E0B)

    val PrimaryGradient = Brush.horizontalGradient(
        colors = listOf(Color(0xFF7C3AED), Color(0xFF9333EA), Color(0xFF00D4FF))
    )
    val HeroGradient = Brush.linearGradient(
        colors = listOf(Color(0xFF2E1065), Color(0xFF141126), Color(0xFF082F49))
    )
}

val CairoFontFamily = FontFamily(
    Font(R.font.cairo_regular, FontWeight.Normal),
    Font(R.font.cairo_extrabold, FontWeight.Bold),
    Font(R.font.cairo_extrabold, FontWeight.ExtraBold)
)

val TajawalFontFamily = FontFamily(
    Font(R.font.tajawal_regular, FontWeight.Normal),
    Font(R.font.tajawal_extrabold, FontWeight.Bold),
    Font(R.font.tajawal_extrabold, FontWeight.ExtraBold)
)

private val StudioDarkColorScheme = darkColorScheme(
    primary = StudioColors.PurplePrimary,
    onPrimary = Color.White,
    secondary = StudioColors.CyanAccent,
    onSecondary = StudioColors.DeepBlack,
    tertiary = StudioColors.GoldHighlight,
    background = StudioColors.DeepBlack,
    onBackground = StudioColors.TextPrimary,
    surface = StudioColors.SurfaceDark,
    onSurface = StudioColors.TextPrimary,
    surfaceVariant = StudioColors.CardDark,
    onSurfaceVariant = StudioColors.TextSecondary,
    outline = StudioColors.BorderSubtle,
    error = StudioColors.DangerRed
)

private val StudioTypography = Typography(
    headlineLarge = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp),
    headlineMedium = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold, fontSize = 21.sp),
    titleLarge = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp),
    titleMedium = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp),
    bodyLarge = TextStyle(fontFamily = TajawalFontFamily, fontWeight = FontWeight.Normal, fontSize = 15.sp),
    bodyMedium = TextStyle(fontFamily = TajawalFontFamily, fontWeight = FontWeight.Normal, fontSize = 13.sp),
    labelLarge = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp),
    labelSmall = TextStyle(fontFamily = TajawalFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp)
)

@Composable
fun AiVideoStudioTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StudioDarkColorScheme,
        typography = StudioTypography,
        content = content
    )
}
