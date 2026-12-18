package com.azimulkabir.actua.data.bank

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InvestmentSyncTest {
    @Test fun smallGainIsYield() = assertEquals(100L, InvestmentSync.yieldCents(bankCents = 100_000, groschenCents = 99_900))

    @Test fun onePercentIsStillYield() = assertEquals(1_000L, InvestmentSync.yieldCents(bankCents = 100_000, groschenCents = 99_000))

    @Test fun lossIsNotYield() = assertNull(InvestmentSync.yieldCents(bankCents = 99_000, groschenCents = 100_000))

    @Test fun bigJumpIsNotYield() = assertNull(InvestmentSync.yieldCents(bankCents = 100_000, groschenCents = 90_000))

    @Test fun equalIsNull() = assertNull(InvestmentSync.yieldCents(bankCents = 5_000, groschenCents = 5_000))

    @Test fun emptyInvestmentHasNoYield() = assertNull(InvestmentSync.yieldCents(bankCents = 0, groschenCents = 0))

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
}
