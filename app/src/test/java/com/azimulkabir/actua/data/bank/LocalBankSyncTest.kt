package com.azimulkabir.actua.data.bank

import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.azimulkabir.actua.data.bank.institution.BankAccountSnapshot
import com.azimulkabir.actua.data.bank.institution.SnapshotKind
import com.azimulkabir.actua.data.bank.pluggy.PluggyAiSource
import com.azimulkabir.actua.data.budget.ActualBudgetDatabase
import com.azimulkabir.actua.data.budget.ActualEntityWriter
import com.azimulkabir.actua.data.budget.ActualTransactionWriter
import com.azimulkabir.actua.data.network.BankSyncDownload
import com.azimulkabir.actua.data.network.BankSyncTransaction
import com.azimulkabir.actua.data.network.ProviderAccountsResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/** The real sync service over a real SQLite budget, with a synthetic bank. Runs on the JVM. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LocalBankSyncTest {
    private var clock = 1_800_000_000_000L
    private lateinit var database: ActualBudgetDatabase

    private class Bank(var rows: List<BankSyncTransaction> = emptyList(), var cents: Long? = null, var status: String = "ok", var problem: String? = null) : PluggyAiSource {
        override fun accounts() = ProviderAccountsResult.Available(emptyList())
        override fun download(accountId: String, startDate: String) = BankSyncDownload(
            accountId, if (status == "ok") rows else emptyList(), status, problem, balanceCents = cents,
            snapshot = if (status == "ok") BankAccountSnapshot(SnapshotKind.BANK, 0, institutionId = "mercado-pago") else null,
        )
    }

    private fun row(id: String, date: Int, cents: Long, name: String = "Loja", booked: Boolean = true, provider: String? = null, type: String? = null) = BankSyncTransaction(
        financialId = id, date = date, amountCents = cents, payeeName = name, notes = name, booked = booked,
        rawJson = org.json.JSONObject().put("id", id).put("description", name).putOpt("providerId", provider).putOpt("type", type).put("status", if (booked) "POSTED" else "PENDING").toString(),
    )

    private fun sync(bank: Bank, account: String = "conta", day: LocalDate = LocalDate.of(2026, 9, 16)): BankSyncResult = BankSyncService(
        database = database,
        transactions = ActualTransactionWriter(database = database, nodeId = "5252525252525252", nowMillis = { clock++ }),
        entities = ActualEntityWriter(database = database, nodeId = "6363636363636363", nowMillis = { clock++ }),
        server = null, today = { day }, pluggy = bank, yieldPayee = "Rendimento",
    ).sync(serverUrl = null, token = null, accountId = account)

    private fun rows(account: String = "conta") = database.fetchTransactions(accountId = account, limit = 1000)
    private fun balance(account: String = "conta") = database.fetchAccounts().single { it.id == account }.balanceCents

    private fun budget(block: () -> Unit) {
        val file = File(ApplicationProvider.getApplicationContext<android.content.Context>().cacheDir, "sync-${UUID.randomUUID()}.sqlite")
        try {
            SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
                SCHEMA.forEach(db::execSQL)
                val synced = LocalDate.of(2026, 9, 10).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                db.execSQL("INSERT INTO accounts(id,name,type,account_id,account_sync_source,last_sync) VALUES " +
                    "('conta','Mercado Pago','checking','acc-1','pluggyai','$synced'), ('cofre','Cofrinho','checking','investment:inv-1','pluggyai','$synced')")
                db.execSQL("INSERT INTO transactions(id,acct,date,amount,cleared,tombstone) VALUES ('s1','conta',20260901,100000,1,0), ('s2','cofre',20260901,100000,1,0)")
            }
            ActualBudgetDatabase.open(file).use { database = it; block() }
        } finally {
            file.delete()
        }
    }

    @Test fun repeatedSyncsChangeNothing() = budget {
        val bank = Bank(listOf(row("a", 20260912, -1_000), row("b", 20260912, -1_000), row("c", 20260913, 5_000)))
        assertEquals(3, sync(bank).imported)
        repeat(3) { sync(bank).let { assertEquals(0 to 0, it.imported to it.matched) } }
        bank.rows = bank.rows.reversed()
        assertEquals(0, sync(bank).imported)
        assertEquals(103_000L, balance())
    }

    @Test fun pendingBecomesPostedOnceEvenWithAnotherId() = budget {
        val bank = Bank(listOf(row("tmp", 20260912, -1_000, booked = false)))
        sync(bank)
        assertEquals(false, rows().single { it.amountCents == -1_000L }.cleared)
        bank.rows = listOf(row("final", 20260913, -1_000))
        assertEquals(0, sync(bank).imported)
        val posted = rows().filter { it.amountCents == -1_000L }
        assertEquals(1, posted.size)
        assertTrue(posted.single().cleared)
    }

    @Test fun postedRowTakesTheDefinitiveIdOfTheBank() = budget {
        val bank = Bank(listOf(row("p", 20260912, -1_000, booked = false, provider = "TEMP")))
        sync(bank)
        bank.rows = listOf(row("p", 20260912, -1_000, provider = "FINAL"))
        assertEquals(1, sync(bank).updated)
        assertTrue(rows().single { it.amountCents == -1_000L }.rawSyncedData!!.contains("FINAL"))
        // Reconnected: another Pluggy id, the same id from the bank.
        bank.rows = listOf(row("q", 20260912, -1_000, provider = "FINAL"))
        assertEquals(0, sync(bank).imported)
        assertEquals(99_000L, balance())
    }

    @Test fun reconnectedBankDoesNotDuplicateAndTwinsAreKept() = budget {
        val bank = Bank(listOf(row("a", 20260912, -1_000, provider = "P1")))
        sync(bank)
        // New Pluggy ids after reconnecting, plus a second, different purchase of the same value.
        bank.rows = listOf(row("x", 20260912, -1_000, provider = "P2"), row("a2", 20260912, -1_000, provider = "P1"))
        assertEquals(1, sync(bank).imported)
        assertEquals(98_000L, balance())
        assertEquals(0, sync(bank).imported)
    }

    @Test fun equalInstallmentsOfDifferentMonthsAreAllKept() = budget {
        val bank = Bank(listOf(row("i1", 20260911, -10_000, "LOJA 01/03"), row("i2", 20260912, -10_000, "LOJA 02/03"), row("i3", 20260913, -10_000, "LOJA 03/03")))
        assertEquals(3, sync(bank).imported)
        assertEquals(70_000L, balance())
    }

    @Test fun failedAndPartialUpdatesKeepTheEarlierData() = budget {
        val bank = Bank(listOf(row("a", 20260912, -1_000)))
        sync(bank)
        bank.status = "failed"; bank.problem = "fora do ar"
        val failed = sync(bank)
        assertEquals(99_000L, balance())
        assertEquals("fora do ar", failed.outcomes.single().problem)
        assertEquals(false, failed.outcomes.single().downloaded)
        assertTrue(failed.snapshots.isEmpty())
        // A partial answer without the row says nothing about it.
        bank.status = "ok"; bank.problem = "parcial"; bank.rows = emptyList()
        assertTrue(sync(bank).snapshots.getValue("conta").vanished.isEmpty())
        assertEquals(99_000L, balance())
    }

    @Test fun rowTheBankStopsListingIsReportedAndNeverDeleted() = budget {
        val bank = Bank(listOf(row("a", 20260912, -1_000), row("b", 20260913, -2_000)))
        sync(bank)
        bank.rows = bank.rows.take(1)
        val result = sync(bank)
        assertEquals(listOf(-2_000L), result.snapshots.getValue("conta").vanished.map { id -> rows().single { it.id == id }.amountCents })
        assertEquals(97_000L, balance())
    }

    @Test fun confirmedYieldTakesThePlaceOfTheEstimate() = budget {
        val bank = Bank(cents = 100_050)
        sync(bank, "cofre", LocalDate.of(2026, 9, 12))
        assertEquals(100_050L, balance("cofre"))
        assertNotNull(rows("cofre").single { it.financialId == "groschen-yield-20260912" })
        bank.rows = listOf(row("y", 20260912, 50, "Rendimento", type = "INTEREST"))
        sync(bank, "cofre", LocalDate.of(2026, 9, 14))
        // The same fifty cents, now confirmed by the bank and booked once.
        assertEquals(100_050L, balance("cofre"))
        assertTrue(rows("cofre").none { it.financialId?.startsWith("groschen-yield-") == true })
        sync(bank, "cofre", LocalDate.of(2026, 9, 14))
        assertEquals(100_050L, balance("cofre"))
    }

    @Test fun staleInvestmentNeverYields() = budget {
        sync(Bank(cents = 100_050, problem = "parcial"), "cofre")
        assertEquals(100_000L, balance("cofre"))
    }

    @Test fun balanceChangeWithoutMovementTouchesNoTransaction() = budget {
        sync(Bank(cents = 250_000))
        assertEquals(100_000L, balance())
        assertEquals(250_000L, database.fetchAccounts().single { it.id == "conta" }.balanceCurrentCents)
    }

    private companion object {
        val SCHEMA = listOf(
            "CREATE TABLE accounts (id TEXT PRIMARY KEY, name TEXT, offbudget INTEGER DEFAULT 0, closed INTEGER DEFAULT 0, tombstone INTEGER DEFAULT 0, type TEXT, " +
                "sort_order REAL, account_id TEXT, account_sync_source TEXT, gocardless_requisition_id TEXT, bank_sync_status TEXT, last_sync TEXT, balance_current INTEGER)",
            "CREATE TABLE categories (id TEXT PRIMARY KEY, name TEXT, cat_group TEXT, is_income INTEGER DEFAULT 0, hidden INTEGER DEFAULT 0, sort_order REAL, tombstone INTEGER DEFAULT 0)",
            "CREATE TABLE category_groups (id TEXT PRIMARY KEY, name TEXT, is_income INTEGER DEFAULT 0, hidden INTEGER DEFAULT 0, sort_order REAL, tombstone INTEGER DEFAULT 0)",
            "CREATE TABLE category_mapping (id TEXT PRIMARY KEY, transferId TEXT)",
            "CREATE TABLE payee_mapping (id TEXT PRIMARY KEY, targetId TEXT)",
            "CREATE TABLE payees (id TEXT PRIMARY KEY, name TEXT, transfer_acct TEXT, tombstone INTEGER DEFAULT 0)",
            "CREATE TABLE zero_budgets (id TEXT PRIMARY KEY)",
            "CREATE TABLE transactions (id TEXT PRIMARY KEY, acct TEXT, date INTEGER, description TEXT, category TEXT, amount INTEGER, notes TEXT, cleared INTEGER DEFAULT 0, " +
                "reconciled INTEGER DEFAULT 0, transferred_id TEXT, isParent INTEGER DEFAULT 0, isChild INTEGER DEFAULT 0, parent_id TEXT, tombstone INTEGER DEFAULT 0, sort_order REAL, " +
                "imported_description TEXT, schedule TEXT, starting_balance_flag INTEGER DEFAULT 0, financial_id TEXT, pending INTEGER DEFAULT 0, raw_synced_data TEXT)",
            "CREATE TABLE preferences (id TEXT PRIMARY KEY, value TEXT)",
            "CREATE TABLE messages_clock (id INTEGER PRIMARY KEY, clock TEXT)",
            "CREATE TABLE messages_crdt (id INTEGER PRIMARY KEY, timestamp TEXT NOT NULL UNIQUE, dataset TEXT NOT NULL, row TEXT NOT NULL, `column` TEXT NOT NULL, value BLOB NOT NULL)",
        )
    }
}
