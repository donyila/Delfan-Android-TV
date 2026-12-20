package com.delfan.tv.data.tvdb

import com.delfan.tv.common.ArtworkSelection
import com.delfan.tv.data.remote.DelfanProtocol
import com.delfan.tv.data.remote.DtoParser
import com.delfan.tv.domain.model.MediaItem
import com.delfan.tv.domain.model.MediaType
import kotlinx.coroutines.runBlocking
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

/**
 * Opt-in live end-to-end check of the real app data path:
 * Delfan bootstrap -> vitrin/movie_list -> detials -> DtoParser -> TVDB search
 * -> TVDB extended/episodes -> TvdbApplier -> ArtworkSelection -> HTTP image.
 *
 * Coil decode and Compose display require an Android device and are checked in
 * the app diagnostics, not in this JVM test.
 */
class TvdbDelfanRealChainLiveTest {

    private data class ChainRow(
        val id: String,
        val title: String,
        val type: MediaType,
        val tvdbId: String,
        val posterUrl: String?,
        val backdropUrl: String?,
        val logoUrl: String?,
        val posterHttp: String,
        val backdropHttp: String,
        val logoHttp: String,
        val episodesWithTvdbImage: Int,
        val enriched: MediaItem,
    )

    @Test
    fun realDelfanTitlesReachTvdbArtworkThroughTheAppDataPath() = runBlocking {
        val key = System.getenv("TVDB_API_KEY").orEmpty()
        assumeTrue(System.getenv("TVDB_LIVE_TEST") == "1" && key.isNotBlank())
        val http = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(40, TimeUnit.SECONDS)
            .build()
        val client = TvdbClient(
            http = http,
            apiKey = key,
            pin = System.getenv("TVDB_PIN").orEmpty(),
        )
        val delfan = DelfanLiveSession(http)
        val home = delfan.home()
        val movies = ArrayList<MediaItem>()
        movies += home.rows
            .filter { it.id == "new-movies" || it.id == "all" }
            .flatMap { it.items }
        for (page in 1..2) {
            val payload = delfan.call(
                "vp1.php",
                "movie_list",
                mapOf(
                    "c" to "2",
                    "select_dub" to "",
                    "unselected_genres" to "",
                    "unselected_countryes" to "",
                    "is_movie" to "movie",
                ),
                page = page,
            )
            val list = payload.optJSONArray("all") ?: JSONArray()
            movies += DtoParser.mediaList(list, MediaType.MOVIE)
        }
        val uniqueMovies = movies.distinctBy { it.id }
        val series = ArrayList<MediaItem>()
        for (page in 1..2) {
            val payload = delfan.call(
                "vp1.php",
                "movie_list",
                mapOf(
                    "c" to "2",
                    "select_dub" to "",
                    "unselected_genres" to "",
                    "unselected_countryes" to "",
                    "is_movie" to "serie",
                ),
                page = page,
            )
            val list = payload.optJSONArray("all") ?: JSONArray()
            series += DtoParser.mediaList(list, MediaType.SERIES)
        }
        assertTrue("Delfan home did not return movies", movies.isNotEmpty())
        assertTrue("Delfan catalogue did not return series", series.isNotEmpty())

        val movieRows = resolveSamples(delfan, client, http, uniqueMovies, need = 4)
        val seriesRows = resolveSamples(delfan, client, http, series.distinctBy { it.id }, need = 5)
        val rows = movieRows + seriesRows
        println("TVDB_CHAIN_TABLE|title|type|tvdbId|posterUrl|backdropUrl|logoUrl|http|episodesWithTvdbImage")
        for (row in rows) {
            println(
                "TVDB_CHAIN_TABLE|${row.title}|${row.type}|${row.tvdbId}|" +
                    "${row.posterUrl ?: "-"}|${row.backdropUrl ?: "-"}|${row.logoUrl ?: "-"}|" +
                    "poster:${row.posterHttp},backdrop:${row.backdropHttp},logo:${row.logoHttp}|" +
                    row.episodesWithTvdbImage
            )
            println(
                "TVDB_CHAIN|id=${row.id} type=${row.type} tvdbId=${row.tvdbId} " +
                    "posterSelected=${row.enriched.posterUrl == row.posterUrl} " +
                    "backdropSelected=${row.enriched.backdropUrl == row.backdropUrl} " +
                    "logoSelected=${row.enriched.logoUrl == row.logoUrl} " +
                    "delfanFallback=${row.enriched.delfanPosterUrl?.startsWith("http") == true}"
            )
        }
        println("TVDB_CHAIN_SUMMARY|movies=${movieRows.size}|series=${seriesRows.size}")
        // Delfan adds new titles before TVDB indexes them, so the matched
        // sample count varies; every matched row must still fetch and decode.
        assertTrue("Expected at least 3 matched real Delfan movies, got ${movieRows.size}", movieRows.size >= 3)
        assertTrue("Expected at least 4 matched real Delfan series, got ${seriesRows.size}", seriesRows.size >= 4)
    }

