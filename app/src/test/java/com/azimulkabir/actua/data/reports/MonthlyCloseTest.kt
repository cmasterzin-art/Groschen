package com.azimulkabir.actua.data.reports

import com.azimulkabir.actua.data.bank.institution.OperationKind
import com.azimulkabir.actua.data.budget.model.ActualAccount
import com.azimulkabir.actua.data.budget.model.ActualAccountType
import com.azimulkabir.actua.data.budget.model.ActualCategory
import com.azimulkabir.actua.data.budget.model.ActualCategoryGroup
import com.azimulkabir.actua.data.budget.model.ActualTransaction
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.*
import org.junit.Test

class MonthlyCloseTest {
    private val december = YearMonth.of(2026, 12)
    private val today = LocalDate.of(2026, 12, 15)
    private fun account(id: String, off: Boolean = false) =
        ActualAccount(id, id, ActualAccountType.CHECKING, off, false, 0.0, 777_00)
    private fun group(id: String, income: Boolean, hidden: Boolean = false) = ActualCategoryGroup(
        id, id, income, hidden, 0.0, listOf(ActualCategory(id, "$id name", id, income, false, 0.0)),
    )
    private fun row(id: String, cents: Long, cat: String? = null, acct: String = "a", day: Int = 20261210, kind: OperationKind? = null) =
        ActualTransaction(id, acct, day, cents, null, null, cat, null, null, false, false, null, false, null, false, null, null, null, null, bankKind = kind)
    private fun data(vararg rows: ActualTransaction) = ReportDataSnapshot(
        listOf(account("a"), account("b"), account("pot", true), account("pot2", true)),
        listOf(group("pay", true), group("food", false), group("travel", false), group("hidden", false, true)), rows.toList(),
    )
    private fun MonthlyClose.status(check: MonthCloseCheck) = steps.single { it.check == check }.status

    @Test fun joinsAllAccountsIncludingClosedAndSplitChildrenOnceWithoutRoundingCents() {
        val initial = data(
            row("salary", 10_000_000_123, "pay"),
            row("meal", -124, "food", "b").copy(isParent = true),
            row("meal-food", -129, "food", "b").copy(parentId = "meal"),
            row("meal-refund", 5, "travel", "b").copy(parentId = "meal"),
            row("tomb", -9999, "food").copy(tombstone = true),
            row("old", 4_000, "pay", "b").copy(startingBalance = true),
            row("ghost", 838, "pay", "other"),
        )
        val report = MonthlyCloseEngine.build(december, today, ReportDataSnapshot(initial.accounts.map {
            if (it.id == "b") it.copy(closed = true) else it
        }, initial.groups, initial.transactions), mapOf("food" to 128L, "travel" to 100L))
        assertEquals(10_000_000_123L, report.incomeCents)
        assertEquals(124L, report.spentCents)
        assertEquals(10_000_000_123L - 124, report.resultCents)
        assertEquals(2, report.bookedCount)
        val limits = requireNotNull(report.limits)
        assertEquals(listOf("food", "travel"), limits.map { it.categoryId })
        assertEquals(-1L, limits.first().remainingCents)
        assertEquals(105L, limits.last().remainingCents)
        assertEquals(MonthCloseStatus.REVIEW, report.status(MonthCloseCheck.LIMITS))
    }

    @Test fun categorizationSeparatesUnexplainedAmountsAndRespectsBankRefundsFeesAndSalary() {
        val close = MonthlyCloseEngine.build(december, today, data(
            row("unknown-in", 991), row("unknown-out", -330), row("fee", -22, kind = OperationKind.FEE),
            row("refund", 89, kind = OperationKind.REFUND), row("pay", 177, kind = OperationKind.SALARY),
            row("loan", 9999, kind = OperationKind.LOAN), row("set-by-user", -3, "food", kind = OperationKind.APPLICATION),
            row("all-off", 777, "pay", "pot"),
        ))
        assertEquals(177L, close.incomeCents)
        assertEquals(-64L, close.spentCents) // Refund exceeds fees + spending, not clamped.
        assertEquals(241L, close.resultCents)
        val unclassified = requireNotNull(close.uncategorized)
        assertEquals(2, unclassified.count)
        assertEquals(991L, unclassified.inCents)
        assertEquals(330L, unclassified.outCents)
        assertEquals(MonthCloseStatus.REVIEW, close.status(MonthCloseCheck.CATEGORIES))
    }

