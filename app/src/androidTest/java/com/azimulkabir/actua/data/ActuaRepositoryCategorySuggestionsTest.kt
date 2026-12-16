package com.azimulkabir.actua.data

import android.database.sqlite.SQLiteDatabase
import androidx.test.platform.app.InstrumentationRegistry
import com.azimulkabir.actua.data.ai.CategorySuggestions
import com.azimulkabir.actua.data.budget.ActiveBudgetStore
import com.azimulkabir.actua.data.budget.BudgetFileManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActuaRepositoryCategorySuggestionsTest {
    @Test fun appliesOnlyApprovedEligibleRowsThroughTheTransactionWriter() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val files = BudgetFileManager(context)
        val budget = files.createBudget("Category Suggestions Test")
        val active = ActiveBudgetStore(context)
        val previous = active.budgetId
        try {
            SQLiteDatabase.openDatabase(files.databaseFile(budget.id).path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                db.execSQL("INSERT INTO accounts (id, name, offbudget, closed, tombstone) VALUES ('checking', 'Checking', 0, 0, 0)")
                db.execSQL("UPDATE category_groups SET hidden = 1")
                db.execSQL("INSERT INTO category_groups (id, name, hidden, tombstone) VALUES ('group', 'Essentials', 0, 0)")
                db.execSQL("""
                    INSERT INTO categories (id, name, cat_group, hidden, tombstone)
                    VALUES ('food', 'Food', 'group', 0, 0), ('other', 'Other', 'group', 0, 0),
                           ('hidden', 'Hidden', 'group', 1, 0)
                """.trimIndent())
                db.execSQL("INSERT INTO payees (id, name, tombstone) VALUES ('market', 'Fresh Market', 0)")
                db.execSQL("""
                    INSERT INTO transactions (id, acct, date, amount, description, notes, reconciled, tombstone)
                    VALUES ('apply', 'checking', 20261209, -700, 'market', 'Keep this note', 0, 0),
                           ('changed', 'checking', 20261209, -800, 'market', '', 0, 0),
                           ('manual', 'checking', 20261209, -900, 'market', '', 0, 0),
                           ('locked', 'checking', 20261209, -100, 'market', '', 1, 0),
                           ('unselected', 'checking', 20261209, -200, 'market', '', 0, 0)
                """.trimIndent())
            }
            active.budgetId = budget.id
            val repository = ActuaRepository(context)
            try {
                val ids = listOf("apply", "changed", "manual", "locked")
                val request = requireNotNull(repository.categorySuggestionRequest(ids))
                assertEquals(listOf("apply", "changed", "manual"), request.entries.map { it.id })
                assertEquals(setOf("food", "other"), request.categories.map { it.id }.toSet())
                val food = request.categories.single { it.id == "food" }
                val approved = request.entries.take(2).map { CategorySuggestions.Suggestion(it, food) }

                val changed = repository.reportTransactions(listOf("changed")).single()
                repository.saveTransaction(changed.copy(categoryId = "other", category = "Other", categoryIsExplicit = true))
                assertEquals(0, repository.applyCategorySuggestions("another-budget", approved))
                assertEquals(1, repository.applyCategorySuggestions(request.budgetId, approved))
                assertEquals(0, repository.applyCategorySuggestions(request.budgetId, approved))
                assertTrue(repository.setCategoryHidden("Essentials", "Food", hidden = true))
                val hiddenSuggestion = CategorySuggestions.Suggestion(request.entries.last(), food)
                assertEquals(0, repository.applyCategorySuggestions(request.budgetId, listOf(hiddenSuggestion)))

                val rows = repository.reportTransactions(ids + "unselected").associateBy { it.id }
                assertEquals("food", rows.getValue("apply").categoryId)
                assertEquals("other", rows.getValue("changed").categoryId)
                assertEquals("Keep this note", rows.getValue("apply").notes)
                assertEquals(-700L, rows.getValue("apply").amountCents)
                assertNull(rows.getValue("manual").categoryId)
                assertNull(rows.getValue("locked").categoryId)
                assertNull(rows.getValue("unselected").categoryId)
                SQLiteDatabase.openDatabase(files.databaseFile(budget.id).path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                    db.rawQuery("SELECT `column` FROM messages_crdt WHERE dataset = 'transactions' AND row = 'apply'", null).use { cursor ->
                        assertEquals(listOf("category"), buildList { while (cursor.moveToNext()) add(cursor.getString(0)) })
                    }
                }
            } finally {
                repository.close()
            }
        } finally {
            active.budgetId = previous
            files.deleteBudget(budget.id)
        }
    }
}
