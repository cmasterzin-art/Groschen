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

    @Test
    fun secondaryConfigurationDoesNotRewriteLegacyRecordAndCanBeRemovedIndependently() {
        val secondary = PluggyProfileSlot.SECONDARY
        store.save("legacy-a", "secret-a", listOf("item-a"))
        val prefs = context.getSharedPreferences(PluggyCredentialStore.PREFS_NAME, Context.MODE_PRIVATE)
        val oldPayload = prefs.getString("payload", null)
        val oldIv = prefs.getString("iv", null)
        store.save("client-b", "secret-b", listOf("item-b", " item-b "), secondary)
        val restarted = PluggyCredentialStore(context)
        assertEquals(setOf(PluggyProfileSlot.PRIMARY, secondary), restarted.loadProfiles().keys)
        assertEquals(oldPayload, prefs.getString("payload", null))
        assertEquals(oldIv, prefs.getString("iv", null))
        assertEquals(listOf("item-b"), restarted.load(secondary)?.itemIds)
        restarted.clear(PluggyProfileSlot.PRIMARY)
        assertEquals(setOf(secondary), restarted.loadProfiles().keys)
        assertTrue(restarted.configured)
        assertNull(restarted.load())
        restarted.clear(secondary)
        assertFalse(restarted.configured)
    }

    @Test
    fun upgradingARealSingleSlotShapeRetainsItsOriginAcrossReplaceRemoveAndMoves() {
        val prefs = context.getSharedPreferences(PluggyCredentialStore.PREFS_NAME, Context.MODE_PRIVATE)
        store.save("original-client", "demo-a", listOf("item-a"))
        // v0.6 only had payload and IV. Remove all newer metadata from the synthetic record.
        prefs.edit().apply { prefs.all.keys.filterNot { it == "payload" || it == "iv" }.forEach { remove(it) } }.commit()
        val original = PluggyProfileIds.applicationTag("original-client")
        assertEquals(original, store.legacyPrimary())
        store.save("replacement-client", "demo-b", listOf("item-b"))
        assertEquals(original, PluggyCredentialStore(context).legacyPrimary())
        store.clear(PluggyProfileSlot.PRIMARY)
        store.save("original-client", "new-demo", listOf("item-a"), PluggyProfileSlot.SECONDARY)
        assertEquals(original, PluggyCredentialStore(context).legacyPrimary())
        assertFalse(prefs.all.toString().contains("original-client"))
    }

    @Test
    fun duplicateApplicationOrItemDoesNotOverwriteExistingProfile() {
        val b = PluggyProfileSlot.SECONDARY
        store.save("client-a", "secret-a", listOf("item-a"))
        store.save("client-b", "secret-b", listOf("item-b"), b)
        val original = store.loadProfiles()
        assertTrue(runCatching { store.save("CLIENT-A", "new", listOf("item-x"), b) }.exceptionOrNull() is IllegalArgumentException)
        assertTrue(runCatching { store.save("client-b", "new", listOf(" ITEM-A "), b) }.exceptionOrNull() is IllegalArgumentException)
        assertEquals(original, store.loadProfiles())
    }

    @Test
    fun unreadableRecordStaysLocalAndDoesNotEraseOtherProfile() {
        val b = PluggyProfileSlot.SECONDARY
        store.save("client-a", "secret-a", listOf("item-a"))
        store.save("client-b", "secret-b", listOf("item-b"), b)
        val prefs = context.getSharedPreferences(PluggyCredentialStore.PREFS_NAME, Context.MODE_PRIVATE)
        // Even copying a valid primary ciphertext into slot two is rejected by its associated data.
        assertTrue(prefs.edit().putString("payload_secondary", prefs.getString("payload", null))
            .putString("iv_secondary", prefs.getString("iv", null)).commit())
        assertNull(store.load(b))
        assertEquals(setOf(PluggyProfileSlot.PRIMARY), store.loadProfiles().keys)
        assertEquals(setOf(PluggyProfileSlot.PRIMARY, b), store.configuredSlots)
        store.clear(PluggyProfileSlot.PRIMARY)
        assertTrue(store.configured)
        assertTrue(store.loadProfiles().isEmpty())
        store.clear(b)
        assertFalse(store.configured)
    }
}