    @Test fun ordinaryCardPaymentsAndInternalTransfersAreNeitherExpensesNorSavedMoney() {
        val close = MonthlyCloseEngine.build(december, today, data(
            row("card", -321, "food").copy(transferId = "other", transferAccountId = "b"),
            row("other", 321, acct = "b").copy(transferId = "card", transferAccountId = "a"),
            row("own", -888, kind = OperationKind.OWN_TRANSFER),
        ))
        assertEquals(0L, close.incomeCents)
        assertEquals(0L, close.spentCents)
        assertNull(close.savedMovementCents)
        assertEquals(0, close.uncategorized!!.count)
    }

    @Test fun chosenMonthStopsAtTodayNeverCountsFutureScheduledOrBankPendingButKeepsPostedSchedule() {
        val list = data(row("before", -505, "food", day = 20261130), row("first", -2, "food", day = 20261201),
            row("now", -7, "food", day = 20261215).copy(scheduleId = "postedRent"),
            row("later", -999, "food", day = 20261216), row("next", -888, "food", day = 20270101),
            row("auth", -100, "food", day = 20261212).copy(pending = true),
            row("uncleared-booked", -3, "travel", day = 20261213).copy(cleared = false))
        val close = MonthlyCloseEngine.build(december, today, list)
        assertEquals(MonthClosePeriod.CURRENT, close.period)
        assertEquals(today, close.through)
        assertEquals(12L, close.spentCents)
        assertEquals(3, close.bookedCount)
        assertEquals(1, close.pendingBankCount)
        assertEquals(MonthCloseStatus.REVIEW, close.status(MonthCloseCheck.MOVEMENTS))
        val prev = MonthlyCloseEngine.build(december.minusMonths(1), today, list)
        assertEquals(MonthClosePeriod.COMPLETED, prev.period)
        assertEquals(LocalDate.of(2026, 11, 30), prev.through)
        assertEquals(505L, prev.spentCents)
        val future = MonthlyCloseEngine.build(december.plusMonths(1), today, list)
        assertEquals(MonthClosePeriod.FUTURE, future.period)
        assertNull(future.through)
        assertNull(future.resultCents)
        assertTrue(future.steps.all { it.status == MonthCloseStatus.UNAVAILABLE })
    }

    @Test fun confirmedPotLegCountedOnceInterestAndInterPotMovesAreNotContributions() {
        val close = MonthlyCloseEngine.build(december, today, data(
            row("source", -101, "food").copy(transferId = "deposit", transferAccountId = "pot"),
            row("deposit", 101, acct = "pot").copy(transferId = "source", transferAccountId = "a"),
            row("withdraw", -6, acct = "pot", kind = OperationKind.REDEMPTION),
            row("buy", 5, acct = "pot").copy(rawSyncedData = """{"type":"BUY"}"""),
            row("pot-interest", 13, acct = "pot").copy(rawSyncedData = """{"type":"INTEREST"}"""),
            row("estimate", 99, acct = "pot").copy(financialId = "groschen-yield-20261201"),
            row("pot-transfer1", -61, acct = "pot").copy(transferId = "pot-transfer2", transferAccountId = "pot2"),
            row("pot-transfer2", 61, acct = "pot2").copy(transferId = "pot-transfer1", transferAccountId = "pot"),
            row("bank-mentions-same-application", -101, kind = OperationKind.APPLICATION),
            row("initial", 444, acct = "pot").copy(startingBalance = true),
        ), reserveAccountIds = setOf("pot", "pot2"))
        assertEquals(100L, close.savedMovementCents)
        assertEquals(13L, close.incomeCents)
        assertEquals(0L, close.spentCents)
        assertNull(close.reservesCents)
    }

