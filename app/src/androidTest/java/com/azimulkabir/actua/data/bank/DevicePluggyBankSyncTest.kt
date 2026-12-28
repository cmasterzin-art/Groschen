package com.azimulkabir.actua.data.bank

import android.database.sqlite.SQLiteDatabase
import androidx.test.platform.app.InstrumentationRegistry
import com.azimulkabir.actua.data.bank.pluggy.PluggyAiSource
import com.azimulkabir.actua.data.bank.pluggy.PluggyCredentials
import com.azimulkabir.actua.data.bank.pluggy.PluggyOrigins
import com.azimulkabir.actua.data.bank.pluggy.PluggyProfileIds
import com.azimulkabir.actua.data.bank.pluggy.PluggyProfileSlot
import com.azimulkabir.actua.data.bank.pluggy.DevicePluggyProfilesSource
import com.azimulkabir.actua.data.budget.ActualBudgetDatabase
import com.azimulkabir.actua.data.budget.ActualEntityWriter
import com.azimulkabir.actua.data.budget.ActualTransactionWriter
import com.azimulkabir.actua.data.network.ActualHttpResponse
import com.azimulkabir.actua.data.network.ActualHttpTransport
import com.azimulkabir.actua.data.network.ActualServerClient
import com.azimulkabir.actua.data.network.BankSyncDownload
import com.azimulkabir.actua.data.network.BankSyncTransaction
import com.azimulkabir.actua.data.network.ProviderAccountsResult
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File
import java.util.UUID

/** A local budget with no Actual server: Pluggy accounts sync on the device, other providers say why they can't. */
class DevicePluggyBankSyncTest {
    private val fake = object : PluggyAiSource {
        override fun accounts() = ProviderAccountsResult.Available(emptyList())
        override fun download(accountId: String, startDate: String) = BankSyncDownload(
            accountId,
            listOf(BankSyncTransaction("t1", 20260910, -1234, "Padaria", null, booked = true)),
            "ok",
            balanceCents = 50_00,
        )
    }

    @Test fun pluggyRowsImportWithoutServerAndOtherProvidersExplainWhy() = withDatabase { database ->
        val result = BankSyncService(
            database = database,
            transactions = ActualTransactionWriter(database = database, nodeId = "5252525252525252", nowMillis = { FIXED }),
            entities = ActualEntityWriter(database = database, nodeId = "6363636363636363", nowMillis = { FIXED }),
            server = null,
            today = { java.time.LocalDate.of(2026, 9, 16) },
            pluggy = fake,
            noServerMessage = "needs an Actual server",
        ).sync(serverUrl = null, token = null)

        assertEquals(1, result.imported)
        assertEquals(listOf("Checking: needs an Actual server"), result.problems)
        assertNull(database.fetchBankSyncAccounts().single { it.id == "checking" }.status)
    }

    @Test fun localPluggyWithoutCredentialsDoesNotAskForAnActualServer() = withDatabase { database ->
        val result = BankSyncService(
            database = database,
            transactions = ActualTransactionWriter(database = database, nodeId = "5252525252525252", nowMillis = { FIXED }),
            entities = ActualEntityWriter(database = database, nodeId = "6363636363636363", nowMillis = { FIXED }),
            server = null,
            missingPluggyCredentials = "save credentials on this device",
        ).sync(serverUrl = null, token = null, accountId = "nubank")
        assertEquals(listOf("Nubank: save credentials on this device"), result.problems)
        assertNull(database.fetchBankSyncAccounts().single { it.id == "nubank" }.status)
    }

    @Test fun removedDevicePrimaryCannotFallbackToActualButAnActualLinkStillUsesTheServer() = withDatabase { database ->
        val paths = mutableListOf<String>()
        val server = ActualServerClient(ActualHttpTransport { request ->
            paths += request.url.path
            ActualHttpResponse(200, """{"status":"ok","data":{"transactions":{"all":[]}}}""".encodeToByteArray())
        })
        val oldTag = PluggyProfileIds.applicationTag("former-primary")
        val replacement = DevicePluggyProfilesSource(mapOf(PluggyProfileSlot.PRIMARY to PluggyCredentials("new-primary", "test-key", listOf("new-item")))) { _, _ ->
            error("A colliding raw link must not reach this unrelated application")
        }
        fun run(origin: String, device: PluggyAiSource?) = BankSyncService(
            database, ActualTransactionWriter(database = database, nodeId = "5252525252525252", nowMillis = { FIXED }),
            ActualEntityWriter(database = database, nodeId = "6363636363636363", nowMillis = { FIXED }), server,
            pluggy = device, pluggyOrigin = { origin },
        ).sync("https://actual.test", "fixture", accountId = "nubank")
        val initialRows = database.fetchTransactions("nubank").map { it.id }
        assertEquals(false, run(oldTag, replacement).outcomes.single().downloaded)
        assertEquals(false, run(oldTag, null).outcomes.single().downloaded)
        assertEquals(false, run(PluggyOrigins.UNKNOWN, replacement).outcomes.single().downloaded)
        assertTrue(paths.isEmpty())
        assertEquals(initialRows, database.fetchTransactions("nubank").map { it.id })
        assertTrue(run(PluggyOrigins.SERVER, replacement).problems.isEmpty())
        assertEquals(listOf("/pluggyai/transactions"), paths)
    }

