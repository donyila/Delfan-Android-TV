package com.delfan.tv.ui

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.delfan.tv.DelfanTvApplication
import com.delfan.tv.domain.repository.DataMode
import com.delfan.tv.domain.repository.FontSize
import com.delfan.tv.domain.repository.UiLanguage
import com.delfan.tv.ui.screens.SettingsScreen
import com.delfan.tv.ui.theme.DelfanTheme
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-land-xhdpi")
class SettingsV138UiTest {

    @get:Rule
    val rule = createComposeRule()

    private lateinit var app: DelfanTvApplication

    @Before
    fun setUp() {
        app = RuntimeEnvironment.getApplication() as DelfanTvApplication
        app.getSharedPreferences("delfan_tv_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        app.container.settings.setDataMode(DataMode.SAMPLE)
        app.container.settings.setUiLanguage(UiLanguage.PERSIAN)
        app.container.settings.setFontSize(FontSize.MEDIUM)
    }

    private fun render() {
        rule.setContent {
            val fontSize by app.container.settings.fontSize.collectAsStateWithLifecycle()
            val language by app.container.settings.uiLanguage.collectAsStateWithLifecycle()
            DelfanTheme(fontSize = fontSize) {
                CompositionLocalProvider(LocalLayoutDirection provides contentLayoutDirection(language)) {
                    SettingsScreen(settings = app.container.settings, container = app.container)
                }
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun fontSizeSettingHasThreeOptionsAndPersistsSelection() {
        render()
        rule.onNodeWithText("سایز فونت").assertExists()
        rule.onNodeWithTag("font-size-SMALL").assertTextEquals("کوچک")
        rule.onNodeWithTag("font-size-MEDIUM").assertTextEquals("متوسط")
        rule.onNodeWithTag("font-size-LARGE").assertTextEquals("بزرگ")
        assertEquals(FontSize.MEDIUM, app.container.settings.fontSize.value)

        rule.onNodeWithTag("font-size-LARGE").performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(FontSize.LARGE, app.container.settings.fontSize.value)

        rule.onNodeWithTag("font-size-SMALL").performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(FontSize.SMALL, app.container.settings.fontSize.value)

        rule.onNodeWithTag("font-size-MEDIUM").performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(FontSize.MEDIUM, app.container.settings.fontSize.value)
    }

    @Test
    fun englishSettingsUseEnglishFontSizeLabels() {
        app.container.settings.setUiLanguage(UiLanguage.ENGLISH)
        render()
        rule.onNodeWithText("Font Size").assertExists()
        rule.onNodeWithTag("font-size-SMALL").assertTextEquals("Small")
        rule.onNodeWithTag("font-size-MEDIUM").assertTextEquals("Medium")
        rule.onNodeWithTag("font-size-LARGE").assertTextEquals("Large")
        rule.onNodeWithTag("font-size-LARGE").performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(FontSize.LARGE, app.container.settings.fontSize.value)
    }

    @Test
    fun imageDiagnosticsUiIsNotPresentInSettings() {
        render()
        rule.onNodeWithTag("image-diagnostics-card").assertDoesNotExist()
        rule.onNodeWithText("Image diagnostics (debug)").assertDoesNotExist()
        rule.onNodeWithText("Run image tests").assertDoesNotExist()
    }
}
