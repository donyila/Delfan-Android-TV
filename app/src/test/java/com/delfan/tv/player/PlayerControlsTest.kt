package com.delfan.tv.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerControlsTest {

    @Test
    fun seekTargetClampsToLowerBound() {
        assertEquals(0L, PlayerControls.seekTarget(5_000L, -10_000L, 60_000L))
    }

    @Test
    fun seekTargetClampsToUpperBound() {
        assertEquals(60_000L, PlayerControls.seekTarget(55_000L, 10_000L, 60_000L))
    }

    @Test
    fun seekTargetNormal() {
        assertEquals(20_000L, PlayerControls.seekTarget(10_000L, 10_000L, 60_000L))
    }

    @Test
    fun seekTargetUnknownDurationDoesNotClampToZero() {
        assertEquals(5_000L, PlayerControls.seekTarget(0L, 5_000L, 0L))
    }

    @Test
    fun shouldAutoHideOnlyWhenPlayingAndVisible() {
        assertTrue(PlayerControls.shouldAutoHide(true, false, true))
        assertFalse(PlayerControls.shouldAutoHide(true, true, true))
        assertFalse(PlayerControls.shouldAutoHide(true, false, false))
        assertFalse(PlayerControls.shouldAutoHide(false, false, true))
    }

    @Test
    fun hiddenLeftSeeksBackAndKeepsHidden() {
        val action = PlayerControls.handleKey(PlayerControls.Key.LEFT, false)
        assertTrue(action is PlayerControls.Action.Seek)
        val seek = action as PlayerControls.Action.Seek
        assertEquals(-10_000L, seek.deltaMs)
        assertFalse(seek.showControls)
    }

    @Test
    fun hiddenRightSeeksForwardAndKeepsHidden() {
        val action = PlayerControls.handleKey(PlayerControls.Key.RIGHT, false)
        val seek = action as PlayerControls.Action.Seek
        assertEquals(10_000L, seek.deltaMs)
        assertFalse(seek.showControls)
    }

    @Test
    fun hiddenCenterShowsAndToggles() {
        val action = PlayerControls.handleKey(PlayerControls.Key.CENTER, false)
        assertTrue(action is PlayerControls.Action.TogglePlay)
        assertTrue((action as PlayerControls.Action.TogglePlay).showControls)
    }

    @Test
    fun hiddenEnterShowsAndToggles() {
        val action = PlayerControls.handleKey(PlayerControls.Key.ENTER, false)
        assertTrue(action is PlayerControls.Action.TogglePlay)
        assertTrue((action as PlayerControls.Action.TogglePlay).showControls)
    }

    @Test
    fun hiddenOtherShowsControls() {
        val action = PlayerControls.handleKey(PlayerControls.Key.UP, false)
        assertEquals(PlayerControls.Action.ShowControls, action)
    }

    @Test
    fun visibleMediaPlayPauseToggles() {
        val action = PlayerControls.handleKey(PlayerControls.Key.MEDIA_PLAY_PAUSE, true)
        assertTrue(action is PlayerControls.Action.TogglePlay)
    }

    @Test
    fun visibleOkPassesThroughToFocusedControl() {
        assertEquals(PlayerControls.Action.PassThrough, PlayerControls.handleKey(PlayerControls.Key.CENTER, true))
        assertEquals(PlayerControls.Action.PassThrough, PlayerControls.handleKey(PlayerControls.Key.ENTER, true))
    }

    @Test
    fun popupConsumesOkByPassingThroughOnlyToFocusedOption() {
        assertEquals(
            PlayerControls.Action.PassThrough,
            PlayerControls.handleKey(PlayerControls.Key.CENTER, true, popupOpen = true),
        )
        assertEquals(
            PlayerControls.Action.PassThrough,
            PlayerControls.handleKey(PlayerControls.Key.ENTER, true, popupOpen = true),
        )
        assertEquals(
            PlayerControls.Action.PassThrough,
            PlayerControls.handleKey(PlayerControls.Key.MEDIA_PLAY_PAUSE, true, popupOpen = true),
        )
    }

    @Test
    fun backHiddenRevealsControls() {
        assertEquals(
            PlayerControls.BackAction.REVEAL_CONTROLS,
            PlayerControls.handleBack(controlsVisible = false, popupOpen = false),
        )
    }

    @Test
    fun backVisibleExitsImmediately() {
        assertEquals(
            PlayerControls.BackAction.EXIT_PLAYER,
            PlayerControls.handleBack(controlsVisible = true, popupOpen = false),
        )
    }

    @Test
    fun backWithPopupClosesOnlyThePopup() {
        assertEquals(
            PlayerControls.BackAction.CLOSE_POPUP,
            PlayerControls.handleBack(controlsVisible = true, popupOpen = true),
        )
        assertEquals(
            PlayerControls.BackAction.CLOSE_POPUP,
            PlayerControls.handleBack(controlsVisible = false, popupOpen = true),
        )
    }
}
