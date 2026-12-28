package com.azimulkabir.actua.data.budget

import android.content.ContentValues
import android.database.Cursor
import android.database.DatabaseErrorHandler
import android.database.DatabaseUtils
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import com.azimulkabir.actua.data.budget.model.ActualAccount
import com.azimulkabir.actua.data.budget.model.ActualAccountGroup
import com.azimulkabir.actua.data.budget.model.ActualAccountType
import com.azimulkabir.actua.data.budget.model.ActualCategory
import com.azimulkabir.actua.data.budget.model.ActualCategoryGroup
import com.azimulkabir.actua.data.budget.model.ActualCleanupGroup
import com.azimulkabir.actua.data.budget.model.ActualPayee
import com.azimulkabir.actua.data.budget.model.ActualTransaction
import com.azimulkabir.actua.model.DrillDownDirection
import com.azimulkabir.actua.model.DrillDownQuery
import com.azimulkabir.actua.model.TransactionStatusFilter
import com.azimulkabir.actua.data.budget.model.ActualBudgetMonth
import com.azimulkabir.actua.data.budget.model.ActualCategoryBudget
import com.azimulkabir.actua.data.budget.model.ActualIncomeBudget
import com.azimulkabir.actua.data.budget.model.ActualManagedPayee
import com.azimulkabir.actua.data.sync.CrdtMessage
import com.azimulkabir.actua.data.sync.CrdtValue
import com.azimulkabir.actua.data.sync.HlcTimestamp
import com.azimulkabir.actua.data.rules.CategoryLearning
import com.azimulkabir.actua.data.rules.Rule
import com.azimulkabir.actua.data.location.Coordinates
import com.azimulkabir.actua.data.location.LocationUtils
import com.azimulkabir.actua.data.location.NearbyPayee
import com.azimulkabir.actua.data.location.PayeeLocation
import com.azimulkabir.actua.data.reports.DashboardPageRow
import com.azimulkabir.actua.data.reports.DashboardWidgetRow
import com.azimulkabir.actua.data.rules.RuleContext
import com.azimulkabir.actua.data.schedules.ActualSchedule
import com.azimulkabir.actua.data.schedules.ActualScheduleSummary
import com.azimulkabir.actua.data.schedules.DayDate
import com.azimulkabir.actua.data.schedules.ScheduleConditions
import com.azimulkabir.actua.data.schedules.ScheduleDateCondition
import com.azimulkabir.actua.data.schedules.ScheduledAmount
import com.azimulkabir.actua.data.schedules.ScheduleAmountOp
import com.azimulkabir.actua.data.schedules.ScheduleStatusCalculator
import com.azimulkabir.actua.data.schedules.ScheduleDiscovery
import org.json.JSONArray
import com.azimulkabir.actua.data.sync.MerkleTree
import com.azimulkabir.actua.data.sync.MerkleJson
import com.azimulkabir.actua.data.sync.MerkleNode
import com.azimulkabir.actua.data.sync.MurmurHash3
import org.json.JSONObject
import com.azimulkabir.actua.model.CreditCardConfig
import com.azimulkabir.actua.model.CreditCardCycle
import com.azimulkabir.actua.model.LoanConfig
import com.azimulkabir.actua.model.paymentDue
import java.io.Closeable
import java.io.File
import java.time.LocalDate

