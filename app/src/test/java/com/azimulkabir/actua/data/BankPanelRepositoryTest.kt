package com.azimulkabir.actua.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.azimulkabir.actua.data.bank.institution.BalanceConfidence
import com.azimulkabir.actua.data.bank.institution.BankAccountSnapshot
import com.azimulkabir.actua.data.bank.institution.BankBalance
import com.azimulkabir.actua.data.bank.institution.BankSnapshotStore
import com.azimulkabir.actua.data.bank.institution.DataState
import com.azimulkabir.actua.data.bank.institution.InvestedRelation
import com.azimulkabir.actua.data.bank.institution.PotRules
import com.azimulkabir.actua.data.bank.institution.PotSettings
import com.azimulkabir.actua.data.bank.institution.SnapshotKind
import com.azimulkabir.actua.data.bank.institution.SyncHistoryStore
import com.azimulkabir.actua.data.bank.institution.SyncRun
import com.azimulkabir.actua.data.bank.institution.SyncRunAccount
import com.azimulkabir.actua.data.bank.pluggy.PluggyProfileIds
import com.azimulkabir.actua.data.bank.pluggy.PluggyProfileSlot
import com.azimulkabir.actua.data.bank.institution.SyncTrigger
import com.azimulkabir.actua.data.budget.ActiveBudgetStore
import com.azimulkabir.actua.data.budget.BackupItem
import com.azimulkabir.actua.data.budget.BackupService
import com.azimulkabir.actua.data.budget.BudgetFileManager
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The panel over a budget file shaped as 0.3.0 left it: no snapshots and no 0.4.0 preferences. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BankPanelRepositoryTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val files = BudgetFileManager(context)
    private val budget = files.createBudget("Painel")
    private var repository: ActuaRepository

    init {
        SQLiteDatabase.openDatabase(files.databaseFile(budget.id).path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.execSQL("INSERT INTO accounts (id, name, offbudget, closed, tombstone, sort_order, type, account_id, account_sync_source, balance_current) VALUES " +
                "('mp', 'Mercado Pago', 0, 0, 0, 1, 'checking', 'acc-1', 'pluggyai', 14000), ('nu', 'Nubank', 0, 0, 0, 2, 'checking', 'acc-2', 'pluggyai', 0)")
            db.execSQL("INSERT INTO transactions (id, acct, date, amount, cleared, tombstone, isParent, isChild, notes, financial_id, raw_synced_data) VALUES " +
                "('t1', 'mp', 20261205, 14000, 1, 0, 0, 0, 'Pix recebido', 'f1', '{\"operationType\":\"PIX\",\"description\":\"Pix recebido\"}'), " +
                "('t2', 'mp', 20261206, -2000, 0, 0, 0, 0, 'Cofrinho praia', 'f2', '{\"description\":\"Cofrinho praia\"}'), " +
                "('t3', 'nu', 20261206, -100, 1, 0, 0, 0, 'Padaria', 'f3', '{\"description\":\"Padaria\"}')")
        }
        ActiveBudgetStore(context).budgetId = budget.id
        repository = ActuaRepository(context)
    }

    @After fun close() = repository.close()

    private fun transactionRows() = SQLiteDatabase.openDatabase(files.databaseFile(budget.id).path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
        db.rawQuery("SELECT id, amount, cleared, tombstone FROM transactions ORDER BY id", null).use { c ->
            buildList { while (c.moveToNext()) add(listOf(c.getString(0), c.getLong(1), c.getInt(2), c.getInt(3))) }
        }
    }

    @Test fun migratedBudgetOpensThePanelUntouched() {
        val before = transactionRows()
        val panel = requireNotNull(repository.bankPanel("mp"))
        assertEquals("mercado-pago", panel.institution.id)
        assertEquals(listOf("mp"), panel.accounts.map { it.id })
        assertEquals(DataState.NOT_REPORTED, panel.state)
        assertEquals(before, transactionRows())
    }

    @Test fun nubankNowHasItsOwnPanelAndUnrecognizedBanksKeepTheRegister() {
        val byId = repository.accounts().associateBy { it.id }
        assertEquals("nubank", repository.bankPanel("nu")?.institution?.id)
        assertEquals("nubank", byId.getValue("nu").institutionId)
        assertEquals("mercado-pago", byId.getValue("mp").institutionId)
        assertTrue(repository.createLinkedAccount("Unknown Bank", false, "provider-unknown", "pluggyai"))
        assertNull(repository.bankPanel(repository.accounts().single { it.name == "Unknown Bank" }.id))
    }

    @Test fun twoProfilesAtTheSameBankKeepTheirMembersRowsAndHistorySeparate() {
        // Confirm the legacy ledger's origin before allowing the same raw ID from a different app.
        val a = PluggyProfileIds.applicationTag("fixture-client-a")
        assertTrue(repository.linkBankAccount("mp", "acc-1", "pluggyai", bankName = "Mercado Pago", pluggyOrigin = a))
        val other = PluggyProfileIds.external(PluggyProfileSlot.SECONDARY, "fixture-client-b", "acc-1")
        assertTrue(repository.createLinkedAccount("Mercado Pago", false, other, "pluggyai", bankName = "Mercado Pago"))
        val second = repository.accounts().single { it.name == "Mercado Pago (2)" }
        assertEquals("mercado-pago", second.institutionId)
        assertTrue(repository.accounts().any { it.id == "mp" && it.name == "Mercado Pago" })
        val secondId = second.id
        fun entry(id: String) = SyncRunAccount(id, 1, 0, 0, null, true)
        SyncHistoryStore(context).record(budget.id, SyncRun(1, SyncTrigger.MANUAL, listOf(entry("mp"), entry(secondId))))

        val original = requireNotNull(repository.bankPanel("mp"))
        val secondary = requireNotNull(repository.bankPanel(secondId))
        assertEquals(listOf("mp"), original.accounts.map { it.id })
        assertNull(original.profileNumber) // Neither synthetic application is configured on this device.
        assertNull(secondary.profileNumber)
        assertEquals(listOf(secondId), secondary.accounts.map { it.id })
        assertEquals(listOf("mp"), original.history.single().accounts.map { it.accountId })
        assertEquals(listOf(secondId), secondary.history.single().accounts.map { it.accountId })
        assertTrue(original.rows.isNotEmpty())
        assertTrue(secondary.rows.isEmpty())
        assertEquals(2, repository.bankPanels().count { it.institution.id == "mercado-pago" })
    }

    @Test fun repeatedProviderDisplayNamesSkipTakenSuffixesWithoutRenamingExistingAccounts() {
        assertTrue(repository.createLinkedAccount("Mercado Pago (2)", false, "acc-3", "pluggyai"))
        assertTrue(repository.createLinkedAccount("  Mercado Pago  ", false, "acc-4", "pluggyai"))
        assertEquals(setOf("Mercado Pago", "Mercado Pago (2)", "Mercado Pago (3)"),
            repository.accounts().filter { it.institutionId == "mercado-pago" }.mapTo(mutableSetOf()) { it.name })
    }

    @Test fun duplicatePluggyLinkIsRejectedBeforeCreatingAnEmptyAccount() {
        val before = repository.accounts().map { it.id }.toSet()
        assertThrows(IllegalArgumentException::class.java) {
            repository.createLinkedAccount("Duplicated", false, "acc-1", "pluggyai")
        }
        assertThrows(IllegalArgumentException::class.java) {
            repository.linkBankAccount("nu", "acc-1", "pluggyai")
        }
        assertEquals(before, repository.accounts().map { it.id }.toSet())
        assertTrue(repository.linkBankAccount("mp", "acc-1", "pluggyai"))
    }

    @Test fun confirmedOriginIsDurableAndCannotCreateSameLedgerAfterMoveBetweenSlots() {
        val tag = PluggyProfileIds.applicationTag("stable-fixture")
        val moved = PluggyProfileIds.external(PluggyProfileSlot.SECONDARY, "stable-fixture", "acc-1")
        val before = transactionRows()
        val ids = repository.accounts().map { it.id }.toSet()
        assertTrue(repository.linkBankAccount("mp", "acc-1", "pluggyai", pluggyOrigin = tag))
        repository.close()
        repository = ActuaRepository(context)
        assertThrows(IllegalArgumentException::class.java) {
            repository.createLinkedAccount("duplicate A to B", false, moved, "pluggyai", pluggyOrigin = tag)
        }
        assertThrows(IllegalArgumentException::class.java) {
            repository.linkBankAccount("mp", "acc-1", "pluggyai", pluggyOrigin = PluggyProfileIds.applicationTag("other-fixture"))
        }
        assertTrue(repository.linkBankAccount("mp", moved, "pluggyai", pluggyOrigin = tag))
        assertThrows(IllegalArgumentException::class.java) {
            repository.createLinkedAccount("duplicate B to A", false, "acc-1", "pluggyai", pluggyOrigin = tag)
        }
        assertEquals(ids, repository.accounts().map { it.id }.toSet())
        assertEquals(before, transactionRows())
    }

    @Test fun balanceChoiceRecomputesTheBankFigureAndNoTransaction() {
        val before = transactionRows()
        BankSnapshotStore(context).record(budget.id, mapOf("mp" to BankAccountSnapshot(SnapshotKind.BANK, 1, institutionId = "mercado-pago",
            balance = BankBalance(10_000, 4_000, 10_000, BalanceConfidence.ESTIMATED))))
        repository.setInvestedRelation("mp", InvestedRelation.SEPARATE)
        val panel = requireNotNull(repository.bankPanel("mp"))
        assertEquals(14_000L, panel.main!!.bankCents)
        assertEquals(BalanceConfidence.USER_CONFIRMED, panel.main.snapshot!!.balance!!.confidence)
        assertEquals(InvestedRelation.SEPARATE, panel.investedChoice)
        assertEquals(before, transactionRows())
        repository.setInvestedRelation("mp", null)
        assertEquals(10_000L, repository.bankPanel("mp")!!.main!!.bankCents)
    }

    @Test fun localPotLearnsAndCanBeUndone() {
        val pot = PotSettings("local:praia", name = "Praia", accountId = "mp", goalCents = 10_000)
        val other = PotSettings("local:carro", name = "Carro", accountId = "mp")
        repository.savePotSettings(pot); repository.savePotSettings(other)
        assertEquals(listOf("t2"), repository.bankPanel("mp")!!.unassigned.map { it.transactionId })
        repository.assignPotRow("t2", pot.key, "Cofrinho praia", remember = true)
        fun saved() = repository.bankPanel("mp")!!.pots.associate { it.key to it.balanceCents }
        assertEquals(mapOf("local:praia" to 2_000L, "local:carro" to 0L), saved())
        // The remembered description works without the row's own answer.
        repository.assignPotRow("t2", null, "Cofrinho praia", remember = false)
        assertEquals(2_000L, saved().getValue("local:praia"))
        repository.savePotRules("mp", PotRules(listOf("cofrinho"), listOf("praia")))
        assertEquals(0L, saved().getValue("local:praia"))
        assertTrue(repository.cofrinhoStatementRows().isEmpty())
        repository.savePotRules("mp", null)
        repository.deleteLocalPot(pot.key)
        assertEquals(setOf("local:carro"), saved().keys)
    }

    @Test fun backupRestoresCofrinhosAndLeavesDeviceDataOut() {
        repository.savePotSettings(PotSettings("local:praia", name = "Praia", accountId = "mp", openingCents = 700))
        SyncHistoryStore(context).record(budget.id, SyncRun(1, SyncTrigger.MANUAL, emptyList()))
        val backups = BackupService(context)
        repository.close()
        backups.makeBackup(budget.id)
        repository = ActuaRepository(context)
        repository.deleteLocalPot("local:praia")
        assertTrue(repository.bankPanel("mp")!!.pots.isEmpty())
        repository.close()
        backups.restore(budget.id, backups.availableBackups(budget.id).filterIsInstance<BackupItem.Archive>().first().id)
        repository = ActuaRepository(context)
        val pot = repository.bankPanel("mp")!!.pots.single()
        assertEquals("Praia" to 2_700L, pot.name to pot.balanceCents)
        assertEquals(1, repository.syncHistory().size)
    }

    @Test fun operationKindsJoinTheCategoryMap() {
        val rows = repository.bankCategoriesState().rows
        assertTrue(rows.any { it.category.id == "op:PIX_IN" && it.count == 1 })
        assertTrue(rows.none { it.category.id == "op:APPLICATION" })
    }

    private fun listing(day: Int, vararg cents: Long) = mapOf("mp" to BankAccountSnapshot(SnapshotKind.BANK, java.time.LocalDate.of(2026, 12, day).atTime(12, 0).toInstant(java.time.ZoneOffset.UTC).toEpochMilli(),
        institutionId = "mercado-pago", balance = BankBalance(10_000, 10_000, 10_000, BalanceConfidence.CONFIRMED), hasReserved = true,
        pots = cents.mapIndexed { index, value -> com.azimulkabir.actua.data.bank.institution.ReservedPot("id-$index", "Cofre $index", value, currency = "BRL") }))

    private fun sync(day: Int, vararg cents: Long) = listing(day, *cents).let { BankSnapshotStore(context).record(budget.id, it); repository.recordPots(snapshots = it) }

    private fun preferenceCount() = SQLiteDatabase.openDatabase(files.databaseFile(budget.id).path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
        db.rawQuery("SELECT COUNT(*) FROM messages_crdt WHERE dataset = 'preferences'", null).use { it.moveToFirst(); it.getInt(0) }
    }

    @Test fun cofrinhoHistorySurvivesBackupAndANewDevice() {
        val before = transactionRows()
        sync(1, 1_000, 2_000, 3_000, 0, 500)
        val written = preferenceCount()
        repeat(3) { sync(1, 1_000, 2_000, 3_000, 0, 500) }
        assertEquals("a repeated sync writes nothing", written, preferenceCount())
        sync(2, 1_500, 2_000, 3_000, 0, 500)
        assertEquals(listOf(1_000L, 1_500L), repository.bankPanel("mp")!!.pots.first().history.map { it.cents })
        repository.setReservedRelation("mp", com.azimulkabir.actua.data.bank.institution.ReservedRelation.ADDITIONAL)
        assertEquals(17_000L, repository.bankPanel("mp")!!.worth.confirmedCents)
        repository.setReservedRelation("mp", null)
        assertNull(repository.bankPanel("mp")!!.worth.confirmedCents)
        assertEquals(before, transactionRows())

        val backups = BackupService(context)
        repository.close()
        backups.makeBackup(budget.id)
        // The new device has the budget and no bank answer yet.
        context.getSharedPreferences(BankSnapshotStore.FILE, Context.MODE_PRIVATE).edit().clear().commit()
        backups.restore(budget.id, backups.availableBackups(budget.id).filterIsInstance<BackupItem.Archive>().first().id)
        repository = ActuaRepository(context)
        val pots = repository.bankPanel("mp")!!.pots
        assertEquals(listOf(1_500L, 2_000L, 3_000L, 0L, 500L), pots.sortedBy { it.key }.map { it.balanceCents })
        assertEquals(5, repository.homeBank()!!.pots.size)
    }

    @Test fun listedCofrinhoTakesRowsAndRemembersThem() {
        sync(1, 1_000, 2_000)
        repository.assignPotRow("t2", "reserved:mp:id-0", "Cofrinho praia", remember = true)
        repository.assignPotRow("t2", null, "Cofrinho praia", remember = false)
        assertEquals(2_000L, repository.bankPanel("mp")!!.pots.first { it.key == "reserved:mp:id-0" }.depositedCents)
        repository.setOperationKind("t1", com.azimulkabir.actua.data.bank.institution.OperationKind.SALARY)
        assertEquals(com.azimulkabir.actua.data.bank.institution.OperationKind.SALARY, repository.bankPanel("mp")!!.rows.first { it.id == "t1" }.reading.kind)
        repository.setOperationKind("t1", null)
        assertEquals(com.azimulkabir.actua.data.bank.institution.OperationKind.PIX_IN, repository.bankPanel("mp")!!.rows.first { it.id == "t1" }.reading.kind)
    }

    @Test fun reviewedCategoriesAreWrittenOnceAndTakenBackSafely() {
        val before = transactionRows()
        val review = repository.categoryReview("2026-12")
        // The cofrinho row only changed place: it needs no category.
        assertEquals(setOf("t1", "t3"), review.groups.flatMap { it.rows }.mapTo(HashSet()) { it.id })
        val (income, spending) = review.categories.partition { it.isIncome }.let { (a, b) -> a.first().id to b.map { it.id } }
        val changes = mapOf("t1" to income, "t3" to spending[0])
        assertEquals(2, repository.applyCategories(changes))
        assertEquals(0, repository.applyCategories(mapOf("t3" to spending[1])))
        assertTrue(repository.categoryReview("2026-12").groups.isEmpty())
        // What the user changed after the batch is not undone.
        repository.undoCategories(mapOf("t3" to spending[0]))
        repository.applyCategories(mapOf("t3" to spending[1]))
        assertEquals(1, repository.undoCategories(changes))
        assertEquals(spending[1], repository.transactions().single { it.id == "t3" }.categoryId)
        assertEquals(before, transactionRows())
    }

    @Test @Config(qualifiers = "pt-rBR") fun aPortugueseBudgetStartsWithBrazilianCategories() {
        val names = repository.budgetGroups("2026-12").flatMap { group -> group.categories.map { it.name } }
        assertTrue(names.containsAll(com.azimulkabir.actua.data.budget.BrazilianCategories.EXPENSES + com.azimulkabir.actua.data.budget.BrazilianCategories.INCOME))
        assertEquals(names.distinct(), names)
        assertTrue(repository.brazilianCategoryPlan().isEmpty())
    }

    @Test @Config(qualifiers = "pt-rBR") fun theOptionalChangeKeepsIdsAndCategories() {
        SQLiteDatabase.openDatabase(files.databaseFile(budget.id).path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.execSQL("UPDATE categories SET name = 'Food' WHERE name = 'Alimentação'")
            db.execSQL("UPDATE transactions SET category = '541836f1-e756-4473-a5d0-6c1d3f06c7fa' WHERE id = 't3'")
            db.execSQL("DELETE FROM categories WHERE name = 'Moradia'")
        }
        assertEquals(listOf("Alimentação", "Moradia"), repository.brazilianCategoryPlan().map { it.to })
        assertTrue(repository.useBrazilianCategories())
        assertEquals("Alimentação", repository.transactions().single { it.id == "t3" }.category)
        assertTrue(repository.brazilianCategoryPlan().isEmpty())
    }

    @Test fun suggestionsCanBeTakenBackInOneStep() {
        repository.savePotSettings(PotSettings("local:praia", name = "Praia", accountId = "mp"))
        repository.savePotSettings(PotSettings("local:carro", name = "Carro", accountId = "mp"))
        repository.assignPotRows(mapOf("t2" to "local:praia"))
        assertTrue(repository.bankPanel("mp")!!.unassigned.isEmpty())
        repository.assignPotRows(mapOf("t2" to null))
        assertEquals(listOf("t2"), repository.bankPanel("mp")!!.unassigned.map { it.transactionId })
    }
}
