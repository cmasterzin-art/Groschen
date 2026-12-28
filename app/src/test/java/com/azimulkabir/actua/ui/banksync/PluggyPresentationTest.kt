package com.azimulkabir.actua.ui.banksync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PluggyPresentationTest {
    @Test fun timestampsRequireValidPositiveEpochMilliseconds() {
        listOf(null, "", " ", "0", "-5", "not a date", Long.MAX_VALUE.toString()).forEach {
            assertNull(recordedBankSyncMillis(it))
        }
        assertEquals(1_760_000_000_000L, recordedBankSyncMillis(" 1760000000000 "))
    }

    @Test fun consentAndPartialFailuresAreRetryableWithoutChangingProfiles() {
        val available = DiscoveryState.Available(listOf(DiscoveredBankAccount("fixture", "Itaú fixture")))
        assertTrue(available.copy(problems = listOf("Synthetic warning")).needsPluggyDiscoveryRetry())
        assertTrue(DiscoveryState.Error("Synthetic error").needsPluggyDiscoveryRetry())
        assertTrue(DiscoveryState.Pending("Synthetic pending").needsPluggyDiscoveryRetry())
        assertFalse(available.copy(notes = listOf("Synthetic note")).needsPluggyDiscoveryRetry())
        assertFalse(DiscoveryState.Available(emptyList()).needsPluggyDiscoveryRetry())
        assertFalse(DiscoveryState.Idle.needsPluggyDiscoveryRetry())
        assertFalse(DiscoveryState.Loading.needsPluggyDiscoveryRetry())
    }
}
