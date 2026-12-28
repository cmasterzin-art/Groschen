package com.azimulkabir.actua.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.azimulkabir.actua.data.budget.ActiveBudgetStore
import com.azimulkabir.actua.data.budget.BudgetFileManager
import com.azimulkabir.actua.data.reports.MonthlyCloseEngine
import com.azimulkabir.actua.ui.reports.trackedCloseBalance
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MonthlyClosePostingRepositoryTest {
    @Test fun parentAuthorizationAndClearedLegacyFlagsAreReadTogetherWithoutChangingOtherReports() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val files = BudgetFileManager(context)
        val budget = files.createBudget("Synthetic closing")
        val selected = ActiveBudgetStore(context)
        selected.budgetId = budget.id
        val path = files.databaseFile(budget.id).path
        SQLiteDatabase.openDatabase(path, null, SQLiteDatabase.OPEN_READWRITE).use { sql ->
            sql.execSQL("INSERT INTO accounts(id,name,type,offbudget,closed,tombstone) VALUES('checking','Synthetic','checking',0,0,0)")
            sql.execSQL("INSERT INTO category_groups(id,name,is_income,hidden,tombstone) VALUES('expenses','Expenses',0,0,0)")
            sql.execSQL("INSERT INTO categories(id,name,cat_group,is_income,hidden,tombstone) VALUES('rent','Rent','expenses',0,0,0)")
            sql.execSQL("""INSERT INTO transactions(id,acct,date,amount,category,pending,cleared,isParent,isChild,parent_id,tombstone) VALUES
                ('posted','checking',20261202,-10000,'rent',1,1,0,0,NULL,0),
                ('auth','checking',20261203,-20000,NULL,1,0,1,0,NULL,0),
                ('part1','checking',20261203,-12500,'rent',0,0,0,1,'auth',0),
                ('part2','checking',20261203,-7500,'rent',0,1,0,1,'auth',0)""")
        }
        val repo = ActuaRepository(context)
        val today = LocalDate.of(2026, 12, 15)
        try {
            fun checkClose(spent: Long, booked: Int, pending: Int) {
                val data = requireNotNull(repo.monthlyCloseData()).data
                val close = MonthlyCloseEngine.build(YearMonth.from(today), today, data)
                assertEquals(spent, close.spentCents)
                assertEquals(booked, close.bookedCount)
                assertEquals(pending, close.pendingBankCount)
                assertEquals(spent, trackedCloseBalance(setOf("checking"), data.transactions, today, debt = true))
            }
            checkClose(10000, 1, 1)
            val raw = requireNotNull(repo.reportDataForWidgets()).transactions.associateBy { it.id }
            assertTrue(raw.getValue("posted").pending && raw.getValue("posted").cleared)
            assertFalse(raw.getValue("part1").pending)
            assertTrue(raw.getValue("part2").cleared)
            SQLiteDatabase.openDatabase(path, null, SQLiteDatabase.OPEN_READWRITE).use { sql ->
                // Some importers leave the old flag even after settlement. Both legs now post.
                sql.execSQL("UPDATE transactions SET cleared = 1 WHERE id = 'auth'")
            }
            checkClose(30000, 2, 0)
            selected.budgetId = "another-budget"
            assertNull(repo.monthlyCloseData())
        } finally {
            selected.budgetId = budget.id
            repo.close()
        }
    }
}