    @Test fun withoutListedPotsOnlyExplicitMovementsAreShownNotEveryTransferOrCashSurplus() {
        val close = MonthlyCloseEngine.build(december, today, data(row("salary", 442211, "pay"),
            row("deposit", -51, kind = OperationKind.APPLICATION), row("takeout", 73, kind = OperationKind.REDEMPTION),
            row("own", -884, kind = OperationKind.OWN_TRANSFER)))
        assertEquals(-22L, close.savedMovementCents)
        assertEquals(442211L, close.resultCents)
        assertNull(close.reservesCents)
    }

    @Test fun knownZeroAndUnavailableAreDistinctAndCurrentAccountBalancesDoNotSupplyPastDebtOrReserve() {
        val m = MonthlyCloseSnapshot(today, debtCents = 0L, reservesCents = 55L)
        val now = MonthlyCloseEngine.build(december, today, data(), mapOf("travel" to 50L), setOf("pot"), m)
        assertEquals(0L, now.resultCents)
        assertEquals(0L, now.debtCents)
        assertEquals(0L, now.savedMovementCents)
        assertEquals(55L, now.reservesCents)
        assertEquals(50L, now.limits!!.single().remainingCents)
        val before = MonthlyCloseEngine.build(december.minusMonths(1), today, data(), snapshot = m)
        assertNull(before.debtCents)
        assertNull(before.reservesCents)
        assertNull(before.limits)
        assertEquals(MonthCloseStatus.UNAVAILABLE, before.status(MonthCloseCheck.LIMITS))
        assertEquals(MonthCloseStatus.UNAVAILABLE, before.status(MonthCloseCheck.DEBT))
        val history = MonthlyCloseEngine.build(december.minusMonths(1), today, data(), snapshot =
            MonthlyCloseSnapshot(december.minusMonths(1).atEndOfMonth(), debtCents = 8L, reservesCents = -1L))
        assertEquals(8L, history.debtCents)
        assertNull(history.reservesCents)
        val none = MonthlyCloseEngine.build(december, today, null, snapshot = m)
        assertNull(none.incomeCents)
        assertNull(none.uncategorized)
        assertNull(none.bookedCount)
        assertTrue(none.steps.all { it.status == MonthCloseStatus.UNAVAILABLE })
    }

    @Test fun limitsRequirePositiveVisibleExpenseAllocationsAndTrueMonthScope() {
        val close = MonthlyCloseEngine.build(december, today, data(row("old", -11, "food", day = 20261130),
            row("new", -30, "food"), row("refund", 5, "food"), row("future", -14, "food", day = 20261219)),
            mapOf("pay" to 200L, "food" to 25L, "travel" to 0L, "hidden" to 99L, "not-live" to 10L))
        val limit = close.limits!!.single()
        assertEquals("food", limit.categoryId)
        assertEquals(0L, limit.remainingCents)
        assertFalse(limit.exceeded)
        assertEquals(MonthCloseStatus.READY, close.status(MonthCloseCheck.LIMITS))
    }

    @Test fun unknownReserveRowDoesNotMasqueradeAsZeroDeposit() {
        val close = MonthlyCloseEngine.build(december, today, data(row("unexplained-adjustment", 85, acct = "pot")),
            reserveAccountIds = setOf("pot"))
        assertNull(close.savedMovementCents)
        assertNull(close.reservesCents)
    }

    @Test fun leapMonthAndNextYearUseTheLastPostedCalendarDayRatherThanAnEstimatedDuration() {
        val month = YearMonth.of(2024, 2)
        val close = MonthlyCloseEngine.build(month, today, data(row("jan-end", 77, "pay", day = 20240131),
            row("feb-leap", 31, "pay", day = 20240229), row("march", -99, "food", day = 20240301)))
        assertEquals(month.atEndOfMonth(), close.through)
        assertEquals(31L, close.resultCents)
    }
}
