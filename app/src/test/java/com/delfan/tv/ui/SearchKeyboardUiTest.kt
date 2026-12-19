package com.delfan.tv.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.delfan.tv.DelfanTvApplication
import com.delfan.tv.common.AppLocale
import com.delfan.tv.common.tr
import com.delfan.tv.domain.repository.DataMode
import com.delfan.tv.domain.repository.UiLanguage
import com.delfan.tv.ui.components.OnScreenKeyboard
import com.delfan.tv.ui.components.KeyboardLanguage
import com.delfan.tv.ui.components.TvButton
import com.delfan.tv.ui.screens.SearchScreen
import com.delfan.tv.ui.theme.DelfanTheme
import org.junit.After
import org.junit.Assert.assertEquals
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
class SearchKeyboardUiTest {

    @get:Rule
    val rule = createComposeRule()

    @After
    fun resetLocale() {
        AppLocale.current = UiLanguage.PERSIAN
    }

    private fun app(): DelfanTvApplication {
        val app = RuntimeEnvironment.getApplication() as DelfanTvApplication
        app.container.settings.setDataMode(DataMode.SAMPLE)
        app.container.settings.clearSearchHistory()
        app.container.settings.setUiLanguage(UiLanguage.PERSIAN)
        AppLocale.current = UiLanguage.PERSIAN
        return app
    }

    private fun clickKey(label: String) {
        // The search input is focusable and can show the same single letter as a key.
        val keyMatcher = hasText(label) and hasClickAction() and SemanticsMatcher("not search input") {
            it.config.getOrNull(SemanticsProperties.TestTag) != "search-input"
        }
        rule.onNode(keyMatcher).performClick()
        rule.waitForIdle()
    }

    @Test
    fun persianKeyboardEntersPersianQueryAndSwitchesToEnglishWithQueryPreserved() {
        val app = app()
        rule.setContent { DelfanTheme { SearchScreen(app.container, onOpenItem = {}) } }
        rule.mainClock.advanceTimeBy(400)
        rule.waitForIdle()

        // Persian layout is the default.
        rule.onNodeWithText("ا").assertExists()
        rule.onNode(hasText("Q") and hasClickAction()).assertDoesNotExist()

        clickKey("ش")
        clickKey("ب")
        rule.onNodeWithText("شب").assertExists()

        // Switch to English with OK / D-pad on the EN chip.
        rule.onNode(hasText("EN") and hasClickAction())
            .performSemanticsAction(SemanticsActions.RequestFocus)
        rule.waitForIdle()
        rule.onNode(hasText("EN") and hasClickAction()).assertIsFocused()
        rule.onNode(hasText("EN") and hasClickAction()).performKeyInput { pressKey(Key.Enter) }
        rule.waitForIdle()

        rule.onNodeWithText("Q").assertExists()
        rule.onNodeWithText("P").assertExists()
        rule.onNodeWithText("ا").assertDoesNotExist()
        // Query must not be cleared by the language switch.
        rule.onNodeWithText("شب").assertExists()

        clickKey("Q")
        rule.onNodeWithText("شبQ").assertExists()
        // Backspace works in English layout.
        rule.onNodeWithText("Backspace").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("شب").assertExists()
        // Clear works in English layout.
        rule.onNodeWithText("Clear").performClick()
        rule.waitForIdle()
        rule.onNodeWithText(tr("نام فیلم، سریال یا بازیگر را جستجو کنید…")).assertExists()

        // Switch back to Persian; layout returns and query stays empty.
        clickKey("FA")
        rule.onNodeWithText("ا").assertExists()
        rule.onNodeWithText("Q").assertDoesNotExist()
    }

