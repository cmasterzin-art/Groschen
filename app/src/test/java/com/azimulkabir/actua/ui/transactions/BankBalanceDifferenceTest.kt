package com.azimulkabir.actua.ui.transactions

import com.azimulkabir.actua.model.Account
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BankBalanceDifferenceTest {
    private fun linked(
        balance: Long, synced: Long?, source: String? = "pluggyai", closed: Boolean = false, cleared: Long = balance,
    ) = Account(
        name = "Conta", balance = 0, type = "checking", balanceCents = balance, closed = closed,
        clearedCents = cleared, unclearedCents = balance - cleared,
        bankSyncSource = source, lastSyncedBalanceCents = synced,
    )

    @Test fun mercadoPagoMissingMoneyIsTheDifference() = assertEquals(152345L, bankBalanceDifference(linked(0, 152345)))

    @Test fun equalBalancesHaveNoDifference() = assertNull(bankBalanceDifference(linked(5000, 5000)))

    @Test fun unlinkedAccountHasNoDifference() = assertNull(bankBalanceDifference(linked(0, 100, source = null)))

    @Test fun neverSyncedHasNoDifference() = assertNull(bankBalanceDifference(linked(0, null)))

    @Test fun closedAccountHasNoDifference() = assertNull(bankBalanceDifference(linked(0, 100, closed = true)))

    @Test fun cardWithSameDebtHasNoDifference() = assertNull(bankBalanceDifference(linked(-30000, -30000)))

    @Test fun cardOweingMoreAtBankIsNegative() = assertEquals(-10000L, bankBalanceDifference(linked(-20000, -30000)))

    /** A hand-entered expense the bank has not posted yet must not invite a +R$50 adjustment. */
    @Test fun manualEntryNotYetAtBankIsNoDifference() =
        assertNull(bankBalanceDifference(linked(balance = 95000, synced = 100000, cleared = 100000)))

    @Test fun differenceIsAgainstClearedBalance() =
        assertEquals(2000L, bankBalanceDifference(linked(balance = 93000, synced = 100000, cleared = 98000)))

    /** The notice shows the bank's figure and the cleared figure it was compared with. */
    @Test fun noticeShowsBankAndClearedAmounts() {
        val account = linked(balance = 93000, synced = 100000, cleared = 98000)
        assertEquals(100000L to 98000L, bankNoticeAmounts(account, bankBalanceDifference(account)!!))
    }
}
