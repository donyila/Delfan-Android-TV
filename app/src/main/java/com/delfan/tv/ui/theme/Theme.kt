package com.delfan.tv.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.delfan.tv.R

/**
 * Delfan brand palette, reconstructed from the original APK colours
 * (#01579b primary blue, #29b6f6 / #4bc6fd accents, dark surfaces for night mode).
 */
object DelfanPalette {
    val Background = Color(0xFF070B12)
    val BackgroundSoft = Color(0xFF0D1422)
    val Surface = Color(0xFF131C2B)
    val SurfaceFocused = Color(0xFF1E2C42)
    val SurfaceHigh = Color(0xFF223149)
    val Blue = Color(0xFF01579B)
    val BlueDeep = Color(0xFF013C6E)
    val BlueBright = Color(0xFF29B6F6)
    val Accent = Color(0xFF4BC6FD)
    val TextPrimary = Color(0xFFF4F7FB)
    val TextSecondary = Color(0xFFA9B6C9)
    val TextMuted = Color(0xFF74839A)
    val Divider = Color(0xFF1F2C40)
    val Gold = Color(0xFFFFC857)
    val Good = Color(0xFF4CD98A)
    val Warning = Color(0xFFFFB74D)
    val Danger = Color(0xFFFF6B6B)
    val FocusGlow = Color(0x664BC6FD)
}

val VazirFamily = FontFamily(Font(R.font.vazir_regular, FontWeight.Normal))

private val DelfanTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = VazirFamily, fontWeight = FontWeight.Bold,
        fontSize = 42.sp, lineHeight = 54.sp, color = DelfanPalette.TextPrimary,
    ),
    headlineLarge = TextStyle(
        fontFamily = VazirFamily, fontWeight = FontWeight.Bold,
        fontSize = 32.sp, lineHeight = 44.sp, color = DelfanPalette.TextPrimary,
    ),
    headlineMedium = TextStyle(
        fontFamily = VazirFamily, fontWeight = FontWeight.Bold,
        fontSize = 26.sp, lineHeight = 38.sp, color = DelfanPalette.TextPrimary,
    ),
    titleLarge = TextStyle(
        fontFamily = VazirFamily, fontWeight = FontWeight.Bold,
        fontSize = 22.sp, lineHeight = 34.sp, color = DelfanPalette.TextPrimary,
    ),
    titleMedium = TextStyle(
        fontFamily = VazirFamily, fontWeight = FontWeight.Bold,
        fontSize = 18.sp, lineHeight = 28.sp, color = DelfanPalette.TextPrimary,
    ),
    bodyLarge = TextStyle(
        fontFamily = VazirFamily, fontWeight = FontWeight.Normal,
        fontSize = 17.sp, lineHeight = 30.sp, color = DelfanPalette.TextPrimary,
    ),
    bodyMedium = TextStyle(
        fontFamily = VazirFamily, fontWeight = FontWeight.Normal,
        fontSize = 15.sp, lineHeight = 26.sp, color = DelfanPalette.TextSecondary,
    ),
    labelLarge = TextStyle(
        fontFamily = VazirFamily, fontWeight = FontWeight.Bold,
        fontSize = 15.sp, lineHeight = 22.sp, color = DelfanPalette.TextPrimary,
    ),
    labelMedium = TextStyle(
        fontFamily = VazirFamily, fontWeight = FontWeight.Normal,
        fontSize = 13.sp, lineHeight = 20.sp, color = DelfanPalette.TextSecondary,
    ),
)

private val DelfanColorScheme = darkColorScheme(
    primary = DelfanPalette.BlueBright,
    onPrimary = Color.Black,
    secondary = DelfanPalette.Accent,
    background = DelfanPalette.Background,
    onBackground = DelfanPalette.TextPrimary,
    surface = DelfanPalette.Surface,
    onSurface = DelfanPalette.TextPrimary,
    surfaceVariant = DelfanPalette.SurfaceFocused,
    onSurfaceVariant = DelfanPalette.TextSecondary,
)

@Composable
fun DelfanTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DelfanColorScheme,
        typography = DelfanTypography,
        content = content,
    )
}
