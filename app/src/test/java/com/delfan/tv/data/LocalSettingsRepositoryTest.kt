package com.delfan.tv.data

import android.content.Context
import com.delfan.tv.domain.model.WatchProgress
import com.delfan.tv.domain.repository.FontSize
import com.delfan.tv.player.PlaybackProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Real SharedPreferences repository used by the app, including a simulated app restart. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LocalSettingsRepositoryTest {

    private val context: Context = RuntimeEnvironment.getApplication()
    private val minute = 60_000L

    @Before
    fun clearPrefs() {
        context.getSharedPreferences("delfan_tv_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun movieProgressSurvivesRepositoryRestart() {
        val first = LocalSettingsRepository(context)
        first.saveProgress(
            WatchProgress(
                mediaId = "m1",
                episodeId = null,
                positionMs = 45 * minute,
                durationMs = 120 * minute,
                title = "Movie",
            )
        )

        val restarted = LocalSettingsRepository(context)
        val saved = restarted.watchProgress.value.single()
        assertEquals("m1", saved.mediaId)
        assertEquals(45 * minute, saved.positionMs)
        assertEquals(120 * minute, saved.durationMs)
        assertEquals(45 * minute, PlaybackProgress.resumePosition(restarted.watchProgress.value, "m1", null))
    }

    @Test
    fun episodeProgressIsIsolatedPerEpisodeAcrossRestart() {
        val first = LocalSettingsRepository(context)
        first.saveProgress(WatchProgress("s1", "s1-s1-e1", 12 * minute, 40 * minute, "Series"))
        first.saveProgress(WatchProgress("s1", "s1-s1-e2", 5 * minute, 40 * minute, "Series"))

        val restarted = LocalSettingsRepository(context)
        val list = restarted.watchProgress.value
        assertEquals(12 * minute, PlaybackProgress.resumePosition(list, "s1", "s1-s1-e1"))
        assertEquals(5 * minute, PlaybackProgress.resumePosition(list, "s1", "s1-s1-e2"))
        assertEquals(0L, PlaybackProgress.resumePosition(list, "s1", "s1-s1-e3"))
        assertEquals(0L, PlaybackProgress.resumePosition(list, "s1", null))
    }

    @Test
    fun completedAndInvalidPositionsAreNotResumed() {
        val repo = LocalSettingsRepository(context)
        repo.saveProgress(WatchProgress("m1", null, 120 * minute, 120 * minute, "Movie"))
        repo.saveProgress(WatchProgress("m2", null, 119 * minute, 120 * minute, "Movie"))
        repo.saveProgress(WatchProgress("m3", null, -500L, 120 * minute, "Movie"))
        repo.saveProgress(WatchProgress("m4", null, 10 * minute, 0L, "Movie"))
        repo.saveProgress(WatchProgress("m5", null, 200 * minute, 120 * minute, "Movie"))
        assertTrue(repo.watchProgress.value.isEmpty())

        val restarted = LocalSettingsRepository(context)
        assertTrue(restarted.watchProgress.value.isEmpty())
    }

    @Test
    fun legacyCompletedProgressInPrefsIsDroppedOnLoad() {
        val raw = """[
            {"mediaId":"old-complete","episodeId":null,"positionMs":7190000,"durationMs":7200000,"title":"Old","subtitle":null,"updatedAt":1},
            {"mediaId":"old-active","episodeId":null,"positionMs":2700000,"durationMs":7200000,"title":"Active","subtitle":null,"updatedAt":2}
        ]""".trimIndent()
        context.getSharedPreferences("delfan_tv_prefs", Context.MODE_PRIVATE)
            .edit().putString("watch_progress", raw).commit()

        val repo = LocalSettingsRepository(context)
        val ids = repo.watchProgress.value.map { it.mediaId }
        assertEquals(listOf("old-active"), ids)
    }

    @Test
    fun defaultFontSizeIsMediumAndSelectionPersistsAcrossRestart() {
        val fresh = LocalSettingsRepository(context)
        assertEquals(FontSize.MEDIUM, fresh.fontSize.value)

        fresh.setFontSize(FontSize.SMALL)
        assertEquals(FontSize.SMALL, LocalSettingsRepository(context).fontSize.value)

        fresh.setFontSize(FontSize.LARGE)
        assertEquals(FontSize.LARGE, LocalSettingsRepository(context).fontSize.value)

        fresh.setFontSize(FontSize.MEDIUM)
        assertEquals(FontSize.MEDIUM, LocalSettingsRepository(context).fontSize.value)
    }

    @Test
    fun invalidOrMissingStoredFontSizeFallsBackToMedium() {
        context.getSharedPreferences("delfan_tv_prefs", Context.MODE_PRIVATE)
            .edit().putString("font_size", "HUGE").commit()
        assertEquals(FontSize.MEDIUM, LocalSettingsRepository(context).fontSize.value)

        context.getSharedPreferences("delfan_tv_prefs", Context.MODE_PRIVATE)
            .edit().remove("font_size").commit()
        assertEquals(FontSize.MEDIUM, LocalSettingsRepository(context).fontSize.value)
    }

    @Test
    fun newPositionReplacesOlderPositionForSameIdentityOnly() {
        val repo = LocalSettingsRepository(context)
        repo.saveProgress(WatchProgress("m1", null, 10 * minute, 120 * minute, "Movie", updatedAt = 1))
        repo.saveProgress(WatchProgress("m1", null, 25 * minute, 120 * minute, "Movie", updatedAt = 2))
        repo.saveProgress(WatchProgress("s1", "s1-s1-e1", 8 * minute, 40 * minute, "Series", updatedAt = 3))

        val list = repo.watchProgress.value
        assertEquals(2, list.size)
        assertEquals(25 * minute, PlaybackProgress.resumePosition(list, "m1", null))
        assertEquals(8 * minute, PlaybackProgress.resumePosition(list, "s1", "s1-s1-e1"))
    }
}