    private suspend fun resolveSamples(
        delfan: DelfanLiveSession,
        client: TvdbClient,
        http: OkHttpClient,
        candidates: List<MediaItem>,
        need: Int,
    ): List<ChainRow> {
        val rows = ArrayList<ChainRow>()
        for (candidate in candidates) {
            if (rows.size >= need) break
            val detail = delfan.detail(candidate) ?: continue
            // The row item only has the old thumbnail host; the Delfan detail
            // poster must replace it before TVDB is even consulted.
            val hydratedRow = TvdbApplier.applyDelfanArtwork(candidate, detail.posterUrl, detail.artworkUrl)
            assertEquals(detail.posterUrl, hydratedRow.posterUrl)
            assertEquals(detail.posterUrl, hydratedRow.delfanPosterUrl)
            val match = matchAndExtend(client, detail) ?: continue
            val (search, baseMeta) = match
            val meta = if (detail.type == MediaType.SERIES) {
                baseMeta.copy(episodes = client.episodes(baseMeta.tvdbId))
            } else {
                baseMeta
            }
            val enriched = TvdbApplier.apply(detail, meta)

            // The same priority lists the Compose UI passes to Coil.
            if (meta.posterUrl != null) {
                assertEquals(detail.delfanPosterUrl, ArtworkSelection.poster(enriched).first())
            }
            if (meta.backdropUrl != null) {
                assertEquals(meta.backdropUrl, ArtworkSelection.backdrop(enriched).first())
            }
            if (meta.logoUrl != null) {
                assertEquals(meta.logoUrl, ArtworkSelection.logo(enriched).firstOrNull())
            }
            assertEquals(detail.delfanPosterUrl, enriched.delfanPosterUrl)
            assertEquals(detail.delfanArtworkUrl, enriched.delfanArtworkUrl)
            if (meta.posterUrl != null) {
                assertEquals(detail.delfanPosterUrl, enriched.posterUrl)
            }

            val posterSelected = ArtworkSelection.poster(enriched).firstOrNull()
            val backdropSelected = ArtworkSelection.backdrop(enriched).firstOrNull()
            val logoSelected = ArtworkSelection.logo(enriched).firstOrNull()
            // Poster must stay on the Delfan source even after TVDB enrichment.
            assertEquals(detail.delfanPosterUrl, posterSelected)
            assertEquals(meta.backdropUrl ?: detail.posterUrl, backdropSelected)
            if (meta.logoUrl != null) assertEquals(meta.logoUrl, logoSelected)

            val posterHttp = statusOf(http, posterSelected)
            val backdropHttp = statusOf(http, backdropSelected)
            val logoHttp = statusOf(http, logoSelected)
            assertHttpOk(posterHttp, "poster ${detail.id}")
            assertHttpOk(backdropHttp, "backdrop ${detail.id}")
            if (meta.logoUrl != null) assertHttpOk(logoHttp, "logo ${detail.id}")

            val episodesWithTvdbImage = enriched.seasons.sumOf { season ->
                season.episodes.count { episode ->
                    val fromTvdb = meta.episodes.firstOrNull {
                        it.seasonNumber == season.number && it.number == episode.number
                    }?.imageUrl
                    fromTvdb != null && episode.thumbnailUrl == fromTvdb
                }
            }
            rows += ChainRow(
                id = detail.id,
                title = detail.title,
                type = detail.type,
                tvdbId = search.id,
                posterUrl = meta.posterUrl,
                backdropUrl = meta.backdropUrl,
                logoUrl = meta.logoUrl,
                posterHttp = posterHttp,
                backdropHttp = backdropHttp,
                logoHttp = logoHttp,
                episodesWithTvdbImage = episodesWithTvdbImage,
                enriched = enriched,
            )
        }
        return rows
    }

    private suspend fun matchAndExtend(
        client: TvdbClient,
        item: MediaItem,
    ): Pair<TvdbSearchResult, TvdbMediaMetadata>? {
        val queries = listOfNotNull(
            item.originalTitle?.trim()?.takeIf { it.isNotEmpty() },
            item.englishTitle?.trim()?.takeIf { it.isNotEmpty() },
            item.title.trim().takeIf { it.isNotEmpty() },
        ).distinctBy { TvdbMatcher.normalizeTitle(it) }
        for (query in queries) {
            val results = client.search(query, item.type)
            val match = TvdbMatcher.findBest(
                itemTitle = item.title,
                originalTitle = item.originalTitle,
                englishTitle = item.englishTitle,
                year = item.year.takeIf { it > 0 },
                type = item.type,
                results = results,
            ) ?: continue
            val meta = client.extended(item.type, match.result.id) ?: continue
            return match.result to meta
        }
        return null
    }

