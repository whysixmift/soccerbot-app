package com.hackyouth.soccerbot.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

object SoccerBotPalette {
    val Background = Color(0xFF09090B)
    val Surface = Color(0xFF0E0E12)
    val SurfaceElevated = Color(0xFF15151A)
    val Border = Color(0xFF202026)
    val BorderStrong = Color(0xFF34343D)
    val TextPrimary = Color(0xFFF4F4F5)
    val TextSecondary = Color(0xFF9C9CA6)
    val TextMuted = Color(0xFF63636D)
    val StatusOk = Color(0xFF22C55E)
    val StatusWarn = Color(0xFFEAB308)
    val StatusDanger = Color(0xFFEF4444)
    val StatusOkDim = Color(0xFF0B2214)
    val StatusWarnDim = Color(0xFF2A1C06)
    val StatusDangerDim = Color(0xFF2C0B0B)
    val ChartSeriesA = Color(0xFFE4E4E7)
    val ChartSeriesB = Color(0xFF22C55E)
    val ChartSeriesC = Color(0xFFEAB308)
    val ChartSeriesD = Color(0xFF9C9CA6)
}

val InterFontFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
    Font(R.font.inter, FontWeight.Bold)
)

val JetBrainsMonoFontFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.Bold)
)

val MonoNumberStyle = TextStyle(
    fontFamily = JetBrainsMonoFontFamily,
    fontFeatureSettings = "tnum",
    color = SoccerBotPalette.TextPrimary
)

private val DarkColorScheme = darkColorScheme(
    primary = SoccerBotPalette.TextPrimary,
    onPrimary = SoccerBotPalette.Background,
    primaryContainer = SoccerBotPalette.SurfaceElevated,
    onPrimaryContainer = SoccerBotPalette.TextPrimary,
    secondary = SoccerBotPalette.TextSecondary,
    onSecondary = SoccerBotPalette.Background,
    background = SoccerBotPalette.Background,
    onBackground = SoccerBotPalette.TextPrimary,
    surface = SoccerBotPalette.Surface,
    onSurface = SoccerBotPalette.TextPrimary,
    surfaceVariant = SoccerBotPalette.SurfaceElevated,
    onSurfaceVariant = SoccerBotPalette.TextSecondary,
    outline = SoccerBotPalette.Border,
    outlineVariant = SoccerBotPalette.Border,
    error = SoccerBotPalette.StatusDanger,
    onError = SoccerBotPalette.TextPrimary
)

private val SoccerBotTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.6.sp,
        color = SoccerBotPalette.TextPrimary
    ),
    titleMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.2.sp,
        color = SoccerBotPalette.TextPrimary
    ),
    titleSmall = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.8.sp,
        color = SoccerBotPalette.TextSecondary
    ),
    bodyMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = SoccerBotPalette.TextPrimary
    ),
    bodySmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        color = SoccerBotPalette.TextSecondary
    ),
    labelLarge = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.5.sp,
        color = SoccerBotPalette.TextPrimary
    ),
    labelSmall = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 9.sp,
        lineHeight = 12.sp,
        letterSpacing = 0.4.sp,
        color = SoccerBotPalette.TextSecondary
    )
)

private val SoccerBotShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(2.dp),
    medium = RoundedCornerShape(2.dp),
    large = RoundedCornerShape(2.dp),
    extraLarge = RoundedCornerShape(2.dp)
)

@Composable
fun SoccerBotTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = SoccerBotTypography,
        shapes = SoccerBotShapes,
        content = content
    )
}
