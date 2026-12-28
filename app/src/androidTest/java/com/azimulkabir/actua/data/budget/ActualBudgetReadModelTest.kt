package com.azimulkabir.actua.data.budget

import android.database.sqlite.SQLiteDatabase
import androidx.test.platform.app.InstrumentationRegistry
import com.azimulkabir.actua.data.budget.model.ActualAccountType
import com.azimulkabir.actua.data.budget.model.ActualTransaction
import com.azimulkabir.actua.data.schedules.DayDate
import com.azimulkabir.actua.model.CreditCardCycle
import com.azimulkabir.actua.model.TransactionStatusFilter
import com.azimulkabir.actua.model.paymentDue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.UUID

class ActualBudgetReadModelTest {
    @Test fun readsSyncedDashboardPagesAndWidgetOrder() = withDatabase { database ->
        val pages = database.fetchDashboardPages()
        assertEquals(listOf("Main"), pages.map { it.name })
        val widgets = database.fetchDashboardWidgets(pages.single().id)
        assertEquals(listOf("summary", "cash"), widgets.map { it.id })
        assertEquals("summary-card", widgets.first().type)
    }

    @Test
    fun readsActualRelationshipsAndSplitAwareBalances() = withDatabase { database ->
        val accounts = database.fetchAccounts()
        assertEquals(listOf("checking", "savings"), accounts.map { it.id })
        assertEquals(ActualAccountType.CHECKING, accounts.first().type)
        // -1000 ordinary, -1000 transfer, and (-600 + -400) split children.
        // The split parent is excluded.
        // The orphan and half-synced rows are excluded too.
        assertEquals(-3_000, accounts.first().balanceCents)
        assertEquals(0, accounts.first().clearedCents)
        assertEquals(-3_000, accounts.first().unclearedCents)
        assertEquals(0, accounts.first().reconciledCents)
        assertEquals(-700, accounts.last().balanceCents)

        val groups = database.fetchCategoryGroups()
        assertEquals("Essentials", groups.single().name)
        assertEquals(listOf("Groceries", "Rent", "Budget Test"), groups.single().categories.map { it.name })
        assertEquals(3, database.fetchPayees().size)
        assertTrue(database.fetchPayees().any { it.name == "Store" })

        val transactions = database.fetchTransactions(accountId = "checking")
        val ordinary = transactions.first { it.id == "ordinary" }
        val transfer = transactions.first { it.id == "transfer-out" }
        val split = transactions.first { it.id == "split-parent" }
        assertEquals("Store", ordinary.payeeName)
        assertEquals("Savings", transfer.payeeName)
        assertEquals("savings", transfer.transferAccountId)
        assertEquals(listOf("Groceries", "Rent"), split.splitPortions.map { it.categoryName })
        assertEquals(listOf("split-a", "split-b"), split.splitPortions.map { it.id })
        assertNull(split.categoryName)
    }

    @Test
    fun migrationAddsScheduleAndReplaysLatestStoredValue() = withDatabase { database ->
        val transaction = database.fetchTransactions().first { it.id == "ordinary" }
        assertEquals("schedule-new", transaction.scheduleId)
    }

