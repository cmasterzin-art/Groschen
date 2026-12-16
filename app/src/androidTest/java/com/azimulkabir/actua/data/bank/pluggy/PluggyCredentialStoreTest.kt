package com.azimulkabir.actua.data.bank.pluggy

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.content.Context
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class PluggyCredentialStoreTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val store = PluggyCredentialStore(context)

    @After
    fun tearDown() = store.clear()

    @Test
    fun savesLoadsAndClearsWithoutStoringTheSecretInPlainText() {
        store.save("client-1", "synthetic-secret-123", listOf("item-a", "item-b"))

        assertEquals(PluggyCredentials("client-1", "synthetic-secret-123", listOf("item-a", "item-b")), store.load())
        assertTrue(store.configured)
        val prefsFile = File(context.applicationInfo.dataDir, "shared_prefs/${PluggyCredentialStore.PREFS_NAME}.xml")
        assertFalse(prefsFile.readText().contains("synthetic-secret-123"))

        store.clear()
        assertNull(store.load())
        assertFalse(store.configured)
    }
}
