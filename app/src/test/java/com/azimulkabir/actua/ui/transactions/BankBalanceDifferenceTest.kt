package com.azimulkabir.actua.ui.transactions

import com.azimulkabir.actua.model.Account
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BankBalanceDifferenceTest {
    private fun linked(balance: Long, synced: Long?, source: String? = "pluggyai", closed: Boolean = false) = Account(
        name = "Conta", balance = 0, type = "checking", balanceCents = balance, closed = closed,
        bankSyncSource = source, lastSyncedBalanceCents = synced,
    )

    @Test fun mercadoPagoMissingMoneyIsTheDifference() = assertEquals(152345L, bankBalanceDifference(linked(0, 152345)))

    @Test fun equalBalancesHaveNoDifference() = assertNull(bankBalanceDifference(linked(5000, 5000)))

    @Test fun unlinkedAccountHasNoDifference() = assertNull(bankBalanceDifference(linked(0, 100, source = null)))

    @Test fun neverSyncedHasNoDifference() = assertNull(bankBalanceDifference(linked(0, null)))

    @Test fun closedAccountHasNoDifference() = assertNull(bankBalanceDifference(linked(0, 100, closed = true)))

    @Test fun cardWithSameDebtHasNoDifference() = assertNull(bankBalanceDifference(linked(-30000, -30000)))

    @Test fun cardOweingMoreAtBankIsNegative() = assertEquals(-10000L, bankBalanceDifference(linked(-20000, -30000)))
}