    private fun statusOf(http: OkHttpClient, url: String?): String {
        if (url == null) return "-"
        return runCatching {
            val request = Request.Builder().url(url).header("Accept", "image/*").get().build()
            http.newCall(request).execute().use { response ->
                val type = response.header("Content-Type").orEmpty()
                val bytes = response.body?.bytes() ?: ByteArray(0)
                val isJpeg = bytes.size > 4 &&
                    bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte()
                val isPng = bytes.size > 8 &&
                    bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() && bytes[2] == 0x4E.toByte()
                val magic = if (isJpeg || isPng) "magic:ok" else "magic:fail"
                "${response.code}:${type.ifBlank { "none" }}:$magic"
            }
        }.getOrElse { "ERR:${it.javaClass.simpleName}" }
    }

    private fun assertHttpOk(status: String, label: String) {
        assertTrue(
            "$label should be HTTP 2xx image/* with valid image bytes, got $status",
            status.startsWith("200:image/") && status.contains(":magic:ok"),
        )
    }

    private class DelfanLiveSession(private val http: OkHttpClient) {
        private var auth = ""
        private var base = ""
        private var body = ""
        private var q1 = 0
        private var q2 = 0
        private var txSize = 0
        private var nightMode = ""

        private fun post(url: String, fields: List<Pair<String, String>>): String {
            val form = FormBody.Builder().apply { fields.forEach { (k, v) -> add(k, v) } }.build()
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("Accept-Language", "fa")
                .post(form)
                .build()
            http.newCall(request).execute().use { response ->
                assertTrue("Delfan HTTP ${response.code}", response.isSuccessful)
                return response.body?.string().orEmpty()
            }
        }

        private fun bootstrap() {
            val host = DelfanProtocol.defaultBootstrapUrl(null).substringBefore("/app-plus/")
            val raw = post(
                DelfanProtocol.bootstrapUrl(host),
                listOf(
                    "user_name" to "",
                    "token" to "",
                    "android_id" to "delfan-live-test",
                    "app_verion" to "1",
                    "version_sp" to "live-test",
                    "is_tv" to "Yes",
                    "apname" to "Delfan",
                ),
            )
            val dto = DtoParser.bootstrap(raw)
            auth = dto.auth
            base = DelfanProtocol.buildBaseUrl(
                protocol = dto.protocol,
                dtile = dto.dtile,
                sim = dto.sim,
                chart = dto.chart,
                forse = dto.forse,
                bootstrapBaseUrl = host,
            )
            body = DelfanProtocol.signBody(auth)
            q1 = dto.q1
            q2 = dto.q2
            txSize = dto.txSize
            nightMode = dto.nightMode
            send("vp1.php", "vitrin", emptyMap(), null)
        }

        suspend fun home() = DtoParser.home(send("vp1.php", "vitrin", emptyMap(), null).toString())

        suspend fun detail(item: MediaItem): MediaItem? {
            val payload = call("vp1.php", "detials", mapOf("id" to item.id, "is_mobile" to "1"))
            val parsed = DtoParser.detail(payload.toString())?.item
            return parsed ?: item
        }

        suspend fun call(
            file: String,
            action: String,
            params: Map<String, String>,
            page: Int? = null,
        ): JSONObject {
            return try {
                send(file, action, params, page)
            } catch (error: DelfanCommunicationException) {
                bootstrap()
                send(file, action, params, page)
            }
        }

        private fun send(
            file: String,
            action: String,
            params: Map<String, String>,
            page: Int?,
        ): JSONObject {
            if (auth.isBlank()) bootstrap()
            val fields = mutableListOf(
                "user_name" to "",
                "token" to "",
                "body" to DelfanProtocol.signBody(auth),
                "an" to DelfanProtocol.computeAn(q1, q2),
                "langueg" to DelfanProtocol.PERSIAN_LANGUAGE,
                "u_s" to nightMode,
                "s_n" to txSize.toString(),
                "apname" to DelfanProtocol.APP_NAME,
            )
            fields += params.toList()
            val raw = post(DelfanProtocol.apiUrl(base, file, action, page), fields)
            val obj = JSONObject(raw)
            obj.optString("q1").toIntOrNull()?.let { q1 = it }
            obj.optString("q2").toIntOrNull()?.let { q2 = it }
            obj.optString("tx_size").toIntOrNull()?.let { txSize = it }
            if (obj.optString("state_all") == "F") {
                val msg = obj.optString("msg").ifBlank { obj.optString("message") }
                if (msg.contains("شناسایی ارتباط")) throw DelfanCommunicationException(msg)
                throw IllegalStateException("Delfan $action failed: $msg")
            }
            return obj
        }
    }

    private class DelfanCommunicationException(message: String) : Exception(message)
}
