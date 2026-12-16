package com.azimulkabir.actua.data.budget

import android.database.sqlite.SQLiteDatabase
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.util.UUID

/**
 * Regression coverage for issue #223 (drag-to-reorder category groups and categories) and
 * issue #597 (drag-to-reorder accounts).
 */
class ActualEntityWriterReorderTest {
    @Test
    fun moveCategoryReordersWithinItsGroup() = withDatabase { database, _ ->
        val writer = ActualEntityWriter(database, nodeId = "aaaaaaaaaaaaaaaa")
        writer.moveCategory("electric", "bills", "rent")
        val group = database.fetchCategoryGroups().single { it.id == "bills" }
        assertEquals(listOf("electric", "rent"), group.categories.sortedBy { it.sortOrder }.map { it.id })
    }

    @Test
    fun moveCategoryAcrossGroupsWritesOnlyGroupAndSortOrder() = withDatabase { database, _ ->
        val writer = ActualEntityWriter(database, nodeId = "bbbbbbbbbbbbbbbb")
        writer.moveCategory("rent", "fun", "dining")

        val groups = database.fetchCategoryGroups()
        val bills = groups.single { it.id == "bills" }
        val fun_ = groups.single { it.id == "fun" }
        assertEquals(listOf("electric"), bills.categories.map { it.id })
        assertEquals(listOf("rent", "dining"), fun_.categories.sortedBy { it.sortOrder }.map { it.id })

        val moved = fun_.categories.single { it.id == "rent" }
        assertEquals("fun", moved.groupId)
        assertEquals(false, moved.isIncome)
        assertEquals(false, moved.hidden)
        // Actual's moveCategory writes sort_order and cat_group only (actua#927).
        val columns = database.getMessagesSince(com.azimulkabir.actua.data.sync.HlcTimestamp.ZERO.toString())
            .filter { it.dataset == "categories" && it.row == "rent" }.map { it.column }.toSet()
        assertEquals(setOf("sort_order", "cat_group"), columns)
    }

    @Test
    fun sortCategoriesOrdersTheGroupByNameAndLeavesOtherGroupsAlone() = withDatabase { database, _ ->
        val writer = ActualEntityWriter(database, nodeId = "cdcdcdcdcdcdcdcd")
        val before = database.fetchCategoryGroups()
        val otherOrders = before.filter { it.id != "bills" }.flatMap { it.categories }.associate { it.id to it.sortOrder }

        writer.sortCategories("bills", descending = true)
        val after = database.fetchCategoryGroups()
        val bills = after.single { it.id == "bills" }
        val expected = before.single { it.id == "bills" }.categories.sortedWith(CategorySort.comparator(descending = true)).map { it.id }
        assertEquals(expected, bills.categories.sortedBy { it.sortOrder }.map { it.id })
        assertEquals(otherOrders, after.filter { it.id != "bills" }.flatMap { it.categories }.associate { it.id to it.sortOrder })

        writer.sortCategories("bills")
        val ascending = database.fetchCategoryGroups().single { it.id == "bills" }
        assertEquals(expected.reversed(), ascending.categories.sortedBy { it.sortOrder }.map { it.id })
    }

    @Test
    fun movingACategoryKeepsItsOwnHiddenFlag() = withDatabase { database, _ ->
        val writer = ActualEntityWriter(database, nodeId = "abababababababab")
        // A hidden category moved to a visible group stays hidden.
        writer.setCategoryHidden("rent", true)
        writer.moveCategory("rent", "fun", null)
        // A visible category moved into a hidden group is hidden only through the group.
        writer.setCategoryGroupHidden("fun", true)
        writer.moveCategory("electric", "fun", null)

        val categories = database.fetchCategoryGroups().flatMap { it.categories }.associateBy { it.id }
        assertEquals(true, categories.getValue("rent").hidden)
        assertEquals(false, categories.getValue("electric").hidden)
    }

