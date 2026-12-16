package com.azimulkabir.actua.data.bank.pluggy

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PluggyDailyDecisionTest {
    @Test fun runsWithCredentialsLinkedAccountsAndAnActiveBudget() {
        assertTrue(PluggyDailySync.shouldRun(credentialsPresent = true, linkedPluggyAccounts = 1, activeBudget = true))
    }

    @Test fun skipsWhenAnythingIsMissing() {
        assertFalse(PluggyDailySync.shouldRun(credentialsPresent = false, linkedPluggyAccounts = 2, activeBudget = true))
        assertFalse(PluggyDailySync.shouldRun(credentialsPresent = true, linkedPluggyAccounts = 0, activeBudget = true))
        assertFalse(PluggyDailySync.shouldRun(credentialsPresent = true, linkedPluggyAccounts = 2, activeBudget = false))
    }
}
