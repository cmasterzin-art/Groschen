package com.azimulkabir.actua.data.budget

import android.database.sqlite.SQLiteDatabase
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.util.UUID

/** "Aplicar às transações sem categoria" through SQLite: only uncategorized eligible rows change. */
class BankCategoryApplyTest {
    @Test fun applyChangesOnlyUncategorizedEligibleRows() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File(context.cacheDir, "bank-category-apply-${UUID.randomUUID()}.sqlite")
        try {
            SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
                db.execSQL("CREATE TABLE accounts (id TEXT PRIMARY KEY, name TEXT, type TEXT, offbudget INTEGER, closed INTEGER, tombstone INTEGER, sort_order REAL)")
                db.execSQL("CREATE TABLE category_groups (id TEXT PRIMARY KEY, name TEXT, is_income INTEGER, hidden INTEGER, tombstone INTEGER, sort_order REAL)")
                db.execSQL("CREATE TABLE categories (id TEXT PRIMARY KEY, name TEXT, cat_group TEXT, is_income INTEGER, hidden INTEGER, tombstone INTEGER, sort_order REAL)")
                db.execSQL("CREATE TABLE category_mapping (id TEXT PRIMARY KEY, transferId TEXT)")
                db.execSQL("CREATE TABLE payees (id TEXT PRIMARY KEY, name TEXT, transfer_acct TEXT, tombstone INTEGER)")
                db.execSQL("CREATE TABLE payee_mapping (id TEXT PRIMARY KEY, targetId TEXT)")
                db.execSQL("CREATE TABLE transactions (id TEXT PRIMARY KEY, isParent INTEGER, isChild INTEGER, acct TEXT, category TEXT, amount INTEGER, description TEXT, notes TEXT, date INTEGER, imported_description TEXT, transferred_id TEXT, cleared INTEGER, reconciled INTEGER, sort_order REAL, tombstone INTEGER, parent_id TEXT, financial_id TEXT, pending INTEGER DEFAULT 0, raw_synced_data TEXT)")
                // Every budget Actual creates has it; a file without it is refused on open.
                db.execSQL("CREATE TABLE zero_budgets (id TEXT PRIMARY KEY, month INTEGER, category TEXT, amount INTEGER, carryover INTEGER)")
                db.execSQL("CREATE TABLE messages_clock (id INTEGER PRIMARY KEY, clock TEXT)")
                db.execSQL("CREATE TABLE messages_crdt (id INTEGER PRIMARY KEY, timestamp TEXT NOT NULL UNIQUE, dataset TEXT NOT NULL, row TEXT NOT NULL, `column` TEXT NOT NULL, value BLOB NOT NULL)")
                db.execSQL("INSERT INTO accounts VALUES ('mp','Mercado Pago','checking',0,0,0,1)")
                db.execSQL("INSERT INTO category_groups VALUES ('g','Gastos',0,0,0,1)")
                db.execSQL("INSERT INTO categories VALUES ('c1','Alimentação','g',0,0,0,1), ('x','Outros','g',0,0,0,2)")
                db.execSQL("INSERT INTO category_mapping VALUES ('c1','c1'), ('x','x')")
                db.execSQL("INSERT INTO transactions (id,isParent,isChild,acct,category,amount,date,cleared,reconciled,tombstone,raw_synced_data) VALUES " +
                    "('1',0,0,'mp',NULL,-1000,20261201,1,0,0,'{\"categoryId\":\"a\"}'), ('2',0,0,'mp','x',-2000,20261202,1,0,0,'{\"categoryId\":\"a\"}')")
            }
            ActualBudgetDatabase.open(file).use { database ->
                val written = ActualTransactionWriter(database).setCategories(mapOf("1" to "c1", "2" to "c1"))
                assertEquals(1, written)
                assertEquals("c1", database.fetchTransaction("1")?.categoryId)
                assertEquals("x", database.fetchTransaction("2")?.categoryId)
            }
        } finally {
            file.delete()
        }
    }
}
