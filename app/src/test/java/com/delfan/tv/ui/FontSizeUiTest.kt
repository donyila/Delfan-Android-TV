package com.delfan.tv.ui

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.delfan.tv.DelfanTvApplication
import com.delfan.tv.domain.repository.FontSize
import com.delfan.tv.ui.theme.DelfanTheme
import com.delfan.tv.ui.theme.LocalDelfanTextStyles
import com.delfan.tv.ui.theme.delfanTextStyles
import com.delfan.tv.ui.theme.delfanTypography
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-land-xhdpi")
class FontSizeUiTest {

    @get:Rule
    val rule = createComposeRule()

    @Before
    fun clearPrefs() {
        val context = RuntimeEnvironment.getApplication() as Context
        context.getSharedPreferences("delfan_tv_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun smallMediumAndLargeMapToCorrectTypographyValues() {
        val large = delfanTypography(FontSize.LARGE)
        val medium = delfanTypography(FontSize.MEDIUM)
        val small = delfanTypography(FontSize.SMALL)

        // LARGE is the exact v1.3.7 typography.
        assertEquals(48f, large.displayLarge.fontSize.value, 0.01f)
        assertEquals(36f, large.headlineLarge.fontSize.value, 0.01f)
        assertEquals(28f, large.headlineMedium.fontSize.value, 0.01f)
        assertEquals(24f, large.titleLarge.fontSize.value, 0.01f)
        assertEquals(19f, large.titleMedium.fontSize.value, 0.01f)
        assertEquals(18f, large.bodyLarge.fontSize.value, 0.01f)
        assertEquals(16f, large.bodyMedium.fontSize.value, 0.01f)
        assertEquals(15f, large.labelLarge.fontSize.value, 0.01f)
        assertEquals(13f, large.labelMedium.fontSize.value, 0.01f)
        assertEquals(60f, large.displayLarge.lineHeight.value, 0.01f)
        assertEquals(28f, large.bodyMedium.lineHeight.value, 0.01f)

        // MEDIUM scales every semantic style by 0.86; SMALL scales by 0.74.
        assertEquals(41.28f, medium.displayLarge.fontSize.value, 0.02f)
        assertEquals(13.76f, medium.bodyMedium.fontSize.value, 0.02f)
        assertEquals(11.18f, medium.labelMedium.fontSize.value, 0.02f)
        assertEquals(24.08f, medium.bodyMedium.lineHeight.value, 0.02f)
        assertEquals(35.52f, small.displayLarge.fontSize.value, 0.02f)
        assertEquals(11.84f, small.bodyMedium.fontSize.value, 0.02f)
        assertEquals(9.62f, small.labelMedium.fontSize.value, 0.02f)
        assertEquals(20.72f, small.bodyMedium.lineHeight.value, 0.02f)

        assertTrue("Medium must be noticeably smaller than Large", medium.bodyLarge.fontSize.value < large.bodyLarge.fontSize.value * 0.9f)
        assertTrue("Small must be significantly smaller than Medium", small.bodyLarge.fontSize.value < medium.bodyLarge.fontSize.value * 0.9f)

        // Family, weight and color must not change with the size setting.
        assertEquals(large.bodyMedium.fontFamily, medium.bodyMedium.fontFamily)
        assertEquals(large.bodyMedium.fontFamily, small.bodyMedium.fontFamily)
        assertEquals(large.labelLarge.fontWeight, medium.labelLarge.fontWeight)
        assertEquals(large.labelLarge.fontWeight, small.labelLarge.fontWeight)
        assertEquals(large.bodyLarge.color, medium.bodyLarge.color)
        assertEquals(large.bodyLarge.color, small.bodyLarge.color)

        val largeStyles = delfanTextStyles(FontSize.LARGE)
        val mediumStyles = delfanTextStyles(FontSize.MEDIUM)
        val smallStyles = delfanTextStyles(FontSize.SMALL)
        assertEquals(40f, largeStyles.heroTitle.fontSize.value, 0.01f)
        assertEquals(34.4f, mediumStyles.heroTitle.fontSize.value, 0.02f)
        assertEquals(29.6f, smallStyles.heroTitle.fontSize.value, 0.02f)
        assertEquals(12f, largeStyles.imdbBadge.fontSize.value, 0.01f)
        assertEquals(10.32f, mediumStyles.imdbBadge.fontSize.value, 0.02f)
        assertEquals(8.88f, smallStyles.imdbBadge.fontSize.value, 0.02f)
    }

    @Test
    fun changingSettingsFontSizeUpdatesThemeTypographyAcrossTheApp() {
        val app = RuntimeEnvironment.getApplication() as DelfanTvApplication
        val settings = app.container.settings
        settings.setFontSize(FontSize.MEDIUM)
        var bodySize = 0f
        var heroSize = 0f
        rule.setContent {
            val fontSize by settings.fontSize.collectAsStateWithLifecycle()
            DelfanTheme(fontSize = fontSize) {
                bodySize = MaterialTheme.typography.bodyLarge.fontSize.value
                heroSize = LocalDelfanTextStyles.current.heroTitle.fontSize.value
                Text(text = "Sample", style = MaterialTheme.typography.bodyLarge)
            }
        }
        rule.waitForIdle()
        assertEquals(18f * FontSize.MEDIUM.scale, bodySize, 0.02f)
        assertEquals(40f * FontSize.MEDIUM.scale, heroSize, 0.02f)

        rule.runOnIdle { settings.setFontSize(FontSize.LARGE) }
        rule.waitForIdle()
        assertEquals(18f, bodySize, 0.01f)
        assertEquals(40f, heroSize, 0.01f)

        rule.runOnIdle { settings.setFontSize(FontSize.SMALL) }
        rule.waitForIdle()
        assertEquals(18f * FontSize.SMALL.scale, bodySize, 0.02f)
        assertEquals(40f * FontSize.SMALL.scale, heroSize, 0.02f)
    }
}
