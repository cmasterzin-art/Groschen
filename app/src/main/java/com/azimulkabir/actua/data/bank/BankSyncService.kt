package com.azimulkabir.actua.data.bank

import com.azimulkabir.actua.data.bank.institution.BankAccountSnapshot
import com.azimulkabir.actua.data.bank.institution.Evidence
import com.azimulkabir.actua.data.bank.institution.Institutions
import com.azimulkabir.actua.data.bank.institution.ProviderIds
import com.azimulkabir.actua.data.bank.institution.SnapshotKind
import com.azimulkabir.actua.data.bank.institution.StatementReader
import com.azimulkabir.actua.data.bank.institution.Yields
import com.azimulkabir.actua.data.bank.pluggy.DevicePluggyMessages
import com.azimulkabir.actua.data.bank.pluggy.PluggyAiSource
import com.azimulkabir.actua.data.bank.pluggy.PluggyInvestmentFeed
import com.azimulkabir.actua.data.bank.pluggy.PluggyCredentialsRejected
import com.azimulkabir.actua.data.bank.pluggy.PluggyHttpException
import com.azimulkabir.actua.data.bank.pluggy.PluggyProfileIds
import com.azimulkabir.actua.data.bank.pluggy.PluggyOrigins
import com.azimulkabir.actua.data.bank.pluggy.OriginBoundPluggySource
import com.azimulkabir.actua.data.bank.pluggy.PluggyProfileSlot
import com.azimulkabir.actua.data.budget.ActualBudgetDatabase
import com.azimulkabir.actua.data.schedules.formatIsoDay
import com.azimulkabir.actua.data.budget.ActualEntityWriter
import com.azimulkabir.actua.data.budget.ActualTransactionWriter
import com.azimulkabir.actua.data.budget.model.ActualTransaction
import com.azimulkabir.actua.data.importing.ImportRules
import com.azimulkabir.actua.data.network.ActualServerClient
import com.azimulkabir.actua.data.network.BankSyncProviderException
import com.azimulkabir.actua.data.network.BankSyncDownload
import com.azimulkabir.actua.data.network.BankSyncTransaction
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID

data class BankSyncResult(
    val accountsSynced: Int,
    val imported: Int,
    val matched: Int = 0,
    val problems: List<String>,
    /** Rows already imported under the same id that the bank changed, e.g. pending → booked. */
    val updated: Int = 0,
    /** Ids of the transactions this sync added (split parents, not children), by account id (#1066). */
    val added: Map<String, List<String>> = emptyMap(),
    /** Groschen only: the bank's "rendendo" cents per account id, for Pluggy on the device (never synced). */
    val invested: Map<String, Long> = emptyMap(),
    /** Groschen only: ids of rows that got their category from the bank category map on this sync. */
    val mapped: Set<String> = emptySet(),
    /** Groschen only: what Pluggy said about each account downloaded on the device, by account id. */
    val snapshots: Map<String, BankAccountSnapshot> = emptyMap(),
    /** Groschen only: what happened to each account of this sync, in order. */
    val outcomes: List<AccountSyncOutcome> = emptyList(),
) {
    val summary: String get() = buildList {
        if (imported > 0) add("Imported $imported ${if (imported == 1) "transaction" else "transactions"}.")
        if (matched > 0) add("Matched $matched ${if (matched == 1) "transaction" else "transactions"} already entered manually.")
        if (updated > 0) add("Updated $updated ${if (updated == 1) "transaction" else "transactions"} from the bank.")
        if (imported == 0 && matched == 0 && updated == 0 && problems.isEmpty()) add(
            if (accountsSynced == 0) "No linked bank accounts to sync."
            else "Everything is already up to date.",
        )
        addAll(problems)
    }.joinToString("\n\n")
}

/** One account of a sync: what it wrote, or why it could not. */
data class AccountSyncOutcome(
    val accountId: String,
    val accountName: String,
    val imported: Int = 0,
    val updated: Int = 0,
    val matched: Int = 0,
    /** Null when everything went well. */
    val problem: String? = null,
    /** False when nothing was written and the account keeps its earlier data. */
    val downloaded: Boolean = true,
)

