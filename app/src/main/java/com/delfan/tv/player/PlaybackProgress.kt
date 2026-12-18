package com.delfan.tv.player

import com.delfan.tv.domain.model.WatchProgress

/**
 * Single source of truth for saved playback positions.
 *
 * - A position is resumable only when the duration is known, playback moved
 *   past the tiny start threshold, and the title is not near its end.
 * - Completed titles are never treated as resumable, so the Details button
 *   returns to Play instead of Resume.
 * - Positions are always clamped to [0, duration].
 */
object PlaybackProgress {
    const val COMPLETED_FRACTION: Float = 0.98f
    const val MIN_RESUME_MS: Long = 1_500L

    fun clampPosition(positionMs: Long, durationMs: Long): Long =
        PlayerControls.clampPosition(positionMs, durationMs)

    fun isCompleted(positionMs: Long, durationMs: Long): Boolean {
        if (durationMs <= 0L) return false
        val pos = positionMs.coerceAtLeast(0L)
        if (pos >= durationMs) return true
        return pos.toFloat() / durationMs.toFloat() >= COMPLETED_FRACTION
    }

    fun isResumable(positionMs: Long, durationMs: Long): Boolean {
        if (durationMs <= 0L) return false
        val pos = positionMs.coerceAtLeast(0L)
        if (pos < MIN_RESUME_MS) return false
        return !isCompleted(pos, durationMs)
    }

    fun isResumable(progress: WatchProgress): Boolean =
        isResumable(progress.positionMs, progress.durationMs)

    fun normalize(progress: WatchProgress): WatchProgress =
        progress.copy(
            positionMs = clampPosition(progress.positionMs, progress.durationMs),
            durationMs = progress.durationMs.coerceAtLeast(0L),
        )

    /** Returns the latest valid position for one exact movie or episode identity. */
    fun resumePosition(
        list: List<WatchProgress>,
        mediaId: String,
        episodeId: String?,
    ): Long {
        val entry = list
            .filter { it.mediaId == mediaId && it.episodeId == episodeId && isResumable(it) }
            .maxByOrNull { it.updatedAt }
            ?: return 0L
        return clampPosition(entry.positionMs, entry.durationMs)
    }

    /**
     * Latest resumable entry for a title. Movies only match movie-level
     * entries (episodeId == null); series only match episode entries, so one
     * episode's progress is never attributed to another episode or the series.
     */
    fun latestResumable(
        list: List<WatchProgress>,
        mediaId: String,
        isSeries: Boolean,
    ): WatchProgress? = list
        .filter { it.mediaId == mediaId && (if (isSeries) it.episodeId != null else it.episodeId == null) }
        .filter { isResumable(it) }
        .maxByOrNull { it.updatedAt }
}
