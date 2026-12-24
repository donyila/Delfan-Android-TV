package com.delfan.tv.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import com.delfan.tv.common.AppLocale
import com.delfan.tv.domain.repository.DataMode
import com.delfan.tv.domain.repository.UiLanguage
import com.delfan.tv.navigation.Routes
import com.delfan.tv.ui.theme.DelfanTheme
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-land-xhdpi")
class SidebarBrandRemovalUiTest {

    @get:Rule
    val rule = createComposeRule()

    @After
    fun resetLocale() {
        AppLocale.current = UiLanguage.PERSIAN
    }

    private fun render(language: UiLanguage, mode: DataMode) {
        AppLocale.current = language
        rule.setContent {
            DelfanTheme {
                DelfanShell(
                    uiLanguage = language,
                    showRail = true,
                    rail = {
                        DelfanRail(
                            currentRoute = Routes.HOME,
                            mode = mode,
                            onNavigate = {},
                        )
                    },
                    content = { Box(Modifier.fillMaxSize()) },
                )
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun persianRailRemovesBrandTextAndKeepsLogoAndMenuItems() {
        render(UiLanguage.PERSIAN, DataMode.REMOTE)

        rule.onNodeWithContentDescription("دلفان").assertExists()
        rule.onNodeWithContentDescription("خانه").assertExists()
        rule.onNodeWithContentDescription("تنظیمات").assertExists()
        rule.onNodeWithText("دلفان").assertDoesNotExist()
        rule.onNodeWithText("Delfan").assertDoesNotExist()
    }

    @Test
    fun englishRailRemovesBrandTextAndKeepsLogoAndMenuItems() {
        render(UiLanguage.ENGLISH, DataMode.REMOTE)

        rule.onNodeWithContentDescription("Delfan").assertExists()
        rule.onNodeWithContentDescription("Home").assertExists()
        rule.onNodeWithContentDescription("Settings").assertExists()
        rule.onNodeWithText("Delfan").assertDoesNotExist()
        rule.onNodeWithText("دلفان").assertDoesNotExist()
    }

    @Test
    fun sampleModeRailRemovesSampleStatusText() {
        render(UiLanguage.PERSIAN, DataMode.SAMPLE)

        rule.onNodeWithContentDescription("تنظیمات").assertExists()
        rule.onNodeWithText("نمونه").assertDoesNotExist()
        rule.onNodeWithText("Sample").assertDoesNotExist()
    }
}
