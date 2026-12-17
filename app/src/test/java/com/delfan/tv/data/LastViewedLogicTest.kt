package com.delfan.tv.data

import com.delfan.tv.common.LastViewedLogic
import com.delfan.tv.domain.model.LastViewedEntry
import com.delfan.tv.domain.model.MediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LastViewedLogicTest {

    @Test
    fun recordsNewEntryAtFront() {
        val result = LastViewedLogic.record(
            current = emptyList(),
            mediaId = "m1",
            title = "Title",
            type = MediaType.MOVIE,
            posterUrl = "poster",
            visitedAt = 10L,
        )
        assertEquals(1, result.size)
        assertEquals("m1", result.first().mediaId)
        assertEquals(10L, result.first().visitedAt)
    }

    @Test
    fun deduplicatesAndMovesExistingEntryToFront() {
        val current = listOf(
            LastViewedEntry("m2", "Two", MediaType.SERIES, "p2", visitedAt = 2L),
            LastViewedEntry("m1", "One", MediaType.MOVIE, "p1", visitedAt = 1L),
        )
        val result = LastViewedLogic.record(
            current = current,
            mediaId = "m1",
            title = null,
            type = null,
            posterUrl = null,
            visitedAt = 3L,
        )
        assertEquals(2, result.size)
        assertEquals("m1", result[0].mediaId)
        assertEquals("One", result[0].title)
        assertEquals(MediaType.MOVIE, result[0].type)
        assertEquals("p1", result[0].posterUrl)
        assertEquals(3L, result[0].visitedAt)
        assertEquals("m2", result[1].mediaId)
    }

    @Test
    fun fallsBackToMediaIdWhenTitleMissing() {
        val result = LastViewedLogic.record(
            current = emptyList(),
            mediaId = "m1",
            title = "   ",
            visitedAt = 1L,
        )
        assertEquals("m1", result.first().title)
        assertNull(result.first().type)
        assertNull(result.first().posterUrl)
    }

    @Test
    fun trimsToMaxEntries() {
        val current = (1..40).map { LastViewedEntry("m$it", "t$it", visitedAt = it.toLong()) }
        val result = LastViewedLogic.record(
            current = current,
            mediaId = "new",
            title = "New",
            visitedAt = 100L,
            maxEntries = 40,
        )
        assertEquals(40, result.size)
        assertEquals("new", result.first().mediaId)
    }
}
