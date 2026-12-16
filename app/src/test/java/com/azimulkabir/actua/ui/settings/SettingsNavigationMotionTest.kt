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
            assertEquals(SettingsPage.Manage, settingsParent(page, SettingsPage.Manage))
            assertFalse(isForwardSettingsNavigation(page, SettingsPage.Manage))
        }
    }

    @Test
    fun appearancePickersReturnToAppearanceAndSupportReturnsToItsCaller() {
        val pages = listOf(
            SettingsPage.AppIconPicker, SettingsPage.AccentPicker,
            SettingsPage.WidgetStylePicker,
        )
        for (page in pages) {
            assertTrue(isForwardSettingsNavigation(SettingsPage.Display, page))
            assertEquals(SettingsPage.Display, settingsParent(page, SettingsPage.Manage))
            assertFalse(isForwardSettingsNavigation(page, SettingsPage.Display))
            assertTrue(isForwardSettingsNavigation(page, SettingsPage.Support))
            assertEquals(page, settingsParent(SettingsPage.Support, page))
            assertFalse(isForwardSettingsNavigation(SettingsPage.Support, page))
        }
        assertEquals(SettingsPage.Dates, settingsParent(SettingsPage.Holidays, SettingsPage.Manage))
        assertEquals(SettingsPage.About, settingsParent(SettingsPage.Diagnostics, SettingsPage.Manage))
    }

    @Test
    fun legacySettingsRoutesRestoreToTheirReplacementPages() {
        assertEquals(SettingsPage.Manage, SettingsPage.General.restoredDestination())
        assertEquals(SettingsPage.Display, SettingsPage.SupporterExtras.restoredDestination())
        assertEquals(SettingsPage.Display, SettingsPage.HomeStartup.restoredDestination())
        assertEquals(SettingsPage.Display, SettingsPage.CategoryColors.restoredDestination())
        assertEquals(SettingsPage.Manage, settingsParent(SettingsPage.Support, SettingsPage.General))
        assertEquals(SettingsPage.Display, settingsParent(SettingsPage.Support, SettingsPage.SupporterExtras))
    }
}
