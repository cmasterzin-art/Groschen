package com.azimulkabir.actua.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsNavigationMotionTest {
    @Test
    fun manageDestinationsOpenForwardAndReturnToManage() {
        val pages = listOf(
            SettingsPage.Display, SettingsPage.LanguageFormats, SettingsPage.Transactions,
            SettingsPage.Dates, SettingsPage.Privacy,
            SettingsPage.CreditCardsLoans, SettingsPage.Tags, SettingsPage.About,
        )
        for (page in pages) {
            assertTrue(isForwardSettingsNavigation(SettingsPage.Manage, page))
            assertEquals(SettingsPage.Manage, settingsParent(page))
            assertFalse(isForwardSettingsNavigation(page, SettingsPage.Manage))
        }
    }

    @Test
    fun appearancePickersReturnToAppearance() {
        val pages = listOf(
            SettingsPage.AppIconPicker, SettingsPage.AccentPicker,
            SettingsPage.WidgetStylePicker,
        )
        for (page in pages) {
            assertTrue(isForwardSettingsNavigation(SettingsPage.Display, page))
            assertEquals(SettingsPage.Display, settingsParent(page))
            assertFalse(isForwardSettingsNavigation(page, SettingsPage.Display))
        }
        assertEquals(SettingsPage.Dates, settingsParent(SettingsPage.Holidays))
        assertEquals(SettingsPage.About, settingsParent(SettingsPage.Diagnostics))
    }

    @Test
    fun legacySettingsRoutesRestoreToTheirReplacementPages() {
        assertEquals(SettingsPage.Manage, SettingsPage.General.restoredDestination())
        assertEquals(SettingsPage.Display, SettingsPage.SupporterExtras.restoredDestination())
        assertEquals(SettingsPage.Display, SettingsPage.HomeStartup.restoredDestination())
        assertEquals(SettingsPage.Display, SettingsPage.CategoryColors.restoredDestination())
        assertEquals(SettingsPage.Manage, settingsParent(SettingsPage.General))
        assertEquals(SettingsPage.Manage, settingsParent(SettingsPage.SupporterExtras))
    }
}
