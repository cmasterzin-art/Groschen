package com.azimulkabir.actua.data.security

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import com.azimulkabir.actua.data.receipts.ReceiptAiConfig
import com.azimulkabir.actua.data.receipts.ReceiptAiProvider
import com.azimulkabir.actua.data.settingsbackup.SettingsBackupPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ReceiptAiCredentialTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val store = CredentialStore(context)
    private val preferences = context.getSharedPreferences("receipt_ai", Context.MODE_PRIVATE)

    @Before
    @After
    fun reset() = store.removeReceiptAi()

    @Test
    fun receiptAiStartsOffAndKeepsTheKeyEncryptedUntilRemoved() {
        assertFalse(store.receiptAiEnabled)
        assertNull(store.receiptAiConfig())
        val key = "synthetic-provider-test-key"
        store.enableReceiptAi(ReceiptAiConfig(ReceiptAiProvider.OPENAI, "", "gpt-4.1-mini", key, true))
        assertTrue(store.receiptAiEnabled)
        assertEquals(key, CredentialStore(context).receiptAiConfig()?.apiKey)
        assertFalse(preferences.all.values.any { key in it.toString() })
        assertTrue("receipt_ai" in SettingsBackupPolicy.excluded)

        store.disableReceiptAi()
        assertFalse(store.receiptAiEnabled)
        assertEquals(key, store.receiptAiConfig()?.apiKey)

        store.removeReceiptAi()
        assertFalse(store.receiptAiEnabled)
        assertNull(store.receiptAiConfig())
        assertTrue(preferences.all.isEmpty())
    }
}
