package com.azimulkabir.actua.data.bank

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/** A transaction that could be one side of a move between a checking account and a cofrinho. */
data class TransferCandidate(val id: String, val accountId: String, val date: Int, val amountCents: Long)

/** Groschen only: what bank sync adds around Pluggy investments (cofrinhos). */
object InvestmentSync {
    /** `financial_id` prefix of the daily yield transaction, followed by `YYYYMMDD`. */
    const val YIELD_ID_PREFIX = "groschen-yield-"

    private const val MAX_TRANSFER_DAYS = 3L

    /** Whether an investment row is yield the bank listed itself (Pluggy's `INTEREST` added to the position). */
    fun isConfirmedYield(rawSyncedData: String?, amountCents: Long): Boolean =
        amountCents > 0 && rawSyncedData != null &&
            runCatching { org.json.JSONObject(rawSyncedData).optString("type") == "INTEREST" }.getOrDefault(false)

    /**
     * The yield to record when the investment is worth [bankCents], Groschen shows [groschenCents]
     * and the last sync was [days] days ago: a gain of at most 0.1% of the value per day (well above
     * any real cofrinho yield) and never more than 1%. A drop, or a jump larger than that (likely a
     * deposit Pluggy has not listed yet), is left to the "match the bank" notice.
     */
    fun yieldCents(bankCents: Long, groschenCents: Long, days: Long): Long? {
        val gain = bankCents - groschenCents
        val cap = minOf(bankCents / 100, bankCents * days.coerceIn(1, 10) / 1000)
        return gain.takeIf { it > 0 && it <= cap }
    }

    /**
     * Whether a sync may record yield at all: only when movements are imported for the account and
     * the download holds none dated on or after the last sync ([lastSyncDay], or today if never
     * synced). Otherwise a gap can be a deposit that is still being listed, so it is left alone.
     */
    fun mayRecordYield(importTransactions: Boolean, lastSyncDay: Int?, todayDay: Int, downloadedDates: List<Int>): Boolean {
        if (!importTransactions) return false
        val since = lastSyncDay ?: todayDay
        return downloadedDates.none { it >= since }
    }

    /**
     * New cofrinho rows paired with the checking-account row on the other side of the same move:
     * the exact opposite amount, at most 3 days apart, in another account. A row with more than
     * one possible partner, on either side, stays unpaired.
     */
    fun pairTransfers(
        newInvestmentRows: List<TransferCandidate>,
        checkingRows: List<TransferCandidate>,
    ): List<Pair<String, String>> {
        fun matches(investment: TransferCandidate, checking: TransferCandidate) =
            investment.amountCents != 0L && checking.amountCents == -investment.amountCents &&
                checking.accountId != investment.accountId && daysApart(investment.date, checking.date) <= MAX_TRANSFER_DAYS
        return newInvestmentRows.mapNotNull { investment ->
            val partner = checkingRows.filter { matches(investment, it) }.singleOrNull() ?: return@mapNotNull null
            if (newInvestmentRows.count { matches(it, partner) } != 1) return@mapNotNull null
            investment.id to partner.id
        }
    }

    /** [date] (`YYYYMMDD`) moved by [days]. */
    fun shiftDays(date: Int, days: Long): Int =
        day(date).plusDays(days).let { it.year * 10000 + it.monthValue * 100 + it.dayOfMonth }

    private fun daysApart(first: Int, second: Int): Long = abs(ChronoUnit.DAYS.between(day(first), day(second)))

    private fun day(date: Int): LocalDate = LocalDate.of(date / 10000, date / 100 % 100, date % 100)
}
