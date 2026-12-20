package com.delfan.tv.ui

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.delfan.tv.DelfanTvApplication
import com.delfan.tv.domain.model.MediaType
import com.delfan.tv.domain.model.WatchProgress
import com.delfan.tv.domain.repository.DataMode
import com.delfan.tv.domain.repository.UiLanguage
import com.delfan.tv.ui.components.LocalTvdbRepository
import com.delfan.tv.ui.screens.DetailsScreen
import com.delfan.tv.ui.theme.DelfanTheme
import org.junit.Assert.assertEquals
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
class DetailsScreenUiTest {

    @get:Rule
    val rule = createComposeRule()

    private val minute = 60_000L
    private lateinit var app: DelfanTvApplication

    @Before
    fun setUp() {
        app = RuntimeEnvironment.getApplication() as DelfanTvApplication
        app.getSharedPreferences("delfan_tv_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        app.container.settings.setDataMode(DataMode.SAMPLE)
        app.container.settings.setUiLanguage(UiLanguage.ENGLISH)
        app.container.settings.clearProgress()
    }

    private fun render(mediaId: String, onPlay: (String, String?, String?) -> Unit = { _, _, _ -> }) {
        rule.setContent {
            DelfanTheme {
                CompositionLocalProvider(
                    LocalTvdbRepository provides app.container.tvdb,
                    LocalLayoutDirection provides LayoutDirection.Ltr,
                ) {
                    DetailsScreen(
                        mediaId = mediaId,
                        container = app.container,
                        onBack = {},
                        onPlay = onPlay,
                        onOpenItem = {},
                        onOpenCast = { _, _ -> },
                    )
                }
            }
        }
        rule.mainClock.advanceTimeBy(700)
        rule.waitForIdle()
    }

    @Test
    fun headerStartsCompleteScrollsWithPageAndReturnsComplete() {
        render("m1")
        val initial = rule.onNodeWithTag("details-hero").getBoundsInRoot()
        assertTrue("Header top must start at 0, got ${initial.top}", initial.top <= 1.dp)
        assertTrue("Header height too small: ${initial.bottom - initial.top}", initial.bottom - initial.top >= 300.dp)

        repeat(8) {
            rule.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
            rule.waitForIdle()
        }
        rule.mainClock.advanceTimeBy(100)
        rule.waitForIdle()
        assertTrue(
            "Header must scroll away with content, not stay fixed",
            rule.onAllNodesWithTag("details-hero").fetchSemanticsNodes().isEmpty() ||
                rule.onNodeWithTag("details-hero").getBoundsInRoot().top < 0.dp,
        )

        repeat(12) {
            rule.onRoot().performKeyInput { pressKey(Key.DirectionUp) }
            rule.waitForIdle()
        }
        rule.mainClock.advanceTimeBy(300)
        rule.waitForIdle()
        val back = rule.onNodeWithTag("details-hero").getBoundsInRoot()
        assertTrue("Header top after returning is ${back.top}", back.top >= -1.dp)
        assertTrue(
            "Header height after returning is ${back.bottom - back.top}",
            back.bottom - back.top >= (initial.bottom - initial.top) - 2.dp,
        )
    }

    @Test
    fun movingFocusBetweenHeaderButtonsDoesNotJumpThePage() {
        render("m1")
        val initial = rule.onNodeWithTag("details-hero").getBoundsInRoot()
        repeat(3) {
            rule.onRoot().performKeyInput { pressKey(Key.DirectionRight) }
            rule.waitForIdle()
            val bounds = rule.onNodeWithTag("details-hero").getBoundsInRoot()
            assertEquals("Header top changed on Right focus move", initial.top.value, bounds.top.value, 1f)
            assertEquals("Header height changed on Right focus move", initial.bottom.value - initial.top.value, bounds.bottom.value - bounds.top.value, 1f)
        }
    }

    @Test
    fun unwatchedMovieShowsPlayAndNoProgress() {
        render("m1")
        assertTrue(rule.onAllNodesWithText("Play").fetchSemanticsNodes().isNotEmpty())
        assertTrue(rule.onAllNodesWithText("Resume").fetchSemanticsNodes().isEmpty())
        assertTrue(rule.onAllNodesWithText("0:45:00 / 2:00:00").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun halfWatchedMovieShowsResumeProgressAndOpensSameTitle() {
        app.container.settings.saveProgress(
            WatchProgress(
                mediaId = "m1",
                episodeId = null,
                positionMs = 45 * minute,
                durationMs = 120 * minute,
                title = "شب‌های تهران",
            )
        )
        var playedId: String? = null
        var playedEpisode: String? = null
        render("m1") { id, ep, _ ->
            playedId = id
            playedEpisode = ep
        }
        assertTrue(rule.onAllNodesWithText("Resume").fetchSemanticsNodes().isNotEmpty())
        assertTrue(rule.onAllNodesWithText("Play").fetchSemanticsNodes().isEmpty())
        assertTrue(rule.onAllNodesWithText("0:45:00 / 2:00:00").fetchSemanticsNodes().isNotEmpty())

        rule.onNode(hasText("Resume") and hasClickAction()).performClick()
        rule.waitForIdle()
        assertEquals("m1", playedId)
        assertEquals(null, playedEpisode)
    }

    @Test
    fun seriesResumeTargetsTheSavedEpisode() {
        app.container.settings.saveProgress(
            WatchProgress(
                mediaId = "s1",
                episodeId = "s1-s1-e1",
                positionMs = 10 * minute,
                durationMs = 40 * minute,
                title = "سایه‌های شهر",
                updatedAt = 1,
            )
        )
        app.container.settings.saveProgress(
            WatchProgress(
                mediaId = "s1",
                episodeId = "s1-s1-e2",
                positionMs = 5 * minute,
                durationMs = 40 * minute,
                title = "سایه‌های شهر",
                updatedAt = 2,
            )
        )
        var playedId: String? = null
        var playedEpisode: String? = null
        render("s1") { id, ep, _ ->
            playedId = id
            playedEpisode = ep
        }
        assertTrue(rule.onAllNodesWithText("Resume").fetchSemanticsNodes().isNotEmpty())
        assertTrue(rule.onAllNodesWithText("5:00 / 40:00").fetchSemanticsNodes().isNotEmpty())
        rule.onNode(hasText("Resume") and hasClickAction()).performClick()
        rule.waitForIdle()
        assertEquals("s1", playedId)
        assertEquals("s1-s1-e2", playedEpisode)
    }

    @Test
    fun englishUiNeverShowsPersianOverviewAndUsesEnglishFallback() {
        app.container.settings.setUiLanguage(UiLanguage.ENGLISH)
        render("m1")
        assertTrue(
            "Persian Delfan overview must not appear in English UI",
            rule.onAllNodesWithText("راننده شب‌کار", substring = true).fetchSemanticsNodes().isEmpty(),
        )
        assertTrue(
            "English empty fallback must appear",
            rule.onAllNodesWithText("No description is available for this title.").fetchSemanticsNodes().isNotEmpty(),
        )
    }

    @Test
    fun englishUiShowsEnglishGenresAndCountry() {
        app.container.settings.setUiLanguage(UiLanguage.ENGLISH)
        render("m1")
        assertTrue(
            "English genre names must appear",
            rule.onAllNodesWithText("Drama", substring = true).fetchSemanticsNodes().isNotEmpty(),
        )
        assertTrue(
            "English country name must appear",
            rule.onAllNodesWithText("Iran", substring = true).fetchSemanticsNodes().isNotEmpty(),
        )
        assertTrue(
            "Persian genre must not appear in English UI",
            rule.onAllNodesWithText("درام", substring = true).fetchSemanticsNodes().isEmpty(),
        )
        assertTrue(
            "Persian country must not appear in English UI",
            rule.onAllNodesWithText("ایران", substring = true).fetchSemanticsNodes().isEmpty(),
        )
    }

    @Test
    fun persianUiKeepsPersianGenresAndCountry() {
        app.container.settings.setUiLanguage(UiLanguage.PERSIAN)
        render("m1")
        assertTrue(
            "Persian genre names must stay in Persian UI",
            rule.onAllNodesWithText("درام", substring = true).fetchSemanticsNodes().isNotEmpty(),
        )
        assertTrue(
            "Persian country name must stay in Persian UI",
            rule.onAllNodesWithText("ایران", substring = true).fetchSemanticsNodes().isNotEmpty(),
        )
    }

    @Test
    fun persianUiKeepsPersianOverview() {
        app.container.settings.setUiLanguage(UiLanguage.PERSIAN)
        render("m1")
        assertTrue(
            "Persian overview must stay visible in Persian UI",
            rule.onAllNodesWithText("راننده شب‌کار", substring = true).fetchSemanticsNodes().isNotEmpty(),
        )
    }

    @Test
    fun completedMovieShowsPlayNotResume() {
        app.container.settings.saveProgress(
            WatchProgress(
                mediaId = "m1",
                episodeId = null,
                positionMs = 119 * minute,
                durationMs = 120 * minute,
                title = "شب‌های تهران",
            )
        )
        render("m1")
        assertTrue(rule.onAllNodesWithText("Play").fetchSemanticsNodes().isNotEmpty())
        assertTrue(rule.onAllNodesWithText("Resume").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun unwatchedMoviePlayInvokesCallback() {
        var playedId: String? = null
        var playedEpisode: String? = null
        var playedQuality: String? = null
        render("m1") { id, ep, q ->
            playedId = id
            playedEpisode = ep
            playedQuality = q
        }
        assertTrue(rule.onAllNodesWithText("Play").fetchSemanticsNodes().isNotEmpty())
        rule.onNode(hasText("Play") and hasClickAction()).performClick()
        rule.waitForIdle()
        assertEquals("m1", playedId)
        assertEquals(null, playedEpisode)
        assertEquals(null, playedQuality)
    }

}
