package com.delfan.tv.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import com.delfan.tv.domain.repository.DataMode
import com.delfan.tv.navigation.Routes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SidebarModelTest {

    @Test
    fun settingsEntryExistsWithPersianLabelAndSettingsIcon() {
        val settings = railEntries.singleOrNull { it.route == Routes.SETTINGS }
        assertNotNull("Settings entry must be in the rail model", settings)
        assertEquals("تنظیمات", settings!!.label)
        assertEquals(Icons.Filled.Settings, settings.icon)
    }

    @Test
    fun settingsIsInTheAlwaysVisibleTopPartOfTheRail() {
        val index = railEntries.indexOfFirst { it.route == Routes.SETTINGS }
        assertTrue("Settings must be one of the first 7 rail entries", index in 0..6)
    }

    @Test
    fun railHasNoDuplicateRoutesAndAllEntriesAreTopLevel() {
        assertEquals(railEntries.size, railEntries.map { it.route }.distinct().size)
        assertTrue(railEntries.all { it.route in Routes.topLevel })
    }

    @Test
    fun railIsShownOnHomeMoviesSeriesAndSearch() {
        listOf(Routes.HOME, Routes.MOVIES, Routes.SERIES, Routes.SEARCH, Routes.GENRES, Routes.SETTINGS)
            .forEach { route -> assertTrue("Rail hidden on $route", shouldShowRail(route)) }
        assertTrue(shouldShowRail(null))
    }

    @Test
    fun settingsRouteIsPresentInTopLevelSet() {
        assertTrue(Routes.topLevel.contains(Routes.SETTINGS))
        assertEquals(DataMode.SAMPLE, DataMode.valueOf("SAMPLE"))
    }
}
