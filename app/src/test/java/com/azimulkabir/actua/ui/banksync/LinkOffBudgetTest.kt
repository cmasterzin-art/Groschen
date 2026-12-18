package com.azimulkabir.actua.ui.banksync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkOffBudgetTest {
    @Test fun cofrinhoStartsOffBudget() = assertTrue(startsOffBudget(DiscoveredBankAccount("investment:inv-1", "Cofrinho")))

    @Test fun bankAccountStaysOnBudget() = assertFalse(startsOffBudget(DiscoveredBankAccount("acc-1", "Conta")))

    /** Spec 1b.1: a discovered investment is marked as a cofrinho. */
    @Test fun cofrinhoSubtitleNamesIt() = assertEquals("Cofrinho/investimento · Mercado Pago",
        discoveredSubtitle(DiscoveredBankAccount("investment:inv-1", "Viagem", "Mercado Pago"), "Cofrinho/investimento"))

    @Test fun cofrinhoWithoutBankStillNamesIt() = assertEquals("Cofrinho/investimento",
        discoveredSubtitle(DiscoveredBankAccount("investment:inv-1", "Viagem"), "Cofrinho/investimento"))

    @Test fun bankAccountSubtitleUnchanged() = assertEquals("Mercado Pago",
        discoveredSubtitle(DiscoveredBankAccount("acc-1", "Conta", "Mercado Pago"), "Cofrinho/investimento"))
}
