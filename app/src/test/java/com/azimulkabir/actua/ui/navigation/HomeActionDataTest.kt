package com.azimulkabir.actua.ui.navigation

import com.azimulkabir.actua.data.home.HomeSection
import com.azimulkabir.actua.model.BudgetCategory
import com.azimulkabir.actua.model.BudgetGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeActionDataTest {
    @Test fun actionOnlyLayoutStillLoadsTodaysForecast() {
        assertTrue(needsHomeForecast(listOf(HomeSection.ACTION_CENTER)))
        assertTrue(needsHomeForecast(listOf(HomeSection.DAILY_FORECAST)))
        assertFalse(needsHomeForecast(listOf(HomeSection.OVERALL_BALANCE)))
    }

    @Test fun countMatchesVisiblePositiveExpenseLimitsInExactCents() {
        val exceeded = BudgetCategory("Coffee", 1, 1, spentCents = 101L)
        val exact = exceeded.copy(spentCents = 100L)
        val visible = BudgetGroup("Daily", listOf(exceeded, exact, exceeded.copy(hidden = true),
            exceeded.copy(assigned = 0), exceeded.copy(isIncome = true), exceeded.copy(spentCents = -400)))
        assertEquals(1, countExceededCategories(listOf(visible, visible.copy(isIncome = true), visible.copy(hidden = true))))
    }
}
