package com.delfan.tv.data.tvdb

import com.delfan.tv.domain.model.MediaType
import android.graphics.BitmapFactory
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.concurrent.TimeUnit

/**
 * Opt-in live TVDB check. It runs only when TVDB_LIVE_TEST=1 and TVDB_API_KEY
 * are set in the environment, so normal CI builds stay offline and secret-free.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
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

        assertTrue(
            "TVDB cast must include at least one real person image",
            metadata.castMembers.any { !it.imageUrl.isNullOrBlank() },
        )

        val episodes = client.episodes("81189")
        assertTrue(episodes.any { it.seasonNumber == 1 && it.number == 1 })

        val movie = client.extended(MediaType.MOVIE, "113")
        assertNotNull(movie)
        assertTrue(!movie!!.backdropUrl.isNullOrBlank())
        assertTrue(!movie.posterUrl.isNullOrBlank())
        assertTrue(movie.castMembers.any { !it.imageUrl.isNullOrBlank() })

        // Fetch and decode the real selected TVDB images, not just check HTTP 200.
        val http = OkHttpClient.Builder().connectTimeout(20, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build()
        val logoUrl = metadata.logoUrl
        val backdropUrl = metadata.backdropUrl
        val castUrl = metadata.castMembers.first { !it.imageUrl.isNullOrBlank() }.imageUrl
        for ((label, url) in listOf("logo" to logoUrl, "backdrop" to backdropUrl, "cast" to castUrl)) {
            assertTrue("$label URL missing", !url.isNullOrBlank())
            val request = Request.Builder().url(url!!).header("Accept", "image/*").get().build()
            http.newCall(request).execute().use { response ->
                assertTrue("$label HTTP ${response.code}", response.isSuccessful)
                val bytes = response.body?.bytes() ?: ByteArray(0)
                val image = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                assertNotNull("$label did not decode to a bitmap", image)
                assertTrue("$label decoded with invalid size", image.width > 0 && image.height > 0)
                image.recycle()
            }
        }
    }
}
