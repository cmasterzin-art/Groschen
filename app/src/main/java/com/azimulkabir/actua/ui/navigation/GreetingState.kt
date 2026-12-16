package com.azimulkabir.actua.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.azimulkabir.actua.data.ActuaRepository
import com.azimulkabir.actua.data.budget.ActualBudgetDatabase
import com.azimulkabir.actua.data.schedules.ScheduleListItem
import com.azimulkabir.actua.model.BudgetGroup
import com.azimulkabir.actua.model.Transaction
import com.azimulkabir.actua.ui.budget.uncategorizedTransactionsForBudgetMonth
import com.azimulkabir.actua.ui.home.GreetingFigure
import com.azimulkabir.actua.ui.home.GreetingProjection
import java.time.LocalDate
import java.time.YearMonth

/**
 * What the greeting needs: whether there is anything to greet the user about (a budget with transactions), and
 * the figures worth saying (possibly none).
 */
internal data class GreetingState(val show: Boolean, val figures: List<GreetingFigure>) {
    companion object {
        val None = GreetingState(false, emptyList())
    }
}

/**
 * The greeting for the open budget, offered to everyone. The transaction counts
 * are one aggregate query off the main thread; the rest comes from lists already loaded. The count to categorize
 * comes from [transactions] with the Budget screen's own rule, so it always matches that month's banner.
 */
@Composable
internal fun rememberGreetingState(
    repository: ActuaRepository,
    dataVersion: Int,
    budgetGroups: List<BudgetGroup>,
    schedules: List<ScheduleListItem>,
    transactions: List<Transaction>,
): GreetingState {
    val stats = rememberLoaded<ActualBudgetDatabase.GreetingStats?>(
        repository, dataVersion, initial = null, enabled = true,
    ) {
        val today = LocalDate.now()
        repository.greetingStats(today.minusDays(GreetingProjection.WEEK_DAYS - 1L).toDayInt(), today.toDayInt())
    }
    val uncategorized = remember(transactions) { uncategorizedThisMonth(transactions, LocalDate.now()) }
    return remember(stats, uncategorized, budgetGroups, schedules) {
        when {
            stats == null || stats.count == 0 -> GreetingState(false, emptyList())
            else -> GreetingState(
                true,
                GreetingProjection.figures(
                    uncategorized = uncategorized,
                    addedThisWeek = stats.added,
                    billsDueThisWeek = GreetingProjection.billsDueThisWeek(schedules),
                    budgetGroups = budgetGroups,
                ),
            )
        }
    }
}

/**
 * The transactions to categorize in [today]'s month: exactly what the Budget screen's uncategorized banner counts
 * for that month (on-budget, not a transfer, not a split parent; split lines are not list rows).
 */
internal fun uncategorizedThisMonth(transactions: List<Transaction>, today: LocalDate): Int =
    uncategorizedTransactionsForBudgetMonth(transactions, YearMonth.from(today).toString()).size

private fun LocalDate.toDayInt(): Int = year * 10_000 + monthValue * 100 + dayOfMonth
