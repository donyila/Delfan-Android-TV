package com.delfan.tv.common

import com.delfan.tv.domain.model.MediaItem
import com.delfan.tv.domain.model.MediaType
import com.delfan.tv.domain.repository.UiLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverviewSelectionTest {

    private fun item(
        description: String = "خلاصه فارسی دلفان",
        tvdbOverview: String? = null,
    ) = MediaItem(
        id = "m1",
        title = "شب‌های تهران",
        type = MediaType.MOVIE,
        year = 2024,
        description = description,
        tvdbOverview = tvdbOverview,
        isSample = false,
    )

    @Test
    fun englishUiUsesEnglishTvdbOverview() {
        val result = OverviewSelection.forLanguage(
            item(tvdbOverview = "A night driver meets a mysterious passenger."),
            UiLanguage.ENGLISH,
        )
        assertEquals("A night driver meets a mysterious passenger.", result)
    }

    @Test
    fun englishUiNeverShowsPersianOverviewOrPersianDelfanDescription() {
        val result = OverviewSelection.forLanguage(
            item(
                description = "یک راننده شب‌کار در تهران با یک مسافر مرموز روبه‌رو می‌شود.",
                tvdbOverview = "خلاصه فارسی از TVDB",
            ),
            UiLanguage.ENGLISH,
        )
        assertEquals("", result)
        assertFalse(OverviewSelection.containsPersian(result) && result.isNotEmpty())
    }

    @Test
    fun englishUiFallsBackToNonPersianDescriptionWhenTvdbIsMissing() {
        val result = OverviewSelection.forLanguage(
            item(description = "An English fallback description.", tvdbOverview = null),
            UiLanguage.ENGLISH,
        )
        assertEquals("An English fallback description.", result)
    }

    @Test
    fun persianUiKeepsDelfanPersianDescription() {
        val result = OverviewSelection.forLanguage(
            item(
                description = "خلاصه فارسی دلفان",
                tvdbOverview = "A night driver meets a mysterious passenger.",
            ),
            UiLanguage.PERSIAN,
        )
        assertEquals("خلاصه فارسی دلفان", result)
    }

    @Test
    fun persianUiFallsBackToTvdbOverviewOnlyWhenDescriptionIsBlank() {
        val result = OverviewSelection.forLanguage(
            item(description = "", tvdbOverview = "TVDB overview"),
            UiLanguage.PERSIAN,
        )
        assertEquals("TVDB overview", result)
    }

    @Test
    fun episodeDescriptionFollowsSelectedLanguage() {
        assertEquals(
            "English episode plot.",
            OverviewSelection.episodeDescription(
                delfanDescription = "توضیح فارسی قسمت",
                tvdbOverview = "English episode plot.",
                language = UiLanguage.ENGLISH,
            ),
        )
        assertEquals(
            "",
            OverviewSelection.episodeDescription(
                delfanDescription = "توضیح فارسی قسمت",
                tvdbOverview = null,
                language = UiLanguage.ENGLISH,
            ),
        )
        assertEquals(
            "توضیح فارسی قسمت",
            OverviewSelection.episodeDescription(
                delfanDescription = "توضیح فارسی قسمت",
                tvdbOverview = "English episode plot.",
                language = UiLanguage.PERSIAN,
            ),
        )
    }

    @Test
    fun detectsPersianScript() {
        assertTrue(OverviewSelection.containsPersian("خلاصه فارسی"))
        assertFalse(OverviewSelection.containsPersian("English overview only"))
        assertFalse(OverviewSelection.containsPersian(null))
    }
}
