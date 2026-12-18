package com.delfan.tv.data.tvdb

import com.delfan.tv.domain.model.MediaItem
import com.delfan.tv.domain.model.MediaType
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * The Delfan list endpoint only carries the old thumbnail host. The detail
 * endpoint returns the real Delfan poster. Enrichment must hydrate that poster
 * even when TVDB has no match, so every poster card uses the Delfan source.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TvdbRepositoryArtworkTest {

    @Test
    fun listItemGetsWorkingDelfanDetailPosterEvenWithoutTvdbMatch() = runBlocking {
        val app = RuntimeEnvironment.getApplication()
        val listItem = MediaItem(
            id = "36978",
            title = "انتقام جویان روز قیامت",
            type = MediaType.MOVIE,
            year = 2026,
            posterUrl = "http://vd1.findmylinkes.ir/pic-list/lists/36001-37000/36978.jpg",
            delfanPosterUrl = "http://vd1.findmylinkes.ir/pic-list/lists/36001-37000/36978.jpg",
            artworkUrl = "http://vd1.findmylinkes.ir/pic-list/lists/36001-37000/36978.jpg",
            delfanArtworkUrl = "http://vd1.findmylinkes.ir/pic-list/lists/36001-37000/36978.jpg",
            isSample = false,
        )
        val detail = listItem.copy(
            posterUrl = "http://rubifa.ir/app-pic/movies/2026/12/poster.jpg",
            delfanPosterUrl = "http://rubifa.ir/app-pic/movies/2026/12/poster.jpg",
            detailLoaded = true,
        )
        var detailCalls = 0
        val repository = TvdbRepository(
            context = app,
            http = OkHttpClient(),
            apiKey = "",
            pin = "",
            detailProvider = {
                detailCalls++
                if (it == listItem.id) detail else null
            },
        )

        val enriched = repository.enrich(listItem)

        assertEquals("http://rubifa.ir/app-pic/movies/2026/12/poster.jpg", enriched.posterUrl)
        assertEquals("http://rubifa.ir/app-pic/movies/2026/12/poster.jpg", enriched.delfanPosterUrl)
        assertNull(enriched.backdropUrl)
        assertNull(enriched.logoUrl)
        assertEquals(1, detailCalls)

        // A cached result must keep the hydrated Delfan poster without another request.
        val cached = repository.enrich(listItem)
        assertEquals(enriched.posterUrl, cached.posterUrl)
        assertEquals(1, detailCalls)
    }

    @Test
    fun detailItemKeepsItsWorkingPosterAfterCaching() = runBlocking {
        val app = RuntimeEnvironment.getApplication()
        val detail = MediaItem(
            id = "36989",
            title = "تل ماسه قسمت سوم",
            originalTitle = "Dune: Part Three",
            type = MediaType.MOVIE,
            year = 2026,
            posterUrl = "http://rubifa.ir/app-pic/movies/2026/12/poster.jpg",
            delfanPosterUrl = "http://rubifa.ir/app-pic/movies/2026/12/poster.jpg",
            artworkUrl = "http://vd1.findmylinkes.ir/pic-list/lists/36001-37000/36989.jpg",
            delfanArtworkUrl = "http://vd1.findmylinkes.ir/pic-list/lists/36001-37000/36989.jpg",
            detailLoaded = true,
            isSample = false,
        )
        val repository = TvdbRepository(
            context = app,
            http = OkHttpClient(),
            apiKey = "",
            pin = "",
            detailProvider = { detail },
        )

        val enriched = repository.enrich(detail)
        assertEquals("http://rubifa.ir/app-pic/movies/2026/12/poster.jpg", enriched.posterUrl)
        assertTrue(enriched.delfanPosterUrl == enriched.posterUrl)
    }
}
