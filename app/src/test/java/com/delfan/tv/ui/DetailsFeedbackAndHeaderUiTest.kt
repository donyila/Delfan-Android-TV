package com.delfan.tv.ui

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.delfan.tv.DelfanTvApplication
import com.delfan.tv.domain.repository.DataMode
import com.delfan.tv.domain.repository.UiLanguage
import com.delfan.tv.ui.components.LocalTvdbRepository
import com.delfan.tv.ui.screens.DetailsScreen
import com.delfan.tv.ui.screens.FavoriteSelectedTint
import com.delfan.tv.ui.screens.favoriteIcon
import com.delfan.tv.ui.theme.DelfanPalette
import com.delfan.tv.ui.theme.DelfanTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class DetailsFeedbackAndHeaderUiTest {

    @get:Rule
    val rule = createComposeRule()

    private lateinit var app: DelfanTvApplication

    @Before
    fun setUp() {
        app = RuntimeEnvironment.getApplication() as DelfanTvApplication
        app.getSharedPreferences("delfan_tv_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        app.container.settings.setDataMode(DataMode.SAMPLE)
        app.container.settings.setUiLanguage(UiLanguage.ENGLISH)
        app.container.settings.clearProgress()
        app.container.settings.clearFavorites()
    }

    private fun render(
        mediaId: String = "m1",
        direction: LayoutDirection = LayoutDirection.Ltr,
        onOpenCast: (String, String) -> Unit = { _, _ -> },
        onPlay: (String, String?, String?) -> Unit = { _, _, _ -> },
    ) {
        rule.setContent {
            DelfanTheme {
                CompositionLocalProvider(
                    LocalTvdbRepository provides app.container.tvdb,
                    LocalLayoutDirection provides direction,
                ) {
                    DetailsScreen(
                        mediaId = mediaId,
                        container = app.container,
                        onBack = {},
                        onPlay = onPlay,
                        onOpenItem = {},
                        onOpenCast = onOpenCast,
                    )
                }
            }
        }
        settle()
    }

    private fun settle() {
        rule.mainClock.advanceTimeBy(700)
        rule.waitForIdle()
    }

    @Test
    fun favoritePlusChangesToGreenHeartAndRemovingRestoresPlus() {
        assertEquals("Favorite heart must be green", DelfanPalette.Good, FavoriteSelectedTint)
        assertEquals(
            "Favorited icon must be a heart",
            Icons.Filled.Favorite,
            favoriteIcon(true),
        )
        assertEquals(
            "Unfavorited icon must be a plus",
            Icons.Filled.Add,
            favoriteIcon(false),
        )
        render("m1")
        rule.onNodeWithTag("details-favorite").assertExists().assertHasClickAction()
        rule.onNodeWithContentDescription("Add to Favorites", useUnmergedTree = true).assertExists()

        rule.onNodeWithTag("details-favorite").performClick()
        settle()

        assertTrue("Favorite must be saved in the real local state", "m1" in app.container.settings.favorites.value)
        rule.onNodeWithContentDescription("Remove from Favorites", useUnmergedTree = true).assertExists()
        assertTrue(
            "Favorite click must not show red feedback text",
            rule.onAllNodesWithText("Added to My List.").fetchSemanticsNodes().isEmpty(),
        )

        rule.onNodeWithTag("details-favorite").performClick()
        settle()

        assertFalse("Removing must update real local state", "m1" in app.container.settings.favorites.value)
        rule.onNodeWithContentDescription("Add to Favorites", useUnmergedTree = true).assertExists()
        assertTrue(
            "Removing favorite must not show red feedback text",
            rule.onAllNodesWithText("Removed from My List.").fetchSemanticsNodes().isEmpty(),
        )
    }

    @Test
    fun favoriteStateRemainsAfterLeavingAndReturningToDetails() {
        var showDetails by mutableStateOf(true)
        rule.setContent {
            DelfanTheme {
                CompositionLocalProvider(
                    LocalTvdbRepository provides app.container.tvdb,
                    LocalLayoutDirection provides LayoutDirection.Ltr,
                ) {
                    if (showDetails) {
                        DetailsScreen(
                            mediaId = "m1",
                            container = app.container,
                            onBack = {},
                            onPlay = { _, _, _ -> },
                            onOpenItem = {},
                        )
                    } else {
                        Box(modifier = Modifier.fillMaxSize().testTag("away-screen")) {
                            Text("Away")
                        }
                    }
                }
            }
        }
        settle()
        rule.onNodeWithTag("details-favorite").performClick()
        settle()
        assertTrue("m1" in app.container.settings.favorites.value)

        rule.runOnIdle { showDetails = false }
        settle()
        rule.onNodeWithTag("away-screen").assertExists()

        rule.runOnIdle { showDetails = true }
        settle()
        rule.onNodeWithContentDescription("Remove from Favorites", useUnmergedTree = true).assertExists()
        assertTrue("m1" in app.container.settings.favorites.value)
    }

    @Test
    fun likeAndDislikeKeepActionsButShowNoRedFeedbackText() {
        render("m1")

        rule.onNodeWithTag("details-like").assertHasClickAction().performClick()
        settle()
        assertTrue("Like must update real state", "m1" in app.container.settings.likedIds.value)
        listOf(
            "Your like was saved.",
            "Your like was removed.",
            "Your dislike was saved.",
            "Your dislike was removed.",
            "Added to My List.",
            "Removed from My List.",
        ).forEach { text ->
            assertTrue(
                "Unexpected feedback text after Like: $text",
                rule.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty(),
            )
        }

        rule.onNodeWithTag("details-dislike").assertHasClickAction().performClick()
        settle()
        assertTrue("Dislike must update real state", "m1" in app.container.settings.dislikedIds.value)
        assertFalse("Dislike must clear Like", "m1" in app.container.settings.likedIds.value)
        listOf(
            "Your like was saved.",
            "Your like was removed.",
            "Your dislike was saved.",
            "Your dislike was removed.",
        ).forEach { text ->
            assertTrue(
                "Unexpected feedback text after Dislike: $text",
                rule.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty(),
            )
        }
        rule.onNodeWithTag("details-like").assertExists().assertHasClickAction()
        rule.onNodeWithTag("details-dislike").assertExists().assertHasClickAction()
    }

    @Test
    fun movingFocusBetweenAllHeaderButtonsDoesNotScrollThePage() {
        render("m1")
        val initial = rule.onNodeWithTag("details-hero").getBoundsInRoot()
        assertTrue("Header top must start at 0", initial.top <= 1.dp)
        assertTrue("Header must be fully visible", initial.bottom <= 540.dp)

        repeat(4) { index ->
            rule.onRoot().performKeyInput { pressKey(Key.DirectionRight) }
            rule.waitForIdle()
            val hero = rule.onNodeWithTag("details-hero").getBoundsInRoot()
            assertEquals("Header top changed on Right move $index", initial.top.value, hero.top.value, 1f)
            assertEquals(
                "Header height changed on Right move $index",
                initial.bottom.value - initial.top.value,
                hero.bottom.value - hero.top.value,
                1f,
            )
            listOf("details-play", "details-favorite", "details-like", "details-dislike").forEach { tag ->
                val b = rule.onNodeWithTag(tag).getBoundsInRoot()
                assertTrue("$tag top clipped: ${b.top}", b.top >= hero.top - 1.dp)
                assertTrue("$tag bottom clipped: ${b.bottom}", b.bottom <= hero.bottom + 1.dp)
                assertTrue("$tag outside screen bottom: ${b.bottom}", b.bottom <= 540.dp)
            }
        }
    }

    @Test
    fun backHeaderButtonFocusAlsoKeepsCompleteHeaderVisible() {
        render("m1")
        val initial = rule.onNodeWithTag("details-hero").getBoundsInRoot()
        rule.onNodeWithTag("details-back")
            .performSemanticsAction(SemanticsActions.RequestFocus)
        settle()
        rule.onNodeWithTag("details-back").assertIsFocused()
        val hero = rule.onNodeWithTag("details-hero").getBoundsInRoot()
        assertEquals(initial.top.value, hero.top.value, 1f)
        assertEquals(initial.bottom.value, hero.bottom.value, 1f)
    }

    @Test
    fun movingDownScrollsContentAndReturningRestoresCompleteHeaderWithoutRepeatedAnimation() {
        render("m1")
        val initial = rule.onNodeWithTag("details-hero").getBoundsInRoot()

        repeat(7) {
            rule.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
            rule.waitForIdle()
        }
        rule.mainClock.advanceTimeBy(150)
        rule.waitForIdle()
        assertTrue(
            "Lower content focus must scroll the header away",
            rule.onAllNodesWithTag("details-hero").fetchSemanticsNodes().isEmpty() ||
                rule.onNodeWithTag("details-hero").getBoundsInRoot().top < 0.dp,
        )
        val focusedLower = rule.onNode(androidx.compose.ui.test.isFocused()).getBoundsInRoot()
        assertTrue("Focused lower content must be on screen", focusedLower.top >= -1.dp && focusedLower.bottom <= 540.dp)

        repeat(12) {
            rule.onRoot().performKeyInput { pressKey(Key.DirectionUp) }
            rule.waitForIdle()
        }
        rule.mainClock.advanceTimeBy(400)
        rule.waitForIdle()
        val restored = rule.onNodeWithTag("details-hero").getBoundsInRoot()
        assertTrue("Header top after Up is ${restored.top}", restored.top >= -1.dp)
        assertEquals(
            "Complete header height must be restored",
            initial.bottom.value - initial.top.value,
            restored.bottom.value - restored.top.value,
            2f,
        )
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
        val later = rule.onNodeWithTag("details-hero").getBoundsInRoot()
        assertEquals("Header must not bounce after restore", restored.top.value, later.top.value, 1f)
        assertEquals("Header height must stay stable", restored.bottom.value, later.bottom.value, 1f)
    }

    @Test
    fun headerStaysStableInPersianRtlAndEnglishLtr() {
        app.container.settings.setUiLanguage(UiLanguage.PERSIAN)
        render("m1", direction = LayoutDirection.Rtl)
        val rtlInitial = rule.onNodeWithTag("details-hero").getBoundsInRoot()
        repeat(3) {
            rule.onRoot().performKeyInput { pressKey(Key.DirectionRight) }
            rule.waitForIdle()
        }
        val rtlAfter = rule.onNodeWithTag("details-hero").getBoundsInRoot()
        assertEquals(rtlInitial.top.value, rtlAfter.top.value, 1f)
        assertEquals(rtlInitial.bottom.value, rtlAfter.bottom.value, 1f)
    }

    @Test
    fun castAndCrewFocusAndNavigationStillWork() {
        var openedCastId: String? = null
        var openedCastName: String? = null
        render(
            mediaId = "m1",
            onOpenCast = { id, name ->
                openedCastId = id
                openedCastName = name
            },
        )
        // Move down until the Cast and Crew row is visible, then focus and select a cast card.
        repeat(8) {
            rule.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
            rule.waitForIdle()
        }
        rule.mainClock.advanceTimeBy(200)
        rule.waitForIdle()
        val castNode = rule.onNode(hasText("c1") and hasClickAction())
        castNode.performSemanticsAction(SemanticsActions.RequestFocus)
        rule.waitForIdle()
        castNode.assertIsFocused()
        val bounds = castNode.getBoundsInRoot()
        assertTrue("Cast card must be visible in viewport", bounds.bottom > 0.dp && bounds.top < 540.dp)
        castNode.performClick()
        rule.waitForIdle()
        assertEquals("c1", openedCastId)
        assertEquals("c1", openedCastName)
    }
}
