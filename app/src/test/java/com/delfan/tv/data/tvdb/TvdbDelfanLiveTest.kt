package com.delfan.tv.data.tvdb

import com.delfan.tv.common.ArtworkSelection
import com.delfan.tv.domain.model.MediaItem
import com.delfan.tv.domain.model.MediaType
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

/**
 * Opt-in live check against real Delfan home items and TVDB v4.
 * Runs only when TVDB_LIVE_TEST=1 and TVDB_API_KEY are set.
 *
 * It exercises the real parser, scored matcher, applier, artwork priority and
 * HTTP retrieval of every selected artwork URL. Coil itself needs an Android
 * runtime, so visual loading is checked separately on a device.
 */
class TvdbDelfanLiveTest {

    private data class Sample(
        val id: String,
        val title: String,
        val originalTitle: String,
        val type: MediaType,
        val year: Int,
    )

    private val samples = listOf(
        Sample("36338", "کلی فیس", "Clayface", MediaType.MOVIE, 2026),
        Sample("5743", "انتقام جویان 4 : پایان بازی", "Avengers Endgame Encore", MediaType.MOVIE, 2019),
        Sample("35103", "ادیسه", "The Odyssey", MediaType.MOVIE, 2026),
        Sample("36183", "ویژن کوئست", "VisionQuest", MediaType.SERIES, 2026),
        Sample("35328", "مرد عنکبوتی", "Spider-Man: Brand New Day", MediaType.MOVIE, 2026),
        Sample("35665", "دونده", "Runner", MediaType.MOVIE, 2026),
        Sample("35905", "قلب هیولا", "Heart of the Beast", MediaType.MOVIE, 2026),
        Sample("35519", "شورش", "Mutiny", MediaType.MOVIE, 2026),
        Sample("36976", "ترک کره شمالی", "Leaving North Korea", MediaType.MOVIE, 2025),
        Sample("36970", "مارسوپیلامی", "Marsupilami", MediaType.MOVIE, 2025),
        Sample("36720", "روانی عصر ویکتوریا", "Victorian Psycho", MediaType.MOVIE, 2026),
        Sample("36700", "ببر کاغذی", "Paper Tiger", MediaType.MOVIE, 2026),
        Sample("36966", "من در نقش راکی", "I Play Rocky", MediaType.MOVIE, 2026),
        Sample("36965", "تنها جیب بر زنده در نیویورک", "The Only Living Pickpocket in New York", MediaType.MOVIE, 2026),
        Sample("36963", "هرشی", "Hershey", MediaType.MOVIE, 2026),
        Sample("36962", "میکی موس تنها در خانه", "Mickeys Home Alone", MediaType.MOVIE, 2026),
        Sample("36975", "لیائو جای", "Liao Zhai", MediaType.SERIES, 2026),
        Sample("36974", "دوران گوانگجو", "The Guangzhou Age", MediaType.SERIES, 2026),
        Sample("36973", "اسکلیف", "Sklif", MediaType.SERIES, 2025),
        Sample("36967", "اشرف تک", "Esref Tek", MediaType.SERIES, 2026),
    )

