package com.azimulkabir.actua.ui.banksync

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkOffBudgetTest {
    @Test fun cofrinhoStartsOffBudget() = assertTrue(startsOffBudget(DiscoveredBankAccount("investment:inv-1", "Cofrinho")))

    @Test fun bankAccountStaysOnBudget() = assertFalse(startsOffBudget(DiscoveredBankAccount("acc-1", "Conta")))
}
