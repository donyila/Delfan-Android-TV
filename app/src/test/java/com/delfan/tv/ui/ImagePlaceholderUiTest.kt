package com.delfan.tv.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import com.delfan.tv.domain.model.MediaItem
import com.delfan.tv.domain.model.MediaType
import com.delfan.tv.ui.components.BackdropArt
import com.delfan.tv.ui.components.PosterArt
import com.delfan.tv.ui.theme.DelfanTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Placeholder must appear when no image URL exists or all candidates fail. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-land-xhdpi")
class ImagePlaceholderUiTest {

    @get:Rule
    val rule = createComposeRule()

    private fun item(poster: String?, backdrop: String?) = MediaItem(
        id = "placeholder-1",
        title = "عنوان آزمایشی",
        type = MediaType.MOVIE,
        year = 2026,
        posterUrl = poster,
        delfanPosterUrl = poster,
        artworkUrl = backdrop,
        delfanArtworkUrl = backdrop,
        isSample = false,
    )

    @Test
    fun posterShowsInitialPlaceholderWhenNoUrlExists() {
        rule.setContent {
            DelfanTheme {
                PosterArt(item = item(null, null), title = "عنوان آزمایشی")
            }
        }
        rule.waitForIdle()
        assertTrue(rule.onAllNodesWithText("ع").fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun posterShowsInitialPlaceholderAfterAllCandidatesFail() {
        rule.setContent {
            DelfanTheme {
                PosterArt(
                    item = item("http://127.0.0.1:1/missing-poster.jpg", null),
                    title = "عنوان آزمایشی",
                )
            }
        }
        rule.waitUntil(timeoutMillis = 15_000) {
            rule.onAllNodesWithText("ع").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun backdropKeepsPlaceholderAndDoesNotCrashWhenAllCandidatesFail() {
        rule.setContent {
            DelfanTheme {
                BackdropArt(
                    item = item("http://127.0.0.1:1/missing-poster.jpg", "http://127.0.0.1:1/missing-art.jpg"),
                    title = "عنوان آزمایشی",
                )
            }
        }
        rule.waitUntil(timeoutMillis = 15_000) {
            runCatching { rule.onNodeWithTag("backdrop-art").assertExists() }.isSuccess &&
                rule.onAllNodesWithText("ع").fetchSemanticsNodes().isEmpty()
        }
        rule.onNodeWithTag("backdrop-art").assertExists()
    }
}
