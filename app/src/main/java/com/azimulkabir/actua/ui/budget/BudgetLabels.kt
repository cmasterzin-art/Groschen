package com.azimulkabir.actua.ui.budget

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import com.azimulkabir.actua.R
import com.azimulkabir.actua.model.BudgetCategory
import com.azimulkabir.actua.model.categoryKey
import com.azimulkabir.actua.ui.home.LimitUsage

/** The budget column titles: Actual's envelope words, or a spending limit in tracking mode. */
internal data class BudgetColumnLabels(
    @StringRes val budgeted: Int,
    @StringRes val balance: Int,
    @StringRes val budgetedAmount: Int,
)

internal fun budgetColumnLabels(tracking: Boolean): BudgetColumnLabels =
    if (tracking) {
        BudgetColumnLabels(R.string.budget_limit, R.string.budget_remaining, R.string.budget_limit_amount)
    } else {
        BudgetColumnLabels(R.string.budget_budgeted, R.string.budget_balance, R.string.budget_budgeted_amount)
    }

/** Spent over the month's limit, as [LimitUsage.fraction]: over 1 means the limit is exceeded. */
internal fun trackingLimitFraction(category: BudgetCategory): Float =
    LimitUsage(category.categoryKey, category.name, category.spentCents, category.assignedCents).fraction

/** True while the budget screen shows a tracking budget (Actual's "tracking" type). */
internal val LocalTrackingBudget = compositionLocalOf { false }

/** The column labels for the budget shown by the enclosing budget screen. */
@Composable
internal fun budgetLabels(): BudgetColumnLabels = budgetColumnLabels(LocalTrackingBudget.current)
