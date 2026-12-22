package com.delfan.tv.ui

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.delfan.tv.DelfanTvApplication
import com.delfan.tv.common.AppLocale
import com.delfan.tv.common.UiText
import com.delfan.tv.common.tr
import com.delfan.tv.common.trf
import com.delfan.tv.data.LocalSettingsRepository
import com.delfan.tv.domain.repository.DataMode
import com.delfan.tv.domain.repository.UiLanguage
import com.delfan.tv.ui.screens.SettingsScreen
import com.delfan.tv.ui.theme.DelfanTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-land-xhdpi")
class LocalizationTest {

    @get:Rule
    val rule = createComposeRule()

    @After
    fun resetLocale() {
        AppLocale.current = UiLanguage.PERSIAN
    }

    @Test
    fun defaultInterfaceLanguageIsPersianAndPersistsEnglishAcrossRepositoryRestart() {
        val context = RuntimeEnvironment.getApplication() as Context
        context.getSharedPreferences("delfan_tv_prefs", Context.MODE_PRIVATE).edit().clear().commit()

        val first = LocalSettingsRepository(context)
        assertEquals(UiLanguage.PERSIAN, first.uiLanguage.value)

        first.setUiLanguage(UiLanguage.ENGLISH)
        assertEquals(UiLanguage.ENGLISH, first.uiLanguage.value)

        val restarted = LocalSettingsRepository(context)
        assertEquals(UiLanguage.ENGLISH, restarted.uiLanguage.value)

        restarted.setUiLanguage(UiLanguage.PERSIAN)
        assertEquals(UiLanguage.PERSIAN, LocalSettingsRepository(context).uiLanguage.value)
    }