    @Test
    fun renamingACategoryToANameUsedInItsGroupIsRejected() = withDatabase { database, _ ->
        val writer = ActualEntityWriter(database, nodeId = "efefefefefefefef")
        // Hidden categories count, and the comparison ignores case (actua#928).
        writer.setCategoryHidden("rent", true)
        assertThrows(IllegalArgumentException::class.java) { writer.renameCategory("electric", "RENT") }
        // Another group's names and a different capitalisation of its own name are fine.
        writer.renameCategory("electric", "Dining")
        writer.renameCategory("rent", "RENT")

        val names = database.fetchCategoryGroups().single { it.id == "bills" }.categories.associate { it.id to it.name }
        assertEquals(mapOf("rent" to "RENT", "electric" to "Dining"), names)
    }

    @Test
    fun renamingAGroupToAnotherGroupsNameIsRejected() = withDatabase { database, _ ->
        val writer = ActualEntityWriter(database, nodeId = "fefefefefefefefe")
        assertThrows(IllegalArgumentException::class.java) { writer.renameCategoryGroup("fun", "BILLS") }
        writer.renameCategoryGroup("fun", "FUN")

        assertEquals("FUN", database.fetchCategoryGroups().single { it.id == "fun" }.name)
    }

    @Test
    fun movingACategoryIntoAGroupWithItsNameIsRejected() = withDatabase { database, _ ->
        val writer = ActualEntityWriter(database, nodeId = "dededededededede")
        writer.createCategory("rent", "fun")

        assertThrows(IllegalArgumentException::class.java) { writer.moveCategory("rent", "fun", null) }
        assertEquals("bills", database.fetchCategoryGroups().flatMap { it.categories }.single { it.id == "rent" }.groupId)
    }

    @Test
    fun aCategoryCreatedInAHiddenGroupIsNotHiddenItself() = withDatabase { database, _ ->
        val writer = ActualEntityWriter(database, nodeId = "cdcdcdcdcdcdcdcd")
        writer.setCategoryGroupHidden("fun", true)
        val id = writer.createCategory("Games", "fun")

        assertEquals(false, database.fetchCategoryGroups().flatMap { it.categories }.single { it.id == id }.hidden)
    }

    /** actualbudget/actual#9374: a category must never be pointed at a group that is missing or deleted. */
    @Test
    fun noWriterSetsACategoryGroupThatIsMissingOrDeleted() = withDatabase { database, _ ->
        val writer = ActualEntityWriter(database, nodeId = "f0f0f0f0f0f0f0f0")
        val deleted = writer.createCategoryGroup("Temp")
        writer.deleteCategoryGroup(deleted, "bills")
        val before = database.fetchCategoryGroups().flatMap { it.categories }.associate { it.id to it.groupId }

        listOf("nope", "", deleted).forEach { group ->
            assertThrows(IllegalStateException::class.java) { writer.createCategory("Games", group) }
            assertThrows(IllegalStateException::class.java) { writer.moveCategory("rent", group, null) }
            assertThrows(IllegalStateException::class.java) { writer.deleteCategoryGroup("fun", group) }
        }

        assertEquals(before, database.fetchCategoryGroups().flatMap { it.categories }.associate { it.id to it.groupId })
    }

    @Test
    fun moveCategoryToEndOfGroupWhenBeforeIdNull() = withDatabase { database, _ ->
        val writer = ActualEntityWriter(database, nodeId = "cccccccccccccccc")
        writer.moveCategory("rent", "bills", null)
        val group = database.fetchCategoryGroups().single { it.id == "bills" }
        assertEquals(listOf("electric", "rent"), group.categories.sortedBy { it.sortOrder }.map { it.id })
    }

    @Test
    fun moveCategoryGroupReordersGroups() = withDatabase { database, _ ->
        val writer = ActualEntityWriter(database, nodeId = "dddddddddddddddd")
        writer.moveCategoryGroup("fun", "bills")
        val groups = database.fetchCategoryGroups().sortedBy { it.sortOrder }
        assertEquals(listOf("fun", "bills", "income"), groups.map { it.id })
    }

