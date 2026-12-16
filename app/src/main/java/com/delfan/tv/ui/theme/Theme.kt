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
    // Cinematic dark palette with a restrained red accent (v1.1 redesign).
    val Background = Color(0xFF0B0B0B)
    val BackgroundSoft = Color(0xFF141414)
    val Surface = Color(0xFF181818)
    val SurfaceFocused = Color(0xFF2A2A2A)
    val SurfaceHigh = Color(0xFF242424)
    val Blue = Color(0xFFE50914)
    val BlueDeep = Color(0xFF8E0008)
    val BlueBright = Color(0xFFFF3B30)
    val Accent = Color(0xFFFF3B30)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFB3B3B3)
    val TextMuted = Color(0xFF8A8A8A)
    val Divider = Color(0xFF2E2E2E)
    val Gold = Color(0xFFF5C518)
    val Good = Color(0xFF46D369)
    val Warning = Color(0xFFFFB74D)
    val Danger = Color(0xFFE50914)
    val FocusGlow = Color(0x66FF3B30)
    val Scrim = Color(0xFF000000)
}

val VazirFamily = FontFamily(Font(R.font.vazir_regular, FontWeight.Normal))

private val DelfanTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = VazirFamily, fontWeight = FontWeight.Bold,
        fontSize = 48.sp, lineHeight = 60.sp, color = DelfanPalette.TextPrimary,
    ),
    headlineLarge = TextStyle(
        fontFamily = VazirFamily, fontWeight = FontWeight.Bold,
        fontSize = 36.sp, lineHeight = 48.sp, color = DelfanPalette.TextPrimary,
    ),
    headlineMedium = TextStyle(
        fontFamily = VazirFamily, fontWeight = FontWeight.Bold,
        fontSize = 28.sp, lineHeight = 40.sp, color = DelfanPalette.TextPrimary,
    ),
    titleLarge = TextStyle(
        fontFamily = VazirFamily, fontWeight = FontWeight.Bold,
        fontSize = 24.sp, lineHeight = 36.sp, color = DelfanPalette.TextPrimary,
    ),
    titleMedium = TextStyle(
        fontFamily = VazirFamily, fontWeight = FontWeight.Bold,
        fontSize = 19.sp, lineHeight = 30.sp, color = DelfanPalette.TextPrimary,
    ),
    bodyLarge = TextStyle(
        fontFamily = VazirFamily, fontWeight = FontWeight.Normal,
        fontSize = 18.sp, lineHeight = 32.sp, color = DelfanPalette.TextPrimary,
    ),
    bodyMedium = TextStyle(
        fontFamily = VazirFamily, fontWeight = FontWeight.Normal,
        fontSize = 16.sp, lineHeight = 28.sp, color = DelfanPalette.TextSecondary,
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
