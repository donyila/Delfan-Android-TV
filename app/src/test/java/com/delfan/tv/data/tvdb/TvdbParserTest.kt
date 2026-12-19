package com.delfan.tv.data.tvdb

import com.delfan.tv.common.isPlayableTrailerUrl
import com.delfan.tv.domain.model.MediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TvdbParserTest {

    @Test
    fun parsesSearchResultsWithStringIds() {
        val raw = """
            {"status":"success","data":[
              {"tvdb_id":"81189","name":"Breaking Bad","year":"2008","type":"series","image_url":"https://artworks.thetvdb.com/x.jpg"},
              {"objectID":"movie-113","name":"Inception","year":"2010","primary_type":"movie"}
            ]}
        """.trimIndent()
        val results = TvdbParser.parseSearch(raw)
        assertEquals(2, results.size)
        assertEquals("81189", results[0].id)
        assertEquals(2008, results[0].year)
        assertEquals("series", results[0].type)
        assertEquals("113", results[1].id)
        assertEquals("movie", results[1].type)
    }

    @Test
    fun picksClearlogoBackdropPosterAndMetadataForSeries() {
        val raw = """
            {"status":"success","data":{
              "id":81189,"name":"Breaking Bad","year":"2008","overview":"A chemistry teacher...",
              "averageRuntime":48,"originalCountry":"usa",
              "contentRatings":[{"name":"18","country":"gbr"},{"name":"TV-MA","country":"usa"}],
              "genres":[{"name":"Drama"},{"name":"Crime"}],
              "characters":[
                {"name":"Walter White","isFeatured":true,"sort":1},
                {"name":"Skyler White","isFeatured":true,"sort":2},
                {"name":"Extra","isFeatured":false,"sort":9}
              ],
              "seasons":[{"number":0},{"number":1},{"number":2}],
              "trailers":[{"url":"https://www.youtube.com/watch?v=abc"}],
              "image":"https://artworks.thetvdb.com/banners/posters/81189-10.jpg",
              "artworks":[
                {"image":"https://artworks.thetvdb.com/logo23.png","type":23,"language":"eng","score":10,"width":800,"height":310,"includesText":true},
                {"image":"https://artworks.thetvdb.com/logo22.png","type":22,"language":"eng","score":100,"width":1000,"height":562,"includesText":true},
                {"image":"https://artworks.thetvdb.com/fanart.jpg","type":3,"language":null,"score":5,"width":1920,"height":1080,"includesText":false},
                {"image":"https://artworks.thetvdb.com/poster.jpg","type":2,"language":"eng","score":7,"width":680,"height":1000,"includesText":true}
              ]
            }}
        """.trimIndent()
        val meta = TvdbParser.parseExtended(raw, MediaType.SERIES)
        assertNotNull(meta)
        meta!!
        assertEquals("81189", meta.tvdbId)
        assertEquals("https://artworks.thetvdb.com/logo23.png", meta.logoUrl)
        assertEquals("https://artworks.thetvdb.com/fanart.jpg", meta.backdropUrl)
        assertEquals("https://artworks.thetvdb.com/poster.jpg", meta.posterUrl)
        assertEquals("TV-MA", meta.contentRating)
        assertEquals("آمریکا", meta.countries.first())
        assertEquals(listOf("Drama", "Crime"), meta.genres)
        assertEquals(listOf("Walter White", "Skyler White", "Extra"), meta.actors)
        assertEquals(48, meta.runtimeMinutes)
        assertEquals(2, meta.seasonCount)
        assertNull(meta.trailerUrl)
    }

    @Test
    fun picksMovieBackgroundAndPosterAndIgnoresYoutubeTrailer() {
        val raw = """
            {"data":{
              "id":113,"name":"Inception","year":"2010","overview":"Dreams.","runtime":148,
              "originalCountry":"usa",
              "production_countries":["usa","gbr"],
              "contentRatings":[{"name":"PG-13","country":"usa"}],
              "genres":[{"name":"Action"}],
              "characters":[{"name":"Cobb","isFeatured":true,"sort":1}],
              "trailers":[{"url":"https://www.youtube.com/watch?v=xitHF0IPJSQ"}],
              "artworks":[
                {"image":"https://artworks.thetvdb.com/bg1.jpg","type":15,"language":null,"score":10,"width":1920,"height":1080,"includesText":false},
                {"image":"https://artworks.thetvdb.com/bg2.jpg","type":15,"language":null,"score":50,"width":1920,"height":1080,"includesText":false},
                {"image":"https://artworks.thetvdb.com/poster.jpg","type":14,"language":"eng","score":5,"width":680,"height":1000,"includesText":true}
              ]
            }}
        """.trimIndent()
        val meta = TvdbParser.parseExtended(raw, MediaType.MOVIE)!!
        assertNull(meta.logoUrl)
        assertEquals("https://artworks.thetvdb.com/bg2.jpg", meta.backdropUrl)
        assertEquals("https://artworks.thetvdb.com/poster.jpg", meta.posterUrl)
        assertEquals(148, meta.runtimeMinutes)
        assertEquals("PG-13", meta.contentRating)
        assertTrue(meta.countries.contains("انگلستان"))
        assertNull(meta.trailerUrl)
        assertNull(meta.seasonCount)
    }

    @Test
    fun parsesEnglishTranslationRecord() {
        val raw = """
            {"status":"success","data":{
              "language":"eng","name":"Inception",
              "overview":"A thief steals secrets from dreams."
            }}
        """.trimIndent()
        val translation = TvdbParser.parseTranslation(raw)
        assertNotNull(translation)
        assertEquals("eng", translation!!.language)
        assertEquals("Inception", translation.name)
        assertEquals("A thief steals secrets from dreams.", translation.overview)
        assertNull(TvdbParser.parseTranslation("""{"status":"success","data":{"language":"eng"}}"""))
    }

    @Test
    fun parsesEpisodesPageAndNextLink() {
        val raw = """
            {"data":{"episodes":[
              {"seasonNumber":1,"number":1,"name":"Pilot","overview":"First.","image":"https://artworks.thetvdb.com/ep1.jpg","runtime":58},
              {"seasonNumber":0,"number":1,"name":"Special","overview":"","image":null,"runtime":3},
              {"seasonNumber":1,"number":0,"name":"Invalid","overview":"","image":null,"runtime":0}
            ]},"links":{"next":"https://api4.thetvdb.com/v4/series/1/episodes/default?page=1","total_items":3}}
        """.trimIndent()
        val (episodes, hasNext) = TvdbParser.parseEpisodesPage(raw)
        assertTrue(hasNext)
        assertEquals(2, episodes.size)
        assertEquals("Pilot", episodes[0].name)
        assertEquals(58, episodes[0].runtimeMinutes)
        assertEquals("https://artworks.thetvdb.com/ep1.jpg", episodes[0].imageUrl)
    }

    @Test
    fun usesActorPersonNameForCastWhenAvailable() {
        val raw = """
            {"data":{"id":81189,"name":"Breaking Bad","year":"2008",
              "characters":[
                {"name":"Walter White","personName":"Bryan Cranston","isFeatured":true,"sort":1},
                {"name":"Skyler White","personName":"Anna Gunn","isFeatured":true,"sort":2}
              ]
            }}
        """.trimIndent()
        val meta = TvdbParser.parseExtended(raw, MediaType.SERIES)!!
        assertEquals(listOf("Bryan Cranston", "Anna Gunn"), meta.actors)
    }

    @Test
    fun parsesAliasesFromSearchResults() {
        val raw = """
            {"data":[
              {"tvdb_id":"327417","name":"La casa de papel","year":"2017","primary_type":"series",
               "aliases":["Money Heist","خانه کاغذی"]}
            ]}
        """.trimIndent()
        val result = TvdbParser.parseSearch(raw).single()
        assertEquals(listOf("Money Heist", "خانه کاغذی"), result.aliases)
    }

    @Test
    fun picksMovieClearLogoType25AndIgnoresClearArtAndBanner() {
        val raw = """
            {"data":{
              "id":148,"name":"Avengers: Endgame","year":"2019","runtime":181,
              "artworks":[
                {"image":"https://artworks.thetvdb.com/banner.jpg","type":16,"language":"eng","score":100,"width":758,"height":140,"includesText":true},
                {"image":"https://artworks.thetvdb.com/clearart.png","type":24,"language":"eng","score":100,"width":1000,"height":562,"includesText":true},
                {"image":"https://artworks.thetvdb.com/movie-logo.png","type":25,"language":"eng","score":5,"width":800,"height":310,"includesText":true},
                {"image":"https://artworks.thetvdb.com/movie-poster.jpg","type":14,"language":"eng","score":5,"width":680,"height":1000,"includesText":true},
                {"image":"https://artworks.thetvdb.com/movie-bg.jpg","type":15,"language":null,"score":5,"width":1920,"height":1080,"includesText":false}
              ]
            }}
        """.trimIndent()
        val meta = TvdbParser.parseExtended(raw, MediaType.MOVIE)!!
        assertEquals("https://artworks.thetvdb.com/movie-logo.png", meta.logoUrl)
        assertEquals("https://artworks.thetvdb.com/movie-poster.jpg", meta.posterUrl)
        assertEquals("https://artworks.thetvdb.com/movie-bg.jpg", meta.backdropUrl)
    }

    @Test
    fun rejectsNonEnglishLogoAndNonLogoArtworkTypes() {
        val raw = """
            {"data":{
              "id":362547,"name":"The Odyssey","year":"2026",
              "artworks":[
                {"image":"https://artworks.thetvdb.com/logo-zh.png","type":25,"language":"zhtw","score":100,"width":800,"height":310,"includesText":true},
                {"image":"https://artworks.thetvdb.com/series-banner.jpg","type":1,"language":"eng","score":100,"width":758,"height":140,"includesText":true},
                {"image":"https://artworks.thetvdb.com/clearart.png","type":22,"language":"eng","score":100,"width":1000,"height":562,"includesText":true},
                {"image":"https://artworks.thetvdb.com/poster.jpg","type":14,"language":"eng","score":5,"width":680,"height":1000,"includesText":true}
              ]
            }}
        """.trimIndent()
        val meta = TvdbParser.parseExtended(raw, MediaType.MOVIE)!!
        assertNull(meta.logoUrl)
        assertNull(meta.backdropUrl)
        assertEquals("https://artworks.thetvdb.com/poster.jpg", meta.posterUrl)
    }

    @Test
    fun seriesWithoutClearLogoDoesNotUseBannerOrClearArtAsLogo() {
        val raw = """
            {"data":{
              "id":1,"name":"Show","year":"2026",
              "seasons":[{"number":0,"image":"https://artworks.thetvdb.com/s0.jpg"},{"number":1,"image":"https://artworks.thetvdb.com/s1.jpg"}],
              "artworks":[
                {"image":"https://artworks.thetvdb.com/banner.jpg","type":1,"language":"eng","score":100,"width":758,"height":140,"includesText":true},
                {"image":"https://artworks.thetvdb.com/clearart.png","type":22,"language":"eng","score":100,"width":1000,"height":562,"includesText":true},
                {"image":"https://artworks.thetvdb.com/bg.jpg","type":3,"language":null,"score":5,"width":1920,"height":1080,"includesText":false},
                {"image":"https://artworks.thetvdb.com/poster.jpg","type":2,"language":"eng","score":5,"width":680,"height":1000,"includesText":true}
              ]
            }}
        """.trimIndent()
        val meta = TvdbParser.parseExtended(raw, MediaType.SERIES)!!
        assertNull(meta.logoUrl)
        assertEquals("https://artworks.thetvdb.com/bg.jpg", meta.backdropUrl)
        assertEquals("https://artworks.thetvdb.com/poster.jpg", meta.posterUrl)
        assertEquals("https://artworks.thetvdb.com/s1.jpg", meta.seasonPosters[1])
        assertNull(meta.seasonPosters[0])
        assertEquals(1, meta.seasonCount)
    }

    @Test
    fun acceptsLogoInOriginalLanguageForForeignTitle() {
        val raw = """
            {"data":{
              "id":485756,"name":"Eşref Tek","year":"2026","originalLanguage":"tur",
              "artworks":[
                {"image":"https://artworks.thetvdb.com/logo-tr.png","type":23,"language":"tur","score":5,"width":800,"height":310,"includesText":true},
                {"image":"https://artworks.thetvdb.com/poster.jpg","type":2,"language":"eng","score":5,"width":680,"height":1000,"includesText":true}
              ]
            }}
        """.trimIndent()
        val meta = TvdbParser.parseExtended(raw, MediaType.SERIES)!!
        assertEquals("https://artworks.thetvdb.com/logo-tr.png", meta.logoUrl)
    }

    @Test
    fun parsesTvdbCastImagesRolesAndCrew() {
        val raw = """
            {"data":{"id":113,"name":"Inception","year":"2010",
              "characters":[
                {"personName":"Leonardo DiCaprio","name":"Cobb","isFeatured":true,"sort":1,
                 "peopleType":"Actor","personImgURL":"https://artworks.thetvdb.com/person/leo.jpg","image":"https://artworks.thetvdb.com/actor/leo-old.jpg"},
                {"personName":"Cillian Murphy","name":"Robert Fischer","isFeatured":true,"sort":2,
                 "peopleType":"Actor","image":"https://artworks.thetvdb.com/actor/cillian.jpg"},
                {"personName":"Christopher Nolan","name":"Christopher Nolan","isFeatured":true,"sort":3,
                 "peopleType":"Director","personImgURL":"https://artworks.thetvdb.com/person/nolan.jpg"},
                {"name":"Crew Member","isFeatured":false,"sort":9}
              ]
            }}
        """.trimIndent()
        val meta = TvdbParser.parseExtended(raw, MediaType.MOVIE)!!
        assertEquals(
            listOf("Leonardo DiCaprio", "Cillian Murphy", "Christopher Nolan", "Crew Member"),
            meta.actors,
        )
        assertEquals(4, meta.castMembers.size)
        val leo = meta.castMembers[0]
        assertEquals("Leonardo DiCaprio", leo.name)
        assertEquals("Cobb", leo.role)
        assertEquals("https://artworks.thetvdb.com/person/leo.jpg", leo.imageUrl)
        assertEquals("https://artworks.thetvdb.com/actor/cillian.jpg", meta.castMembers[1].imageUrl)
        assertEquals("Director", meta.castMembers[2].role)
        assertEquals("https://artworks.thetvdb.com/person/nolan.jpg", meta.castMembers[2].imageUrl)
        assertNull(meta.castMembers[3].imageUrl)
    }

    @Test
    fun parsesUsMovieRatingsAndIgnoresOtherCountries() {
        fun movieRating(vararg rows: String): String? {
            val raw = """{"data":{"id":1,"name":"Film","contentRatings":[${rows.joinToString(",")}]}}"""
            return TvdbParser.parseExtended(raw, MediaType.MOVIE)?.contentRating
        }
        assertEquals("PG-13", movieRating("{\"name\":\"12\",\"country\":\"esp\"}", "{\"name\":\"PG-13\",\"country\":\"usa\"}"))
        assertEquals("R", movieRating("{\"name\":\"R\",\"country\":\"us\"}"))
        assertEquals("G", movieRating("{\"name\":\"G\",\"country\":\"usa\"}"))
        assertEquals("Not Rated", movieRating("{\"name\":\"Not Rated\",\"country\":\"usa\"}"))
        // Other countries are never used as a fallback for the US system.
        assertNull(movieRating("{\"name\":\"18\",\"country\":\"gbr\"}", "{\"name\":\"12\",\"country\":\"fra\"}"))
    }

    @Test
    fun parsesUsSeriesRatingsAndHandlesMissingOrInvalidData() {
        fun seriesRating(vararg rows: String): String? {
            val ratings = if (rows.isEmpty()) "[]" else rows.joinToString(",", "[", "]")
            val raw = """{"data":{"id":2,"name":"Show","contentRatings":$ratings}}"""
            return TvdbParser.parseExtended(raw, MediaType.SERIES)?.contentRating
        }
        assertEquals("TV-14", seriesRating("{\"name\":\"TV-14\",\"country\":\"usa\"}"))
        assertEquals("TV-MA", seriesRating("{\"name\":\"18\",\"country\":\"gbr\"}", "{\"name\":\"TV-MA\",\"country\":\"usa\"}"))
        assertEquals("TV-PG", seriesRating("{\"name\":\"TV-PG\",\"country\":\"usa\",\"contentType\":\"\"}"))
        assertNull(seriesRating())
        assertNull(seriesRating("{\"name\":\"\",\"country\":\"usa\"}"))
        assertNull(seriesRating("{\"name\":\"16\",\"country\":\"gbr\"}"))
        val invalid = """{"data":{"id":2,"name":"Show","contentRatings":[null,{"country":"usa"},{"name":"TV-14","country":""}]}}"""
        assertNull(TvdbParser.parseExtended(invalid, MediaType.SERIES)?.contentRating)
    }

    @Test
    fun trailerUrlMustBeDirectMedia() {
        assertTrue(isPlayableTrailerUrl("http://example.com/Trailer/film.mp4"))
        assertTrue(isPlayableTrailerUrl("https://cdn.example.com/trailer.m3u8?token=1"))
        assertFalse(isPlayableTrailerUrl("https://www.youtube.com/watch?v=abc"))
        assertFalse(isPlayableTrailerUrl(""))
        assertFalse(isPlayableTrailerUrl("ftp://example.com/a.mp4"))
    }
}