    @Test
    fun moveCategoryGroupCannotMoveTheIncomeGroup() = withDatabase { database, _ ->
        val writer = ActualEntityWriter(database, nodeId = "eeeeeeeeeeeeeeee")
        try {
            writer.moveCategoryGroup("income", "bills")
            fail("Expected the income group's position to be fixed")
        } catch (_: IllegalArgumentException) {
            // expected: moveCategoryGroup enforces this with require(), not error()
        }
        val groups = database.fetchCategoryGroups().sortedBy { it.sortOrder }
        assertEquals(listOf("bills", "fun", "income"), groups.map { it.id })
    }

    @Test
    fun moveAccountReordersAccounts() = withDatabase { database, _ ->
        val writer = ActualEntityWriter(database, nodeId = "1111111111111111")
        writer.moveAccount("savings", "checking")
        val accounts = database.fetchAccounts().sortedBy { it.sortOrder }
        assertEquals(listOf("savings", "checking", "cash"), accounts.map { it.id })
    }

    @Test
    fun moveAccountToEndWhenBeforeIdNull() = withDatabase { database, _ ->
        val writer = ActualEntityWriter(database, nodeId = "2222222222222222")
        writer.moveAccount("checking", null)
        val accounts = database.fetchAccounts().sortedBy { it.sortOrder }
        assertEquals(listOf("savings", "cash", "checking"), accounts.map { it.id })
    }

    @Test
    fun reorderAccountsWritesOneBatchOfSortOrdersOnly() = withDatabase { database, _ ->
        val writer = ActualEntityWriter(database, nodeId = "3333333333333333")
        val since = database.maxMessageTimestamp() ?: com.azimulkabir.actua.data.sync.HlcTimestamp.ZERO.toString()
        writer.reorderAccounts(listOf("cash", "savings", "checking"))
        assertEquals(listOf("cash", "savings", "checking"), database.fetchAccounts().sortedBy { it.sortOrder }.map { it.id })
        val columns = database.getMessagesSince(since).filter { it.dataset == "accounts" }.map { it.column }.toSet()
        assertEquals(setOf("sort_order"), columns)

        // Undo puts the previous order back.
        writer.reorderAccounts(listOf("checking", "savings", "cash"))
        assertEquals(listOf("checking", "savings", "cash"), database.fetchAccounts().sortedBy { it.sortOrder }.map { it.id })
        assertThrows(IllegalArgumentException::class.java) { writer.reorderAccounts(listOf("checking", "gone")) }
    }

    @Test
    fun reorderingSurvivesReopeningTheDatabase() = withDatabase { database, file ->
        val writer = ActualEntityWriter(database, nodeId = "ffffffffffffffff")
        writer.moveCategory("electric", "bills", "rent")
        writer.moveCategoryGroup("fun", "bills")
        writer.moveAccount("cash", "checking")

        ActualBudgetDatabase.open(file).use { reopened ->
            val groups = reopened.fetchCategoryGroups().sortedBy { it.sortOrder }
            assertEquals(listOf("fun", "bills", "income"), groups.map { it.id })
            assertEquals(
                listOf("electric", "rent"),
                groups.single { it.id == "bills" }.categories.sortedBy { it.sortOrder }.map { it.id },
            )
            assertEquals(listOf("cash", "checking", "savings"), reopened.fetchAccounts().sortedBy { it.sortOrder }.map { it.id })
            assertTrue(reopened.maxMessageTimestamp() != null)
        }
    }

