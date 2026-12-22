package com.delfan.tv.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.delfan.tv.domain.model.MediaAvailability
import com.delfan.tv.domain.repository.UiLanguage
import com.delfan.tv.ui.screens.AvailabilityTags
import com.delfan.tv.ui.theme.DelfanTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-land-xhdpi")
class AvailabilityUiTest {

    @get:Rule
    val rule = createComposeRule()

    private fun render(availability: MediaAvailability, language: UiLanguage) {
        rule.setContent {
            DelfanTheme {
                AvailabilityTags(availability = availability, language = language)
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun persianBothShowsDubbingAndSubtitleTags() {
        render(MediaAvailability.BOTH, UiLanguage.PERSIAN)
        rule.onNodeWithText("دوبله").assertExists()
        rule.onNodeWithText("زیرنویس").assertExists()
        rule.onNodeWithTag("details-availability-dubbed").assertExists()
        rule.onNodeWithTag("details-availability-subtitled").assertExists()
    }

    @Test
    fun englishBothShowsDubbedAndSubtitledTags() {
        render(MediaAvailability.BOTH, UiLanguage.ENGLISH)
        rule.onNodeWithText("Dubbed").assertExists()
        rule.onNodeWithText("Subtitled").assertExists()
        rule.onNodeWithTag("details-availability-dubbed").assertExists()
        rule.onNodeWithTag("details-availability-subtitled").assertExists()
    }

    @Test
    fun dubbingOnlyShowsOnlyDubbedTag() {
        render(MediaAvailability.DUBBED, UiLanguage.ENGLISH)
        rule.onNodeWithText("Dubbed").assertExists()
        rule.onNodeWithTag("details-availability-subtitled").assertDoesNotExist()
    }

    @Test
    fun subtitledOnlyShowsOnlySubtitleTag() {
        render(MediaAvailability.SUBTITLED, UiLanguage.PERSIAN)
        rule.onNodeWithText("زیرنویس").assertExists()
        rule.onNodeWithTag("details-availability-dubbed").assertDoesNotExist()
    }

    @Test
    fun noneShowsNoIndicators() {
        render(MediaAvailability.NONE, UiLanguage.ENGLISH)
        rule.onNodeWithTag("details-availability-dubbed").assertDoesNotExist()
        rule.onNodeWithTag("details-availability-subtitled").assertDoesNotExist()
        rule.onNodeWithText("Dubbed").assertDoesNotExist()
        rule.onNodeWithText("Subtitled").assertDoesNotExist()
    }
}
