package com.delfan.tv.common

import android.content.Context
import com.delfan.tv.data.LocalSettingsRepository
import com.delfan.tv.data.SampleDelfanRepository
import com.delfan.tv.domain.model.Genre
import com.delfan.tv.domain.repository.UiLanguage
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GenreCountryLocalizationTest {

    @After
    fun resetLocale() {
        AppLocale.current = UiLanguage.PERSIAN
    }

    @Test
    fun persianGenreStaysPersianInPersianUiAndBecomesEnglishInEnglishUi() {
        val genre = Genre("drama", "درام")
        assertEquals("درام", displayGenreName(genre, UiLanguage.PERSIAN))
        assertEquals("Drama", displayGenreName(genre, UiLanguage.ENGLISH))
        // The genre id is never changed by display translation.
        assertEquals("drama", genre.id)
    }

    @Test
    fun commonDelfanAndTvdbGenresAreCovered() {
        val samples = mapOf(
            "اکشن" to "Action",
            "ماجراجویی" to "Adventure",
            "انیمیشن" to "Animation",
            "زندگی نامه" to "Biography",
            "کمدی" to "Comedy",
            "جنایی" to "Crime",
            "مستند" to "Documentary",
            "درام" to "Drama",
            "خانوادگی" to "Family",
            "فانتزی" to "Fantasy",
            "تاریخی" to "History",
            "ترسناک" to "Horror",
            "موزیکال" to "Music",
            "معمایی" to "Mystery",
            "عاشقانه" to "Romance",
            "علمی-تخیلی" to "Science Fiction",
            "هیجان انگیز" to "Thriller",
            "جنگی" to "War",
            "وسترن" to "Western",
            "ورزشی" to "Sport",
            "کودک و نوجوان" to "Kids",
            "واقع‌نما" to "Reality",
            "تلویزیونی" to "TV Movie",
        )
        samples.forEach { (fa, en) ->
            assertEquals(en, localizeGenreName(fa, UiLanguage.ENGLISH))
            assertEquals(fa, localizeGenreName(fa, UiLanguage.PERSIAN))
        }
        // English TVDB genres are translated for Persian UI too.
        assertEquals("درام", localizeGenreName("Drama", UiLanguage.PERSIAN))
        assertEquals("Drama", localizeGenreName("Drama", UiLanguage.ENGLISH))
    }

    @Test
    fun unknownGenresNeverCrashAndNeverShowPersianInEnglishUi() {
        assertEquals("ژانر ناشناخته", localizeGenreName("ژانر ناشناخته", UiLanguage.PERSIAN))
        val englishUnknown = localizeGenreName("ژانر ناشناخته", UiLanguage.ENGLISH)
        assertTrue("Persian must not leak into English UI: $englishUnknown", !OverviewSelection.containsPersian(englishUnknown))
        assertEquals("Other", englishUnknown)
        assertEquals("Documentary Short", localizeGenreName("Documentary Short", UiLanguage.ENGLISH))
        assertEquals("", localizeGenreName("   ", UiLanguage.ENGLISH))
    }

    @Test
    fun persianCountryBecomesEnglishInEnglishUiAndBackInPersianUi() {
        assertEquals("Iran", localizeCountryName("ایران", UiLanguage.ENGLISH))
        assertEquals("United States", localizeCountryName("آمریکا", UiLanguage.ENGLISH))
        assertEquals("United Kingdom", localizeCountryName("انگلستان", UiLanguage.ENGLISH))
        assertEquals("France", localizeCountryName("فرانسه", UiLanguage.ENGLISH))
        assertEquals("Germany", localizeCountryName("آلمان", UiLanguage.ENGLISH))
        assertEquals("South Korea", localizeCountryName("کره جنوبی", UiLanguage.ENGLISH))
        assertEquals("ایران", localizeCountryName("Iran", UiLanguage.PERSIAN))
        assertEquals("آمریکا", localizeCountryName("United States", UiLanguage.PERSIAN))
        assertEquals("انگلستان", localizeCountryName("UK", UiLanguage.PERSIAN))
        assertEquals("ایران", localizeCountryName("ایران", UiLanguage.PERSIAN))
    }

    @Test
    fun countryAliasesCanonicalizeAndMultipleCountriesAreHandled() {
        assertEquals("United States", localizeCountryName("USA", UiLanguage.ENGLISH))
        assertEquals("United States", localizeCountryName("United States of America", UiLanguage.ENGLISH))
        assertEquals("United Kingdom", localizeCountryName("Great Britain", UiLanguage.ENGLISH))
        assertEquals("آمریکا", localizeCountryName("United States of America", UiLanguage.PERSIAN))
        val countries = listOf("ایران", "آمریکا", "United States", "ترکیه", "Japan")
            .map { localizeCountryName(it, UiLanguage.ENGLISH) }
            .distinct()
        assertEquals(listOf("Iran", "United States", "Turkey", "Japan"), countries)
        val persian = listOf("Iran", "United States", "USA", "ایران", "France")
            .map { localizeCountryName(it, UiLanguage.PERSIAN) }
            .distinct()
        assertEquals(listOf("ایران", "آمریکا", "فرانسه"), persian)
    }

    @Test
    fun unknownOrInvalidCountryDoesNotCrash() {
        assertEquals("Atlantis", localizeCountryName("Atlantis", UiLanguage.ENGLISH))
        assertEquals("Atlantis", localizeCountryName("Atlantis", UiLanguage.PERSIAN))
        assertEquals("", localizeCountryName("   ", UiLanguage.ENGLISH))
        assertEquals("", localizeCountryName("", UiLanguage.PERSIAN))
    }

    @Test
    fun showEnglishTitlesSettingDoesNotAffectGenreOrCountryLanguage() {
        val context = RuntimeEnvironment.getApplication() as Context
        context.getSharedPreferences("delfan_tv_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        val settings = LocalSettingsRepository(context)
        val genre = Genre("action", "اکشن")

        // Persian UI with English titles on keeps Persian genre and country.
        settings.setUiLanguage(UiLanguage.PERSIAN)
        settings.setShowEnglishTitles(true)
        assertEquals("اکشن", displayGenreName(genre, settings.uiLanguage.value))
        assertEquals("ایران", localizeCountryName("ایران", settings.uiLanguage.value))

        // English UI with English titles off keeps English genre and country.
        settings.setUiLanguage(UiLanguage.ENGLISH)
        settings.setShowEnglishTitles(false)
        assertEquals("Action", displayGenreName(genre, settings.uiLanguage.value))
        assertEquals("Iran", localizeCountryName("ایران", settings.uiLanguage.value))
    }

    @Test
    fun genreFilterStillUsesOriginalGenreIdWhenUiIsEnglish() = runBlocking {
        AppLocale.current = UiLanguage.ENGLISH
        val repo = SampleDelfanRepository()
        val actionGenre = repo.genres().first { it.id == "action" }
        assertEquals("Action", displayGenreName(actionGenre, UiLanguage.ENGLISH))
        val filtered = repo.byGenre("action")
        assertTrue(filtered.isNotEmpty())
        assertTrue(filtered.all { "action" in it.genres })

        val dramaGenre = repo.genres().first { it.id == "drama" }
        assertEquals("Drama", displayGenreName(dramaGenre, UiLanguage.ENGLISH))
        val dramaItems = repo.byGenre("drama")
        assertTrue(dramaItems.isNotEmpty())
        assertTrue(dramaItems.all { "drama" in it.genres })
    }
}