    @Test
    fun accountGroupCrudAndReordering() = withDatabase { database, _ ->
        val writer = ActualEntityWriter(database, nodeId = "cccccccccccccccc")
        val g1 = writer.createAccountGroup("Personal")
        val g2 = writer.createAccountGroup("Business")
        assertEquals(listOf("Personal", "Business"), database.fetchAccountGroups().map { it.name })

        writer.renameAccountGroup(g1, "Personal Expenses")
        assertEquals("Personal Expenses", database.fetchAccountGroups().single { it.id == g1 }.name)

        writer.moveAccountGroup(g2, g1)
        assertEquals(listOf(g2, g1), database.fetchAccountGroups().map { it.id })

        writer.setAccountGroup("checking", g1)
        assertEquals(g1, database.fetchAccounts().single { it.id == "checking" }.groupId)

        writer.deleteAccountGroup(g1)
        assertTrue(database.fetchAccountGroups().none { it.id == g1 })
        assertNull(database.fetchAccounts().single { it.id == "checking" }.groupId)
    }

    private fun withDatabase(block: (ActualBudgetDatabase, File) -> Unit) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File(context.cacheDir, "entity-writer-reorder-${UUID.randomUUID()}.sqlite")
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE accounts (id TEXT PRIMARY KEY, name TEXT, type TEXT, offbudget INTEGER DEFAULT 0, closed INTEGER DEFAULT 0, sort_order REAL, account_group_id TEXT, tombstone INTEGER DEFAULT 0)")
            db.execSQL("CREATE TABLE account_groups (id TEXT PRIMARY KEY, name TEXT, sort_order REAL, tombstone INTEGER DEFAULT 0)")
            db.execSQL("CREATE TABLE categories (id TEXT PRIMARY KEY, name TEXT, cat_group TEXT, is_income INTEGER DEFAULT 0, hidden INTEGER DEFAULT 0, sort_order REAL, tombstone INTEGER DEFAULT 0)")
            db.execSQL("CREATE TABLE category_groups (id TEXT PRIMARY KEY, name TEXT, is_income INTEGER DEFAULT 0, hidden INTEGER DEFAULT 0, sort_order REAL, tombstone INTEGER DEFAULT 0)")
            db.execSQL("CREATE TABLE category_mapping (id TEXT PRIMARY KEY, transferId TEXT)")
            db.execSQL("CREATE TABLE payee_mapping (id TEXT PRIMARY KEY)")
            db.execSQL("CREATE TABLE payees (id TEXT PRIMARY KEY)")
            db.execSQL("CREATE TABLE transactions (id TEXT PRIMARY KEY, acct TEXT, amount INTEGER, date INTEGER, cleared INTEGER DEFAULT 0, reconciled INTEGER DEFAULT 0, isChild INTEGER DEFAULT 0, isParent INTEGER DEFAULT 0, parent_id TEXT, tombstone INTEGER DEFAULT 0)")
            db.execSQL("CREATE TABLE zero_budgets (id TEXT PRIMARY KEY)")
            db.execSQL("CREATE TABLE messages_clock (id INTEGER PRIMARY KEY, clock TEXT)")
            db.execSQL("CREATE TABLE messages_crdt (id INTEGER PRIMARY KEY, timestamp TEXT NOT NULL UNIQUE, dataset TEXT NOT NULL, row TEXT NOT NULL, column TEXT NOT NULL, value BLOB NOT NULL)")

            // The income group's sort_order sits far above the expense groups', matching real
            // Actual data, so shoving expense sort_order values around it never interleaves it.
            db.execSQL("INSERT INTO category_groups VALUES ('bills','Bills',0,0,1.0,0), ('fun','Fun',0,0,2.0,0), ('income','Income',1,0,1000000.0,0)")
            db.execSQL("INSERT INTO categories VALUES ('rent','Rent','bills',0,0,1.0,0), ('electric','Electric','bills',0,0,2.0,0), ('dining','Dining','fun',0,0,1.0,0), ('salary','Salary','income',1,0,1.0,0)")
            db.execSQL("INSERT INTO accounts (id, name, type, offbudget, closed, sort_order, tombstone) VALUES ('checking','Checking','checking',0,0,1.0,0), ('savings','Savings','savings',0,0,2.0,0), ('cash','Cash','cash',0,0,3.0,0)")
        }
        try {
            ActualBudgetDatabase.open(file).use { block(it, file) }
        } finally {
            file.delete()
        }
    }
}
