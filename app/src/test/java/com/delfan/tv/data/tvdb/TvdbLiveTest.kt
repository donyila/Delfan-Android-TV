package com.delfan.tv.data.tvdb

import com.delfan.tv.domain.model.MediaType
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Opt-in live TVDB check. It runs only when TVDB_LIVE_TEST=1 and TVDB_API_KEY
 * are set in the environment, so normal CI builds stay offline and secret-free.
 */
class TvdbLiveTest {

    @Test
    fun logsInAndFetchesArtworkAndEpisodes() = runBlocking {
        val key = System.getenv("TVDB_API_KEY").orEmpty()
        assumeTrue(System.getenv("TVDB_LIVE_TEST") == "1" && key.isNotBlank())
        val client = TvdbClient(
            http = OkHttpClient(),
            apiKey = key,
            pin = System.getenv("TVDB_PIN").orEmpty(),
        )
        assertTrue(client.enabled)

        val series = client.search("Breaking Bad", MediaType.SERIES)
        assertTrue(series.any { it.id == "81189" })

        val metadata = client.extended(MediaType.SERIES, "81189")
        assertNotNull(metadata)
        assertTrue(!metadata!!.logoUrl.isNullOrBlank())
        assertTrue(!metadata.backdropUrl.isNullOrBlank())
        assertTrue(!metadata.posterUrl.isNullOrBlank())
        assertTrue(metadata.genres.isNotEmpty())

        val episodes = client.episodes("81189")
        assertTrue(episodes.any { it.seasonNumber == 1 && it.number == 1 })

        val movie = client.extended(MediaType.MOVIE, "113")
        assertNotNull(movie)
        assertTrue(!movie!!.backdropUrl.isNullOrBlank())
        assertTrue(!movie.posterUrl.isNullOrBlank())
    }
}
