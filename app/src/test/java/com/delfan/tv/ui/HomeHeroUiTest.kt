package com.delfan.tv.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.delfan.tv.data.SampleData
import com.delfan.tv.domain.model.displayTitle
import com.delfan.tv.domain.repository.DataMode
import com.delfan.tv.ui.screens.HeroTitleFontSize
import com.delfan.tv.ui.screens.HomeContentPane
import com.delfan.tv.ui.theme.DelfanTheme
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.delfan.tv.ui.components.TvButton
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
class HomeHeroUiTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun heroStaysCompleteAfterTenDownAndUpScrollCycles() {
        rule.setContent {
            DelfanTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    HomeContentPane(
                        home = SampleData.home,
                        progress = emptyList(),
                        mode = DataMode.SAMPLE,
                    )
                }
            }
        }
        rule.mainClock.advanceTimeBy(600)
        rule.waitForIdle()

        val initial = rule.onNodeWithTag("home-hero").getBoundsInRoot()
        assertTrue("Hero must start at the top, got ${initial.top}", initial.top <= 1.dp)
        assertTrue("Hero must be tall enough, got ${initial.bottom - initial.top}", initial.bottom - initial.top >= 300.dp)

        repeat(10) { cycle ->
            repeat(7) {
                rule.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
                rule.waitForIdle()
            }
            rule.mainClock.advanceTimeBy(100)
            rule.waitForIdle()

            // Scrolling down must really move Home away from the Hero item.
            assertTrue(
                "Cycle $cycle did not scroll down from Hero",
                rule.onAllNodesWithTag("home-hero").fetchSemanticsNodes().isEmpty() ||
                    rule.onNodeWithTag("home-hero").getBoundsInRoot().top < 0.dp,
            )

            repeat(9) {
                rule.onRoot().performKeyInput { pressKey(Key.DirectionUp) }
                rule.waitForIdle()
            }
            rule.mainClock.advanceTimeBy(100)
            rule.waitForIdle()

            val hero = rule.onNodeWithTag("home-hero")
            hero.assertExists()
            val bounds = hero.getBoundsInRoot()
            assertTrue("Cycle $cycle: Hero top moved to ${bounds.top}", bounds.top >= -1.dp)
            assertTrue(
                "Cycle $cycle: Hero height is ${bounds.bottom - bounds.top}, expected at least ${initial.bottom - initial.top}",
                bounds.bottom - bounds.top >= (initial.bottom - initial.top) - 2.dp,
            )
        }
    }


    @Test
    fun allThreeHeroPagesRemainCompleteAfterScrollAndReturn() {
        rule.setContent {
            DelfanTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    HomeContentPane(
                        home = SampleData.home,
                        progress = emptyList(),
                        mode = DataMode.SAMPLE,
                    )
                }
            }
        }
        rule.mainClock.advanceTimeBy(600)
        rule.waitForIdle()
        val initial = rule.onNodeWithTag("home-hero").getBoundsInRoot()

        SampleData.home.hero.take(3).forEachIndexed { index, item ->
            rule.onNode(hasText(item.displayTitle(false).take(28)) and hasClickAction()).performClick()
            rule.mainClock.advanceTimeBy(500)
            rule.waitForIdle()

            repeat(6) {
                rule.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
                rule.waitForIdle()
            }
            repeat(7) {
                rule.onRoot().performKeyInput { pressKey(Key.DirectionUp) }
                rule.waitForIdle()
            }
            rule.mainClock.advanceTimeBy(100)
            rule.waitForIdle()

            val bounds = rule.onNodeWithTag("home-hero").getBoundsInRoot()
            assertTrue("Hero page $index top is ${bounds.top}", bounds.top >= -1.dp)
            assertTrue(
                "Hero page $index height is ${bounds.bottom - bounds.top}",
                bounds.bottom - bounds.top >= (initial.bottom - initial.top) - 2.dp,
            )
        }
    }


    @Test
    fun heroIsCompleteAfterReturningFromDetails() {
        rule.setContent {
            DelfanTheme {
                val nav = rememberNavController()
                var focusKey by remember { mutableStateOf<String?>(null) }
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    NavHost(navController = nav, startDestination = "home") {
                        composable("home") {
                            HomeContentPane(
                                home = SampleData.home,
                                progress = emptyList(),
                                mode = DataMode.SAMPLE,
                                initialFocusKey = focusKey,
                                onFocusKeyChange = { focusKey = it },
                                onOpenItem = { nav.navigate("details") },
                            )
                        }
                        composable("details") {
                            Box(modifier = Modifier.fillMaxSize()) {
                                TvButton(text = "بازگشت", onClick = { nav.popBackStack() })
                            }
                        }
                    }
                }
            }
        }
        rule.mainClock.advanceTimeBy(600)
        rule.waitForIdle()
        val initial = rule.onNodeWithTag("home-hero").getBoundsInRoot()

        repeat(6) {
            rule.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
            rule.waitForIdle()
        }
        repeat(7) {
            rule.onRoot().performKeyInput { pressKey(Key.DirectionUp) }
            rule.waitForIdle()
        }
        rule.waitForIdle()

        rule.onAllNodesWithText("جزئیات بیشتر").onFirst().performClick()
        rule.waitForIdle()
        rule.onAllNodesWithText("بازگشت").onFirst().performClick()
        rule.mainClock.advanceTimeBy(700)
        rule.waitForIdle()

        val bounds = rule.onNodeWithTag("home-hero").getBoundsInRoot()
        assertTrue("Hero top after Details return is ${bounds.top}", bounds.top >= -1.dp)
        assertTrue(
            "Hero height after Details return is ${bounds.bottom - bounds.top}, initial=${initial.bottom - initial.top}, top=${bounds.top}, initialTop=${initial.top}",
            bounds.bottom - bounds.top >= (initial.bottom - initial.top) - 2.dp,
        )
    }

    @Test
    fun heroTitleFontSizeIsReducedAndOtherStylesStayUnchanged() {
        var displayLarge = 0f
        var headlineLarge = 0f
        var headlineMedium = 0f
        var titleLarge = 0f
        rule.setContent {
            DelfanTheme {
                displayLarge = MaterialTheme.typography.displayLarge.fontSize.value
                headlineLarge = MaterialTheme.typography.headlineLarge.fontSize.value
                headlineMedium = MaterialTheme.typography.headlineMedium.fontSize.value
                titleLarge = MaterialTheme.typography.titleLarge.fontSize.value
            }
        }
        rule.waitForIdle()
        assertEquals("Hero title must use 40sp", 40f, HeroTitleFontSize.value, 0.01f)
        val reduction = 1f - HeroTitleFontSize.value / displayLarge
        assertTrue("Hero title must be 15-20% smaller, got $reduction", reduction in 0.15f..0.20f)
        assertEquals("displayLarge must stay 48sp", 48f, displayLarge, 0.01f)
        assertEquals("headlineLarge must stay 36sp", 36f, headlineLarge, 0.01f)
        assertEquals("headlineMedium must stay 28sp", 28f, headlineMedium, 0.01f)
        assertEquals("titleLarge must stay 24sp", 24f, titleLarge, 0.01f)
    }

    @Test
    fun longPersianAndEnglishHeroTitlesRenderCorrectly() {
        val longFa = "عنوان بسیار طولانی فیلم فارسی برای بررسی نمایش چندخطی و برش درست عنوان اصلی در بخش هیرو صفحه اصلی"
        val longEn = "A Very Long English Movie Title That Should Wrap And Ellipsize Correctly Inside The Hero Title Area"
        val baseHero = SampleData.home.hero.first().copy(title = longFa, logoUrl = null)
        var currentHome by mutableStateOf(SampleData.home.copy(hero = listOf(baseHero)))
        rule.setContent {
            DelfanTheme {
                val home = currentHome
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    HomeContentPane(
                        home = home,
                        progress = emptyList(),
                        mode = DataMode.SAMPLE,
                    )
                }
            }
        }
        rule.mainClock.advanceTimeBy(600)
        rule.waitForIdle()
        rule.onNodeWithText(longFa).assertExists()
        val persianBounds = rule.onNodeWithTag("home-hero").getBoundsInRoot()
        assertTrue("Hero must keep its height", persianBounds.bottom - persianBounds.top >= 300.dp)
        rule.onNode(hasClickAction() and hasText("جزئیات بیشتر")).assertExists()

        // English title layout uses the same reduced Hero style.
        rule.runOnIdle {
            currentHome = SampleData.home.copy(hero = listOf(baseHero.copy(id = "m-hero-en", title = longEn)))
        }
        rule.mainClock.advanceTimeBy(300)
        rule.waitForIdle()
        rule.onNodeWithText(longEn).assertExists()
        val englishBounds = rule.onNodeWithTag("home-hero").getBoundsInRoot()
        assertEquals(persianBounds.top.value, englishBounds.top.value, 0.5f)
        assertEquals(
            (persianBounds.bottom - persianBounds.top).value,
            (englishBounds.bottom - englishBounds.top).value,
            0.5f,
        )
    }

    @Test
    fun heroIsRestoredAtTopWhenFocusKeyIsHero() {
        rule.setContent {
            DelfanTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    HomeContentPane(
                        home = SampleData.home,
                        progress = emptyList(),
                        mode = DataMode.SAMPLE,
                        initialFocusKey = "hero",
                    )
                }
            }
        }
        rule.mainClock.advanceTimeBy(600)
        rule.waitForIdle()
        val bounds = rule.onNodeWithTag("home-hero").getBoundsInRoot()
        assertTrue("Restored Hero top is ${bounds.top}", bounds.top >= -1.dp)
    }
}
