package com.azimulkabir.actua.data.preferences

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.azimulkabir.actua.data.budget.ActiveBudgetStore
import com.azimulkabir.actua.ui.theme.AccentPalette
import com.azimulkabir.actua.ui.theme.LayoutStyle
import com.azimulkabir.actua.widget.WidgetStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicInteger

@RunWith(AndroidJUnit4::class)
class DisplayPreferencesTest {
    @Before fun clearPreferences() {
        ApplicationProvider.getApplicationContext<Context>()
            .getSharedPreferences("display_preferences", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Test fun accentSourceObserverHearsAccentAndMaterialYouChangesOnly() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val preferences = DisplayPreferences(instrumentation.targetContext)
        // SharedPreferences delivers change callbacks on the main thread, so wait for it to settle.
        val calls = AtomicInteger()
        val stop = preferences.observeAccentSource { calls.incrementAndGet() }
        fun settle() = instrumentation.waitForIdleSync()

        preferences.accent = AccentPalette.Teal; settle()
        assertEquals("a new palette", 1, calls.get())
        preferences.useDynamicColor = true; settle()
        assertEquals("Material You switched on", 2, calls.get())
        preferences.appearance = "Dark"
        preferences.widgetStyle = WidgetStyle.SolidDark; settle()
        assertEquals("other display settings are not the accent", 2, calls.get())

        stop()
        preferences.accent = AccentPalette.Rose; settle()
        assertEquals("nothing after stopping", 2, calls.get())
    }

    @Test fun legacyMoreStartPageMigratesToManage() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("display_preferences", Context.MODE_PRIVATE)
            .edit().putString("start_page", "More").commit()

        val preferences = DisplayPreferences(context)
        assertEquals("Manage", preferences.startPage)
        assertEquals(
            "Manage",
            context.getSharedPreferences("display_preferences", Context.MODE_PRIVATE)
                .getString("start_page", null),
        )

        preferences.startPage = "More"
        assertEquals("Manage", preferences.startPage)
    }

    @Test fun formattingDefaultsAndSelectionsPersist() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Same as budget", DisplayPreferences(context).dateFormat)
        assertEquals("Same as budget", DisplayPreferences(context).numberFormat)
        assertEquals("Same as budget", DisplayPreferences(context).currencyCode)
        assertFalse(DisplayPreferences(context).currencySymbolOnly)
        assertEquals("Same as budget", DisplayPreferences(context).decimalPlacesMode)
        assertEquals("Same as budget", DisplayPreferences(context).privacyMode)

        DisplayPreferences(context).dateFormat = "DD/MM/YYYY"
        DisplayPreferences(context).numberFormat = "1,23,456.78"
        DisplayPreferences(context).currencyCode = "Same as budget"
        DisplayPreferences(context).currencySymbolOnly = false