    @Test
    fun uiLanguageAndShowEnglishTitlesAreIndependent() {
        val context = RuntimeEnvironment.getApplication() as Context
        context.getSharedPreferences("delfan_tv_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        val settings = LocalSettingsRepository(context)

        settings.setUiLanguage(UiLanguage.ENGLISH)
        settings.setShowEnglishTitles(true)
        assertTrue(settings.showEnglishTitles.value)
        assertEquals(UiLanguage.ENGLISH, settings.uiLanguage.value)

        // Persian interface with English movie titles must remain possible.
        settings.setUiLanguage(UiLanguage.PERSIAN)
        assertTrue(settings.showEnglishTitles.value)
        assertEquals(UiLanguage.PERSIAN, settings.uiLanguage.value)

        // English interface with Persian movie titles must remain possible.
        settings.setShowEnglishTitles(false)
        settings.setUiLanguage(UiLanguage.ENGLISH)
        assertFalse(settings.showEnglishTitles.value)
        assertEquals(UiLanguage.ENGLISH, settings.uiLanguage.value)
        assertEquals(UiLanguage.ENGLISH, LocalSettingsRepository(context).uiLanguage.value)
        assertFalse(LocalSettingsRepository(context).showEnglishTitles.value)
    }

    @Test
    fun contentDirectionIsRtlForPersianAndLtrForEnglish() {
        assertEquals(LayoutDirection.Rtl, contentLayoutDirection(UiLanguage.PERSIAN))
        assertEquals(LayoutDirection.Ltr, contentLayoutDirection(UiLanguage.ENGLISH))
        // The shell follows the selected language so the rail is right in Persian and left in English.
        assertEquals(LayoutDirection.Rtl, railLayoutDirection(UiLanguage.PERSIAN))
        assertEquals(LayoutDirection.Ltr, railLayoutDirection(UiLanguage.ENGLISH))
        assertTrue(shouldShowRail("home"))
    }

    @Test
    fun translationsAreNaturalAndContainNoPersianTextInEnglish() {
        AppLocale.current = UiLanguage.ENGLISH
        assertEquals("Settings", tr("تنظیمات"))
        assertEquals("Interface Language", tr("زبان رابط کاربری"))
        assertEquals("Show English Titles", tr("تغییر عناوین به انگلیسی"))
        assertEquals("3 titles", trf("{0} عنوان", 3))
        assertTrue(UiText.englishTranslations.size > 150)
        val persian = Regex("[\u0600-\u06FF]")
        val leaked = UiText.englishTranslations.filterValues { persian.containsMatchIn(it) }
        assertTrue("English translations still contain Persian: $leaked", leaked.isEmpty())
    }

    @Test
    fun selectingEnglishInSettingsAppliesImmediatelyAndKeepsShowEnglishTitlesIndependent() {
        val app = RuntimeEnvironment.getApplication() as DelfanTvApplication
        val settings = app.container.settings
        settings.setDataMode(DataMode.SAMPLE)
        settings.setShowEnglishTitles(false)
        settings.setUiLanguage(UiLanguage.PERSIAN)

        rule.setContent {
            val language by settings.uiLanguage.collectAsStateWithLifecycle()
            DelfanTheme {
                CompositionLocalProvider(LocalLayoutDirection provides contentLayoutDirection(language)) {
                    SettingsScreen(settings = settings, container = app.container)
                }
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText("تنظیمات").assertExists()

        rule.onNode(hasText("English") and hasClickAction()).performScrollTo().performClick()
        rule.waitForIdle()

        rule.onNodeWithText("Settings").assertExists()
        rule.onNodeWithText("Interface Language").assertExists()
        rule.onNodeWithText("Show English Titles").assertExists()
        assertEquals(UiLanguage.ENGLISH, settings.uiLanguage.value)
        assertFalse("Changing UI language must not enable English titles", settings.showEnglishTitles.value)
        assertEquals(LayoutDirection.Ltr, contentLayoutDirection(settings.uiLanguage.value))

        // Switch back to Persian: every label returns immediately.
        rule.onNode(hasText("Persian") and hasClickAction()).performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithText("تنظیمات").assertExists()
        assertEquals(UiLanguage.PERSIAN, settings.uiLanguage.value)
        assertEquals(LayoutDirection.Rtl, contentLayoutDirection(settings.uiLanguage.value))
    }

    @Test
    fun englishLanguageSwitchesNavigationAndHomeScreenImmediately() {
        val app = RuntimeEnvironment.getApplication() as DelfanTvApplication
        val settings = app.container.settings
        settings.setDataMode(DataMode.SAMPLE)
        settings.setShowEnglishTitles(false)
        settings.setUiLanguage(UiLanguage.PERSIAN)

        rule.setContent {
            DelfanTheme { DelfanApp() }
        }
        rule.waitUntil(10_000) {
            runCatching { rule.onNodeWithContentDescription("تنظیمات").assertExists() }.isSuccess
        }

        // Open Settings from the rail with D-pad focus + OK, then choose English.
        rule.onNodeWithContentDescription("تنظیمات").performSemanticsAction(SemanticsActions.RequestFocus)
        rule.waitForIdle()
        rule.onNodeWithContentDescription("تنظیمات").performKeyInput { pressKey(Key.Enter) }
        rule.waitForIdle()
        rule.waitUntil(10_000) {
            runCatching { rule.onNodeWithText("زبان رابط کاربری").assertExists() }.isSuccess
        }
        rule.onNode(hasText("English") and hasClickAction()).performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(UiLanguage.ENGLISH, settings.uiLanguage.value)
        rule.waitUntil(10_000) {
            runCatching { rule.onNodeWithContentDescription("Settings").assertExists() }.isSuccess &&
                runCatching { rule.onNodeWithText("Interface Language").assertExists() }.isSuccess
        }
        rule.onNodeWithContentDescription("Home").performSemanticsAction(SemanticsActions.RequestFocus)
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Home").performKeyInput { pressKey(Key.Enter) }
        rule.waitForIdle()
        rule.waitUntil(10_000) {
            runCatching { rule.onNodeWithText("More Details").assertExists() }.isSuccess
        }
        rule.onNodeWithText("More Details").assertExists()
        assertEquals(UiLanguage.ENGLISH, settings.uiLanguage.value)
        assertEquals(LayoutDirection.Ltr, contentLayoutDirection(settings.uiLanguage.value))
    }
}