/** Imports server-hosted bank-sync rows (SimpleFIN, GoCardless, Pluggy.ai, Akahu and Enable Banking) through the same CRDT writers as manual edits. */
class BankSyncService(
    private val database: ActualBudgetDatabase,
    private val transactions: ActualTransactionWriter,
    private val entities: ActualEntityWriter,
    /** Null for a budget with no Actual server: only Pluggy accounts can then sync, through [pluggy]. */
    private val server: ActualServerClient?,
    private val idFactory: () -> String = { UUID.randomUUID().toString() },
    private val today: () -> LocalDate = LocalDate::now,
    /** The open budget's server file id, so Pluggy.ai finds credentials stored for this budget only. */
    private val cloudFileId: String? = null,
    /** Pluggy straight from the device; when null, Pluggy accounts go through the server as before. */
    private val pluggy: PluggyAiSource? = null,
    /** Shown for an account whose provider needs an Actual server when there is none. */
    private val noServerMessage: String = "this account needs an Actual server to sync.",
    /** Translated messages for device-side Pluggy failures. */
    private val pluggyMessages: DevicePluggyMessages = DevicePluggyMessages(),
    private val missingPluggyCredentials: String = "Save Pluggy credentials on this device first.",
    /** Payee of the daily yield row on a Pluggy investment (cofrinho). */
    private val yieldPayee: String = "Yield",
    /** Groschen only: called before each account is downloaded, with how many are done and the total. */
    private val onProgress: (done: Int, total: Int, accountName: String) -> Unit = { _, _, _ -> },
    /** Groschen resolves the saved origin of *each* account, independently of the other links. */
    private val pluggyOrigin: ((ActualBudgetDatabase.BankSyncAccount) -> String)? = null,
) {
    fun sync(serverUrl: String?, token: String?, accountId: String? = null, onlyAccountIds: Set<String>? = null): BankSyncResult =
        BankSyncLock.withLock { syncLocked(serverUrl, token, accountId, onlyAccountIds) }

    private fun syncLocked(serverUrl: String?, token: String?, accountId: String?, onlyAccountIds: Set<String>?): BankSyncResult {
        /** The server, its URL and token, or a failure that names why this account needs one. */
        fun <T> withServer(block: (ActualServerClient, String, String) -> T): T {
            if (server == null || serverUrl == null || token == null) throw BankSyncFailure(noServerMessage, status = null)
            return block(server, serverUrl, token)
        }
        val accounts = database.fetchBankSyncAccounts().filter {
            !it.closed && (accountId == null || it.id == accountId) && (onlyAccountIds == null || it.id in onlyAccountIds)
        }
        if (accounts.isEmpty()) return BankSyncResult(accountsSynced = 0, imported = 0, problems = emptyList())
        val floor = today().minusDays(89).format(DateTimeFormatter.BASIC_ISO_DATE).toInt()
        val todayDay = today().format(DateTimeFormatter.BASIC_ISO_DATE).toInt()
        fun startDateFor(id: String): String {
            // Actual's `getAccountOldestTransaction` ignores rows dated after today.
            val oldest = database.oldestTransactionDate(id, onOrBefore = todayDay)
            val day = oldest?.coerceAtLeast(floor) ?: floor
            return formatIsoDay(day)
        }
        // Actual's `newAccount`: no transactions dated today or earlier. Its first sync gets a
        // starting-balance row, and GoCardless is only asked for balances then (#1003).
        val newAccounts = accounts.filter { database.oldestTransactionDate(it.id, onOrBefore = todayDay) == null }
            .mapTo(mutableSetOf()) { it.id }

        val simpleFin = accounts.filter { it.source == "simpleFin" }
        // A SimpleFIN timeout fails the whole batch; Actual reports it as TIMED_OUT for each account.
        val simpleFinResult: Result<Map<String, BankSyncDownload>> = if (simpleFin.isEmpty()) Result.success(emptyMap()) else runCatching {
            withServer { client, url, key ->
                client.downloadSimpleFinTransactions(
                    url, key, simpleFin.map { it.externalId }, simpleFin.map { startDateFor(it.id) },
                )
            }.associateBy { it.externalAccountId }
        }.onFailure { if (!it.isTimeout() && it !is BankSyncFailure) throw it }

        val problems = mutableListOf<String>()
        val report = mutableListOf<AccountSyncOutcome>()
        val outcomes = accounts.withIndex().associate { (index, account) ->
            onProgress(index, accounts.size, account.name)
            val outcome: Result<BankSyncDownload> = when (account.source) {
                "simpleFin" -> simpleFinResult.fold(
                    onSuccess = { downloads ->
                        // Actual's `simpleFinBatchSync` treats an account left out of the batch
                        // response as ACCOUNT_MISSING and stores `account-missing`.
                        downloads[account.externalId]?.let { Result.success(it) } ?: Result.failure(BankSyncFailure(
                            "SimpleFIN did not return this account. Try syncing again, and relink it if this keeps happening.",
                            status = "account-missing",
                        ))
                    },
                    onFailure = { Result.failure(it as? BankSyncFailure ?: downloadFailure(it)) },
                )
                "goCardless" -> {
                    val requisitionId = account.requisitionId
                    // Actual skips accounts without a bank link, so no sync status is stored.
                    if (requisitionId == null) Result.failure(BankSyncFailure("this account is missing its GoCardless connection.", status = null))
                    else runCatching {
                        withServer { client, url, key ->
                            client.downloadGoCardlessTransactions(
                                url, key, requisitionId, account.externalId, startDateFor(account.id),
                                includeBalance = account.id in newAccounts,
                            )
                        }
                    }.recoverCatching { throw failureOf(it) }
                }
                "enableBanking" -> runCatching {
                    withServer { client, url, key ->
                        client.downloadEnableBankingTransactions(
                            url, key, account.externalId, startDateFor(account.id),
                            // An unreadable mapping fails the account later; the download itself keeps the default.
                            importPending = runCatching { SyncSettings.read(database, account.id).importPending }.getOrDefault(true),
                        )
                    }
                }.recoverCatching { throw failureOf(it) }
                "pluggyai" -> {
                    val origin = pluggyOrigin?.invoke(account)
                    val local = if (origin == PluggyOrigins.SERVER) null else pluggy
                    when {
                        origin != null && origin != PluggyOrigins.SERVER &&
                            (local !is OriginBoundPluggySource || !local.canDownloadForOrigin(account.externalId, origin)) ->
                            Result.failure(BankSyncFailure(PluggyOrigins.RELINK_MESSAGE, status = "attention-required"))
                        local != null -> try {
                            val start = startDateFor(account.id)
                            val download = if (origin == null) local.download(account.externalId, start)
                            else (local as OriginBoundPluggySource).downloadForOrigin(account.externalId, start, origin)
                            Result.success(download)
                        } catch (error: Exception) {
                            if (error is java.util.concurrent.CancellationException || error is InterruptedException ||
                                (error is java.io.InterruptedIOException && Thread.currentThread().isInterrupted)) throw error
                            Result.failure(devicePluggyFailure(error, pluggyMessages))
                        }
                        else -> runCatching {
                            if (server == null || PluggyProfileIds.slot(account.externalId) == PluggyProfileSlot.SECONDARY) {
                                throw BankSyncFailure(missingPluggyCredentials, status = null)
                            }
                            withServer { client, url, key ->
                                client.downloadPluggyAiTransactions(url, key, account.externalId, startDateFor(account.id), cloudFileId)
                            }
                        }.recoverCatching { throw failureOf(it) }
                    }
                }
                "akahu" -> runCatching {
                    withServer { client, url, key ->
                        client.downloadAkahuTransactions(url, key, account.externalId, startDateFor(account.id))
                    }
                }.recoverCatching { throw failureOf(it) }
                // An unknown source: leave the stored status to whichever client understands it.
                else -> unsupportedProvider(account)
            }
            account.id to outcome
        }
        onProgress(accounts.size, accounts.size, "")
        var imported = 0
        var matched = 0
        var updated = 0
        val snapshots = mutableMapOf<String, BankAccountSnapshot>()
        val added = mutableMapOf<String, List<String>>()
        val invested = mutableMapOf<String, Long>()
        val mappedIds = mutableSetOf<String>()
        val ruleInputs by lazy { database.fetchRules() to database.ruleContext() }
        // Groschen only: the saved Pluggy → budget category map and the categories it may point to.
        val bankCategoryMap by lazy {
            BankCategoryMap.parse(database.fetchPreferences(listOf(BankCategoryMap.PREFERENCE_ID))[BankCategoryMap.PREFERENCE_ID])
        }
        val operationsMapped by lazy { bankCategoryMap.keys.any { BankCategoryMap.operationOf(it) != null } }
        val liveCategoryIds by lazy { if (bankCategoryMap.isEmpty()) emptySet() else database.fetchLiveCategoryIds() }
        val offBudgetIds by lazy { database.fetchAccounts().filter { it.offBudget }.mapTo(HashSet()) { it.id } }
        val transferPayeeIds by lazy { database.fetchTransferPayeeIds() }
        accounts.forEach { account ->
            val download = outcomes.getValue(account.id).getOrElse { error ->
                val failure = error as BankSyncFailure
                problems += "${account.name}: ${failure.problem}"
                failure.status?.let { entities.recordBankSyncStatus(account.id, it) }
                report += AccountSyncOutcome(account.id, account.name, problem = failure.problem, downloaded = false)
                return@forEach
            }
            download.problem?.let { problems += "${account.name}: $it" }
            val before = Triple(imported, updated, matched)
            // The account's bank sync preferences from Actual's Bank Sync page (#1006). A custom
            // mapping that isn't valid JSON fails the account, as Actual's `mappingsFromString` does.
            val settings = runCatching { SyncSettings.read(database, account.id) }.getOrElse { error ->
                problems += "${account.name}: ${error.message ?: "its field mapping is invalid."}"
                entities.recordBankSyncStatus(account.id, "failed")
                report += AccountSyncOutcome(account.id, account.name, problem = error.message, downloaded = false)
                return@forEach
            }
            val newAccount = account.id in newAccounts
            // Everything this account's download writes is committed together below (#1007).
            val batch = transactions.importBatch()
            if (newAccount) startingBalance(account.source, download, settings.importPending)?.let { amount ->
                val date = download.transactions.lastOrNull()?.date ?: todayDay
                entities.startingBalanceCells(account.id, amount, date).forEach { batch.cells(it.dataset, it.row, it.values) }
            }
            // "Import transactions" off keeps only the balance update, except on a first sync.
            val rows = if (!settings.importTransactions && !newAccount) emptyList()
                else download.transactions.filter { settings.importPending || it.booked }.map(settings::mapped)
            // Actual's `normalizeBankSyncTransactions`: the provider's id, or for a booked row
            // without one `<account>-<internalTransactionId>`; a row with neither is still imported
            // (and fuzzy-matched on later syncs). Each row is keyed by its position.
            val keyed = rows.mapIndexed { index, row ->
                val importedId = row.financialId
                    ?: row.internalTransactionId?.takeIf { row.booked }?.let { "${account.id}-$it" }
                KeyedRow("$index", importedId, row)
            }
            // Two rows under one id with different data stay out rather than guessing which is right.
            val (withId, withoutId) = keyed.partition { it.importedId != null }
            val unambiguousWithId = withId.groupBy { it.importedId }
                .filterValues { rows -> rows.distinctBy { listOf(it.row.date, it.row.amountCents, it.row.payeeName, it.row.notes) }.size == 1 }
                .values.map { it.first() }
            val conflicts = withId.mapTo(mutableSetOf()) { it.importedId }.size - unambiguousWithId.size
            if (conflicts > 0) problems += "${account.name}: skipped $conflicts conflicting bank transactions."
            val unambiguous = (unambiguousWithId + withoutId).sortedBy { it.key.index() }
            // Actual's exact `imported_id` match: a row the account already holds under the same id
            // goes through the update path below instead of being imported again (#1001). Ids that
            // only deleted rows carry are not imported again.
            // With "reimport deleted" on (Actual's default) an id only deleted rows carry is new again.
            val known = database.financialIdRows(account.id, unambiguousWithId.mapTo(mutableSetOf()) { it.importedId!! })
                .filterValues { it != null || !settings.reimportDeleted }
            // Download order, as Actual processes and inserts rows.
            val newRows = unambiguous.filterNot { it.importedId != null && it.importedId in known }.sortedBy { it.key.index() }
            val exactRows = unambiguous.filter { it.importedId != null && known[it.importedId] != null }
            // As in Actual's `matchTransactions`, rules run on every downloaded row first, with the
            // bank's name as imported_payee and the payee resolved by name (a new name gets a
            // provisional id). Matching then uses the post-rule values, and a payee is created only
            // for a name a row still uses, so a payee a rule replaced leaves no orphan.
            val draftRows = newRows + exactRows
            val drafts = draftRows.map { (_, importedId, row) ->
                ActualTransaction(
                    id = idFactory(), accountId = account.id, date = row.date,
                    amountCents = row.amountCents, payeeId = null, payeeName = null,
                    categoryId = null, categoryName = null, notes = importedNotes(row.notes).takeIf { settings.importNotes },
                    cleared = row.booked, reconciled = false, transferId = null,
                    isParent = false, parentId = null, tombstone = false, sortOrder = null,
                    importedPayee = row.payeeName.trim(), scheduleId = null, transferAccountId = null,
                    financialId = importedId, pending = !row.booked, rawSyncedData = row.rawJson,
                )
            }
            val ruled = if (drafts.isEmpty()) emptyMap() else draftRows.map { it.key }.zip(ImportRules.apply(
                drafts, ruleInputs.first, ruleInputs.second,
                existingPayeeId = { database.findPayeeByName(it)?.id },
                newId = idFactory,
                keepDeleted = true,
                idFactory = idFactory,
            )).toMap()
            fun ruledRow(row: KeyedRow) = ruled.getValue(row.key)
            fun payeeId(prepared: ImportRules.Prepared): String? =
                prepared.createPayeeName?.let(batch::payee) ?: prepared.transaction.payeeId
            // Actual's `sort_order ??= now - index * TRANSACTION_SORT_INCREMENT` over the added rows.
            val now = System.currentTimeMillis()
            var addedCount = 0
            val addedIds = mutableListOf<String>()
            fun nextSortOrder() = (now - addedCount++ * ActualTransactionWriter.TRANSACTION_SORT_INCREMENT).toDouble()

            /**
             * Actual's update path for a matched row (`reconcileTransactions`): the bank's id and
             * imported payee replace the stored ones, an empty payee, category or notes is filled
             * from the rule-processed bank row, `raw_synced_data` is kept if already set, and
             * `cleared` is OR'd and copied to a split's children. Returns whether anything changed.
             */
            fun updateMatched(original: ActualTransaction, prepared: ImportRules.Prepared, row: KeyedRow): Boolean {
                val bank = prepared.transaction
                val cleared = original.cleared || bank.cleared
                // "Update dates" moves a matched row (and a split's children) to the bank's date.
                val date = if (settings.updateDates) bank.date else original.date
                val linked = original.copy(
                    date = date,
                    financialId = row.importedId,
                    payeeId = original.payeeId ?: payeeId(prepared),
                    categoryId = original.categoryId ?: bank.categoryId,
                    notes = original.notes ?: bank.notes,
                    importedPayee = bank.importedPayee,
                    cleared = cleared,
                    pending = !row.row.booked && !cleared,
                    // Actual keeps the first copy. Groschen also reads the bank's state and id from it, and both
                    // change when a pending Pluggy row posts, so that one change is taken.
                    rawSyncedData = if (account.source == "pluggyai" && row.row.booked && ProviderIds.isPending(original.rawSyncedData)) bank.rawSyncedData
                        else original.rawSyncedData ?: bank.rawSyncedData,
                )
                val updates = buildList {
                    if (ActualTransactionWriter.changedFields(original, linked).isNotEmpty()) add(original to linked)
                    if (original.isParent && (original.cleared != cleared || original.date != date)) {
                        database.fetchChildTransactions(original.id)
                            .map { it to it.copy(
                                cleared = if (original.cleared != cleared) cleared else it.cleared,
                                date = if (original.date != date) date else it.date,
                            ) }
                            .filter { (before, after) -> before != after }
                            .forEach { add(it) }
                    }
                }
                if (updates.isEmpty()) return false
                updates.forEach { (before, after) -> batch.update(before, after) }
                return true
            }

            // Rows already stored under their id: never touch a reconciled one (Actual skips it).
            exactRows.forEach { row ->
                val original = known[row.importedId]?.let(database::fetchTransactionRow) ?: return@forEach
                if (original.reconciled) return@forEach
                if (updateMatched(original, ruledRow(row), row)) updated++
            }

            // Fuzzy-match each new bank row against a local transaction (same account and amount,
            // close date) before inserting, so a manually entered transaction that posts a few days
            // apart from the bank's own date is reconciled instead of duplicated. As in Actual's
            // bank sync (`strictIdChecking` off), rows already imported under another id are
            // candidates too, since some providers send a new id for the same transaction. Rows
            // this download still sends under their own id are taken by that exact match.
            val downloadIds = keyed.mapNotNullTo(mutableSetOf()) { it.importedId }
            val candidatesByRow = newRows.associate { row ->
                val transaction = ruledRow(row).transaction
                row.key to database.fuzzyMatchCandidates(
                    account.id, transaction.amountCents,
                    dateFrom = transaction.date.shiftDays(-7), dateTo = transaction.date.shiftDays(7),
                ).filterNot { it.financialId != null && it.financialId in downloadIds }
            }.let { found ->
                // Groschen only: the bank's own id (Open Finance `providerId`) tells equal-looking rows apart.
                if (account.source != "pluggyai") found
                else ProviderIds.narrow(newRows.associate { it.key to it.row.rawJson }, found)
            }
            val matches = BankSyncMatcher.match(
                rows = newRows.map { row ->
                    val prepared = ruledRow(row)
                    // A new payee's provisional id never matches; a renamed existing payee does.
                    val matchPayee = prepared.createPayeeName?.let { database.findPayeeByName(it)?.id }
                        ?: prepared.transaction.payeeId.takeIf { prepared.createPayeeName == null }
                    BankSyncMatchRow(row.key, prepared.transaction.date, matchPayee)
                },
                candidatesByRow = candidatesByRow.mapValues { (_, candidates) ->
                    candidates.map { BankSyncMatchCandidate(it.id, it.date, it.payeeId, it.reconciled) }
                },
            )

            newRows.forEach { row ->
                val prepared = ruledRow(row)
                val bank = prepared.transaction
                val match = matches[row.key]
                when {
                    match == null -> {
                        // A row a rule deleted is not imported (Actual skips a tombstoned new row).
                        if (prepared.deleted) return@forEach
                        if (prepared.splitChildren.isEmpty()) {
                            val mapped = if (bankCategoryMap.isEmpty() || !BankCategoryMap.shouldApply(
                                    account.source, account.id in offBudgetIds, bank.categoryId, bank.transferId, bank.isParent, bank.parentId,
                                    transferPayee = prepared.createPayeeName == null && bank.payeeId in transferPayeeIds,
                                )) null else BankCategoryMap.categoryFor(
                                    bank.rawSyncedData, bankCategoryMap, liveCategoryIds,
                                    operation = if (!operationsMapped) null else StatementReader.read(
                                        bank.rawSyncedData, bank.amountCents, card = download.snapshot?.kind == SnapshotKind.CARD,
                                        Institutions.byId(download.snapshot?.institutionId),
                                    ).takeIf { it.evidence != Evidence.NONE }?.kind,
                                )
                            if (bank.categoryId == null && mapped != null) mappedIds += bank.id
                            batch.insert(bank.copy(
                                payeeId = payeeId(prepared), sortOrder = nextSortOrder(), categoryId = bank.categoryId ?: mapped,
                            ))
                            addedIds += bank.id
                        } else {
                            val offBudget = database.fetchAccounts().any { it.id == bank.accountId && it.offBudget }
                            val parent = bank.copy(payeeId = null, categoryId = null, isParent = true, sortOrder = nextSortOrder())
                            // `makeSplitTransaction` gives children `sort_order = 0 - index`.
                            val children = prepared.splitChildren.mapIndexed { index, child ->
                                nextSortOrder()
                                child.transaction.copy(
                                    payeeId = child.pendingPayeeName?.let(batch::payee) ?: child.transaction.payeeId,
                                    categoryId = child.transaction.categoryId.takeUnless { offBudget },
                                    sortOrder = (0 - index).toDouble(),
                                )
                            }
                            batch.insertSplit(parent, children)
                            addedIds += parent.id
                        }
                        imported++
                    }
                    match.reconciled -> {
                        // Locked transaction: it's already accounted for, so don't duplicate the bank row.
                        matched++
                    }
                    else -> {
                        val original = database.fetchTransaction(match.id) ?: return@forEach
                        updateMatched(original, prepared, row)
                        matched++
                    }
                }
            }
            batch.cells("accounts", account.id, entities.bankSyncStatusCells(
                download.status,
                syncedAt = if (download.status == "ok") System.currentTimeMillis().toString() else null,
                // Actual writes `balance_current` on every sync except an account's first.
                balanceCurrent = download.balanceCents.takeUnless { newAccount },
            ))
            batch.commit()
            if (addedIds.isNotEmpty()) added[account.id] = addedIds
            if (download.status == "ok") download.investedCents?.let { invested[account.id] = it }
            // A failed or partial refresh cannot tell a removed row from one that is only late.
            val complete = download.status == "ok" && download.problem == null
            download.snapshot?.takeIf { download.status == "ok" }?.let { snapshot ->
                snapshots[account.id] = snapshot.copy(
                    vanished = if (complete && settings.importTransactions) vanishedRows(account.id, startDateFor(account.id), download) else emptyList(),
                )
            }
            report += AccountSyncOutcome(
                account.id, account.name, imported - before.first, updated - before.second, matched - before.third, download.problem,
                downloaded = download.status == "ok",
            )
            if (account.externalId.startsWith(PluggyInvestmentFeed.INVESTMENT_PREFIX)) replaceEstimatedYield(account.id, addedIds)
            if (!newAccount && complete && account.source == "pluggyai" &&
                account.externalId.startsWith(PluggyInvestmentFeed.INVESTMENT_PREFIX)
            ) {
                val lastSyncDay = account.lastSync?.toLongOrNull()?.let(::localDay)
                if (InvestmentSync.mayRecordYield(settings.importTransactions, lastSyncDay, todayDay, download.transactions.map { it.date })) {
                    val days = lastSyncDay?.let { java.time.temporal.ChronoUnit.DAYS.between(dayOf(it), today()) } ?: 1L
                    recordYield(account.id, download.balanceCents, todayDay, days)
                }
            }
        }
        return BankSyncResult(
            accountsSynced = outcomes.size, imported = imported, matched = matched, updated = updated, problems = problems,
            added = added, invested = invested, mapped = mappedIds, snapshots = snapshots, outcomes = report,
        )
    }

    /**
     * Groschen only: rows the bank sent before, inside the downloaded period, and no longer sends (a
     * cancelled pending payment, a row the bank replaced). Nothing is deleted: the account screen lists
     * them as a possible cause of a difference.
     */
    private fun vanishedRows(accountId: String, startDate: String, download: BankSyncDownload): List<String> {
        val start = startDate.replace("-", "").toInt()
        val sent = download.transactions.mapTo(HashSet()) { it.financialId ?: "$accountId-${it.internalTransactionId}" }
        return database.fetchTransactions(accountId = accountId, limit = Int.MAX_VALUE, startDate = start.shiftDays(1))
            .filter { row ->
                val id = row.financialId
                id != null && id !in sent && !id.startsWith(InvestmentSync.YIELD_ID_PREFIX) && !row.reconciled
            }.map { it.id }
    }

    /**
     * Groschen only: when the bank lists a cofrinho's yield itself (Pluggy's `INTEREST`), the estimated
     * rows of the days it covers go, so the same money is not booked twice. Reconciled rows are locked
     * and stay; the balance notice then shows the difference.
     */
    private fun replaceEstimatedYield(accountId: String, addedIds: List<String>) {
        if (addedIds.isEmpty()) return
        val rows = database.fetchTransactions(accountId = accountId, limit = Int.MAX_VALUE)
        val confirmed = rows.filter { InvestmentSync.isConfirmedYield(it.rawSyncedData, it.amountCents) }.sortedBy { it.date }
        val estimated = rows.filter { it.financialId?.startsWith(InvestmentSync.YIELD_ID_PREFIX) == true && !it.reconciled }
        val replaced = confirmed.filter { it.id in addedIds }.flatMapTo(HashSet()) { row ->
            Yields.replacedEstimates(estimated.associate { it.id to it.date }, row.date, confirmed.lastOrNull { it.date < row.date }?.date)
        }
        val gone = estimated.filter { it.id in replaced }
        if (gone.isNotEmpty()) transactions.deleteTransactions(gone)
    }

    /**
     * Groschen only: a cofrinho's yield shows up as a higher balance, not as a movement. A small
     * gain (see [InvestmentSync.yieldCents]) becomes one cleared row a day under
     * `groschen-yield-<YYYYMMDD>`; a row the user deleted under that id is not recreated.
     */
    private fun recordYield(accountId: String, bankCents: Long?, todayDay: Int, days: Long) {
        val bank = bankCents ?: return
        val groschen = database.fetchAccounts().firstOrNull { it.id == accountId }?.balanceCents ?: return
        val cents = InvestmentSync.yieldCents(bank, groschen, days) ?: return
        val financialId = InvestmentSync.YIELD_ID_PREFIX + todayDay
        if (database.financialIdRows(accountId, setOf(financialId)).isNotEmpty()) return
        val batch = transactions.importBatch()
        batch.insert(ActualTransaction(
            id = idFactory(), accountId = accountId, date = todayDay,
            amountCents = cents, payeeId = batch.payee(yieldPayee), payeeName = null,
            categoryId = null, categoryName = null, notes = null,
            cleared = true, reconciled = false, transferId = null,
            isParent = false, parentId = null, tombstone = false, sortOrder = System.currentTimeMillis().toDouble(),
            importedPayee = yieldPayee, scheduleId = null, transferAccountId = null,
            financialId = financialId, pending = false, rawSyncedData = null,
        ))
        batch.commit()
    }

    /** `YYYYMMDD` of [millis] in the device's time zone. */
    private fun localDay(millis: Long): Int = java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault())
        .toLocalDate().format(DateTimeFormatter.BASIC_ISO_DATE).toInt()

    private fun dayOf(day: Int): java.time.LocalDate = java.time.LocalDate.of(day / 10000, day / 100 % 100, day % 100)

    /**
     * The opening balance for an account's first sync, from `processBankSyncDownload`. The server's
     * `startingBalance` is the current balance; SimpleFIN, Enable Banking, Pluggy.ai and Akahu subtract the downloaded
     * rows from it (SimpleFIN with Actual's `amountToInteger`), and GoCardless
     * sends the opening balance itself. Null when the server sent no balance.
     */
    private fun startingBalance(source: String, download: BankSyncDownload, importPending: Boolean): Long? {
        val current = download.balanceCents ?: return null
        return when (source) {
            "simpleFin" -> download.transactions.fold<BankSyncTransaction, Long?>(current) { total, row ->
                val cents = row.amountText?.let(::simpleFinCents) ?: return@fold null
                total?.minus(cents)
            }
            "enableBanking" -> current - download.transactions.filter { importPending || it.booked }.sumOf { it.amountCents }
            // Pluggy.ai and Akahu subtract every downloaded row, pending or not, from the current balance.
            "pluggyai", "akahu" -> current - download.transactions.sumOf { it.amountCents }
            else -> current
        }
    }

    /**
     * Actual's per-account bank sync preferences (`sync-import-pending-<id>` and friends, stored as
     * the strings "true"/"false" in the synced `preferences` table) and `custom-sync-mappings-<id>`.
     */
    private class SyncSettings(
        val importPending: Boolean,
        val importNotes: Boolean,
        val importTransactions: Boolean,
        val updateDates: Boolean,
        val reimportDeleted: Boolean,
        /** Provider field for `date`, `payee` and `notes`, for payments and for deposits. */
        val payment: Map<String, String>,
        val deposit: Map<String, String>,
    ) {
        /** Actual's `trans[mapping.get(field)] ?? fallback`, read from the provider row. */
        fun mapped(row: BankSyncTransaction): BankSyncTransaction {
            val mapping = if (row.amountCents <= 0) payment else deposit
            if (mapping == DEFAULT_MAPPING) return row
            val raw = row.rawJson?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return row
            fun field(name: String): String? = mapping[name]?.let { key ->
                if (raw.has(key) && !raw.isNull(key)) raw.opt(key)?.toString() else null
            }
            val date = field("date")?.take(10)?.replace("-", "")?.toIntOrNull()?.takeIf { it in 19000101..29991231 }
            return row.copy(
                date = date ?: row.date,
                payeeName = field("payee") ?: row.payeeName,
                notes = field("notes"),
            )
        }

        companion object {
            private val DEFAULT_MAPPING = BankSyncMappings.DEFAULT

            fun read(database: ActualBudgetDatabase, accountId: String): SyncSettings {
                val flags = BankSyncAccountSettings.read(database, accountId, includeFields = false)
                val mappings = database.fetchPreferences(listOf("custom-sync-mappings-$accountId"))["custom-sync-mappings-$accountId"]
                    ?.let(BankSyncMappings::parse)
                return SyncSettings(
                    importPending = flags[BankSyncFlag.ImportPending],
                    importNotes = flags[BankSyncFlag.ImportNotes],
                    importTransactions = flags[BankSyncFlag.ImportTransactions],
                    updateDates = flags[BankSyncFlag.UpdateDates],
                    reimportDeleted = flags[BankSyncFlag.ReimportDeleted],
                    payment = mappings?.get("payment") ?: DEFAULT_MAPPING,
                    deposit = mappings?.get("deposit") ?: DEFAULT_MAPPING,
                )
            }
        }
    }

    /** A downloaded row, its key in this download, and the `imported_id` Actual would give it. */
    private data class KeyedRow(val key: String, val importedId: String?, val row: BankSyncTransaction)

    private fun String.index(): Int = toInt()

    /** Actual trims imported notes and escapes `#` as `##`, so bank text never becomes a tag. */
    private fun importedNotes(notes: String?): String? =
        notes?.takeIf(String::isNotEmpty)?.trim()?.replace("#", "##")

    private fun unsupportedProvider(account: ActualBudgetDatabase.BankSyncAccount): Result<BankSyncDownload> =
        Result.failure(BankSyncFailure(
            "Groschen can't sync ${providerName(account.source)} accounts yet. Sync this account in Actual.",
            status = null,
        ))

    private fun failureOf(error: Throwable): BankSyncFailure = error as? BankSyncFailure ?: downloadFailure(error)

    /** Why an account could not be downloaded, and the `bank_sync_status` to store (null leaves it unchanged). */
    internal class BankSyncFailure(val problem: String, val status: String?) : Exception(problem)

    internal companion object {
        /**
         * Pluggy on the device: refused credentials fail the account; a network problem (no signal,
         * Pluggy down) is reported without storing a status, since the bank link itself is fine.
         */
        fun devicePluggyFailure(error: Throwable, messages: DevicePluggyMessages): BankSyncFailure = when (error) {
            is PluggyCredentialsRejected -> BankSyncFailure(messages.rejected, status = "failed")
            // The account is gone from Meu Pluggy (connection deleted or recreated): relink it.
            is PluggyHttpException if error.status == 404 -> BankSyncFailure(messages.accountMissing, status = "account-missing")
            is PluggyHttpException if error.status == 429 || error.status >= 500 -> BankSyncFailure(messages.unreachable, status = null)
            is PluggyHttpException -> BankSyncFailure(messages.refused(error.status), status = "failed")
            is IOException -> BankSyncFailure(messages.unreachable, status = null)
            // Parse failures may carry a JSON fragment with financial data; never retain their message.
            else -> error as? BankSyncFailure ?: BankSyncFailure(messages.invalidResponse, status = null)
        }

        /**
         * Actual's `amountToInteger` (`Math.round(amount * 100)`), which upstream #9612 now uses for a
         * SimpleFIN amount instead of `parseInt(text.replace('.', ''))`, so `12.5`, `12` and `12.250` are
         * read as 1250, 1200 and 1225 cents rather than 125, 12 and 12250.
         */
        internal fun simpleFinCents(text: String): Long? =
            text.trim().toDoubleOrNull()?.takeIf { it.isFinite() }?.let { kotlin.math.floor(it * 100 + 0.5).toLong() }

        /**
         * Maps a download error to Actual's per-account result: a timeout is TIMED_OUT
         * (`timed-out`), any other error is `failed` (loot-core `getBankSyncStatusFromError`).
         */
        fun downloadFailure(error: Throwable): BankSyncFailure {
            val provider = generateSequence(error) { it.cause }.filterIsInstance<BankSyncProviderException>().firstOrNull()
            return when {
                error.isTimeout() -> BankSyncFailure("the bank took too long to respond. Try syncing again.", "timed-out")
                // Upstream #9299: SimpleFIN being unreachable or in maintenance is not a failed link.
                provider?.status == "server-down" ->
                    BankSyncFailure("SimpleFIN could not be reached or is down for maintenance. Please try again later.", "server-down")
                provider != null -> BankSyncFailure(provider.message ?: "Bank sync failed.", provider.status)
                else -> BankSyncFailure(error.message ?: "Bank sync failed.", "failed")
            }
        }

        private fun Throwable.isTimeout(): Boolean = generateSequence(this) { it.cause }.any { it is SocketTimeoutException }

        private fun providerName(source: String): String = source
    }

    private fun Int.shiftDays(days: Long): Int {
        val date = LocalDate.of(this / 10000, this / 100 % 100, this % 100).plusDays(days)
        return date.year * 10000 + date.monthValue * 100 + date.dayOfMonth
    }
}
