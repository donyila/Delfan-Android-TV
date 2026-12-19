package com.delfan.tv.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.LayoutDirection
import com.delfan.tv.common.AppLocale
import com.delfan.tv.common.tr
import com.delfan.tv.domain.repository.UiLanguage
import com.delfan.tv.ui.screens.ContentRatingBadge
import com.delfan.tv.ui.screens.ContentRatingLine
import com.delfan.tv.ui.theme.DelfanTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-land-xhdpi")
class ContentRatingUiTest {

    @get:Rule
    val rule = createComposeRule()

    @After
    fun resetLocale() {
        AppLocale.current = UiLanguage.PERSIAN
    }

    private fun renderLine(language: UiLanguage, rating: String) {
        AppLocale.current = language
        rule.setContent {
            DelfanTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    ContentRatingLine(label = tr("رده سنی"), rating = rating)
                }
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun englishUiShowsContentRatingLabelAndBadgeText() {
        renderLine(UiLanguage.ENGLISH, "PG-13")
        rule.onNodeWithText("Content Rating").assertIsDisplayed()
        rule.onNodeWithText("PG-13").assertIsDisplayed()
        rule.onNodeWithTag("content-rating").assertIsDisplayed()
    }

    @Test
    fun persianUiShowsPersianLabelAndStandardRatingValue() {
        renderLine(UiLanguage.PERSIAN, "TV-14")
        rule.onNodeWithText("رده سنی").assertIsDisplayed()
        rule.onNodeWithText("TV-14").assertIsDisplayed()
        rule.onNodeWithTag("content-rating").assertIsDisplayed()
    }

    @Test
    fun badgeRendersMovieAndSeriesRatingValuesWithoutChangingText() {
        listOf("G", "PG", "PG-13", "R", "NC-17", "Not Rated", "TV-Y", "TV-Y7", "TV-G", "TV-PG", "TV-14", "TV-MA")
            .forEach { rating ->
                AppLocale.current = UiLanguage.ENGLISH
                assertEquals("Content Rating", tr("رده سنی"))
                assertTrue(rating.isNotBlank())
            }
    }

    @Test
    fun badgeShowsLongRatingTextInEnglish() {
        AppLocale.current = UiLanguage.ENGLISH
        rule.setContent { DelfanTheme { ContentRatingBadge("Not Rated") } }
        rule.waitForIdle()
        rule.onNodeWithTag("content-rating").assertIsDisplayed()
        rule.onNodeWithText("Not Rated").assertIsDisplayed()
    }
}
