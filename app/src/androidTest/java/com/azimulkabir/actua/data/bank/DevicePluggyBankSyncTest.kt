package com.azimulkabir.actua.data.bank

import android.database.sqlite.SQLiteDatabase
import androidx.test.platform.app.InstrumentationRegistry
import com.azimulkabir.actua.data.bank.pluggy.PluggyAiSource
import com.azimulkabir.actua.data.budget.ActualBudgetDatabase
import com.azimulkabir.actua.data.budget.ActualEntityWriter
import com.azimulkabir.actua.data.budget.ActualTransactionWriter
import com.azimulkabir.actua.data.network.BankSyncDownload
import com.azimulkabir.actua.data.network.BankSyncTransaction
import com.azimulkabir.actua.data.network.ProviderAccountsResult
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
