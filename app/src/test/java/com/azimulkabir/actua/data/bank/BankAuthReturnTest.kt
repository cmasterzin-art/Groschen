package com.azimulkabir.actua.data.bank

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BankAuthReturnTest {
    @Test fun `only Actual's own return address counts`() {
        assertTrue(BankAuthReturn.isReturnLink("actualbudget", "localhost"))
        assertTrue(BankAuthReturn.isReturnLink("ActualBudget", "LOCALHOST"))
    }

    @Test fun `other schemes and hosts are not return links`() {
        assertFalse(BankAuthReturn.isReturnLink("actualbudget", "evil.example"))
        assertFalse(BankAuthReturn.isReturnLink("actua", "localhost"))
        assertFalse(BankAuthReturn.isReturnLink("https", "localhost"))
        assertFalse(BankAuthReturn.isReturnLink(null, null))
    }
}
