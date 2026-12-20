package com.delfan.tv.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackGroup
import androidx.media3.common.Tracks
import com.delfan.tv.common.AppLocale
import com.delfan.tv.domain.model.StreamOption
import com.delfan.tv.domain.repository.UiLanguage
import com.delfan.tv.player.PlayerControls
import com.delfan.tv.ui.screens.PlayerControlButtonSize
import com.delfan.tv.ui.screens.PlayerScreenLayout
import com.delfan.tv.ui.screens.TrackPanel
import com.delfan.tv.ui.theme.DelfanTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-land-xhdpi")
class PlayerControlsUiTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private class Harness {
        var controlsVisible by mutableStateOf(true)
        var isPlaying by mutableStateOf(true)
        var panel by mutableStateOf(TrackPanel.NONE)
        var qualityPanel by mutableStateOf(false)
        var left = false
        var toggleCount = 0
        var selectedQualityId: String? = null
        var selectedTrackGroup: String? = null
        var selectedTrackIndex: Int? = null
        var layoutDirection: LayoutDirection = LayoutDirection.Ltr
    }

    private val qualities = listOf(
        StreamOption("q-disabled", "4K", "https://example.test/4k", playAllowed = false),
        StreamOption("q-720", "720p", "https://example.test/720", playAllowed = true),
        StreamOption("q-1080", "1080p", "https://example.test/1080", playAllowed = true),
    )

    @Before
    fun setUp() {
        AppLocale.current = UiLanguage.ENGLISH
    }

    @After
    fun tearDown() {
        AppLocale.current = UiLanguage.PERSIAN
    }

    private fun textTracks(): Tracks {
        val english = Format.Builder()
            .setSampleMimeType(MimeTypes.TEXT_VTT)
            .setLabel("English")
            .setLanguage("en")
            .build()
        val persian = Format.Builder()
            .setSampleMimeType(MimeTypes.TEXT_VTT)
            .setLabel("Persian")
            .setLanguage("fa")
            .build()
        val group = TrackGroup("subs", english, persian)
        return Tracks(
            listOf(
                Tracks.Group(
                    group,
                    false,
                    intArrayOf(C.FORMAT_HANDLED, C.FORMAT_HANDLED),
                    booleanArrayOf(true, true),
                )
            )
        )
    }

    private fun audioTracks(): Tracks {
        val english = Format.Builder()
            .setSampleMimeType(MimeTypes.AUDIO_AAC)
            .setLabel("English audio")
            .setLanguage("en")
            .build()
        val persian = Format.Builder()
            .setSampleMimeType(MimeTypes.AUDIO_AAC)
            .setLabel("Persian audio")
            .setLanguage("fa")
            .build()
        val group = TrackGroup("audio", english, persian)
        return Tracks(
            listOf(
                Tracks.Group(
                    group,
                    false,
                    intArrayOf(C.FORMAT_HANDLED, C.FORMAT_HANDLED),
                    booleanArrayOf(true, true),
                )
            )
        )
    }

    private fun render(
        harness: Harness,
        tracks: Tracks = textTracks(),
        streams: List<StreamOption> = qualities,
        showQuality: Boolean = true,
    ) {
        rule.setContent {
            DelfanTheme {
                CompositionLocalProvider(LocalLayoutDirection provides harness.layoutDirection) {
                    PlayerScreenLayout(
                        title = "Test Video",
                        subtitle = null,
                        badgeText = "Playing",
                        badgeColor = Color.Gray,
                        playbackError = null,
                        endedText = null,
                        isPlaying = harness.isPlaying,
                        controlsVisible = harness.controlsVisible,
                        panel = harness.panel,
                        qualityPanel = harness.qualityPanel,
                        tracks = tracks,
                        qualities = streams,
                        selectedQualityId = harness.selectedQualityId,
                        positionMs = 10_000L,
                        durationMs = 60_000L,
                        isSample = false,
                        hasPreviousEpisode = true,
                        hasNextEpisode = true,
                        showQuality = showQuality,
                        onTogglePlay = {
                            harness.toggleCount++
                            harness.isPlaying = !harness.isPlaying
                            harness.controlsVisible = true
                        },
                        onSeekBy = {},
                        onShowControls = { harness.controlsVisible = true },
                        onLeavePlayer = { harness.left = true },
                        onPanelChange = { harness.panel = it },
                        onQualityPanelChange = { harness.qualityPanel = it },
                        onSelectTrack = { group, index, _ ->
                            harness.selectedTrackGroup = group?.id
                            harness.selectedTrackIndex = index
                        },
                        onSelectQuality = { stream ->
                            harness.selectedQualityId = stream.id
                        },
                        onPreviousEpisode = {},
                        onNextEpisode = {},
                    )
                }
            }
        }
        settle()
    }

    private fun settle() {
        rule.mainClock.advanceTimeBy(250)
        rule.waitForIdle()
    }

    private fun pressBack() {
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        settle()
    }

    @Test
    fun controlsRenderIconsInsteadOfTextLabels() {
        render(Harness())
        listOf(
            "player-control-play_pause",
            "player-control-seek_back",
            "player-control-seek_forward",
            "player-control-subtitles",
            "player-control-audio",
            "player-control-quality",
            "player-control-previous",
            "player-control-next",
            "player-control-back",
        ).forEach { tag ->
            rule.onNodeWithTag(tag).assertExists()
        }
        listOf("Pause", "Subtitles", "Audio", "Quality", "Back", "Previous Episode", "Next Episode")
            .forEach { label ->
                assertTrue(
                    "Missing icon content description: $label",
                    rule.onAllNodesWithContentDescription(label, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty(),
                )
            }
        listOf("Pause", "Play", "Subtitles", "Audio", "Quality").forEach { text ->
            assertTrue(
                "Player control must not use text label: $text",
                rule.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty(),
            )
        }
    }

    @Test
    fun controlsAreCompactAndHorizontallyCenteredOn960x540() {
        render(Harness())
        val root = rule.onRoot().getBoundsInRoot()
        val play = rule.onNodeWithTag("player-control-play_pause").getBoundsInRoot()
        val back = rule.onNodeWithTag("player-control-back").getBoundsInRoot()
        val width = play.right - play.left
        val height = play.bottom - play.top
        assertEquals(PlayerControlButtonSize.value, width.value, 1f)
        assertEquals(PlayerControlButtonSize.value, height.value, 1f)
        assertTrue("Player button must be compact, got $width x $height", width <= 48.dp && height <= 48.dp)

        val groupCenter = (play.left.value + back.right.value) / 2f
        val screenCenter = (root.left.value + root.right.value) / 2f
        assertEquals("Control group must be centered", screenCenter, groupCenter, 2f)
        val groupWidth = back.right.value - play.left.value
        assertTrue("Control group must fit on a 960dp screen, got $groupWidth dp", groupWidth <= 520f)
        assertTrue("Controls must be inside screen bounds", play.left >= 0.dp && back.right <= 960.dp)
    }

    @Test
    fun backWhileControlsHiddenRevealsControlsWithoutExitingOrStopping() {
        val harness = Harness().apply { controlsVisible = false }
        render(harness)
        assertTrue(rule.onAllNodesWithTag("player-controls").fetchSemanticsNodes().isEmpty())

        pressBack()

        assertFalse("Back must not exit when controls are hidden", harness.left)
        assertTrue("Back must reveal controls", harness.controlsVisible)
        assertTrue("Playback must continue", harness.isPlaying)
        assertEquals(0, harness.toggleCount)
        rule.onNodeWithTag("player-controls").assertExists()
        rule.onNodeWithTag("player-control-play_pause").assertIsFocused()
    }

    @Test
    fun backWhileControlsVisibleExitsPlayerImmediately() {
        val harness = Harness()
        render(harness)
        pressBack()

        assertTrue("Back must exit when controls are visible", harness.left)
        assertEquals(0, harness.toggleCount)
    }

    @Test
    fun okCenterAndEnterTogglePlayPauseWithFocusedButton() {
        val harness = Harness().apply { controlsVisible = false }
        render(harness)

        rule.onRoot().performKeyInput { pressKey(Key.DirectionCenter) }
        settle()

        assertFalse("First OK must pause playback", harness.isPlaying)
        assertTrue("First OK must reveal controls", harness.controlsVisible)
        assertEquals(1, harness.toggleCount)
        rule.onNodeWithTag("player-control-play_pause").assertIsFocused()

        rule.onNodeWithTag("player-control-play_pause").performKeyInput { pressKey(Key.Enter) }
        settle()

        assertTrue("Second OK/Enter must resume playback", harness.isPlaying)
        assertEquals(2, harness.toggleCount)

        rule.onNodeWithTag("player-control-play_pause").performKeyInput { pressKey(Key.DirectionCenter) }
        settle()
        assertFalse("Visible OK on play/pause must pause again", harness.isPlaying)
        assertEquals(3, harness.toggleCount)
    }

    @Test
    fun okInSubtitlesPopupSelectsOptionWithoutTogglingPlaybackAndReturnsFocus() {
        val harness = Harness()
        render(harness)

        rule.onNodeWithTag("player-control-subtitles").performClick()
        settle()
        assertEquals(TrackPanel.SUBTITLES, harness.panel)
        rule.onNodeWithTag("player-popup-option-0").assertIsFocused()

        rule.onNodeWithTag("player-popup-option-0").performKeyInput { pressKey(Key.Enter) }
        settle()

        assertEquals("subs", harness.selectedTrackGroup)
        assertEquals(0, harness.selectedTrackIndex)
        assertEquals("Selecting must close the popup", TrackPanel.NONE, harness.panel)
        assertTrue("Selecting must not pause playback", harness.isPlaying)
        assertEquals("OK in popup must not toggle playback", 0, harness.toggleCount)
        rule.onNodeWithTag("player-control-subtitles").assertIsFocused()
    }

    @Test
    fun audioPopupRequestsFirstOptionAndBackClosesWithoutChangingSelection() {
        val harness = Harness()
        render(harness, tracks = audioTracks())

        rule.onNodeWithTag("player-control-audio").performClick()
        settle()
        assertEquals(TrackPanel.AUDIO, harness.panel)
        rule.onNodeWithTag("player-popup-option-0").assertIsFocused()

        pressBack()

        assertEquals(TrackPanel.NONE, harness.panel)
        assertNull(harness.selectedTrackGroup)
        assertFalse("Popup Back must not exit the player", harness.left)
        assertTrue(harness.controlsVisible)
        assertEquals(0, harness.toggleCount)
        rule.onNodeWithTag("player-control-audio").assertIsFocused()
    }

    @Test
    fun qualityPopupFocusesFirstSelectableOptionAndSelectionReturnsFocus() {
        val harness = Harness()
        render(harness)

        rule.onNodeWithTag("player-control-quality").performClick()
        settle()
        assertTrue(harness.qualityPanel)
        rule.onNodeWithTag("player-popup-option-0").assertIsNotEnabled()
        rule.onNodeWithTag("player-popup-option-1").assertIsFocused()

        rule.onNodeWithTag("player-popup-option-1").performKeyInput { pressKey(Key.Enter) }
        settle()

        assertEquals("q-720", harness.selectedQualityId)
        assertFalse("Selecting quality must close the popup", harness.qualityPanel)
        assertTrue("Selecting quality must preserve playback", harness.isPlaying)
        assertEquals(0, harness.toggleCount)
        rule.onNodeWithTag("player-control-quality").assertIsFocused()
    }

    @Test
    fun qualityPopupBackClosesWithoutChangingSelectionAndReturnsFocus() {
        val harness = Harness()
        render(harness)

        rule.onNodeWithTag("player-control-quality").performClick()
        settle()
        pressBack()

        assertFalse(harness.qualityPanel)
        assertNull(harness.selectedQualityId)
        assertFalse("Popup Back must not exit the player", harness.left)
        assertTrue(harness.controlsVisible)
        assertEquals(0, harness.toggleCount)
        rule.onNodeWithTag("player-control-quality").assertIsFocused()
    }

    @Test
    fun emptyQualityListSafelyFocusesCloseButton() {
        val harness = Harness()
        render(harness, streams = emptyList())

        rule.onNodeWithTag("player-control-quality").performClick()
        settle()
        assertTrue(harness.qualityPanel)
        rule.onNodeWithTag("player-popup-close").assertIsFocused()

        pressBack()
        assertFalse(harness.qualityPanel)
        assertFalse(harness.left)
        rule.onNodeWithTag("player-control-quality").assertIsFocused()
    }

    @Test
    fun emptySubtitleListSafelyFocusesCloseButton() {
        val harness = Harness()
        render(harness, tracks = Tracks.EMPTY)

        rule.onNodeWithTag("player-control-subtitles").performClick()
        settle()
        assertEquals(TrackPanel.SUBTITLES, harness.panel)
        rule.onNodeWithTag("player-popup-close").assertIsFocused()

        pressBack()
        assertEquals(TrackPanel.NONE, harness.panel)
        assertFalse(harness.left)
        rule.onNodeWithTag("player-control-subtitles").assertIsFocused()
    }

    @Test
    fun popupFocusAndControlsWorkInRtl() {
        val harness = Harness().apply { layoutDirection = LayoutDirection.Rtl }
        render(harness)

        rule.onNodeWithTag("player-control-quality").performClick()
        settle()
        rule.onNodeWithTag("player-popup-option-1").assertIsFocused()
        rule.onNodeWithTag("player-popup-option-1").performKeyInput { pressKey(Key.Enter) }
        settle()

        assertEquals("q-720", harness.selectedQualityId)
        assertFalse(harness.qualityPanel)
        assertEquals(0, harness.toggleCount)
        rule.onNodeWithTag("player-control-quality").assertIsFocused()
    }

    @Test
    fun popupFocusAndControlsWorkInLtr() {
        val harness = Harness().apply { layoutDirection = LayoutDirection.Ltr }
        render(harness, tracks = audioTracks())

        rule.onNodeWithTag("player-control-audio").performClick()
        settle()
        rule.onNodeWithTag("player-popup-option-0").assertIsFocused()
        rule.onNodeWithTag("player-popup-option-0").performKeyInput { pressKey(Key.Enter) }
        settle()

        assertEquals("audio", harness.selectedTrackGroup)
        assertEquals(0, harness.selectedTrackIndex)
        assertEquals(TrackPanel.NONE, harness.panel)
        assertEquals(0, harness.toggleCount)
        rule.onNodeWithTag("player-control-audio").assertIsFocused()
    }

    @Test
    fun playerControlConstantsStayCompact() {
        assertEquals(44f, PlayerControlButtonSize.value, 0.01f)
        assertEquals(PlayerControls.AUTO_HIDE_PLAYING_MS, 6_000L)
    }
}
