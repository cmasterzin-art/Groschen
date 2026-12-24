package com.azimulkabir.actua.ui.budget

import com.azimulkabir.actua.data.finance.MoneySummary
import com.azimulkabir.actua.model.BudgetCategory
import com.azimulkabir.actua.model.BudgetGroup
import com.azimulkabir.actua.model.Transaction
import java.time.LocalDate
import java.time.YearMonth

/** One spending category of the month. [limitCents] is null when the user set none. */
internal data class TrackedCategory(val group: BudgetGroup, val category: BudgetCategory, val limitCents: Long?, val previousCents: Long) {
    val spentCents: Long get() = category.spentCents
    val remainingCents: Long? get() = limitCents?.minus(spentCents)
    val exceeded: Boolean get() = limitCents != null && spentCents > limitCents

    /** Whole percent of the limit used, never below zero; null without a limit. */
    val percent: Int? get() = limitCents?.let { (spentCents.coerceAtLeast(0) * 100 / it).coerceAtMost(9_999).toInt() }
}

/**
 * What the tracking budget shows of a month. The summary follows [MoneySummary], like Home and Accounts; each
 * category's figure is the budget's own. The month before is compared through the same day while the month is
 * under way, so half a month is not set against a whole one.
 */
internal data class TrackingMonth(
    val month: YearMonth,
    val money: MoneySummary,
    val previous: MoneySummary,
    val comparedThrough: LocalDate?,
    val categories: List<TrackedCategory>,
    /** Visible categories with neither spending nor a limit. */
    val quiet: List<TrackedCategory>,
    val income: List<TrackedCategory>,
) {
    val limitCents: Long get() = categories.sumOf { it.limitCents ?: 0 }
    val spentInLimitsCents: Long get() = categories.filter { it.limitCents != null }.sumOf { it.spentCents }
    val exceeded: List<TrackedCategory> get() = categories.filter { it.exceeded }
    val nothingYet: Boolean get() = money.flows.isEmpty() && categories.isEmpty()

    companion object {
        fun of(groups: List<BudgetGroup>, transactions: List<Transaction>, month: YearMonth, today: LocalDate, showHidden: Boolean = false): TrackingMonth {
            val through = if (month == YearMonth.from(today)) month.minusMonths(1).let { it.atDay(minOf(today.dayOfMonth, it.lengthOfMonth())) } else null
            val before = month.minusMonths(1)
            val from = before.atDay(1).key()
            val until = (through ?: before.atEndOfMonth()).key()
            val current = transactions.filter { it.day() in month.atDay(1).key()..month.atEndOfMonth().key() }
            val earlier = transactions.filter { it.day() in from..until }
            val earlierByCategory = HashMap<String, Long>()
            earlier.filterNot { it.isUpcoming || it.startingBalance || it.accountOffBudget }.forEach { row ->
                if (row.splits.isEmpty()) row.categoryId?.let { earlierByCategory.merge(it, row.amountCents, Long::plus) }
                else row.splits.forEach { line ->
                    val cents = if ((row.amountCents < 0) xor line.isOpposite) -line.amountCents else line.amountCents
                    line.categoryId?.let { earlierByCategory.merge(it, cents, Long::plus) }
                }
            }
            fun tracked(income: Boolean) = groups.filter { it.isIncome == income && (showHidden || !it.hidden) }.flatMap { group ->
                group.categories.filter { showHidden || !it.hidden }.map { category ->
                    TrackedCategory(group, category, category.assignedCents.takeIf { it > 0 && !income }, (earlierByCategory[category.id] ?: 0) * if (income) 1 else -1)
                }
            }
            val (active, quiet) = tracked(income = false).partition { it.spentCents != 0L || it.limitCents != null }
            return TrackingMonth(
                month, MoneySummary.of(current), MoneySummary.of(earlier), through,
                // Broken limits first, then by what was spent.
                active.sortedWith(compareByDescending<TrackedCategory> { it.exceeded }.thenByDescending { it.spentCents }), quiet,
                tracked(income = true).filter { it.category.spentCents != 0L || it.previousCents != 0L },
            )
        }

        private fun LocalDate.key() = year * 10_000 + monthValue * 100 + dayOfMonth
        private fun Transaction.day(): Int = date.filter(Char::isDigit).toIntOrNull() ?: 0
    }
}
