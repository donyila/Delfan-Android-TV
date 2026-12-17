package com.delfan.tv.data.remote

import com.delfan.tv.domain.model.MediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaListTypeTest {

    @Test
    fun listRowsUseTypeHintBecauseDelfanListPayloadHasNoTypeField() {
        val raw = """
            [
              {"videos_id":"36975","title":"لیائو جای","year":"2026","thumbnail_url":"http://vd1.example/36975.jpg"},
              {"videos_id":"36976","title":"ترک کره شمالی","year":"2025","thumbnail_url":"http://vd1.example/36976.jpg"}
            ]
        """.trimIndent()
        val series = DtoParser.mediaList(org.json.JSONArray(raw), MediaType.SERIES)
        val movies = DtoParser.mediaList(org.json.JSONArray(raw), MediaType.MOVIE)

        assertEquals(MediaType.SERIES, series.first().type)
        assertEquals(MediaType.MOVIE, movies.first().type)
        assertFalse(series.first().detailLoaded)
        assertNull(series.first().originalTitle)
        assertEquals("http://vd1.example/36975.jpg", series.first().delfanPosterUrl)
    }

    @Test
    fun detailMarksItemAsDetailLoadedAndSetsRealTypeAndEnglishTitle() {
        val raw = """
            {
              "detiles":[{
                "id":"36338","title":"کلی فیس","is_movie":"1","year":"2026",
                "description":"نام اصلی : Clayface<br>نام انگلیسی: Clayface<br>ژانر : ترسناک<br>رده سنی» 13<br>محصول : 2026 آمریکا<br>خلاصه داستان : یک بازیگر شکل عوض می‌کند.",
                "poster_url":"http://rubifa.example/poster.jpg","thumbnail_url":"http://vd1.example/thumb.jpg",
                "download_link":[],"fav":"F"
              }],
              "comments":"[]","casts":"[]","related_movie":"[]"
            }
        """.trimIndent()
        val item = DtoParser.detail(raw)!!.item
        assertTrue(item.detailLoaded)
        assertEquals(MediaType.MOVIE, item.type)
        assertEquals("Clayface", item.originalTitle)
        assertEquals("Clayface", item.englishTitle)
        assertEquals("13", item.contentRating)
        assertEquals("http://rubifa.example/poster.jpg", item.delfanPosterUrl)
        assertEquals("http://vd1.example/thumb.jpg", item.delfanArtworkUrl)
    }
}
