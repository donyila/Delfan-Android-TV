package com.delfan.tv.data.remote

import com.delfan.tv.domain.model.MediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DescriptionMetaTest {

    @Test
    fun extractsOriginalTitleGenresCountryCastAndSummary() {
        val raw = """
            نام اصلی : Leaving North Korea<br>ژانر: زندگی نامه , درام<br>محصول : 2025 کره جنوبی<br>رده سنی: 16<br><br>
            کارگردان: Frederik Sølberg<br>ستارگان: Kim Min-ha , Kim Joo-ryoung , Ahn Seo-hyun<br><br>
            خلاصه داستان:<br>یک خانواده برای فرار از کره شمالی تلاش می‌کند.
        """.trimIndent()
        val meta = DtoParser.parseDescription(raw)
        assertEquals("Leaving North Korea", meta.originalTitle)
        assertEquals(listOf("زندگی نامه", "درام"), meta.genres)
        assertEquals(listOf("کره جنوبی"), meta.countries)
        assertEquals("16", meta.contentRating)
        assertEquals(listOf("Frederik Sølberg"), meta.directors)
        assertEquals(listOf("Kim Min-ha", "Kim Joo-ryoung", "Ahn Seo-hyun"), meta.cast)
        assertTrue(meta.summary!!.contains("یک خانواده"))
    }

    @Test
    fun extractsEnglishTitleAndHandlesGuillemetAgeLabelAndCountryLabel() {
        val raw = """
            نام اصلی : کلی فیس<br>نام انگلیسی: Clayface<br>ژانر : ترسناک | هیجان انگیز<br>رده سنی» 13<br>محصول کشور: آمریکا<br>
            خلاصه داستان : یک بازیگر شکل عوض می‌کند.<br>ادامه داستان.
        """.trimIndent()
        val meta = DtoParser.parseDescription(raw)
        assertEquals("کلی فیس", meta.originalTitle)
        assertEquals("Clayface", meta.englishTitle)
        assertEquals("13", meta.contentRating)
        assertEquals(listOf("آمریکا"), meta.countries)
        assertTrue(meta.summary!!.contains("ادامه داستان"))
    }

    @Test
    fun detailUsesCleanSummaryAndMergedCast() {
        val raw = """
            {
              "detiles":[{
                "id":36976,"title":"ترک کره شمالی","is_movie":"1","year":"2025","imdb_rating":"7.2",
                "description":"نام اصلی : Leaving North Korea<br>ژانر: زندگی نامه , درام<br>محصول : 2025 کره جنوبی<br>رده سنی: 16<br><br>کارگردان: Frederik Sølberg<br>ستارگان: Kim Min-ha , Kim Joo-ryoung<br><br>خلاصه داستان:<br>یک خانواده برای فرار تلاش می‌کند.",
                "download_link":[],"fav":"F"
              }],
              "comments":"[]","casts":"[]","related_movie":"[]"
            }
        """.trimIndent()
        val item = DtoParser.detail(raw)!!.item
        assertEquals(MediaType.MOVIE, item.type)
        assertEquals("Leaving North Korea", item.originalTitle)
        assertEquals(listOf("زندگی نامه", "درام"), item.genres)
        assertEquals(listOf("کره جنوبی"), item.countries)
        assertEquals("16", item.contentRating)
        assertEquals("یک خانواده برای فرار تلاش می‌کند.", item.description)
        assertTrue(item.cast.contains("Kim Min-ha"))
        assertTrue(item.cast.contains("Frederik Sølberg"))
        assertNotNull(item.description)
    }
}
