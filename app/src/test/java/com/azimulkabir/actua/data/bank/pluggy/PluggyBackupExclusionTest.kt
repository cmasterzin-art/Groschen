package com.azimulkabir.actua.data.bank.pluggy

import com.azimulkabir.actua.data.settingsbackup.SettingsBackupPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PluggyBackupExclusionTest {
    @Test
    fun `pluggy preferences never go into the settings backup`() {
        listOf("client_id", "client_secret", "item_ids", "payload", "iv", "payload_secondary", "iv_secondary").forEach { key ->
            assertFalse(key, SettingsBackupPolicy.isIncluded(PluggyCredentialStore.PREFS_NAME, key))
        }
        assertTrue(PluggyCredentialStore.PREFS_NAME in SettingsBackupPolicy.excluded)
    }

    @Test
    fun `credentials toString hides the secret`() {
        val text = PluggyCredentials("client-1", "super-secret-value", listOf("item-1")).toString()
        assertFalse(text, text.contains("super-secret-value"))
        assertFalse(text, text.contains("client-1"))
        assertFalse(text, text.contains("item-1"))
    }
}