    @Test fun aMissingSecondaryProfileNeverSendsItsAccountIdToAnAuthenticatedActualServer() {
        val key = PluggyProfileIds.external(PluggyProfileSlot.SECONDARY, "test-client-b", "provider-1")
        withDatabase("UPDATE accounts SET account_id = '$key' WHERE id = 'nubank'") { database ->
            val paths = mutableListOf<String>()
            val server = ActualServerClient(ActualHttpTransport { request ->
                paths += request.url.path
                error("Unexpected remote request")
            })
            val result = BankSyncService(
                database, ActualTransactionWriter(database = database, nodeId = "5252525252525252", nowMillis = { FIXED }),
                ActualEntityWriter(database = database, nodeId = "6363636363636363", nowMillis = { FIXED }), server,
                missingPluggyCredentials = "missing device credentials",
            ).sync("https://actual.test", "fixture-token", accountId = "nubank")
            assertTrue(paths.isEmpty())
            assertEquals(listOf("Nubank: missing device credentials"), result.problems)
            assertNull(database.fetchBankSyncAccounts().single { it.id == "nubank" }.status)
        }
    }

    @Test fun equalProviderIdsSyncBothAccountsIdempotentlyAndFailureInOneDoesNotAbortTheOther() {
        val a = PluggyCredentials("fixture-A", "sample-A", listOf("test-item-A"))
        val b = PluggyCredentials("fixture-B", "sample-B", listOf("test-item-B"))
        val key = PluggyProfileIds.external(PluggyProfileSlot.SECONDARY, b.clientId, "pluggy-acc-1")
        withDatabase("INSERT INTO accounts(id,name,type,account_id,account_sync_source) VALUES ('second','Second','checking','$key','pluggyai')") { database ->
            var rejectA = true
            val device = DevicePluggyProfilesSource(mapOf(PluggyProfileSlot.PRIMARY to a, PluggyProfileSlot.SECONDARY to b)) { slot, _ ->
                object : PluggyAiSource {
                    override fun accounts() = ProviderAccountsResult.Available(emptyList())
                    override fun download(accountId: String, startDate: String): BankSyncDownload {
                        assertEquals("pluggy-acc-1", accountId)
                        if (slot == PluggyProfileSlot.PRIMARY && rejectA) throw java.io.IOException("test")
                        val amount = if (slot == PluggyProfileSlot.PRIMARY) -11L else -22L
                        return BankSyncDownload(accountId, listOf(BankSyncTransaction("shared-tx", 20260910, amount,
                            "Fixture", null, booked = true)), "ok", balanceCents = 5000)
                    }
                }
            }
            val service = BankSyncService(
                database, ActualTransactionWriter(database = database, nodeId = "5252525252525252", nowMillis = { FIXED }),
                ActualEntityWriter(database = database, nodeId = "6363636363636363", nowMillis = { FIXED }), server = null,
                today = { java.time.LocalDate.of(2026, 9, 16) }, pluggy = device,
            )
            val ids = setOf("nubank", "second")
            val first = service.sync(null, null, onlyAccountIds = ids)
            assertEquals(1, first.imported)
            assertEquals(1, first.problems.size)
            rejectA = false
            val second = service.sync(null, null, onlyAccountIds = ids)
            assertTrue(second.problems.isEmpty())
            assertEquals(1, second.imported)
            assertEquals(0, service.sync(null, null, onlyAccountIds = ids).imported)
            assertEquals(-11L, database.fetchTransactions("nubank").single { it.financialId == "shared-tx" }.amountCents)
            assertEquals(-22L, database.fetchTransactions("second").single { it.financialId == "shared-tx" }.amountCents)
        }
    }

    @Test fun investmentYieldRecordedOncePerDay() = withDatabase(
        "INSERT INTO accounts(id,name,type,account_id,account_sync_source) VALUES " +
            "('cofre','Cofrinho','checking','investment:inv-1','pluggyai')",
        "INSERT INTO transactions(id,acct,date,amount,cleared,tombstone) VALUES ('seed','cofre',20260901,100000,1,0)",
    ) { database ->
        val bank = object : PluggyAiSource {
            override fun accounts() = ProviderAccountsResult.Available(emptyList())
            override fun download(accountId: String, startDate: String) =
                BankSyncDownload(accountId, emptyList(), "ok", balanceCents = 100_050)
        }
        repeat(2) {
            BankSyncService(
                database = database,
                transactions = ActualTransactionWriter(database = database, nodeId = "5252525252525252", nowMillis = { FIXED }),
                entities = ActualEntityWriter(database = database, nodeId = "6363636363636363", nowMillis = { FIXED }),
                server = null,
                today = { java.time.LocalDate.of(2026, 9, 16) },
                pluggy = bank,
                yieldPayee = "Rendimento",
            ).sync(serverUrl = null, token = null, accountId = "cofre")
        }
        assertEquals(100_050L, database.fetchAccounts().single { it.id == "cofre" }.balanceCents)
    }