    @Test
    fun matchesRealDelfanSampleAndVerifiesArtworkUrls() = runBlocking {
        val key = System.getenv("TVDB_API_KEY").orEmpty()
        assumeTrue(System.getenv("TVDB_LIVE_TEST") == "1" && key.isNotBlank())
        val http = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
        val client = TvdbClient(
            http = http,
            apiKey = key,
            pin = System.getenv("TVDB_PIN").orEmpty(),
        )
        var matched = 0
        var logoCount = 0
        var backdropCount = 0
        var posterCount = 0
        var episodesWithImage = 0
        var verifiedImages = 0
        val failures = ArrayList<String>()

        for (sample in samples) {
            val results = client.search(sample.originalTitle, sample.type)
            val match = TvdbMatcher.findBest(
                itemTitle = sample.title,
                originalTitle = sample.originalTitle,
                year = sample.year,
                type = sample.type,
                results = results,
            )
            val meta = match?.let { client.extended(sample.type, it.result.id) }
            val applied = if (meta != null) {
                TvdbApplier.apply(
                    MediaItem(
                        id = sample.id,
                        title = sample.title,
                        originalTitle = sample.originalTitle,
                        type = sample.type,
                        year = sample.year,
                        posterUrl = "http://delfan.example/poster.jpg",
                        artworkUrl = "http://delfan.example/art.jpg",
                        delfanPosterUrl = "http://delfan.example/poster.jpg",
                        delfanArtworkUrl = "http://delfan.example/art.jpg",
                        isSample = false,
                    ),
                    meta,
                )
            } else null

            val tvdbId = meta?.tvdbId ?: "-"
            val logo = meta?.logoUrl != null
            val backdrop = meta?.backdropUrl != null
            val poster = meta?.posterUrl != null
            if (meta != null) {
                matched++
                if (logo) logoCount++
                if (backdrop) backdropCount++
                if (poster) posterCount++
                assertNotNull(applied)
                // Priority rules must put TVDB poster/backdrop first and keep Delfan fallbacks.
                if (poster) {
                    assertEquals("http://delfan.example/poster.jpg", ArtworkSelection.poster(applied).first())
                    assertEquals("http://delfan.example/poster.jpg", applied!!.delfanPosterUrl)
                }
                if (backdrop) {
                    assertEquals(meta.backdropUrl, ArtworkSelection.backdrop(applied).first())
                }
                assertEquals("http://delfan.example/art.jpg", applied!!.artworkUrl)

                val urls = listOfNotNull(
                    meta.posterUrl?.let { "poster" to it },
                    meta.logoUrl?.let { "logo" to it },
                    meta.backdropUrl?.let { "backdrop" to it },
                )
                for ((label, url) in urls) {
                    val ok = verifyImage(http, url)
                    if (ok) verifiedImages++ else failures += "${sample.id} $label $url"
                }
                if (sample.type == MediaType.SERIES) {
                    val episodes = client.episodes(meta.tvdbId)
                    episodesWithImage += episodes.count { !it.imageUrl.isNullOrBlank() }
                }
            }
            println(
                "TVDB_REPORT|${sample.id}|${sample.title}|$tvdbId|" +
                    "logo=${if (logo) "yes" else "no"}|backdrop=${if (backdrop) "yes" else "no"}|" +
                    "poster=${if (poster) "yes" else "no"}|" +
                    "result=${if (meta != null) "matched:${match!!.reason}:${"%.2f".format(match.score)}" else "no-match"}"
            )
        }
        println(
            "TVDB_SUMMARY|matched=$matched/${samples.size}|logo=$logoCount|backdrop=$backdropCount|" +
                "poster=$posterCount|verifiedImages=$verifiedImages|failureCount=${failures.size}|" +
                "episodesWithImage=$episodesWithImage"
        )
        assertTrue("Expected at least 12 matches, got $matched", matched >= 12)
        assertTrue("Expected logo on at least one title", logoCount >= 1)
        assertTrue("Expected backdrop on at least five titles", backdropCount >= 5)
        assertTrue("Expected poster on matched titles", posterCount >= 12)
        assertTrue("Artwork URL failures: $failures", failures.isEmpty())
        assertTrue("Expected at least one TVDB episode thumbnail", episodesWithImage >= 1)
    }

    private fun verifyImage(http: OkHttpClient, url: String): Boolean = runCatching {
        val request = Request.Builder().url(url).header("Accept", "image/*").get().build()
        http.newCall(request).execute().use { response ->
            val type = response.header("Content-Type").orEmpty()
            response.isSuccessful && type.startsWith("image/", ignoreCase = true)
        }
    }.getOrDefault(false)
}