        val restored = DisplayPreferences(context)
        assertEquals("DD/MM/YYYY", restored.dateFormat)
        assertEquals("1,23,456.78", restored.numberFormat)
        assertEquals("Same as budget", restored.currencyCode)
        assertFalse(restored.currencySymbolOnly)
    }

    @Test fun legacyDecimalAndBalanceTogglesKeepTheirChoice() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("display_preferences", Context.MODE_PRIVATE).edit()
            .putBoolean("hide_decimal_places", true).putBoolean("hide_balances", false).commit()

        val preferences = DisplayPreferences(context)
        assertEquals("Hide", preferences.decimalPlacesMode)
        assertEquals("Show", preferences.privacyMode)

        preferences.decimalPlacesMode = "Same as budget"
        assertEquals("Same as budget", DisplayPreferences(context).decimalPlacesMode)
    }

    @Test fun unsetCurrencyFollowsTheBudgetAndExplicitUsdIsKept() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Same as budget", DisplayPreferences(context).currencyCode)

        DisplayPreferences(context).currencyCode = "USD"
        assertEquals("USD", DisplayPreferences(context).currencyCode)
    }

    @Test fun explicitNoCurrencyIsKept() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        DisplayPreferences(context).currencyCode = ""
        assertEquals("", DisplayPreferences(context).currencyCode)
    }

    @Test fun reportSummaryDefaultsOffAndPersists() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals(false, DisplayPreferences(context).showReportSummary)

        DisplayPreferences(context).showReportSummary = true

        assertEquals(true, DisplayPreferences(context).showReportSummary)
    }

    @Test fun budgetAndEntryDefaultsMatchAppDefaults() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val preferences = DisplayPreferences(context)

        assertEquals("Table", preferences.budgetView)
        assertEquals(true, preferences.showSpentColumn)
        assertEquals(true, preferences.showGroupTotals)
        assertEquals(false, preferences.conventionalAmountEntry)
    }

    @Test fun balancePillsDefaultOnAndPersistWhenDisabled() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals(true, DisplayPreferences(context).showBalancePills)

        DisplayPreferences(context).showBalancePills = false

        assertEquals(false, DisplayPreferences(context).showBalancePills)
    }

    @Test fun goalIconsDefaultOnAndPersistWhenDisabled() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals(true, DisplayPreferences(context).showGoalIcons)

        DisplayPreferences(context).showGoalIcons = false

        assertEquals(false, DisplayPreferences(context).showGoalIcons)
    }

    @Test fun budgetDisplayOptionsRoundTripUnderTheirExistingKeys() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val preferences = DisplayPreferences(context)
        val options = BudgetDisplayOptions(
            showOverview = false, showBudgetStatusBanners = false, showCategoryFilters = false, showSpent = false,
            showProgressBars = false, showGroupTotals = false, showBalancePills = false, showGoalIcons = false,
            showCategoryIcons = true, flatTable = false, hideFullySpent = true, showHidden = true,
        )

        preferences.budgetDisplayOptions = options

        assertEquals(options, DisplayPreferences(context).budgetDisplayOptions)
        // The grouped value reads and writes the same stored keys as the individual properties.
        assertEquals(false, DisplayPreferences(context).showGoalIcons)
        assertEquals(true, DisplayPreferences(context).hideFullySpentCategories)
    }

    @Test fun budgetDisplayOptionsDefaultToTheStoredDefaults() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals(BudgetDisplayOptions(flatTable = true), DisplayPreferences(context).budgetDisplayOptions)
    }

    @Test fun categoryStatusDotsDefaultOnAndPersistWhenDisabled() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals(true, DisplayPreferences(context).showCategoryStatusDots)

        DisplayPreferences(context).showCategoryStatusDots = false

        assertEquals(false, DisplayPreferences(context).showCategoryStatusDots)
    }

    @Test fun legacyReportsStartPageMigratesToHome() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("display_preferences", Context.MODE_PRIVATE)
            .edit().putString("start_page", "Reports").commit()

        val preferences = DisplayPreferences(context)
        assertEquals("Home", preferences.startPage)
        assertEquals(
            "Home",
            context.getSharedPreferences("display_preferences", Context.MODE_PRIVATE)
                .getString("start_page", null),
        )

        preferences.startPage = "Reports"
        assertEquals("Home", preferences.startPage)
    }

    @Test fun keepLastTransactionDateIsOffByDefaultAndPersists() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertFalse(DisplayPreferences(context).keepLastTransactionDate)

        DisplayPreferences(context).keepLastTransactionDate = true

        assertTrue(DisplayPreferences(context).keepLastTransactionDate)
    }

    @Test fun showBalanceImpactIsOnByDefaultAndPersistsWhenDisabled() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertTrue(DisplayPreferences(context).showBalanceImpact)

        DisplayPreferences(context).showBalanceImpact = false

        assertFalse(DisplayPreferences(context).showBalanceImpact)
    }

    @Test fun floatingTabBarWithLabelsAndNoHidingIsTheDefault() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertFalse(DisplayPreferences(context).useRegularBottomBar)
        assertTrue(DisplayPreferences(context).showBottomNavigationLabels)
        assertFalse(DisplayPreferences(context).hideTabBarOnScroll)

        DisplayPreferences(context).useRegularBottomBar = true
        DisplayPreferences(context).hideTabBarOnScroll = true

        assertTrue(DisplayPreferences(context).useRegularBottomBar)
        assertTrue(DisplayPreferences(context).hideTabBarOnScroll)
    }

    @Test fun budgetSwipeDirectionsHaveDefaultsAndKeepAnEarlierOffChoice() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("move_money", DisplayPreferences(context).budgetSwipeRight)
        assertEquals("add_transaction", DisplayPreferences(context).budgetSwipeLeft)

        context.getSharedPreferences("display_preferences", Context.MODE_PRIVATE)
            .edit().putString("budget_category_swipe", "none").commit()
        assertEquals("none", DisplayPreferences(context).budgetSwipeRight)
        assertEquals("none", DisplayPreferences(context).budgetSwipeLeft)

        DisplayPreferences(context).budgetSwipeLeft = "view_transactions"
        assertEquals("view_transactions", DisplayPreferences(context).budgetSwipeLeft)
        assertEquals("none", DisplayPreferences(context).budgetSwipeRight)
    }

    @Test fun tabBarBlurIsOnByDefaultAndPersistsWhenDisabled() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertTrue(DisplayPreferences(context).blurTabBar)

        DisplayPreferences(context).blurTabBar = false

        assertFalse(DisplayPreferences(context).blurTabBar)
    }

    @Test fun layoutStyleDefaultsToCardPersistsAndLeavesTheBudgetTableChoiceAlone() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val preferences = DisplayPreferences(context)
        assertEquals(LayoutStyle.Card, preferences.layoutStyle)
        preferences.flatBudgetTable = false

        preferences.layoutStyle = LayoutStyle.Flat

        assertEquals(LayoutStyle.Flat, DisplayPreferences(context).layoutStyle)
        assertFalse("Flat must not overwrite the saved Table choice", DisplayPreferences(context).flatBudgetTable)
        preferences.layoutStyle = LayoutStyle.Card
        assertEquals(LayoutStyle.Card, DisplayPreferences(context).layoutStyle)
        assertFalse(DisplayPreferences(context).flatBudgetTable)
    }

    @Test fun formatChoicesAreKeptPerBudget() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val budgets = ActiveBudgetStore(context)
        val before = budgets.budgetId
        try {
            budgets.budgetId = "first"
            DisplayPreferences(context).currencyCode = "USD"

            budgets.budgetId = "second"
            assertEquals(EffectiveDisplayFormats.FOLLOW_BUDGET, DisplayPreferences(context).currencyCode)
            DisplayPreferences(context).currencyCode = "EUR"

            budgets.budgetId = "first"
            assertEquals("USD", DisplayPreferences(context).currencyCode)
        } finally {
            budgets.budgetId = before
        }
    }

    @Test fun deviceWideFormatChoicesGoToTheOpenBudgetOnly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("display_preferences", Context.MODE_PRIVATE).edit()
            .putString("currency_code", "BDT").putBoolean("hide_decimal_places", true).commit()
        val budgets = ActiveBudgetStore(context)
        val before = budgets.budgetId
        try {
            budgets.budgetId = "open"
            assertEquals("BDT", DisplayPreferences(context).currencyCode)
            assertEquals(EffectiveDisplayFormats.HIDE, DisplayPreferences(context).decimalPlacesMode)

            budgets.budgetId = "other"
            assertEquals(EffectiveDisplayFormats.FOLLOW_BUDGET, DisplayPreferences(context).currencyCode)
            assertEquals(EffectiveDisplayFormats.FOLLOW_BUDGET, DisplayPreferences(context).decimalPlacesMode)
        } finally {
            budgets.budgetId = before
        }
    }
}
