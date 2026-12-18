package com.delfan.tv.data.tvdb

import com.delfan.tv.common.ArtworkSelection
import com.delfan.tv.domain.model.Episode
import com.delfan.tv.domain.model.MediaItem
import com.delfan.tv.domain.model.MediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtworkSelectionTest {

    private val enriched = MediaItem(
        id = "1",
        title = "Test",
        type = MediaType.MOVIE,
        year = 2026,
        posterUrl = "http://delfan/poster.jpg",
        delfanPosterUrl = "http://delfan/poster.jpg",
        artworkUrl = "http://delfan/art.jpg",
        delfanArtworkUrl = "http://delfan/art.jpg",
        backdropUrl = "https://tvdb/bg.jpg",
        logoUrl = "https://tvdb/logo.png",
        isSample = false,
    )

    @Test
    fun posterPriorityIsDelfanPosterOnly() {
        assertEquals(
            listOf(
                "http://delfan/poster.jpg",
            ),
            ArtworkSelection.poster(enriched),
        )
    }

    @Test
    fun backdropPriorityIsTvdbBackdropThenDelfanPosterThenDelfanArtwork() {
        assertEquals(
            listOf(
                "https://tvdb/bg.jpg",
                "http://delfan/poster.jpg",
                "http://delfan/art.jpg",
            ),
            ArtworkSelection.backdrop(enriched),
        )
    }

    @Test
    fun episodeThumbnailComesBeforeBackdropFallback() {
        val episode = Episode(
            id = "1-s1-e1",
            number = 1,
            title = "Pilot",
            description = "",
            durationMinutes = 0,
            thumbnailUrl = "https://tvdb/ep1.jpg",
        )
        assertEquals("https://tvdb/ep1.jpg", ArtworkSelection.episode(enriched, episode).first())
        assertEquals("https://tvdb/bg.jpg", ArtworkSelection.episode(enriched, null).first())
        assertEquals(
            listOf("https://tvdb/bg.jpg", "http://delfan/poster.jpg", "http://delfan/art.jpg"),
            ArtworkSelection.episode(enriched, null),
        )
    }

    @Test
    fun invalidAndDuplicateUrlsAreDropped() {
        val item = MediaItem(
            id = "2",
            title = "Fallback",
            type = MediaType.MOVIE,
            year = 2026,
            posterUrl = "not-a-url",
            delfanPosterUrl = "http://delfan/p.jpg",
            artworkUrl = "http://delfan/p.jpg",
            isSample = false,
        )
        assertEquals(listOf("http://delfan/p.jpg"), ArtworkSelection.poster(item))
        assertTrue(ArtworkSelection.poster(null).isEmpty())
    }
}
