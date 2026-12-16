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
    fun trailerUrlMustBeDirectMedia() {
        assertTrue(isPlayableTrailerUrl("http://example.com/Trailer/film.mp4"))
        assertTrue(isPlayableTrailerUrl("https://cdn.example.com/trailer.m3u8?token=1"))
        assertFalse(isPlayableTrailerUrl("https://www.youtube.com/watch?v=abc"))
        assertFalse(isPlayableTrailerUrl(""))
        assertFalse(isPlayableTrailerUrl("ftp://example.com/a.mp4"))
    }
}