    @Test
    fun persianAndEnglishQueriesReturnRealSampleResultsAndBackspaceClearWork() {
        val app = app()
        rule.setContent { DelfanTheme { SearchScreen(app.container, onOpenItem = {}) } }
        rule.mainClock.advanceTimeBy(400)
        rule.waitForIdle()

        // Persian search: "تهران" -> sample movie "شب‌های تهران".
        listOf("ت", "ه", "ر", "ا", "ن").forEach { clickKey(it) }
        rule.waitUntil(10_000) {
            rule.onAllNodesWithText("شب‌های تهران").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithText("شب‌های تهران")[0].assertExists()

        // Clear in Persian layout.
        rule.onNodeWithText(tr("پاک کردن")).performClick()
        rule.waitForIdle()
        clickKey("EN")
        listOf("T", "E", "H", "R", "A", "N").forEach { clickKey(it) }
        rule.waitUntil(10_000) {
            rule.onAllNodesWithText("شب‌های تهران").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithText("شب‌های تهران")[0].assertExists()
        rule.onNodeWithText("TEHRAN").assertExists()

        // Persian layout again; clear the preserved query, then type and backspace.
        clickKey("FA")
        rule.onNodeWithText(tr("پاک کردن")).performClick()
        rule.waitForIdle()
        clickKey("ا")
        clickKey("ب")
        rule.onNodeWithText("اب").assertExists()
        rule.onNodeWithText(tr("حذف")).performClick()
        rule.waitForIdle()
        clickKey("ا")
        rule.onNodeWithText("اا").assertExists()
        rule.onNodeWithText(tr("پاک کردن")).performClick()
        rule.waitForIdle()
        rule.onNodeWithText(tr("نام فیلم، سریال یا بازیگر را جستجو کنید…")).assertExists()
    }

    @Test
    fun returningFromDetailsKeepsSearchQueryAndKeyboardLanguage() {
        val app = app()
        rule.setContent {
            DelfanTheme {
                val nav = rememberNavController()
                NavHost(navController = nav, startDestination = "search") {
                    composable("search") {
                        SearchScreen(
                            container = app.container,
                            onOpenItem = { nav.navigate("details") },
                        )
                    }
                    composable("details") {
                        Box(modifier = Modifier.fillMaxSize()) {
                            TvButton(text = "بازگشت", onClick = { nav.popBackStack() })
                        }
                    }
                }
            }
        }
        rule.mainClock.advanceTimeBy(400)
        rule.waitForIdle()

        clickKey("EN")
        listOf("T", "E", "H", "R", "A", "N").forEach { clickKey(it) }
        rule.waitUntil(10_000) {
            rule.onAllNodesWithText("شب‌های تهران").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithContentDescription("شب‌های تهران").performClick()
        rule.waitUntil(10_000) {
            runCatching { rule.onNodeWithText("بازگشت").assertExists() }.isSuccess
        }
        rule.onNodeWithText("بازگشت").performClick()
        rule.waitForIdle()

        // Query and English keyboard layout are restored after returning.
        rule.onNodeWithText("TEHRAN").assertExists()
        rule.onNodeWithText("Q").assertExists()
        rule.onNodeWithText("ا").assertDoesNotExist()
    }

    @Test
    fun englishKeyboardExposesAllQwertyRowsAndFunctionalKeys() {
        var typed = ""
        var cleared = 0
        rule.setContent {
            DelfanTheme {
                OnScreenKeyboard(
                    onKey = { typed += it },
                    onBackspace = {},
                    onClear = { cleared++ },
                    onDone = {},
                    language = KeyboardLanguage.ENGLISH,
                )
            }
        }
        rule.waitForIdle()
        listOf(
            "Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P",
            "A", "S", "D", "F", "G", "H", "J", "K", "L",
            "Z", "X", "C", "V", "B", "N", "M",
        ).forEach { letter -> rule.onNodeWithText(letter).assertIsDisplayed() }
        rule.onNodeWithText("Space").assertExists()
        rule.onNodeWithText("Backspace").assertExists()
        rule.onNodeWithText("Clear").assertExists()
        rule.onNodeWithText("Done").assertExists()
        rule.onNodeWithText("Q").performClick()
        rule.onNodeWithText("Clear").performClick()
        rule.waitForIdle()
        assertEquals("Q", typed)
        assertEquals(1, cleared)
    }
}
