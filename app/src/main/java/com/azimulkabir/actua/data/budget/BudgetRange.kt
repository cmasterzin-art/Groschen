package com.azimulkabir.actua.data.budget

import java.time.YearMonth

/**
 * Actual's budget months (loot-core `budget/base.ts` `getBudgetRange` / `createAllBudgets`): from
 * 3 months before the earliest non-child transaction (or the current month when there is none, or
 * it is later) to 12 months after the current month. The end moves out to 3 months after the latest
 * month with a non-zero budget amount (upstream #9293), never past 60 months after the current month.
 * Actual has no budget outside this range.
 */
object BudgetRange {
    const val MIN_MONTHS_AHEAD = 12L
    const val MONTHS_AFTER_LATEST_ALLOCATION = 3L
    const val MAX_MONTHS_AHEAD = 60L

    fun of(
        earliestTransactionMonth: YearMonth?,
        current: YearMonth,
        latestAllocatedMonth: YearMonth? = null,
    ): ClosedRange<YearMonth> {
        val start = minOf(earliestTransactionMonth ?: current, current)
        var end = current.plusMonths(MIN_MONTHS_AHEAD)
        if (latestAllocatedMonth != null) {
            val plannedEnd = latestAllocatedMonth.plusMonths(MONTHS_AFTER_LATEST_ALLOCATION)
            if (plannedEnd > end) end = minOf(plannedEnd, current.plusMonths(MAX_MONTHS_AHEAD))
        }
        return start.minusMonths(3)..end
    }
}
