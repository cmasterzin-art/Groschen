package com.azimulkabir.actua.ui.budget

import com.azimulkabir.actua.data.finance.MoneySummary
import com.azimulkabir.actua.model.BudgetCategory
import com.azimulkabir.actua.model.BudgetGroup
import com.azimulkabir.actua.model.Transaction
import java.math.BigInteger
import java.time.LocalDate
import java.time.YearMonth

/** A display-only status for the net spend of one tracking category. Never changes its assigned amount. */
internal enum class SpendingLimitStatus { NONE, WITHIN, NEAR, REACHED, OVER }

internal fun spendingLimitStatus(spent: Long, limit: Long?): SpendingLimitStatus = when {
    limit == null || limit <= 0L -> SpendingLimitStatus.NONE
    spent > limit -> SpendingLimitStatus.OVER
    spent == limit -> SpendingLimitStatus.REACHED
    // ceil(80% of limit), without multiplying cents or using rounded floating-point values.
    spent >= limit - limit / 5L -> SpendingLimitStatus.NEAR
    else -> SpendingLimitStatus.WITHIN
}

private fun usedPercent(spent: Long, limit: Long): Int {
    if (spent <= 0L) return 0
    if (spent <= Long.MAX_VALUE / 100L) return (spent * 100L / limit).coerceAtMost(9_999L).toInt()
    return (BigInteger.valueOf(spent) * BigInteger.valueOf(100L) / BigInteger.valueOf(limit))
        .min(BigInteger.valueOf(9_999L)).toInt()
}

/** Whole percentage change relative to a positive earlier period, capped for display. */
internal fun change(now: Long, before: Long): Int? {
    if (before <= 0L) return null
    val previous = BigInteger.valueOf(before)
    return ((BigInteger.valueOf(now) - previous) * BigInteger.valueOf(100L) / previous)
        .coerceIn(BigInteger.valueOf(-999L), BigInteger.valueOf(999L)).toInt()
}

/** One spending category of the month. [limitCents] is null when the user set none. */
internal data class TrackedCategory(val group: BudgetGroup, val category: BudgetCategory, val limitCents: Long?, val previousCents: Long) {
    val spentCents: Long get() = category.spentCents
    val remainingCents: Long? get() = limitCents?.minus(spentCents)
    val status: SpendingLimitStatus get() = spendingLimitStatus(spentCents, limitCents)
    val exceeded: Boolean get() = status == SpendingLimitStatus.OVER

    /** Whole percent of the limit used, never below zero; null without a limit. */
    val percent: Int? get() = limitCents?.takeIf { it > 0L }?.let { usedPercent(spentCents, it) }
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
    /** Filter a tracking view without changing totals. Most urgent status first, original order for ties. */
    fun limitsByPriority(): List<TrackedCategory> = categories.filter { it.limitCents != null }.sortedByDescending { it.status }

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
