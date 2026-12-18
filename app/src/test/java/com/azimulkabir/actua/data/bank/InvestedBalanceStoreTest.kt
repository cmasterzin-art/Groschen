package com.azimulkabir.actua.data.bank

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class InvestedBalanceStoreTest {
    @Test fun recordThenReadPerBudget() {
        val store = InvestedBalanceStore(ApplicationProvider.getApplicationContext())
        store.record("b1", mapOf("acc" to 1050L), day = 20261218)
        assertEquals(mapOf("acc" to InvestedBalance(1050L, 20261218)), store.read("b1"))
        assertEquals(emptyMap<String, InvestedBalance>(), store.read("b2"))
    }

    @Test fun laterRecordReplacesOnlyItsAccounts() {
        val store = InvestedBalanceStore(ApplicationProvider.getApplicationContext())
        store.record("b1", mapOf("acc" to 1050L, "other" to 5L), day = 20261217)
        store.record("b1", mapOf("acc" to 2000L), day = 20261218)
        assertEquals(mapOf("acc" to InvestedBalance(2000L, 20261218), "other" to InvestedBalance(5L, 20261217)), store.read("b1"))
    }
}
