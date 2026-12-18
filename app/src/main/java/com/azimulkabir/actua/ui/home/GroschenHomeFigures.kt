package com.azimulkabir.actua.ui.home

import com.azimulkabir.actua.data.schedules.DayDate
import com.azimulkabir.actua.model.Account
import com.azimulkabir.actua.model.BudgetGroup
import com.azimulkabir.actua.model.CreditCardStatus
import com.azimulkabir.actua.model.Transaction
import com.azimulkabir.actua.model.Type
import java.time.LocalDate
import java.time.YearMonth

/** A credit card on Groschen's Home: what its open statement asks for and when it is due. */
data class CardSummary(val accountId: String, val name: String, val openStatementCents: Long, val dueDate: DayDate?)

/** How much of an expense category's monthly limit has been spent. Cents; [spentCents] is positive for outflow. */
data class LimitUsage(val categoryId: String, val name: String, val spentCents: Long, val limitCents: Long) {
    /** Spent over limit. A zero limit with spending is infinitely over; nothing spent of nothing is 0. */
    val fraction: Float
        get() = when {
            limitCents > 0 -> spentCents.coerceAtLeast(0).toFloat() / limitCents
            spentCents > 0 -> Float.POSITIVE_INFINITY
            else -> 0f
        }
}

/**
 * The figures behind Groschen's Home sections, computed from lists the app already loads. Pure, so every rule
 * is pinned by tests: the overall balance and the account list leave cards and closed accounts out, income and
 * expense ignore transfers (card payments included) and count card purchases on their own date, and the limits
 * list the expense categories that have a limit, or spending without one, most used first.
 *
 * This does not reuse `AccountMonthlySummaryCalculator`, which counts a transfer to an off-budget account as
 * spending.
 */
data class GroschenHomeFigures(
    val overallBalanceCents: Long,
    val accounts: List<Account>,
    val monthIncomeCents: Long,
    val monthExpenseCents: Long,
    val cards: List<CardSummary>,
    val limits: List<LimitUsage>,
    /** The cofrinhos' total and this month's money in, out and yield; null without a cofrinho. */
    val cofrinhos: CofrinhosSummary? = null,
) {
    companion object {
        fun from(
            accounts: List<Account>,
            monthTransactions: List<Transaction>,
            cards: List<CreditCardStatus>,
            groups: List<BudgetGroup>,
            today: LocalDate,
            month: YearMonth = YearMonth.from(today),
        ): GroschenHomeFigures {
            val cardIds = cards.mapTo(HashSet()) { it.accountId }
            val open = accounts.filter { !it.closed && it.id !in cardIds }
            var income = 0L
            var expense = 0L
            fun add(amountCents: Long, categoryIsIncome: Boolean?) {
                when (categoryIsIncome) {
                    true -> income += amountCents
                    false -> expense -= amountCents
                    null -> if (amountCents >= 0) income += amountCents else expense -= amountCents
                }
            }
            monthTransactions.asSequence()
                .filter { !it.isUpcoming && !it.startingBalance && !it.isTransfer() && it.inMonth(month) }
                .forEach { transaction ->
                    if (transaction.splits.isEmpty()) {
                        add(transaction.amountCents, transaction.categoryIsIncome)
                    } else {
                        // Split lines hold absolute amounts; isOpposite flips the parent's direction.
                        val parentOutflow = transaction.amountCents < 0
                        transaction.splits.forEach { line ->
                            val signed = if (parentOutflow xor line.isOpposite) -line.amountCents else line.amountCents
                            add(signed, line.categoryIsIncome)
                        }
                    }
                }
            return GroschenHomeFigures(
                overallBalanceCents = open.sumOf { it.balanceCents },
                accounts = open,
                monthIncomeCents = income,
                monthExpenseCents = expense,
                cards = cards.filter { !it.closed }.map { it.summary(DayDate.from(today)) },
                limits = limitUsages(groups),
                cofrinhos = cofrinhosSummary(accounts, monthTransactions, month),
            )
        }

        private fun Transaction.isTransfer(): Boolean =
            type == Type.TRANSFER || transferAccountId != null || transferAccount != null

        private fun Transaction.inMonth(month: YearMonth): Boolean {
            val day = DayDate.fromIso(date) ?: date.filter(Char::isDigit).toIntOrNull()?.let(DayDate::fromYyyymmdd)
            return day != null && day.year == month.year && day.month == month.monthValue
        }

        private fun CreditCardStatus.summary(today: DayDate): CardSummary {
            val unpaid = statementDues?.firstOrNull { it.remainingDue > 0 }
            return if (unpaid != null) {
                CardSummary(accountId, accountName, unpaid.remainingDue, unpaid.dueDate)
            } else {
                CardSummary(accountId, accountName, -balanceCents, cycle.upcomingDueDate(today))
            }
        }

        private fun limitUsages(groups: List<BudgetGroup>): List<LimitUsage> =
            groups.asSequence()
                .filter { !it.isIncome && !it.hidden }
                .flatMap { it.categories.asSequence() }
                .filter { !it.isIncome && !it.hidden && it.id != null }
                .map { LimitUsage(it.id!!, it.name, it.spentCents, it.assignedCents) }
                .filter { it.limitCents > 0 || (it.limitCents == 0L && it.spentCents > 0) }
                .sortedByDescending { it.fraction }
                .toList()
    }
}