    @Test
    fun migrationAddsCurrentActualAccountGroupSchema() {
        val file = createDatabaseFile()
        try {
            ActualBudgetDatabase.open(file).close()
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                assertTrue(db.rawQuery("SELECT 1 FROM account_groups LIMIT 1", null).use { it.columnCount == 1 })
                assertTrue(db.rawQuery("PRAGMA table_info(accounts)", null).use { cursor ->
                    val name = cursor.getColumnIndexOrThrow("name")
                    generateSequence { if (cursor.moveToNext()) cursor.getString(name) else null }
                        .any { it == "account_group_id" }
                })
                assertTrue(db.rawQuery("PRAGMA table_info(schedules)", null).use { cursor ->
                    val name = cursor.getColumnIndexOrThrow("name")
                    generateSequence { if (cursor.moveToNext()) cursor.getString(name) else null }
                        .any { it == "sort_order" }
                })
                assertTrue(db.rawQuery(
                    "SELECT 1 FROM __migrations__ WHERE id = 1783004650757", null,
                ).use { it.moveToFirst() })
                assertTrue(db.rawQuery(
                    "SELECT 1 FROM __migrations__ WHERE id = 1787013118115", null,
                ).use { it.moveToFirst() })
            }
        } finally {
            file.delete()
        }
    }

    /**
     * Actual's account grouping is experimental server-side; a budget with no groups configured
     * must read/display exactly as before (empty `fetchAccountGroups()`, null `groupId`). Once a
     * server assigns accounts to groups, those rows must round-trip through Actua's reads without
     * any local write path modifying them.
     */
    @Test
    fun accountGroupsAreAbsentUntilTheServerAssignsThemThenRoundTripOnRead() {
        val file = createDatabaseFile()
        try {
            ActualBudgetDatabase.open(file).use { database ->
                assertTrue(database.fetchAccountGroups().isEmpty())
                assertTrue(database.fetchAccounts().all { it.groupId == null })
            }
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                db.execSQL("INSERT INTO account_groups VALUES ('personal','Personal',1,0), ('business','Business',2,0)")
                db.execSQL("UPDATE accounts SET account_group_id = 'personal' WHERE id = 'checking'")
                db.execSQL("UPDATE accounts SET account_group_id = 'business' WHERE id = 'savings'")
            }
            ActualBudgetDatabase.open(file).use { database ->
                val groups = database.fetchAccountGroups()
                assertEquals(listOf("Personal", "Business"), groups.map { it.name })

                val accounts = database.fetchAccounts()
                assertEquals("personal", accounts.first { it.id == "checking" }.groupId)
                assertEquals("business", accounts.first { it.id == "savings" }.groupId)
            }
        } finally {
            file.delete()
        }
    }

    /**
     * Older Actual servers pre-date the cleanup automation schema, so a budget downloaded from
     * one has neither `cleanup_groups` nor `categories.cleanup_def`. Confirms the defensive
     * migration adds both, and that a `cleanup_def`/`cleanup_groups` write lands in one atomic
     * CRDT batch and reads back through both `fetchCategoryGroups()` and `fetchCleanupGroups()`.
     */
    @Test
    fun cleanupSchemaMigratesAndRoundTripsThroughOneAtomicBatch() {
        val file = createDatabaseFile()
        try {
            ActualBudgetDatabase.open(file).use { database ->
                assertTrue(database.fetchCleanupGroups(includeTombstoned = true).isEmpty())

                var scheduledPushes = 0
                val writer = ActualEntityWriter(database, "efefefefefefefef", onWrite = { scheduledPushes++ })
                val cleanupDef = requireNotNull(
                    com.azimulkabir.actua.model.CleanupTarget.encode(
                        listOf(com.azimulkabir.actua.model.CleanupTarget(
                            com.azimulkabir.actua.model.CleanupTarget.Role.SINK, groupId = "vacation-group", weight = 2,
                        )),
                    ),
                )
                writer.refreshCleanupDefinitions(
                    categoryCleanupDefs = mapOf("budgetcat" to cleanupDef),
                    groupUpserts = mapOf("vacation-group" to "Vacation Fund"),
                    orphanGroupIds = emptySet(),
                )

                assertEquals(1, scheduledPushes)
                val groups = database.fetchCleanupGroups()
                assertEquals(listOf("vacation-group" to "Vacation Fund"), groups.map { it.id to it.name })

                val category = database.fetchCategoryGroups().flatMap { it.categories }.single { it.id == "budgetcat" }
                assertEquals(cleanupDef, category.cleanupDef)
                val budgetCategory = database.fetchBudgetMonth("2026-09").categories.single { it.categoryId == "budgetcat" }
                assertEquals(cleanupDef, budgetCategory.cleanupDef)

                // Tombstoning the group (an orphan re-scan) keeps the row instead of deleting it.
                writer.refreshCleanupDefinitions(emptyMap(), emptyMap(), setOf("vacation-group"))
                assertTrue(database.fetchCleanupGroups().isEmpty())
                assertEquals(1, database.fetchCleanupGroups(includeTombstoned = true).size)
            }
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                assertTrue(db.rawQuery("SELECT 1 FROM cleanup_groups LIMIT 1", null).use { it.columnCount == 1 })
                assertTrue(db.rawQuery("PRAGMA table_info(categories)", null).use { cursor ->
                    val name = cursor.getColumnIndexOrThrow("name")
                    generateSequence { if (cursor.moveToNext()) cursor.getString(name) else null }
                        .any { it == "cleanup_def" }
                })
            }
        } finally {
            file.delete()
        }
    }

    @Test
    fun scheduleTransactionsCanBeFetchedAndUnlinkedThroughCrdt() = withDatabase { database ->
        val linked = database.fetchScheduleTransactions("schedule-new")
        assertEquals(listOf("ordinary"), linked.map { it.id })

        ActualTransactionWriter(database, "1212121212121212")
            .setScheduleLink(linked.single(), null)

        assertTrue(database.fetchScheduleTransactions("schedule-new").isEmpty())
        assertNull(database.fetchTransaction("ordinary")?.scheduleId)
        assertTrue(database.getMessagesSince(com.azimulkabir.actua.data.sync.HlcTimestamp.ZERO.toString()).any {
            it.dataset == "transactions" && it.row == "ordinary" && it.column == "schedule"
        })
    }

    @Test
    fun transactionStateFiltersApplyBeforePagingAndSearch() = withDatabase { database ->
        val ordinary = requireNotNull(database.fetchTransaction("ordinary"))
        ActualTransactionWriter(database).updateTransaction(
            ordinary.copy(reconciled = true, cleared = true), setOf("reconciled", "cleared"),
        )

        assertTrue(database.fetchTransactions(hideReconciled = true).none { it.id == "ordinary" })
        assertTrue(database.fetchTransactions(query = "Store").any { it.id == "ordinary" })
        assertTrue(database.fetchTransactions(query = "Store", hideReconciled = true).none { it.id == "ordinary" })
        assertTrue(database.fetchTransactions(unclearedOnly = true).none { it.id == "ordinary" })
    }

    @Test
    fun reconciledStatusFilterReturnsOnlyReconciledRows() = withDatabase { database ->
        val ordinary = requireNotNull(database.fetchTransaction("ordinary"))
        ActualTransactionWriter(database).updateTransaction(
            ordinary.copy(reconciled = true, cleared = true), setOf("reconciled", "cleared"),
        )

        val reconciled = database.fetchTransactions(statusFilter = TransactionStatusFilter.RECONCILED)
        assertEquals(listOf("ordinary"), reconciled.map { it.id })
        assertTrue(database.fetchTransactions(statusFilter = TransactionStatusFilter.CLEARED).none { it.id == "ordinary" })
        assertTrue(database.fetchTransactions().any { it.id == "ordinary" })
    }

    @Test
    fun hideReconciledUsesActualSyncedPerAccountPreference() = withDatabase { database ->
        assertTrue(database.fetchHideReconciledAccountIds().isEmpty())
        val writer = ActualEntityWriter(database, nodeId = "dddddddddddddddd")

        writer.setPreference(ActualBudgetDatabase.HIDE_RECONCILED_PREFERENCE_PREFIX + "checking", "true")
        writer.setPreference(ActualBudgetDatabase.HIDE_RECONCILED_PREFERENCE_PREFIX + "savings", "false")
        assertEquals(setOf("checking"), database.fetchHideReconciledAccountIds())
        assertTrue(database.getMessagesSince(com.azimulkabir.actua.data.sync.HlcTimestamp.ZERO.toString()).any {
            it.dataset == "preferences" && it.row == "hide-reconciled-checking" && it.column == "value"
        })

        writer.setPreference(ActualBudgetDatabase.HIDE_RECONCILED_PREFERENCE_PREFIX + "checking", "false")
        assertTrue(database.fetchHideReconciledAccountIds().isEmpty())
    }

    /** #1417: Actual 26.11 stores the All Accounts list's switch under `hide-reconciled-all`. */
    @Test
    fun hideReconciledForTheAllAccountsListUsesTheAllPreference() = withDatabase { database ->
        val writer = ActualEntityWriter(database, nodeId = "dededededededede")
        writer.setPreference(ActualBudgetDatabase.HIDE_RECONCILED_PREFERENCE_PREFIX + ActualBudgetDatabase.ALL_ACCOUNTS_VIEW_ID, "true")
        writer.setPreference(ActualBudgetDatabase.HIDE_RECONCILED_PREFERENCE_PREFIX + "checking", "true")
        assertEquals(setOf("all", "checking"), database.fetchHideReconciledAccountIds())
        assertTrue(database.getMessagesSince(com.azimulkabir.actua.data.sync.HlcTimestamp.ZERO.toString()).any {
            it.dataset == "preferences" && it.row == "hide-reconciled-all" && it.column == "value"
        })

        writer.setPreference(ActualBudgetDatabase.HIDE_RECONCILED_PREFERENCE_PREFIX + ActualBudgetDatabase.ALL_ACCOUNTS_VIEW_ID, "false")
        assertEquals(setOf("checking"), database.fetchHideReconciledAccountIds())
    }

    @Test
    fun uncategorizedFilterExcludesOffBudgetAccounts() = withDatabase { database ->
        val offBudgetAccountId = ActualEntityWriter(database, idFactory = { "off-budget-uncat-acct" })
            .createAccount("Off Budget", offBudget = true, startingBalanceCents = 0)
        var transactionId = 0
        val ids = { "uncat-tx-${++transactionId}" }
        val service = ActualTransactionFormService(
            database, ActualTransactionWriter(database, idFactory = ids), idFactory = ids,
        )

        val offBudgetTxId = requireNotNull(service.save(ActualTransactionForm(
            accountId = offBudgetAccountId, type = ActualTransactionType.EXPENSE,
            amount = "5", payeeName = "Interest", date = 20260908,
        )))
        val onBudgetTxId = requireNotNull(service.save(ActualTransactionForm(
            accountId = "checking", type = ActualTransactionType.EXPENSE,
            amount = "7", payeeName = "Store", date = 20260908,
        )))

        val uncategorized = database.fetchTransactions(statusFilter = TransactionStatusFilter.UNCATEGORIZED).map { it.id }
        assertTrue(onBudgetTxId in uncategorized)
        assertTrue(offBudgetTxId !in uncategorized)
    }

    @Test
    fun reconciliationLocksEveryClearedStoredRowAtomically() = withDatabase { database ->
        val writer = ActualTransactionWriter(database, nodeId = "abababababababab")
        val ordinary = requireNotNull(database.fetchTransaction("ordinary"))
        val parent = requireNotNull(database.fetchTransaction("split-parent"))
        val children = database.fetchChildTransactions(parent.id)
        val transfer = requireNotNull(database.fetchTransaction("transfer-out"))
        writer.mutate(updates = (listOf(ordinary, parent, transfer) + children).map {
            it to it.copy(cleared = true)
        })

        assertEquals(5, database.fetchClearedUnreconciledTransactions("checking").size)
        assertEquals(5, writer.reconcileClearedTransactions("checking"))
        assertTrue(database.fetchClearedUnreconciledTransactions("checking").isEmpty())
        assertTrue(requireNotNull(database.fetchTransaction("ordinary")).reconciled)
        assertTrue(requireNotNull(database.fetchTransaction("split-parent")).reconciled)
        assertTrue(database.fetchChildTransactions("split-parent").all { it.reconciled })
        assertTrue(requireNotNull(database.fetchTransaction("transfer-out")).reconciled)
        assertTrue(requireNotNull(database.fetchTransaction("transfer-in")).reconciled.not())
    }

    @Test
    fun unlockingAReconciledSplitUnlocksTheWholeGroupAndKeepsItCleared() = withDatabase { database ->
        val writer = ActualTransactionWriter(database, nodeId = "efefefefefefefef")
        val parent = requireNotNull(database.fetchTransaction("split-parent"))
        val children = database.fetchChildTransactions(parent.id)
        writer.mutate(updates = (listOf(parent) + children).map { it to it.copy(cleared = true, reconciled = true) })

        // Unlocking from a child unlocks the parent and every sibling, like Actual's makeChild.
        writer.unlockTransaction(requireNotNull(database.fetchTransactionRow(children.first().id)))

        val after = listOf(requireNotNull(database.fetchTransaction(parent.id))) +
            database.fetchChildTransactions(parent.id)
        assertTrue(after.none { it.reconciled })
        assertTrue(after.all { it.cleared })
    }

    @Test
    fun clearingASplitKeepsItsStoredChildrenAligned() = withDatabase { database ->
        val writer = ActualTransactionWriter(database, nodeId = "cdcdcdcdcdcdcdcd")
        val parent = requireNotNull(database.fetchTransaction("split-parent"))
        writer.setCleared(parent, true)

        assertTrue(requireNotNull(database.fetchTransaction(parent.id)).cleared)
        assertTrue(database.fetchChildTransactions(parent.id).all { it.cleared })
    }

    @Test
    fun writesPayeesTransactionsTransfersSplitsUpdatesAndDeletesWithMessages() = withDatabase { database ->
        var nextId = 0
        val writer = ActualTransactionWriter(database, idFactory = { "new-${++nextId}" })
        val payee = writer.resolveOrCreatePayee("New Shop")
        assertEquals(payee.id, writer.resolveOrCreatePayee("new shop").id)

        val ordinary = transaction("new-tx", "checking", -250, 20260904, payee.id, "grocery")
        writer.createTransaction(ordinary)
        writer.updateTransaction(ordinary.copy(amountCents = -300, cleared = true), setOf("amount", "cleared"))

        val source = transaction("new-source", "checking", -500, 20260904, "transfer-savings", null, transfer = "new-target")
        val target = transaction("new-target", "savings", 500, 20260904, null, null, transfer = "new-source")
        writer.createTransfer(source, target)

        val parent = transaction("new-parent", "checking", -1_000, 20260904, payee.id, null, parentFlag = true)
        val childA = transaction("new-child-a", "checking", -700, 20260904, payee.id, "grocery", parent = parent.id)
        val childB = transaction("new-child-b", "checking", -300, 20260904, payee.id, "rent", parent = parent.id)
        writer.createSplit(parent, listOf(childA, childB))
        writer.deleteTransaction(parent)

        val written = database.fetchTransactions(accountId = "checking")
        assertEquals(-300, written.first { it.id == "new-tx" }.amountCents)
        assertTrue(written.first { it.id == "new-tx" }.cleared)
        assertEquals("Savings", written.first { it.id == "new-source" }.payeeName)
        assertTrue(written.none { it.id == "new-parent" })
        assertTrue(database.getMessagesSince(com.azimulkabir.actua.data.sync.HlcTimestamp.ZERO.toString()).any {
            it.dataset == "payee_mapping" && it.row == payee.id
        })
        assertTrue(database.getMessagesSince(com.azimulkabir.actua.data.sync.HlcTimestamp.ZERO.toString()).any {
            it.row == "new-parent" && it.column == "tombstone" && it.value == "N:1"
        })
    }

    @Test
    fun formServiceRoutesExpenseTransferAndSplitEditsLikeIos() = withDatabase { database ->
        var next = 0
        val ids = { "form-${++next}" }
        val writer = ActualTransactionWriter(database, idFactory = ids)
        val service = ActualTransactionFormService(database, writer, idFactory = ids, nowMillis = { 2_000_000.0.toLong() })

        val expenseId = service.save(ActualTransactionForm(
            accountId = "checking", type = ActualTransactionType.EXPENSE,
            amount = "12.345", payeeName = "Corner Shop", categoryId = "grocery",
            date = 20260904, cleared = true,
        ))
        assertEquals(-1_235L, database.fetchTransaction(expenseId!!)?.amountCents)
        assertEquals("Corner Shop", database.fetchTransaction(expenseId)?.payeeName)

        service.save(ActualTransactionForm(
            accountId = "checking", type = ActualTransactionType.TRANSFER,
            amount = "5", transferToAccountId = "savings", date = 20260904,
        ))
        val transfer = database.fetchTransactions("checking").first { it.id.startsWith("form-") && it.transferId != null }
        assertEquals(-500L, transfer.amountCents)
        assertEquals(500L, database.fetchTransaction(transfer.transferId!!)?.amountCents)

        service.save(ActualTransactionForm(
            accountId = "checking", type = ActualTransactionType.EXPENSE,
            amount = "10", payeeName = "Store", date = 20260904,
            splits = listOf(
                ActualSplitLineForm(categoryId = "grocery", amount = "6"),
                ActualSplitLineForm(categoryId = "rent", amount = "4"),
            ),
        ))
        val parent = database.fetchTransactions("checking").first { it.id.startsWith("form-") && it.isParent }
        val children = database.fetchChildTransactions(parent.id)
        service.save(ActualTransactionForm(
            accountId = "checking", type = ActualTransactionType.EXPENSE,
            amount = "10", payeeName = "Store", date = 20260905, cleared = true,
            splits = listOf(
                ActualSplitLineForm(childId = children[0].id, categoryId = "rent", amount = "7"),
                ActualSplitLineForm(categoryId = "grocery", amount = "3"),
            ),
        ), original = parent)
        val editedChildren = database.fetchChildTransactions(parent.id)
        assertEquals(listOf(-700L, -300L), editedChildren.map { it.amountCents })
        assertTrue(editedChildren.all { it.date == 20260905 && it.cleared })
        assertTrue(editedChildren.none { it.id == children[1].id })

        service.save(ActualTransactionForm(
            accountId = "checking", type = ActualTransactionType.EXPENSE,
            amount = "10", payeeName = "Store", categoryId = "grocery",
            date = 20260906, collapseSplit = true,
        ), original = database.fetchTransaction(parent.id))
        val collapsed = database.fetchTransaction(parent.id)!!
        assertTrue(!collapsed.isParent)
        assertEquals(-1_000L, collapsed.amountCents)
        assertEquals("grocery", collapsed.categoryId)
        assertTrue(database.fetchChildTransactions(parent.id).isEmpty())
    }

    @Test
    fun formServiceAllowsZeroAmountButRejectsNegative() = withDatabase { database ->
        var next = 0
        val ids = { "zero-${++next}" }
        val service = ActualTransactionFormService(
            database, ActualTransactionWriter(database, idFactory = ids), idFactory = ids,
        )

        val expenseId = service.save(ActualTransactionForm(
            accountId = "checking", type = ActualTransactionType.EXPENSE,
            amount = "0", payeeName = "Placeholder", date = 20260908,
        ))
        assertEquals(0L, database.fetchTransaction(expenseId!!)?.amountCents)

        service.save(ActualTransactionForm(
            accountId = "checking", type = ActualTransactionType.TRANSFER,
            amount = "0.00", transferToAccountId = "savings", date = 20260908,
        ))
        val transfer = database.fetchTransactions("checking")
            .first { it.id.startsWith("zero-") && it.transferId != null }
        assertEquals(0L, transfer.amountCents)
        assertEquals(0L, database.fetchTransaction(transfer.transferId!!)?.amountCents)

        assertThrows(ActualTransactionFormException.InvalidAmount::class.java) {
            service.save(ActualTransactionForm(
                accountId = "checking", type = ActualTransactionType.EXPENSE,
                amount = "-5", payeeName = "Invalid", date = 20260908,
            ))
        }
    }

    @Test
    fun transferUpdatesAndConversionsKeepBothLegsSymmetric() = withDatabase { database ->
        var next = 0
        val ids = { "symmetry-${++next}" }
        val service = ActualTransactionFormService(
            database, ActualTransactionWriter(database, idFactory = ids), idFactory = ids,
        )

        val originalTransfer = requireNotNull(database.fetchTransaction("transfer-out"))
        service.save(ActualTransactionForm(
            accountId = "checking", type = ActualTransactionType.TRANSFER,
            amount = "12.34", transferToAccountId = "savings", date = 20260908,
            notes = "updated pair", cleared = true,
        ), originalTransfer)
        val updatedSource = requireNotNull(database.fetchTransaction("transfer-out"))
        val updatedTarget = requireNotNull(database.fetchTransaction("transfer-in"))
        // loot-core `updateTransfer` leaves the other leg's date alone unless `sync-transfer-date` is on.
        assertTransferPair(updatedSource, updatedTarget, -1_234L, 20260908, targetDate = 20260902)
        assertEquals("updated pair", updatedSource.notes)
        assertEquals("updated pair", updatedTarget.notes)

        val ordinary = requireNotNull(database.fetchTransaction("ordinary"))
        service.save(ActualTransactionForm(
            accountId = "checking", type = ActualTransactionType.TRANSFER,
            amount = "7.89", transferToAccountId = "savings", date = 20260909,
        ), ordinary)
        val converted = requireNotNull(database.fetchTransaction("ordinary"))
        val partner = requireNotNull(converted.transferId?.let(database::fetchTransaction))
        assertTransferPair(converted, partner, -789L, 20260909)
    }

    @Test
    fun standardTransactionConvertsToSplitWithoutLeavingParentCategory() = withDatabase { database ->
        var next = 0
        val ids = { "conversion-${++next}" }
        val service = ActualTransactionFormService(
            database, ActualTransactionWriter(database, idFactory = ids), idFactory = ids,
        )
        val original = requireNotNull(database.fetchTransaction("ordinary"))

        service.save(ActualTransactionForm(
            accountId = "checking", type = ActualTransactionType.EXPENSE,
            amount = "10", payeeName = "Store", date = 20260908,
            splits = listOf(
                ActualSplitLineForm(categoryId = "grocery", amount = "6"),
                ActualSplitLineForm(categoryId = "rent", amount = "4"),
            ),
        ), original)

        val parent = requireNotNull(database.fetchTransaction(original.id))
        val children = database.fetchChildTransactions(parent.id)
        assertTrue(parent.isParent)
        assertNull(parent.categoryId)
        assertEquals(parent.amountCents, children.sumOf { it.amountCents })
        assertEquals(listOf("grocery", "rent"), children.map { it.categoryId })
        assertTrue(children.all { it.parentId == parent.id && it.accountId == parent.accountId })
    }

    @Test
    fun offBudgetStandardAndSplitPersistenceAlwaysClearsCategories() = withDatabase { database ->
        var entityId = 0
        val accountId = ActualEntityWriter(
            database, idFactory = { "off-budget-${++entityId}" },
        ).createAccount("Off Budget", offBudget = true, startingBalanceCents = 0)
        var transactionId = 0
        val ids = { "off-transaction-${++transactionId}" }
        val service = ActualTransactionFormService(
            database, ActualTransactionWriter(database, idFactory = ids), idFactory = ids,
        )

        val standardId = service.save(ActualTransactionForm(
            accountId = accountId, type = ActualTransactionType.EXPENSE,
            amount = "5", payeeName = "Coffee", categoryId = "grocery", date = 20260908,
        ))
        assertNull(database.fetchTransaction(requireNotNull(standardId))?.categoryId)

        service.save(ActualTransactionForm(
            accountId = accountId, type = ActualTransactionType.EXPENSE,
            amount = "10", payeeName = "Store", categoryId = "grocery", date = 20260908,
            splits = listOf(
                ActualSplitLineForm(categoryId = "grocery", amount = "6"),
                ActualSplitLineForm(categoryId = "rent", amount = "4"),
            ),
        ))
        val parent = database.fetchTransactions(accountId).single { it.isParent }
        assertNull(parent.categoryId)
        assertTrue(database.fetchChildTransactions(parent.id).all { it.categoryId == null })

        val existingParent = requireNotNull(database.fetchTransaction("split-parent"))
        val existingChildren = database.fetchChildTransactions(existingParent.id)
        service.save(ActualTransactionForm(
            accountId = accountId, type = ActualTransactionType.EXPENSE,
            amount = "10", payeeName = "Store", date = 20260909,
            splits = listOf(
                ActualSplitLineForm(existingChildren[0].id, "grocery", "6"),
                ActualSplitLineForm(existingChildren[1].id, "rent", "4"),
            ),
        ), existingParent)
        val movedChildren = database.fetchChildTransactions(existingParent.id)
        assertTrue(movedChildren.all { it.accountId == accountId && it.categoryId == null })
    }

    @Test
    fun entityMenuMutationsUpdateRowsAndCrdtLog() = withDatabase { database ->
        val writer = ActualEntityWriter(database, nodeId = "bbbbbbbbbbbbbbbb")
        writer.renameAccount("checking", "Daily")
        writer.setAccountClosed("checking", true)
        writer.setAccountType("checking", "savings")
        writer.renameCategory("grocery", "Food")
        writer.setCategoryHidden("grocery", true)
        writer.renameCategoryGroup("essential", "Needs")
        writer.setCategoryGroupHidden("essential", true)
        writer.renamePayee("store", "Market")

        assertEquals("Daily", database.fetchAccounts().first { it.id == "checking" }.name)
        assertTrue(database.fetchAccounts().first { it.id == "checking" }.closed)
        assertEquals(com.azimulkabir.actua.data.budget.model.ActualAccountType.SAVINGS,
            database.fetchAccounts().first { it.id == "checking" }.type)
        val group = database.fetchCategoryGroups().single()
        assertEquals("Needs", group.name)
        assertTrue(group.hidden)
        assertEquals("Food", group.categories.first { it.id == "grocery" }.name)
        assertTrue(group.categories.first { it.id == "grocery" }.hidden)
        assertEquals("Market", database.fetchPayees().first { it.id == "store" }.name)
        val messages = database.getMessagesSince(com.azimulkabir.actua.data.sync.HlcTimestamp.ZERO.toString())
        assertTrue(messages.any { it.dataset == "accounts" && it.row == "checking" && it.column == "closed" })
        assertTrue(messages.any { it.dataset == "accounts" && it.row == "checking" && it.column == "type" })
        assertTrue(messages.any { it.dataset == "categories" && it.row == "grocery" && it.column == "hidden" })
    }

    @Test
    fun deletingCategoryUsesTombstoneMutation() = withDatabase { database ->
        val writer = ActualEntityWriter(database, nodeId = "dddddddddddddddd")

        writer.deleteCategory("grocery")

        assertTrue(database.fetchCategoryGroups().flatMap { it.categories }.none { it.id == "grocery" })
        assertTrue(database.getMessagesSince(com.azimulkabir.actua.data.sync.HlcTimestamp.ZERO.toString()).any {
            it.dataset == "categories" && it.row == "grocery" && it.column == "tombstone"
        })
    }

    @Test
    fun transactionDateBoundsAreInclusiveAndMatchFilteringFullHistory() = withDatabase { database ->
        val all = database.fetchTransactions(accountId = "checking", limit = Int.MAX_VALUE)
        fun bounded(start: Int, end: Int) =
            database.fetchTransactions(accountId = "checking", limit = Int.MAX_VALUE, startDate = start, endDate = end)

        assertEquals(listOf("transfer-out"), bounded(20260902, 20260902).map { it.id })
        assertEquals(all.filter { it.date in 20260901..20260903 }.map { it.id }, bounded(20260901, 20260903).map { it.id })
        assertEquals(
            all.first { it.id == "split-parent" }.splitPortions.map { it.id },
            bounded(20260903, 20260903).first { it.id == "split-parent" }.splitPortions.map { it.id },
        )
        assertTrue(bounded(20260904, 20261231).isEmpty())
    }

    @Test
    fun creditCardStatementDuesUseLiveRowsAndKeepRequestOrder() = withDatabase { database ->
        fun request(statement: Int, liveBalance: Long) = ActualBudgetDatabase.StatementDueRequest(
            "checking", DayDate.fromYyyymmdd(statement)!!, DayDate(2026, 10, 1), liveBalance,
        )

        // Live checking rows: -1000 on 1 Sep, -1000 on 2 Sep, split children -600/-400 on 3 Sep.
        // The split parent, the orphan child and the undated row never count.
        val dues = database.fetchCreditCardStatementDues(listOf(
            request(20260831, -3_000),
            request(20260902, -3_000),
            request(20260903, -1_500),
        )).getValue("checking")

        assertEquals(listOf(0L, 2_000L, 3_000L), dues.map { it.statementBalance })
        assertEquals(listOf(0L, 0L, 0L), dues.map { it.paymentsSince })
        assertEquals(listOf(0L, 2_000L, 1_500L), dues.map { it.remainingDue })
        assertTrue(database.fetchCreditCardStatementDues(emptyList()).isEmpty())
    }

    @Test
    fun creditCardConfigUsesIosPreferenceContractAndSyncLog() = withDatabase { database ->
        val writer = ActualEntityWriter(database, nodeId = "cccccccccccccccc")
        writer.setPreference(
            ActualBudgetDatabase.CREDIT_CARD_PREFERENCE_PREFIX + "checking",
            "{\"statementDay\":18,\"dueOffsetDays\":25,\"limit\":500000}",
        )
        val config = database.fetchCreditCardConfigs().getValue("checking")
        assertEquals(18, config.statementDay)
        assertEquals(25, config.dueOffsetDays)
        assertEquals(500_000L, config.limitCents)
        assertTrue(database.getMessagesSince(com.azimulkabir.actua.data.sync.HlcTimestamp.ZERO.toString()).any {
            it.dataset == "preferences" && it.row == "actuali:credit_card:checking" && it.column == "value"
        })
        writer.setPreference(ActualBudgetDatabase.CREDIT_CARD_PREFERENCE_PREFIX + "checking", null)
        assertTrue(database.fetchCreditCardConfigs().isEmpty())
    }

    @Test
    fun loanConfigUsesIosPreferenceContractAndSyncLog() = withDatabase { database ->
        val writer = ActualEntityWriter(database, nodeId = "cccccccccccccccc")
        val prefix = ActualBudgetDatabase.LOAN_PREFERENCE_PREFIX
        writer.setPreference(prefix + "mortgage", ActualBudgetDatabase.encodeLoanConfig(
            com.azimulkabir.actua.model.LoanConfig(
                25_000_000, 5.25, 150_000, 30_000, "cat-1", "2026-10", 360, 15, 20240201,
                com.azimulkabir.actua.model.LoanPaymentFrequency.BIWEEKLY,
            ),
        ))
        writer.setPreference(
            prefix + "ios",
            "{\"originalBalance\":120000,\"annualRatePercent\":4,\"minimumPayment\":5000}",
        )
        val configs = database.fetchLoanConfigs()
        val mortgage = configs.getValue("mortgage")
        assertEquals(25_000_000L, mortgage.originalBalanceCents)
        assertEquals(5.25, mortgage.annualRatePercent, 0.0)
        assertEquals(30_000L, mortgage.escrowOrFeesCents)
        assertEquals("cat-1", mortgage.categoryId)
        assertEquals("2026-10", mortgage.targetSnoozedMonth)
        assertEquals(360, mortgage.termMonths)
        assertEquals(15, mortgage.paymentDay)
        assertEquals(20240201, mortgage.startDate)
        assertEquals(com.azimulkabir.actua.model.LoanPaymentFrequency.BIWEEKLY, mortgage.paymentFrequency)
        assertEquals(com.azimulkabir.actua.model.LoanPaymentFrequency.MONTHLY, configs.getValue("ios").paymentFrequency)
        assertEquals(null, configs.getValue("ios").escrowOrFeesCents)
        assertEquals(null, configs.getValue("ios").termMonths)
        assertTrue(database.getMessagesSince(com.azimulkabir.actua.data.sync.HlcTimestamp.ZERO.toString()).any {
            it.dataset == "preferences" && it.row == "actuali:loan:mortgage" && it.column == "value"
        })
        writer.setPreference(prefix + "mortgage", null)
        writer.setPreference(prefix + "ios", null)
        assertTrue(database.fetchLoanConfigs().isEmpty())
    }

    @Test
    fun loanConfigsSkipInvalidSyncedValues() = withDatabase { database ->
        val writer = ActualEntityWriter(database, nodeId = "cccccccccccccccc")
        val prefix = ActualBudgetDatabase.LOAN_PREFERENCE_PREFIX
        writer.setPreference(prefix + "valid", "{\"originalBalance\":1000,\"annualRatePercent\":0,\"minimumPayment\":100}")
        writer.setPreference(prefix + "zeroBalance", "{\"originalBalance\":0,\"annualRatePercent\":3,\"minimumPayment\":100}")
        writer.setPreference(prefix + "negativeRate", "{\"originalBalance\":1000,\"annualRatePercent\":-1,\"minimumPayment\":100}")
        writer.setPreference(prefix + "missingPayment", "{\"originalBalance\":1000,\"annualRatePercent\":3}")
        writer.setPreference(prefix + "badTerm", "{\"originalBalance\":1000,\"annualRatePercent\":3,\"minimumPayment\":100,\"termMonths\":0}")
        writer.setPreference(prefix + "badDay", "{\"originalBalance\":1000,\"annualRatePercent\":3,\"minimumPayment\":100,\"paymentDay\":40}")
        writer.setPreference(prefix + "garbage", "not json")
        assertEquals(setOf("valid"), database.fetchLoanConfigs().keys)
    }

    @Test
    fun loanPaymentPostsChargesAndCategorizedTransferAtomically() = withDatabase { database ->
        var number = 0
        val entities = ActualEntityWriter(database, nodeId = "eeeeeeeeeeeeeeee", idFactory = { "entity-${++number}" })
        val groupId = entities.createCategoryGroup("Bills")
        val categoryId = entities.createCategory("Mortgage", groupId)
        val checking = entities.createAccount("Paying account", offBudget = false, startingBalanceCents = 200_000)
        val loan = entities.createAccount("Mortgage", offBudget = true, startingBalanceCents = -1_000_000)
        val writer = ActualTransactionWriter(database, nodeId = "dddddddddddddddd")

        fun row(account: String, amount: Long, payee: String?, category: String?) = com.azimulkabir.actua.data.budget.model.ActualTransaction(
            UUID.randomUUID().toString(), account, 20261022, amount, payee, null, category, null, null, true,
            false, null, false, null, false, null, null, null, null,
        )
        val interestPayee = writer.resolveOrCreatePayee("Interest").id
        val escrowPayee = writer.resolveOrCreatePayee("Escrow").id
        val transferPayee = database.transferPayeeId(loan)!!

        writer.createLoanPayment(
            listOf(row(loan, -4_000, interestPayee, null), row(loan, -1_000, escrowPayee, null)),
            row(checking, -50_000, transferPayee, categoryId),
        )

        val accounts = database.fetchAccounts().associateBy { it.id }
        // The loan nets to the principal (payment - interest - escrow); checking drops by the payment.
        assertEquals(-1_000_000L + 50_000 - 4_000 - 1_000, accounts.getValue(loan).balanceCents)
        assertEquals(150_000L, accounts.getValue(checking).balanceCents)
        val checkingLeg = database.fetchTransactions(checking).single { it.amountCents == -50_000L }
        val loanLeg = database.fetchTransactions(loan).single { it.amountCents == 50_000L }
        assertEquals(categoryId, checkingLeg.categoryId)
        assertEquals(null, loanLeg.categoryId)
        assertEquals(loanLeg.id, checkingLeg.transferId)
        assertEquals(checkingLeg.id, loanLeg.transferId)
        assertEquals(setOf("Interest", "Escrow"), database.fetchTransactions(loan)
            .filter { it.amountCents < 0 && !it.startingBalance }.map { it.payeeName }.toSet())
        val messages = database.getMessagesSince(com.azimulkabir.actua.data.sync.HlcTimestamp.ZERO.toString())
        assertTrue(messages.any { it.dataset == "transactions" && it.row == checkingLeg.id && it.column == "category" })
    }

    @Test
    fun loanPaymentRejectsBadRowsWithoutPartialWrites() = withDatabase { database ->
        var number = 0
        val entities = ActualEntityWriter(database, nodeId = "eeeeeeeeeeeeeeee", idFactory = { "entity-${++number}" })
        val checking = entities.createAccount("Paying account", offBudget = false, startingBalanceCents = 200_000)
        val loan = entities.createAccount("Mortgage", offBudget = true, startingBalanceCents = -1_000_000)
        val writer = ActualTransactionWriter(database, nodeId = "dddddddddddddddd")
        fun row(account: String, amount: Long, payee: String?) = com.azimulkabir.actua.data.budget.model.ActualTransaction(
            UUID.randomUUID().toString(), account, 20261022, amount, payee, null, null, null, null, true,
            false, null, false, null, false, null, null, null, null,
        )
        val before = database.fetchAccounts().associate { it.id to it.balanceCents }
        // A charge on the wrong account, and a payment whose payee is not a transfer payee, both throw.
        assertThrows(IllegalArgumentException::class.java) {
            writer.createLoanPayment(listOf(row(checking, -4_000, null)), row(checking, -50_000, database.transferPayeeId(loan)))
        }
        assertThrows(IllegalStateException::class.java) {
            writer.createLoanPayment(emptyList(), row(checking, -50_000, null))
        }
        assertEquals(before, database.fetchAccounts().associate { it.id to it.balanceCents })
    }

    @Test
    fun totalPaidIntoCountsOnlyLiveInflowsAndSkipsSplitParents() = withDatabase { database ->
        var number = 0
        val entities = ActualEntityWriter(database, nodeId = "eeeeeeeeeeeeeeee", idFactory = { "entity-${++number}" })
        val loan = entities.createAccount("Auto loan", offBudget = true, startingBalanceCents = -1_000_000)
        assertEquals(0L, database.fetchTotalPaidInto(loan))
        val writer = ActualTransactionWriter(database, nodeId = "dddddddddddddddd")
        fun row(amount: Long, parent: Boolean = false) = com.azimulkabir.actua.data.budget.model.ActualTransaction(
            UUID.randomUUID().toString(), loan, 20261022, amount, null, null, null, null, null, true,
            false, null, parent, null, false, null, null, null, null,
        )
        writer.createTransaction(row(50_000), applyRules = false)
        writer.createTransaction(row(30_000), applyRules = false)
        writer.createTransaction(row(-7_000), applyRules = false)
        assertEquals(80_000L, database.fetchTotalPaidInto(loan))
        assertEquals(0L, database.fetchTotalPaidInto("missing"))
    }

    @Test
    fun forecastStatementDuesIgnorePendingCreditsButKeepDebits() = withDatabase { database ->
        val writer = ActualTransactionWriter(database, nodeId = "dddddddddddddddd")
        fun row(amount: Long, date: Int, pending: Boolean) = com.azimulkabir.actua.data.budget.model.ActualTransaction(
            UUID.randomUUID().toString(), "checking", date, amount, null, null, null, null, null, !pending,
            false, null, false, null, false, null, null, null, null, pending = pending,
        )
        // Existing live balance of -3,000 on 3 Sep; pending credit dated after closing.
        writer.createTransaction(row(2_000, 20260905, pending = true), applyRules = false)
        writer.createTransaction(row(500, 20260906, pending = false), applyRules = false)
        writer.createTransaction(row(-1_500, 20260903, pending = true), applyRules = false)
        val legacy = ActualBudgetDatabase.StatementDueRequest("checking", DayDate(2026, 9, 3), DayDate(2026, 10, 1), -2_000)
        val conservative = legacy.copy(liveBalanceCents = -4_000)
        val normal = database.fetchCreditCardStatementDues(listOf(legacy)).getValue("checking").single()
        val forecast = database.fetchCreditCardStatementDues(listOf(conservative), ignorePendingCredits = true).getValue("checking").single()
        assertEquals(4_500L, normal.statementBalance)
        assertEquals(2_500L, normal.paymentsSince)
        assertEquals(2_000L, normal.remainingDue)
        assertEquals(4_500L, forecast.statementBalance)
        assertEquals(500L, forecast.paymentsSince)
        assertEquals(4_000L, forecast.remainingDue)
    }

    @Test
    fun creditCardConfigsSkipOutOfRangeSyncedValues() = withDatabase { database ->
        val writer = ActualEntityWriter(database, nodeId = "cccccccccccccccc")
        val prefix = ActualBudgetDatabase.CREDIT_CARD_PREFERENCE_PREFIX
        writer.setPreference(prefix + "valid", "{\"statementDay\":15,\"dueOffsetDays\":25}")
        writer.setPreference(prefix + "fixedDay", "{\"statementDay\":15,\"dueOffsetDays\":90,\"dueDay\":1}")
        writer.setPreference(prefix + "zeroDay", "{\"statementDay\":0,\"dueOffsetDays\":25}")
        writer.setPreference(prefix + "lateDay", "{\"statementDay\":32}")
        writer.setPreference(prefix + "longOffset", "{\"statementDay\":15,\"dueOffsetDays\":90}")
        writer.setPreference(prefix + "zeroOffset", "{\"statementDay\":15,\"dueOffsetDays\":0}")

        val configs = database.fetchCreditCardConfigs()

        assertEquals(setOf("valid", "fixedDay"), configs.keys)
        configs.values.forEach { CreditCardCycle(it.statementDay, it.paymentDue).upcomingDueDate() }
    }

    @Test
    fun createsActualAccountGraphAndCategoryMappingsThroughCrdt() = withDatabase { database ->
        var number = 0
        val writer = ActualEntityWriter(database, nodeId = "eeeeeeeeeeeeeeee",
            idFactory = { "entity-${++number}" }, nowMillis = { 1_789_000_000_000L })
        val groupId = writer.createCategoryGroup("New Group")
        val categoryId = writer.createCategory("First Category", groupId)
        val accountId = writer.createAccount("Wallet", offBudget = false, startingBalanceCents = 12_345)

        assertEquals("New Group", database.fetchCategoryGroups().first { it.id == groupId }.name)
        assertEquals("First Category", database.fetchCategoryGroups().flatMap { it.categories }
            .first { it.id == categoryId }.name)
        assertEquals(12_345L, database.fetchAccounts().first { it.id == accountId }.balanceCents)
        val opening = database.fetchTransactions(accountId).single()
        assertTrue(opening.startingBalance)
        assertEquals("Starting Balance", opening.payeeName)
        val messages = database.getMessagesSince(com.azimulkabir.actua.data.sync.HlcTimestamp.ZERO.toString())
        assertTrue(messages.any { it.dataset == "category_mapping" && it.row == categoryId })
        assertTrue(messages.any { it.dataset == "payees" && it.column == "transfer_acct" && it.value == "S:$accountId" })
        assertTrue(messages.any { it.dataset == "transactions" && it.column == "starting_balance_flag" && it.value == "N:1" })
    }

    @Test
    fun envelopeBudgetWalkCarriesBalancesAndReusesBudgetCellIds() = withDatabase { database ->
        val august = database.fetchBudgetMonth("2026-08").categories.single { it.categoryId == "budgetcat" }
        assertEquals(-200L, august.availableCents)
        val september = database.fetchBudgetMonth("2026-09").categories.single { it.categoryId == "budgetcat" }
        assertEquals(-200L, september.carryoverCents)
        assertEquals(1_300L, september.availableCents)

        ActualBudgetWriter(database, "cccccccccccccccc").setAmount("2026-09", "budgetcat", 2_500)
        val updated = database.fetchBudgetMonth("2026-09").categories.single { it.categoryId == "budgetcat" }
        assertEquals(2_500L, updated.budgetedCents)
        assertEquals(1_800L, updated.availableCents)
        assertTrue(database.getMessagesSince(com.azimulkabir.actua.data.sync.HlcTimestamp.ZERO.toString()).any {
            it.dataset == "zero_budgets" && it.row == "custom-september-row" && it.column == "amount" && it.value == "N:2500"
        })
    }

    @Test
    fun budgetTransferWritesBothCellsAtomicallyLikeIos() = withDatabase { database ->
        var scheduledPushes = 0
        ActualBudgetWriter(database, "abababababababab", onWrite = { scheduledPushes++ })
            .transfer("2026-09", "budgetcat", "grocery", 300)
        val rows = database.fetchBudgetMonth("2026-09").categories.associateBy { it.categoryId }
        assertEquals(1_700L, rows.getValue("budgetcat").budgetedCents)
        assertEquals(300L, rows.getValue("grocery").budgetedCents)
        val messages = database.getMessagesSince(com.azimulkabir.actua.data.sync.HlcTimestamp.ZERO.toString())
        assertTrue(messages.any { it.dataset == "zero_budgets" && it.row == "202609-grocery" && it.column == "category" })
        assertTrue(messages.any { it.dataset == "zero_budgets" && it.row == "custom-september-row" && it.value == "N:1700" })
        assertEquals(1, scheduledPushes)
    }

    @Test
    fun templateBatchWritesOnceAndRejectsAStalePreview() = withDatabase { database ->
        var scheduledPushes = 0
        val writer = ActualBudgetWriter(database, "bcbcbcbcbcbcbcbc", onWrite = { scheduledPushes++ })
        writer.setAmounts(
            "2026-09",
            mapOf("budgetcat" to 2_500L, "grocery" to 400L),
            mapOf("budgetcat" to 2_000L, "grocery" to 0L),
        )

        val applied = database.fetchBudgetMonth("2026-09").categories.associateBy { it.categoryId }
        assertEquals(2_500L, applied.getValue("budgetcat").budgetedCents)
        assertEquals(400L, applied.getValue("grocery").budgetedCents)
        assertEquals(1, scheduledPushes)

        val failure = runCatching {
            writer.setAmounts(
                "2026-09",
                mapOf("budgetcat" to 3_000L, "grocery" to 500L),
                mapOf("budgetcat" to 2_000L, "grocery" to 400L),
            )
        }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)
        val unchanged = database.fetchBudgetMonth("2026-09").categories.associateBy { it.categoryId }
        assertEquals(2_500L, unchanged.getValue("budgetcat").budgetedCents)
        assertEquals(400L, unchanged.getValue("grocery").budgetedCents)
        assertEquals(1, scheduledPushes)
    }

    @Test
    fun templateBudgetAndGoalAreWrittenInOneMutationBatch() = withDatabase { database ->
        var scheduledPushes = 0
        val writer = ActualBudgetWriter(database, "acacacacacacacac", onWrite = { scheduledPushes++ })
        writer.applyTemplate(
            "2026-09",
            mapOf("budgetcat" to 2_500L),
            mapOf("budgetcat" to 2_000L),
            mapOf("budgetcat" to 10_000L),
            mapOf("budgetcat" to null),
        )

        val category = database.fetchBudgetMonth("2026-09").categories.single { it.categoryId == "budgetcat" }
        assertEquals(2_500L, category.budgetedCents)
        assertEquals(10_000L, category.goalCents)
        assertTrue(category.longGoal)
        assertEquals(1, scheduledPushes)
        val messages = database.getMessagesSince(com.azimulkabir.actua.data.sync.HlcTimestamp.ZERO.toString())
            .filter { it.dataset == "zero_budgets" && it.row == "custom-september-row" }
        assertTrue(messages.any { it.column == "amount" })
        assertTrue(messages.any { it.column == "goal" })
        assertTrue(messages.any { it.column == "long_goal" })
    }

    @Test
    fun multiAutomationDefinitionAndSourceAreSavedInOneMutationBatch() = withDatabase { database ->
        var scheduledPushes = 0
        val goalDef = "[{\"type\":\"periodic\",\"directive\":\"template\",\"priority\":1,\"amount\":100,\"period\":{\"period\":\"month\",\"amount\":1}}]"
        ActualEntityWriter(database, "dededededededede", onWrite = { scheduledPushes++ })
            .setCategoryTarget("budgetcat", goalDef)

        val category = database.fetchBudgetMonth("2026-09").categories.single { it.categoryId == "budgetcat" }
        assertEquals(goalDef, category.goalDef)
        assertEquals("ui", category.templateSource)
        assertEquals(1, scheduledPushes)
        val messages = database.getMessagesSince(com.azimulkabir.actua.data.sync.HlcTimestamp.ZERO.toString())
            .filter { it.dataset == "categories" && it.row == "budgetcat" }
        assertTrue(messages.any { it.column == "goal_def" })
        assertTrue(messages.any { it.column == "template_settings" })
    }

    @Test
    fun incomingTransactionRunsStoredRulesAndCreatesNamedPayee() = withDatabase { database ->
        val writer = ActualTransactionWriter(database, nodeId = "dddddddddddddddd", idFactory = { "rule-payee" })
        val incoming = transaction("ruled", "checking", -450, 20260904, null, null)
            .copy(importedPayee = "THE COFFEE PLACE")
        val result = writer.createTransaction(incoming)
        assertEquals("grocery", result?.categoryId)
        assertEquals("Coffee Shop", database.fetchTransaction("ruled")?.payeeName)
        assertTrue(database.getMessagesSince(com.azimulkabir.actua.data.sync.HlcTimestamp.ZERO.toString()).any {
            it.dataset == "payees" && it.row == "rule-payee" && it.column == "name"
        })
    }

    @Test
    fun explicitCategoryChoiceSurvivesAMatchingRuleButAnInferredOneDoesNot() = withDatabase { database ->
        val writer = ActualTransactionWriter(database, nodeId = "eeeeeeeeeeeeeeee")
        val explicit = transaction("explicit-pick", "checking", -450, 20260904, null, "rent")
            .copy(importedPayee = "THE COFFEE PLACE")
        val explicitResult = writer.createTransaction(explicit, preserveCategory = true)
        assertEquals("rent", explicitResult?.categoryId)
        assertEquals("rent", database.fetchTransaction("explicit-pick")?.categoryId)

        val inferred = transaction("inferred-pick", "checking", -450, 20260904, null, "rent")
            .copy(importedPayee = "THE COFFEE PLACE")
        val inferredResult = writer.createTransaction(inferred, preserveCategory = false)
        assertEquals("grocery", inferredResult?.categoryId)
    }

    @Test
    fun readsEffectivePostableScheduleAndDeduplicatesLinkedTransactions() = withDatabase { database ->
        val schedule = database.fetchSchedules().single()
        assertEquals("rent-schedule", schedule.id)
        assertEquals(20260905, schedule.nextDate.yyyymmdd)
        assertEquals("checking", schedule.accountId)
        assertEquals("store", schedule.payeeId)
        assertEquals("rent", schedule.categoryId)
        assertEquals(-1_500L, schedule.amount?.postAmount)
        assertTrue(schedule.dateCondition is com.azimulkabir.actua.data.schedules.ScheduleDateCondition.Recurring)
        assertTrue(!database.hasScheduleTransaction(schedule.id, 20260905))
        ActualTransactionWriter(database, "eeeeeeeeeeeeeeee").createTransaction(
            transaction("scheduled-payment", "checking", -1_500, 20260905, "store", "rent")
                .copy(scheduleId = schedule.id), applyRules = false)
        assertTrue(database.hasScheduleTransaction(schedule.id, 20260905))
    }

    @Test
    fun schedulePosterPostsDueOccurrenceGatesTheDayAndMovesOnTheNextDay() = withDatabase { database ->
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val poster = com.azimulkabir.actua.data.schedules.SchedulePoster(
            context, database,
            ActualTransactionWriter(database, "ffffffffffffffff", idFactory = { "posted-schedule" }),
            com.azimulkabir.actua.data.schedules.ActualScheduleWriter(database, "abababababababab"),
            idFactory = { "posted-schedule" },
        )
        val budgetId = "poster-${UUID.randomUUID()}"
        assertEquals(1, poster.runIfNeeded(budgetId, com.azimulkabir.actua.data.schedules.DayDate(2026,9,5)))
        val posted = requireNotNull(database.fetchTransaction("posted-schedule"))
        assertEquals("rent-schedule", posted.scheduleId)
        assertEquals(-1_500L, posted.amountCents)
        assertEquals("rent", posted.categoryId)
        // #935: like upstream, an occurrence due today is posted but the next date stays today.
        assertEquals(20260905, database.fetchSchedules().single().nextDate.yyyymmdd)
        assertEquals(0, poster.runIfNeeded(budgetId, com.azimulkabir.actua.data.schedules.DayDate(2026,9,5)))
        // The next day's run sees it paid and moves on without posting again.
        assertEquals(0, poster.runIfNeeded(budgetId, com.azimulkabir.actua.data.schedules.DayDate(2026,9,6)))
        assertEquals(20261005, database.fetchSchedules().single().nextDate.yyyymmdd)
    }

    /** #1411: a schedule created or edited after today's run can post the same day once the gate is cleared. */
    @Test
    fun clearingTheDailyGateLetsTheNextRunPostADueOccurrenceAgain() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = createDatabaseFile()
        try {
            ActualBudgetDatabase.open(file).use { database ->
                var counter = 0
                val nextId = { "gate-posted-${counter++}" }
                val poster = com.azimulkabir.actua.data.schedules.SchedulePoster(
                    context, database,
                    ActualTransactionWriter(database, "bcbcbcbcbcbcbcbc", idFactory = nextId),
                    com.azimulkabir.actua.data.schedules.ActualScheduleWriter(database, "cdcdcdcdcdcdcdcd"),
                    idFactory = nextId,
                )
                val budgetId = "poster-gate-${UUID.randomUUID()}"
                val today = com.azimulkabir.actua.data.schedules.DayDate(2026, 9, 5)
                assertEquals(1, poster.runIfNeeded(budgetId, today))
                // The occurrence is gone again, as if the schedule was edited after today's run.
                SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use {
                    it.execSQL("UPDATE transactions SET tombstone = 1 WHERE schedule = 'rent-schedule'")
                }
                assertEquals(0, poster.runIfNeeded(budgetId, today))

                com.azimulkabir.actua.data.schedules.SchedulePoster.allowToRunAgainToday(context, budgetId)
                assertEquals(1, poster.runIfNeeded(budgetId, today))
                // Already posted: clearing the gate again posts nothing and creates no duplicate.
                com.azimulkabir.actua.data.schedules.SchedulePoster.allowToRunAgainToday(context, budgetId)
                assertEquals(0, poster.runIfNeeded(budgetId, today))
            }
        } finally {
            file.delete()
        }
    }

    /** #935: a paid recurring schedule that doesn't auto-post moves to its next occurrence. */
    @Test
    fun schedulePosterMovesAPaidManualScheduleToItsNextDate() = withScheduleVariant(
        "UPDATE schedules SET posts_transaction = 0 WHERE id = 'rent-schedule'",
    ) { database ->
        ActualTransactionWriter(database, "aeaeaeaeaeaeaeae").createTransaction(
            transaction("manual-payment", "checking", -1_500, 20260904, "store", "rent")
                .copy(scheduleId = "rent-schedule"), applyRules = false)
        runPoster(database, com.azimulkabir.actua.data.schedules.DayDate(2026, 9, 10))

        val summary = database.fetchScheduleSummaries().single()
        assertEquals(20261005, summary.nextDate?.yyyymmdd)
        assertEquals(false, summary.completed)
    }

    /** #935: an unpaid manual schedule is left alone. */
    @Test
    fun schedulePosterLeavesAnUnpaidManualScheduleAlone() = withScheduleVariant(
        "UPDATE schedules SET posts_transaction = 0 WHERE id = 'rent-schedule'",
    ) { database ->
        runPoster(database, com.azimulkabir.actua.data.schedules.DayDate(2026, 9, 10))

        assertEquals(20260905, database.fetchScheduleSummaries().single().nextDate?.yyyymmdd)
        assertNull(database.fetchTransaction("unused"))
    }

    /** #935: a paid one-off schedule whose date has passed is completed. */
    @Test
    fun schedulePosterCompletesAPaidPastOneOffSchedule() = withScheduleVariant(
        "UPDATE schedules SET posts_transaction = 0 WHERE id = 'rent-schedule'",
        """UPDATE rules SET conditions = REPLACE(conditions,
            '{"op":"isapprox","field":"date","value":{"frequency":"monthly","start":"2026-09-05"}}',
            '{"op":"is","field":"date","value":"2026-09-05"}') WHERE id = 'rent-rule'""",
    ) { database ->
        ActualTransactionWriter(database, "eaeaeaeaeaeaeaea").createTransaction(
            transaction("one-off-payment", "checking", -1_500, 20260905, "store", "rent")
                .copy(scheduleId = "rent-schedule"), applyRules = false)
        runPoster(database, com.azimulkabir.actua.data.schedules.DayDate(2026, 9, 10))

        assertTrue(database.fetchScheduleSummaries().single().completed)
    }

    /** #1798 (upstream #9466): a paid recurring schedule with no account still moves to its next occurrence. */
    @Test
    fun schedulePosterMovesAPaidScheduleWithoutAnAccountToItsNextDate() = withScheduleVariant(
        """UPDATE rules SET conditions = REPLACE(conditions, '{"op":"is","field":"acct","value":"checking"},', '')
            WHERE id = 'rent-rule'""",
    ) { database ->
        assertNull(database.fetchScheduleSummaries().single().accountId)
        ActualTransactionWriter(database, "afafafafafafafa1").createTransaction(
            transaction("linked-payment", "checking", -1_500, 20260905, "store", "rent")
                .copy(scheduleId = "rent-schedule"), applyRules = false)
        runPoster(database, com.azimulkabir.actua.data.schedules.DayDate(2026, 9, 10))

        assertEquals(20261005, database.fetchScheduleSummaries().single().nextDate?.yyyymmdd)
    }

    /** #1798 (upstream #9386): a post that fails part way retries without duplicating what was already posted. */
    @Test
    fun schedulePosterRetryAfterAFailedPostDoesNotDuplicateTransactions() = withDatabase { database ->
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        var calls = 0
        var failOn = 2
        val nextId = { calls++; if (calls == failOn) error("write failed"); "catch-up-$calls" }
        val poster = com.azimulkabir.actua.data.schedules.SchedulePoster(
            context, database,
            ActualTransactionWriter(database, "bfbfbfbfbfbfbfbf", idFactory = { "unused-writer-id" }),
            com.azimulkabir.actua.data.schedules.ActualScheduleWriter(database, "cfcfcfcfcfcfcfcf"),
            idFactory = nextId,
        )
        val budgetId = "poster-retry-${UUID.randomUUID()}"
        val today = com.azimulkabir.actua.data.schedules.DayDate(2026, 10, 10)

        // September 5 posts, then October 5 fails.
        poster.runIfNeeded(budgetId, today)
        assertEquals(20260905, requireNotNull(database.fetchTransaction("catch-up-1")).date)
        assertNull(database.fetchTransaction("catch-up-2"))
        assertEquals(20261005, database.fetchSchedules().single().nextDate.yyyymmdd)

        // The failed run did not close the day, so the next sync retries and posts only what is missing.
        failOn = -1
        assertEquals(1, poster.runIfNeeded(budgetId, today))
        assertEquals(20261005, requireNotNull(database.fetchTransaction("catch-up-3")).date)
        assertTrue(database.hasScheduleTransaction("rent-schedule", 20260905))
        assertTrue(database.hasScheduleTransaction("rent-schedule", 20261005))
        assertEquals(20261105, database.fetchSchedules().single().nextDate.yyyymmdd)
        assertEquals(0, poster.runIfNeeded(budgetId, today))
    }

    /** #937: the budget-wide upcoming window comes from Actual's synced preference. */
    @Test
    fun readsTheUpcomingScheduledTransactionLengthPreference() {
        withDatabase { database -> assertNull(database.upcomingScheduledTransactionLength()) }
        withScheduleVariant(
            "INSERT INTO preferences (id, value) VALUES ('upcomingScheduledTransactionLength', '2-week')",
        ) { database ->
            assertEquals("2-week", database.upcomingScheduledTransactionLength())
        }
    }

    private fun runPoster(database: ActualBudgetDatabase, today: com.azimulkabir.actua.data.schedules.DayDate) {
        val poster = com.azimulkabir.actua.data.schedules.SchedulePoster(
            InstrumentationRegistry.getInstrumentation().targetContext, database,
            ActualTransactionWriter(database, "fafafafafafafafa", idFactory = { "unused" }),
            com.azimulkabir.actua.data.schedules.ActualScheduleWriter(database, "afafafafafafafaf"),
            idFactory = { "unused" },
        )
        poster.runIfNeeded("poster-${UUID.randomUUID()}", today)
    }

    private fun withScheduleVariant(vararg statements: String, block: (ActualBudgetDatabase) -> Unit) {
        val file = createDatabaseFile()
        try {
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                statements.forEach(db::execSQL)
            }
            ActualBudgetDatabase.open(file).use(block)
        } finally {
            file.delete()
        }
    }

    /** #995: the bank's last synced balance (Actual's `balance_current`) is read for reconciliation. */
    @Test
    fun readsTheLastSyncedBankBalance() = withScheduleVariant(
        "ALTER TABLE accounts ADD COLUMN balance_current INTEGER",
        "UPDATE accounts SET balance_current = 123456 WHERE id = 'checking'",
    ) { database ->
        val accounts = database.fetchAccounts()
        assertEquals(123_456L, accounts.first { it.id == "checking" }.balanceCurrentCents)
        assertNull(accounts.first { it.id == "savings" }.balanceCurrentCents)
    }

    @Test
    fun noBalanceCurrentColumnMeansNoLastSyncedBalance() = withDatabase { database ->
        assertTrue(database.fetchAccounts().all { it.balanceCurrentCents == null })
    }

    /** #994: locking stamps `accounts.last_reconciled` like Actual's `Date.now().toString()`, in the same batch. */
    @Test
    fun lockingStampsLastReconciledInTheSameBatch() = withScheduleVariant(
        "ALTER TABLE accounts ADD COLUMN last_reconciled TEXT",
    ) { database ->
        val writer = ActualTransactionWriter(database, nodeId = "abcdabcdabcdabcd")
        val ordinary = requireNotNull(database.fetchTransaction("ordinary"))
        writer.mutate(updates = listOf(ordinary to ordinary.copy(cleared = true)))
        assertNull(database.fetchAccounts().first { it.id == "checking" }.lastReconciled)

        assertEquals(1, writer.reconcileClearedTransactions("checking", reconciledAt = 1_760_000_000_000L))

        assertEquals("1760000000000", database.fetchAccounts().first { it.id == "checking" }.lastReconciled)
        assertTrue(requireNotNull(database.fetchTransaction("ordinary")).reconciled)
        val messages = database.getMessagesSince(com.azimulkabir.actua.data.sync.HlcTimestamp.ZERO.toString())
        val stamp = messages.single { it.dataset == "accounts" && it.row == "checking" && it.column == "last_reconciled" }
        val lock = messages.single { it.dataset == "transactions" && it.row == "ordinary" && it.column == "reconciled" }
        // One batch: the stamp's timestamp directly follows the lock's.
        assertTrue(lock.timestamp.toString() < stamp.timestamp.toString())
    }

    /** #993: like Actual's `createReconciliationTransaction`, the adjustment runs through the rules. */
    @Test
    fun reconciliationAdjustmentRunsRulesLikeActual() = withScheduleVariant(
        """INSERT INTO rules VALUES ('adjustment-rule',NULL,'and',
            '[{"op":"contains","field":"notes","value":"Reconciliation"}]',
            '[{"op":"set","field":"category","value":"grocery"}]',0)""",
    ) { database ->
        val writer = ActualTransactionWriter(database, "adadadadadadadad", idFactory = { "adjustment" })
        writer.createReconciliationAdjustment("checking", 250, 20260910)

        val row = requireNotNull(database.fetchTransaction("adjustment"))
        assertEquals("grocery", row.categoryId)
        assertEquals(250L, row.amountCents)
        assertEquals(20260910, row.date)
        assertEquals(ActualTransactionWriter.RECONCILIATION_ADJUSTMENT_NOTE, row.notes)
        assertTrue(row.cleared)
        assertTrue(!row.reconciled)
        assertNull(row.payeeId)
    }

    /** #934: like loot-core `addTransactions` → `addTransfer`, a transfer payee posts both legs. */
    @Test
    fun postingToATransferPayeeCreatesBothLegsLinkedToTheSchedule() = withDatabase { database ->
        val writer = ActualTransactionWriter(database, "acacacacacacacac", idFactory = { "partner-leg" })
        writer.createTransaction(
            transaction("schedule-leg", "checking", -2_000, 20260905, "transfer-savings", "rent")
                .copy(scheduleId = "rent-schedule"),
            applyRules = false, runTransfers = true,
        )

        val source = requireNotNull(database.fetchTransaction("schedule-leg"))
        val partner = requireNotNull(database.fetchTransaction("partner-leg"))
        assertEquals("partner-leg", source.transferId)
        assertEquals("schedule-leg", partner.transferId)
        assertEquals("savings" to 2_000L, partner.accountId to partner.amountCents)
        assertEquals("transfer-checking", partner.payeeId)
        assertEquals("rent-schedule" to "rent-schedule", source.scheduleId to partner.scheduleId)
        assertEquals(false, partner.cleared)
        // Both accounts are on budget, so neither leg keeps a category (`clearCategory`).
        assertNull(source.categoryId)
        assertNull(partner.categoryId)
    }

    /** #934: an auto-posted transfer schedule moves money into the other account too. */
    @Test
    fun schedulePosterPostsBothLegsOfATransferSchedule() {
        val file = createDatabaseFile()
        try {
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                db.execSQL(
                    """UPDATE rules SET conditions = REPLACE(conditions, '"value":"store"', '"value":"transfer-savings"') WHERE id = 'rent-rule'""",
                )
            }
            ActualBudgetDatabase.open(file).use { database -> postTransferSchedule(database) }
        } finally {
            file.delete()
        }
    }

    private fun postTransferSchedule(database: ActualBudgetDatabase) {
        val ids = ArrayDeque(listOf("posted-leg", "received-leg"))
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val poster = com.azimulkabir.actua.data.schedules.SchedulePoster(
            context, database,
            ActualTransactionWriter(database, "bdbdbdbdbdbdbdbd", idFactory = { ids.removeFirst() }),
            com.azimulkabir.actua.data.schedules.ActualScheduleWriter(database, "cbcbcbcbcbcbcbcb"),
            idFactory = { ids.removeFirst() },
        )
        assertEquals(1, poster.runIfNeeded("poster-${UUID.randomUUID()}", com.azimulkabir.actua.data.schedules.DayDate(2026, 9, 5)))

        val posted = requireNotNull(database.fetchTransaction("posted-leg"))
        val received = requireNotNull(database.fetchTransaction("received-leg"))
        assertEquals("checking" to -1_500L, posted.accountId to posted.amountCents)
        assertEquals("savings" to 1_500L, received.accountId to received.amountCents)
        assertEquals("received-leg" to "posted-leg", posted.transferId to received.transferId)
        assertEquals("rent-schedule" to "rent-schedule", posted.scheduleId to received.scheduleId)
    }

    /**
     * Regression for #286: `hasScheduleTransaction`'s dedup check must be bounded above by the
     * occurrence date, matching upstream's `isScheduleOccurrencePosted`. An unbounded "any
     * transaction on/after this date" check would let a later, unrelated linked transaction mask
     * an earlier due occurrence and silently skip posting it.
     */
    @Test
    fun schedulePosterDedupDoesNotSkipAnEarlierOccurrenceBecauseOfALaterLinkedTransaction() = withDatabase { database ->
        val schedule = database.fetchSchedules().single()
        assertEquals(20260905, schedule.nextDate.yyyymmdd)
        ActualTransactionWriter(database, "eeeeeeeeeeeeeeee").createTransaction(
            transaction("future-linked", "checking", -1_500, 20261005, "store", "rent")
                .copy(scheduleId = schedule.id), applyRules = false)
        assertTrue(!database.hasScheduleTransaction(schedule.id, 20260905))

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val poster = com.azimulkabir.actua.data.schedules.SchedulePoster(
            context, database,
            ActualTransactionWriter(database, "ffffffffffffffff", idFactory = { "posted-earlier" }),
            com.azimulkabir.actua.data.schedules.ActualScheduleWriter(database, "abababababababab"),
            idFactory = { "posted-earlier" },
        )
        assertEquals(1, poster.runIfNeeded("poster-${UUID.randomUUID()}", com.azimulkabir.actua.data.schedules.DayDate(2026, 9, 5)))
        val posted = requireNotNull(database.fetchTransaction("posted-earlier"))
        assertEquals(20260905, posted.date)
        assertEquals("rent-schedule", posted.scheduleId)
    }

    @Test
    fun scheduleListIncludesLifecycleAndComputesPaidState() = withDatabase { database ->
        val summary = database.fetchScheduleSummaries().single()
        assertEquals("Rent", summary.name)
        assertEquals("rent-rule", summary.ruleId)
        assertEquals(20260905, summary.nextDate?.yyyymmdd)
        assertEquals(com.azimulkabir.actua.data.schedules.ScheduleAmountOp.EXACT, summary.amountOp)
        assertTrue(summary.isRecurring)
        assertTrue(summary.isCustom)
        assertTrue(database.scheduleNameExists("Rent"))
        assertTrue(!database.scheduleNameExists("Rent", excludingId = summary.id))
        ActualTransactionWriter(database, "cdcdcdcdcdcdcdcd").createTransaction(
            transaction("early-payment", "checking", -1_500, 20260903, "store", "rent")
                .copy(scheduleId = summary.id), applyRules = false)
        // Automatic schedules do not use the two-day manual lookback.
        assertTrue(database.fetchPaidScheduleIds(listOf(summary)).isEmpty())
        ActualTransactionWriter(database, "dededededededede").createTransaction(
            transaction("due-payment", "checking", -1_500, 20260905, "store", "rent")
                .copy(scheduleId = summary.id), applyRules = false)
        assertEquals(setOf(summary.id), database.fetchPaidScheduleIds(listOf(summary)))
    }

    @Test
    fun scheduleWritePlanPersistsThroughCrdtAndRemainsReadable() = withDatabase { database ->
        val plan = com.azimulkabir.actua.data.schedules.ScheduleWriteBuilder.create(
            com.azimulkabir.actua.data.schedules.ScheduleFormFields(
                "Utilities", "store", "checking",
                com.azimulkabir.actua.data.schedules.ScheduledAmount.Fixed(-2_000),
                date = com.azimulkabir.actua.data.schedules.ScheduleDateCondition.Fixed(
                    com.azimulkabir.actua.data.schedules.DayDate(2026,10,1)),
                postsTransaction = false,
            ), "new-schedule", "new-rule", "new-next", 500,
            com.azimulkabir.actua.data.schedules.DayDate(2026,9,5),
        )
        com.azimulkabir.actua.data.schedules.ActualScheduleWriter(database, "efefefefefefefef").apply(plan)
        val inserted = database.fetchScheduleSummaries().single { it.id == "new-schedule" }
        assertEquals("Utilities", inserted.name)
        assertEquals(20261001, inserted.nextDate?.yyyymmdd)
        assertEquals(-2_000L, inserted.postAmount)
        assertTrue(!inserted.postsTransaction)
        assertTrue(database.getMessagesSince(com.azimulkabir.actua.data.sync.HlcTimestamp.ZERO.toString()).any {
            it.dataset == "schedules" && it.row == "new-schedule" && it.column == "rule"
        })
    }

    @Test
    fun searchFindsChildPayeesAndNotesOnceAndReturnsHydratedParent() = withDatabase { db ->
        val writer = ActualTransactionWriter(db)
        val special = writer.resolveOrCreatePayee("Unique child merchant")
        val parent = transaction("search-parent", "checking", -100, 20260904, "store", null, parentFlag = true)
        writer.createSplit(parent, listOf(
            transaction("search-a", "checking", -60, 20260904, special.id, "grocery", parent = parent.id)
                .copy(notes = "Secret child memo"),
            transaction("search-b", "checking", -40, 20260904, "store", "rent", parent = parent.id)
                .copy(notes = "Secret child memo"),
        ))
        for (query in listOf("unique CHILD merchant", "secret child memo")) {
            val result = db.fetchTransactions(query = query)
            assertEquals(listOf(parent.id), result.map { it.id })
            assertEquals(2, result.single().splitPortions.size)
        }
        assertTrue(db.fetchTransactions(accountId = "savings", query = "secret child memo").isEmpty())
        writer.deleteTransaction(db.fetchChildTransactions(parent.id).first { it.id == "search-a" })
        assertTrue(db.fetchTransactions(query = "Unique child merchant").isEmpty())
        writer.deleteTransaction(parent)
        assertTrue(db.fetchTransactions(query = "Secret child memo").isEmpty())
    }

    @Test
    fun searchMatchesAbsoluteAmountsAndDatesInTheBudgetDateFormat() = withDatabase { db ->
        val writer = ActualTransactionWriter(db)
        val exact = transaction("amt-exact", "checking", -4250, 20271105, "store", "grocery")
        val whole = transaction("amt-whole", "checking", 4299, 20271106, "store", "grocery")
        val other = transaction("amt-other", "checking", -4300, 20271107, "store", "grocery")
        db.insertTransactions(listOf(exact, whole, other), emptyList())
        val parent = transaction("amt-parent", "checking", -777, 20271108, "store", null, parentFlag = true)
        writer.createSplit(parent, listOf(
            transaction("amt-child-a", "checking", -321, 20271108, "store", "grocery", parent = parent.id),
            transaction("amt-child-b", "checking", -456, 20271108, "store", "rent", parent = parent.id),
        ))
        fun ids(query: String) = db.fetchTransactions(query = query, limit = Int.MAX_VALUE).map { it.id }

        // A decimal is exact cents on the absolute amount, so income and expense both match.
        assertEquals(listOf("amt-exact"), ids("42.50"))
        assertEquals(listOf("amt-exact"), ids("-42.50"))
        // A whole number matches the whole unit: 42.00 through 42.99.
        assertEquals(setOf("amt-exact", "amt-whole"), ids("42").toSet())
        assertEquals(listOf("amt-whole"), ids("42.99"))
        assertTrue(ids("42.51").isEmpty())
        // The parent is found by its own total or by a split line's amount, once.
        assertEquals(listOf("amt-parent"), ids("7.77"))
        assertEquals(listOf("amt-parent"), ids("3.21"))
        assertEquals(listOf("amt-parent"), ids("4.56"))

        // With no synced dateFormat, Actual's month-first default applies; the synced format wins.
        assertEquals(listOf("amt-exact"), ids("11/05/2027"))
        ActualEntityWriter(db, nodeId = "eeeeeeeeeeeeeeee").setPreference("dateFormat", "dd/MM/yyyy")
        assertEquals(listOf("amt-exact"), ids("05/11/2027"))
        assertEquals(listOf("amt-exact"), ids("5/11/27"))
        assertEquals(listOf("amt-parent"), ids("08/11/2027"))
        assertTrue(ids("11/05/2027").none { it == "amt-exact" })
        assertTrue(db.fetchTransactions(accountId = "savings", query = "05/11/2027").isEmpty())
        assertEquals(listOf("amt-exact"), db.fetchTransactions(query = "05/11", today = java.time.LocalDate.of(2027, 1, 1)).map { it.id })
    }

    @Test
    fun searchFiltersBeforePagingAndFindsOldHistory() = withDatabase { db ->
        val history = (0..600).map { index ->
            transaction("history-${index.toString().padStart(4, '0')}", "checking", -100, 20260904, "store", "grocery")
                .copy(notes = "paged match", sortOrder = index.toDouble())
        }
        val old = transaction("old-result", "checking", -100, 20200101, "store", "grocery")
            .copy(notes = "Ancient unique note")
        db.insertTransactions(history + old, emptyList())
        assertTrue(db.fetchTransactions().none { it.id == old.id })
        assertEquals(listOf(old.id), db.fetchTransactions(query = "Ancient unique").map { it.id })
        val first = db.fetchTransactions(query = "paged match", limit = 50)
        val second = db.fetchTransactions(query = "paged match", limit = 50, offset = 50)
        assertEquals(50, first.size)
        assertEquals(50, second.size)
        assertTrue(first.map { it.id }.intersect(second.map { it.id }.toSet()).isEmpty())
        assertEquals("history-0600", first.first().id)
        assertEquals("history-0550", second.first().id)
        assertEquals(601, db.fetchTransactions(query = "paged match", limit = Int.MAX_VALUE).size)
    }

    @Test
    fun searchTreatsWildcardsAndQuotesLiterallyAndKeepsExistingFields() = withDatabase { db ->
        val special = transaction("literal", "checking", -100, 20260904, "store", "grocery")
            .copy(notes = "100%_ O'Brien", importedPayee = "Imported merchant")
        db.insertTransactions(listOf(special), emptyList())
        for (query in listOf("%", "_", "O'Brien", "Imported merchant")) {
            assertEquals(listOf("literal"), db.fetchTransactions(query = query).map { it.id })
        }
        assertTrue(db.fetchTransactions(query = "' OR 1=1 --").isEmpty())
        assertTrue(db.fetchTransactions(query = "Checking").any { it.id == "literal" })
        assertTrue(db.fetchTransactions(query = "Groceries").any { it.id == "literal" })
        assertTrue(db.fetchTransactions(query = "Savings").any { it.id == "transfer-out" })
        assertEquals(db.fetchTransactions().map { it.id }, db.fetchTransactions(query = " ").map { it.id })
    }

    @Test
    fun transactionsOnAMergedPayeeReportTheTargetPayeeId() {
        // Merging payees leaves transactions on the old id with payee_mapping pointing
        // old -> target; upstream's view exposes the mapped id (actua#640).
        val file = createDatabaseFile()
        try {
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                db.execSQL("INSERT INTO payees VALUES ('old-store','Old Store',NULL,1)")
                db.execSQL("INSERT INTO payee_mapping VALUES ('old-store','store')")
                insertTransaction(db, "merged", 0, 0, "checking", "grocery", -250, "old-store", 20260801, 8.0)
                insertTransaction(db, "merged-split", 1, 0, "checking", null, -250, null, 20260802, 9.0)
                insertTransaction(db, "merged-child", 0, 1, "checking", "grocery", -250, "old-store", 20260802, 10.0, parent = "merged-split")
            }
            ActualBudgetDatabase.open(file).use { database ->
                val listed = database.fetchTransactions().first { it.id == "merged" }
                assertEquals("store", listed.payeeId)
                assertEquals("Store", listed.payeeName)
                assertEquals("store", database.fetchChildTransactions("merged-split").single().payeeId)
                val reported = database.fetchTransactionsForReports().associateBy { it.id }
                assertEquals("store", reported.getValue("merged").payeeId)
                assertEquals("store", reported.getValue("merged-child").payeeId)
                assertEquals("store", database.fuzzyMatchCandidates("checking", -250, 20260801, 20260801).single().payeeId)

                // Editing without touching the payee must keep it and emit no payee message.
                var next = 0
                val ids = { "merged-edit-${++next}" }
                val service = ActualTransactionFormService(database, ActualTransactionWriter(database, idFactory = ids), idFactory = ids)
                val original = requireNotNull(database.fetchTransaction("merged"))
                service.save(ActualTransactionForm(
                    accountId = "checking", type = ActualTransactionType.EXPENSE, amount = "2.50",
                    payeeName = "Store", categoryId = "grocery", notes = "edited", date = 20260801,
                ), original = original)
                val edited = requireNotNull(database.fetchTransaction("merged"))
                assertEquals("edited", edited.notes)
                assertEquals("store", edited.payeeId)
                assertTrue(database.getMessagesSince(com.azimulkabir.actua.data.sync.HlcTimestamp.ZERO.toString()).none {
                    it.row == "merged" && it.column == "description"
                })
            }
        } finally {
            file.delete()
        }
    }

    @Test
    fun rulesKeyedToMergedPayeesAndCategoriesFollowTheMapping() {
        // Upstream migrateIds: stored rule ids stay raw, reads map them (actua#893).
        val file = createDatabaseFile()
        try {
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                db.execSQL("INSERT INTO payees VALUES ('old-store','Old Store',NULL,1)")
                db.execSQL("INSERT INTO payee_mapping VALUES ('old-store','store')")
                db.execSQL("INSERT INTO categories VALUES ('old-grocery','Old Groceries','essential',0,0,1,4)")
                db.execSQL("INSERT INTO category_mapping VALUES ('old-grocery','grocery')")
                insertTransaction(db, "on-target", 0, 0, "checking", null, -250, "store", 20260801, 8.0)
                db.execSQL("""INSERT INTO rules VALUES ('merged-rule',NULL,'and',
                    '[{"op":"is","field":"description","value":"old-store","type":"id"},{"op":"oneOf","field":"description","value":["old-store","store"],"type":"id"}]',
                    '[{"op":"set","field":"category","value":"old-grocery","type":"id"}]',0)""")
            }
            ActualBudgetDatabase.open(file).use { database ->
                val rule = database.fetchRules().single { it.id == "merged-rule" }
                assertEquals(com.azimulkabir.actua.data.rules.RuleValue.Text("store"), rule.conditions[0].value)
                assertEquals(
                    com.azimulkabir.actua.data.rules.RuleValue.ListValue(listOf(com.azimulkabir.actua.data.rules.RuleValue.Text("store"))),
                    rule.conditions[1].value,
                )
                assertEquals(com.azimulkabir.actua.data.rules.RuleValue.Text("grocery"), rule.actions.single().value)

                val transaction = requireNotNull(database.fetchTransaction("on-target"))
                val result = com.azimulkabir.actua.data.rules.RulesEngine.apply(
                    transaction, listOf(rule), database.ruleContext(),
                )
                assertEquals("grocery", result.transaction.categoryId)
            }
        } finally {
            file.delete()
        }
    }

    @Test
    fun categoryLearningCreatesThenUpdatesThePayeeRuleLikeActual() {
        // Upstream updateCategoryRules (actua#894).
        val file = createDatabaseFile()
        val today = DayDate.today()
        fun day(offset: Int) = today.addingDays(-offset).yyyymmdd
        try {
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                db.execSQL("ALTER TABLE payees ADD COLUMN learn_categories BOOLEAN DEFAULT 1")
                db.execSQL("INSERT INTO payees(id,name,transfer_acct,tombstone) VALUES ('cafe','Cafe',NULL,0), ('quiet','Quiet',NULL,0)")
                db.execSQL("UPDATE payees SET learn_categories = 0 WHERE id = 'quiet'")
                db.execSQL("INSERT INTO payee_mapping VALUES ('cafe','cafe'), ('quiet','quiet')")
                insertTransaction(db, "cafe-1", 0, 0, "checking", "grocery", -100, "cafe", day(1), 1.0)
                insertTransaction(db, "cafe-2", 0, 0, "checking", "grocery", -100, "cafe", day(2), 1.0)
                insertTransaction(db, "cafe-3", 0, 0, "checking", "grocery", -100, "cafe", day(3), 1.0)
                insertTransaction(db, "quiet-1", 0, 0, "checking", "grocery", -100, "quiet", day(1), 1.0)
                insertTransaction(db, "quiet-2", 0, 0, "checking", "grocery", -100, "quiet", day(2), 1.0)
                insertTransaction(db, "quiet-3", 0, 0, "checking", "grocery", -100, "quiet", day(3), 1.0)
            }
            ActualBudgetDatabase.open(file).use { database ->
                var next = 0
                val writer = ActualEntityWriter(database, nodeId = "cccccccccccccccc", idFactory = { "learned-${++next}" })
                fun cafeSetters() = database.fetchRules().filter { rule ->
                    rule.conditions.singleOrNull()?.let { it.field == "payee" && it.value.text == "cafe" } == true
                }

                writer.learnCategories(listOfNotNull(database.fetchTransactionRow("quiet-1")))
                assertTrue(database.fetchRules().none { it.id.startsWith("learned-") })

                writer.learnCategories(listOfNotNull(database.fetchTransactionRow("cafe-1")))
                val created = cafeSetters().single()
                assertEquals("is", created.conditions.single().op)
                assertEquals("grocery", created.actions.single().value.text)

                SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                    insertTransaction(db, "cafe-4", 0, 0, "checking", "rent", -100, "cafe", day(0), 1.0)
                    insertTransaction(db, "cafe-5", 0, 0, "checking", "rent", -100, "cafe", day(0), 2.0)
                    insertTransaction(db, "cafe-6", 0, 0, "checking", "rent", -100, "cafe", day(0), 3.0)
                }
                writer.learnCategories(listOfNotNull(database.fetchTransactionRow("cafe-6")))
                val updated = cafeSetters().single()
                assertEquals(created.id, updated.id)
                assertEquals("rent", updated.actions.single().value.text)

                SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                    db.execSQL("INSERT INTO preferences VALUES ('learn-categories','false')")
                    insertTransaction(db, "cafe-7", 0, 0, "checking", "grocery", -100, "cafe", day(0), 4.0)
                    insertTransaction(db, "cafe-8", 0, 0, "checking", "grocery", -100, "cafe", day(0), 5.0)
                    insertTransaction(db, "cafe-9", 0, 0, "checking", "grocery", -100, "cafe", day(0), 6.0)
                }
                writer.learnCategories(listOfNotNull(database.fetchTransactionRow("cafe-9")))
                assertEquals("rent", cafeSetters().single().actions.single().value.text)
            }
        } finally {
            file.delete()
        }
    }

    @Test
    fun mergingAPayeeRepointsEarlierMergesIntoIt() {
        // Upstream mergePayees re-points mappings that target a merged payee (actua#895).
        val file = createDatabaseFile()
        try {
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                db.execSQL("INSERT INTO payees VALUES ('shop-a','Shop A',NULL,0), ('shop-b','Shop B',NULL,0), ('shop-c','Shop C',NULL,0)")
                db.execSQL("INSERT INTO payee_mapping VALUES ('shop-a','shop-a'), ('shop-b','shop-b'), ('shop-c','shop-c')")
                insertTransaction(db, "on-a", 0, 0, "checking", "grocery", -250, "shop-a", 20260801, 8.0)
                insertTransaction(db, "on-b", 0, 0, "checking", "grocery", -250, "shop-b", 20260802, 9.0)
            }
            ActualBudgetDatabase.open(file).use { database ->
                val writer = ActualEntityWriter(database, nodeId = "bbbbbbbbbbbbbbbb")
                writer.mergePayees("shop-b", listOf("shop-a"))
                assertEquals("shop-b", requireNotNull(database.fetchTransaction("on-a")).payeeId)

                writer.mergePayees("shop-c", listOf("shop-b"))
                assertEquals("shop-c", requireNotNull(database.fetchTransaction("on-a")).payeeId)
                assertEquals("Shop C", requireNotNull(database.fetchTransaction("on-a")).payeeName)
                assertEquals("shop-c", requireNotNull(database.fetchTransaction("on-b")).payeeId)
                assertEquals(listOf("shop-a", "shop-b", "shop-c"), database.payeeMappingsTargeting(listOf("shop-c")).sorted())

                val mappingMessages = database.getMessagesSince(com.azimulkabir.actua.data.sync.HlcTimestamp.ZERO.toString())
                    .filter { it.dataset == "payee_mapping" }
                assertEquals("S:shop-c", mappingMessages.last { it.row == "shop-a" }.value)
                assertThrows(IllegalArgumentException::class.java) {
                    writer.mergePayees("transfer-savings", listOf("shop-c"))
                }
            }
        } finally {
            file.delete()
        }
    }

    @Test
    fun managePayeesReadsAndWritesActualPayeeFields() {
        // Actual's Payees page: getPayees listing, payees-batch-change fields (actua#896).
        val file = createDatabaseFile()
        try {
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                db.execSQL("ALTER TABLE payees ADD COLUMN favorite INTEGER DEFAULT 0")
                db.execSQL("ALTER TABLE payees ADD COLUMN learn_categories BOOLEAN DEFAULT 1")
                db.execSQL("INSERT INTO payees(id,name,transfer_acct,tombstone) VALUES ('apple','apple co',NULL,0), ('zed','Zed',NULL,0), ('gone','Gone',NULL,1)")
            }
            ActualBudgetDatabase.open(file).use { database ->
                val listed = database.fetchManagedPayees()
                assertEquals(listOf("apple", "store", "zed"), listed.filter { it.transferAccountId == null }.map { it.id })
                assertEquals("Savings", listed.first { it.id == "transfer-savings" }.name)
                assertTrue(listed.indexOfFirst { it.transferAccountId != null } > listed.indexOfLast { it.transferAccountId == null })
                assertTrue(listed.none { it.id == "gone" })

                val writer = ActualEntityWriter(database, nodeId = "abababababababab")
                writer.setPayeeFavorite("apple", true)
                writer.setPayeeLearnCategories("apple", false)
                writer.setLearnCategoriesEnabled(false)
                val apple = database.fetchManagedPayees().first { it.id == "apple" }
                assertTrue(apple.favorite)
                assertTrue(!apple.learnCategories)
                assertEquals("false", database.learnCategoriesPreference())
                val messages = database.getMessagesSince(com.azimulkabir.actua.data.sync.HlcTimestamp.ZERO.toString())
                assertEquals("N:1", messages.last { it.row == "apple" && it.column == "favorite" }.value)
                assertEquals("N:0", messages.last { it.row == "apple" && it.column == "learn_categories" }.value)
                assertEquals("S:false", messages.last { it.dataset == "preferences" && it.row == "learn-categories" }.value)

                writer.deletePayees(listOf("apple", "zed"))
                assertEquals(listOf("store"), database.fetchManagedPayees().filter { it.transferAccountId == null }.map { it.id })
                assertThrows(IllegalArgumentException::class.java) { writer.deletePayees(listOf("transfer-savings")) }
                assertThrows(IllegalArgumentException::class.java) { writer.setPayeeFavorite("transfer-savings", true) }
                assertThrows(IllegalArgumentException::class.java) { writer.renamePayee("transfer-savings", "Renamed") }
            }
        } finally {
            file.delete()
        }
    }

    @Test
    fun managedPayeesCarryRuleCountsAndTheUnusedFlag() {
        // Upstream payees-get-rule-counts / payees-get-orphaned (actua#1365).
        val file = createDatabaseFile()
        try {
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                db.execSQL("INSERT INTO payees VALUES ('idle','Idle',NULL,0), ('old-store','Old Store',NULL,1), ('by-action','By Action',NULL,0), ('by-list','By List',NULL,0), ('done-only','Done Only',NULL,0), ('deleted-tx','Deleted Tx',NULL,0)")
                db.execSQL("INSERT INTO payee_mapping VALUES ('idle','idle'), ('old-store','store'), ('by-action','by-action'), ('by-list','by-list'), ('done-only','done-only'), ('deleted-tx','deleted-tx')")
                db.execSQL("""INSERT INTO rules VALUES ('action-rule',NULL,'and',
                    '[{"op":"contains","field":"imported_description","value":"x"}]',
                    '[{"op":"set","field":"description","value":"by-action","type":"id"}]',0)""")
                db.execSQL("""INSERT INTO rules VALUES ('list-rule',NULL,'and',
                    '[{"op":"oneOf","field":"description","value":["by-list","old-store"],"type":"id"}]',
                    '[{"op":"set","field":"category","value":"grocery","type":"id"}]',0)""")
                db.execSQL("""INSERT INTO rules VALUES ('done-rule',NULL,'and',
                    '[{"op":"is","field":"description","value":"done-only","type":"id"}]',
                    '[{"op":"set","field":"category","value":"rent","type":"id"}]',0)""")
                db.execSQL("""INSERT INTO rules VALUES ('dead-rule',NULL,'and',
                    '[{"op":"is","field":"description","value":"idle","type":"id"}]',
                    '[{"op":"set","field":"category","value":"rent","type":"id"}]',1)""")
                db.execSQL("INSERT INTO schedules VALUES ('done-schedule','done-rule','Done',0,1,NULL,0)")
                insertTransaction(db, "gone-tx", 0, 0, "checking", null, -100, "deleted-tx", 20260801, 9.0)
                db.execSQL("UPDATE transactions SET tombstone = 1 WHERE id = 'gone-tx'")
            }
            ActualBudgetDatabase.open(file).use { database ->
                val byId = database.fetchManagedPayees().associateBy { it.id }
                // rent-rule names `store` in a condition; list-rule names it through the old-store mapping.
                assertEquals(2, byId.getValue("store").ruleCount)
                assertEquals(1, byId.getValue("by-action").ruleCount)
                assertEquals(1, byId.getValue("by-list").ruleCount)
                // A completed schedule's rule isn't counted but still keeps the payee from being unused.
                assertEquals(0, byId.getValue("done-only").ruleCount)
                assertEquals(0, byId.getValue("idle").ruleCount)
                assertEquals(setOf("idle", "deleted-tx"), byId.values.filter { it.unused }.map { it.id }.toSet())
                assertTrue(byId.getValue("transfer-savings").let { !it.unused && it.ruleCount == 0 })
            }
        } finally {
            file.delete()
        }
    }

    @Test
    fun commonPayeesCountRecentAliveTransactionsThroughTheMapping() {
        // Upstream getCommonPayees (actua#897).
        val file = createDatabaseFile()
        try {
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                db.execSQL("INSERT INTO payees VALUES ('cafe','Cafe',NULL,0), ('old-cafe','Old Cafe',NULL,1), ('rare','Rare',NULL,0), ('stale','Stale',NULL,0), ('nameless','',NULL,0)")
                db.execSQL("INSERT INTO payee_mapping VALUES ('cafe','cafe'), ('old-cafe','cafe'), ('rare','rare'), ('stale','stale'), ('nameless','nameless')")
                insertTransaction(db, "c1", 0, 0, "checking", null, -100, "cafe", 20300102, 1.0)
                insertTransaction(db, "c2", 0, 0, "checking", null, -100, "old-cafe", 20300103, 2.0)
                insertTransaction(db, "c3", 0, 0, "checking", null, -100, "cafe", 20300104, 3.0)
                insertTransaction(db, "r1", 0, 0, "checking", null, -100, "rare", 20300105, 4.0)
                insertTransaction(db, "n1", 0, 0, "checking", null, -100, "nameless", 20300105, 5.0)
                insertTransaction(db, "n2", 0, 0, "checking", null, -100, "nameless", 20300105, 6.0)
                insertTransaction(db, "n3", 0, 0, "checking", null, -100, "nameless", 20300105, 7.0)
                insertTransaction(db, "s1", 0, 0, "checking", null, -100, "stale", 20300101, 8.0)
                db.execSQL("UPDATE transactions SET tombstone = 1 WHERE id = 'r1'")
                insertTransaction(db, "r2", 0, 0, "checking", null, -100, "rare", 20300106, 9.0)
            }
            ActualBudgetDatabase.open(file).use { database ->
                // Cafe: 3 (one through the merged id); Rare: 1 alive; Stale is on the cut-off day;
                // unnamed payees are skipped.
                assertEquals(listOf("Cafe", "Rare"), database.fetchCommonPayeeNames(afterDate = 20300101))
                assertEquals(listOf("Cafe"), database.fetchCommonPayeeNames(afterDate = 20300101, limit = 1))
            }
        } finally {
            file.delete()
        }
    }

    @Test
    fun payeeLookupFoldsNonAsciiCaseLikeActual() = withDatabase { database ->
        // Upstream UNICODE_LOWER(name) = lower(?) (actua#898).
        var nextId = 0
        val writer = ActualTransactionWriter(database, idFactory = { "unicode-${++nextId}" })
        val cafe = writer.resolveOrCreatePayee("Café")
        val doctors = writer.resolveOrCreatePayee("Ärzte Zentrum")
        val shop = writer.resolveOrCreatePayee("Магазин")

        assertEquals(cafe.id, writer.resolveOrCreatePayee("CAFÉ").id)
        assertEquals(doctors.id, writer.resolveOrCreatePayee("ärzte zentrum").id)
        assertEquals(shop.id, writer.resolveOrCreatePayee("МАГАЗИН").id)
        assertEquals(cafe.id, database.findPayeeByName("café")?.id)
        // Accents aren't stripped, as upstream only lower-cases.
        assertTrue(writer.resolveOrCreatePayee("Cafe").id != cafe.id)
        assertEquals(4, nextId)
    }

    @Test
    fun firstDayOfWeekPreferenceDefaultsToSunday() {
        val file = createDatabaseFile()
        try {
            ActualBudgetDatabase.open(file).use { assertEquals(0, it.firstDayOfWeekPreference()) }
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                db.execSQL("INSERT INTO preferences VALUES ('firstDayOfWeekIdx','1')")
            }
            ActualBudgetDatabase.open(file).use { assertEquals(1, it.firstDayOfWeekPreference()) }
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                db.execSQL("UPDATE preferences SET value = '9' WHERE id = 'firstDayOfWeekIdx'")
            }
            ActualBudgetDatabase.open(file).use { assertEquals(0, it.firstDayOfWeekPreference()) }
        } finally {
            file.delete()
        }
    }

    @Test
    fun savedReportsReadIncludeCurrentAndTolerateOlderSchemas() {
        val file = createDatabaseFile()
        try {
            val columns = "id TEXT PRIMARY KEY, name TEXT, start_date TEXT, end_date TEXT, date_static INTEGER, " +
                "date_range TEXT, mode TEXT, group_by TEXT, balance_type TEXT, show_offbudget INTEGER, show_hidden INTEGER, " +
                "show_uncategorized INTEGER, selected_categories TEXT, graph_type TEXT, conditions TEXT, " +
                "conditions_op TEXT, interval TEXT, tombstone INTEGER"
            val insert = "INSERT INTO custom_reports (id, name, date_static, date_range, mode, tombstone) " +
                "VALUES ('r', 'Trend', 0, 'Last 6 months', 'time', 0)"
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                db.execSQL("CREATE TABLE custom_reports ($columns)")
                db.execSQL(insert)
            }
            ActualBudgetDatabase.open(file).use { database ->
                val report = database.fetchSavedReports().single()
                assertEquals(false, report.includeCurrent)
                assertEquals("desc", report.sortBy)
                assertEquals(false, report.showEmpty)
                assertEquals(false, report.trimIntervals)
            }

            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                db.execSQL("ALTER TABLE custom_reports ADD COLUMN include_current INTEGER DEFAULT 0")
                db.execSQL("ALTER TABLE custom_reports ADD COLUMN sort_by TEXT DEFAULT 'desc'")
                db.execSQL("ALTER TABLE custom_reports ADD COLUMN show_empty INTEGER DEFAULT 0")
                db.execSQL("ALTER TABLE custom_reports ADD COLUMN trim_intervals INTEGER DEFAULT 0")
                db.execSQL("UPDATE custom_reports SET include_current = 1, sort_by = 'name', show_empty = 1, trim_intervals = 1")
            }
            ActualBudgetDatabase.open(file).use { database ->
                val report = database.fetchSavedReports().single()
                assertEquals(true, report.includeCurrent)
                assertEquals("name", report.sortBy)
                assertEquals(true, report.showEmpty)
                assertEquals(true, report.trimIntervals)
            }
        } finally {
            file.delete()
        }
    }

    @Test
    fun transactionsInAMergedCategoryReportTheTargetCategoryId() {
        // Deleting a category and moving its transactions leaves them on the old id with
        // category_mapping pointing old -> new; upstream's view exposes the mapped id (actua#636).
        val file = createDatabaseFile()
        try {
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                db.execSQL("INSERT INTO categories VALUES ('old-grocery','Old Groceries','essential',0,0,1,4)")
                db.execSQL("INSERT INTO category_mapping VALUES ('old-grocery','grocery')")
                insertTransaction(db, "merged", 0, 0, "checking", "old-grocery", -250, "store", 20260801, 8.0)
                insertTransaction(db, "merged-split", 1, 0, "checking", null, -250, null, 20260802, 9.0)
                insertTransaction(db, "merged-child", 0, 1, "checking", "old-grocery", -250, "store", 20260802, 10.0, parent = "merged-split")
            }
            ActualBudgetDatabase.open(file).use { database ->
                val listed = database.fetchTransactions().first { it.id == "merged" }
                assertEquals("grocery", listed.categoryId)
                assertEquals("Groceries", listed.categoryName)
                val reported = database.fetchTransactionsForReports().associateBy { it.id }
                assertEquals("grocery", reported.getValue("merged").categoryId)
                assertEquals("grocery", reported.getValue("merged-child").categoryId)
            }
        } finally {
            file.delete()
        }
    }

    @Test
    fun deletedPayeesAndCategoriesReadAsNoneLikeActualsTransactionView() {
        // Actual's v_transactions joins payees/categories with tombstone = 0, so a transaction that
        // still references a deleted payee or category reads as having none (actua#711).
        val file = createDatabaseFile()
        try {
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                db.execSQL("INSERT INTO categories VALUES ('retired','Retired Category','essential',0,0,1,5)")
                db.execSQL("INSERT INTO category_mapping VALUES ('retired','retired')")
                db.execSQL("INSERT INTO payees VALUES ('gone','Gone Payee',NULL,1)")
                db.execSQL("INSERT INTO payee_mapping VALUES ('gone','gone')")
                insertTransaction(db, "deleted-refs", 0, 0, "checking", "retired", -300, "gone", 20260805, 20.0)
                insertTransaction(db, "deleted-split", 1, 0, "checking", null, -300, null, 20260806, 21.0)
                insertTransaction(db, "deleted-child", 0, 1, "checking", "retired", -300, "gone", 20260806, 22.0, parent = "deleted-split")
            }
            ActualBudgetDatabase.open(file).use { database ->
                val row = requireNotNull(database.fetchTransaction("deleted-refs"))
                assertNull(row.payeeId)
                assertNull(row.payeeName)
                assertNull(row.categoryId)
                assertNull(row.categoryName)

                val uncategorized = database.fetchTransactions(statusFilter = TransactionStatusFilter.UNCATEGORIZED).map { it.id }
                assertTrue("deleted-refs" in uncategorized)
                assertTrue(database.fetchTransactions(query = "Gone Payee").isEmpty())
                assertTrue(database.fetchTransactions(query = "Retired Category").isEmpty())

                val portion = database.fetchTransactions(limit = Int.MAX_VALUE)
                    .single { it.id == "deleted-split" }.splitPortions.single()
                assertNull(portion.categoryName)
                assertNull(portion.payeeName)
                val child = database.fetchChildTransactions("deleted-split").single()
                assertNull(child.payeeId)
                assertNull(child.categoryId)

                val reported = database.fetchTransactionsForReports().associateBy { it.id }
                assertNull(reported.getValue("deleted-refs").categoryId)
                assertNull(reported.getValue("deleted-child").categoryId)
                // Live references are unaffected.
                assertEquals("grocery", reported.getValue("ordinary").categoryId)
                assertEquals("store", reported.getValue("ordinary").payeeId)

                // An unrelated edit writes only its own column, so the stored references stay raw.
                ActualTransactionWriter(database, nodeId = "abababababababab").setCleared(row, true)
            }
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                db.rawQuery("SELECT description, category, cleared FROM transactions WHERE id = 'deleted-refs'", null).use {
                    it.moveToFirst()
                    assertEquals("gone", it.getString(0))
                    assertEquals("retired", it.getString(1))
                    assertEquals(1, it.getInt(2))
                }
            }
        } finally {
            file.delete()
        }
    }

    @Test
    fun unrelatedEditsKeepStaleMappedIdsRawAndMatchTheMessageLog() {
        // Reads report mapped payee/category ids; an edit must only write the columns its
        // messages carry, so the raw merged ids stay put like upstream's diffed update (actua#642).
        val file = createDatabaseFile()
        try {
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                db.execSQL("INSERT INTO categories VALUES ('old-grocery','Old Groceries','essential',0,0,1,4)")
                db.execSQL("INSERT INTO category_mapping VALUES ('old-grocery','grocery')")
                db.execSQL("INSERT INTO payees VALUES ('old-store','Old Store',NULL,1)")
                db.execSQL("INSERT INTO payee_mapping VALUES ('old-store','store')")
                insertTransaction(db, "stale-cleared", 0, 0, "checking", "old-grocery", -250, "old-store", 20260801, 8.0)
                insertTransaction(db, "stale-notes", 0, 0, "checking", "old-grocery", -250, "old-store", 20260801, 9.0)
                insertTransaction(db, "imported", 0, 0, "checking", "old-grocery", -250, "old-store", 20260801, 10.0)
                db.execSQL("UPDATE transactions SET financial_id = 'bank-1', pending = 1 WHERE id = 'imported'")
            }
            ActualBudgetDatabase.open(file).use { database ->
                val writer = ActualTransactionWriter(database, nodeId = "efefefefefefefef")
                writer.setCleared(requireNotNull(database.fetchTransaction("stale-cleared")), true)
                writer.updateTransaction(
                    requireNotNull(database.fetchTransaction("stale-notes")).copy(notes = "edited"), setOf("notes"),
                )
                val imported = requireNotNull(database.fetchTransaction("imported"))
                writer.mutate(updates = listOf(imported to imported.copy(financialId = null, pending = false)))

                val messages = database.getMessagesSince(com.azimulkabir.actua.data.sync.HlcTimestamp.ZERO.toString())
                    .filter { it.dataset == "transactions" && it.row != "ordinary" }
                    .map { Triple(it.row, it.column, it.value) }
                assertEquals(
                    setOf(
                        Triple("stale-cleared", "cleared", "N:1"),
                        Triple("stale-notes", "notes", "S:edited"),
                        Triple("imported", "financial_id", "0:"),
                        Triple("imported", "pending", "N:0"),
                    ),
                    messages.toSet(),
                )
                assertEquals(4, messages.size)
                assertEquals("grocery", requireNotNull(database.fetchTransaction("stale-cleared")).categoryId)
            }
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                db.rawQuery(
                    """SELECT id, description, category, cleared, notes, financial_id, pending FROM transactions
                        WHERE id IN ('stale-cleared','stale-notes','imported') ORDER BY id""",
                    null,
                ).use { cursor ->
                    val rows = buildList {
                        while (cursor.moveToNext()) add(
                            listOf(cursor.getString(0), cursor.getString(1), cursor.getString(2), cursor.getInt(3),
                                cursor.getString(4), cursor.getString(5), cursor.getInt(6)),
                        )
                    }
                    assertEquals(
                        listOf(
                            listOf("imported", "old-store", "old-grocery", 0, null, null, 0),
                            listOf("stale-cleared", "old-store", "old-grocery", 1, null, null, 0),
                            listOf("stale-notes", "old-store", "old-grocery", 0, "edited", null, 0),
                        ),
                        rows,
                    )
                }
            }
        } finally {
            file.delete()
        }
    }

    @Test
    fun draftPayeeHistoryPrefersFrequencyAndIgnoresUndatedAndOrphanRows() = withDatabase { database ->
        assertEquals("grocery", database.fetchMostUsedPayeeCategory("store", 20260901, 20260910))
        assertEquals("budgetcat", database.fetchMostUsedPayeeCategory("store", 20260904, 20260910))
        assertNull(database.fetchMostUsedPayeeCategory("new-payee", 20260901, 20260910))
    }

    private fun withDatabase(block: (ActualBudgetDatabase) -> Unit) {
        val file = createDatabaseFile()
        try {
            ActualBudgetDatabase.open(file).use(block)
        } finally {
            file.delete()
        }
    }

    private fun createDatabaseFile(): File {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File(context.cacheDir, "read-${UUID.randomUUID()}.sqlite")
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE accounts (id TEXT PRIMARY KEY, name TEXT, type TEXT, offbudget INTEGER, closed INTEGER, tombstone INTEGER, sort_order REAL)")
            db.execSQL("CREATE TABLE category_groups (id TEXT PRIMARY KEY, name TEXT, is_income INTEGER, hidden INTEGER, tombstone INTEGER, sort_order REAL)")
            db.execSQL("CREATE TABLE categories (id TEXT PRIMARY KEY, name TEXT, cat_group TEXT, is_income INTEGER, hidden INTEGER, tombstone INTEGER, sort_order REAL)")
            db.execSQL("CREATE TABLE category_mapping (id TEXT PRIMARY KEY, transferId TEXT)")
            db.execSQL("CREATE TABLE payees (id TEXT PRIMARY KEY, name TEXT, transfer_acct TEXT, tombstone INTEGER)")
            db.execSQL("CREATE TABLE payee_mapping (id TEXT PRIMARY KEY, targetId TEXT)")
            db.execSQL("CREATE TABLE transactions (id TEXT PRIMARY KEY, isParent INTEGER, isChild INTEGER, acct TEXT, category TEXT, amount INTEGER, description TEXT, notes TEXT, date INTEGER, imported_description TEXT, transferred_id TEXT, cleared INTEGER, reconciled INTEGER, sort_order REAL, tombstone INTEGER, parent_id TEXT, financial_id TEXT, pending INTEGER DEFAULT 0, raw_synced_data TEXT)")
            db.execSQL("CREATE TABLE zero_budgets (id TEXT PRIMARY KEY, month INTEGER, category TEXT, amount INTEGER, carryover INTEGER)")
            db.execSQL("CREATE TABLE messages_clock (id INTEGER PRIMARY KEY, clock TEXT)")
            db.execSQL("CREATE TABLE messages_crdt (id INTEGER PRIMARY KEY, timestamp TEXT NOT NULL UNIQUE, dataset TEXT NOT NULL, row TEXT NOT NULL, `column` TEXT NOT NULL, value BLOB NOT NULL)")
            db.execSQL("CREATE TABLE preferences (id TEXT PRIMARY KEY, value TEXT)")
            db.execSQL("CREATE TABLE dashboard_pages (id TEXT PRIMARY KEY, name TEXT, tombstone INTEGER DEFAULT 0)")
            db.execSQL("CREATE TABLE dashboard (id TEXT PRIMARY KEY, type TEXT, x INTEGER, y INTEGER, meta TEXT, tombstone INTEGER DEFAULT 0, dashboard_page_id TEXT)")
            db.execSQL("CREATE TABLE rules (id TEXT PRIMARY KEY, stage TEXT, conditions_op TEXT, conditions TEXT, actions TEXT, tombstone INTEGER)")
            db.execSQL("CREATE TABLE schedules (id TEXT PRIMARY KEY, rule TEXT, name TEXT, posts_transaction INTEGER, completed INTEGER, custom_upcoming_length TEXT, tombstone INTEGER)")
            db.execSQL("CREATE TABLE schedules_next_date (id TEXT PRIMARY KEY, schedule_id TEXT, local_next_date INTEGER, local_next_date_ts INTEGER, base_next_date INTEGER, base_next_date_ts INTEGER)")

            db.execSQL("INSERT INTO accounts VALUES ('checking','Checking','checking',0,0,0,1), ('savings','Savings','savings',0,0,0,2)")
            db.execSQL("INSERT INTO category_groups VALUES ('essential','Essentials',0,0,0,1)")
            db.execSQL("INSERT INTO categories VALUES ('grocery','Groceries','essential',0,0,0,1), ('rent','Rent','essential',0,0,0,2), ('budgetcat','Budget Test','essential',0,0,0,3)")
            db.execSQL("INSERT INTO category_mapping VALUES ('grocery','grocery'), ('rent','rent'), ('budgetcat','budgetcat')")
            db.execSQL("INSERT INTO dashboard_pages VALUES ('main','Main',0)")
            db.execSQL("INSERT INTO dashboard VALUES ('cash','cash-flow-card',0,1,NULL,0,'main'), ('summary','summary-card',1,0,'{\"name\":\"Total\"}',0,'main')")
            db.execSQL("INSERT INTO payees VALUES ('store','Store',NULL,0), ('transfer-savings',NULL,'savings',0), ('transfer-checking',NULL,'checking',0)")
            db.execSQL("INSERT INTO payee_mapping VALUES ('store','store'), ('transfer-savings','transfer-savings'), ('transfer-checking','transfer-checking')")

            insertTransaction(db, "ordinary", 0, 0, "checking", "grocery", -1000, "store", 20260901, 1.0)
            insertTransaction(db, "transfer-out", 0, 0, "checking", null, -1000, "transfer-savings", 20260902, 2.0, "transfer-in")
            insertTransaction(db, "transfer-in", 0, 0, "savings", null, 1000, null, 20260902, 2.0, "transfer-out")
            insertTransaction(db, "split-parent", 1, 0, "checking", null, -1000, null, 20260903, 3.0)
            insertTransaction(db, "split-a", 0, 1, "checking", "grocery", -600, "store", 20260903, 5.0, parent = "split-parent")
            insertTransaction(db, "split-b", 0, 1, "checking", "rent", -400, "store", 20260903, 4.0, parent = "split-parent")
            insertTransaction(db, "orphan", 0, 1, "checking", "rent", -9999, "store", 20260903, 6.0, parent = "missing")
            insertTransaction(db, "half", 0, 0, "checking", "rent", -9999, "store", null, 7.0)
            insertTransaction(db, "august-spend", 0, 0, "savings", "budgetcat", -1200, "store", 20260810, 1.0)
            insertTransaction(db, "september-spend", 0, 0, "savings", "budgetcat", -500, "store", 20260910, 1.0)
            db.execSQL("INSERT INTO zero_budgets(id,month,category,amount,carryover) VALUES ('custom-august-row',202608,'budgetcat',1000,1), ('custom-september-row',202609,'budgetcat',2000,0)")
            db.execSQL("""INSERT INTO rules VALUES ('coffee-rule',NULL,'and',
                '[{"op":"contains","field":"imported_description","value":"coffee"}]',
                '[{"op":"set","field":"category","value":"grocery"},{"op":"set","field":"payee_name","value":"Coffee Shop"}]',0)""")
            db.execSQL("""INSERT INTO rules VALUES ('rent-rule',NULL,'and',
                '[{"op":"is","field":"acct","value":"checking"},{"op":"is","field":"description","value":"store"},{"op":"is","field":"amount","value":-1500},{"op":"isapprox","field":"date","value":{"frequency":"monthly","start":"2026-09-05"}}]',
                '[{"op":"set","field":"category","value":"rent"},{"op":"link-schedule","value":"rent-schedule"}]',0)""")
            db.execSQL("INSERT INTO schedules VALUES ('rent-schedule','rent-rule','Rent',1,0,NULL,0)")
            db.execSQL("INSERT INTO schedules_next_date VALUES ('rent-next','rent-schedule',20260905,100,20260904,100)")

            db.execSQL("INSERT INTO messages_crdt(timestamp,dataset,row,`column`,value) VALUES ('2026-09-04T10:00:00.000Z-0000-aaaaaaaaaaaaaaaa','transactions','ordinary','schedule','S:schedule-old')")
            db.execSQL("INSERT INTO messages_crdt(timestamp,dataset,row,`column`,value) VALUES ('2026-09-04T10:01:00.000Z-0000-aaaaaaaaaaaaaaaa','transactions','ordinary','schedule','S:schedule-new')")
        }
        return file
    }

    private fun insertTransaction(db: SQLiteDatabase, id: String, parentFlag: Int, childFlag: Int, account: String, category: String?, amount: Int, payee: String?, date: Int?, sort: Double, transfer: String? = null, parent: String? = null) {
        db.execSQL(
            // Named columns: opening the database migrates extra columns in, and tests insert after that too.
            """INSERT INTO transactions (id, isParent, isChild, acct, category, amount, description, notes, date,
                imported_description, transferred_id, cleared, reconciled, sort_order, tombstone, parent_id,
                financial_id, pending, raw_synced_data) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)""",
            arrayOf<Any?>(id, parentFlag, childFlag, account, category, amount, payee, null, date, null, transfer, 0, 0, sort, 0, parent, null, 0, null),
        )
    }

    private fun transaction(
        id: String,
        account: String,
        amount: Long,
        date: Int,
        payee: String?,
        category: String?,
        transfer: String? = null,
        parentFlag: Boolean = false,
        parent: String? = null,
    ) = ActualTransaction(
        id = id, accountId = account, date = date, amountCents = amount,
        payeeId = payee, payeeName = null, categoryId = category, categoryName = null,
        notes = null, cleared = false, reconciled = false, transferId = transfer,
        isParent = parentFlag, parentId = parent, tombstone = false,
        sortOrder = date.toDouble(), importedPayee = null, scheduleId = null,
        transferAccountId = null,
    )

    private fun assertTransferPair(
        source: ActualTransaction,
        target: ActualTransaction,
        sourceAmount: Long,
        date: Int,
        targetDate: Int = date,
    ) {
        assertEquals(target.id, source.transferId)
        assertEquals(source.id, target.transferId)
        assertEquals(sourceAmount, source.amountCents)
        assertEquals(-sourceAmount, target.amountCents)
        assertEquals(date, source.date)
        assertEquals(targetDate, target.date)
        assertEquals("checking", source.accountId)
        assertEquals("savings", target.accountId)
        assertEquals(target.accountId, source.transferAccountId)
        assertEquals(source.accountId, target.transferAccountId)
        assertNull(source.categoryId)
        assertNull(target.categoryId)
    }
}
