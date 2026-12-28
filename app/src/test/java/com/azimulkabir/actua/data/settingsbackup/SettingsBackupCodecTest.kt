package com.azimulkabir.actua.data.settingsbackup

import com.azimulkabir.actua.data.budget.gdrive.BackupEncryptionException
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

class SettingsBackupCodecTest {
    private val password = "correct horse".toCharArray()

    private fun snapshot(login: LoginSnapshot? = null) = SettingsSnapshot(
        createdAt = "2026-12-03T00:00:00Z",
        preferences = mapOf(
            "display_preferences" to mapOf<String, Any>(
                "dark" to true, "scale" to 1.25f, "count" to 3, "stamp" to 99L, "name" to "Demo",
                "tags" to setOf("b", "a"),
            ),
            "notification_import" to mapOf<String, Any>(
                "enabled" to true, "debitKeywords" to setOf("spent"), "queue" to "[{\"secret\":1}]",
                "automationToken" to "TOKEN-VALUE",
            ),
            "connection" to mapOf<String, Any>("token" to "TOKEN-VALUE"),
        ),
        serverUrl = "https://budget.example.test",
        fallbackServerUrl = "",
        login = login,
    )

    @Test fun roundTripKeepsAllowlistedValuesAndTypes() {
        val decoded = SettingsBackupCodec.decode(SettingsBackupCodec.encode(snapshot(), password), password)
        val display = decoded.preferences.getValue("display_preferences")
        assertEquals(true, display["dark"])
        assertEquals(1.25f, display["scale"])
        assertEquals(3, display["count"])
        assertEquals(99L, display["stamp"])
        assertEquals("Demo", display["name"])
        assertEquals(setOf("a", "b"), display["tags"])
        assertEquals("https://budget.example.test", decoded.serverUrl)
    }

    @Test fun excludedFilesAndKeysNeverComeBack() {
        val decoded = SettingsBackupCodec.decode(SettingsBackupCodec.encode(snapshot(), password), password)
        assertFalse("connection" in decoded.preferences)
        val capture = decoded.preferences.getValue("notification_import")
        assertEquals(setOf("enabled", "debitKeywords"), capture.keys)
    }

    @Test fun withoutTheToggleNoTokenHeaderOrKeyAppearsInThePlainJson() {
        val json = SettingsBackupCodec.toJson(snapshot(login = null)).toString()
        assertFalse(json.contains("login"))
        assertFalse(json.contains("TOKEN-VALUE"))
        assertNull(SettingsBackupCodec.decode(SettingsBackupCodec.encode(snapshot(), password), password).login)
    }

    @Test fun loginRoundTripsOnlyInsideTheEncryptedFile() {
        val login = LoginSnapshot(
            token = "LOGIN-TOKEN",
            customHeaders = mapOf("CF-Access-Client-Id" to "id"),
            budgetKeys = listOf(BudgetKeyEntry("file-1", "key-1", byteArrayOf(1, 2, 3))),
        )
        val bytes = SettingsBackupCodec.encode(snapshot(login), password)
        assertFalse(String(bytes, Charsets.ISO_8859_1).contains("LOGIN-TOKEN"))
        val decoded = SettingsBackupCodec.decode(bytes, password).login!!
        assertEquals("LOGIN-TOKEN", decoded.token)
        assertEquals(mapOf("CF-Access-Client-Id" to "id"), decoded.customHeaders)
        assertEquals("file-1", decoded.budgetKeys.single().fileId)
        assertTrue(byteArrayOf(1, 2, 3).contentEquals(decoded.budgetKeys.single().key))
    }

    @Test fun oversizedSettingsArchiveIsRejectedBeforeRestore() {
        org.junit.Assert.assertThrows(InvalidSettingsBackupException::class.java) {
            SettingsBackupCodec.decode(ByteArray(SettingsBackupCodec.MAX_FILE_BYTES + 1), password)
        }
    }

    @Test fun cannotCreateASettingsFileWithAMissingPassword() {
        listOf(charArrayOf(), "   ".toCharArray()).forEach { missing ->
            org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
                SettingsBackupCodec.encode(snapshot(), missing)
            }
        }
    }

    @Test fun wrongPasswordFailsWithoutReturningData() {
        val bytes = SettingsBackupCodec.encode(snapshot(), password)
        try {
            SettingsBackupCodec.decode(bytes, "wrong".toCharArray())
            fail("expected an authentication failure")
        } catch (_: BackupEncryptionException) {
        }
    }

    @Test fun corruptedFileFails() {
        val bytes = SettingsBackupCodec.encode(snapshot(), password)
        bytes[bytes.size - 3] = (bytes[bytes.size - 3] + 1).toByte()
        try {
            SettingsBackupCodec.decode(bytes, password)
            fail("expected a failure")
        } catch (_: Exception) {
        }
    }

    @Test fun newerVersionAndGarbageAreRejected() {
        try {
            SettingsBackupCodec.fromJson(JSONObject().put("version", SettingsBackupCodec.VERSION + 1).toString())
            fail("expected unsupported")
        } catch (_: UnsupportedSettingsBackupException) {
        }
        try {
            SettingsBackupCodec.fromJson("not json")
            fail("expected invalid")
        } catch (_: InvalidSettingsBackupException) {
        }
    }

    @Test fun handEditedFileCannotSmuggleExcludedPreferences() {
        val json = JSONObject()
            .put("version", 1)
            .put(
                "preferences",
                JSONObject().put(
                    "budget_encryption",
                    JSONObject().put("encryptKey.x", JSONObject().put("t", "s").put("v", "evil")),
                ).put(
                    "app_lock_preferences",
                    JSONObject().put("enabled", JSONObject().put("t", "b").put("v", true)),
                ),
            )
        val decoded = SettingsBackupCodec.fromJson(json.toString())
        assertEquals(setOf("app_lock_preferences"), decoded.preferences.keys)
    }

    @Test fun includedAndExcludedFilesAreDisjointAndCoverAndroidTransferExclusions() {
        assertTrue(SettingsBackupPolicy.included.keys.intersect(SettingsBackupPolicy.excluded).isEmpty())
        val rules = File("src/main/res/xml/data_extraction_rules.xml").readText()
        Regex("""domain="sharedpref" path="([^"]+)\.xml"""").findAll(rules).map { it.groupValues[1] }.toSet()
            .forEach { assertTrue("$it must be classified as excluded", it in SettingsBackupPolicy.excluded) }
    }
}
