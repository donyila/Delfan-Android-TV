package com.delfan.tv.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import com.delfan.tv.DelfanTvApplication
import com.delfan.tv.common.AppLocale
import com.delfan.tv.domain.repository.DataMode
import com.delfan.tv.domain.repository.UiLanguage
import com.delfan.tv.ui.screens.SearchScreen
import com.delfan.tv.ui.theme.DelfanTheme
import org.junit.After
import org.junit.Assert.assertTrue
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
class SearchScreenLayoutTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var app: DelfanTvApplication

    @Before
    fun setUp() {
        app = RuntimeEnvironment.getApplication() as DelfanTvApplication
        app.container.settings.setDataMode(DataMode.SAMPLE)
        app.container.settings.clearSearchHistory()
        app.container.settings.setUiLanguage(UiLanguage.PERSIAN)
        AppLocale.current = UiLanguage.PERSIAN
    }

    @After
    fun resetLocale() {
        AppLocale.current = UiLanguage.PERSIAN
    }

    private fun renderSearch() {
        rule.setContent { DelfanTheme { SearchScreen(app.container, onOpenItem = {}) } }
        rule.mainClock.advanceTimeBy(400)
        rule.waitForIdle()
    }

    private fun clickKey(label: String) {
        rule.onNode(hasText(label) and hasClickAction()).performClick()
        rule.waitForIdle()
    }

    private fun typeTehranAndWait() {
        clickKey("EN")
        listOf("t", "e", "h", "r", "a", "n").forEach { clickKey(it) }
        rule.waitUntil(10_000) {
            rule.onAllNodesWithText("شب‌های تهران").fetchSemanticsNodes().isNotEmpty()
        }
        rule.waitForIdle()
    }

    @Test
    fun resultsStayAboveKeyboardWithSmallPosters() {
        renderSearch()
        typeTehranAndWait()

        val results = rule.onNodeWithTag("search-results").getBoundsInRoot()
        val keyboard = rule.onNodeWithTag("search-keyboard").getBoundsInRoot()
        assertTrue(
            "Results must be above the keyboard: results.bottom=${results.bottom}, keyboard.top=${keyboard.top}",
            results.bottom <= keyboard.top + 1.dp,
        )
        assertTrue(
            "Results area must keep usable height, got ${results.bottom - results.top}",
            results.bottom - results.top >= 80.dp,
        )
        rule.onNodeWithTag("search-results-grid").assertIsDisplayed()
        rule.onNodeWithTag("search-keyboard").assertIsDisplayed()

        rule.onNodeWithText("tehran").assertExists()
        rule.onNodeWithText("1").assertExists()
        rule.onNodeWithText("0").assertExists()
        rule.onNodeWithText("Shift").assertExists()
        val poster = rule.onAllNodesWithContentDescription("شب‌های تهران")[0].getBoundsInRoot()
        val width = poster.right - poster.left
        assertTrue("Search poster must be noticeably smaller than 96dp, got $width", width <= 80.dp)
    }

    @Test
    fun dpadMovesBetweenInputKeyboardAndResults() {
        renderSearch()
        typeTehranAndWait()

        // Keyboard -> input (Up from the top number row).
        rule.onNode(hasText("1") and hasClickAction())
            .performSemanticsAction(SemanticsActions.RequestFocus)
        rule.waitForIdle()
        rule.onNode(hasText("1") and hasClickAction()).assertIsFocused()
        rule.onNode(hasText("1") and hasClickAction())
            .performKeyInput { pressKey(Key.DirectionUp) }
        rule.waitForIdle()
        rule.onNodeWithTag("search-input").assertIsFocused()

        // Input -> keyboard (Down).
        rule.onNodeWithTag("search-input").performKeyInput { pressKey(Key.DirectionDown) }
        rule.waitForIdle()
        rule.onNodeWithTag("search-input").assertIsNotFocused()
        rule.onNode(androidx.compose.ui.test.isFocused()).assertExists()

        // Input -> results (Up).
        rule.onNodeWithTag("search-input")
            .performSemanticsAction(SemanticsActions.RequestFocus)
        rule.waitForIdle()
        rule.onNodeWithTag("search-input").performKeyInput { pressKey(Key.DirectionUp) }
        rule.waitForIdle()
        rule.onNodeWithTag("search-input").assertIsNotFocused()
        rule.onAllNodesWithContentDescription("شب‌های تهران")[0].assertIsFocused()

        // Results -> input (Down).
        rule.onAllNodesWithContentDescription("شب‌های تهران")[0]
            .performKeyInput { pressKey(Key.DirectionDown) }
        rule.waitForIdle()
        rule.onNodeWithTag("search-input").assertIsFocused()
    }

    @Test
    fun backHidesKeyboardWithoutClearingQueryOrResults() {
        renderSearch()
        typeTehranAndWait()
        rule.onNodeWithText("tehran").assertExists()

        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(200)
        rule.waitForIdle()

        rule.onNode(hasText("q") and hasClickAction()).assertDoesNotExist()
        rule.onNodeWithText("tehran").assertExists()
        rule.onNodeWithText("شب‌های تهران").assertExists()
        rule.onNodeWithTag("search-input").assertIsFocused()
    }
}
