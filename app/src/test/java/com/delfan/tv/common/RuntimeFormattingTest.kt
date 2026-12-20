package com.delfan.tv.common

import com.delfan.tv.domain.repository.UiLanguage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RuntimeFormattingTest {

    @After
    fun resetLocale() {
        AppLocale.current = UiLanguage.PERSIAN
    }

    @Test
    fun thirtyOneMinutesPersianAndEnglish() {
        AppLocale.current = UiLanguage.PERSIAN
        assertEquals("۳۱ دقیقه", formatMinutes(31))
        AppLocale.current = UiLanguage.ENGLISH
        assertEquals("31 minutes", formatMinutes(31))
    }

    @Test
    fun sixtyMinutesPersianAndEnglish() {
        AppLocale.current = UiLanguage.PERSIAN
        assertEquals("۱ ساعت", formatMinutes(60))
        AppLocale.current = UiLanguage.ENGLISH
        assertEquals("1 hour", formatMinutes(60))
    }

    @Test
    fun ninetyOneMinutesPersianAndEnglish() {
        AppLocale.current = UiLanguage.PERSIAN
        assertEquals("۱ ساعت و ۳۱ دقیقه", formatMinutes(91))
        AppLocale.current = UiLanguage.ENGLISH
        assertEquals("1 hour 31 minutes", formatMinutes(91))
    }

    @Test
    fun oneTwentyMinutesPersianAndEnglish() {
        AppLocale.current = UiLanguage.PERSIAN
        assertEquals("۲ ساعت", formatMinutes(120))
        AppLocale.current = UiLanguage.ENGLISH
        assertEquals("2 hours", formatMinutes(120))
    }

    @Test
    fun oneFiftyMinutesPersianAndEnglish() {
        AppLocale.current = UiLanguage.PERSIAN
        assertEquals("۲ ساعت و ۳۰ دقیقه", formatMinutes(150))
        AppLocale.current = UiLanguage.ENGLISH
        assertEquals("2 hours 30 minutes", formatMinutes(150))
    }

    @Test
    fun singularAndPluralEnglish() {
        AppLocale.current = UiLanguage.ENGLISH
        assertEquals("1 minute", formatMinutes(1))
        assertEquals("2 minutes", formatMinutes(2))
        assertEquals("1 hour", formatMinutes(60))
        assertEquals("2 hours", formatMinutes(120))
        assertEquals("1 hour 1 minute", formatMinutes(61))
    }

    @Test
    fun nullZeroAndInvalidReturnEmpty() {
        AppLocale.current = UiLanguage.ENGLISH
        assertEquals("", formatMinutes(null))
        assertEquals("", formatMinutes(0))
        assertEquals("", formatMinutes(-5))
    }

    @Test
    fun localeIndependentOfShowEnglishTitles() {
        // formatMinutes depends only on AppLocale, not settings.
        AppLocale.current = UiLanguage.ENGLISH
        assertEquals("31 minutes", formatMinutes(31))
        AppLocale.current = UiLanguage.PERSIAN
        assertEquals("۳۱ دقیقه", formatMinutes(31))
    }

    @Test
    fun aliasesMatch() {
        AppLocale.current = UiLanguage.ENGLISH
        assertEquals(formatMinutes(91), formatRuntime(91))
        assertEquals(formatMinutes(91), formatDuration(91))
    }
}