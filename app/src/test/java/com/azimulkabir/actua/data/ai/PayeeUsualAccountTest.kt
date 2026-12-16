package com.azimulkabir.actua.data.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PayeeUsualAccountTest {
    @Test
    fun picksTheClearMostUsedAccount() {
        assertEquals("amex", PayeeUsualAccount.pick(listOf("amex", "chequing", "amex")))
    }

    @Test
    fun aTieKeepsTheDefault() {
        assertNull(PayeeUsualAccount.pick(listOf("amex", "chequing")))
        assertNull(PayeeUsualAccount.pick(listOf("a", "a", "b", "b", "c")))
    }

    @Test
    fun noHistoryKeepsTheDefault() {
        assertNull(PayeeUsualAccount.pick(emptyList()))
    }

    @Test
    fun aSingleTransactionIsAClearWinner() {
        assertEquals("amex", PayeeUsualAccount.pick(listOf("amex")))
    }
}
