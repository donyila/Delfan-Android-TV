package com.delfan.tv.data.tvdb

import com.delfan.tv.domain.model.MediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TvdbMatcherTest {

    private fun result(
        id: String,
        name: String,
        year: Int?,
        type: String = "series",
    ) = TvdbSearchResult(id = id, name = name, year = year, type = type)

    @Test
    fun picksExactOriginalTitleWithMatchingYearAndType() {
        val results = listOf(
            result("1", "Breaking Band", 2016),
            result("2", "Breaking Bad", 2008),
        )
        val chosen = TvdbMatcher.choose(
            itemTitle = "بریکینگ بد",
            originalTitle = "Breaking Bad",
            year = 2008,
            type = MediaType.SERIES,
            results = results,
        )
        assertNotNull(chosen)
        assertEquals("2", chosen!!.id)
    }

    @Test
    fun rejectsWrongMediaType() {
        val chosen = TvdbMatcher.choose(
            itemTitle = "Inception",
            originalTitle = "Inception",
            year = 2010,
            type = MediaType.SERIES,
            results = listOf(result("113", "Inception", 2010, type = "movie")),
        )
        assertNull(chosen)
    }

    @Test
    fun rejectsWrongYear() {
        val chosen = TvdbMatcher.choose(
            itemTitle = "شهرزاد",
            originalTitle = "شهرزاد",
            year = 2015,
            type = MediaType.SERIES,
            results = listOf(result("403193", "شهرزاد", 2004)),
        )
        assertNull(chosen)
    }

    @Test
    fun acceptsYearWithinOneYear() {
        val chosen = TvdbMatcher.choose(
            itemTitle = "مسابقه",
            originalTitle = "The Match",
            year = 2021,
            type = MediaType.MOVIE,
            results = listOf(result("9", "The Match", 2020, type = "movie")),
        )
        assertEquals("9", chosen?.id)
    }

    @Test
    fun rejectsAmbiguousExactMatches() {
        val chosen = TvdbMatcher.choose(
            itemTitle = "شهرزاد",
            originalTitle = null,
            year = null,
            type = MediaType.SERIES,
            results = listOf(
                result("1", "شهرزاد", 2015),
                result("2", "شهرزاد", 2004),
            ),
        )
        assertNull(chosen)
    }

    @Test
    fun prefixFallbackRequiresExactYearAndMultipleWords() {
        val results = listOf(result("5743", "Avengers: Endgame", 2019, type = "movie"))
        val chosen = TvdbMatcher.choose(
            itemTitle = "انتقام جویان",
            originalTitle = "Avengers Endgame Encore",
            year = 2019,
            type = MediaType.MOVIE,
            results = results,
        )
        assertEquals("5743", chosen?.id)
    }

    @Test
    fun prefixFallbackRejectsWrongYear() {
        val results = listOf(result("5743", "Avengers: Endgame", 2019, type = "movie"))
        val chosen = TvdbMatcher.choose(
            itemTitle = "انتقام جویان",
            originalTitle = "Avengers Endgame Encore",
            year = 2026,
            type = MediaType.MOVIE,
            results = results,
        )
        assertNull(chosen)
    }

    @Test
    fun normalizationFoldsLatinDiacritics() {
        val chosen = TvdbMatcher.choose(
            itemTitle = "اشرف تک",
            originalTitle = "Esref Tek",
            year = 2026,
            type = MediaType.SERIES,
            results = listOf(result("500", "Eşref Tek", 2026)),
        )
        assertEquals("500", chosen?.id)
    }

    @Test
    fun normalizationIgnoresPunctuationAndArabicCharacters() {
        assertEquals(
            TvdbMatcher.normalizeTitle("Spider-Man: Brand New Day"),
            TvdbMatcher.normalizeTitle("spider man brand new day"),
        )
        assertEquals(
            TvdbMatcher.normalizeTitle("علي‌رضا"),
            TvdbMatcher.normalizeTitle("علی رضا"),
        )
    }
}
