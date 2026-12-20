package com.delfan.tv.player

/**
 * Pure helper for Android TV player control behaviour.
 *
 * Keeping the decision logic here (instead of inside Compose) makes it
 * unit-testable and keeps a single source of truth for seek clamping,
 * Back behaviour and the auto-hide rule.
 */
object PlayerControls {

    const val SEEK_STEP_MS: Long = 10_000L
    const val AUTO_HIDE_PLAYING_MS: Long = 6_000L

    /** Clamp a playback position to the valid range [0, duration]. */
    fun clampPosition(positionMs: Long, durationMs: Long): Long {
        val upper = if (durationMs > 0L) durationMs else Long.MAX_VALUE
        return positionMs.coerceIn(0L, upper)
    }

    /** Compute the seek target for a relative seek, clamped to the media. */
    fun seekTarget(currentPositionMs: Long, deltaMs: Long, durationMs: Long): Long =
        clampPosition(currentPositionMs + deltaMs, durationMs)

    /**
     * Controls should only auto-hide while actually playing and while no
     * track/quality overlay is open. While paused they stay visible.
     */
    fun shouldAutoHide(controlsVisible: Boolean, panelOpen: Boolean, isPlaying: Boolean): Boolean =
        controlsVisible && !panelOpen && isPlaying

    enum class Key {
        LEFT, RIGHT, CENTER, ENTER, UP, DOWN,
        MEDIA_PLAY_PAUSE, MEDIA_REWIND, MEDIA_FAST_FORWARD, OTHER,
    }

    sealed class Action {
        data class TogglePlay(val showControls: Boolean) : Action()
        data class Seek(val deltaMs: Long, val showControls: Boolean) : Action()
        object ShowControls : Action()
        object PassThrough : Action()
    }

    enum class BackAction {
        CLOSE_POPUP,
        EXIT_PLAYER,
        REVEAL_CONTROLS,
    }

    /**
     * Exact player Back order: an open settings popup closes first. Otherwise
     * visible controls exit immediately, and hidden controls only reveal.
     */
    fun handleBack(controlsVisible: Boolean, popupOpen: Boolean): BackAction = when {
        popupOpen -> BackAction.CLOSE_POPUP
        controlsVisible -> BackAction.EXIT_PLAYER
        else -> BackAction.REVEAL_CONTROLS
    }

    /**
     * Decide what a remote key press should do given the current visibility
     * of the controls. While a modal popup is open all keys pass through so
     * OK selects the focused option and never toggles playback.
     */
    fun handleKey(key: Key, controlsVisible: Boolean, popupOpen: Boolean = false): Action {
        if (popupOpen) return Action.PassThrough
        return if (!controlsVisible) {
            when (key) {
                Key.LEFT -> Action.Seek(-SEEK_STEP_MS, false)
                Key.RIGHT -> Action.Seek(SEEK_STEP_MS, false)
                Key.CENTER, Key.ENTER -> Action.TogglePlay(true)
                Key.MEDIA_PLAY_PAUSE -> Action.TogglePlay(true)
                Key.MEDIA_REWIND -> Action.Seek(-SEEK_STEP_MS, true)
                Key.MEDIA_FAST_FORWARD -> Action.Seek(SEEK_STEP_MS, true)
                else -> Action.ShowControls
            }
        } else {
            when (key) {
                Key.MEDIA_PLAY_PAUSE -> Action.TogglePlay(true)
                Key.MEDIA_REWIND -> Action.Seek(-SEEK_STEP_MS, true)
                Key.MEDIA_FAST_FORWARD -> Action.Seek(SEEK_STEP_MS, true)
                else -> Action.PassThrough
            }
        }
    }
}
