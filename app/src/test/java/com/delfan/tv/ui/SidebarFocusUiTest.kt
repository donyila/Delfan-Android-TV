package com.delfan.tv.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import com.delfan.tv.DelfanTvApplication
import com.delfan.tv.common.AppLocale
import com.delfan.tv.domain.model.MediaType
import com.delfan.tv.domain.repository.DataMode
import com.delfan.tv.domain.repository.UiLanguage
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
class SidebarFocusUiTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var app: DelfanTvApplication

    @Before
    fun setUp() {
        app = RuntimeEnvironment.getApplication() as DelfanTvApplication
        val settings = app.container.settings
        settings.setDataMode(DataMode.SAMPLE)
        settings.setUiLanguage(UiLanguage.PERSIAN)
        settings.setShowEnglishTitles(false)
        AppLocale.current = UiLanguage.PERSIAN
        settings.clearFavorites()
        settings.toggleFavorite("m1")
        settings.clearLastViewed()
        settings.recordLastViewed("m1", "شب‌های تهران", MediaType.MOVIE, null)
        settings.clearProgress()
        app.container.homeFocusKey = null
    }

    @After
    fun tearDown() {
        AppLocale.current = UiLanguage.PERSIAN
    }

    private fun renderApp() {
        rule.setContent { DelfanTheme { DelfanApp() } }
        rule.waitUntil(10_000) {
            runCatching {
                rule.onNodeWithContentDescription("تنظیمات").assertExists()
            }.isSuccess
        }
        rule.waitForIdle()
    }

    private fun railItem(label: String) = rule
        .onAllNodes(hasContentDescription(label) and hasClickAction())
        .onFirst()

    private fun selectRail(label: String) {
        val item = railItem(label)
        item.performSemanticsAction(SemanticsActions.RequestFocus)
        rule.waitForIdle()
        item.assertIsFocused()
        item.performKeyInput { pressKey(Key.Enter) }
        rule.waitForIdle()
    }

    private fun focusedInContent(): Boolean {
        val focused = rule.onAllNodes(isFocused()).fetchSemanticsNodes()
        if (focused.isEmpty()) return false
        return runCatching {
            val rail = railItem("تنظیمات").getBoundsInRoot()
            val content = rule.onAllNodes(isFocused()).onFirst().getBoundsInRoot()
            // The rail is full height on the right for Persian RTL and on the left for English LTR.
            content.right <= rail.left + 1.dp || content.left >= rail.right - 1.dp
        }.getOrDefault(false)
    }

    private fun waitForContentFocus(timeout: Long = 10_000) {
        rule.waitUntil(timeout) { focusedInContent() }
        rule.waitForIdle()
    }

    @Test
    fun selectingEverySidebarDestinationMovesFocusIntoContent() {
        renderApp()
        val destinations = listOf(
            "خانه" to { rule.onNodeWithTag("home-hero").assertExists() },
            "فیلم‌ها" to { rule.onNodeWithText("فیلم‌های سینمایی").assertExists() },
            "سریال‌ها" to { rule.onNodeWithText("سریال‌ها").assertExists() },
            "جستجو" to { rule.onNodeWithTag("search-keyboard").assertExists() },
            "علاقه‌مندی‌ها" to { rule.onNodeWithText("علاقه‌مندی‌ها").assertExists() },
            "آخرین بازدیدها" to { rule.onNodeWithText("آخرین بازدیدها").assertExists() },
            "تنظیمات" to { rule.onNodeWithText("زبان رابط کاربری").assertExists() },
            "ژانرها" to { rule.onNodeWithText("ژانرها").assertExists() },
            "مجموعه‌ها" to { rule.onNodeWithText("کالکشن‌ها").assertExists() },
        )
        destinations.forEach { (label, assertDestination) ->
            selectRail(label)
            waitForContentFocus()
            assertDestination()
            assertTrue("$label must not keep focus on the sidebar", !railItem(label).isFocused())
        }
    }

    @Test
    fun dpadStillMovesInsideDestinationAfterSidebarNavigation() {
        renderApp()
        selectRail("فیلم‌ها")
        waitForContentFocus()
        rule.waitUntil(5_000) {
            rule.onAllNodesWithText("فیلم‌های سینمایی").fetchSemanticsNodes().isNotEmpty()
        }
        val before = rule.onAllNodes(isFocused()).onFirst().getBoundsInRoot()
        rule.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        rule.waitForIdle()
        rule.waitUntil(5_000) { focusedInContent() }
        val after = rule.onAllNodes(isFocused()).onFirst().getBoundsInRoot()
        assertTrue(
            "D-pad Down must move focus inside the destination",
            after.top != before.top || after.left != before.left,
        )
        assertTrue("Focus must stay out of the sidebar", focusedInContent())
    }

    @Test
    fun accountWithNoControlDoesNotLeaveFocusOnSidebar() {
        renderApp()
        selectRail("حساب کاربری")
        rule.waitUntil(5_000) {
            rule.onAllNodesWithText("حالت نمونه فعال است").fetchSemanticsNodes().isNotEmpty()
        }
        // Central fallback moves focus to a neutral content node when the
        // destination has no focusable control.
        rule.mainClock.advanceTimeBy(6_000)
        rule.waitForIdle()
        railItem("حساب کاربری").assertIsNotFocused()
        val focused = rule.onAllNodes(isFocused()).fetchSemanticsNodes()
        val details = focused.joinToString { n -> "${n.boundsInRoot} ${n.config}" }
        assertTrue("No invalid/sidebar control may keep focus: $details", focused.isEmpty() || focusedInContent())
    }

    @Test
    fun backFromDestinationReturnsToHomeWithoutBreakingFocus() {
        renderApp()
        selectRail("فیلم‌ها")
        waitForContentFocus()
        rule.waitUntil(5_000) {
            rule.onAllNodesWithText("فیلم‌های سینمایی").fetchSemanticsNodes().isNotEmpty()
        }
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.mainClock.advanceTimeBy(900)
        rule.waitForIdle()
        rule.waitUntil(5_000) {
            runCatching { rule.onNodeWithTag("home-hero").assertExists() }.isSuccess
        }
        rule.waitUntil(5_000) { focusedInContent() }
        railItem("فیلم‌ها").assertIsNotFocused()
    }
}

private fun androidx.compose.ui.test.SemanticsNodeInteraction.isFocused(): Boolean =
    runCatching { assertIsFocused() }.isSuccess
