package com.delfan.tv.ui

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.delfan.tv.DelfanTvApplication
import com.delfan.tv.common.AppLocale
import com.delfan.tv.data.SampleData
import com.delfan.tv.domain.repository.DataMode
import com.delfan.tv.domain.repository.UiLanguage
import com.delfan.tv.ui.screens.AccountScreen
import com.delfan.tv.ui.screens.CatalogKind
import com.delfan.tv.ui.screens.CatalogScreen
import com.delfan.tv.ui.screens.CollectionsScreen
import com.delfan.tv.ui.screens.DetailsScreen
import com.delfan.tv.ui.screens.FavoritesScreen
import com.delfan.tv.ui.screens.GenresScreen
import com.delfan.tv.ui.screens.HomeContentPane
import com.delfan.tv.ui.screens.LastViewedScreen
import com.delfan.tv.ui.screens.SearchScreen
import com.delfan.tv.ui.screens.ScreenBottomSpacing
import com.delfan.tv.ui.screens.SettingsScreen
import com.delfan.tv.ui.screens.SupportScreen
import com.delfan.tv.ui.theme.DelfanTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-land-xhdpi")
class PageBottomSpacingUiTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var app: DelfanTvApplication

    @Before
    fun setUp() {
        app = RuntimeEnvironment.getApplication() as DelfanTvApplication
        app.getSharedPreferences("delfan_tv_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        app.container.settings.setDataMode(DataMode.SAMPLE)
        app.container.settings.setUiLanguage(UiLanguage.ENGLISH)
        AppLocale.current = UiLanguage.ENGLISH
        app.container.settings.clearFavorites()
        app.container.settings.clearProgress()
        app.container.settings.clearLastViewed()
    }

    @After
    fun tearDown() {
        AppLocale.current = UiLanguage.PERSIAN
    }

    private fun settle(ms: Long = 700) {
        rule.mainClock.advanceTimeBy(ms)
        rule.waitForIdle()
    }

    private fun render(block: @androidx.compose.runtime.Composable () -> Unit) {
        rule.setContent {
            DelfanTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    block()
                }
            }
        }
        settle()
    }

    private fun focusedDescriptions(): List<String> {
        val nodes = rule.onAllNodes(isFocused()).fetchSemanticsNodes()
        if (nodes.isEmpty()) return emptyList()
        return nodes.first().config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
    }

    private fun pressUntilFocused(expected: String, key: Key, maxPresses: Int) {
        repeat(maxPresses) {
            if (expected in focusedDescriptions()) return
            rule.onRoot().performKeyInput { pressKey(key) }
            rule.waitForIdle()
        }
    }

    private fun assertBottomInset(tag: String) {
        val bounds = rule.onNodeWithTag(tag).getBoundsInRoot()
        assertTrue("$tag top clipped: ${bounds.top}", bounds.top >= -1.dp)
        assertTrue("$tag bottom clips outside 540dp: ${bounds.bottom}", bounds.bottom <= 540.dp)
        assertTrue(
            "$tag bottom is too close to the screen edge: ${bounds.bottom}, expected at most ${540.dp - 12.dp}",
            bounds.bottom <= 540.dp - 12.dp,
        )
        assertTrue("$tag left clips: ${bounds.left}", bounds.left >= -1.dp)
        assertTrue("$tag right clips at 960dp: ${bounds.right}", bounds.right <= 961.dp)
    }

    @Test
    fun screenBottomSpacingIsSmallAndConsistent() {
        assertEquals(16f, ScreenBottomSpacing.value, 0.01f)
        assertTrue("Bottom spacing must be 12-16dp", ScreenBottomSpacing.value in 12f..16f)
    }

    @Test
    fun homeLastRowHasBottomSpacing() {
        render {
            HomeContentPane(
                home = SampleData.home,
                progress = emptyList(),
                mode = DataMode.SAMPLE,
            )
        }
        val lastRow = SampleData.home.rows.last()
        rule.onNodeWithTag("home-list").performScrollToIndex(SampleData.home.rows.size)
        settle(150)
        assertBottomInset("home-row-${lastRow.id}")
    }

    @Test
    fun homeLastItemIsReachableByDpadWithoutClipping() {
        val rows = SampleData.home.rows
        val lastRow = rows.last()
        val lastItems = lastRow.items.dropLast(1) + lastRow.items.last().copy(
            id = "last-home-item",
            title = "LAST HOME ITEM",
        )
        val home = SampleData.home.copy(
            rows = rows.dropLast(1) + lastRow.copy(items = lastItems),
        )
        render {
            HomeContentPane(
                home = home,
                progress = emptyList(),
                mode = DataMode.SAMPLE,
            )
        }
        repeat(20) {
            rule.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
            rule.waitForIdle()
        }
        pressUntilFocused("LAST HOME ITEM", Key.DirectionRight, 14)
        settle(150)
        val focused = rule.onNode(isFocused())
        val bounds = focused.getBoundsInRoot()
        assertTrue("Focused Home item top clipped: ${bounds.top}", bounds.top >= -1.dp)
        assertTrue("Focused Home item bottom clipped: ${bounds.bottom}", bounds.bottom <= 540.dp)
        assertTrue(
            "Focused Home item must not touch the bottom edge: ${bounds.bottom}",
            bounds.bottom <= 540.dp - 8.dp,
        )
        val descriptions = focusedDescriptions()
        assertTrue(
            "Last Home item should be reachable by D-pad; focused=${descriptions.joinToString()}",
            descriptions.any { it == "LAST HOME ITEM" },
        )
    }

    @Test
    fun moviesLastItemHasBottomSpacing() {
        val items = catalogItems(60)
        render {
            CatalogScreen(
                container = app.container,
                title = "Movies",
                kind = CatalogKind.MOVIES,
                itemsOverride = items,
                onOpenItem = {},
            )
        }
        rule.onNodeWithTag("catalog-grid").performScrollToIndex(items.size)
        settle(200)
        assertBottomInset("catalog-item-movie-60")
    }

    @Test
    fun seriesLastItemHasBottomSpacing() {
        val items = catalogItems(60).map { it.copy(type = com.delfan.tv.domain.model.MediaType.SERIES) }
        render {
            CatalogScreen(
                container = app.container,
                title = "Series",
                kind = CatalogKind.SERIES,
                itemsOverride = items,
                onOpenItem = {},
            )
        }
        rule.onNodeWithTag("catalog-grid").performScrollToIndex(items.size)
        settle(200)
        assertBottomInset("catalog-item-movie-60")
    }

    @Test
    fun moviesLastItemIsReachableByDpadWithoutClipping() {
        val items = catalogItems(60)
        render {
            CatalogScreen(
                container = app.container,
                title = "Movies",
                kind = CatalogKind.MOVIES,
                itemsOverride = items,
                onOpenItem = {},
            )
        }
        rule.onNodeWithContentDescription("Movie 1").performSemanticsAction(SemanticsActions.RequestFocus)
        rule.waitForIdle()
        repeat(12) {
            rule.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
            rule.waitForIdle()
        }
        pressUntilFocused("Movie 60", Key.DirectionRight, 14)
        settle(150)
        val focused = rule.onNode(isFocused())
        val bounds = focused.getBoundsInRoot()
        assertTrue("Focused movie top clipped: ${bounds.top}", bounds.top >= -1.dp)
        assertTrue("Focused movie bottom clipped: ${bounds.bottom}", bounds.bottom <= 540.dp)
        assertTrue("Focused movie must not touch the bottom edge: ${bounds.bottom}", bounds.bottom <= 540.dp - 8.dp)
        val descriptions = focusedDescriptions()
        assertTrue(
            "Last movie should be reachable by D-pad; focused=${descriptions.joinToString()}",
            descriptions.any { it == "Movie 60" },
        )
    }

    @Test
    fun favoriteGridLastItemHasBottomSpacing() {
        val all = SampleData.movies + SampleData.series
        all.forEach { app.container.settings.toggleFavorite(it.id) }
        render {
            FavoritesScreen(container = app.container, onOpenItem = {})
        }
        settle(500)
        val favoriteIds = app.container.settings.favorites.value.toList()
        val lastId = favoriteIds.last()
        rule.onNodeWithTag("favorites-grid").performScrollToIndex(all.lastIndex)
        settle(150)
        assertBottomInset("favorite-item-$lastId")
    }

    @Test
    fun lastViewedGridLastItemHasBottomSpacing() {
        val all = SampleData.movies + SampleData.series
        all.forEach { item ->
            app.container.settings.recordLastViewed(item.id, item.title, item.type, item.posterUrl)
        }
        render {
            LastViewedScreen(
                container = app.container,
                onOpenItem = {},
                onPlay = { _, _, _ -> },
            )
        }
        settle(500)
        val entries = app.container.settings.lastViewed.value
        val lastId = entries.last().mediaId
        rule.onNodeWithTag("last-viewed-grid").performScrollToIndex(all.lastIndex)
        settle(150)
        assertBottomInset("last-viewed-item-$lastId")
    }

    @Test
    fun genresLastItemHasBottomSpacing() {
        render {
            GenresScreen(container = app.container, onOpenGenre = {})
        }
        settle(400)
        val last = SampleData.genres.last()
        rule.onNodeWithTag("genres-grid").performScrollToIndex(SampleData.genres.size)
        settle(150)
        assertBottomInset("genre-item-${last.id}")
    }

    @Test
    fun collectionsLastItemHasBottomSpacing() {
        render {
            CollectionsScreen(container = app.container, onOpenCollection = {})
        }
        settle(600)
        val last = SampleData.collections.last()
        rule.onNodeWithTag("collections-grid").performScrollToIndex(SampleData.collections.size)
        settle(150)
        assertBottomInset("collection-item-${last.id}")
    }

    @Test
    fun searchSettingsAccountAndSupportShareConsistentBottomInset() {
        var screen by mutableStateOf(0)
        render {
            when (screen) {
                0 -> SearchScreen(container = app.container, onOpenItem = {})
                1 -> SettingsScreen(settings = app.container.settings, container = app.container)
                2 -> AccountScreen(
                    container = app.container,
                    onLogin = {},
                    onPlay = { _, _, _ -> },
                    onOpenItem = {},
                )
                else -> SupportScreen(container = app.container)
            }
        }
        val searchBounds = rule.onNodeWithTag("search-screen").getBoundsInRoot()
        assertEquals("search-screen bottom inset mismatch", 524f, searchBounds.bottom.value, 2f)

        rule.runOnIdle { screen = 1 }
        settle(500)
        // Scroll to the last Settings card and ensure it ends above the bottom inset.
        rule.onNodeWithTag("settings-about-card").performScrollTo()
        settle(200)
        assertBottomInset("settings-about-card")

        rule.runOnIdle { screen = 2 }
        settle(500)
        assertBottomInset("account-card")

        rule.runOnIdle { screen = 3 }
        settle(500)
        assertBottomInset("support-bottom-text")
    }

    @Test
    fun detailsRelatedContentKeepsBottomSpacing() {
        render {
            DetailsScreen(
                mediaId = "m1",
                container = app.container,
                onBack = {},
                onPlay = { _, _, _ -> },
                onOpenItem = {},
            )
        }
        rule.onNodeWithTag("details-list").performScrollToIndex(3)
        settle(300)
        assertBottomInset("details-related")
    }

    private fun catalogItems(count: Int) = (1..count).map { index ->
        SampleData.movies[(index - 1) % SampleData.movies.size].copy(
            id = "movie-$index",
            title = "Movie $index",
            originalTitle = "Movie $index",
        )
    }
}
