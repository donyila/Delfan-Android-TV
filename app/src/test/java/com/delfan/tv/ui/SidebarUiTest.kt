package com.delfan.tv.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import com.delfan.tv.domain.repository.DataMode
import com.delfan.tv.navigation.Routes
import com.delfan.tv.ui.theme.DelfanTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-land-xhdpi")
class SidebarUiTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun settingsIsVisibleAndSelectableWithDpadOnTvHeightSidebar() {
        var navigated: String? = null
        rule.setContent {
            DelfanTheme {
                DelfanRail(
                    currentRoute = Routes.HOME,
                    mode = DataMode.SAMPLE,
                    onNavigate = { navigated = it },
                )
            }
        }

        val settings = rule.onNodeWithContentDescription("تنظیمات")
        settings.assertIsDisplayed()
        settings.performSemanticsAction(SemanticsActions.RequestFocus)
        rule.waitForIdle()
        settings.assertIsFocused()
        settings.performKeyInput { pressKey(Key.Enter) }
        rule.waitForIdle()
        assertEquals(Routes.SETTINGS, navigated)
    }

    @Test
    fun settingsRemainsVisibleOnEveryTopLevelPage() {
        var route by mutableStateOf(Routes.HOME)
        rule.setContent {
            DelfanTheme {
                DelfanRail(
                    currentRoute = route,
                    mode = DataMode.SAMPLE,
                    onNavigate = {},
                )
            }
        }
        listOf(Routes.HOME, Routes.MOVIES, Routes.SERIES, Routes.SEARCH, Routes.GENRES, Routes.SETTINGS)
            .forEach { target ->
                rule.runOnIdle { route = target }
                rule.waitForIdle()
                rule.onNodeWithContentDescription("تنظیمات").assertIsDisplayed()
            }
    }
}
