package com.azimulkabir.actua.ui.accounts

import com.azimulkabir.actua.data.finance.MoneyFlow
import com.azimulkabir.actua.data.finance.MoneySummary
import com.azimulkabir.actua.data.home.HomeSummaryPeriod
import com.azimulkabir.actua.data.home.MonthStartRule
import com.azimulkabir.actua.model.Transaction
import java.time.LocalDate

internal data class AccountMonthlySummary(
    val incomeCents: Long,
    val expenseCents: Long,
    /** Movements without a category that nothing explains; in neither figure. */
    val pending: MoneyFlow = MoneyFlow(),
) {
    val netCents: Long get() = incomeCents - expenseCents
}

internal fun filterTransactionsForSummary(
    transactions: List<Transaction>,
    monthStart: MonthStartRule = MonthStartRule.CALENDAR_MONTH,
    today: LocalDate = LocalDate.now(),
): Pair<List<Transaction>, HomeSummaryPeriod?> {
    val period = monthStart.takeUnless { it.isCalendarMonth }?.let { HomeSummaryPeriod.containing(today, it) }
    val monthTransactions = transactions.filter {
        val digits = it.date.filter(Char::isDigit)
        if (period == null) {
            val monthKey = String.format(java.util.Locale.ROOT, "%04d%02d", today.year, today.monthValue)
            digits.startsWith(monthKey)
        } else {
            digits.length == 8 && digits.toInt() in period
        }
    }
    return monthTransactions to period
}

internal object AccountMonthlySummaryCalculator {
    /** The same reading as Home and Budget ([MoneySummary]); only the period is this screen's own. */
    fun calculate(transactions: List<Transaction>): AccountMonthlySummary =
        MoneySummary.of(transactions).let { AccountMonthlySummary(it.incomeCents, it.expenseCents, it.pending) }
}