    /** A R$6 deposit on R$1,000 a day after the last sync is not recorded as yield. */
    @Test fun unlistedDepositIsNotYield() = withDatabase(
        "INSERT INTO accounts(id,name,type,account_id,account_sync_source,last_sync) VALUES " +
            "('cofre','Cofrinho','checking','investment:inv-1','pluggyai','" +
            java.time.LocalDate.of(2026, 9, 15).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() + "')",
        "INSERT INTO transactions(id,acct,date,amount,cleared,tombstone) VALUES ('seed','cofre',20260901,100000,1,0)",
    ) { database ->
        val bank = object : PluggyAiSource {
            override fun accounts() = ProviderAccountsResult.Available(emptyList())
            override fun download(accountId: String, startDate: String) =
                BankSyncDownload(accountId, emptyList(), "ok", balanceCents = 100_600)
        }
        BankSyncService(
            database = database,
            transactions = ActualTransactionWriter(database = database, nodeId = "5252525252525252", nowMillis = { FIXED }),
            entities = ActualEntityWriter(database = database, nodeId = "6363636363636363", nowMillis = { FIXED }),
            server = null,
            today = { java.time.LocalDate.of(2026, 9, 16) },
            pluggy = bank,
            yieldPayee = "Rendimento",
        ).sync(serverUrl = null, token = null, accountId = "cofre")
        assertEquals(100_000L, database.fetchAccounts().single { it.id == "cofre" }.balanceCents)
    }

    /** A saved Pluggy → budget category map categorizes a new uncategorized Pluggy row. */
    @Test fun pluggyCategoryMapCategorizesNewRows() = categoryMapSync(offBudget = false) { database ->
        val rows = database.fetchTransactions(accountId = "nubank", limit = 10)
        assertEquals("c-food", rows.single { it.amountCents == -1000L }.categoryId)
        assertNull(rows.single { it.amountCents == -2000L }.categoryId)
    }

    @Test fun offBudgetPluggyRowStaysUncategorized() = categoryMapSync(offBudget = true) { database ->
        assertTrue(database.fetchTransactions(accountId = "nubank", limit = 10).all { it.categoryId == null })
    }

    private fun categoryMapSync(offBudget: Boolean, check: (ActualBudgetDatabase) -> Unit) = withDatabase(
        "UPDATE accounts SET offbudget = ${if (offBudget) 1 else 0} WHERE id = 'nubank'",
        "INSERT INTO transactions(id,acct,date,amount,cleared,tombstone) VALUES ('seed','nubank',20260901,0,1,0)",
        "INSERT INTO categories(id,name,cat_group,tombstone) VALUES ('c-food','Alimentação','g1',0)",
        "CREATE TABLE IF NOT EXISTS preferences (id TEXT PRIMARY KEY, value TEXT)",
        "INSERT INTO preferences(id,value) VALUES ('groschen-bank-category-map','{\"11000000\":\"c-food\"}')",
    ) { database ->
        fun row(id: String, cents: Long, category: String) = BankSyncTransaction(
            financialId = id, date = 20260915, amountCents = cents, payeeName = "Loja $id", notes = null, booked = true,
            rawJson = """{"id":"$id","categoryId":"$category","category":"Synthetic"}""",
        )
        val bank = object : PluggyAiSource {
            override fun accounts() = ProviderAccountsResult.Available(emptyList())
            override fun download(accountId: String, startDate: String) = BankSyncDownload(
                accountId, listOf(row("t1", -1000, "11000000"), row("t2", -2000, "99000000")), "ok", balanceCents = 0,
            )
        }
        BankSyncService(
            database = database,
            transactions = ActualTransactionWriter(database = database, nodeId = "5252525252525252", nowMillis = { FIXED }),
            entities = ActualEntityWriter(database = database, nodeId = "6363636363636363", nowMillis = { FIXED }),
            server = null,
            today = { java.time.LocalDate.of(2026, 9, 16) },
            pluggy = bank,
        ).sync(serverUrl = null, token = null, accountId = "nubank")
        check(database)
    }

    private fun withDatabase(vararg extraSql: String, block: (ActualBudgetDatabase) -> Unit) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File(context.cacheDir, "device-pluggy-${UUID.randomUUID()}.sqlite")
        try {
            SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
                BankSyncFailureTest.SCHEMA.forEach(db::execSQL)
                db.execSQL(
                    "INSERT INTO accounts(id,name,type,account_id,account_sync_source) VALUES " +
                        "('nubank','Nubank','checking','pluggy-acc-1','pluggyai')",
                )
                extraSql.forEach(db::execSQL)
            }
            ActualBudgetDatabase.open(file).use(block)
        } finally {
            file.delete()
        }
    }

    private companion object {
        const val FIXED = 1_800_000_000_000L
    }
}
