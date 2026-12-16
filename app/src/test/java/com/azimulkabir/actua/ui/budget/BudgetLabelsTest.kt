package com.azimulkabir.actua.ui.budget

import com.azimulkabir.actua.R
import com.azimulkabir.actua.model.BudgetCategory
import org.junit.Assert.assertEquals
import org.junit.Test

class BudgetLabelsTest {
    @Test fun trackingUsesLimitLabels() {
        assertEquals(
            BudgetColumnLabels(budgeted = R.string.budget_limit, balance = R.string.budget_remaining, budgetedAmount = R.string.budget_limit_amount),
            budgetColumnLabels(tracking = true),
        )
    }

    @Test fun envelopeKeepsBudgetedLabels() {
        assertEquals(
            BudgetColumnLabels(budgeted = R.string.budget_budgeted, balance = R.string.budget_balance, budgetedAmount = R.string.budget_budgeted_amount),
            budgetColumnLabels(tracking = false),
        )
    }

    @Test fun trackingBarIsSpentOverLimit() {
        fun category(limit: Long, spent: Long) =
            BudgetCategory(name = "c", assigned = 0, spent = 0, id = "c", spentCents = spent, actualAssignedCents = limit)
        assertEquals(0.25f, trackingLimitFraction(category(limit = 80_000, spent = 20_000)), 0.0001f)
        assertEquals(1.5f, trackingLimitFraction(category(limit = 30_000, spent = 45_000)), 0.0001f)
        assertEquals(Float.POSITIVE_INFINITY, trackingLimitFraction(category(limit = 0, spent = 1_000)))
        assertEquals(0f, trackingLimitFraction(category(limit = 0, spent = 0)))
    }
}
