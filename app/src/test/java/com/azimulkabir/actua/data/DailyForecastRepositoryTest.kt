package com.azimulkabir.actua.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.azimulkabir.actua.data.budget.ActiveBudgetStore
import com.azimulkabir.actua.data.budget.ActualBudgetDatabase
import com.azimulkabir.actua.data.sync.CrdtMessage
import com.azimulkabir.actua.data.sync.HlcTimestamp
import com.azimulkabir.actua.data.budget.BackupItem
import com.azimulkabir.actua.data.budget.BackupService
import com.azimulkabir.actua.data.budget.BudgetFileManager
import com.azimulkabir.actua.data.forecast.CommitmentStatus
import com.azimulkabir.actua.data.forecast.DailyForecast
import com.azimulkabir.actua.data.forecast.ForecastOverride
import com.azimulkabir.actua.data.schedules.DayDate
import com.azimulkabir.actua.data.schedules.ScheduleAmountOp
import com.azimulkabir.actua.data.schedules.ScheduleDateCondition
import com.azimulkabir.actua.data.schedules.ScheduleFormFields
import com.azimulkabir.actua.data.schedules.ScheduledAmount
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DailyForecastRepositoryTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val files = BudgetFileManager(context)
    private val budget = files.createBudget("Previsao")
    private var repository: ActuaRepository
    private val today = LocalDate.of(2026, 4, 16)

    init {
        execute(
            "INSERT INTO accounts (id, name, offbudget, closed, tombstone, sort_order, type) VALUES ('mp', 'Conta', 0, 0, 0, 1, 'checking'), ('card', 'Cartao', 0, 0, 0, 2, 'credit')",
            "INSERT INTO transactions (id, acct, date, amount, cleared, tombstone, isParent, isChild) VALUES ('t0', 'mp', 20260401, 190000, 1, 0, 0, 0), ('pix', 'mp', 20260418, -70000, 1, 0, 0, 0)",
        )
        ActiveBudgetStore(context).budgetId = budget.id
        repository = ActuaRepository(context)
        repository.createSchedule(ScheduleFormFields(name = "Aluguel", accountId = "mp", amount = ScheduledAmount.Fixed(-70_000), amountOp = ScheduleAmountOp.EXACT,
            date = ScheduleDateCondition.Fixed(DayDate(2026, 4, 20))), "")
    }

    @After fun close() = repository.close()

    private fun execute(vararg sql: String) =
        SQLiteDatabase.openDatabase(files.databaseFile(budget.id).path, null, SQLiteDatabase.OPEN_READWRITE).use { db -> sql.forEach(db::execSQL) }

    private fun dump(query: String): List<List<String?>> = SQLiteDatabase.openDatabase(files.databaseFile(budget.id).path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
        db.rawQuery(query, null).use { c -> buildList { while (c.moveToNext()) add((0 until c.columnCount).map { if (c.isNull(it)) null else c.getString(it) }) } }
    }

    private fun load(on: LocalDate = LocalDate.of(2026, 4, 19)): DailyForecast = requireNotNull(repository.dailyForecast(on))
    private fun DailyForecast.rent() = commitments.single { it.name == "Aluguel" }

    @Test fun onlyConfirmingTheLedgerCandidatePaysRentAndUndoingKeepsItUndone() {
        val transactions = dump("SELECT * FROM transactions ORDER BY id")
        val schema = dump("SELECT type, name, sql FROM sqlite_master ORDER BY name")
        val waiting = load().rent()
        assertEquals(CommitmentStatus.NEEDS_REVIEW, waiting.status)
        assertEquals(listOf("pix"), waiting.candidates.map { it.id })
        assertNull(waiting.matched)
        assertEquals(70_000L, load().calculation.openOutflowCents)
        assertTrue(repository.linkForecast(waiting.key, "pix"))
        val paid = load()
        assertEquals(CommitmentStatus.PAID to "pix", paid.rent().let { it.status to it.matched?.id })
        assertEquals(120_000L, paid.availableCents)
        assertEquals(120_000L, paid.calculation.freeCents)

        assertTrue(repository.linkForecast(paid.rent().key, null))
        repeat(2) {
            assertEquals(CommitmentStatus.PLANNED, load().rent().status)
            assertEquals(50_000L, load().calculation.freeCents)
        }
        assertTrue(repository.linkForecast(paid.rent().key, "pix"))
        assertEquals(CommitmentStatus.PAID, load().rent().status)
        assertFalse("one transaction pays one commitment", repository.linkForecast("sched:mp:other:20260420", "pix"))
        assertFalse(repository.linkForecast(paid.rent().key, "missing"))
        assertTrue(repository.forgetForecastLink(paid.rent().key))
        assertEquals(waiting, load().rent())

        assertEquals(transactions, dump("SELECT * FROM transactions ORDER BY id"))
        assertEquals(schema, dump("SELECT type, name, sql FROM sqlite_master ORDER BY name"))
    }

    @Test fun reviewedManualPostingRejectsChangesEvenWithTheSameIdAndCommitment() {
        val day = LocalDate.of(2026, 4, 19)
        execute("INSERT INTO transactions (id, acct, date, amount, cleared, tombstone, isParent, isChild) VALUES ('manual', 'mp', 20260404, -300, 1, 0, 0, 0)")
        execute("INSERT INTO payees (id, name, transfer_acct, tombstone) VALUES ('to-card', 'Transfer', 'card', 0)")
        val forecast = load(day)
        val item = forecast.rent()
        val selected = forecast.statement.single { it.id == "manual" }
        assertTrue(item.candidates.none { it.id == selected.id })
        val originalLog = dump("SELECT COUNT(*) FROM messages_crdt")
        val reset = "UPDATE transactions SET acct='mp', date=20260404, amount=-300, cleared=1, pending=0, schedule=NULL, description=NULL, starting_balance_flag=0, tombstone=0 WHERE id='manual'"
        listOf("amount=-299", "date=20260403", "acct='card'", "pending=1, cleared=0", "schedule='other'",
            "description='to-card'", "starting_balance_flag=1", "tombstone=1").forEach { change ->
            execute(reset, "UPDATE transactions SET $change WHERE id='manual'")
            assertFalse(change, repository.linkReviewedForecast(budget.id, item, selected, day))
            assertEquals(originalLog, dump("SELECT COUNT(*) FROM messages_crdt"))
        }
        execute(reset)
        assertTrue(repository.linkReviewedForecast(budget.id, item, selected, day))
        assertEquals("manual", load(day).rent().matched?.id)
    }

    @Test fun reviewedConfirmAndUndoRefuseAnotherBudgetAndASupersededMatch() {
        val day = LocalDate.of(2026, 4, 19)
        val item = load(day).rent()
        val selected = item.candidates.single()
        val transactions = dump("SELECT * FROM transactions ORDER BY id")
        assertFalse(repository.linkReviewedForecast("other", item, selected, day))
        ActiveBudgetStore(context).budgetId = "other"
        try {
            assertFalse(repository.linkReviewedForecast(budget.id, item, selected, day))
        } finally { ActiveBudgetStore(context).budgetId = budget.id }
        assertTrue(repository.linkReviewedForecast(budget.id, item, selected, day))
        assertFalse(repository.linkReviewedForecast(budget.id, item, selected, day)) // replay of the dialog
        val paid = load(day).rent()
        assertEquals("pix", paid.matched?.id)
        assertTrue(repository.linkReviewedForecast(budget.id, paid, null, day))
        assertFalse(repository.linkReviewedForecast(budget.id, paid, null, day))
        assertTrue(load(day).rent().unlinked)
        assertEquals(transactions, dump("SELECT * FROM transactions ORDER BY id"))
    }

    @Test fun searchingAgainCannotEraseANewerMatchOrClearAnotherBudget() {
        val day = LocalDate.of(2026, 4, 19)
        val key = load(day).rent().key
        assertTrue(repository.linkForecast(key, null))
        val rejected = load(day).rent()
        assertTrue(rejected.unlinked)
        ActiveBudgetStore(context).budgetId = "other"
        try {
            assertFalse(repository.forgetReviewedForecastLink(budget.id, rejected, day))
        } finally { ActiveBudgetStore(context).budgetId = budget.id }
        assertTrue(repository.linkForecast(key, "pix"))
        val log = dump("SELECT COUNT(*) FROM messages_crdt")
        assertFalse(repository.forgetReviewedForecastLink(budget.id, rejected, day))
        assertEquals(log, dump("SELECT COUNT(*) FROM messages_crdt"))
        assertEquals("pix", load(day).rent().matched?.id)
        assertTrue(repository.linkForecast(key, null))
        assertTrue(repository.forgetReviewedForecastLink(budget.id, load(day).rent(), day))
        assertFalse(repository.forgetReviewedForecastLink(budget.id, rejected, day))
        assertEquals(CommitmentStatus.NEEDS_REVIEW, load(day).rent().status)
    }

    @Test fun aChangedCommitmentRejectsConfirmationEvenIfThePostingStillExists() {
        val day = LocalDate.of(2026, 4, 19)
        val item = load(day).rent()
        val selected = item.candidates.single()
        repository.overrideForecast(item.key, ForecastOverride(day.plusDays(5)))
        assertFalse(repository.linkReviewedForecast(budget.id, item, selected, day))
        assertNull(load(day).rent().matched)
        repository.overrideForecast(item.key, ForecastOverride(dismissed = true))
        assertFalse(repository.linkReviewedForecast(budget.id, item, selected, day))
        assertNull(load(day).dismissed.single { it.key == item.key }.matched)
    }

    @Test fun beforeItLeavesTheDebitOfThe18thIsStillToCome() {
        val forecast = load(today)
        assertEquals(190_000L, forecast.availableCents)
        // The future row and the schedule are two expectations until the user drops the repeated one.
        assertEquals(140_000L, forecast.calculation.openOutflowCents)
        repository.overrideForecast(forecast.rent().key, ForecastOverride(dismissed = true))
        assertEquals(70_000L, load(today).calculation.openOutflowCents)
        assertEquals(1, load(today).dismissed.size)
        repository.overrideForecast(forecast.rent().key, ForecastOverride())
        assertEquals(forecast, load(today))
    }

    @Test fun choicesSurviveABackup() {
        val key = load().rent().key
        repository.saveForecastMargin(20_000)
        repository.linkForecast(key, null)
        repository.overrideForecast(key, ForecastOverride(LocalDate.of(2026, 4, 25)))
        val before = load()
        assertEquals(30_000L, before.calculation.freeCents)
        assertEquals(LocalDate.of(2026, 4, 25), before.rent().dueDate)

        val backups = BackupService(context)
        repository.close()
        backups.makeBackup(budget.id)
        repository = ActuaRepository(context)
        repository.saveForecastMargin(0)
        repository.forgetForecastLink(key)
        repository.overrideForecast(key, ForecastOverride())
        assertTrue(repository.linkForecast(key, "pix"))
        assertEquals(120_000L, load().calculation.freeCents)
        repository.close()
        backups.restore(budget.id, backups.availableBackups(budget.id).filterIsInstance<BackupItem.Archive>().first().id)
        repository = ActuaRepository(context)
        assertEquals(before, load())
    }

    @Test fun theCardBillIsReservedWithoutItsPurchases() {
        assertTrue(repository.linkForecast(load().rent().key, "pix"))
        execute("INSERT INTO transactions (id, acct, date, amount, cleared, tombstone, isParent, isChild) VALUES ('c1', 'card', 20260405, -30000, 1, 0, 0, 0), ('c2', 'card', 20260415, -5000, 1, 0, 0, 0)")
        assertNull("a card in use without a due date holds the suggestion", load().dailyAllowanceCents)
        repository.setCreditCard("card", 10, com.azimulkabir.actua.model.CreditCardCycle.PaymentDue.DayOfMonth(25))
        val forecast = load()
        assertEquals(120_000L, forecast.availableCents)
        assertEquals(listOf(-30_000L), forecast.openOutflows.map { it.cents })
        assertEquals(LocalDate.of(2026, 4, 25), forecast.nextCommitment?.dueDate)
        assertEquals(90_000L / 12, forecast.dailyAllowanceCents)
    }

    @Test fun replayingBankMessagesAndReopeningNeverReappliesAnUndonePayment() {
        execute("DELETE FROM transactions WHERE id = 'pix'")
        val messages = listOf("acct" to "S:mp", "date" to "N:20260420", "amount" to "N:-70000", "cleared" to "N:1").mapIndexed { i, (field, value) ->
            CrdtMessage(HlcTimestamp(1_776_672_000_000L, i, "0000000000000001"), "transactions", "bank", field, value)
        }
        val on = today.plusDays(4)
        val key = load(on).rent().key
        assertEquals(70_000L, load(on).calculation.openOutflowCents)
        fun replay() = ActualBudgetDatabase.open(files.databaseFile(budget.id)).use { it.receiveMessages(messages) }
        repeat(2) {
            replay()
            assertEquals(CommitmentStatus.NEEDS_REVIEW, load(on).rent().status)
            assertEquals(70_000L, load(on).calculation.openOutflowCents)
        }
        assertTrue(repository.linkForecast(key, "bank"))
        repeat(2) {
            replay()
            assertEquals("bank", load(on).rent().matched?.id)
            assertEquals(0L, load(on).calculation.openOutflowCents)
            assertEquals(120_000L, load(on).availableCents)
        }
        assertTrue(repository.linkForecast(key, null))
        repository.close()
        replay()
        repository = ActuaRepository(context)
        assertEquals(70_000L, load(on).calculation.openOutflowCents)
        assertEquals(120_000L, load(on).availableCents)
        assertEquals(1, dump("SELECT id FROM transactions WHERE id = 'bank'").size)
        assertEquals(1, dump("SELECT DISTINCT row FROM messages_crdt WHERE dataset = 'preferences' AND row LIKE 'groschen-forecast-link-%'").size)
    }

    @Test fun aCardCreditNextMonthDoesNotSettleThisMonthsStatement() {
        assertTrue(repository.linkForecast(load().rent().key, "pix"))
        execute("INSERT INTO transactions (id, acct, date, amount, cleared, tombstone, isParent, isChild) VALUES ('c1', 'card', 20260405, -30000, 1, 0, 0, 0), ('payment', 'card', 20260501, 30000, 0, 0, 0, 0)")
        repository.setCreditCard("card", 10, com.azimulkabir.actua.model.CreditCardCycle.PaymentDue.DayOfMonth(25))
        assertEquals(30_000L, load().calculation.openOutflowCents)
    }
}
