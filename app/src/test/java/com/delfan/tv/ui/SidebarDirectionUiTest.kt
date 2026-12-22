package com.delfan.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.delfan.tv.common.AppLocale
import com.delfan.tv.domain.repository.DataMode
import com.delfan.tv.domain.repository.UiLanguage
import com.delfan.tv.navigation.Routes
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
class SidebarDirectionUiTest {

    @get:Rule
    val rule = createComposeRule()

    @After
    fun resetLocale() {
        AppLocale.current = UiLanguage.PERSIAN
    }

    @Test
    fun persianPutsRailOnRightAndEnglishPutsRailOnLeftImmediately() {
        var language by mutableStateOf(UiLanguage.PERSIAN)
        var contentDirection: LayoutDirection? = null
        rule.setContent {
            DelfanTheme {
                DelfanShell(
                    uiLanguage = language,
                    showRail = true,
                    rail = {
                        Box(
                            modifier = Modifier
                                .width(92.dp)
                                .fillMaxHeight()
                                .background(Color.Black)
                                .testTag("fake-rail"),
                        )
                    },
                    content = {
                        contentDirection = LocalLayoutDirection.current
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.DarkGray)
                                .testTag("fake-content"),
                        )
                    },
                )
            }
        }
        rule.waitForIdle()

        val faRail = rule.onNodeWithTag("fake-rail").getBoundsInRoot()
        val faContent = rule.onNodeWithTag("fake-content").getBoundsInRoot()
        assertTrue("Persian rail must be on the right: rail=$faRail content=$faContent", faRail.left >= faContent.right - 1.dp)
        assertEquals(LayoutDirection.Rtl, contentDirection)

        rule.runOnIdle { language = UiLanguage.ENGLISH }
        rule.waitForIdle()

        val enRail = rule.onNodeWithTag("fake-rail").getBoundsInRoot()
        val enContent = rule.onNodeWithTag("fake-content").getBoundsInRoot()
        assertTrue("English rail must be on the left: rail=$enRail content=$enContent", enRail.right <= enContent.left + 1.dp)
        assertEquals(LayoutDirection.Ltr, contentDirection)
    }

    @Test
    fun englishSidebarKeepsDpadFocusAndSelection() {
        AppLocale.current = UiLanguage.ENGLISH
        var navigated: String? = null
        rule.setContent {
            DelfanTheme {
                DelfanShell(
                    uiLanguage = UiLanguage.ENGLISH,
                    showRail = true,
                    rail = {
                        DelfanRail(
                            currentRoute = Routes.HOME,
                            mode = DataMode.SAMPLE,
                            onNavigate = { navigated = it },
                        )
                    },
                    content = {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("fake-content"),
                        )
                    },
                )
            }
        }
        rule.waitForIdle()

        val settings = rule.onNodeWithContentDescription("Settings")
        settings.assertExists()
        settings.performSemanticsAction(SemanticsActions.RequestFocus)
        rule.waitForIdle()
        settings.assertIsFocused()
        settings.performKeyInput { pressKey(Key.Enter) }
        rule.waitForIdle()
        assertEquals(Routes.SETTINGS, navigated)
        val railBounds = settings.getBoundsInRoot()
        val contentBounds = rule.onNodeWithTag("fake-content").getBoundsInRoot()
        assertTrue("English rail must be left of content", railBounds.right <= contentBounds.left + 1.dp)
    }
}
