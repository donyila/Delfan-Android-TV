package com.delfan.tv.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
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
        rule.onNode(hasText("q") and hasClickAction()).assertDoesNotExist()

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

        rule.onNodeWithText("q").assertExists()
        rule.onNodeWithText("p").assertExists()
        rule.onNodeWithText("1").assertExists()
        rule.onNodeWithText("0").assertExists()
        rule.onNodeWithText("Shift").assertExists()
        rule.onNodeWithText("ا").assertDoesNotExist()
        // Query must not be cleared by the language switch.
        rule.onNodeWithText("شب").assertExists()

        clickKey("q")
        rule.onNodeWithText("شبq").assertExists()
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
        rule.onNodeWithText("q").assertDoesNotExist()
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
        listOf("t", "e", "h", "r", "a", "n").forEach { clickKey(it) }
        rule.waitUntil(10_000) {
            rule.onAllNodesWithText("شب‌های تهران").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithText("شب‌های تهران")[0].assertExists()
        rule.onNodeWithText("tehran").assertExists()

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
        listOf("t", "e", "h", "r", "a", "n").forEach { clickKey(it) }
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
        rule.onNodeWithText("tehran").assertExists()
        rule.onNodeWithText("q").assertExists()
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
            "q", "w", "e", "r", "t", "y", "u", "i", "o", "p",
            "a", "s", "d", "f", "g", "h", "j", "k", "l",
            "z", "x", "c", "v", "b", "n", "m",
        ).forEach { letter -> rule.onNodeWithText(letter).assertIsDisplayed() }
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
            .forEach { digit -> rule.onNodeWithText(digit).assertIsDisplayed() }
        rule.onNodeWithText("Shift").assertExists()
        rule.onNodeWithText("Space").assertExists()
        rule.onNodeWithText("Backspace").assertExists()
        rule.onNodeWithText("Clear").assertExists()
        rule.onNodeWithText("Done").assertExists()
        rule.onNodeWithText("q").performClick()
        rule.onNodeWithText("Clear").performClick()
        rule.waitForIdle()
        assertEquals("q", typed)
        assertEquals(1, cleared)
    }

    @Test
    fun englishKeyboardIsAlwaysLtrInsideRtlPersianUi() {
        rule.setContent {
            DelfanTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    OnScreenKeyboard(
                        onKey = {}, onBackspace = {}, onClear = {}, onDone = {},
                        language = KeyboardLanguage.ENGLISH,
                        dense = true,
                    )
                }
            }
        }
        rule.waitForIdle()
        val q = rule.onNodeWithText("q").getBoundsInRoot()
        val w = rule.onNodeWithText("w").getBoundsInRoot()
        val p = rule.onNodeWithText("p").getBoundsInRoot()
        assertTrue("q must be left of w: q=${q.left}, w=${w.left}", q.left < w.left)
        assertTrue("w must be left of p: w=${w.left}, p=${p.left}", w.left < p.left)
        val one = rule.onNodeWithText("1").getBoundsInRoot()
        val zero = rule.onNodeWithText("0").getBoundsInRoot()
        assertTrue("1 must be left of 0: one=${one.left}, zero=${zero.left}", one.left < zero.left)
        assertTrue("p and 0 share the right side of the keyboard", p.right <= zero.right + 1.dp)
    }

    @Test
    fun englishKeyboardIsLtrInsideLtrEnglishUi() {
        rule.setContent {
            DelfanTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    OnScreenKeyboard(
                        onKey = {}, onBackspace = {}, onClear = {}, onDone = {},
                        language = KeyboardLanguage.ENGLISH,
                        dense = true,
                    )
                }
            }
        }
        rule.waitForIdle()
        val q = rule.onNodeWithText("q").getBoundsInRoot()
        val w = rule.onNodeWithText("w").getBoundsInRoot()
        assertTrue("q must be left of w in English UI", q.left < w.left)
    }

    @Test
    fun persianKeyboardStaysRtlEvenInsideLtrParent() {
        rule.setContent {
            DelfanTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    OnScreenKeyboard(
                        onKey = {}, onBackspace = {}, onClear = {}, onDone = {},
                        language = KeyboardLanguage.PERSIAN,
                        dense = true,
                    )
                }
            }
        }
        rule.waitForIdle()
        val alef = rule.onNodeWithText("ا").getBoundsInRoot()
        val be = rule.onNodeWithText("ب").getBoundsInRoot()
        assertTrue("Persian first key must be right of the second key", alef.left > be.left)
    }

    @Test
    fun shiftToggleChangesCaseAndSupportsConsecutiveUppercase() {
        var typed = ""
        rule.setContent {
            DelfanTheme {
                OnScreenKeyboard(
                    onKey = { typed += it },
                    onBackspace = {}, onClear = {}, onDone = {},
                    language = KeyboardLanguage.ENGLISH,
                    dense = true,
                )
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText("q").assertExists()
        rule.onNodeWithText("Q").assertDoesNotExist()

        rule.onNodeWithText("Shift").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Q").assertExists()
        rule.onNodeWithText("q").assertDoesNotExist()
        rule.onNodeWithText("Q").performClick()
        rule.onNodeWithText("S").performClick()
        rule.onNodeWithText("2").performClick()
        rule.waitForIdle()
        assertEquals("QS2", typed)

        // Shift stays active until toggled off (toggle mode for several capitals).
        rule.onNodeWithText("Shift").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("q").assertExists()
        rule.onNodeWithText("Q").assertDoesNotExist()
        rule.onNodeWithText("q").performClick()
        rule.waitForIdle()
        assertEquals("QS2q", typed)
    }

    @Test
    fun numbersEnterIntoQueryAndFocusStaysOnKeyboard() {
        val app = app()
        rule.setContent { DelfanTheme { SearchScreen(app.container, onOpenItem = {}) } }
        rule.mainClock.advanceTimeBy(400)
        rule.waitForIdle()
        clickKey("EN")
        rule.onNode(hasText("1") and hasClickAction())
            .performSemanticsAction(SemanticsActions.RequestFocus)
        rule.waitForIdle()
        rule.onNode(hasText("1") and hasClickAction()).performKeyInput { pressKey(Key.Enter) }
        rule.waitForIdle()
        clickKey("2")
        rule.onNodeWithText("12").assertExists()
        // Focus must stay on the keyboard after entering a number.
        rule.onNode(androidx.compose.ui.test.isFocused()).assertExists()
        rule.onNodeWithTag("search-input").assertIsNotFocused()
    }

    @Test
    fun switchingLanguageResetsShiftButKeepsQuery() {
        val app = app()
        rule.setContent { DelfanTheme { SearchScreen(app.container, onOpenItem = {}) } }
        rule.mainClock.advanceTimeBy(400)
        rule.waitForIdle()
        clickKey("EN")
        rule.onNodeWithText("Shift").performClick()
        rule.waitForIdle()
        clickKey("T")
        rule.onNodeWithTag("search-input").assertTextContains("T")
        clickKey("FA")
        rule.onNodeWithText("ا").assertExists()
        clickKey("EN")
        // Shift must reset to lowercase, and the query must be preserved.
        rule.onNodeWithText("q").assertExists()
        rule.onNodeWithText("Q").assertDoesNotExist()
        rule.onNodeWithTag("search-input").assertTextContains("T")
    }
}