/** A thin boundary around an Actual budget's own db.sqlite file. */
class ActualBudgetDatabase private constructor(
    private val database: SQLiteDatabase,
    internal val fileIdentity: Pair<Long, Long>,
) : Closeable {
    // A log-derived baseline, never loaded from messages_clock. Access only under this
    // wrapper's monitor and a SQLite write transaction (including the data_version read).
    private data class LocalMerkle(val tree: MerkleTree, val dataVersion: Long)
    private var localMerkle: LocalMerkle? = null
    private var transactionFailed = false
    private var localWriteDepth = 0
    private var batchDepth = 0
    private val batchInserted = mutableListOf<CrdtMessage>()

    data class BankSyncAccount(
        val id: String,
        val name: String,
        val externalId: String,
        val source: String,
        val closed: Boolean,
        val requisitionId: String? = null,
        val status: String? = null,
        val lastSync: String? = null,
    )

    /** A local row [fuzzyMatchCandidates] considers reconciling an imported bank row into. */
    data class FuzzyMatchCandidate(
        val id: String,
        val date: Int,
        val payeeId: String?,
        val reconciled: Boolean,
        /** The bank id this row was already imported under, or null for a manually entered row. */
        val financialId: String? = null,
        /** Whether the bank had already posted it. */
        val cleared: Boolean = false,
        /** The bank row it was imported from, or null. */
        val rawSyncedData: String? = null,
    )

    override fun close() = database.close()

    internal val schemaVersion: Int
        get() = database.rawQuery("PRAGMA schema_version", null).use { it.moveToFirst(); it.getInt(0) }


    /** First-use readiness for editing, formerly checked implicitly by the migration transaction. */
    internal fun verifyWritable() {
        database.beginTransaction()
        try {
            // Acquiring the writer is sufficient; never modify the budget to test it.
        } finally {
            database.endTransaction()
        }
    }

    /** Live accounts and their Actual-compatible, split-aware balances. */
    @Synchronized
    fun fetchAccounts(): List<ActualAccount> {
        data class Balances(val total: Long, val cleared: Long, val reconciled: Long)
        val balances = mutableMapOf<String, Balances>()
        database.rawQuery(
            """
                SELECT t.acct, COALESCE(SUM(t.amount), 0),
                       COALESCE(SUM(CASE WHEN t.cleared = 1 THEN t.amount ELSE 0 END), 0),
                       COALESCE(SUM(CASE WHEN t.reconciled = 1 THEN t.amount ELSE 0 END), 0)
                FROM transactions t
                LEFT JOIN transactions p ON p.id = t.parent_id
                WHERE t.acct IS NOT NULL AND t.date IS NOT NULL
                  AND (t.tombstone = 0 OR t.tombstone IS NULL)
                  AND (t.isChild = 0 OR t.isChild IS NULL OR
                       (p.id IS NOT NULL AND (p.tombstone = 0 OR p.tombstone IS NULL)))
                  AND (t.isParent = 0 OR t.isParent IS NULL)
                GROUP BY t.acct
            """.trimIndent(), null,
        ).use { cursor ->
            while (cursor.moveToNext()) balances[cursor.getString(0)] =
                Balances(cursor.getLong(1), cursor.getLong(2), cursor.getLong(3))
        }

        val result = mutableListOf<ActualAccount>()
        val accountColumns = columns("accounts")
        val lastReconciled = if ("last_reconciled" in accountColumns) "last_reconciled" else "NULL"
        val balanceCurrent = if ("balance_current" in accountColumns) "balance_current" else "NULL"
        database.rawQuery(
            """
                SELECT id, name, type, offbudget, closed, sort_order, account_group_id, $lastReconciled,
                       $balanceCurrent
                FROM accounts
                WHERE tombstone = 0 OR tombstone IS NULL
                ORDER BY sort_order ASC
            """.trimIndent(), null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getString(0)
                result += ActualAccount(
                    id = id,
                    name = cursor.stringOrNull(1) ?: "Unknown",
                    type = ActualAccountType.fromDatabase(cursor.stringOrNull(2)),
                    offBudget = cursor.intOrZero(3) == 1,
                    closed = cursor.intOrZero(4) == 1,
                    sortOrder = cursor.doubleOrZero(5),
                    balanceCents = balances[id]?.total ?: 0,
                    clearedCents = balances[id]?.cleared ?: 0,
                    unclearedCents = (balances[id]?.total ?: 0) - (balances[id]?.cleared ?: 0),
                    reconciledCents = balances[id]?.reconciled ?: 0,
                    groupId = cursor.stringOrNull(6),
                    lastReconciled = cursor.stringOrNull(7),
                    balanceCurrentCents = if (cursor.isNull(8)) null else cursor.getLong(8),
                )
            }
        }
        return result
    }

    /**
     * The counts behind the supporter greeting, from one aggregate so no transaction is loaded. [count] is what
     * the transaction list shows (live rows, a split once, a transfer once per side), to tell an empty budget.
     * [added] counts
     * the rows dated from [fromDay] to [toDay], both Actual yyyyMMdd day integers.
     */
    @Synchronized
    fun fetchGreetingStats(fromDay: Int, toDay: Int): GreetingStats = database.rawQuery(
        """
            SELECT
              SUM(CASE WHEN t.isChild = 0 OR t.isChild IS NULL THEN 1 ELSE 0 END),
              SUM(CASE WHEN (t.isChild = 0 OR t.isChild IS NULL) AND t.date BETWEEN ? AND ? THEN 1 ELSE 0 END)
            FROM transactions t
            JOIN accounts a ON a.id = t.acct AND (a.tombstone = 0 OR a.tombstone IS NULL)
            WHERE t.date IS NOT NULL AND (t.tombstone = 0 OR t.tombstone IS NULL)
        """.trimIndent(), arrayOf(fromDay.toString(), toDay.toString()),
    ).use { cursor ->
        if (cursor.moveToFirst()) GreetingStats(cursor.getInt(0), cursor.getInt(1))
        else GreetingStats(0, 0)
    }

    data class GreetingStats(val count: Int, val added: Int)

    /** Actual's experimental `account_groups`: user-defined account containers, present only when the feature is enabled server-side. */
    @Synchronized
    fun fetchAccountGroups(): List<ActualAccountGroup> {
        if (!hasTable("account_groups")) return emptyList()
        return database.rawQuery(
            """SELECT id, name, sort_order FROM account_groups
                WHERE tombstone = 0 OR tombstone IS NULL ORDER BY sort_order ASC""",
            null,
        ).use { cursor ->
            val rows = mutableListOf<ActualAccountGroup>()
            while (cursor.moveToNext()) rows += ActualAccountGroup(
                id = cursor.getString(0),
                name = cursor.stringOrNull(1) ?: "Unknown",
                sortOrder = cursor.doubleOrZero(2),
            )
            rows
        }
    }

    /**
     * A GoCardless requisition lives where Actual keeps it: `banks.bank_id` of the row `accounts.bank`
     * points to. Accounts linked by earlier Actua versions may still carry the requisition in the
     * local-only `gocardless_requisition_id` column, which is read as a fallback.
     */
    @Synchronized
    fun fetchBankSyncAccounts(): List<BankSyncAccount> {
        val accountColumns = columns("accounts")
        val bankJoin = "bank" in accountColumns && hasTable("banks")
        val requisition = listOfNotNull(
            "b.bank_id".takeIf { bankJoin },
            "a.gocardless_requisition_id".takeIf { "gocardless_requisition_id" in accountColumns },
        ).let { if (it.isEmpty()) "NULL" else "COALESCE(${it.joinToString()}, NULL)" }
        val join = if (bankJoin) "LEFT JOIN banks b ON b.id = a.bank AND (b.tombstone = 0 OR b.tombstone IS NULL)" else ""
        return database.rawQuery(
            """SELECT a.id, a.name, a.account_id, a.account_sync_source, a.closed, $requisition,
                      a.bank_sync_status, a.last_sync FROM accounts a $join
                WHERE a.account_id IS NOT NULL AND a.account_id != ''
                  AND a.account_sync_source IS NOT NULL AND a.account_sync_source != ''
                  AND (a.tombstone = 0 OR a.tombstone IS NULL)""",
            null,
        ).use { cursor -> buildList {
            while (cursor.moveToNext()) add(BankSyncAccount(
                id = cursor.getString(0),
                name = cursor.stringOrNull(1) ?: "Account",
                externalId = cursor.getString(2),
                source = cursor.getString(3),
                closed = cursor.intOrZero(4) == 1,
                requisitionId = cursor.stringOrNull(5),
                status = cursor.stringOrNull(6),
                lastSync = cursor.stringOrNull(7),
            ))
        } }
    }

    /** The live `banks` row Actual uses for this provider connection id (a GoCardless requisition). */
    @Synchronized
    /**
     * Actual's `findOrCreateBank` lookup: a live `banks` row with this `bank_id` and the same
     * `name`, compared with `IS` so a null bank id or name matches a null.
     */
    fun findBankId(bankId: String?, name: String?): String? {
        if (!hasTable("banks")) return null
        // rawQuery can't bind null, so a null side is written as `IS NULL`.
        val idClause = if (bankId == null) "bank_id IS NULL" else "bank_id = ?"
        val nameClause = if (name == null) "name IS NULL" else "name = ?"
        return database.rawQuery(
            """SELECT id FROM banks WHERE $idClause AND $nameClause AND (tombstone = 0 OR tombstone IS NULL)
                ORDER BY id LIMIT 1""",
            listOfNotNull(bankId, name).toTypedArray(),
        ).use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
    }

    /**
     * What Actual's `closeAccount` reads before choosing to delete, force-delete or close: the
     * account's live transactions (Actual's `v_transactions`, so parents and children, minus rows
     * under a deleted split parent) with their transfer links, the account's transfer payee, and
     * which bank-link columns are set. Null when the account is missing or deleted.
     */
    @Synchronized
    fun fetchAccountCloseState(accountId: String): AccountCloseState? {
        val accountColumns = columns("accounts")
        val linkColumns = listOf("account_id", "bank", "account_sync_source").filter { it in accountColumns }
        val selectLinks = linkColumns.joinToString("") { ", $it" }
        val linked = database.rawQuery(
            "SELECT id$selectLinks FROM accounts WHERE id = ? AND (tombstone = 0 OR tombstone IS NULL)",
            arrayOf(accountId),
        ).use { cursor ->
            if (!cursor.moveToFirst()) return null
            linkColumns.indices.any { !cursor.stringOrNull(it + 1).isNullOrEmpty() }
        }
        val transactions = database.rawQuery(
            """SELECT t.id, t.transferred_id FROM transactions t
                LEFT JOIN transactions p ON p.id = t.parent_id
                WHERE t.acct = ? AND (t.tombstone = 0 OR t.tombstone IS NULL)
                  AND (t.isChild = 0 OR t.isChild IS NULL OR
                       (p.id IS NOT NULL AND (p.tombstone = 0 OR p.tombstone IS NULL)))
                ORDER BY t.id""",
            arrayOf(accountId),
        ).use { cursor -> buildList {
            while (cursor.moveToNext()) add(AccountCloseState.Row(cursor.getString(0), cursor.stringOrNull(1)))
        } }
        return AccountCloseState(
            transactions = transactions,
            transferPayeeId = transferPayeeId(accountId),
            balanceColumns = listOf("balance_current", "balance_available", "balance_limit").filter { it in accountColumns },
            bankLinked = linked,
        )
    }

    /** What Actual's `unlinkAccount` reads: the account's `bank` row id, sync source and balance columns. */
    data class BankLink(val bankRowId: String?, val source: String?, val balanceColumns: List<String>)

    @Synchronized
    fun fetchBankLink(accountId: String): BankLink? {
        val accountColumns = columns("accounts")
        if ("bank" !in accountColumns || "account_sync_source" !in accountColumns) return null
        return database.rawQuery(
            "SELECT bank, account_sync_source FROM accounts WHERE id = ?", arrayOf(accountId),
        ).use { cursor ->
            if (!cursor.moveToFirst()) return null
            BankLink(
                cursor.stringOrNull(0), cursor.stringOrNull(1),
                listOf("balance_current", "balance_available", "balance_limit").filter { it in accountColumns },
            )
        }
    }

    /**
     * The GoCardless requisition behind [bankRowId] when no account points at that `banks` row any
     * more (Actual's `SELECT COUNT(*) FROM accounts WHERE bank = ?`), else null.
     */
    @Synchronized
    fun unusedBankRequisition(bankRowId: String): String? {
        if (!hasTable("banks")) return null
        val used = database.rawQuery("SELECT COUNT(*) FROM accounts WHERE bank = ?", arrayOf(bankRowId)).use { cursor ->
            cursor.moveToFirst() && cursor.getInt(0) > 0
        }
        if (used) return null
        return database.rawQuery("SELECT bank_id FROM banks WHERE id = ?", arrayOf(bankRowId)).use { cursor ->
            if (cursor.moveToFirst()) cursor.stringOrNull(0) else null
        }
    }

    /** Groschen only: every payee that stands for an account (choosing one makes a transfer). */
    @Synchronized
    fun fetchTransferPayeeIds(): Set<String> = database.rawQuery(
        "SELECT id FROM payees WHERE transfer_acct IS NOT NULL", null,
    ).use { cursor -> buildSet { while (cursor.moveToNext()) add(cursor.getString(0)) } }

    /** Actual's `SELECT id FROM payees WHERE transfer_acct = ?`, preferring a live payee. */
    @Synchronized
    fun transferPayeeId(accountId: String): String? = database.rawQuery(
        """SELECT id FROM payees WHERE transfer_acct = ?
            ORDER BY CASE WHEN tombstone = 0 OR tombstone IS NULL THEN 0 ELSE 1 END, id LIMIT 1""",
        arrayOf(accountId),
    ).use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }

    data class AccountCloseState(
        val transactions: List<Row>,
        val transferPayeeId: String?,
        val balanceColumns: List<String>,
        val bankLinked: Boolean,
    ) {
        data class Row(val id: String, val transferId: String?)
    }

    @Synchronized
    fun oldestTransactionDate(accountId: String, onOrBefore: Int = Int.MAX_VALUE): Int? = database.rawQuery(
        """SELECT MIN(date) FROM transactions WHERE acct = ? AND date IS NOT NULL AND date <= ?
            AND (tombstone = 0 OR tombstone IS NULL)""",
        arrayOf(accountId, onOrBefore.toString()),
    ).use { cursor ->
        if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getInt(0) else null
    }

    /**
     * Rows in [accountId] whose `financial_id` is one of [ids], by financial id: the live row's id,
     * or null when only deleted rows carry that id. Actual's exact `imported_id` match (#1001).
     */
    @Synchronized
    fun financialIdRows(accountId: String, ids: Set<String>): Map<String, String?> {
        if (ids.isEmpty()) return emptyMap()
        val placeholders = ids.joinToString(",") { "?" }
        val result = mutableMapOf<String, String?>()
        database.rawQuery(
            """SELECT financial_id, id, tombstone FROM transactions
                WHERE acct = ? AND financial_id IN ($placeholders)
                ORDER BY (tombstone = 0 OR tombstone IS NULL) DESC, sort_order DESC""",
            (listOf(accountId) + ids).toTypedArray(),
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val financialId = cursor.stringOrNull(0) ?: continue
                if (financialId in result) continue
                result[financialId] = cursor.getString(1).takeIf { cursor.intOrZero(2) == 0 }
            }
        }
        return result
    }

    /**
     * Candidate rows a bank-sync import might reconcile with: same account/amount within the
     * caller's date window, whether or not they already carry a `financial_id`. Mirrors the
     * dataset upstream Actual's fuzzy matcher queries for bank-sync accounts, which turn off
     * `strictIdChecking` because providers can send a new id for the same transaction.
     */
    @Synchronized
    fun fuzzyMatchCandidates(accountId: String, amountCents: Long, dateFrom: Int, dateTo: Int): List<FuzzyMatchCandidate> =
        database.rawQuery(
            """SELECT t.id, t.date, COALESCE(pm.targetId, t.description), t.reconciled, t.financial_id,
                    t.cleared, t.raw_synced_data
                FROM transactions t LEFT JOIN payee_mapping pm ON pm.id = t.description
                WHERE t.acct = ? AND (t.tombstone = 0 OR t.tombstone IS NULL)
                  AND t.amount = ? AND t.date >= ? AND t.date <= ?""",
            arrayOf(accountId, amountCents.toString(), dateFrom.toString(), dateTo.toString()),
        ).use { cursor -> buildList {
            while (cursor.moveToNext()) add(FuzzyMatchCandidate(
                id = cursor.getString(0),
                date = cursor.getInt(1),
                payeeId = cursor.stringOrNull(2),
                reconciled = cursor.getInt(3) == 1,
                financialId = cursor.stringOrNull(4),
                cleared = cursor.intOrZero(5) == 1,
                rawSyncedData = cursor.stringOrNull(6),
            ))
        } }

    @Synchronized
    fun fetchNote(id: String): String {
        if (!hasTable("notes")) return ""
        return database.rawQuery("SELECT note FROM notes WHERE id = ?", arrayOf(id)).use { cursor ->
            if (cursor.moveToFirst()) cursor.stringOrNull(0).orEmpty() else ""
        }
    }

    /**
     * Batched [fetchNote]: a single query (and a single `hasTable` check) instead of one query
     * per id. Callers that need notes for many categories/accounts at once — e.g. building the
     * whole budget for a month — should use this rather than calling [fetchNote] in a loop,
     * which was previously N+1 round-trips run synchronously during Compose composition.
     */
    @Synchronized
    fun fetchNotes(ids: Collection<String>): Map<String, String> {
        if (ids.isEmpty() || !hasTable("notes")) return emptyMap()
        val placeholders = ids.joinToString(",") { "?" }
        return database.rawQuery(
            "SELECT id, note FROM notes WHERE id IN ($placeholders)",
            ids.toTypedArray(),
        ).use { cursor ->
            val result = mutableMapOf<String, String>()
            while (cursor.moveToNext()) {
                result[cursor.getString(0)] = cursor.stringOrNull(1).orEmpty()
            }
            result
        }
    }

    /**
     * Accounts whose register hides reconciled transactions, from Actual's synced per-account
     * `hide-reconciled-<accountId>` preference (stored as the string "true"/"false").
     */
    @Synchronized
    fun fetchHideReconciledAccountIds(): Set<String> {
        if (!hasTable("preferences")) return emptySet()
        val prefix = HIDE_RECONCILED_PREFERENCE_PREFIX
        return database.rawQuery(
            "SELECT id FROM preferences WHERE id LIKE ? AND value = 'true'",
            arrayOf("$prefix%"),
        ).use { cursor ->
            buildSet { while (cursor.moveToNext()) cursor.stringOrNull(0)?.let { add(it.removePrefix(prefix)) } }
        }
    }

    /** Actual's synced `dateFormat` preference, which search reads typed dates with. */
    @Synchronized
    fun fetchDateFormat(): String? {
        if (!hasTable("preferences")) return null
        return database.rawQuery("SELECT value FROM preferences WHERE id = 'dateFormat'", null)
            .use { if (it.moveToFirst()) it.stringOrNull(0) else null }
    }

    /** Top-level provider fields in an account's 20 most recent downloaded rows, for choosing field mappings. */
    @Synchronized
    fun syncedFieldNames(accountId: String): List<String> {
        return database.rawQuery(
            "SELECT raw_synced_data FROM transactions WHERE acct = ? AND tombstone = 0 AND raw_synced_data IS NOT NULL " +
                "ORDER BY date DESC LIMIT 20", arrayOf(accountId),
        ).use { cursor ->
            val names = sortedSetOf<String>()
            while (cursor.moveToNext()) {
                val raw = runCatching { org.json.JSONObject(cursor.getString(0)) }.getOrNull() ?: continue
                raw.keys().forEach { names += it }
            }
            names.toList()
        }
    }

    /** The synced preferences among [ids] that have a row, keyed by id. */
    @Synchronized
    fun fetchPreferences(ids: Collection<String>): Map<String, String?> {
        if (ids.isEmpty() || !hasTable("preferences")) return emptyMap()
        val placeholders = ids.joinToString(",") { "?" }
        return database.rawQuery(
            "SELECT id, value FROM preferences WHERE id IN ($placeholders)", ids.toTypedArray(),
        ).use { cursor ->
            buildMap { while (cursor.moveToNext()) put(cursor.getString(0), cursor.stringOrNull(1)) }
        }
    }

    /** Every synced preference whose id starts with [prefix], id → value; rows without a value are left out. */
    @Synchronized
    fun fetchPreferencesWithPrefix(prefix: String): Map<String, String> {
        if (!hasTable("preferences")) return emptyMap()
        // substr, not LIKE: a prefix may hold `_` or `%`.
        return database.rawQuery(
            "SELECT id, value FROM preferences WHERE substr(id, 1, ?) = ? AND value IS NOT NULL", arrayOf(prefix.length.toString(), prefix),
        ).use { cursor -> buildMap { while (cursor.moveToNext()) cursor.stringOrNull(1)?.let { put(cursor.getString(0), it) } } }
    }

    /**
     * The `tags` row named [tag], deleted or not. Actual's `tags.tag` is UNIQUE and deleting only
     * tombstones the row, so a name has at most one row for its whole history.
     */
    @Synchronized
    fun fetchTagRowByName(tag: String): TagRow? {
        if (!hasTable("tags")) return null
        val tombstone = if ("tombstone" in columns("tags")) "COALESCE(tombstone, 0)" else "0"
        return database.rawQuery("SELECT id, $tombstone FROM tags WHERE tag = ?", arrayOf(tag)).use { cursor ->
            if (cursor.moveToFirst()) TagRow(cursor.getString(0), deleted = cursor.getInt(1) == 1) else null
        }
    }

    data class TagRow(val id: String, val deleted: Boolean)

    /**
     * Actual's `findTags`: id and notes of every live `transactions` row whose notes have a `#`,
     * split lines included.
     */
    @Synchronized
    fun fetchNotesWithHashes(): List<Pair<String, String>> {
        if (!hasTable("transactions")) return emptyList()
        return database.rawQuery(
            "SELECT id, notes FROM transactions WHERE COALESCE(tombstone, 0) = 0 AND notes LIKE ?",
            arrayOf("%#%"),
        ).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.getString(0) to cursor.getString(1)) } }
    }

    /** Actual's synced `defaultCurrencyCode` preference, or null when unset. */
    @Synchronized
    fun defaultCurrencyCode(): String? {
        if (!hasTable("preferences")) return null
        return database.rawQuery(
            "SELECT value FROM preferences WHERE id = 'defaultCurrencyCode'", null,
        ).use { if (it.moveToFirst()) it.stringOrNull(0) else null }
    }

    /** Actual's synced `hideFraction` preference: budget templates round to whole units. */
    @Synchronized
    fun hideFraction(): Boolean {
        if (!hasTable("preferences")) return false
        return database.rawQuery(
            "SELECT value FROM preferences WHERE id = 'hideFraction'", null,
        ).use { it.moveToFirst() && it.stringOrNull(0) == "true" }
    }

    /**
     * The active budget type: `"envelope"` (zero-based) or `"tracking"` (report-based).
     *
     * Reads the synced `preferences.budgetType` value. Returns `"tracking"` when the stored
     * value is `"tracking"` or the legacy `"report"`; returns `"envelope"` otherwise.
     * This mirrors the logic in [budgetTable] but surfaces a user-readable label.
     */
    @Synchronized
    fun fetchBudgetType(): String {
        if (!hasTable("preferences")) return BUDGET_TYPE_ENVELOPE
        val value = database.rawQuery(
            "SELECT value FROM preferences WHERE id = 'budgetType'", null,
        ).use { if (it.moveToFirst()) it.stringOrNull(0) else null }
        return if (value in setOf("tracking", "report")) BUDGET_TYPE_TRACKING else BUDGET_TYPE_ENVELOPE
    }

    /** Actual's synced `upcomingScheduledTransactionLength` preference: the default schedule upcoming window. */
    @Synchronized
    fun upcomingScheduledTransactionLength(): String? {
        if (!hasTable("preferences")) return null
        return database.rawQuery(
            "SELECT value FROM preferences WHERE id = 'upcomingScheduledTransactionLength'", null,
        ).use { if (it.moveToFirst()) it.stringOrNull(0) else null }
    }

    /** Actual's synced `sync-transfer-date` preference: a transfer date edit moves the other leg too. */
    @Synchronized
    fun syncTransferDate(): Boolean {
        if (!hasTable("preferences")) return false
        return database.rawQuery(
            "SELECT value FROM preferences WHERE id = 'sync-transfer-date'", null,
        ).use { it.moveToFirst() && it.stringOrNull(0) == "true" }
    }

    /** Actuali's cross-platform card metadata stored in Actual's synced preferences table. */
    @Synchronized
    fun fetchCreditCardConfigs(): Map<String, CreditCardConfig> {
        if (!hasTable("preferences")) return emptyMap()
        val prefix = CREDIT_CARD_PREFERENCE_PREFIX
        val result = linkedMapOf<String, CreditCardConfig>()
        database.rawQuery(
            "SELECT id, value FROM preferences WHERE id LIKE ? AND value IS NOT NULL",
            arrayOf("$prefix%"),
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.stringOrNull(0) ?: continue
                val value = cursor.stringOrNull(1) ?: continue
                runCatching {
                    val json = JSONObject(value)
                    val day = json.getInt("statementDay")
                    val offset = json.optInt("dueOffsetDays", CreditCardCycle.DEFAULT_DUE_OFFSET_DAYS)
                    val dueDay = if (json.has("dueDay") && !json.isNull("dueDay")) {
                        json.getInt("dueDay").also { require(it in 1..31) }
                    } else null
                    val limit = if (json.has("limit") && !json.isNull("limit")) json.getLong("limit") else null
                    // Another client can sync a statement day or offset the cycle rejects;
                    // skip that card here rather than throw later while building it.
                    CreditCardConfig(day, offset, limit, dueDay)
                        .also { CreditCardCycle(it.statementDay, it.paymentDue) }
                }.getOrNull()?.let { result[id.removePrefix(prefix)] = it }
            }
        }
        return result
    }

    /** Actuali's cross-platform loan terms stored in Actual's synced preferences table. */
    @Synchronized
    fun fetchLoanConfigs(): Map<String, LoanConfig> {
        if (!hasTable("preferences")) return emptyMap()
        val prefix = LOAN_PREFERENCE_PREFIX
        val result = linkedMapOf<String, LoanConfig>()
        database.rawQuery(
            "SELECT id, value FROM preferences WHERE id LIKE ? AND value IS NOT NULL",
            arrayOf("$prefix%"),
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.stringOrNull(0) ?: continue
                val value = cursor.stringOrNull(1) ?: continue
                // A config another client synced with unusable terms is skipped, not thrown.
                runCatching { parseLoanConfig(value) }.getOrNull()?.let { result[id.removePrefix(prefix)] = it }
            }
        }
        return result
    }

    /**
     * Everything ever paid into [accountId], in cents. On a loan the money only moves one way:
     * payments arrive as inflows while the opening balance and the lender's charges are outflows,
     * so the inflows are the total paid. Split parents are skipped in favour of their children.
     */
    @Synchronized
    fun fetchTotalPaidInto(accountId: String): Long = database.rawQuery(
        """
            SELECT COALESCE(SUM(amount), 0) FROM transactions
            WHERE acct = ? AND (tombstone = 0 OR tombstone IS NULL)
              AND (isParent = 0 OR isParent IS NULL) AND amount > 0
        """.trimIndent(), arrayOf(accountId),
    ).use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else 0L }

    /** Positive total of charges/debits in an inclusive billing-cycle window. */
    @Synchronized
    fun fetchAccountSpend(accountId: String, fromDate: Int, toDate: Int): Long = database.rawQuery(
        """
            SELECT COALESCE(SUM(CASE WHEN t.amount < 0 THEN -t.amount ELSE 0 END), 0)
            FROM transactions t
            LEFT JOIN transactions p ON p.id = t.parent_id
            WHERE t.acct = ? AND t.date >= ? AND t.date <= ?
              AND (t.tombstone = 0 OR t.tombstone IS NULL)
              AND (t.isChild = 0 OR t.isChild IS NULL OR
                   (p.id IS NOT NULL AND (p.tombstone = 0 OR p.tombstone IS NULL)))
              AND (t.isParent = 0 OR t.isParent IS NULL)
        """.trimIndent(), arrayOf(accountId, fromDate.toString(), toDate.toString()),
    ).use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else 0L }

    /** One statement to price for [fetchCreditCardStatementDues]. */
    data class StatementDueRequest(
        val accountId: String,
        val statementDate: DayDate,
        val dueDate: DayDate,
        val liveBalanceCents: Long,
    )

    /**
     * Statement balance, payments since the statement closed, and remaining due for each
     * request, grouped by account in request order.
     */
    @Synchronized
    fun fetchCreditCardStatementDues(
        requests: List<StatementDueRequest>,
        through: DayDate? = null,
        ignorePendingCredits: Boolean = false,
    ): Map<String, List<CreditCardCycle.StatementDue>> {
        val result = linkedMapOf<String, MutableList<CreditCardCycle.StatementDue>>()
        for (request in requests) {
            val statementDate = request.statementDate.yyyymmdd.toString()
            val (statementRawBalance, paymentsSince) = database.rawQuery(
                """
                    SELECT
                        COALESCE(SUM(CASE WHEN t.date <= ? THEN t.amount ELSE 0 END), 0),
                        COALESCE(SUM(CASE WHEN t.date > ? AND t.amount > 0 THEN t.amount ELSE 0 END), 0)
                    FROM transactions t
                    LEFT JOIN transactions p ON p.id = t.parent_id
                    WHERE t.acct = ? AND t.date IS NOT NULL AND t.date <= ?
                      AND (? = '0' OR t.amount <= 0 OR
                           (NOT (COALESCE(t.pending, 0) = 1 AND COALESCE(t.cleared, 0) = 0)
                            AND NOT (COALESCE(p.pending, 0) = 1 AND COALESCE(p.cleared, 0) = 0)))
                      AND (t.tombstone = 0 OR t.tombstone IS NULL)
                      AND (t.isChild = 0 OR t.isChild IS NULL OR
                           (p.id IS NOT NULL AND (p.tombstone = 0 OR p.tombstone IS NULL)))
                      AND (t.isParent = 0 OR t.isParent IS NULL)
                """.trimIndent(),
                arrayOf(statementDate, statementDate, request.accountId, (through?.yyyymmdd ?: Int.MAX_VALUE).toString(), if (ignorePendingCredits) "1" else "0"),
            ).use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) to cursor.getLong(1) else 0L to 0L }
            result.getOrPut(request.accountId) { mutableListOf() } += CreditCardCycle.calculateStatementDue(
                statementRawBalance, paymentsSince, request.liveBalanceCents, request.dueDate,
            )
        }
        return result
    }

    /** Statement records for the given closed cycles on a credit card account, newest first;
     * cycles with no recorded transactions and zero statement balance are excluded. */
    @Synchronized
    fun fetchRecentStatements(
        accountId: String, cycles: List<CreditCardCycle.StatementCycle>, liveBalanceCents: Long,
    ): List<CreditCardCycle.StatementRecord> {
        val records = mutableListOf<CreditCardCycle.StatementRecord>()
        for (cycle in cycles) {
            val (statementRawBalance, paymentsSince, totalSpend, transactionCount) = database.rawQuery(
                """
                    SELECT
                        COALESCE(SUM(CASE WHEN t.date <= ? THEN t.amount ELSE 0 END), 0),
                        COALESCE(SUM(CASE WHEN t.date > ? AND t.amount > 0 THEN t.amount ELSE 0 END), 0),
                        COALESCE(SUM(CASE WHEN t.date >= ? AND t.date <= ? AND t.amount < 0 THEN -t.amount ELSE 0 END), 0),
                        COUNT(CASE WHEN t.date >= ? AND t.date <= ? THEN 1 ELSE NULL END)
                    FROM transactions t
                    LEFT JOIN transactions p ON p.id = t.parent_id
                    WHERE t.acct = ? AND t.date IS NOT NULL
                      AND (t.tombstone = 0 OR t.tombstone IS NULL)
                      AND (t.isChild = 0 OR t.isChild IS NULL OR
                           (p.id IS NOT NULL AND (p.tombstone = 0 OR p.tombstone IS NULL)))
                      AND (t.isParent = 0 OR t.isParent IS NULL)
                """.trimIndent(),
                arrayOf(
                    cycle.end.yyyymmdd.toString(), cycle.end.yyyymmdd.toString(),
                    cycle.start.yyyymmdd.toString(), cycle.end.yyyymmdd.toString(),
                    cycle.start.yyyymmdd.toString(), cycle.end.yyyymmdd.toString(),
                    accountId,
                ),
            ).use { cursor ->
                if (cursor.moveToFirst()) {
                    listOf(cursor.getLong(0), cursor.getLong(1), cursor.getLong(2), cursor.getLong(3))
                } else listOf(0L, 0L, 0L, 0L)
            }

            val due = CreditCardCycle.calculateStatementDue(statementRawBalance, paymentsSince, liveBalanceCents, cycle.dueDate)
            if (transactionCount > 0 || due.statementBalance > 0) {
                records += CreditCardCycle.StatementRecord(
                    startDate = cycle.start, endDate = cycle.end, dueDate = cycle.dueDate,
                    statementBalance = due.statementBalance, paymentsSince = due.paymentsSince,
                    remainingDue = due.remainingDue, totalSpend = totalSpend,
                )
            }
        }
        return records
    }

    @Synchronized
    fun fetchPayees(): List<ActualPayee> {
        val result = mutableListOf<ActualPayee>()
        database.rawQuery(
            """SELECT id, name, transfer_acct FROM payees
                WHERE tombstone = 0 OR tombstone IS NULL ORDER BY name COLLATE NOCASE ASC""",
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) result += ActualPayee(
                cursor.getString(0), cursor.stringOrNull(1) ?: "Unknown", cursor.stringOrNull(2),
            )
        }
        return result
    }

    /**
     * Upstream `getPayees`: live payees, transfer payees named after their live account (and hidden
     * when it's deleted), ordinary payees first, then by name. Older schemas without `favorite` /
     * `learn_categories` read the column defaults (0 / 1).
     */
    @Synchronized
    fun fetchManagedPayees(): List<ActualManagedPayee> {
        val payeeColumns = columns("payees")
        val favorite = if ("favorite" in payeeColumns) "COALESCE(p.favorite, 0)" else "0"
        val learn = if ("learn_categories" in payeeColumns) "COALESCE(p.learn_categories, 1)" else "1"
        val (ruleCounts, ruledIds) = payeeRuleUsage()
        val usedByTransactions = payeeIdsWithLiveTransactions()
        return database.rawQuery(
            """SELECT p.id, COALESCE(a.name, p.name), p.transfer_acct, $favorite, $learn
                FROM payees p
                LEFT JOIN accounts a ON p.transfer_acct = a.id AND (a.tombstone = 0 OR a.tombstone IS NULL)
                WHERE (p.tombstone = 0 OR p.tombstone IS NULL)
                  AND (p.transfer_acct IS NULL OR a.id IS NOT NULL)
                ORDER BY p.transfer_acct IS NULL DESC, COALESCE(a.name, p.name) COLLATE NOCASE""",
            null,
        ).use { cursor -> buildList {
            while (cursor.moveToNext()) {
                val id = cursor.getString(0)
                val transferAccountId = cursor.stringOrNull(2)
                add(ActualManagedPayee(
                    id = id,
                    name = cursor.stringOrNull(1).orEmpty(),
                    transferAccountId = transferAccountId,
                    favorite = cursor.intOrZero(3) == 1,
                    learnCategories = cursor.intOrZero(4) != 0,
                    ruleCount = ruleCounts[id] ?: 0,
                    unused = transferAccountId == null && id !in usedByTransactions && id !in ruledIds,
                ))
            }
        } }
    }

    /**
     * Rules per payee id, as upstream `payees-get-rule-counts` counts them (one per rule naming the
     * payee in a condition or `set` action, ids followed through `payee_mapping`, completed schedules'
     * rules skipped), plus every payee id any live rule names, completed or not, for the unused filter.
     */
    private fun payeeRuleUsage(): Pair<Map<String, Int>, Set<String>> {
        val completed = completedScheduleRuleIds()
        val counts = mutableMapOf<String, Int>()
        val named = mutableSetOf<String>()
        fetchRules().forEach { rule ->
            val ids = rule.referencedPayeeIds()
            named += ids
            if (rule.id !in completed) ids.forEach { counts[it] = (counts[it] ?: 0) + 1 }
        }
        return counts to named
    }

    /** Payee ids (through `payee_mapping`) with at least one alive transaction, as `v_transactions_internal_alive` counts. */
    private fun payeeIdsWithLiveTransactions(): Set<String> {
        if (!hasTable("payee_mapping")) return emptySet()
        return database.rawQuery(
            """SELECT DISTINCT pm.targetId
                FROM transactions t
                LEFT JOIN transactions parent ON t.isChild = 1 AND parent.id = t.parent_id
                JOIN payee_mapping pm ON pm.id = t.description
                WHERE (t.tombstone = 0 OR t.tombstone IS NULL)
                  AND t.date IS NOT NULL AND t.acct IS NOT NULL
                  AND (t.isChild = 0 OR t.isChild IS NULL OR
                       (t.parent_id IS NOT NULL AND parent.tombstone = 0))""",
            null,
        ).use { cursor -> buildSet { while (cursor.moveToNext()) cursor.stringOrNull(0)?.let(::add) } }
    }

    /** Live transactions per payee id (merged payees followed through `payee_mapping`), for cleanup impact previews. */
    @Synchronized
    fun payeeTransactionCounts(): Map<String, Int> {
        if (!hasTable("payee_mapping")) return emptyMap()
        return database.rawQuery(
            """SELECT pm.targetId, COUNT(*)
                FROM transactions t
                LEFT JOIN transactions parent ON t.isChild = 1 AND parent.id = t.parent_id
                JOIN payee_mapping pm ON pm.id = t.description
                WHERE (t.tombstone = 0 OR t.tombstone IS NULL)
                  AND t.date IS NOT NULL AND t.acct IS NOT NULL
                  AND (t.isChild = 0 OR t.isChild IS NULL OR
                       (t.parent_id IS NOT NULL AND parent.tombstone = 0))
                GROUP BY pm.targetId""",
            null,
        ).use { cursor -> buildMap { while (cursor.moveToNext()) cursor.stringOrNull(0)?.let { put(it, cursor.getInt(1)) } } }
    }

    /**
     * Upstream `getCommonPayees`: named live payees by how many alive transactions (split children
     * with a live parent) dated after [afterDate] use them, most used first, at most [limit].
     */
    @Synchronized
    fun fetchCommonPayeeNames(afterDate: Int, limit: Int = 10): List<String> {
        if (!hasTable("payee_mapping")) return emptyList()
        return database.rawQuery(
            """SELECT p.name, COUNT(*) AS c
                FROM transactions t
                LEFT JOIN transactions parent ON t.isChild = 1 AND parent.id = t.parent_id
                JOIN payee_mapping pm ON pm.id = t.description
                JOIN payees p ON p.id = pm.targetId
                WHERE (t.tombstone = 0 OR t.tombstone IS NULL)
                  AND t.date IS NOT NULL AND t.acct IS NOT NULL AND t.date > ?
                  AND (t.isChild = 0 OR t.isChild IS NULL OR
                       (t.parent_id IS NOT NULL AND parent.tombstone = 0))
                  AND LENGTH(p.name) > 0 AND (p.tombstone = 0 OR p.tombstone IS NULL)
                GROUP BY p.id
                ORDER BY c DESC, p.transfer_acct IS NULL DESC, p.name COLLATE NOCASE
                LIMIT ?""",
            arrayOf(afterDate.toString(), limit.toString()),
        ).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.getString(0)) } }
    }

    /**
     * Account ids of the latest [limit] live transactions of the ordinary payee named [payeeName]
     * (case-insensitive), newest first, skipping closed accounts and split children.
     */
    @Synchronized
    internal fun fetchRecentPayeeAccountIds(payeeName: String, limit: Int): List<String> {
        if (!hasTable("payee_mapping")) return emptyList()
        return database.rawQuery(
            """SELECT t.acct
                FROM transactions t
                JOIN payee_mapping pm ON pm.id = t.description
                JOIN payees p ON p.id = pm.targetId
                JOIN accounts a ON a.id = t.acct
                WHERE (t.tombstone = 0 OR t.tombstone IS NULL)
                  AND (t.isChild = 0 OR t.isChild IS NULL)
                  AND t.date IS NOT NULL AND t.acct IS NOT NULL
                  AND (p.tombstone = 0 OR p.tombstone IS NULL) AND p.transfer_acct IS NULL
                  AND p.name = ? COLLATE NOCASE
                  AND (a.tombstone = 0 OR a.tombstone IS NULL) AND (a.closed = 0 OR a.closed IS NULL)
                ORDER BY t.date DESC
                LIMIT ?""",
            arrayOf(payeeName.trim(), limit.toString()),
        ).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.getString(0)) } }
    }

    /** The most-used selectable category on this payee's recent on-budget transactions. */
    @Synchronized
    internal fun fetchMostUsedPayeeCategory(payeeId: String, fromDate: Int, toDate: Int): String? {
        if (!hasTable("payee_mapping") || !hasTable("category_mapping")) return null
        return database.rawQuery(
            """SELECT c.id
                FROM transactions t
                LEFT JOIN transactions parent ON t.isChild = 1 AND parent.id = t.parent_id
                LEFT JOIN payee_mapping pm ON pm.id = t.description
                LEFT JOIN category_mapping cm ON cm.id = t.category
                JOIN categories c ON c.id = COALESCE(cm.transferId, t.category)
                    AND COALESCE(c.tombstone, 0) = 0 AND COALESCE(c.hidden, 0) = 0
                JOIN category_groups g ON g.id = c.cat_group
                    AND COALESCE(g.tombstone, 0) = 0 AND COALESCE(g.hidden, 0) = 0
                JOIN accounts a ON a.id = t.acct
                    AND COALESCE(a.tombstone, 0) = 0 AND COALESCE(a.offbudget, 0) = 0
                WHERE COALESCE(pm.targetId, t.description) = ?
                  AND t.date BETWEEN ? AND ?
                  AND COALESCE(t.tombstone, 0) = 0 AND COALESCE(t.isParent, 0) = 0
                  AND (COALESCE(t.isChild, 0) = 0 OR (parent.id IS NOT NULL AND parent.tombstone = 0))
                  AND COALESCE(t.starting_balance_flag, 0) = 0 AND t.transferred_id IS NULL
                GROUP BY c.id
                ORDER BY COUNT(*) DESC, MAX(t.date) DESC, c.id
                LIMIT 1""",
            arrayOf(payeeId, fromDate.toString(), toDate.toString()),
        ).use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
    }

    /**
     * Upstream `UNICODE_LOWER(name) = lower(?)` (`createPayee`, `getPayeeByName`): case is folded
     * with full Unicode rules like JavaScript's `toLowerCase()`, so `CAFÉ` finds `Café`. SQLite's
     * `UPPER`/`LOWER` only fold ASCII and custom SQL functions need API 30, so live payees are
     * compared here; the first match in table order wins, as upstream's `first` does.
     */
    @Synchronized
    fun findPayeeByName(name: String): ActualPayee? {
        val wanted = PayeeNames.unicodeLower(name)
        return database.rawQuery(
            """SELECT id, name, transfer_acct FROM payees
                WHERE name IS NOT NULL AND (tombstone = 0 OR tombstone IS NULL)""",
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val candidate = cursor.getString(1)
                if (PayeeNames.unicodeLower(candidate) == wanted) {
                    return@use ActualPayee(cursor.getString(0), candidate, cursor.stringOrNull(2))
                }
            }
            null
        }
    }

    /** Complete, non-tombstoned rows only; partial CRDT rows remain safely invisible. */
    @Synchronized
    fun payeeLocationWritesSupported(): Boolean {
        val required = setOf("id", "payee_id", "latitude", "longitude", "created_at", "tombstone")
        if (!hasTable("payee_locations") || !hasTable("messages_crdt")) return false
        val locationColumns = mutableSetOf<String>()
        database.rawQuery("PRAGMA table_info(payee_locations)", null).use { cursor ->
            val name = cursor.getColumnIndexOrThrow("name")
            while (cursor.moveToNext()) locationColumns += cursor.getString(name)
        }
        val messageColumns = mutableSetOf<String>()
        database.rawQuery("PRAGMA table_info(messages_crdt)", null).use { cursor ->
            val name = cursor.getColumnIndexOrThrow("name")
            while (cursor.moveToNext()) messageColumns += cursor.getString(name)
        }
        return required.all(locationColumns::contains) &&
            setOf("timestamp", "dataset", "row", "column", "value").all(messageColumns::contains)
    }

    fun fetchPayeeLocations(payeeId: String? = null): List<PayeeLocation> {
        if (!hasTable("payee_locations")) return emptyList()
        val where = if (payeeId == null) "" else " AND payee_id = ?"
        return database.rawQuery(
            """SELECT id, payee_id, latitude, longitude, created_at, tombstone
                FROM payee_locations
                WHERE (tombstone = 0 OR tombstone IS NULL)
                  AND payee_id IS NOT NULL AND latitude IS NOT NULL
                  AND longitude IS NOT NULL AND created_at IS NOT NULL$where
                ORDER BY created_at DESC""",
            payeeId?.let { arrayOf(it) },
        ).use { cursor -> buildList {
            while (cursor.moveToNext()) {
                val latitude = cursor.getDouble(2)
                val longitude = cursor.getDouble(3)
                if (!LocationUtils.isValid(latitude, longitude)) continue
                add(PayeeLocation(cursor.getString(0), cursor.getString(1), latitude, longitude,
                    cursor.getLong(4), cursor.intOrZero(5) == 1))
            }
        } }
    }

    /** Closest saved location per ordinary payee, ranked within Actual's default radius. */
    @Synchronized
    fun fetchNearbyPayees(
        coordinates: Coordinates,
        maxDistanceMeters: Double = LocationUtils.DEFAULT_MAX_DISTANCE_METERS,
    ): List<NearbyPayee> {
        require(maxDistanceMeters.isFinite() && maxDistanceMeters > 0) { "Maximum distance must be positive" }
        val payees = fetchPayees().filter { it.transferAccountId == null }.associateBy(ActualPayee::id)
        return fetchPayeeLocations().mapNotNull { location ->
            val payee = payees[location.payeeId] ?: return@mapNotNull null
            val distance = LocationUtils.distanceMeters(
                coordinates, Coordinates(location.latitude, location.longitude),
            )
            if (distance <= maxDistanceMeters) NearbyPayee(payee, location, distance) else null
        }.groupBy { it.payee.id }
            .mapNotNull { (_, matches) -> matches.minByOrNull(NearbyPayee::distanceMeters) }
            .sortedBy(NearbyPayee::distanceMeters)
            .take(10)
    }

    @Synchronized
    fun fetchRules(): List<Rule> {
        if (!hasTable("rules")) return emptyList()
        val result = mutableListOf<Rule>()
        database.rawQuery(
            """SELECT id, stage, conditions_op, conditions, actions FROM rules
                WHERE tombstone = 0 OR tombstone IS NULL""", null,
        ).use { cursor ->
            while (cursor.moveToNext()) runCatching {
                Rule.parse(cursor.getString(0), cursor.stringOrNull(1), cursor.stringOrNull(2),
                    cursor.stringOrNull(3), cursor.stringOrNull(4))
            }.getOrNull()?.let(result::add)
        }
        val mappings = idMappings()
        return if (mappings.isEmpty()) result else result.map { it.withMappedIds(mappings) }
    }

    /** `payee_mapping` row ids whose `targetId` is one of [targetIds] (upstream merge re-points them). */
    @Synchronized
    fun payeeMappingsTargeting(targetIds: Collection<String>): List<String> {
        if (targetIds.isEmpty() || !hasTable("payee_mapping")) return emptyList()
        return targetIds.distinct().chunked(500).flatMap { batch ->
            database.rawQuery(
                "SELECT id FROM payee_mapping WHERE targetId IN (${batch.joinToString { "?" }})",
                batch.toTypedArray(),
            ).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.getString(0)) } }
        }
    }

    /** Synced `firstDayOfWeekIdx` preference (0 = Sunday … 6 = Saturday); Actual's default is 0. */
    @Synchronized
    fun firstDayOfWeekPreference(): Int {
        if (!hasTable("preferences")) return 0
        return database.rawQuery("SELECT value FROM preferences WHERE id = ?", arrayOf("firstDayOfWeekIdx"))
            .use { cursor -> if (cursor.moveToFirst()) cursor.stringOrNull(0) else null }
            ?.trim()?.toIntOrNull()?.takeIf { it in 0..6 } ?: 0
    }

    /** Synced `learn-categories` preference value, or null when unset (Actual's default is on). */
    @Synchronized
    fun learnCategoriesPreference(): String? {
        if (!hasTable("preferences")) return null
        return database.rawQuery(
            "SELECT value FROM preferences WHERE id = ?", arrayOf(CategoryLearning.PREFERENCE_ID),
        ).use { cursor -> if (cursor.moveToFirst()) cursor.stringOrNull(0) else null }
    }

    /**
     * Upstream `updateCategoryRules` register: non-parent `v_transactions` rows for [payeeIds] dated
     * [fromDate]..[toDate] in open accounts whose payee has `learn_categories = 1`, newest first.
     * Payee and category ids are mapped and only live ones are kept, as `v_transactions` does.
     */
    @Synchronized
    fun fetchCategoryLearningRegister(payeeIds: Collection<String>, fromDate: Int, toDate: Int): List<CategoryLearning.RegisterRow> {
        if (payeeIds.isEmpty() || !hasTable("payee_mapping") || !hasTable("category_mapping")) return emptyList()
        val learnFilter = if ("learn_categories" in columns("payees")) "AND p.learn_categories = 1" else ""
        data class Ordered(val row: CategoryLearning.RegisterRow, val date: Int, val startingBalance: Int, val sortOrder: Double?)
        val rows = mutableListOf<Ordered>()
        payeeIds.distinct().chunked(500).forEach { batch ->
            val placeholders = batch.joinToString { "?" }
            database.rawQuery(
                """
                    SELECT t.id, p.id, c.id, t.date, t.starting_balance_flag, t.sort_order
                    FROM transactions t
                    LEFT JOIN transactions parent ON t.isChild = 1 AND parent.id = t.parent_id
                    LEFT JOIN payee_mapping pm ON pm.id = t.description
                    JOIN payees p ON p.id = COALESCE(pm.targetId, t.description)
                        AND (p.tombstone = 0 OR p.tombstone IS NULL)
                    LEFT JOIN category_mapping cm ON cm.id = t.category
                    LEFT JOIN categories c ON c.id = COALESCE(cm.transferId, t.category)
                        AND (c.tombstone = 0 OR c.tombstone IS NULL)
                    JOIN accounts a ON a.id = t.acct AND (a.tombstone = 0 OR a.tombstone IS NULL)
                    WHERE (t.tombstone = 0 OR t.tombstone IS NULL)
                      AND t.date IS NOT NULL AND t.date >= ? AND t.date <= ?
                      AND (t.isParent = 0 OR t.isParent IS NULL)
                      AND (t.isChild = 0 OR t.isChild IS NULL OR
                           (t.parent_id IS NOT NULL AND parent.tombstone = 0))
                      AND (a.closed = 0 OR a.closed IS NULL)
                      $learnFilter
                      AND p.id IN ($placeholders)
                """.trimIndent(),
                (listOf(fromDate.toString(), toDate.toString()) + batch).toTypedArray(),
            ).use { cursor ->
                while (cursor.moveToNext()) rows += Ordered(
                    CategoryLearning.RegisterRow(cursor.getString(0), cursor.stringOrNull(1), cursor.stringOrNull(2)),
                    cursor.getInt(3), cursor.intOrZero(4), if (cursor.isNull(5)) null else cursor.getDouble(5),
                )
            }
        }
        // `v_transactions` order: date DESC, starting_balance_flag, sort_order DESC, id.
        return rows.sortedWith(
            compareByDescending<Ordered> { it.date }
                .thenBy { it.startingBalance }
                .thenByDescending { it.sortOrder ?: Double.NEGATIVE_INFINITY }
                .thenBy { it.row.id },
        ).map(Ordered::row)
    }

    /**
     * Upstream `db/mappings.ts`: merged payee and category ids, old id -> surviving id. Payee and
     * category ids are UUIDs, so one map holds both. Self mappings are left out.
     */
    private fun idMappings(): Map<String, String> = buildMap {
        listOf("payee_mapping" to "targetId", "category_mapping" to "transferId").forEach { (table, target) ->
            if (!hasTable(table)) return@forEach
            database.rawQuery(
                "SELECT id, $target FROM $table WHERE $target IS NOT NULL AND $target != id", null,
            ).use { cursor -> while (cursor.moveToNext()) put(cursor.getString(0), cursor.getString(1)) }
        }
    }

    @Synchronized
    fun rulesSupported(): Boolean = hasTable("rules")

    @Synchronized
    fun scheduleOwnedRuleIds(): Set<String> {
        if (!hasTable("schedules")) return emptySet()
        val result = mutableSetOf<String>()
        database.rawQuery(
            """SELECT rule FROM schedules WHERE rule IS NOT NULL
                AND (tombstone = 0 OR tombstone IS NULL)""", null,
        ).use { cursor -> while (cursor.moveToNext()) cursor.stringOrNull(0)?.let(result::add) }
        return result
    }

    @Synchronized
    fun completedScheduleRuleIds(): Set<String> {
        if (!hasTable("schedules")) return emptySet()
        val result = mutableSetOf<String>()
        database.rawQuery(
            """SELECT rule FROM schedules WHERE rule IS NOT NULL AND completed = 1
                AND (tombstone = 0 OR tombstone IS NULL)""", null,
        ).use { cursor -> while (cursor.moveToNext()) cursor.stringOrNull(0)?.let(result::add) }
        return result
    }

    @Synchronized
    fun ruleContext(): RuleContext {
        val accounts = fetchAccounts()
        val groups = fetchCategoryGroups()
        return RuleContext(
            offBudgetAccountIds = accounts.filter { it.offBudget }.mapTo(mutableSetOf()) { it.id },
            accountNames = accounts.associate { it.id to it.name },
            categoryNames = groups.flatMap { it.categories }.associate { it.id to it.name },
            categoryGroupIds = groups.flatMap { group -> group.categories.map { it.id to group.id } }.toMap(),
            categoryGroupNames = groups.associate { it.id to it.name },
            payeeNames = fetchPayees().associate { it.id to it.name },
            completedScheduleRuleIds = completedScheduleRuleIds(),
            runningBalanceCents = { transaction -> runningBalanceBefore(transaction, transaction.accountId) },
            balanceOfCents = { transaction, literal ->
                accounts.firstOrNull { it.id == literal || it.name == literal }
                    ?.let { runningBalanceBefore(transaction, it.id) } ?: 0L
            },
        )
    }

    @Synchronized
    private fun runningBalanceBefore(transaction: ActualTransaction, accountId: String): Long {
        val dateFilter = if (transaction.sortOrder != null) {
            "(t.date < ? OR (t.date = ? AND t.sort_order < ?))"
        } else {
            "(t.date < ? OR (t.date = ? AND (t.sort_order IS NOT NULL OR t.id < ?)))"
        }
        val orderArgs = if (transaction.sortOrder != null) {
            arrayOf(transaction.date.toString(), transaction.date.toString(), transaction.sortOrder.toString())
        } else {
            arrayOf(transaction.date.toString(), transaction.date.toString(), transaction.id)
        }
        return database.rawQuery(
            """
                SELECT COALESCE(SUM(t.amount), 0)
                FROM transactions t
                LEFT JOIN transactions p ON p.id = t.parent_id
                WHERE t.acct = ? AND t.date IS NOT NULL
                  AND (t.tombstone = 0 OR t.tombstone IS NULL)
                  AND (t.isParent = 0 OR t.isParent IS NULL)
                  AND (t.isChild = 0 OR t.isChild IS NULL OR
                       (p.id IS NOT NULL AND (p.tombstone = 0 OR p.tombstone IS NULL)))
                  AND t.id != ?
                  AND $dateFilter
            """.trimIndent(),
            arrayOf(accountId, transaction.id, *orderArgs),
        ).use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else 0L }
    }

    @Synchronized
    fun latestTransactionDate(accountId: String): DayDate? = database.rawQuery(
        """SELECT date FROM transactions WHERE acct=?
            AND (tombstone=0 OR tombstone IS NULL) AND parent_id IS NULL
            ORDER BY date DESC LIMIT 1""", arrayOf(accountId),
    ).use { cursor -> if (cursor.moveToFirst()) DayDate.fromYyyymmdd(cursor.getInt(0)) else null }

    @Synchronized
    fun fetchDiscoveryTransactions(accountId: String, notBefore: Int): List<ScheduleDiscovery.Candidate> {
        if (!hasTable("payee_mapping") || !hasTable("payees")) return emptyList()
        val result = mutableListOf<ScheduleDiscovery.Candidate>()
        database.rawQuery(
            """SELECT t.id,t.date,t.amount,pm.targetId
                FROM transactions t JOIN payee_mapping pm ON pm.id=t.description
                LEFT JOIN payees p ON p.id=pm.targetId
                WHERE t.acct=? AND t.date>=?
                  AND (t.tombstone=0 OR t.tombstone IS NULL)
                  AND t.schedule IS NULL
                  AND (t.isChild=0 OR t.isChild IS NULL)
                  AND t.transferred_id IS NULL AND p.transfer_acct IS NULL
                ORDER BY t.date ASC""", arrayOf(accountId, notBefore.toString()),
        ).use { cursor -> while (cursor.moveToNext()) {
            val date = DayDate.fromYyyymmdd(cursor.getInt(1)) ?: continue
            result += ScheduleDiscovery.Candidate(cursor.getString(0), date, cursor.getLong(2),
                cursor.getString(3), accountId)
        } }
        return result
    }

    fun discoverSchedules(): List<ScheduleDiscovery.Proposal> = ScheduleDiscovery.discover(
        fetchAccounts(), ::fetchDiscoveryTransactions, ::latestTransactionDate,
    )

    @Synchronized
    fun writeScheduleJsonPaths(scheduleId: String, conditions: JSONArray) {
        if (!hasTable("schedules_json_paths")) return
        val indices = ScheduleConditions.jsonPaths(conditions)
        fun path(index: Int?) = index?.let { "$$[$it]" }
        val values = ContentValues().apply {
            put("schedule_id", scheduleId)
            put("payee", path(indices.payee)); put("account", path(indices.account))
            put("amount", path(indices.amount)); put("date", path(indices.date))
        }
        database.insertWithOnConflict("schedules_json_paths", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    /** Actual v_schedules-compatible projection used by automatic posting and forecasts. */
    @Synchronized
    fun fetchSchedules(postableOnly: Boolean = true): List<ActualSchedule> {
        if (!hasTable("schedules") || !hasTable("schedules_next_date") || !hasTable("rules")) return emptyList()
        val closed = fetchAccounts().filter { it.closed }.mapTo(mutableSetOf()) { it.id }
        val seen = mutableSetOf<String>(); val result = mutableListOf<ActualSchedule>()
        val postFilter = if (postableOnly) "AND (s.posts_transaction = 1)" else ""
        database.rawQuery(
            """SELECT s.id,s.name,nd.id,nd.local_next_date,nd.local_next_date_ts,
                       nd.base_next_date,nd.base_next_date_ts,r.conditions,r.actions
                FROM schedules s JOIN schedules_next_date nd ON nd.schedule_id=s.id
                JOIN rules r ON r.id=s.rule
                WHERE (s.tombstone=0 OR s.tombstone IS NULL)
                  AND (s.completed=0 OR s.completed IS NULL) $postFilter
                  AND (r.tombstone=0 OR r.tombstone IS NULL)
                ORDER BY s.id,nd.id""", null,
        ).use { cursor -> while (cursor.moveToNext()) {
            val id = cursor.getString(0); if (!seen.add(id)) continue
            val conditions = runCatching { JSONArray(cursor.stringOrNull(7)) }.getOrNull() ?: continue
            fun first(ops: Set<String>, fields: List<String>): org.json.JSONObject? {
                fields.forEach { field -> for (index in 0 until conditions.length()) {
                    val row = conditions.optJSONObject(index) ?: continue
                    if (row.optString("op") in ops && row.optString("field") == field) return row
                } }; return null
            }
            val account = first(setOf("is"), listOf("account", "acct"))?.optString("value")
                ?.takeIf(String::isNotBlank) ?: continue
            if (account in closed) continue
            val localTs = cursor.longOrNull(4); val baseTs = cursor.longOrNull(6)
            val effective = if (localTs != null && localTs == baseTs) cursor.intOrNull(3) else cursor.intOrNull(5)
            val next = effective?.let(DayDate::fromYyyymmdd) ?: continue
            val rawPayee = first(setOf("is"), listOf("payee", "description"))?.optString("value")?.takeIf(String::isNotBlank)
            val payee = rawPayee?.let { raw -> database.rawQuery("SELECT targetId FROM payee_mapping WHERE id=?", arrayOf(raw)).use { c -> if (c.moveToFirst()) c.stringOrNull(0) else null } }
            val amountValue = first(setOf("is", "isapprox", "isbetween"), listOf("amount"))?.opt("value")
            val amount = when (amountValue) {
                is Number -> ScheduledAmount.Fixed(amountValue.toLong())
                is org.json.JSONObject -> if (amountValue.has("num1") && amountValue.has("num2")) ScheduledAmount.Range(amountValue.getLong("num1"), amountValue.getLong("num2")) else null
                else -> null
            }
            val dateValue = first(setOf("is", "isapprox"), listOf("date"))?.opt("value")
            val actions = runCatching { JSONArray(cursor.stringOrNull(8)) }.getOrNull()
            var category: String? = null
            if (actions != null) for (index in 0 until actions.length()) actions.optJSONObject(index)?.let {
                if (category == null && it.optString("op") == "set" && it.optString("field") == "category") category = it.optString("value").takeIf(String::isNotBlank)
            }
            result += ActualSchedule(id, cursor.stringOrNull(1), next, cursor.getString(2), baseTs,
                account, payee, category, amount, ScheduleConditions.dateCondition(dateValue))
        } }
        return result
    }

    /**
     * Whether a posted transaction already exists for the schedule occurrence bounded by
     * [onOrAfter]..[onOrBefore] (inclusive), matching upstream's occurrence-scoped
     * `isScheduleOccurrencePosted` window rather than an unbounded "any transaction since" check.
     */
    @Synchronized
    fun hasScheduleTransaction(scheduleId: String, onOrAfter: Int, onOrBefore: Int = onOrAfter): Boolean = database.rawQuery(
        """SELECT EXISTS(SELECT 1 FROM transactions WHERE schedule=? AND date>=? AND date<=?
            AND (tombstone=0 OR tombstone IS NULL))""", arrayOf(scheduleId, onOrAfter.toString(), onOrBefore.toString()),
    ).use { it.moveToFirst() && it.getInt(0) != 0 }

    /** Inclusive schedule-list projection: malformed linked rows remain visible and repairable. */
    @Synchronized
    fun fetchScheduleSummaries(): List<ActualScheduleSummary> {
        if (!hasTable("schedules") || !hasTable("schedules_next_date") || !hasTable("rules")) return emptyList()
        val seen = mutableSetOf<String>(); val result = mutableListOf<ActualScheduleSummary>()
        database.rawQuery(
            """SELECT s.id,s.name,s.rule,s.posts_transaction,s.completed,s.custom_upcoming_length,s.sort_order,
                       nd.id,nd.local_next_date,nd.local_next_date_ts,nd.base_next_date,nd.base_next_date_ts,
                       r.id,r.conditions,r.actions
                FROM schedules s LEFT JOIN schedules_next_date nd ON nd.schedule_id=s.id
                LEFT JOIN rules r ON r.id=s.rule AND (r.tombstone=0 OR r.tombstone IS NULL)
                WHERE s.tombstone=0 OR s.tombstone IS NULL ORDER BY s.id,nd.id""", null,
        ).use { cursor -> while (cursor.moveToNext()) {
            val id = cursor.getString(0); if (!seen.add(id)) continue
            val conditionsJson = cursor.stringOrNull(13); val actionsJson = cursor.stringOrNull(14)
            val conditions = runCatching { JSONArray(conditionsJson ?: "[]") }.getOrElse { JSONArray() }
            val actions = runCatching { JSONArray(actionsJson ?: "[]") }.getOrElse { JSONArray() }
            fun first(array: JSONArray, ops: Set<String>, fields: List<String>): org.json.JSONObject? {
                fields.forEach { field -> for (index in 0 until array.length()) {
                    val row = array.optJSONObject(index) ?: continue
                    if (row.optString("op") in ops && row.optString("field") == field) return row
                } }; return null
            }
            val account = first(conditions, setOf("is"), listOf("account", "acct"))
            val payeeCondition = first(conditions, setOf("is"), listOf("payee", "description"))
            val amountCondition = first(conditions, setOf("is", "isapprox", "isbetween"), listOf("amount"))
            val dateCondition = first(conditions, setOf("is", "isapprox"), listOf("date"))
            val localTs = cursor.longOrNull(9); val baseTs = cursor.longOrNull(11)
            val effective = if (localTs != null && localTs == baseTs) cursor.intOrNull(8) else cursor.intOrNull(10)
            val rawPayee = payeeCondition?.optString("value")?.takeIf(String::isNotBlank)
            val payee = rawPayee?.let { raw -> database.rawQuery("SELECT targetId FROM payee_mapping WHERE id=?", arrayOf(raw)).use { c -> if (c.moveToFirst()) c.stringOrNull(0) else null } }
            val amount = when (val value = amountCondition?.opt("value")) {
                is Number -> ScheduledAmount.Fixed(value.toLong())
                is org.json.JSONObject -> if (value.has("num1") && value.has("num2")) ScheduledAmount.Range(value.getLong("num1"), value.getLong("num2")) else null
                else -> null
            }
            var category: String? = null
            for (index in 0 until actions.length()) actions.optJSONObject(index)?.let {
                if (category == null && it.optString("op") == "set" && it.optString("field") == "category") category = it.optString("value").takeIf(String::isNotBlank)
            }
            val recognized = listOf(account, payeeCondition, amountCondition, dateCondition).count { it != null }
            val custom = conditions.length() > recognized || (0 until actions.length()).any { actions.optJSONObject(it)?.optString("op") != "link-schedule" }
            result += ActualScheduleSummary(id, cursor.stringOrNull(1), cursor.stringOrNull(12), effective?.let(DayDate::fromYyyymmdd),
                cursor.stringOrNull(7), baseTs, account?.optString("value")?.takeIf(String::isNotBlank), payee,
                amount, when (amountCondition?.optString("op")) { "is" -> ScheduleAmountOp.EXACT; "isbetween" -> ScheduleAmountOp.BETWEEN; else -> ScheduleAmountOp.APPROXIMATE },
                dateCondition?.optString("op"), dateCondition?.opt("value")?.let(ScheduleConditions::dateCondition),
                cursor.intOrZero(3) == 1, cursor.intOrZero(4) == 1, cursor.stringOrNull(5),
                if (cursor.isNull(6)) null else cursor.getDouble(6), custom, conditionsJson, actionsJson, category)
        } }
        return result
    }

    @Synchronized
    fun fetchPaidScheduleIds(schedules: List<ActualScheduleSummary>): Set<String> {
        val bounds = schedules.mapNotNull { schedule -> schedule.nextDate?.let {
            schedule.id to ScheduleStatusCalculator.occurrenceMatchStartDate(it, schedule.dateOp, schedule.postsTransaction).yyyymmdd
        } }
        if (bounds.isEmpty()) return emptySet()
        val placeholders = List(bounds.size) { "?" }.joinToString()
        val latest = mutableMapOf<String, Int>()
        database.rawQuery("""SELECT schedule,MAX(date) FROM transactions WHERE schedule IN ($placeholders)
            AND (tombstone=0 OR tombstone IS NULL) GROUP BY schedule""", bounds.map { it.first }.toTypedArray()).use { cursor ->
            while (cursor.moveToNext()) cursor.stringOrNull(0)?.let { latest[it] = cursor.intOrZero(1) }
        }
        return bounds.filter { (id, start) -> (latest[id] ?: Int.MIN_VALUE) >= start }.mapTo(mutableSetOf()) { it.first }
    }

    @Synchronized
    fun fetchSchedulePaymentDates(scheduleIds: List<String>): Map<String, Set<DayDate>> {
        if (scheduleIds.isEmpty()) return emptyMap()
        val result = mutableMapOf<String, MutableSet<DayDate>>()
        scheduleIds.chunked(500).forEach { ids ->
            val placeholders = ids.joinToString { "?" }
            database.rawQuery(
                "SELECT schedule,date FROM transactions WHERE schedule IN ($placeholders) " +
                    "AND (tombstone=0 OR tombstone IS NULL)",
                ids.toTypedArray(),
            ).use { cursor -> while (cursor.moveToNext()) {
                val scheduleId = cursor.stringOrNull(0) ?: continue
                val date = DayDate.fromYyyymmdd(cursor.intOrZero(1)) ?: continue
                result.getOrPut(scheduleId) { mutableSetOf() } += date
            } }
        }
        return result
    }

    @Synchronized
    fun scheduleNameExists(name: String, excludingId: String? = null): Boolean {
        val clause = if (excludingId == null) "" else " AND id<>?"
        val args = if (excludingId == null) arrayOf(name) else arrayOf(name, excludingId)
        return database.rawQuery(
            "SELECT 1 FROM schedules WHERE (tombstone=0 OR tombstone IS NULL) AND name=?$clause LIMIT 1", args,
        ).use { it.moveToFirst() }
    }

    /** Insert a regular payee and its required self-mapping, with its CRDT messages. */
    @Synchronized
    fun insertPayee(payee: ActualPayee, messages: List<CrdtMessage>) = transaction {
        database.execSQL(
            "INSERT INTO payees (id, name, transfer_acct, tombstone) VALUES (?, ?, ?, 0)",
            arrayOf(payee.id, payee.name, payee.transferAccountId),
        )
        database.execSQL(
            "INSERT INTO payee_mapping (id, targetId) VALUES (?, ?)",
            arrayOf(payee.id, payee.id),
        )
        insertMessageRows(messages)
    }

    /** Persist one transaction or a complete transfer/split plus messages atomically. */
    @Synchronized
    fun insertTransactions(transactions: List<ActualTransaction>, messages: List<CrdtMessage>) = transaction {
        transactions.forEach(::insertTransactionRow)
        insertMessageRows(messages)
    }

    @Synchronized
    fun updateTransaction(transaction: ActualTransaction, messages: List<CrdtMessage>) = transaction {
        updateTransactionRow(transaction, messages)
        insertMessageRows(messages)
    }

    @Synchronized
    fun mutateTransactions(
        updates: List<ActualTransaction>,
        inserts: List<ActualTransaction>,
        tombstoneIds: List<String>,
        messages: List<CrdtMessage>,
    ) = transaction {
        updates.forEach { item -> updateTransactionRow(item, messages) }
        inserts.forEach(::insertTransactionRow)
        tombstoneIds.forEach { id ->
            database.update("transactions", ContentValues().apply { put("tombstone", 1) }, "id = ?", arrayOf(id))
        }
        insertMessageRows(messages)
    }

    /**
     * Write only the columns this row's messages carry, like loot-core's diffed update. A full-row
     * write would silently replace raw stored ids with the mapped ids the read model reports.
     */
    private fun updateTransactionRow(transaction: ActualTransaction, messages: List<CrdtMessage>) {
        val columns = messages
            .filter { it.dataset == "transactions" && it.row == transaction.id }
            .mapTo(mutableSetOf()) { it.column }
        // isChild is derived from parent_id locally rather than carried by its own message.
        if ("parent_id" in columns) columns += "isChild"
        val values = transactionValues(transaction, includeCreationFields = false).apply {
            keySet().filter { it !in columns }.forEach(::remove)
        }
        val found = if (values.size() == 0) {
            DatabaseUtils.queryNumEntries(database, "transactions", "id = ?", arrayOf(transaction.id)) == 1L
        } else {
            database.update("transactions", values, "id = ?", arrayOf(transaction.id)) == 1
        }
        check(found) { "Transaction ${transaction.id} does not exist" }
    }

    private fun insertTransactionRow(transaction: ActualTransaction) {
        database.insertOrThrow("transactions", null, transactionValues(transaction, includeCreationFields = true))
    }

    private fun transactionValues(transaction: ActualTransaction, includeCreationFields: Boolean) = ContentValues().apply {
        if (includeCreationFields) put("id", transaction.id)
        put("acct", transaction.accountId)
        put("date", transaction.date)
        putOrNull("description", transaction.payeeId)
        putOrNull("category", transaction.categoryId)
        put("amount", transaction.amountCents)
        putOrNull("notes", transaction.notes)
        put("cleared", if (transaction.cleared) 1 else 0)
        put("reconciled", if (transaction.reconciled) 1 else 0)
        putOrNull("transferred_id", transaction.transferId)
        put("isParent", if (transaction.isParent) 1 else 0)
        put("isChild", if (transaction.parentId != null) 1 else 0)
        putOrNull("parent_id", transaction.parentId)
        put("tombstone", if (transaction.tombstone) 1 else 0)
        if (includeCreationFields) put("sort_order", transaction.sortOrder ?: System.currentTimeMillis().toDouble())
        putOrNull("imported_description", transaction.importedPayee)
        putOrNull("schedule", transaction.scheduleId)
        put("starting_balance_flag", if (transaction.startingBalance) 1 else 0)
        putOrNull("financial_id", transaction.financialId)
        put("pending", if (transaction.pending) 1 else 0)
        putOrNull("raw_synced_data", transaction.rawSyncedData)
    }

    private fun ContentValues.putOrNull(key: String, value: String?) {
        if (value == null) putNull(key) else put(key, value)
    }

    /** Each live category's `goal_def` and `template_settings.source`, for the note-template refresh. */
    @Synchronized
    fun fetchCategoryTemplateDefinitions(): List<Triple<String, String?, String?>> = database.rawQuery(
        "SELECT id, goal_def, template_settings FROM categories WHERE tombstone = 0 OR tombstone IS NULL", null,
    ).use { c ->
        buildList {
            while (c.moveToNext()) add(Triple(
                c.getString(0), c.stringOrNull(1),
                c.stringOrNull(2)?.let { raw -> runCatching { JSONObject(raw).optString("source") }.getOrNull() },
            ))
        }
    }

    /** Ids of categories that are not deleted (Groschen's bank category map only uses live ones). */
    @Synchronized
    fun fetchLiveCategoryIds(): Set<String> = database.rawQuery(
        "SELECT id FROM categories WHERE tombstone = 0 OR tombstone IS NULL", null,
    ).use { cursor -> buildSet { while (cursor.moveToNext()) add(cursor.getString(0)) } }

    @Synchronized
    fun fetchCategoryGroups(): List<ActualCategoryGroup> {
        val categories = mutableListOf<ActualCategory>()
        database.rawQuery(
            """SELECT id, name, cat_group, is_income, hidden, sort_order, cleanup_def FROM categories
                WHERE tombstone = 0 OR tombstone IS NULL ORDER BY sort_order ASC""",
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) categories += ActualCategory(
                id = cursor.getString(0),
                name = cursor.stringOrNull(1) ?: "Unknown",
                groupId = cursor.stringOrNull(2) ?: "",
                isIncome = cursor.intOrZero(3) == 1,
                hidden = cursor.intOrZero(4) == 1,
                sortOrder = cursor.doubleOrZero(5),
                cleanupDef = cursor.stringOrNull(6),
            )
        }
        val result = mutableListOf<ActualCategoryGroup>()
        database.rawQuery(
            """SELECT id, name, is_income, hidden, sort_order FROM category_groups
                WHERE tombstone = 0 OR tombstone IS NULL ORDER BY sort_order ASC""",
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getString(0)
                result += ActualCategoryGroup(
                    id = id,
                    name = cursor.stringOrNull(1) ?: "Unknown",
                    isIncome = cursor.intOrZero(2) == 1,
                    hidden = cursor.intOrZero(3) == 1,
                    sortOrder = cursor.doubleOrZero(4),
                    categories = categories.filter { it.groupId == id },
                )
            }
        }
        return result
    }

    /** Actual's `cleanup_groups`: named pools referenced by category `cleanup_def` rows. */
    @Synchronized
    fun fetchCleanupGroups(includeTombstoned: Boolean = false): List<ActualCleanupGroup> {
        if (!hasTable("cleanup_groups")) return emptyList()
        val where = if (includeTombstoned) "" else "WHERE tombstone = 0 OR tombstone IS NULL"
        return database.rawQuery("SELECT id, name, tombstone FROM cleanup_groups $where", null).use { cursor ->
            val rows = mutableListOf<ActualCleanupGroup>()
            while (cursor.moveToNext()) rows += ActualCleanupGroup(
                id = cursor.getString(0), name = cursor.stringOrNull(1) ?: "Unknown", tombstone = cursor.intOrZero(2) == 1,
            )
            rows
        }
    }

    @Synchronized
    fun fetchTransactions(
        accountId: String? = null,
        limit: Int = 500,
        offset: Int = 0,
        query: String? = null,
        unclearedOnly: Boolean = false,
        hideReconciled: Boolean = false,
        statusFilter: TransactionStatusFilter? = null,
        startDate: Int? = null,
        endDate: Int? = null,
        today: LocalDate = LocalDate.now(),
    ): List<ActualTransaction> {
        require(limit >= 0 && offset >= 0)
        val args = mutableListOf<String>()
        var accountClause = ""
        if (accountId != null) {
            accountClause = " AND t.acct = ?"
            args += accountId
        }
        // Inclusive YYYYMMDD bounds; undated rows never match a bounded query.
        val dateClause = buildString {
            startDate?.let { append(" AND t.date >= ?"); args += it.toString() }
            endDate?.let { append(" AND t.date <= ?"); args += it.toString() }
        }
        val statusFilterActive = statusFilter != null && statusFilter != TransactionStatusFilter.ALL
        val stateClause = buildString {
            // statusFilter supersedes the legacy flags below; combining them (e.g. hideReconciled
            // with statusFilter = RECONCILED) would otherwise AND together contradictory clauses.
            if (!statusFilterActive) {
                if (unclearedOnly) append(" AND COALESCE(t.cleared, 0) = 0")
                if (hideReconciled) append(" AND COALESCE(t.reconciled, 0) = 0")
            }

            when (statusFilter) {
                // Actual's `uncategorizedTransactions` counts only transfers that leave the budget.
                // The register displays split children under their parent.
                TransactionStatusFilter.UNCATEGORIZED -> append(
                    """
                    AND COALESCE(acc.offbudget, 0) = 0
                    AND (
                        (COALESCE(t.isParent, 0) = 0 AND (c.name IS NULL OR c.name = '')
                            AND (p.transfer_acct IS NULL OR pa.offbudget = 1))
                        OR (t.isParent = 1 AND EXISTS (
                            SELECT 1 FROM transactions child
                            LEFT JOIN category_mapping child_cm ON child_cm.id = child.category
                            LEFT JOIN categories child_c ON child_c.id = COALESCE(child_cm.transferId, child.category)
                                AND COALESCE(child_c.tombstone, 0) = 0
                            LEFT JOIN payee_mapping child_pm ON child_pm.id = child.description
                            LEFT JOIN payees child_p ON child_p.id = COALESCE(child_pm.targetId, child.description)
                                AND COALESCE(child_p.tombstone, 0) = 0
                            LEFT JOIN accounts child_pa ON child_pa.id = child_p.transfer_acct
                                AND COALESCE(child_pa.tombstone, 0) = 0
                            WHERE child.parent_id = t.id AND child.isChild = 1
                              AND COALESCE(child.tombstone, 0) = 0
                              AND (child_c.name IS NULL OR child_c.name = '')
                              AND (child_p.transfer_acct IS NULL OR child_pa.offbudget = 1)
                        ))
                    )
                    """.trimIndent(),
                )
                TransactionStatusFilter.UNCLEARED -> append(" AND COALESCE(t.cleared, 0) = 0")
                TransactionStatusFilter.CLEARED -> append(" AND COALESCE(t.cleared, 0) = 1 AND COALESCE(t.reconciled, 0) = 0")
                TransactionStatusFilter.RECONCILED -> append(" AND COALESCE(t.reconciled, 0) = 1")
                else -> {}
            }
        }
        val searchClause = if (query.isNullOrBlank()) "" else {
            // Bind a literal substring: %, _ and backslash are user text, not wildcards.
            val pattern = "%" + query.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"
            val terms = TransactionSearchTerms.parse(query, fetchDateFormat(), today)
            val amountMatch = terms.amountRangeCents?.let { range ->
                " OR ABS(%s.amount) BETWEEN CAST(? AS INTEGER) AND CAST(? AS INTEGER)" to
                    listOf(range.first.toString(), range.last.toString())
            }
            val dateMatch = terms.dates.takeIf { it.isNotEmpty() }?.let { dates ->
                " OR t.date IN (${dates.joinToString { "CAST(? AS INTEGER)" }})" to dates.map(Int::toString)
            }
            repeat(5) { args += pattern }
            dateMatch?.let { args += it.second }
            amountMatch?.let { args += it.second }
            repeat(5) { args += pattern }
            amountMatch?.let { args += it.second }
            transactionSearchClause
                .replace("/*PARENT_EXTRA*/", (dateMatch?.first.orEmpty()) + (amountMatch?.first?.format("t").orEmpty()))
                .replace("/*CHILD_EXTRA*/", amountMatch?.first?.format("child").orEmpty())
        }
        args += limit.toString()
        args += offset.toString()
        val rows = mutableListOf<ActualTransaction>()
        database.rawQuery(transactionSelect + accountClause + dateClause + stateClause + searchClause + " ORDER BY t.date DESC, t.starting_balance_flag, t.sort_order DESC, t.id LIMIT ? OFFSET ?", args.toTypedArray()).use { cursor ->
            while (cursor.moveToNext()) rows += cursor.toActualTransaction()
        }
        return withSplitPortions(rows)
    }

    /** Attaches the live split lines of every split parent in [rows]. */
    private fun withSplitPortions(rows: List<ActualTransaction>): List<ActualTransaction> {
        val parentIds = rows.filter(ActualTransaction::isParent).map(ActualTransaction::id)
        if (parentIds.isEmpty()) return rows
        val portions = mutableMapOf<String, MutableList<ActualTransaction.SplitPortion>>()
        // Stay below SQLite's bind limit even for complete-history results.
        parentIds.chunked(500).forEach { batch ->
            val placeholders = batch.joinToString { "?" }
            database.rawQuery(
                """
                    SELECT ct.parent_id, ct.id, ct.amount, c.name, ct.notes,
                           COALESCE(p.name, ct.imported_description), c.is_income, c.id
                    FROM transactions ct
                    LEFT JOIN category_mapping cm ON cm.id = ct.category
                    LEFT JOIN categories c ON c.id = COALESCE(cm.transferId, ct.category)
                        AND (c.tombstone = 0 OR c.tombstone IS NULL)
                    LEFT JOIN payee_mapping pm ON pm.id = ct.description
                    LEFT JOIN payees p ON p.id = COALESCE(pm.targetId, ct.description)
                        AND (p.tombstone = 0 OR p.tombstone IS NULL)
                    WHERE ct.parent_id IN ($placeholders)
                      AND (ct.tombstone = 0 OR ct.tombstone IS NULL)
                    ORDER BY ct.sort_order DESC
                """.trimIndent(), batch.toTypedArray(),
            ).use { cursor ->
                while (cursor.moveToNext()) portions.getOrPut(cursor.getString(0)) { mutableListOf() } +=
                    ActualTransaction.SplitPortion(
                        id = cursor.getString(1),
                        amountCents = cursor.longOrZero(2),
                        categoryName = cursor.stringOrNull(3),
                        notes = cursor.stringOrNull(4),
                        payeeName = cursor.stringOrNull(5),
                        categoryIsIncome = cursor.intOrNull(6)?.let { it == 1 },
                        categoryId = cursor.stringOrNull(7),
                    )
            }
        }
        return rows.map { it.copy(splitPortions = portions[it.id].orEmpty()) }
    }

    /**
     * Live top-level transactions with the given [ids], split lines included, in the order of
     * [ids]. Unknown, deleted and split-child ids are skipped. Used to export exactly the rows a
     * screen is showing.
     */
    @Synchronized
    fun fetchTransactionsByIds(ids: List<String>): List<ActualTransaction> {
        if (ids.isEmpty()) return emptyList()
        val byId = HashMap<String, ActualTransaction>()
        // Stay below SQLite's bind limit (999 on older Android releases).
        ids.distinct().chunked(500).forEach { batch ->
            val placeholders = batch.joinToString { "?" }
            database.rawQuery(transactionSelect + " AND t.id IN ($placeholders)", batch.toTypedArray()).use { cursor ->
                while (cursor.moveToNext()) cursor.toActualTransaction().let { byId[it.id] = it }
            }
        }
        return withSplitPortions(ids.mapNotNull(byId::get))
    }

    @Synchronized
    fun fetchTransaction(id: String): ActualTransaction? = database.rawQuery(
        transactionSelect + " AND t.id = ?", arrayOf(id),
    ).use { cursor -> if (cursor.moveToFirst()) cursor.toActualTransaction() else null }

    @Synchronized
    internal fun hasLiveTransactionRow(id: String): Boolean = database.rawQuery(
        "SELECT 1 FROM transactions WHERE id = ? AND COALESCE(tombstone, 0) = 0",
        arrayOf(id),
    ).use { it.moveToFirst() }

    /** Groschen only: live rows of Pluggy-linked accounts that keep the bank's raw data. */
    @Synchronized
    fun fetchPluggyRawRows(): List<ActualTransaction> = database.rawQuery(
        transactionChildSelect + """ AND t.raw_synced_data IS NOT NULL
            AND t.acct IN (SELECT id FROM accounts WHERE account_sync_source = 'pluggyai')""",
        emptyArray(),
    ).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.toActualTransaction()) } }

    /** A live row by id, split children included (loot-core's `db.getTransaction`). */
    @Synchronized
    fun fetchTransactionRow(id: String): ActualTransaction? = database.rawQuery(
        transactionChildSelect + " AND t.id = ?", arrayOf(id),
    ).use { cursor -> if (cursor.moveToFirst()) cursor.toActualTransaction() else null }

    @Synchronized
    fun fetchAllAliveTransactions(): List<ActualTransaction> {
        val rows = mutableListOf<ActualTransaction>()
        database.rawQuery(
            transactionChildSelect + " ORDER BY t.date DESC, t.starting_balance_flag, t.sort_order DESC, t.id",
            emptyArray(),
        ).use { cursor -> while (cursor.moveToNext()) rows += cursor.toActualTransaction() }
        return rows
    }

    @Synchronized
    fun fetchScheduleTransactions(scheduleId: String): List<ActualTransaction> {
        val rows = mutableListOf<ActualTransaction>()
        database.rawQuery(
            transactionSelect + " AND t.schedule = ? ORDER BY t.date DESC, t.starting_balance_flag, t.sort_order DESC, t.id",
            arrayOf(scheduleId),
        ).use { cursor -> while (cursor.moveToNext()) rows += cursor.toActualTransaction() }
        return rows
    }

    @Synchronized
    fun fetchChildTransactions(parentId: String): List<ActualTransaction> {
        val rows = mutableListOf<ActualTransaction>()
        database.rawQuery(
            transactionChildSelect + " AND t.parent_id = ? ORDER BY t.sort_order DESC",
            arrayOf(parentId),
        ).use { cursor -> while (cursor.moveToNext()) rows += cursor.toActualTransaction() }
        return rows
    }

    /** Those of [ids] that are live reconciled rows, e.g. to warn before editing a transfer (#746). */
    @Synchronized
    fun fetchReconciledIds(ids: Collection<String>): Set<String> {
        val reconciled = mutableSetOf<String>()
        // Stay below SQLite's bind limit even for complete-history results.
        ids.distinct().chunked(500).forEach { batch ->
            database.rawQuery(
                "SELECT id FROM transactions WHERE id IN (${batch.joinToString { "?" }}) " +
                    "AND COALESCE(reconciled, 0) = 1 AND (tombstone = 0 OR tombstone IS NULL)",
                batch.toTypedArray(),
            ).use { cursor -> while (cursor.moveToNext()) reconciled += cursor.getString(0) }
        }
        return reconciled
    }

    /** Every live cleared row that has not yet been locked by reconciliation. */
    @Synchronized
    fun fetchClearedUnreconciledTransactions(accountId: String): List<ActualTransaction> {
        val rows = mutableListOf<ActualTransaction>()
        database.rawQuery(
            transactionChildSelect + """
              AND t.acct = ?
              AND t.cleared = 1
              AND t.date IS NOT NULL
              AND COALESCE(t.reconciled, 0) = 0
              AND (t.isChild = 0 OR t.isChild IS NULL OR EXISTS (
                    SELECT 1 FROM transactions parent
                    WHERE parent.id = t.parent_id
                      AND (parent.tombstone = 0 OR parent.tombstone IS NULL)
                  ))
              ORDER BY t.date DESC, t.starting_balance_flag, t.sort_order DESC, t.id
            """.trimIndent(),
            arrayOf(accountId),
        ).use { cursor -> while (cursor.moveToNext()) rows += cursor.toActualTransaction() }
        return rows
    }

    /** A split parent's bank authorization applies to all its legs until it actually posts.
     * Read together with the report rows in the monthly close's single ledger transaction. */
    @Synchronized
    internal fun unpostedSplitParentIdsForMonthlyClose(): Set<String> = database.rawQuery(
        """SELECT id FROM transactions WHERE isParent = 1 AND pending = 1
           AND COALESCE(cleared, 0) = 0 AND COALESCE(tombstone, 0) = 0""",
        null,
    ).use { c -> buildSet { while (c.moveToNext()) add(c.getString(0)) } }

    /** Report rows matching iOS fetchTransactionsForReports: no split parents or orphan children. */
    @Synchronized
    fun fetchTransactionsForReports(): List<ActualTransaction> {
        val rows = mutableListOf<ActualTransaction>()
        database.rawQuery(
            transactionChildSelect + """
              AND (t.isParent = 0 OR t.isParent IS NULL)
              AND (
                    t.isChild = 0 OR t.isChild IS NULL OR EXISTS (
                        SELECT 1 FROM transactions parent
                        WHERE parent.id = t.parent_id
                          AND (parent.tombstone = 0 OR parent.tombstone IS NULL)
                    )
                  )
              AND t.date IS NOT NULL AND t.acct IS NOT NULL
              ORDER BY t.date ASC, t.sort_order ASC
            """.trimIndent(),
            null,
        ).use { cursor -> while (cursor.moveToNext()) rows += cursor.toActualTransaction() }
        return rows
    }

    /**
     * Resolves transactions matching a [DrillDownQuery] using parameterized SQL.
     * Excludes split parents and tombstoned rows, matching report engine invariants.
     */
    @Synchronized
    fun fetchTransactionsForDrillDown(query: DrillDownQuery): List<ActualTransaction> {
        val whereClauses = mutableListOf<String>()
        val args = mutableListOf<String>()

        whereClauses += "(t.isParent = 0 OR t.isParent IS NULL)"
        whereClauses += """(
            t.isChild = 0 OR t.isChild IS NULL OR EXISTS (
                SELECT 1 FROM transactions parent
                WHERE parent.id = t.parent_id
                  AND (parent.tombstone = 0 OR parent.tombstone IS NULL)
            )
        )"""
        whereClauses += "t.date IS NOT NULL AND t.acct IS NOT NULL"

        if (query.startDate != null) {
            whereClauses += "t.date >= ?"
            args += query.startDate.toString()
        }

        if (query.endDate != null) {
            whereClauses += "t.date <= ?"
            args += query.endDate.toString()
        }

        if (!query.accountIds.isNullOrEmpty()) {
            val placeholders = query.accountIds.joinToString { "?" }
            whereClauses += "t.acct IN ($placeholders)"
            args.addAll(query.accountIds)
        }

        if (!query.categoryIds.isNullOrEmpty()) {
            val placeholders = query.categoryIds.joinToString { "?" }
            whereClauses += "COALESCE(cm.transferId, t.category) IN ($placeholders)"
            args.addAll(query.categoryIds)
        }

        if (query.payeeId != null) {
            whereClauses += "COALESCE(pm.targetId, t.description) = ?"
            args += query.payeeId
        }

        when (query.direction) {
            DrillDownDirection.INCOME -> whereClauses += "t.amount >= 0"
            DrillDownDirection.EXPENSE -> whereClauses += "t.amount < 0"
            DrillDownDirection.ANY -> Unit
        }

        if (query.excludeTransfers) {
            whereClauses += "(p.transfer_acct IS NULL AND t.transferred_id IS NULL)"
        }

        if (query.onBudgetOnly) {
            whereClauses += """EXISTS (
                SELECT 1 FROM accounts a
                WHERE a.id = t.acct
                  AND (a.offbudget = 0 OR a.offbudget IS NULL)
                  AND (a.tombstone = 0 OR a.tombstone IS NULL)
            )"""
        }

        if (query.excludeIncomeCategories) {
            whereClauses += "(c.is_income = 0 OR c.is_income IS NULL)"
        }

        if (!query.includeHiddenCategories && query.categoryIds.isNullOrEmpty()) {
            whereClauses += "(c.hidden = 0 OR c.hidden IS NULL)"
        }

        val sql = transactionChildSelect + " AND " + whereClauses.joinToString(" AND ") +
            " ORDER BY t.date DESC, t.starting_balance_flag, t.sort_order DESC, t.id"

        val rows = mutableListOf<ActualTransaction>()
        database.rawQuery(sql, args.toTypedArray()).use { cursor ->
            while (cursor.moveToNext()) rows += cursor.toActualTransaction()
        }
        return rows
    }

    @Synchronized
    fun fetchDashboardPages(): List<DashboardPageRow> {
        if (!hasTable("dashboard_pages")) return emptyList()
        val rows = mutableListOf<DashboardPageRow>()
        // Actual orders pages by sort_order (migration 1792441821604), then id.
        val order = if ("sort_order" in columns("dashboard_pages")) "sort_order, id" else "rowid"
        database.rawQuery(
            "SELECT id, COALESCE(name, '') FROM dashboard_pages WHERE tombstone = 0 OR tombstone IS NULL ORDER BY $order",
            null,
        ).use { cursor -> while (cursor.moveToNext()) rows += DashboardPageRow(cursor.getString(0), cursor.getString(1)) }
        return rows
    }

    /** The schema has dashboard pages (Actual migration 1765518577215), so widgets belong to one. */
    @Synchronized
    fun dashboardPagesSupported(): Boolean =
        hasTable("dashboard_pages") && hasTable("dashboard") && "dashboard_page_id" in columns("dashboard")

    /** Ids of every live widget, whichever page (live, deleted or none) it points to. */
    @Synchronized
    fun liveDashboardWidgetIds(): List<String> {
        if (!hasTable("dashboard")) return emptyList()
        return database.rawQuery(
            "SELECT id FROM dashboard WHERE tombstone = 0 OR tombstone IS NULL ORDER BY rowid", null,
        ).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.getString(0)) } }
    }

    /**
     * Ids of live dashboard widgets whose configuration references [reportId] (either as
     * `meta.id` or `meta.customReportId`).
     */
    @Synchronized
    fun findDashboardWidgetsForCustomReport(reportId: String): List<String> {
        if (!hasTable("dashboard")) return emptyList()
        val widgets = mutableListOf<String>()
        database.rawQuery(
            "SELECT id, meta FROM dashboard WHERE tombstone = 0 OR tombstone IS NULL", null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getString(0)
                val meta = cursor.getString(1)
                if (meta != null && meta.contains(reportId)) {
                    val json = runCatching { JSONObject(meta) }.getOrNull()
                    val customReportId = json?.optString("customReportId")?.takeIf(String::isNotBlank)
                        ?: json?.optString("id")?.takeIf(String::isNotBlank)
                    if (customReportId == reportId) {
                        widgets += id
                    }
                }
            }
        }
        return widgets
    }

    /** The sort order for a new dashboard page: after every existing page, as Actual's `createDashboardPage`. */
    @Synchronized
    fun nextDashboardPageSortOrder(): Double? {
        if (!hasTable("dashboard_pages") || "sort_order" !in columns("dashboard_pages")) return null
        val last = database.rawQuery(
            "SELECT sort_order FROM dashboard_pages ORDER BY sort_order DESC, id DESC LIMIT 1", null,
        ).use { if (it.moveToFirst() && !it.isNull(0)) it.getDouble(0) else 0.0 }
        return last + DASHBOARD_PAGE_SORT_INCREMENT
    }

    /**
     * Live widgets of [pageId]. With [adoptOrphans], the first page also shows widgets whose page does not
     * exist here: the default page is seeded by a migration that sends no sync messages, so every device made
     * its own id for it, and widgets synced from another device would otherwise sit on no page at all
     * (actualbudget/actual#9278). Callers that change or delete a page's widgets pass false.
     */
    @Synchronized
    fun fetchDashboardWidgets(pageId: String?, adoptOrphans: Boolean = true): List<DashboardWidgetRow> {
        if (!hasTable("dashboard")) return emptyList()
        val columns = database.rawQuery("PRAGMA table_info(dashboard)", null).use { cursor ->
            val name = cursor.getColumnIndexOrThrow("name")
            buildSet { while (cursor.moveToNext()) add(cursor.getString(name)) }
        }
        val hasPage = "dashboard_page_id" in columns
        val adopts = hasPage && adoptOrphans && pageId != null && pageId == fetchDashboardPages().firstOrNull()?.id
        val where = if (!hasPage) "" else if (pageId == null) {
            " AND dashboard_page_id IS NULL"
        } else if (adopts) {
            " AND (dashboard_page_id = ? OR dashboard_page_id IS NULL OR dashboard_page_id NOT IN " +
                "(SELECT id FROM dashboard_pages WHERE tombstone = 0 OR tombstone IS NULL))"
        } else {
            " AND dashboard_page_id = ?"
        }
        val args = if (hasPage && pageId != null) arrayOf(pageId) else null
        val order = listOf("y", "x").filter(columns::contains).plus("rowid").joinToString()
        fun dimension(name: String, default: Int) = if (name in columns) "COALESCE($name, $default)" else "$default"
        val rows = mutableListOf<DashboardWidgetRow>()
        database.rawQuery(
            "SELECT id, COALESCE(type, ''), meta, ${dimension("width", 12)}, ${dimension("height", 2)}, " +
                "${dimension("x", 0)}, ${dimension("y", 0)} FROM dashboard " +
                "WHERE (tombstone = 0 OR tombstone IS NULL)$where ORDER BY $order",
            args,
        ).use { cursor -> while (cursor.moveToNext()) rows += DashboardWidgetRow(
            cursor.getString(0), cursor.getString(1), cursor.stringOrNull(2),
            cursor.getInt(3), cursor.getInt(4), cursor.getInt(5), cursor.getInt(6),
        ) }
        return rows
    }

    /** The budget's live tags, for reports grouped by tag. */
    @Synchronized
    fun fetchTags(): List<com.azimulkabir.actua.data.budget.model.ActualTag> = readTags(database).tags

    @Synchronized
    fun fetchSavedReports(): List<com.azimulkabir.actua.data.reports.SavedReportRow> {
        if (!hasTable("custom_reports")) return emptyList()
        val rows = mutableListOf<com.azimulkabir.actua.data.reports.SavedReportRow>()
        // include_current, sort_by, show_empty and trim_intervals arrived in later Actual migrations;
        // older synced budgets may lack them.
        val columns = columns("custom_reports")
        fun optional(column: String, fallback: String) = if (column in columns) column else fallback
        database.rawQuery(
            "SELECT id, COALESCE(name, ''), start_date, end_date, date_static, date_range, group_by, balance_type, " +
                "show_offbudget, show_hidden, show_uncategorized, selected_categories, graph_type, conditions, " +
                "conditions_op, interval, mode, ${optional("include_current", "0")}, " +
                "${optional("sort_by", "NULL")}, ${optional("show_empty", "0")}, ${optional("trim_intervals", "0")}, " +
                "${optional("metadata", "NULL")}, ${optional("show_trend_lines", "0")} " +
                "FROM custom_reports WHERE tombstone = 0 OR tombstone IS NULL ORDER BY name",
            null,
        ).use { c ->
            while (c.moveToNext()) rows += com.azimulkabir.actua.data.reports.SavedReportRow(
                c.getString(0), c.getString(1), c.stringOrNull(2), c.stringOrNull(3), c.longOrZero(4) == 1L,
                c.stringOrNull(5), c.stringOrNull(6) ?: "Category", c.stringOrNull(7) ?: "Expense",
                c.longOrZero(8) == 1L, c.longOrZero(9) == 1L, c.longOrZero(10) == 1L, c.stringOrNull(11),
                c.stringOrNull(12) ?: "BarGraph", c.stringOrNull(13), c.stringOrNull(14), c.stringOrNull(15) ?: "Monthly", c.stringOrNull(16) ?: "total",
                c.longOrZero(17) == 1L, c.stringOrNull(18)?.takeIf(String::isNotBlank) ?: "desc",
                c.longOrZero(19) == 1L, c.longOrZero(20) == 1L, c.stringOrNull(21), c.longOrZero(22) == 1L,
            )
        }
        return rows
    }

    @Synchronized
    fun fetchSavedReport(id: String): com.azimulkabir.actua.data.reports.SavedReportRow? {
        if (!hasTable("custom_reports")) return null
        val columns = columns("custom_reports")
        fun optional(column: String, fallback: String) = if (column in columns) column else fallback
        return database.rawQuery(
            "SELECT id, COALESCE(name, ''), start_date, end_date, date_static, date_range, group_by, balance_type, " +
                "show_offbudget, show_hidden, show_uncategorized, selected_categories, graph_type, conditions, " +
                "conditions_op, interval, mode, ${optional("include_current", "0")}, " +
                "${optional("sort_by", "NULL")}, ${optional("show_empty", "0")}, ${optional("trim_intervals", "0")}, " +
                "${optional("metadata", "NULL")}, ${optional("show_trend_lines", "0")} " +
                "FROM custom_reports WHERE id = ? AND (tombstone = 0 OR tombstone IS NULL)",
            arrayOf(id),
        ).use { c ->
            if (c.moveToNext()) com.azimulkabir.actua.data.reports.SavedReportRow(
                c.getString(0), c.getString(1), c.stringOrNull(2), c.stringOrNull(3), c.longOrZero(4) == 1L,
                c.stringOrNull(5), c.stringOrNull(6) ?: "Category", c.stringOrNull(7) ?: "Expense",
                c.longOrZero(8) == 1L, c.longOrZero(9) == 1L, c.longOrZero(10) == 1L, c.stringOrNull(11),
                c.stringOrNull(12) ?: "BarGraph", c.stringOrNull(13), c.stringOrNull(14), c.stringOrNull(15) ?: "Monthly", c.stringOrNull(16) ?: "total",
                c.longOrZero(17) == 1L, c.stringOrNull(18)?.takeIf(String::isNotBlank) ?: "desc",
                c.longOrZero(19) == 1L, c.longOrZero(20) == 1L, c.stringOrNull(21), c.longOrZero(22) == 1L,
            ) else null
        }
    }

    @Synchronized
    fun nextDashboardWidgetY(pageId: String?): Int {
        if (!hasTable("dashboard")) return 0
        val columns = columns("dashboard")
        val hasPage = "dashboard_page_id" in columns
        val where = if (!hasPage) "" else if (pageId == null) " AND dashboard_page_id IS NULL" else " AND dashboard_page_id = ?"
        val args = if (hasPage && pageId != null) arrayOf(pageId) else null
        val yCol = if ("y" in columns && "height" in columns) "COALESCE(MAX(y + height), 0)" else "COUNT(*) * 2"
        return database.rawQuery(
            "SELECT $yCol FROM dashboard WHERE (tombstone = 0 OR tombstone IS NULL)$where",
            args,
        ).use { c -> if (c.moveToNext()) c.getInt(0) else 0 }
    }

    data class BudgetCell(
        val table: String,
        val rowId: String,
        val month: Int,
        val categoryId: String,
        val exists: Boolean,
        val amountCents: Long,
        val goalCents: Long?,
        val longGoal: Boolean,
        /** The stored `long_goal` value: 1, 0 (month-end cleanup) or null. */
        val longGoalValue: Int? = if (longGoal) 1 else null,
    )

    data class BufferCell(
        val rowId: String,
        val exists: Boolean,
        val bufferedCents: Long,
    )

    /** Row in zero_budget_months holding the amount manually held for next month ("hold for next month"). */
    @Synchronized
    fun bufferCell(month: String): BufferCell? {
        parseMonth(month) ?: return null
        if (!hasTable("zero_budget_months")) return null
        return database.rawQuery(
            "SELECT id, buffered FROM zero_budget_months WHERE id = ?", arrayOf(month),
        ).use { cursor ->
            if (cursor.moveToFirst()) BufferCell(cursor.getString(0), true, cursor.longOrZero(1))
            else BufferCell(month, false, 0)
        }
    }

    @Synchronized
    fun budgetCell(month: String, categoryId: String): BudgetCell? {
        val monthInt = parseMonth(month) ?: return null
        val table = budgetTable() ?: return null
        return database.rawQuery(
            "SELECT id, amount, goal, long_goal FROM $table WHERE month = ? AND category = ?",
            arrayOf(monthInt.toString(), categoryId),
        ).use { cursor ->
            if (cursor.moveToFirst()) BudgetCell(
                table, cursor.getString(0), monthInt, categoryId, true, cursor.longOrZero(1),
                if (cursor.isNull(2)) null else cursor.getLong(2), cursor.intOrZero(3) == 1,
                if (cursor.isNull(3)) null else cursor.getInt(3),
            ) else BudgetCell(table, "$monthInt-$categoryId", monthInt, categoryId, false, 0, null, false)
        }
    }

    /**
     * Category → stored amount for [month]'s budget rows in the active budget table. Categories with
     * no row are absent, which upstream `copyPreviousMonth` relies on to leave them unchanged.
     */
    @Synchronized
    fun storedBudgetAmounts(month: String): Map<String, Long> {
        val monthInt = parseMonth(month) ?: return emptyMap()
        val table = budgetTable() ?: return emptyMap()
        return database.rawQuery(
            "SELECT category, amount FROM $table WHERE month = ? AND category IS NOT NULL",
            arrayOf(monthInt.toString()),
        ).use { cursor -> buildMap { while (cursor.moveToNext()) put(cursor.getString(0), cursor.longOrZero(1)) } }
    }

    /**
     * Each category's raw on-budget activity (Actual's `sum-amount-<category>` cells) per month,
     * keyed by YYYYMM, for months [fromMonth]..[toMonth] (YYYYMM). Deleted categories count toward
     * the category they were merged into.
     */
    private fun categoryActivity(fromMonth: Int, toMonth: Int): Map<Int, Map<String, Long>> {
        val spent = mutableMapOf<Int, MutableMap<String, Long>>()
        database.rawQuery(
            """
                SELECT (t.date / 100), COALESCE(cm.transferId, t.category), SUM(t.amount)
                FROM transactions t
                LEFT JOIN category_mapping cm ON cm.id = t.category
                LEFT JOIN accounts a ON a.id = t.acct
                LEFT JOIN transactions p ON p.id = t.parent_id
                WHERE (t.tombstone = 0 OR t.tombstone IS NULL)
                  AND (t.isChild = 0 OR t.isChild IS NULL OR
                       (p.id IS NOT NULL AND (p.tombstone = 0 OR p.tombstone IS NULL)))
                  AND (t.isParent = 0 OR t.isParent IS NULL)
                  AND t.category IS NOT NULL AND a.offbudget = 0
                  AND (a.tombstone = 0 OR a.tombstone IS NULL)
                  AND (t.date / 100) >= CAST(? AS INTEGER) AND (t.date / 100) <= CAST(? AS INTEGER)
                GROUP BY (t.date / 100), COALESCE(cm.transferId, t.category)
            """.trimIndent(), arrayOf(fromMonth.toString(), toMonth.toString()),
        ).use { cursor -> while (cursor.moveToNext()) {
            val category = cursor.stringOrNull(1) ?: continue
            spent.getOrPut(cursor.getInt(0)) { mutableMapOf() }[category] = cursor.longOrZero(2)
        } }
        return spent
    }

    /**
     * The daily spending behind the weekly-average automation (upstream `getCategoryWeeklyAverage`):
     * per category, the signed sum of on-budget transactions for each day in [fromDay]..[toDay]
     * (`yyyymmdd`), plus the date of its first transaction up to [toDay]. Same transaction filters
     * as [categoryActivity], so weekly and monthly averages count the same rows.
     */
    @Synchronized
    fun weeklySpendingHistory(
        categoryIds: Collection<String>, fromDay: Int, toDay: Int,
    ): Map<String, com.azimulkabir.actua.model.WeeklySpendingHistory> {
        if (categoryIds.isEmpty()) return emptyMap()
        val ids = categoryIds.distinct()
        val placeholders = ids.joinToString(",") { "?" }
        val filter = """
            FROM transactions t
            LEFT JOIN category_mapping cm ON cm.id = t.category
            LEFT JOIN accounts a ON a.id = t.acct
            LEFT JOIN transactions p ON p.id = t.parent_id
            WHERE (t.tombstone = 0 OR t.tombstone IS NULL)
              AND (t.isChild = 0 OR t.isChild IS NULL OR
                   (p.id IS NOT NULL AND (p.tombstone = 0 OR p.tombstone IS NULL)))
              AND (t.isParent = 0 OR t.isParent IS NULL)
              AND t.category IS NOT NULL AND a.offbudget = 0
              AND (a.tombstone = 0 OR a.tombstone IS NULL)
              AND COALESCE(cm.transferId, t.category) IN ($placeholders)
        """.trimIndent()
        val daily = mutableMapOf<String, MutableMap<java.time.LocalDate, Long>>()
        database.rawQuery(
            "SELECT COALESCE(cm.transferId, t.category), t.date, SUM(t.amount) $filter " +
                "AND t.date >= ? AND t.date <= ? GROUP BY COALESCE(cm.transferId, t.category), t.date",
            (ids + listOf(fromDay.toString(), toDay.toString())).toTypedArray(),
        ).use { cursor -> while (cursor.moveToNext()) {
            val category = cursor.stringOrNull(0) ?: continue
            val day = com.azimulkabir.actua.data.schedules.DayDate.fromYyyymmdd(cursor.getInt(1)) ?: continue
            daily.getOrPut(category) { mutableMapOf() }[java.time.LocalDate.of(day.year, day.month, day.day)] = cursor.longOrZero(2)
        } }
        val first = mutableMapOf<String, java.time.LocalDate>()
        database.rawQuery(
            "SELECT COALESCE(cm.transferId, t.category), MIN(t.date) $filter AND t.date <= ? " +
                "GROUP BY COALESCE(cm.transferId, t.category)",
            (ids + toDay.toString()).toTypedArray(),
        ).use { cursor -> while (cursor.moveToNext()) {
            val category = cursor.stringOrNull(0) ?: continue
            val day = com.azimulkabir.actua.data.schedules.DayDate.fromYyyymmdd(cursor.getInt(1)) ?: continue
            first[category] = java.time.LocalDate.of(day.year, day.month, day.day)
        } }
        return (daily.keys + first.keys).associateWith {
            com.azimulkabir.actua.model.WeeklySpendingHistory(daily[it].orEmpty(), first[it])
        }
    }

    /** [categoryActivity] for `yyyy-MM` months, keyed by `yyyy-MM`. */
    @Synchronized
    fun categoryActivity(fromMonth: String, toMonth: String): Map<String, Map<String, Long>> {
        val from = parseMonth(fromMonth) ?: return emptyMap()
        val to = parseMonth(toMonth) ?: return emptyMap()
        return categoryActivity(from, to).mapKeys { (month, _) -> String.format(java.util.Locale.ROOT, "%04d-%02d", month / 100, month % 100) }
    }

    /**
     * Upstream `getFirstActivityMonth`: the earliest month up to [endMonth] with a budget row or an
     * on-budget transaction for [categoryId], as `yyyy-MM`, or null when there is none.
     */
    @Synchronized
    fun firstActivityMonth(categoryId: String, endMonth: String): String? {
        val end = parseMonth(endMonth) ?: return null
        val table = budgetTable()
        val budgetMonths = if (table == null) null else database.rawQuery(
            "SELECT MIN(month) FROM $table WHERE category = ? AND month <= CAST(? AS INTEGER)", arrayOf(categoryId, end.toString()),
        ).use { cursor -> if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getInt(0) else null }
        val transactionMonth = database.rawQuery(
            """
                SELECT MIN(t.date / 100)
                FROM transactions t
                LEFT JOIN category_mapping cm ON cm.id = t.category
                LEFT JOIN accounts a ON a.id = t.acct
                LEFT JOIN transactions p ON p.id = t.parent_id
                WHERE (t.tombstone = 0 OR t.tombstone IS NULL)
                  AND (t.isChild = 0 OR t.isChild IS NULL OR
                       (p.id IS NOT NULL AND (p.tombstone = 0 OR p.tombstone IS NULL)))
                  AND (t.isParent = 0 OR t.isParent IS NULL)
                  AND COALESCE(cm.transferId, t.category) = ? AND a.offbudget = 0
                  AND (t.date / 100) <= CAST(? AS INTEGER)
            """.trimIndent(), arrayOf(categoryId, end.toString()),
        ).use { cursor -> if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getInt(0) else null }
        val first = listOfNotNull(budgetMonths, transactionMonth).minOrNull() ?: return null
        return String.format(java.util.Locale.ROOT, "%04d-%02d", first / 100, first % 100)
    }

    /**
     * Actual's budget range ([BudgetRange]): the earliest non-child dated transaction, deleted or
     * off budget included, as upstream `createAllBudgets` queries it.
     */
    @Synchronized
    fun budgetRange(current: java.time.YearMonth = java.time.YearMonth.now()): ClosedRange<java.time.YearMonth> {
        val earliest = database.rawQuery(
            "SELECT MIN(date) FROM transactions WHERE isChild = 0 AND date IS NOT NULL", null,
        ).use { cursor -> if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else null }
            ?.let { date -> runCatching { java.time.YearMonth.of((date / 10_000).toInt(), (date / 100 % 100).toInt()) }.getOrNull() }
        return BudgetRange.of(earliest, current, latestAllocatedMonth())
    }

    /**
     * Upstream `getLatestAllocatedMonth`: the latest month with a non-zero amount for a live category
     * in the active budget type's table (envelope and tracking amounts extend their own range).
     */
    private fun latestAllocatedMonth(): java.time.YearMonth? {
        val table = budgetTable() ?: return null
        val month = database.rawQuery(
            """SELECT MAX(b.month) FROM $table b JOIN categories c ON c.id = b.category
                WHERE (c.tombstone = 0 OR c.tombstone IS NULL) AND b.amount != 0""", null,
        ).use { cursor -> if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else null } ?: return null
        return runCatching { java.time.YearMonth.of((month / 100).toInt(), (month % 100).toInt()) }.getOrNull()
    }

    /**
     * Actual's `must-category-transfer`: deleting [categoryId] needs a transfer target when a live
     * transaction maps to it through `category_mapping`, or a month of the budget range has a
     * non-zero budget amount for it.
     */
    @Synchronized
    fun categoryDeleteRequiresTransfer(categoryId: String, current: java.time.YearMonth = java.time.YearMonth.now()): Boolean {
        if (hasTable("category_mapping")) {
            val used = database.rawQuery(
                """SELECT 1 FROM transactions t
                    LEFT JOIN category_mapping cm ON cm.id = t.category
                    WHERE cm.transferId = ? AND t.tombstone = 0 LIMIT 1""",
                arrayOf(categoryId),
            ).use { it.moveToFirst() }
            if (used) return true
        }
        val table = budgetTable() ?: return false
        val range = budgetRange(current)
        val from = range.start.year * 100 + range.start.monthValue
        val to = range.endInclusive.year * 100 + range.endInclusive.monthValue
        return database.rawQuery(
            "SELECT 1 FROM $table WHERE category = ? AND month BETWEEN ? AND ? AND amount != 0 LIMIT 1",
            arrayOf(categoryId, from.toString(), to.toString()),
        ).use { it.moveToFirst() }
    }

    /** `category_mapping` rows that currently resolve to [categoryId], its own row included. */
    @Synchronized
    fun categoryMappingsTo(categoryId: String): List<String> {
        if (!hasTable("category_mapping")) return emptyList()
        return database.rawQuery("SELECT id FROM category_mapping WHERE transferId = ? ORDER BY id", arrayOf(categoryId)).use { cursor ->
            buildList { while (cursor.moveToNext()) add(cursor.getString(0)) }
        }
    }

    /** Month walk matching Actuali iOS BudgetDatabase.budgetWalk. */
    @Synchronized
    fun fetchBudgetMonth(month: String): ActualBudgetMonth {
        val target = parseMonth(month) ?: throw IllegalArgumentException("Month must be yyyy-MM")
        val table = budgetTable()
        val envelope = table != "reflect_budgets"
        data class BudgetRow(val amount: Long, val flag: Boolean, val goal: Long?, val longGoal: Boolean)
        val budgets = mutableMapOf<Int, MutableMap<String, BudgetRow>>()
        if (table != null) database.rawQuery(
            "SELECT month, category, amount, carryover, goal, long_goal FROM $table WHERE month <= ?",
            arrayOf(target.toString()),
        ).use { cursor -> while (cursor.moveToNext()) {
            val m = cursor.intOrZero(0)
            val category = cursor.stringOrNull(1) ?: continue
            budgets.getOrPut(m) { mutableMapOf() }[category] = BudgetRow(
                cursor.longOrZero(2), cursor.intOrZero(3) == 1,
                if (cursor.isNull(4)) null else cursor.getLong(4), cursor.intOrZero(5) == 1,
            )
        } }

        val spent = categoryActivity(0, target)

        val buffered = mutableMapOf<Int, Long>()
        if (envelope && hasTable("zero_budget_months")) database.rawQuery(
            "SELECT id, buffered FROM zero_budget_months", null,
        ).use { cursor -> while (cursor.moveToNext()) {
            val m = cursor.getString(0).filter(Char::isDigit).toIntOrNull() ?: continue
            if (m % 100 in 1..12 && m <= target) buffered[m] = cursor.longOrZero(1)
        } }

        data class Cat(val id: String, val name: String, val group: String, val income: Boolean, val hidden: Boolean, val sort: Double,
            val goalDef: String?, val templateSource: String?, val cleanupDef: String?)
        data class Group(val id: String, val name: String, val hidden: Boolean, val sort: Double)
        val categories = mutableListOf<Cat>()
        database.rawQuery("SELECT id,name,cat_group,is_income,hidden,sort_order,goal_def,template_settings,cleanup_def FROM categories WHERE tombstone = 0 OR tombstone IS NULL", null).use { c ->
            while (c.moveToNext()) categories += Cat(c.getString(0), c.stringOrNull(1) ?: "Unknown", c.stringOrNull(2) ?: "", c.intOrZero(3) == 1, c.intOrZero(4) == 1, c.doubleOrZero(5),
                c.stringOrNull(6), c.stringOrNull(7)?.let { raw -> runCatching { JSONObject(raw).optString("source") }.getOrNull() }, c.stringOrNull(8))
        }
        val groups = mutableMapOf<String, Group>()
        database.rawQuery("SELECT id,name,hidden,sort_order FROM category_groups WHERE tombstone = 0 OR tombstone IS NULL", null).use { c ->
            while (c.moveToNext()) groups[c.getString(0)] = Group(c.getString(0), c.stringOrNull(1) ?: "Unknown", c.intOrZero(2) == 1, c.doubleOrZero(3))
        }
        val incomeIds = categories.filter(Cat::income).mapTo(mutableSetOf(), Cat::id)
        val expenseIds = categories.filterNot(Cat::income).mapTo(mutableSetOf(), Cat::id)
        // Actual only builds months from its budget range start; older rows and activity don't count.
        val earliest = budgetRange().start.let { it.year * 100 + it.monthValue }
        var running = mutableMapOf<String, Long>()
        var priorFlags = mutableMapOf<String, Boolean>()
        var toBudget = 0L
        var priorBuffered = 0L
        var fromLastMonth = 0L
        var lastMonthOverspent = 0L
        val autoBuffers = mutableMapOf<Int, Long>()
        val leftovers = mutableMapOf<Int, Map<String, Long>>()
        var cursorMonth = earliest
        while (cursorMonth <= target) {
            val monthBudgets = budgets[cursorMonth].orEmpty()
            val monthSpent = spent[cursorMonth].orEmpty()
            if (envelope) {
                val income = incomeIds.sumOf { monthSpent[it] ?: 0 }
                val automaticBuffer = incomeIds.sumOf { if (monthBudgets[it]?.flag == true) monthSpent[it] ?: 0 else 0 }
                val assigned = expenseIds.sumOf { monthBudgets[it]?.amount ?: 0 }
                val overspent = expenseIds.sumOf { if (priorFlags[it] == true) 0 else minOf(0, running[it] ?: 0) }
                autoBuffers[cursorMonth] = automaticBuffer
                val held = (buffered[cursorMonth] ?: 0).takeIf { it != 0L } ?: automaticBuffer
                fromLastMonth = toBudget + priorBuffered
                lastMonthOverspent = overspent
                toBudget = income + fromLastMonth + overspent - assigned - held
                priorBuffered = held
            }
            val touched = monthBudgets.keys + monthSpent.keys + running.keys
            val next = mutableMapOf<String, Long>()
            val nextFlags = mutableMapOf<String, Boolean>()
            touched.forEach { id ->
                val prior = running[id] ?: 0
                val contribution = when {
                    priorFlags[id] == true -> prior
                    envelope -> maxOf(0, prior)
                    else -> 0
                }
                next[id] = (monthBudgets[id]?.amount ?: 0) + (monthSpent[id] ?: 0) + contribution
                nextFlags[id] = monthBudgets[id]?.flag == true
            }
            running = next
            priorFlags = nextFlags
            leftovers[cursorMonth] = next
            cursorMonth = nextMonth(cursorMonth)
        }
        val targetBudgets = budgets[target].orEmpty()
        val targetSpent = spent[target].orEmpty()
        val expenses = categories.filterNot(Cat::income).mapNotNull { cat ->
            val group = groups[cat.group] ?: return@mapNotNull null
            val budgeted = targetBudgets[cat.id]?.amount ?: 0
            val activity = targetSpent[cat.id] ?: 0
            val available = leftovers[target]?.get(cat.id) ?: (budgeted + activity)
            ActualCategoryBudget(month, cat.id, cat.name, cat.group, group.name, group.sort, cat.sort,
                budgeted, activity, available, available - budgeted - activity, cat.hidden, group.hidden,
                targetBudgets[cat.id]?.goal, targetBudgets[cat.id]?.longGoal == true, targetBudgets[cat.id]?.flag == true,
                cat.goalDef, cat.templateSource, cat.cleanupDef)
        }.sortedWith(compareBy(ActualCategoryBudget::groupSortOrder, ActualCategoryBudget::categorySortOrder))
        val incomes = categories.filter(Cat::income).mapNotNull { cat ->
            val group = groups[cat.group] ?: return@mapNotNull null
            ActualIncomeBudget(month, cat.id, cat.name, group.name, cat.sort,
                targetBudgets[cat.id]?.amount ?: 0, targetSpent[cat.id] ?: 0, cat.hidden, group.hidden,
                targetBudgets[cat.id]?.flag == true)
        }.sortedBy(ActualIncomeBudget::sortOrder)
        return ActualBudgetMonth(
            month,
            expenses.filterNot { it.hidden || it.groupHidden },
            incomes.filterNot { it.hidden || it.groupHidden },
            if (envelope) toBudget else null,
            expenses.filter { it.hidden || it.groupHidden },
            incomes.filter { it.hidden || it.groupHidden },
            if (envelope) buffered[target] ?: 0 else 0,
            if (envelope) autoBuffers[target] ?: 0 else 0,
            fromLastMonth,
            lastMonthOverspent,
        )
    }

    private fun budgetTable(): String? {
        val zero = hasTable("zero_budgets")
        val reflect = hasTable("reflect_budgets")
        if (!zero || !reflect) return when { zero -> "zero_budgets"; reflect -> "reflect_budgets"; else -> null }
        val tracking = if (hasTable("preferences")) database.rawQuery(
            "SELECT value FROM preferences WHERE id = 'budgetType'", null,
        ).use { it.moveToFirst() && it.getString(0) in setOf("tracking", "report") } else false
        return if (tracking) "reflect_budgets" else "zero_budgets"
    }

    private fun columns(table: String): Set<String> =
        database.rawQuery("PRAGMA table_info(${quoteIdentifier(table)})", null).use { cursor ->
            val name = cursor.getColumnIndexOrThrow("name")
            buildSet { while (cursor.moveToNext()) add(cursor.getString(name)) }
        }

    private fun hasTable(name: String) = database.rawQuery(
        "SELECT 1 FROM sqlite_master WHERE type='table' AND name=?", arrayOf(name),
    ).use { it.moveToFirst() }

    private fun parseMonth(value: String): Int? {
        val parts = value.split('-')
        val year = parts.getOrNull(0)?.toIntOrNull() ?: return null
        val month = parts.getOrNull(1)?.toIntOrNull()?.takeIf { it in 1..12 } ?: return null
        return year * 100 + month
    }

    private fun nextMonth(value: Int): Int = if (value % 100 == 12) (value / 100 + 1) * 100 + 1 else value + 1

    private fun android.database.Cursor.toActualTransaction() = ActualTransaction(
        id = getString(getColumnIndexOrThrow("id")),
        accountId = string("acct") ?: "",
        date = int("date"),
        amountCents = long("amount"),
        payeeId = string("description"),
        payeeName = string("payee_name"),
        categoryId = string("category"),
        categoryName = string("category_name"),
        notes = string("notes"),
        cleared = int("cleared") == 1,
        reconciled = int("reconciled") == 1,
        transferId = string("transferred_id"),
        isParent = int("isParent") == 1,
        parentId = string("parent_id"),
        tombstone = int("tombstone") == 1,
        sortOrder = doubleOrNull("sort_order"),
        importedPayee = string("imported_description"),
        scheduleId = string("schedule"),
        transferAccountId = string("transfer_acct"),
        startingBalance = int("starting_balance_flag") == 1,
        categoryIsIncome = intOrNull(getColumnIndexOrThrow("category_is_income"))?.let { it == 1 },
        financialId = string("financial_id"),
        pending = int("pending") == 1,
        rawSyncedData = string("raw_synced_data"),
    )

    private fun android.database.Cursor.string(name: String) = stringOrNull(getColumnIndexOrThrow(name))
    private fun android.database.Cursor.int(name: String) = intOrZero(getColumnIndexOrThrow(name))
    private fun android.database.Cursor.long(name: String) = longOrZero(getColumnIndexOrThrow(name))
    private fun android.database.Cursor.doubleOrNull(name: String): Double? =
        getColumnIndexOrThrow(name).let { if (isNull(it)) null else getDouble(it) }
    private fun android.database.Cursor.stringOrNull(index: Int): String? = if (isNull(index)) null else getString(index)
    private fun android.database.Cursor.intOrNull(index: Int): Int? = if (isNull(index)) null else getInt(index)
    private fun android.database.Cursor.longOrNull(index: Int): Long? = if (isNull(index)) null else getLong(index)
    private fun android.database.Cursor.intOrZero(index: Int): Int = if (isNull(index)) 0 else getInt(index)
    private fun android.database.Cursor.longOrZero(index: Int): Long = if (isNull(index)) 0 else getLong(index)
    private fun android.database.Cursor.doubleOrZero(index: Int): Double = if (isNull(index)) 0.0 else getDouble(index)

    @Synchronized
    fun insertMessages(messages: List<CrdtMessage>): List<CrdtMessage> = transaction {
        insertMessageRows(messages)
    }

    @Synchronized
    fun getMessagesSince(since: String): List<CrdtMessage> {
        val messages = mutableListOf<CrdtMessage>()
        database.rawQuery(
            """
                SELECT timestamp, dataset, row, column, value
                FROM messages_crdt
                WHERE timestamp > ?
                ORDER BY timestamp
            """.trimIndent(),
            arrayOf(since),
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val timestamp = HlcTimestamp.parse(cursor.getString(0)) ?: continue
                messages += CrdtMessage(
                    timestamp,
                    cursor.getString(1),
                    cursor.getString(2),
                    cursor.getString(3),
                    cursor.getString(4),
                )
            }
        }
        return messages
    }

    @Synchronized
    fun maxMessageTimestamp(): String? = database.rawQuery(
        "SELECT MAX(timestamp) FROM messages_crdt",
        null,
    ).use { cursor -> if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getString(0) else null }

    /** Log entries newer than [timestamp]; with a sync marker, the edits that haven't reached the server. */
    @Synchronized
    fun messageCountAfter(timestamp: String): Int = database.rawQuery(
        "SELECT COUNT(*) FROM messages_crdt WHERE timestamp > ?",
        arrayOf(timestamp),
    ).use { cursor -> if (cursor.moveToFirst()) cursor.getInt(0) else 0 }

    /** Newest parseable message-log timestamp; writers' clocks advance past it before each send. */
    fun messageLogHighWater(): HlcTimestamp? = maxMessageTimestamp()?.let(HlcTimestamp::parse)

    @Synchronized
    fun filterNewMessages(messages: List<CrdtMessage>): List<CrdtMessage> =
        messages.filterNot(::hasSameOrNewerCellMessage)

    @Synchronized
    fun applyMessages(messages: List<CrdtMessage>) = transaction {
        applyMessageRows(messages, syncableSchema())
    }

    @Synchronized
    fun applyLocalMessages(messages: List<CrdtMessage>): List<CrdtMessage> = transaction {
        applyMessageRows(messages, syncableSchema())
        insertMessageRows(messages)
    }

    internal data class Undo(
        val inverse: List<CrdtMessage>,
        val logBoundary: Long,
        val watchedRows: Set<Pair<String, String>>,
    )

    /** Called within localWrite so capture, application and the log boundary commit together. */
    internal fun applyUndoableMessages(
        messages: List<CrdtMessage>,
        dependencies: Set<Pair<String, String>> = emptySet(),
    ): Undo {
        val rows = messages.groupBy { it.dataset to it.row }
        val inverse = rows.flatMap { (key, rowMessages) ->
            val (dataset, id) = key
            val cells = rowMessages.distinctBy(CrdtMessage::column)
            val columns = cells.map { quoteIdentifier(it.column) }.toTypedArray()
            database.query(quoteIdentifier(dataset), columns, "id = ?", arrayOf(id), null, null, null).use { cursor ->
                if (cursor.moveToFirst()) {
                    cells.mapIndexed { index, cell ->
                        val value = when (cursor.getType(index)) {
                            Cursor.FIELD_TYPE_NULL -> null
                            Cursor.FIELD_TYPE_INTEGER -> cursor.getLong(index)
                            Cursor.FIELD_TYPE_FLOAT -> cursor.getDouble(index)
                            Cursor.FIELD_TYPE_STRING -> cursor.getString(index)
                            else -> error("Unsupported undo cell type")
                        }
                        cell.copy(value = CrdtValue.serialize(value))
                    }
                } else {
                    // Actual zeros amounts in newly created budget rows. For an absent mapping,
                    // NULL restores the identity fallback used by the transaction read views.
                    when (dataset) {
                        "zero_budgets", "reflect_budgets" -> cells.filter { it.column == "amount" }
                            .map { it.copy(value = CrdtValue.serialize(0L)) }
                        "payee_mapping", "category_mapping" -> cells.map { it.copy(value = CrdtValue.serialize(null)) }
                        else -> error("Cannot undo a new row in $dataset")
                    }
                }
            }
        }
        applyLocalMessages(messages)
        val boundary = DatabaseUtils.longForQuery(database, "SELECT COALESCE(MAX(rowid), 0) FROM messages_crdt", null)
        return Undo(inverse, boundary, rows.keys + dependencies)
    }

    internal fun restoreUndo(undo: Undo, timestamp: () -> HlcTimestamp): Boolean = localWrite {
        // Insertion order catches a newly received winner whose HLC predates the original mutation.
        val conflict = database.rawQuery(
            "SELECT dataset, row FROM messages_crdt WHERE rowid > ?",
            arrayOf(undo.logBoundary.toString()),
        ).use { cursor ->
            while (cursor.moveToNext()) {
                if ((cursor.getString(0) to cursor.getString(1)) in undo.watchedRows) return@use true
            }
            false
        }
        if (conflict) return@localWrite false
        applyLocalMessages(undo.inverse.map { it.copy(timestamp = timestamp()) })
        true
    }

    /**
     * The receive-side operation: select per-cell winners, apply them, and
     * deduplicate the complete server batch in one SQLite transaction.
     */
    @Synchronized
    fun receiveMessages(messages: List<CrdtMessage>): ReceiveResult = transaction {
        val winners = messages.filterNot(::hasSameOrNewerCellMessage)
        applyMessageRows(winners, syncableSchema(), deferUnknown = true)
        ReceiveResult(winners, insertMessageRows(messages))
    }

    @Synchronized
    fun deriveMerkleFromMessageLog(): MerkleTree {
        val buckets = mutableMapOf<Long, Int>()
        database.rawQuery("SELECT timestamp FROM messages_crdt", null).use { cursor ->
            while (cursor.moveToNext()) {
                val timestamp = cursor.getString(0)
                val minute = HlcTimestamp.minutesSinceEpoch(timestamp) ?: continue
                val millis = minute * 60_000
                buckets[millis] = (buckets[millis] ?: 0) xor MurmurHash3.hash(timestamp).toInt()
            }
        }
        return MerkleTree.building(buckets).pruned()
    }

    @Synchronized
    fun loadClock(): ClockRecord? = database.rawQuery(
        "SELECT clock FROM messages_clock WHERE id = 1",
        null,
    ).use { cursor ->
        if (!cursor.moveToFirst() || cursor.isNull(0)) return@use null
        val raw = cursor.getString(0)
        runCatching {
            val json = JSONObject(raw)
            ClockRecord(json.optString("timestamp"), MerkleJson.decode(json.getJSONObject("merkle").toString()))
        }.getOrElse {
            runCatching { ClockRecord("", MerkleJson.decode(raw)) }.getOrNull()
        }
    }

    @Synchronized
    fun saveClock(clock: ClockRecord) = transaction {
        database.execSQL("CREATE TABLE IF NOT EXISTS messages_clock (id INTEGER PRIMARY KEY, clock TEXT)")
        val json = "{\"timestamp\":\"${clock.timestamp}\",\"merkle\":${MerkleJson.encode(clock.merkle)}}"
        val values = ContentValues().apply {
            put("id", 1)
            put("clock", json)
        }
        database.insertWithOnConflict("messages_clock", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    /** Save a sync boundary against the current log under the writer lock, including concurrent local edits. */
    @Synchronized
    internal fun saveClockFromMessageLog(timestamp: String) = transaction {
        val current = localMerkleAfter(emptyList())
        saveClock(ClockRecord(timestamp, current.tree.root))
        localMerkle = current
    }

    private fun finishLocalMessages(inserted: List<CrdtMessage>) {
        if (inserted.isEmpty()) return
        val current = localMerkleAfter(inserted)
        saveClock(ClockRecord(inserted.maxOf { it.timestamp }.toString(), current.tree.root))
        localMerkle = current
    }

    /** Called only while holding this wrapper's monitor and the SQLite writer transaction. */
    private fun localMerkleAfter(inserted: List<CrdtMessage>): LocalMerkle {
        // data_version counters restart when Android replaces a pooled connection. TEMP
        // schema belongs to that physical connection and disappears with it. A missing
        // marker invalidates even a coincidentally equal version counter. Nothing enters
        // the budget's persistent schema or its exported archive.
        val sameConnection = database.rawQuery(
            "SELECT 1 FROM sqlite_temp_master WHERE type = 'table' AND name = 'actua_local_merkle_connection'",
            null,
        ).use { it.moveToFirst() }
        if (!sameConnection) {
            localMerkle = null
            database.execSQL("CREATE TEMP TABLE actua_local_merkle_connection (present INTEGER)")
        }
        // Write transactions pin Android's primary SQLite connection and exclude other writers.
        // data_version is connection-local: compare it only here, on that same connection.
        val version = database.rawQuery("PRAGMA main.data_version", null).use {
            check(it.moveToFirst())
            it.getLong(0)
        }
        val baseline = localMerkle?.takeIf { it.dataVersion == version }
        val tree = if (baseline == null) {
            // Cold open, remote insertion or another connection's commit: repair from the
            // authoritative log, which already includes this batch. Do not insert it twice.
            deriveMerkleFromMessageLog()
        } else {
            inserted.fold(baseline.tree) { current, message -> current.inserting(message.timestamp) }.pruned()
        }
        return LocalMerkle(tree, version)
    }

    private fun hasSameOrNewerCellMessage(message: CrdtMessage): Boolean = database.rawQuery(
        """
            SELECT 1 FROM messages_crdt
            WHERE dataset = ? AND row = ? AND column = ? AND timestamp >= ?
            LIMIT 1
        """.trimIndent(),
        arrayOf(message.dataset, message.row, message.column, message.timestamp.toString()),
    ).use { it.moveToFirst() }

    private fun insertMessageRows(messages: List<CrdtMessage>): List<CrdtMessage> {
        val inserted = mutableListOf<CrdtMessage>()
        messages.forEach { message ->
            val values = ContentValues().apply {
                put("timestamp", message.timestamp.toString())
                put("dataset", message.dataset)
                put("row", message.row)
                put("column", message.column)
                put("value", message.value)
            }
            val result = database.insertWithOnConflict(
                "messages_crdt",
                null,
                values,
                SQLiteDatabase.CONFLICT_IGNORE,
            )
            if (result != -1L) inserted += message
        }
        if (localWriteDepth > 0) {
            if (batchDepth > 0) batchInserted += inserted else finishLocalMessages(inserted)
        } else if (inserted.isNotEmpty()) localMerkle = null
        return inserted
    }

    private fun applyMessageRows(
        messages: List<CrdtMessage>,
        schema: Map<String, Set<String>>,
        deferUnknown: Boolean = false,
    ) {
        messages.sortedBy(CrdtMessage::timestamp).forEach { message ->
            // Inbound cells for schema or value formats from a newer Actual are kept for a later
            // upgrade (and for the snapshot Actua uploads); locally written cells are never deferred.
            if (deferUnknown && PendingMessages.shouldDefer(schema, message.dataset, message.column, message.value)) {
                PendingMessages.defer(
                    database, message.dataset, message.row, message.column, message.timestamp.toString(), message.value,
                )
                return@forEach
            }
            val columns = schema[message.dataset] ?: return@forEach
            if (message.column !in columns) return@forEach
            upsertValue(message)
        }
    }

    private fun upsertValue(message: CrdtMessage) {
        val values = ContentValues().apply { putCrdtValue(message.column, CrdtValue.deserialize(message.value)) }
        val updated = database.update(
            quoteIdentifier(message.dataset),
            values,
            "id = ?",
            arrayOf(message.row),
        )
        if (updated == 0) {
            values.put("id", message.row)
            try {
                database.insertOrThrow(quoteIdentifier(message.dataset), null, values)
            } catch (error: SQLiteConstraintException) {
                // Another cell in this batch may have created the row first.
                database.update(
                    quoteIdentifier(message.dataset),
                    values.apply { remove("id") },
                    "id = ?",
                    arrayOf(message.row),
                )
            }
        }
    }

    private fun ContentValues.putCrdtValue(column: String, value: CrdtValue) {
        when (value) {
            CrdtValue.Null -> putNull(column)
            is CrdtValue.Integer -> put(column, value.value)
            is CrdtValue.Decimal -> put(column, value.value)
            is CrdtValue.Text -> put(column, value.value)
        }
    }

    private fun syncableSchema(): Map<String, Set<String>> {
        val schema = mutableMapOf<String, Set<String>>()
        database.rawQuery("SELECT name FROM sqlite_master WHERE type = 'table'", null).use { tables ->
            while (tables.moveToNext()) {
                val table = tables.getString(0)
                if (table in internalTables || table.startsWith("sqlite_")) continue
                val columns = mutableSetOf<String>()
                database.rawQuery("PRAGMA table_info(${quoteIdentifier(table)})", null).use { cursor ->
                    val nameIndex = cursor.getColumnIndexOrThrow("name")
                    while (cursor.moveToNext()) columns += cursor.getString(nameIndex)
                }
                if ("id" in columns) schema[table] = columns
            }
        }
        return schema
    }

    private fun quoteIdentifier(value: String): String = "\"${value.replace("\"", "\"\"")}\""

    /**
     * Reserve newly seen capture identities in the writer's existing transaction. A rollback
     * removes both the receipts and ledger/messages. No amount, payee or account detail is stored.
     * The table intentionally has no "id" column: StoredMessageReplay.schema excludes it from
     * Actual's syncable schema. File backups carry the receipts with their matching ledger.
     */
    @Synchronized
    internal fun reserveCaptureReceipts(queueIds: Set<String>): Set<String> {
        if (queueIds.isEmpty()) return emptySet()
        check(database.inTransaction()) { "Capture receipts require an active ledger transaction" }
        database.execSQL("CREATE TABLE IF NOT EXISTS groschen_local_capture_receipts (queue_id TEXT NOT NULL PRIMARY KEY)")
        val existing = queueIds.chunked(250).flatMapTo(mutableSetOf()) { ids ->
            val bound = ids.joinToString(",") { "?" }
            database.rawQuery("SELECT queue_id FROM groschen_local_capture_receipts WHERE queue_id IN ($bound)", ids.toTypedArray())
                .use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.getString(0)) } }
        }
        val fresh = queueIds - existing
        fresh.forEach { opaqueId ->
            database.execSQL("INSERT INTO groschen_local_capture_receipts (queue_id) VALUES (?)", arrayOf(opaqueId))
        }
        return fresh
    }

    /**
     * Runs [block] in one SQLite transaction. The writers' own transactions nest inside it, so
     * messages from several writers commit together or not at all.
     */
    @Synchronized
    fun <T> atomically(block: () -> T): T = transaction(block)

    /**
     * Writers opt into atomic row/log/clock persistence. Raw log/receive APIs keep their
     * recovery semantics outside this scope; their inserts invalidate the local baseline.
     */
    @Synchronized
    internal fun <T> localWrite(block: () -> T): T = transaction {
        localWriteDepth++
        try {
            block()
        } finally {
            localWriteDepth--
        }
    }

    /**
     * Runs [block] as one SQLite transaction in which every local write is applied as usual but the
     * clock and Merkle tree are saved once, for all inserted messages, when the outermost batch
     * ends. A failure rolls back every row of the batch.
     */
    @Synchronized
    internal fun <T> batchLocalWrite(block: () -> T): T = localWrite {
        val outermost = batchDepth == 0
        batchDepth++
        try {
            val result = block()
            if (outermost) {
                batchDepth--
                try { finishLocalMessages(batchInserted.toList()) } finally { batchDepth++ }
            }
            result
        } finally {
            batchDepth--
            if (outermost) batchInserted.clear()
        }
    }

    private inline fun <T> transaction(block: () -> T): T {
        val outermost = !database.inTransaction()
        if (outermost) transactionFailed = false
        database.beginTransaction()
        var successful = false
        return try {
            val result = block()
            database.setTransactionSuccessful()
            successful = true
            result
        } finally {
            // A failed nested transaction poisons its parent even if its caller catches the
            // exception and writes again. Never retain a tree containing rolled-back rows.
            if (!successful) transactionFailed = true
            try {
                database.endTransaction()
            } catch (error: Throwable) {
                localMerkle = null
                throw error
            } finally {
                if (outermost && transactionFailed) localMerkle = null
            }
        }
    }

    data class ReceiveResult(
        val appliedMessages: List<CrdtMessage>,
        val insertedMessages: List<CrdtMessage>,
    )

    data class ClockRecord(val timestamp: String, val merkle: MerkleNode)

    companion object {
        const val BUDGET_TYPE_ENVELOPE = "envelope"
        const val BUDGET_TYPE_TRACKING = "tracking"
        const val CREDIT_CARD_PREFERENCE_PREFIX = "actuali:credit_card:"
        const val LOAN_PREFERENCE_PREFIX = "actuali:loan:"

        private fun JSONObject.optStringOrNull(key: String): String? =
            if (has(key) && !isNull(key)) getString(key) else null

        private fun JSONObject.optLongOrNull(key: String): Long? =
            if (has(key) && !isNull(key)) getLong(key) else null

        /** Decodes Actuali's `LoanConfig` JSON; throws on missing or invalid required terms. */
        fun parseLoanConfig(value: String): LoanConfig = JSONObject(value).let { json ->
            LoanConfig(
                originalBalanceCents = json.getLong("originalBalance"),
                annualRatePercent = json.getDouble("annualRatePercent"),
                minimumPaymentCents = json.getLong("minimumPayment"),
                escrowOrFeesCents = json.optLongOrNull("escrowOrFees")?.takeIf { it > 0 },
                categoryId = json.optStringOrNull("categoryId"),
                targetSnoozedMonth = json.optStringOrNull("targetSnoozedMonth"),
                termMonths = json.optLongOrNull("termMonths")?.toInt(),
                paymentDay = json.optLongOrNull("paymentDay")?.toInt(),
                startDate = json.optLongOrNull("startDate")?.toInt(),
                paymentFrequency = com.azimulkabir.actua.model.LoanPaymentFrequency.fromJson(json.optStringOrNull("paymentFrequency")),
                secondPaymentDay = json.optLongOrNull("secondPaymentDay")?.toInt(),
            )
        }

        fun encodeLoanConfig(config: LoanConfig): String = JSONObject().apply {
            put("originalBalance", config.originalBalanceCents)
            put("annualRatePercent", config.annualRatePercent)
            put("minimumPayment", config.minimumPaymentCents)
            config.escrowOrFeesCents?.let { put("escrowOrFees", it) }
            config.categoryId?.let { put("categoryId", it) }
            config.targetSnoozedMonth?.let { put("targetSnoozedMonth", it) }
            config.termMonths?.let { put("termMonths", it) }
            config.paymentDay?.let { put("paymentDay", it) }
            config.startDate?.let { put("startDate", it) }
            if (config.paymentFrequency != com.azimulkabir.actua.model.LoanPaymentFrequency.MONTHLY) {
                put("paymentFrequency", config.paymentFrequency.jsonValue)
            }
            config.secondPaymentDay?.let { put("secondPaymentDay", it) }
        }.toString()
        const val HIDE_RECONCILED_PREFERENCE_PREFIX = "hide-reconciled-"

        /** The id Actual 26.11 uses for the All Accounts list: its preference is `hide-reconciled-all`. */
        const val ALL_ACCOUNTS_VIEW_ID = "all"
        private const val transactionSearchClause = """
            AND (
                COALESCE(pa.name, p.name, cpa.name, cp.name,
                         CASE WHEN t.isParent = 1 THEN 'Split' ELSE '' END) LIKE ? ESCAPE '\'
                OR COALESCE(c.name, CASE WHEN t.isParent = 1 THEN 'Split' ELSE 'Uncategorized' END) LIKE ? ESCAPE '\'
                OR t.notes LIKE ? ESCAPE '\'
                OR t.imported_description LIKE ? ESCAPE '\'
                OR EXISTS (SELECT 1 FROM accounts a WHERE a.id = t.acct AND a.name LIKE ? ESCAPE '\')
                /*PARENT_EXTRA*/
                OR (t.isParent = 1 AND EXISTS (
                    SELECT 1 FROM transactions child
                    LEFT JOIN payee_mapping spm ON spm.id = child.description
                    LEFT JOIN payees sp ON sp.id = COALESCE(spm.targetId, child.description)
                        AND (sp.tombstone = 0 OR sp.tombstone IS NULL)
                    LEFT JOIN accounts sa ON sa.id = sp.transfer_acct
                    LEFT JOIN category_mapping scm ON scm.id = child.category
                    LEFT JOIN categories sc ON sc.id = COALESCE(scm.transferId, child.category)
                        AND (sc.tombstone = 0 OR sc.tombstone IS NULL)
                    WHERE child.parent_id = t.id AND child.isChild = 1
                      AND (child.tombstone = 0 OR child.tombstone IS NULL)
                      AND (sp.name LIKE ? ESCAPE '\' OR child.notes LIKE ? ESCAPE '\'
                           OR child.imported_description LIKE ? ESCAPE '\'
                           OR sa.name LIKE ? ESCAPE '\' OR sc.name LIKE ? ESCAPE '\'
                           /*CHILD_EXTRA*/)
                ))
            )
        """

        private const val transactionSelect = """
            SELECT t.id, t.isParent, t.isChild, t.acct, c.id AS category, t.amount,
                   p.id AS description, t.notes, t.date,
                   t.imported_description, t.schedule,
                   t.transferred_id, t.cleared, t.reconciled, t.sort_order,
                   t.tombstone, t.parent_id,
                   COALESCE(pa.name, p.name, cpa.name, cp.name) AS payee_name,
                   c.name AS category_name, p.transfer_acct AS transfer_acct,
                   t.starting_balance_flag, c.is_income AS category_is_income,
                   t.financial_id, t.pending, t.raw_synced_data
            FROM transactions t
            LEFT JOIN payee_mapping pm ON pm.id = t.description
            LEFT JOIN payees p ON p.id = COALESCE(pm.targetId, t.description)
                AND (p.tombstone = 0 OR p.tombstone IS NULL)
            LEFT JOIN accounts pa ON pa.id = p.transfer_acct
                AND (pa.tombstone = 0 OR pa.tombstone IS NULL)
            LEFT JOIN (
                SELECT ct.parent_id,
                       CASE WHEN COUNT(DISTINCT ct.description) = 1
                            THEN MIN(ct.description) END AS payee
                FROM transactions ct
                WHERE ct.isChild = 1
                  AND (ct.tombstone = 0 OR ct.tombstone IS NULL)
                  AND ct.description IS NOT NULL
                GROUP BY ct.parent_id
            ) child_payee ON t.isParent = 1 AND child_payee.parent_id = t.id
            LEFT JOIN payee_mapping cpm ON cpm.id = child_payee.payee
            LEFT JOIN payees cp ON cp.id = COALESCE(cpm.targetId, child_payee.payee)
                AND (cp.tombstone = 0 OR cp.tombstone IS NULL)
            LEFT JOIN accounts cpa ON cpa.id = cp.transfer_acct
                AND (cpa.tombstone = 0 OR cpa.tombstone IS NULL)
            LEFT JOIN category_mapping cm ON cm.id = t.category
            LEFT JOIN categories c ON c.id = COALESCE(cm.transferId, t.category)
                AND (c.tombstone = 0 OR c.tombstone IS NULL)
            LEFT JOIN accounts acc ON acc.id = t.acct
            WHERE (t.tombstone = 0 OR t.tombstone IS NULL)
              AND (t.isChild = 0 OR t.isChild IS NULL)
              AND t.date IS NOT NULL AND t.acct IS NOT NULL
        """

        private const val transactionChildSelect = """
            SELECT t.id, t.isParent, t.isChild, t.acct, c.id AS category, t.amount,
                   p.id AS description, t.notes, t.date,
                   t.imported_description, t.schedule,
                   t.transferred_id, t.cleared, t.reconciled, t.sort_order,
                   t.tombstone, t.parent_id, COALESCE(pa.name, p.name) AS payee_name,
                   c.name AS category_name, p.transfer_acct AS transfer_acct,
                   t.starting_balance_flag, c.is_income AS category_is_income,
                   t.financial_id, t.pending, t.raw_synced_data
            FROM transactions t
            LEFT JOIN payee_mapping pm ON pm.id = t.description
            LEFT JOIN payees p ON p.id = COALESCE(pm.targetId, t.description)
                AND (p.tombstone = 0 OR p.tombstone IS NULL)
            LEFT JOIN accounts pa ON pa.id = p.transfer_acct
                AND (pa.tombstone = 0 OR pa.tombstone IS NULL)
            LEFT JOIN category_mapping cm ON cm.id = t.category
            LEFT JOIN categories c ON c.id = COALESCE(cm.transferId, t.category)
                AND (c.tombstone = 0 OR c.tombstone IS NULL)
            WHERE (t.tombstone = 0 OR t.tombstone IS NULL)
        """

        private data class ColumnMigration(
            val id: Long,
            val table: String,
            val column: String,
            val declaration: String,
        )

        // IDs and declarations mirror Actuali iOS. The core read model needs
        // schedule now; the remaining columns ensure synced account/category
        // data is not discarded while later Android screens are being ported.
        /** Actual's `SORT_INCREMENT`: the gap between neighbouring sort orders. */
        internal const val DASHBOARD_PAGE_SORT_INCREMENT = 16384.0

        private val columnMigrations = listOf(
            ColumnMigration(1694438752000, "zero_budgets", "goal", "INTEGER DEFAULT null"),
            ColumnMigration(1694438752001, "reflect_budgets", "goal", "INTEGER DEFAULT null"),
            ColumnMigration(1694438752002, "categories", "goal_def", "TEXT DEFAULT null"),
            ColumnMigration(1720665000000, "zero_budgets", "long_goal", "INTEGER DEFAULT null"),
            ColumnMigration(1720665000001, "reflect_budgets", "long_goal", "INTEGER DEFAULT null"),
            ColumnMigration(1754611200000, "categories", "template_settings", "JSON DEFAULT '{\"source\": \"notes\"}'"),
            ColumnMigration(1778510362741, "categories", "cleanup_def", "TEXT DEFAULT NULL"),
            ColumnMigration(1780606214999, "transactions", "schedule", "TEXT"),
            ColumnMigration(1780606215005, "transactions", "starting_balance_flag", "INTEGER DEFAULT 0"),
            ColumnMigration(1780606215000, "accounts", "bank_sync_status", "TEXT"),
            ColumnMigration(1780606215003, "accounts", "account_sync_source", "TEXT"),
            ColumnMigration(1780606215004, "accounts", "last_sync", "TEXT"),
            ColumnMigration(1783004650757, "schedules", "sort_order", "REAL DEFAULT 0"),
            ColumnMigration(1787013118115, "accounts", "account_group_id", "TEXT DEFAULT NULL"),
            ColumnMigration(1792441821604, "dashboard_pages", "sort_order", "REAL DEFAULT 1000000000"),
        )
        /**
         * Migration ids recorded by Actuali/Actua for their own partial column steps. Actual has no
         * such ids and refuses a database that lists them (`out-of-sync-migrations`), so they are
         * never recorded, are removed from `__migrations__` on open, and are stripped from backups.
         */
        internal val PRIVATE_MIGRATION_IDS: Set<Long> = setOf(
            1694438752001, 1694438752002, 1720665000001, 1765518577216,
            1770000000001, 1770000000002, 1770000000003, 1778510362741,
            1780606214999, 1780606215002, 1780606215003, 1780606215004,
            1780606215005, 1787013118200,
        )
        internal val columnMigrationIds: List<Long> get() = columnMigrations.map { it.id }
        private val internalTables = setOf("messages_crdt", "messages_clock", "messages_pending", "migrations", "__migrations__")
        private val requiredTables = setOf(
            "accounts",
            "categories",
            "category_groups",
            "messages_clock",
            "messages_crdt",
            "payee_mapping",
            "payees",
            "transactions",
            "zero_budgets",
        )

        // Android's default corruption handler deletes the database and its sidecars. Recovery is
        // user-confirmed in Actua; even a corrupt file may contain unsynced edits and must survive.
        private val preserveCorruptDatabase = DatabaseErrorHandler { }

        fun open(file: File, readOnly: Boolean = false): ActualBudgetDatabase {
            if (!file.isFile) throw BudgetFileException.MissingDatabase
            val stat = android.system.Os.stat(file.absolutePath)
            val identity = stat.st_dev to stat.st_ino
            val flags = if (readOnly) SQLiteDatabase.OPEN_READONLY else SQLiteDatabase.OPEN_READWRITE
            val database = try {
                SQLiteDatabase.openDatabase(file.absolutePath, null, flags, preserveCorruptDatabase)
            } catch (_: Exception) {
                throw BudgetFileException.InvalidArchive
            }
            try {
                validate(database)
                // Keep independent UI, widget and sync connections concurrent.
                if (!readOnly) database.enableWriteAheadLogging()
                database.rawQuery("PRAGMA busy_timeout=5000", null).use { it.moveToFirst() }
                if (!readOnly) {
                    val upgraded = ActualMigrations.upgrade(database, File(file.absoluteFile.parentFile, "metadata.json"))
                    val migrated = runMigrations(database)
                    if (upgraded || migrated) BudgetOpenProbe.invalidate(file)
                }
                return ActualBudgetDatabase(database, identity)
            } catch (error: Throwable) {
                database.close()
                throw error
            }
        }

        /** Read-only preflight: never reserve a writer when the schema is already current. */
        private fun needsMigrations(database: SQLiteDatabase): Boolean {
            val objects = database.rawQuery("SELECT name FROM sqlite_master", null).use { cursor ->
                buildSet { while (cursor.moveToNext()) add(cursor.getString(0)) }
            }
            if ("__migrations__" !in objects) return true
            val applied = database.rawQuery("SELECT id FROM __migrations__", null).use { cursor ->
                buildSet { while (cursor.moveToNext()) add(cursor.getLong(0)) }
            }
            if (applied.any { it in PRIVATE_MIGRATION_IDS }) return true
            if ("payees" in objects && listOf(
                    "payee_locations", "idx_payee_locations_payee_id",
                    "idx_payee_locations_tombstone_payee_created", "idx_payee_locations_geo_tombstone",
                ).any { it !in objects }) return true
            if ("payees" in objects && 1768872504000L !in applied) return true
            if ("accounts" in objects && "account_groups" !in objects) return true
            if ("categories" in objects && "cleanup_groups" !in objects) return true
            if (columnMigrations.any { migration ->
                    migration.table in objects &&
                        (migration.id !in PRIVATE_MIGRATION_IDS && migration.id !in applied ||
                            !database.hasColumn(migration.table, migration.column))
                }) return true
            if ("transactions" in objects) {
                if (database.hasColumn("transactions", "acct") && database.hasColumn("transactions", "tombstone") &&
                    "idx_transactions_acct_tombstone" !in objects) return true
                if (database.hasColumn("transactions", "schedule") && "idx_transactions_schedule" !in objects) return true
            }
            // Preserve replay on open, including cells received since the previous connection.
            return PendingMessages.needsReplay(database)
        }

        private fun runMigrations(database: SQLiteDatabase): Boolean {
            if (!needsMigrations(database)) return false
            database.beginTransaction()
            try {
                database.execSQL("CREATE TABLE IF NOT EXISTS __migrations__ (id INTEGER PRIMARY KEY)")
                val schemaBefore = StoredMessageReplay.schema(database)
                database.execSQL(
                    "DELETE FROM __migrations__ WHERE id IN (${PRIVATE_MIGRATION_IDS.joinToString()})",
                )
                val applied = mutableSetOf<Long>()
                database.rawQuery("SELECT id FROM __migrations__", null).use { cursor ->
                    while (cursor.moveToNext()) applied += cursor.getLong(0)
                }
                if (database.hasTable("payees")) {
                    database.execSQL(
                        """CREATE TABLE IF NOT EXISTS payee_locations (
                            id TEXT PRIMARY KEY, payee_id TEXT, latitude REAL, longitude REAL,
                            created_at INTEGER, tombstone INTEGER DEFAULT 0
                        )""".trimIndent(),
                    )
                    database.execSQL("CREATE INDEX IF NOT EXISTS idx_payee_locations_payee_id ON payee_locations(payee_id)")
                    database.execSQL("CREATE INDEX IF NOT EXISTS idx_payee_locations_tombstone_payee_created ON payee_locations(tombstone, payee_id, created_at)")
                    database.execSQL("CREATE INDEX IF NOT EXISTS idx_payee_locations_geo_tombstone ON payee_locations(tombstone, latitude, longitude)")
                    database.execSQL("INSERT OR IGNORE INTO __migrations__ (id) VALUES (1768872504000)")
                }
                if (database.hasTable("accounts")) {
                    database.execSQL(
                        """CREATE TABLE IF NOT EXISTS account_groups (
                            id TEXT PRIMARY KEY, name TEXT, sort_order REAL,
                            tombstone INTEGER DEFAULT 0
                        )""".trimIndent(),
                    )
                }
                // Older Actual servers pre-date the cleanup automation schema; ensure the
                // groups table exists locally so cleanup_def group references stay resolvable.
                if (database.hasTable("categories")) {
                    database.execSQL(
                        """CREATE TABLE IF NOT EXISTS cleanup_groups (
                            id TEXT PRIMARY KEY, name TEXT NOT NULL, tombstone INTEGER DEFAULT 0
                        )""".trimIndent(),
                    )
                }
                columnMigrations.filterNot { it.id in applied }.forEach { migration ->
                    if (!database.hasTable(migration.table)) return@forEach
                    if (!database.hasColumn(migration.table, migration.column)) {
                        database.execSQL(
                            "ALTER TABLE ${quote(migration.table)} ADD COLUMN ${quote(migration.column)} ${migration.declaration}",
                        )
                    }
                    if (migration.id !in PRIVATE_MIGRATION_IDS) {
                        database.execSQL("INSERT OR IGNORE INTO __migrations__ (id) VALUES (?)", arrayOf(migration.id))
                    }
                }
                if (database.hasTable("transactions") &&
                    database.hasColumn("transactions", "acct") && database.hasColumn("transactions", "tombstone")) {
                    database.execSQL("CREATE INDEX IF NOT EXISTS idx_transactions_acct_tombstone ON transactions(acct, tombstone)")
                }
                if (database.hasTable("transactions") && database.hasColumn("transactions", "schedule")) {
                    database.execSQL("CREATE INDEX IF NOT EXISTS idx_transactions_schedule ON transactions(schedule)")
                }
                StoredMessageReplay.replay(database, schemaBefore)
                PendingMessages.replay(database)
                database.setTransactionSuccessful()
                return true
            } finally {
                database.endTransaction()
            }
        }

        private fun SQLiteDatabase.hasTable(table: String): Boolean = rawQuery(
            "SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ?", arrayOf(table),
        ).use { it.moveToFirst() }

        private fun SQLiteDatabase.hasColumn(table: String, column: String): Boolean =
            rawQuery("PRAGMA table_info(${quote(table)})", null).use { cursor ->
                val index = cursor.getColumnIndexOrThrow("name")
                var found = false
                while (cursor.moveToNext()) if (cursor.getString(index) == column) found = true
                found
            }

        private fun quote(value: String) = "\"${value.replace("\"", "\"\"")}\""

        fun validate(file: File) {
            if (!file.isFile) throw BudgetFileException.MissingDatabase
            val database = try {
                SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY, preserveCorruptDatabase)
            } catch (_: Exception) {
                throw BudgetFileException.InvalidArchive
            }
            database.use(::validate)
        }

        private fun validate(database: SQLiteDatabase) {
            val found = mutableSetOf<String>()
            try {
                database.rawQuery("SELECT name FROM sqlite_master WHERE type = 'table'", null).use { cursor ->
                    while (cursor.moveToNext()) found += cursor.getString(0)
                }
            } catch (_: Exception) {
                throw BudgetFileException.InvalidArchive
            }
            val missing = requiredTables - found
            if (missing.isNotEmpty()) {
                throw BudgetFileException.UnsafeArchive(
                    "database is missing Actual tables: ${missing.sorted().joinToString()}",
                )
            }
        }
    }
}
