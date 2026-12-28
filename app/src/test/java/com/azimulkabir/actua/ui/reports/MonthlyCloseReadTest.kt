package com.azimulkabir.actua.ui.reports

import com.azimulkabir.actua.data.budget.model.ActualTransaction
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.*
import org.junit.Test

class MonthlyCloseReadTest {
    private val today = LocalDate.of(2026, 12, 28)
    private fun row(cents: Long, day: Int = 20261105, account: String = "tracked") =
        ActualTransaction("id", account, day, cents, null, null, null, null, null, false, false, null,
            false, null, false, null, null, null, null)

    @Test fun selectorSkipsEmptyFutureAndInvalidDatesButAlwaysIncludesCurrentMonth() {
        assertEquals(listOf(YearMonth.of(2024, 2), YearMonth.of(2026, 5), YearMonth.from(today)),
            monthlyReviewMonths(today, sequenceOf(20240229, 20260512, 20260519, 20260931, 20261230, 20270110, -1)))
        assertEquals(listOf(YearMonth.from(today)), monthlyReviewMonths(today, emptySequence()))
    }

    @Test fun trackedBookBalancesExcludePendingFutureParentsAndOtherAccounts() {
        val rows = listOf(row(-10000).copy(startingBalance = true), row(1000).copy(parentId = "p"),
            row(1000).copy(isParent = true), row(50).copy(tombstone = true), row(2100).copy(pending = true),
            row(400, 20270101), row(-60, account = "untracked"))
        assertEquals(9000L, trackedCloseBalance(setOf("tracked"), rows, today, true))
        assertNull(trackedCloseBalance(setOf("tracked"), rows, today, false))
    }

    @Test fun unobservedAccountsAndEstimatedBalancesAreNotZero() {
        val rows = listOf(row(2000), row(-2000))
        assertEquals(0L, trackedCloseBalance(setOf("tracked"), rows, today, false))
        assertNull(trackedCloseBalance(setOf("tracked", "unobserved"), rows, today, false))
        assertNull(trackedCloseBalance(emptySet(), rows, today, false))
        assertNull(trackedCloseBalance(setOf("tracked"), rows + row(5).copy(financialId = "groschen-yield-test"), today, false))
    }
}
