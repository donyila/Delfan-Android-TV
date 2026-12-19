package com.delfan.tv.data.tvdb

import android.content.Context
import com.delfan.tv.common.AppLocale
import com.delfan.tv.domain.model.MediaItem
import com.delfan.tv.domain.model.MediaType
import com.delfan.tv.domain.repository.UiLanguage
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Exercises the real TvdbRepository + TvdbClient against a local HTTP server:
 * login token reuse, search, extended artwork/cast parsing, disk cache across
 * a repository restart, negative results, and 401 token refresh.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TvdbRepositoryMockTest {

    private lateinit var server: MockWebServer
    private lateinit var context: Context

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("delfan_tvdb_cache_v5", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("delfan_tvdb_cache_v4", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("delfan_tvdb_diagnostics", Context.MODE_PRIVATE).edit().clear().commit()
        AppLocale.current = UiLanguage.PERSIAN
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun baseUrl() = server.url("/v4").toString().trimEnd('/')

    private fun item(id: String = "36989") = MediaItem(
        id = id,
        title = "تلق ماسه",
        originalTitle = "Inception",
        type = MediaType.MOVIE,
        year = 2010,
        posterUrl = "http://delfan.example/poster.jpg",
        delfanPosterUrl = "http://delfan.example/poster.jpg",
        artworkUrl = "http://delfan.example/art.jpg",
        delfanArtworkUrl = "http://delfan.example/art.jpg",
        detailLoaded = true,
        isSample = false,
    )

    private fun jsonResponse(body: String, code: Int = 200) = MockResponse()
        .setResponseCode(code)
        .setHeader("Content-Type", "application/json")
        .setBody(body)

    private fun login(token: String = "token-1") =
        jsonResponse("""{"status":"success","data":{"token":"$token"}}""")

    private fun searchResult() = jsonResponse(
        """{"status":"success","data":[{"tvdb_id":"113","name":"Inception","year":"2010","type":"movie"}]}"""
    )

    private fun extended() = jsonResponse(
        """
        {"status":"success","data":{
          "id":113,"name":"Inception","year":"2010","overview":"A thief steals dreams.",
          "runtime":148,
          "contentRatings":[{"name":"18","country":"gbr"},{"name":"PG-13","country":"usa"}],
          "artworks":[
            {"image":"https://artworks.thetvdb.com/movie-bg.jpg","type":15,"language":null,"score":10,"width":1920,"height":1080,"includesText":false},
            {"image":"https://artworks.thetvdb.com/movie-logo.png","type":25,"language":"eng","score":10,"width":800,"height":310,"includesText":true},
            {"image":"https://artworks.thetvdb.com/movie-poster.jpg","type":14,"language":"eng","score":10,"width":680,"height":1000,"includesText":true}
          ],
          "characters":[
            {"personName":"Leonardo DiCaprio","name":"Cobb","peopleType":"Actor","isFeatured":true,"sort":1,"personImgURL":"https://artworks.thetvdb.com/person/leo.jpg"},
            {"personName":"Christopher Nolan","name":"Christopher Nolan","peopleType":"Director","isFeatured":true,"sort":2,"image":"https://artworks.thetvdb.com/person/nolan.jpg"}
          ]
        }}
        """.trimIndent()
    )

    private fun searchResultWithOverview(overview: String) = jsonResponse(
        """{"status":"success","data":[{"tvdb_id":"113","name":"Inception","year":"2010","type":"movie","overview":"$overview"}]}"""
    )

    private fun extendedWithOverview(overview: String) = jsonResponse(
        """
        {"status":"success","data":{
          "id":113,"name":"Inception","year":"2010","overview":"$overview","runtime":148
        }}
        """.trimIndent()
    )

    private fun translation(overview: String) = jsonResponse(
        """{"status":"success","data":{"language":"eng","name":"Inception","overview":"$overview"}}"""
    )

    private fun repository(apiKey: String = "test-key") = TvdbRepository(
        context = context,
        http = OkHttpClient(),
        apiKey = apiKey,
        pin = "",
        detailProvider = { null },
        baseUrl = baseUrl(),
    )

    @Test
    fun authenticatesFetchesArtworkAndCastThenUsesPersistedCacheOnRestart() = runBlocking {
        server.enqueue(login())
        server.enqueue(searchResult())
        server.enqueue(extended())

        val first = repository()
        val enriched = first.enrich(item())

        assertEquals("http://delfan.example/poster.jpg", enriched.posterUrl)
        assertEquals("https://artworks.thetvdb.com/movie-bg.jpg", enriched.backdropUrl)
        assertEquals("https://artworks.thetvdb.com/movie-logo.png", enriched.logoUrl)
        assertEquals("A thief steals dreams.", enriched.tvdbOverview)
        assertEquals("PG-13", enriched.tvdbContentRating)
        assertEquals(2, enriched.tvdbCast.size)
        assertEquals("Leonardo DiCaprio", enriched.tvdbCast[0].name)
        assertEquals("Cobb", enriched.tvdbCast[0].role)
        assertEquals("https://artworks.thetvdb.com/person/leo.jpg", enriched.tvdbCast[0].imageUrl)
        assertEquals("Director", enriched.tvdbCast[1].role)
        assertEquals("https://artworks.thetvdb.com/person/nolan.jpg", enriched.tvdbCast[1].imageUrl)

        val loginRequest = server.takeRequest()
        assertEquals("POST", loginRequest.method)
        assertEquals("/v4/login", loginRequest.path)
        val searchRequest = server.takeRequest()
        assertTrue(searchRequest.path!!.startsWith("/v4/search"))
        assertTrue(searchRequest.path!!.contains("query=Inception"))
        assertEquals("Bearer token-1", searchRequest.getHeader("Authorization"))
        val extendedRequest = server.takeRequest()
        assertEquals("/v4/movies/113/extended", extendedRequest.path)
        assertEquals("Bearer token-1", extendedRequest.getHeader("Authorization"))

        // A new repository instance simulates an app restart: token/session is
        // gone, but the TVDB entry (including cast images) must come from disk.
        val restarted = repository()
        val cached = restarted.enrich(item())
        assertEquals(enriched.backdropUrl, cached.backdropUrl)
        assertEquals(enriched.logoUrl, cached.logoUrl)
        assertEquals(enriched.tvdbCast, cached.tvdbCast)
        assertEquals("PG-13", cached.tvdbContentRating)
        assertEquals(3, server.requestCount)
    }

    @Test
    fun noMatchKeepsDelfanFallbackAndCachesNegativeResult() = runBlocking {
        server.enqueue(login())
        server.enqueue(jsonResponse("""{"status":"success","data":[]}"""))

        val repo = repository()
        // One title only, so the repository sends one search before giving up.
        val unmatched = item(id = "no-match-1").copy(title = "Inception")
        val result = repo.enrich(unmatched)
        assertEquals("http://delfan.example/poster.jpg", result.posterUrl)
        assertEquals("http://delfan.example/art.jpg", result.artworkUrl)
        assertNull(result.backdropUrl)
        assertNull(result.logoUrl)
        assertTrue(result.tvdbCast.isEmpty())
        assertNull(result.tvdbId)
        assertEquals(2, server.requestCount)

        // Second call uses the negative cache and sends no request.
        val cached = repo.enrich(unmatched)
        assertNull(cached.backdropUrl)
        assertEquals(2, server.requestCount)
    }

    @Test
    fun englishUiFetchesEnglishTranslationAndCachesLanguagesSeparately() = runBlocking {
        val persianTvdbOverview = "خلاصه فارسی از TVDB"
        val englishTvdbOverview = "A thief steals dreams in English."
        server.enqueue(login())
        server.enqueue(searchResult())
        server.enqueue(extendedWithOverview(persianTvdbOverview))
        server.enqueue(translation(englishTvdbOverview))

        val repo = repository()
        val target = item(id = "lang-1")
        val english = repo.enrich(target, language = UiLanguage.ENGLISH)
        assertEquals(englishTvdbOverview, english.tvdbOverview)
        assertEquals(4, server.requestCount)
        assertEquals("/v4/login", server.takeRequest().path)
        assertTrue(server.takeRequest().path!!.startsWith("/v4/search"))
        assertEquals("/v4/movies/113/extended", server.takeRequest().path)
        assertEquals("/v4/movies/113/translations/eng", server.takeRequest().path)

        // Persian uses its own cache entry and keeps the TVDB default overview.
        server.enqueue(extendedWithOverview(persianTvdbOverview))
        val persian = repo.enrich(target, language = UiLanguage.PERSIAN)
        assertEquals(persianTvdbOverview, persian.tvdbOverview)
        assertEquals(5, server.requestCount)

        // Switching back to English reuses the English entry with no new request.
        val englishAgain = repo.enrich(target, language = UiLanguage.ENGLISH)
        assertEquals(englishTvdbOverview, englishAgain.tvdbOverview)
        assertEquals(5, server.requestCount)

        // Both language entries survive an app restart on disk.
        val restarted = repository()
        assertEquals(englishTvdbOverview, restarted.enrich(target, language = UiLanguage.ENGLISH).tvdbOverview)
        assertEquals(persianTvdbOverview, restarted.enrich(target, language = UiLanguage.PERSIAN).tvdbOverview)
        assertEquals(5, server.requestCount)
    }

    @Test
    fun englishOverviewFallsBackToEnglishSearchOverviewThenBlankInsteadOfPersian() = runBlocking {
        server.enqueue(login())
        server.enqueue(searchResultWithOverview("A thief steals dreams (search)."))
        server.enqueue(extendedWithOverview("خلاصه فارسی از TVDB"))
        server.enqueue(jsonResponse("""{"status":"failure"}""", code = 404))

        val repo = repository()
        val fallback = repo.enrich(item(id = "fallback-1"), language = UiLanguage.ENGLISH)
        assertEquals("A thief steals dreams (search).", fallback.tvdbOverview)

        // No English text anywhere: keep the overview empty instead of Persian.
        server.enqueue(searchResult())
        server.enqueue(extendedWithOverview("خلاصه فارسی از TVDB"))
        server.enqueue(jsonResponse("""{"status":"failure"}""", code = 404))
        val noEnglish = repo.enrich(
            item(id = "fallback-2").copy(title = "Inception", originalTitle = null),
            language = UiLanguage.ENGLISH,
        )
        assertNull(noEnglish.tvdbOverview)
    }

    @Test
    fun missingApiKeyDisablesNetworkAndReturnsItemUnchanged() = runBlocking {
        val repo = repository(apiKey = "")
        val original = item(id = "keyless")
        val result = repo.enrich(original)
        assertEquals(original, result)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun refreshesTokenOnceAfter401() = runBlocking {
        server.enqueue(login("token-old"))
        server.enqueue(jsonResponse("""{"status":"failure"}""", code = 401))
        server.enqueue(login("token-new"))
        server.enqueue(searchResult())
        server.enqueue(extended())

        val repo = repository()
        val result = repo.enrich(item(id = "refresh-1"))
        assertNotNull(result.backdropUrl)
        assertEquals(5, server.requestCount)
        assertEquals("/v4/login", server.takeRequest().path)
        assertEquals("Bearer token-old", server.takeRequest().getHeader("Authorization"))
        assertEquals("/v4/login", server.takeRequest().path)
        val retriedSearch = server.takeRequest()
        assertTrue(retriedSearch.path!!.startsWith("/v4/search"))
        assertEquals("Bearer token-new", retriedSearch.getHeader("Authorization"))
    }
}
