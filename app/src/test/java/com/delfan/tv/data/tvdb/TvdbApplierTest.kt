package com.delfan.tv.data.tvdb

import com.delfan.tv.common.ArtworkSelection
import com.delfan.tv.domain.model.Episode
import com.delfan.tv.domain.model.MediaItem
import com.delfan.tv.domain.model.MediaType
import com.delfan.tv.domain.model.Season
import com.delfan.tv.domain.repository.UiLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TvdbApplierTest {

    private fun episode() = Episode(
        id = "100-s1-e1",
        number = 1,
        title = "قسمت ۱",
        description = "",
        durationMinutes = 0,
        streams = emptyList(),
        thumbnailUrl = null,
    )

    private fun delfanItem() = MediaItem(
        id = "100",
        title = "عنوان فارسی",
        type = MediaType.SERIES,
        year = 2026,
        posterUrl = "http://delfan.example/poster.jpg",
        artworkUrl = "http://delfan.example/art.jpg",
        delfanPosterUrl = "http://delfan.example/poster.jpg",
        delfanArtworkUrl = "http://delfan.example/art.jpg",
        seasons = listOf(Season(number = 1, title = "فصل ۱", episodes = listOf(episode()))),
        isSample = false,
    )

    private fun meta(
        poster: String? = "https://tvdb.example/poster.jpg",
        backdrop: String? = "https://tvdb.example/bg.jpg",
        logo: String? = "https://tvdb.example/logo.png",
    ) = TvdbMediaMetadata(
        tvdbId = "555",
        type = "series",
        name = "Original Title",
        year = 2026,
        overview = "TVDB overview",
        logoUrl = logo,
        backdropUrl = backdrop,
        posterUrl = poster,
        genres = listOf("Drama"),
        countries = listOf("آمریکا"),
        actors = listOf("Actor One"),
        contentRating = "TV-MA",
        runtimeMinutes = 48,
        seasonCount = 2,
        trailerUrl = null,
        episodes = listOf(
            TvdbEpisodeInfo(
                seasonNumber = 1,
                number = 1,
                name = "Pilot",
                overview = "First episode",
                imageUrl = "https://tvdb.example/ep1.jpg",
                runtimeMinutes = 50,
            )
        ),
        seasonPosters = mapOf(1 to "https://tvdb.example/season1.jpg"),
    )

    @Test
    fun tvdbPosterBackdropLogoReplaceDelfanButDelfanFallbacksStayIndependent() {
        val result = TvdbApplier.apply(delfanItem(), meta())

        assertEquals("http://delfan.example/poster.jpg", result.posterUrl)
        assertEquals("http://delfan.example/poster.jpg", result.delfanPosterUrl)
        assertEquals("https://tvdb.example/bg.jpg", result.backdropUrl)
        assertEquals("https://tvdb.example/logo.png", result.logoUrl)
        // TVDB backdrop must never be stored as Delfan artwork.
        assertEquals("http://delfan.example/art.jpg", result.artworkUrl)
        assertEquals("http://delfan.example/art.jpg", result.delfanArtworkUrl)
        assertEquals("555", result.tvdbId)
        assertEquals("TVDB overview", result.tvdbOverview)
        assertEquals("TV-MA", result.contentRating)
        assertEquals("TV-MA", result.tvdbContentRating)
        assertEquals(48, result.tvdbRuntimeMinutes)
        assertEquals(2, result.tvdbSeasonCount)

        val season = result.seasons.single()
        assertEquals("https://tvdb.example/season1.jpg", season.posterUrl)
        val ep = season.episodes.single()
        assertEquals("Pilot", ep.title)
        assertEquals("First episode", ep.description)
        assertEquals("https://tvdb.example/ep1.jpg", ep.thumbnailUrl)
        assertEquals(50, ep.durationMinutes)
        // Playback id and streams stay Delfan's.
        assertEquals("100-s1-e1", ep.id)
        assertEquals(emptyList<Any>(), ep.streams)
    }

    @Test
    fun englishUiNeverKeepsPersianEpisodeDescription() {
        val persianEpisode = delfanItem().let { item ->
            item.copy(
                seasons = item.seasons.map { season ->
                    season.copy(
                        episodes = season.episodes.map { it.copy(description = "توضیح فارسی قسمت") }
                    )
                }
            )
        }
        val metaWithoutEpisodeOverview = meta().copy(
            episodes = listOf(
                TvdbEpisodeInfo(
                    seasonNumber = 1,
                    number = 1,
                    name = "Pilot",
                    overview = "",
                    imageUrl = null,
                    runtimeMinutes = null,
                )
            )
        )
        val english = TvdbApplier.apply(persianEpisode, metaWithoutEpisodeOverview, UiLanguage.ENGLISH)
        assertEquals("", english.seasons.single().episodes.single().description)

        val persian = TvdbApplier.apply(persianEpisode, metaWithoutEpisodeOverview, UiLanguage.PERSIAN)
        assertEquals("توضیح فارسی قسمت", persian.seasons.single().episodes.single().description)
    }

    @Test
    fun missingTvdbArtworkKeepsDelfanPosterAndShowsTextInsteadOfWrongLogo() {
        val result = TvdbApplier.apply(
            delfanItem(),
            meta(poster = null, backdrop = null, logo = null),
        )
        assertEquals("http://delfan.example/poster.jpg", result.posterUrl)
        assertEquals("http://delfan.example/art.jpg", result.artworkUrl)
        assertNull(result.backdropUrl)
        assertNull(result.logoUrl)
        assertEquals("555", result.tvdbId)
    }

    @Test
    fun explicitRuleMetaPosterIsNeverUsedWhenDelfanPosterExists() {
        // Even when TVDB returns a posterUrl, the main poster output stays Delfan.
        val tvdbMetaWithPoster = meta(poster = "https://tvdb.example/should-never-be-main-poster.jpg")
        val result = TvdbApplier.apply(delfanItem(), tvdbMetaWithPoster)

        assertEquals("http://delfan.example/poster.jpg", result.posterUrl)
        assertEquals("http://delfan.example/poster.jpg", result.delfanPosterUrl)
        assertEquals(listOf("http://delfan.example/poster.jpg"), ArtworkSelection.poster(result))
        assertEquals("https://tvdb.example/should-never-be-main-poster.jpg", tvdbMetaWithPoster.posterUrl)
    }

    @Test
    fun missingDelfanPosterShowsPlaceholderAndNeverFallsBackToTvdbPoster() {
        val noDelfanPoster = delfanItem().copy(
            posterUrl = null,
            delfanPosterUrl = null,
            artworkUrl = null,
            delfanArtworkUrl = null,
        )
        val result = TvdbApplier.apply(noDelfanPoster, meta(poster = "https://tvdb.example/poster.jpg"))

        assertEquals(null, result.posterUrl)
        assertEquals(null, result.delfanPosterUrl)
        assertEquals(emptyList<String>(), ArtworkSelection.poster(result))
        assertEquals("https://tvdb.example/bg.jpg", result.backdropUrl)
        assertEquals("https://tvdb.example/logo.png", result.logoUrl)
    }

    @Test
    fun delfanDetailArtworkReplacesDeadListHostAndKeepsPosterSourceDelfan() {
        val listItem = delfanItem().copy(
            posterUrl = "http://vd1.dead.example/thumb.jpg",
            delfanPosterUrl = "http://vd1.dead.example/thumb.jpg",
            artworkUrl = "http://vd1.dead.example/thumb.jpg",
            delfanArtworkUrl = "http://vd1.dead.example/thumb.jpg",
        )
        val hydrated = TvdbApplier.applyDelfanArtwork(
            item = listItem,
            delfanPosterUrl = "http://rubifa.example/poster.jpg",
            delfanArtworkUrl = "http://rubifa.example/poster.jpg",
        )

        assertEquals("http://rubifa.example/poster.jpg", hydrated.posterUrl)
        assertEquals("http://rubifa.example/poster.jpg", hydrated.delfanPosterUrl)
        assertEquals("http://rubifa.example/poster.jpg", hydrated.artworkUrl)
        assertEquals("http://rubifa.example/poster.jpg", hydrated.delfanArtworkUrl)
        assertNull(hydrated.backdropUrl)
        assertNull(hydrated.logoUrl)

        // TVDB enrichment must not overwrite the Delfan poster with a TVDB poster.
        val enriched = TvdbApplier.apply(hydrated, meta())
        assertEquals("http://rubifa.example/poster.jpg", enriched.posterUrl)
        assertEquals("http://rubifa.example/poster.jpg", enriched.delfanPosterUrl)
        assertEquals("https://tvdb.example/bg.jpg", enriched.backdropUrl)
        assertEquals("https://tvdb.example/logo.png", enriched.logoUrl)
    }
}
