package com.azimulkabir.actua.ui.cofrinhos

import com.azimulkabir.actua.data.bank.institution.PotSort
import com.azimulkabir.actua.data.bank.institution.PotSource
import com.azimulkabir.actua.data.bank.institution.PotView
import com.azimulkabir.actua.model.Account
import com.azimulkabir.actua.model.Transaction
import java.time.YearMonth

/** A cofrinho the bank lists (an `investment:` account) and its month: money in, out and yield. */
data class ListedCofrinho(val account: Account, val inCents: Long, val outCents: Long, val yieldCents: Long)

/**
 * Cofrinho movements recognized in one checking account's statement: in the month, how much was
 * saved and withdrawn; over every imported row, the net saved since the oldest one.
 */
data class StatementCofrinho(
    val accountId: String,
    val accountName: String,
    val savedCents: Long,
    val withdrawnCents: Long,
    val netSinceCents: Long,
    val sinceDate: String?,
    val rows: List<Transaction>,
)

data class CofrinhosScreenModel(val listed: List<ListedCofrinho>, val statement: List<StatementCofrinho>)

internal fun inMonth(date: String, month: YearMonth): Boolean =
    date.filter(Char::isDigit).startsWith("%04d%02d".format(java.util.Locale.ROOT, month.year, month.monthValue))

/** A missing bank figure is not a zero. Locally tracked and historical pots are not bank balances. */
internal enum class ReportedPotState { NOT_REPORTED, PARTIAL, COMPLETE }

internal fun reportedPotState(pots: List<PotView>): ReportedPotState {
    val reported = pots.filter { it.source != PotSource.LOCAL && !it.missing }
    return when {
        reported.none { it.counts } -> ReportedPotState.NOT_REPORTED
        reported.any { !it.counts } -> ReportedPotState.PARTIAL
        else -> ReportedPotState.COMPLETE
    }
}

/** Amount-based lists show known values first rather than sorting unknown amounts as zero. */
internal fun overviewPotOrder(sort: PotSort, pots: List<PotView>): List<PotView> {
    if (sort != PotSort.BALANCE_HIGH && sort != PotSort.BALANCE_LOW && sort != PotSort.GOAL) return sort.sorted(pots)
    val (ranked, unavailable) = pots.partition { it.counts && (sort != PotSort.GOAL || (it.goalCents ?: 0L) > 0) }
    return sort.sorted(ranked) + unavailable
}

/**
 * The Cofrinhos screen: listed cofrinhos from [monthTransactions] (opening balance is not money in,
 * yield rows are yield) and, per checking account, the recognized [statementRows] (all dates).
 */
fun cofrinhosScreenModel(
    accounts: List<Account>,
    monthTransactions: List<Transaction>,
    statementRows: List<Transaction>,
    month: YearMonth,
): CofrinhosScreenModel {
    val listed = accounts.filter { it.isCofrinho && !it.closed }.map { account ->
        var moneyIn = 0L
        var moneyOut = 0L
        var earned = 0L
        monthTransactions.asSequence()
            .filter { it.accountId == account.id && !it.isUpcoming && !it.startingBalance && inMonth(it.date, month) }
            .forEach {
                when {
                    it.isYield -> earned += it.amountCents
                    it.amountCents >= 0 -> moneyIn += it.amountCents
                    else -> moneyOut -= it.amountCents
                }
            }
        ListedCofrinho(account, moneyIn, moneyOut, earned)
    }
    val names = accounts.associate { it.id to it.name }
    val statement = statementRows.filter { it.isCofrinhoStatement && it.accountId != null }
        .groupBy { it.accountId!! }
        .map { (accountId, rows) ->
            val ordered = rows.sortedByDescending { it.date.filter(Char::isDigit) }
            val thisMonth = ordered.filter { inMonth(it.date, month) }
            StatementCofrinho(
                accountId = accountId,
                accountName = names[accountId] ?: ordered.first().account,
                savedCents = -thisMonth.filter { it.amountCents < 0 }.sumOf { it.amountCents },
                withdrawnCents = thisMonth.filter { it.amountCents > 0 }.sumOf { it.amountCents },
                netSinceCents = -ordered.sumOf { it.amountCents },
                sinceDate = ordered.lastOrNull()?.date,
                rows = ordered,
            )
        }
        .sortedBy { it.accountName }
    return CofrinhosScreenModel(listed, statement)
}
