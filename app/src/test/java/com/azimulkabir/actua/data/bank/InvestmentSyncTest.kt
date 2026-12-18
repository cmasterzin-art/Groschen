package com.azimulkabir.actua.data.bank

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test

class InvestmentSyncTest {
    @Test fun smallGainIsYield() = assertEquals(100L, InvestmentSync.yieldCents(bankCents = 100_000, groschenCents = 99_900, days = 30))

    @Test fun onePercentIsStillYield() = assertEquals(1_000L, InvestmentSync.yieldCents(bankCents = 100_000, groschenCents = 99_000, days = 30))

    @Test fun lossIsNotYield() = assertNull(InvestmentSync.yieldCents(bankCents = 99_000, groschenCents = 100_000, days = 30))

    @Test fun bigJumpIsNotYield() = assertNull(InvestmentSync.yieldCents(bankCents = 100_000, groschenCents = 90_000, days = 30))

    @Test fun equalIsNull() = assertNull(InvestmentSync.yieldCents(bankCents = 5_000, groschenCents = 5_000, days = 30))

    @Test fun emptyInvestmentHasNoYield() = assertNull(InvestmentSync.yieldCents(bankCents = 0, groschenCents = 0, days = 30))

    private fun row(id: String, account: String, date: Int, cents: Long) = TransferCandidate(id, account, date, cents)

    @Test fun pairsOppositeAmountsWithinThreeDays() = assertEquals(
        listOf("cofre-1" to "conta-1"),
        InvestmentSync.pairTransfers(
            listOf(row("cofre-1", "cofre", 20261201, 20_000)),
            listOf(row("conta-1", "conta", 20261129, -20_000), row("conta-2", "conta", 20261130, -5_000)),
        ),
    )

    @Test fun fourDaysApartIsNotPaired() = assertEquals(
        emptyList<Pair<String, String>>(),
        InvestmentSync.pairTransfers(listOf(row("c", "cofre", 20261201, 20_000)), listOf(row("k", "conta", 20261127, -20_000))),
    )

    @Test fun ambiguousCandidatesAreNotPaired() = assertEquals(
        emptyList<Pair<String, String>>(),
        InvestmentSync.pairTransfers(
            listOf(row("c", "cofre", 20261201, 20_000)),
            listOf(row("k1", "conta", 20261201, -20_000), row("k2", "conta2", 20261202, -20_000)),
        ),
    )

    @Test fun sameSignIsNotPaired() = assertEquals(
        emptyList<Pair<String, String>>(),
        InvestmentSync.pairTransfers(listOf(row("c", "cofre", 20261201, 20_000)), listOf(row("k", "conta", 20261201, 20_000))),
    )

    @Test fun oneCheckingRowPairsOnlyOnce() = assertEquals(
        emptyList<Pair<String, String>>(),
        InvestmentSync.pairTransfers(
            listOf(row("c1", "cofre", 20261201, 20_000), row("c2", "cofre2", 20261201, 20_000)),
            listOf(row("k", "conta", 20261201, -20_000)),
        ),
    )

    @Test fun pairsAcrossMonthEnd() = assertEquals(
        listOf("c" to "k"),
        InvestmentSync.pairTransfers(listOf(row("c", "cofre", 20261201, -7_000)), listOf(row("k", "conta", 20261130, 7_000))),
    )

    @Test fun shiftDaysCrossesMonthAndYear() {
        assertEquals(20270102, InvestmentSync.shiftDays(20261230, 3))
        assertEquals(20261128, InvestmentSync.shiftDays(20261201, -3))
    }

    /** A R$300 deposit Pluggy has not listed yet, one day after the last sync, is not yield. */
    @Test fun unlistedDepositOneDayLaterIsNotYield() =
        assertNull(InvestmentSync.yieldCents(bankCents = 5_030_000, groschenCents = 5_000_000, days = 1))

    @Test fun oneDayOfRealYieldIsYield() =
        assertEquals(2_000L, InvestmentSync.yieldCents(bankCents = 5_002_000, groschenCents = 5_000_000, days = 1))

    @Test fun capGrowsWithDaysUpToOnePercent() {
        assertEquals(500L, InvestmentSync.yieldCents(bankCents = 100_000, groschenCents = 99_500, days = 5))
        assertNull(InvestmentSync.yieldCents(bankCents = 100_000, groschenCents = 99_400, days = 5))
        assertNull(InvestmentSync.yieldCents(bankCents = 100_000, groschenCents = 98_900, days = 365))
    }

    @Test fun noYieldWhenImportIsOff() =
        assertFalse(InvestmentSync.mayRecordYield(importTransactions = false, lastSyncDay = 20260910, todayDay = 20260916, downloadedDates = emptyList()))

    @Test fun noYieldWhenTheDownloadHasMovementsSinceTheLastSync() =
        assertFalse(InvestmentSync.mayRecordYield(importTransactions = true, lastSyncDay = 20260910, todayDay = 20260916, downloadedDates = listOf(20260801, 20260910)))

    @Test fun yieldWhenOnlyOlderMovementsWereDownloaded() =
        assertTrue(InvestmentSync.mayRecordYield(importTransactions = true, lastSyncDay = 20260910, todayDay = 20260916, downloadedDates = listOf(20260801, 20260909)))

    @Test fun neverSyncedCountsFromToday() {
        assertTrue(InvestmentSync.mayRecordYield(importTransactions = true, lastSyncDay = null, todayDay = 20260916, downloadedDates = listOf(20260915)))
        assertFalse(InvestmentSync.mayRecordYield(importTransactions = true, lastSyncDay = null, todayDay = 20260916, downloadedDates = listOf(20260916)))
    }
}
