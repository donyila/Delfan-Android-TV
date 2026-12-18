package com.delfan.tv.player

import com.delfan.tv.common.AppLocale
import com.delfan.tv.common.formatPlaybackProgress
import com.delfan.tv.domain.model.WatchProgress
import com.delfan.tv.domain.repository.UiLanguage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PlaybackProgressTest {

    private val minute = 60_000L

    @Before
    fun englishDigits() {
        AppLocale.current = UiLanguage.ENGLISH
    }

    @After
    fun restoreLocale() {
        AppLocale.current = UiLanguage.PERSIAN
    }

    @Test
    fun halfWatchedMovieIsResumableWithExpectedFraction() {
        val progress = WatchProgress(
            mediaId = "m1",
            episodeId = null,
            positionMs = 45 * minute,
            durationMs = 120 * minute,
            title = "Movie",
        )
        assertTrue(PlaybackProgress.isResumable(progress))
        assertEquals(0.375f, progress.fraction, 0.001f)
        assertEquals("0:45:00 / 2:00:00", formatPlaybackProgress(progress.positionMs, progress.durationMs))
    }

    @Test
    fun shortVideoUsesMinutesAndSeconds() {
        assertEquals("1:30 / 5:00", formatPlaybackProgress(90_000L, 300_000L))
    }

    @Test
    fun unwatchedAndTooShortPositionsAreNotResumable() {
        assertFalse(PlaybackProgress.isResumable(0L, 120 * minute))
        assertFalse(PlaybackProgress.isResumable(500L, 120 * minute))
        assertFalse(PlaybackProgress.isResumable(10 * minute, 0L))
        assertFalse(PlaybackProgress.isResumable(-5_000L, 120 * minute))
    }

    @Test
    fun completedMovieIsNotResumable() {
        assertTrue(PlaybackProgress.isCompleted(120 * minute, 120 * minute))
        assertTrue(PlaybackProgress.isCompleted((120 * minute * 0.98).toLong(), 120 * minute))
        assertFalse(PlaybackProgress.isResumable((120 * minute * 0.99).toLong(), 120 * minute))
    }

    @Test
    fun positionsAreClampedToDuration() {
        val over = WatchProgress("m1", null, 200 * minute, 120 * minute, "Movie")
        val clean = PlaybackProgress.normalize(over)
        assertEquals(120 * minute, clean.positionMs)
        assertTrue(PlaybackProgress.isCompleted(clean.positionMs, clean.durationMs))
        assertEquals(0L, PlaybackProgress.clampPosition(-100L, 10 * minute))
    }

    @Test
    fun resumePositionMatchesExactMovieOrEpisodeOnly() {
        val list = listOf(
            WatchProgress("movie-1", null, 20 * minute, 120 * minute, "Movie", updatedAt = 1),
            WatchProgress("series-1", "series-1-s1-e1", 10 * minute, 40 * minute, "Series", updatedAt = 2),
            WatchProgress("series-1", "series-1-s1-e2", 15 * minute, 40 * minute, "Series", updatedAt = 3),
            WatchProgress("series-1", "series-1-s1-e1", 30 * minute, 40 * minute, "Series", updatedAt = 4),
        )
        assertEquals(20 * minute, PlaybackProgress.resumePosition(list, "movie-1", null))
        assertEquals(0L, PlaybackProgress.resumePosition(list, "series-1", null))
        assertEquals(30 * minute, PlaybackProgress.resumePosition(list, "series-1", "series-1-s1-e1"))
        assertEquals(15 * minute, PlaybackProgress.resumePosition(list, "series-1", "series-1-s1-e2"))
        assertEquals(0L, PlaybackProgress.resumePosition(list, "series-1", "series-1-s1-e3"))
    }

    @Test
    fun latestResumableSeparatesMoviesFromEpisodes() {
        val list = listOf(
            WatchProgress("s1", "s1-s1-e1", 12 * minute, 40 * minute, "Series", updatedAt = 1),
            WatchProgress("s1", "s1-s1-e2", 8 * minute, 40 * minute, "Series", updatedAt = 5),
        )
        assertEquals("s1-s1-e2", PlaybackProgress.latestResumable(list, "s1", isSeries = true)?.episodeId)
        assertNull(PlaybackProgress.latestResumable(list, "s1", isSeries = false))
        assertEquals("s1-s1-e2", PlaybackProgress.latestResumable(list, "s1", true)?.episodeId)
    }

    @Test
    fun completedEntryIsIgnoredAndOlderActiveEpisodeIsUsed() {
        val list = listOf(
            WatchProgress("s1", "s1-s1-e1", 10 * minute, 40 * minute, "Series", updatedAt = 1),
            WatchProgress("s1", "s1-s1-e2", (39.5 * minute).toLong(), 40 * minute, "Series", updatedAt = 2),
        )
        val latest = PlaybackProgress.latestResumable(list, "s1", isSeries = true)
        assertEquals("s1-s1-e1", latest?.episodeId)
    }
}
