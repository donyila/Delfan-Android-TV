package com.delfan.tv.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.delfan.tv.R
import com.delfan.tv.domain.repository.FontSize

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

internal val BaseDisplayLargeSize = 48.sp
internal val BaseDisplayLargeLine = 60.sp
internal val BaseHeroTitleSize = 40.sp
internal val BaseImdbBadgeSize = 12.sp

private fun style(
    weight: FontWeight,
    size: androidx.compose.ui.unit.TextUnit,
    line: androidx.compose.ui.unit.TextUnit,
    color: Color,
    scale: Float,
) = TextStyle(
    fontFamily = VazirFamily,
    fontWeight = weight,
    fontSize = size * scale,
    lineHeight = line * scale,
    color = color,
)

/**
 * The v1.3.7 typography is the LARGE option (scale 1.0). MEDIUM and SMALL scale
 * font size and line height together, without changing family, weight or color.
 */
internal fun delfanTypography(fontSize: FontSize): Typography {
    val scale = fontSize.scale
    return Typography(
        displayLarge = style(
            FontWeight.Bold, BaseDisplayLargeSize, BaseDisplayLargeLine,
            DelfanPalette.TextPrimary, scale,
        ),
        headlineLarge = style(
            FontWeight.Bold, 36.sp, 48.sp,
            DelfanPalette.TextPrimary, scale,
        ),
        headlineMedium = style(
            FontWeight.Bold, 28.sp, 40.sp,
            DelfanPalette.TextPrimary, scale,
        ),
        titleLarge = style(
            FontWeight.Bold, 24.sp, 36.sp,
            DelfanPalette.TextPrimary, scale,
        ),
        titleMedium = style(
            FontWeight.Bold, 19.sp, 30.sp,
            DelfanPalette.TextPrimary, scale,
        ),
        bodyLarge = style(
            FontWeight.Normal, 18.sp, 32.sp,
            DelfanPalette.TextPrimary, scale,
        ),
        bodyMedium = style(
            FontWeight.Normal, 16.sp, 28.sp,
            DelfanPalette.TextSecondary, scale,
        ),
        labelLarge = style(
            FontWeight.Bold, 15.sp, 22.sp,
            DelfanPalette.TextPrimary, scale,
        ),
        labelMedium = style(
            FontWeight.Normal, 13.sp, 20.sp,
            DelfanPalette.TextSecondary, scale,
        ),
    )
}

/** Semantic text styles that are not Material typography slots. */
data class DelfanTextStyles(
    val heroTitle: TextStyle,
    val imdbBadge: TextStyle,
)

internal fun delfanTextStyles(fontSize: FontSize): DelfanTextStyles {
    val typography = delfanTypography(fontSize)
    val scale = fontSize.scale
    return DelfanTextStyles(
        heroTitle = typography.displayLarge.copy(
            fontSize = BaseHeroTitleSize * scale,
            lineHeight = BaseDisplayLargeLine * scale,
        ),
        imdbBadge = typography.labelMedium.copy(
            fontSize = BaseImdbBadgeSize * scale,
            lineHeight = 20.sp * scale,
        ),
    )
}

val LocalDelfanTextStyles = staticCompositionLocalOf<DelfanTextStyles> {
    error("DelfanTheme must provide DelfanTextStyles")
}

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
fun DelfanTheme(
    fontSize: FontSize = FontSize.LARGE,
    content: @Composable () -> Unit,
) {
    val typography = remember(fontSize) { delfanTypography(fontSize) }
    val textStyles = remember(fontSize) { delfanTextStyles(fontSize) }
    CompositionLocalProvider(LocalDelfanTextStyles provides textStyles) {
        MaterialTheme(
            colorScheme = DelfanColorScheme,
            typography = typography,
            content = content,
        )
    }
}
