package com.azimulkabir.actua.data.security

import org.junit.Assert.assertEquals
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** Credential stores must stay out of cloud backup and device-to-device transfer. */
class BackupRulesTest {
    private val credentialStores = setOf(
        "connection.xml",
        "receipt_ai.xml",
        "budget_encryption.xml",
        "trusted_server_certificates.xml",
        "client_certificate.xml",
        "actua_gdrive_auth.xml",
        "groschen_pluggy.xml",
        "gdrive_backup_encryption.xml",
        "webdav_backup.xml",
    )

    /**
     * Also device-local: the receipt photo folder grant, the account/category icon choices, payment account
     * mappings and the bank's "rendendo" figure (a financial value that stays on this device).
     */
    private val deviceBoundStores = credentialStores +
        setOf("actua-receipt-photo-folder.xml", "icon_preferences.xml", "receipt_account_mappings.xml", "groschen_invested_balance.xml", "groschen_bank_snapshots.xml", "groschen_sync_history.xml")

    @Test
    fun `credential stores are excluded from cloud backup and device transfer`() {
        val rules = parse("src/main/res/xml/data_extraction_rules.xml")
        for (section in listOf("cloud-backup", "device-transfer")) {
            val node = rules.getElementsByTagName(section).item(0) as Element
            assertEquals(section, deviceBoundStores, excludedSharedPrefs(node))
        }
    }

    @Test
    fun `credential stores are excluded from legacy full backup`() {
        assertEquals(deviceBoundStores, excludedSharedPrefs(parse("src/main/res/xml/backup_rules.xml")))
    }

    @Test
    fun `receipt photos are excluded from cloud backup, device transfer and legacy full backup`() {
        val rules = parse("src/main/res/xml/data_extraction_rules.xml")
        for (section in listOf("cloud-backup", "device-transfer")) {
            val node = rules.getElementsByTagName(section).item(0) as Element
            assertEquals(section, setOf("ReceiptPhotos"), excludedFiles(node))
        }
        assertEquals(setOf("ReceiptPhotos"), excludedFiles(parse("src/main/res/xml/backup_rules.xml")))
    }

    private fun parse(path: String): Element =
        DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(path)).documentElement

    private fun excludedSharedPrefs(parent: Element): Set<String> {
        val excludes = parent.getElementsByTagName("exclude")
        return (0 until excludes.length).map { excludes.item(it) as Element }
            .filter { it.getAttribute("domain") == "sharedpref" }
            .map { it.getAttribute("path") }
            .toSet()
    }

    private fun excludedFiles(parent: Element): Set<String> {
        val excludes = parent.getElementsByTagName("exclude")
        return (0 until excludes.length).map { excludes.item(it) as Element }
            .filter { it.getAttribute("domain") == "file" }
            .map { it.getAttribute("path") }
            .toSet()
    }
}
