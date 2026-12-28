package com.azimulkabir.actua.data

import android.content.Context
import android.util.Log
import com.azimulkabir.actua.data.ai.CategorySuggestions
import com.azimulkabir.actua.data.ai.PayeeCleanup
import com.azimulkabir.actua.data.ai.PayeeUsualAccount
import com.azimulkabir.actua.data.ai.RuleDraft
import com.azimulkabir.actua.data.budget.CategoryDeletePlan
import com.azimulkabir.actua.data.budget.ActualBudgetDatabase
import com.azimulkabir.actua.data.budget.heldAfterHold
import com.azimulkabir.actua.data.export.TransactionCsv
import com.azimulkabir.actua.data.export.toCsvTransaction
import com.azimulkabir.actua.data.budget.ActiveBudgetStore
import com.azimulkabir.actua.data.budget.ActualTransactionForm
import com.azimulkabir.actua.data.budget.ActualTransactionFormService
import com.azimulkabir.actua.data.budget.ActualTransactionType
import com.azimulkabir.actua.data.budget.ActualTransactionWriter
import com.azimulkabir.actua.data.budget.ActualSplitLineForm
import com.azimulkabir.actua.data.budget.ActualEntityWriter
import com.azimulkabir.actua.data.budget.BudgetAverages
import com.azimulkabir.actua.data.budget.BudgetMovementNote
import com.azimulkabir.actua.data.budget.PayeeSuggestions
import com.azimulkabir.actua.data.budget.ActualBudgetWriter
import com.azimulkabir.actua.data.preferences.BudgetDisplayFormats
import com.azimulkabir.actua.data.receipts.ReceiptKeepResult
import com.azimulkabir.actua.data.receipts.ReceiptPhoto
import com.azimulkabir.actua.data.receipts.ReceiptPhotoStore
import com.azimulkabir.actua.data.preferences.withAppLanguage
import com.azimulkabir.actua.data.bank.AssistantCategory
import com.azimulkabir.actua.data.bank.AssistantRow
import com.azimulkabir.actua.data.bank.BankCategories
import com.azimulkabir.actua.data.bank.CategoryAssistant
import com.azimulkabir.actua.data.bank.CategoryReview
import com.azimulkabir.actua.data.bank.LearnedRow
import com.azimulkabir.actua.data.bank.BankSyncAccountSettings
import com.azimulkabir.actua.data.bank.BankSyncFlag
import com.azimulkabir.actua.data.bank.BankSyncMappings
import com.azimulkabir.actua.data.bank.BankSyncLock
import com.azimulkabir.actua.data.bank.BankSyncOnOpen
import com.azimulkabir.actua.data.bank.BankSyncResult
import com.azimulkabir.actua.data.bank.BankSyncService
import com.azimulkabir.actua.data.bank.InvestmentSync
import com.azimulkabir.actua.data.bank.ApplyRow
import com.azimulkabir.actua.data.bank.BankCategoriesState
import com.azimulkabir.actua.data.bank.BankCategoryMap
import com.azimulkabir.actua.data.bank.CofrinhoStatement
import com.azimulkabir.actua.data.bank.InvestedBalance
import com.azimulkabir.actua.data.bank.InvestedBalanceStore
import com.azimulkabir.actua.data.bank.BankCategoryScreenData
import com.azimulkabir.actua.data.bank.NewBankTransactions
import com.azimulkabir.actua.data.bank.TransferCandidate
import com.azimulkabir.actua.data.bank.pluggy.PluggyInvestmentFeed
import com.azimulkabir.actua.data.bank.institution.BankAccountSnapshot
import com.azimulkabir.actua.data.bank.institution.BankBalance
import com.azimulkabir.actua.data.bank.institution.BankDiagnostics
import com.azimulkabir.actua.data.bank.institution.BankPanel
import com.azimulkabir.actua.data.bank.institution.ReservedRelation
import com.azimulkabir.actua.data.bank.institution.PotTracker
import com.azimulkabir.actua.data.bank.institution.PotSort
import com.azimulkabir.actua.data.bank.institution.PotRecord
import com.azimulkabir.actua.data.bank.institution.PotHistory
import com.azimulkabir.actua.data.bank.institution.OperationKind
import com.azimulkabir.actua.data.bank.institution.OperationAnswers
import com.azimulkabir.actua.data.bank.institution.LoanPayments
import com.azimulkabir.actua.data.bank.institution.HomeBank
import com.azimulkabir.actua.data.bank.institution.BankPanels
import com.azimulkabir.actua.data.bank.institution.BankSnapshotStore
import com.azimulkabir.actua.data.bank.institution.BankSyncProgress
import com.azimulkabir.actua.data.bank.institution.ConnectionReport
import com.azimulkabir.actua.data.bank.institution.DataState
import com.azimulkabir.actua.data.bank.institution.DiagnosticsReport
import com.azimulkabir.actua.data.bank.institution.Institution
import com.azimulkabir.actua.data.bank.institution.Institutions
import com.azimulkabir.actua.data.bank.institution.InvestedRelation
import com.azimulkabir.actua.data.bank.institution.OwnMove
import com.azimulkabir.actua.data.bank.institution.OwnMoves
import com.azimulkabir.actua.data.bank.institution.PanelAccount
import com.azimulkabir.actua.data.bank.institution.PanelInput
import com.azimulkabir.actua.data.bank.institution.PotAssignments
import com.azimulkabir.actua.data.bank.institution.PotRules
import com.azimulkabir.actua.data.bank.institution.PotSettings
import com.azimulkabir.actua.data.bank.institution.RefundMatcher
import com.azimulkabir.actua.data.bank.institution.SnapshotKind
import com.azimulkabir.actua.data.bank.institution.SyncHistoryStore
import com.azimulkabir.actua.data.bank.institution.SyncProgress
import com.azimulkabir.actua.data.bank.institution.SyncRun
import com.azimulkabir.actua.data.bank.institution.SyncRunAccount
import com.azimulkabir.actua.data.bank.institution.SyncTrigger
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.bank.pluggy.DevicePluggyMessages
import com.azimulkabir.actua.data.bank.pluggy.DevicePluggyProfilesSource
import com.azimulkabir.actua.data.bank.pluggy.DevicePluggySource
import com.azimulkabir.actua.data.bank.pluggy.PluggyHttpException
import com.azimulkabir.actua.data.bank.pluggy.PluggyOrigins
import com.azimulkabir.actua.data.bank.pluggy.PluggyProfileIds
import com.azimulkabir.actua.data.bank.pluggy.PluggyProfileSlot
import com.azimulkabir.actua.data.bank.pluggy.PluggyApiClient
import com.azimulkabir.actua.data.bank.pluggy.PluggyCredentialStore
import com.azimulkabir.actua.data.bank.pluggy.PluggyCredentialsRejected
import com.azimulkabir.actua.data.bank.pluggy.PluggyDailySync
import com.azimulkabir.actua.data.bank.pluggy.PluggyItemIds
import com.azimulkabir.actua.data.bank.pluggy.PluggyRouting
import com.azimulkabir.actua.data.network.ActualServerClient
import com.azimulkabir.actua.data.network.EnableBankingAuthResult
import com.azimulkabir.actua.data.network.EnableBankingAuthStart
import com.azimulkabir.actua.data.network.EnableBankingBank
import com.azimulkabir.actua.data.network.GoCardlessAccountsResult
import com.azimulkabir.actua.data.network.GoCardlessInstitution
import com.azimulkabir.actua.data.network.GoCardlessWebToken
import com.azimulkabir.actua.data.network.ProviderAccountsResult
import com.azimulkabir.actua.data.network.SimpleFinAccountsResult
import com.azimulkabir.actua.data.network.TrustedCertificateStore
import com.azimulkabir.actua.data.network.UrlConnectionTransport
import com.azimulkabir.actua.data.security.ClientCertificateStore
import com.azimulkabir.actua.data.security.CredentialStore
import com.azimulkabir.actua.data.budget.CategoryReorderPlanner
import com.azimulkabir.actua.data.budget.AccountReorderPlanner
import com.azimulkabir.actua.data.budget.AccountGroupReorderPlanner
import com.azimulkabir.actua.data.budget.model.ActualAccount
import com.azimulkabir.actua.data.budget.model.ActualAccountGroup
import com.azimulkabir.actua.data.budget.model.ActualAccountType
import com.azimulkabir.actua.data.budget.model.ActualCategoryGroup
import com.azimulkabir.actua.data.budget.model.ActualManagedPayee
import com.azimulkabir.actua.data.rules.CategoryLearning
import com.azimulkabir.actua.data.rules.DraftRuleFields
import com.azimulkabir.actua.data.budget.model.ActualTransaction
import com.azimulkabir.actua.data.budget.BudgetFileManager
import com.azimulkabir.actua.data.budget.BudgetMetadata
import com.azimulkabir.actua.data.budget.BudgetOpenProbe
import com.azimulkabir.actua.data.importing.ImportCandidate
import com.azimulkabir.actua.data.importing.ImportGroup
import com.azimulkabir.actua.data.location.Coordinates
import com.azimulkabir.actua.data.location.PayeeLocationWriter
import com.azimulkabir.actua.data.diagnostics.DiagnosticsLog
import com.azimulkabir.actua.data.importing.ImportMatch
import com.azimulkabir.actua.data.importing.importedPayeeName
import com.azimulkabir.actua.model.Account
import com.azimulkabir.actua.model.BudgetCategory
import com.azimulkabir.actua.model.BudgetGroup
import com.azimulkabir.actua.model.BudgetOverview
import com.azimulkabir.actua.model.PickerChoices
import com.azimulkabir.actua.model.byIdOrName
import com.azimulkabir.actua.model.BudgetHistory
import com.azimulkabir.actua.model.BudgetTarget
import com.azimulkabir.actua.model.BudgetAutomationDocument
import com.azimulkabir.actua.model.BudgetNoteAutomationParser
import com.azimulkabir.actua.model.BudgetTemplateChange
import com.azimulkabir.actua.model.BudgetTemplatePreview
import com.azimulkabir.actua.model.CleanupGroup
import com.azimulkabir.actua.model.CleanupNoteParser
import com.azimulkabir.actua.model.CleanupPreview
import com.azimulkabir.actua.model.CleanupTarget
import com.azimulkabir.actua.model.CleanupTemplatePlanner
import com.azimulkabir.actua.model.Transaction
import com.azimulkabir.actua.model.TransactionStatusFilter
import com.azimulkabir.actua.model.Type
import com.azimulkabir.actua.model.SplitLine
import com.azimulkabir.actua.model.DrillDownQuery
import com.azimulkabir.actua.model.ReportCategory
import com.azimulkabir.actua.model.ReportMonth
import com.azimulkabir.actua.model.ReportSnapshot
import com.azimulkabir.actua.model.CreditCardConfig
import com.azimulkabir.actua.model.CreditCardCycle
import com.azimulkabir.actua.model.paymentDue
import com.azimulkabir.actua.model.CreditCardStatus
import com.azimulkabir.actua.model.BudgetTemplatePlanner
import com.azimulkabir.actua.model.LoanConfig
import com.azimulkabir.actua.model.LoanStatus
import com.azimulkabir.actua.model.sortedForPaymentPriority
import com.azimulkabir.actua.data.reports.DashboardTemplate
import com.azimulkabir.actua.data.reports.DashboardTemplateJson
import com.azimulkabir.actua.data.reports.SavedReportRow
import com.azimulkabir.actua.data.sync.ActualSyncScheduler
import com.azimulkabir.actua.data.sync.CrdtMessage
import com.azimulkabir.actua.data.sync.CrdtValue
import org.json.JSONObject
import com.azimulkabir.actua.data.rules.Rule
import com.azimulkabir.actua.data.rules.RuleChoice
import com.azimulkabir.actua.data.rules.RuleEditorData
import com.azimulkabir.actua.data.rules.RulePreviewChoices
import com.azimulkabir.actua.data.rules.TransactionRulePreview
import com.azimulkabir.actua.data.forecast.DailyForecast
import com.azimulkabir.actua.data.forecast.ForecastBuilder
import com.azimulkabir.actua.data.forecast.ForecastCard
import com.azimulkabir.actua.data.forecast.ForecastCommitment
import com.azimulkabir.actua.data.forecast.CommitmentStatus
import com.azimulkabir.actua.data.forecast.ReconciliationReview
import com.azimulkabir.actua.data.forecast.ForecastOverride
import com.azimulkabir.actua.data.forecast.ForecastPreferences
import com.azimulkabir.actua.data.forecast.ForecastSchedule
import com.azimulkabir.actua.data.forecast.ForecastSource
import com.azimulkabir.actua.data.forecast.StatementRow
import com.azimulkabir.actua.data.schedules.ActualScheduleWriter
import com.azimulkabir.actua.data.schedules.ActualScheduleSummary
import com.azimulkabir.actua.data.schedules.DayDate
import com.azimulkabir.actua.data.schedules.ScheduleListItem
import com.azimulkabir.actua.data.schedules.ScheduleLinkedTransaction
import com.azimulkabir.actua.data.schedules.ScheduleRecurrence
import com.azimulkabir.actua.data.schedules.ScheduleStatusCalculator
import com.azimulkabir.actua.data.schedules.ScheduleUpcomingLength
import com.azimulkabir.actua.data.schedules.ScheduleWriteBuilder
import com.azimulkabir.actua.data.schedules.OneTimeSchedule
import com.azimulkabir.actua.data.schedules.OneTimeScheduleProblem
import com.azimulkabir.actua.data.schedules.OneTimeScheduleWindow
import com.azimulkabir.actua.data.schedules.ScheduleFormFields
import com.azimulkabir.actua.data.schedules.ScheduleDiscovery
import com.azimulkabir.actua.data.schedules.BillCalendarItem
import com.azimulkabir.actua.data.schedules.BillsCalendarEngine
import com.azimulkabir.actua.data.schedules.formatIsoMonth
import com.azimulkabir.actua.data.schedules.sortedForDisplay
import com.azimulkabir.actua.model.BudgetScheduleFunding
import com.azimulkabir.actua.widget.WidgetUpdater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class PayeeLocationSummary(
    val id: String,
    val payeeId: String,
    val payeeName: String,
    val latitude: Double,
    val longitude: Double,
    val createdAt: Long,
)

data class NearbyPayeeSummary(
    val locationId: String,
    val payeeName: String,
    val distanceMeters: Double,
)

/** Fixed (not localized) like Actuali, so every device and language shares one payee. */
const val LOAN_INTEREST_PAYEE = "Interest"
const val LOAN_ESCROW_PAYEE = "Escrow"

class ActuaRepository(context: Context) {
    private val appContext = context.applicationContext
    private var syncDeferrals = 0
    private var syncRequestedWhileDeferred = false
    private val scheduleSync = {
        if (syncDeferrals > 0) syncRequestedWhileDeferred = true else notifyWrite()
    }

    private fun notifyWrite() {
        ActualSyncScheduler.scheduleMutation(appContext)
        WidgetUpdater.requestAllAsync(appContext)
    }

    /** Runs [block] so every writer's `onWrite` inside it collapses into one notification at the end. */
    private fun <T> deferringSync(block: () -> T): T {
        syncDeferrals++
        var succeeded = false
        try {
            return block().also { succeeded = true }
        } finally {
            syncDeferrals--
            if (syncDeferrals == 0) {
                val requested = syncRequestedWhileDeferred
                syncRequestedWhileDeferred = false
                if (succeeded && requested) notifyWrite()
            }
        }
    }
    private val unopened = mutableListOf<BudgetMetadata>()
    private val openedBudget: Pair<ActualBudgetDatabase, BudgetMetadata>? = BudgetFileManager(context).let { files ->
        val activeBudgetStore = ActiveBudgetStore(context)
        val selectedId = activeBudgetStore.budgetId
        val candidates = files.listLocalBudgets().sortedWith(
            compareBy({ if (it.id == selectedId) 0 else 1 }, { it.budgetName?.lowercase() ?: it.id }, { it.id }),
        )
        val opened = candidates.firstNotNullOfOrNull { metadata ->
            openBudget(files, metadata)?.let { db ->
                if (metadata.id != selectedId && activeBudgetStore.budgetId == selectedId) {
                    activeBudgetStore.budgetId = metadata.id
                }
                db to metadata
            }
        }
        if (opened == null && selectedId != null && activeBudgetStore.budgetId == selectedId) {
            activeBudgetStore.budgetId = null
        }
        opened
    }
    private val actualDatabase: ActualBudgetDatabase? = openedBudget?.first
    val activeMetadata: BudgetMetadata? = openedBudget?.second
    private val actualWriter = actualDatabase?.let { ActualTransactionWriter(it, onWrite = scheduleSync) }
    private val actualEntities = actualDatabase?.let { ActualEntityWriter(it, onWrite = scheduleSync) }
    private val actualBudgets = actualDatabase?.let { ActualBudgetWriter(it, onWrite = scheduleSync) }
    private val actualSchedules = actualDatabase?.let { ActualScheduleWriter(it, onWrite = scheduleSync) }
    private val payeeLocationWriter = actualDatabase?.let {
        PayeeLocationWriter(it, onWrite = scheduleSync)
    }
    private val actualForms = actualDatabase?.let { db ->
        ActualTransactionFormService(db, requireNotNull(actualWriter))
    }

    /**
     * Local budgets this repository tried and failed to open, in the order tried. They are kept on
     * disk untouched (see [keepUnreadableBudget]) so the user can retry, restore or delete them.
     */
    val unopenedBudgets: List<BudgetMetadata> get() = unopened

    val isUsingActualBudget: Boolean get() = actualDatabase != null
    val isServerBacked: Boolean get() = activeMetadata?.isServerBacked == true

    private var backgroundOperations = 0
    private var closeRequested = false

    /**
     * Keep blocking work alive until it returns. Discard results after disposal, including when
     * navigation's coroutine scope survives a budget switch or the result was queued for delivery.
     */
    internal suspend fun <T> withBackgroundOperation(
        dispatcher: CoroutineDispatcher = Dispatchers.IO,
        block: () -> T,
    ): T = withContext(dispatcher) { withRetainedAccess(block) }.also { ensureOpen() }

    /** For callbacks whose owner already dispatches blocking work (e.g. bank authorization). */
    internal fun <T> withRetainedAccess(block: () -> T): T {
        retainBackgroundOperation()
        return try { block().also { ensureOpen() } } finally { releaseBackgroundOperation() }
    }

    @Synchronized
    private fun retainBackgroundOperation() {
        // A stale loader may have been queued before disposal. End it as cancellation, not a
        // closed-SQLite error, and never start another query or write on the old budget.
        ensureOpen()
        backgroundOperations++
    }

    @Synchronized
    private fun ensureOpen() {
        if (closeRequested) throw CancellationException("Repository is closed")
    }

    @Synchronized
    private fun releaseBackgroundOperation() {
        check(backgroundOperations > 0)
        backgroundOperations--
        if (closeRequested && backgroundOperations == 0) actualDatabase?.close()
    }

    @Synchronized
    fun close() {
        if (closeRequested) return
        closeRequested = true
        if (backgroundOperations == 0) actualDatabase?.close()
    }

    private fun openBudget(files: BudgetFileManager, metadata: BudgetMetadata): ActualBudgetDatabase? {
        val budgetId = metadata.id
        val database = runCatching { ActualBudgetDatabase.open(files.databaseFile(budgetId)) }
            .onFailure {
                Log.e("ActuaRepository", "Could not open a local budget (${it.javaClass.simpleName})")
                DiagnosticsLog.actionFailed("Opening the local budget", it)
                keepUnreadableBudget(metadata)
            }
            .getOrNull()
            ?: return null
        return try {
            BudgetOpenProbe.validateOnce(files.databaseFile(budgetId), database)
            database
        } catch (error: CancellationException) {
            database.close()
            throw error
        } catch (error: Exception) {
            Log.e("ActuaRepository", "Skipping an unusable local budget (${error.javaClass.simpleName})")
            DiagnosticsLog.actionFailed("Checking the local budget", error)
            database.close()
            keepUnreadableBudget(metadata)
            null
        }
    }

    /**
     * A budget that fails to open is skipped for this repository and left on disk untouched. Many
     * failures are temporary (a lock held by the sync worker, a full disk, files mid-restore), and
     * even a server-backed budget can hold data the server lacks: unsynced edits in its message
     * log, its local backups and restore point, and receipt photos. Deleting or re-downloading it
     * is only ever a user-confirmed action.
     */
    private fun keepUnreadableBudget(metadata: BudgetMetadata) {
        Log.w("ActuaRepository", "Keeping a local budget that could not be opened (${metadata.id})")
        unopened += metadata
    }

    fun categoryNames(): List<String> = actualDatabase?.fetchCategoryGroups()
        ?.flatMap { it.categories }
        ?.filterNot { it.hidden }
        ?.map { it.name }
        ?: emptyList()

    /**
     * Categories in budget order with expense groups before income, as Actual's category
     * autocomplete lists them, labelled apart when names repeat across groups. Hidden categories
     * and every category in a hidden group are kept only so existing rows still resolve; pickers
     * don't offer them.
     */
    fun categoryChoices(): PickerChoices {
        val groups = actualDatabase?.fetchCategoryGroups().orEmpty().sortedBy { it.isIncome }
        return PickerChoices.categories(
            groups.flatMap { group -> group.categories.map { group.name to (it.id to it.name) } },
            hiddenIds = groups.flatMapTo(mutableSetOf()) { group ->
                group.categories.filter { group.hidden || it.hidden }.map { it.id }
            },
        )
    }

    fun payeeNames(): List<String> = actualDatabase?.fetchPayees()
        ?.filter { it.transferAccountId == null && it.name != "Unknown" }
        ?.map { it.name }
        ?: emptyList()

    /**
     * Actual's Suggested Payees for the payee picker: favorites, then the most-used payees of the
     * last 12 weeks, limited to names the picker offers.
     */
    fun suggestedPayeeNames(): List<String> {
        val db = actualDatabase ?: return emptyList()
        val offered = payeeNames().toSet()
        val favorites = db.fetchManagedPayees()
            .filter { it.favorite && it.transferAccountId == null }
            .map { it.name }
        val since = com.azimulkabir.actua.data.schedules.DayDate.today()
            .addingDays(-PayeeSuggestions.COMMON_WINDOW_DAYS).yyyymmdd
        return PayeeSuggestions.suggest(favorites, db.fetchCommonPayeeNames(since)).filter { it in offered }
    }

    /** Live payees for Manage Payees; transfer payees are listed under their account's name. */
    fun managedPayees(): List<ActualManagedPayee> = actualDatabase?.fetchManagedPayees().orEmpty()

    fun learnCategoriesEnabled(): Boolean =
        CategoryLearning.enabled(actualDatabase?.learnCategoriesPreference())

    fun setLearnCategoriesEnabled(enabled: Boolean): Boolean = payeeWrite { it.setLearnCategoriesEnabled(enabled) }
    fun renamePayee(id: String, name: String): Boolean = payeeWrite { it.renamePayee(id, name) }
    internal fun deletePayeesWithUndo(ids: Collection<String>) = actualEntities?.deletePayeesWithUndo(ids)
    internal fun mergePayeesWithUndo(targetId: String, mergeIds: Collection<String>) =
        actualEntities?.mergePayeesWithUndo(targetId, mergeIds)

    /**
     * Reads the selected ordinary payees (names plus local impact figures) and every ordinary payee for resolving
     * names on the device. Transfer payees are never included. Only the selected names are ever sent.
     */
    internal fun payeeCleanupRequest(ids: List<String>): PayeeCleanup.Request? {
        val db = actualDatabase ?: return null
        val budgetId = activeMetadata?.id ?: return null
        if (ActiveBudgetStore(appContext).budgetId != budgetId) return null
        val counts = db.payeeTransactionCounts()
        val all = db.fetchManagedPayees().filter { it.transferAccountId == null }
            .map { PayeeCleanup.Payee(it.id, it.name, counts[it.id] ?: 0, it.ruleCount) }
        val wanted = ids.toSet()
        return PayeeCleanup.request(budgetId, all.filter { it.id in wanted }, all)
    }

    /** Merges through the undoable payee merge, then renames the kept payee when the plan asks for it. */
    internal fun applyPayeeCleanup(plan: PayeeCleanup.Plan): ActualBudgetDatabase.Undo? {
        val undo = if (plan.merged.isEmpty()) null
        else mergePayeesWithUndo(plan.target.id, plan.merged.map { it.id })
        plan.newName?.let { renamePayee(plan.target.id, it) }
        return undo
    }

    internal fun undoEntityChange(undo: ActualBudgetDatabase.Undo): Boolean = actualEntities?.undo(undo) == true
    fun setPayeeFavorite(id: String, favorite: Boolean): Boolean = payeeWrite { it.setPayeeFavorite(id, favorite) }
    fun setPayeeLearnCategories(id: String, learn: Boolean): Boolean = payeeWrite { it.setPayeeLearnCategories(id, learn) }

    private inline fun payeeWrite(action: (ActualEntityWriter) -> Unit): Boolean {
        val writer = actualEntities ?: return false
        action(writer)
        return true
    }

    fun payeeLocationWritesSupported(): Boolean =
        actualDatabase?.payeeLocationWritesSupported() == true

    fun payeeLocations(): List<PayeeLocationSummary> {
        val database = actualDatabase ?: return emptyList()
        val names = database.fetchPayees().associate { it.id to it.name }
        return database.fetchPayeeLocations().mapNotNull { location ->
            val name = names[location.payeeId]?.takeIf { it.isNotBlank() && it != "Unknown" }
                ?: return@mapNotNull null
            PayeeLocationSummary(
                id = location.id,
                payeeId = location.payeeId,
                payeeName = name,
                latitude = location.latitude,
                longitude = location.longitude,
                createdAt = location.createdAt,
            )
        }
    }

    fun recordPayeeLocation(payeeName: String, coordinates: Coordinates): Boolean {
        val database = actualDatabase ?: return false
        if (!database.payeeLocationWritesSupported()) return false
        val payee = database.fetchPayees().firstOrNull {
            it.transferAccountId == null && it.name == payeeName
        } ?: return false
        return payeeLocationWriter?.record(payee.id, coordinates) != null
    }

    fun deletePayeeLocation(locationId: String): Boolean =
        payeeLocationWriter?.delete(locationId) == true

    fun clearPayeeLocations(payeeId: String): Int =
        payeeLocationWriter?.deleteAllForPayee(payeeId) ?: 0

    fun nearbyPayees(coordinates: Coordinates): List<NearbyPayeeSummary> =
        actualDatabase?.fetchNearbyPayees(coordinates)
            ?.mapNotNull { nearby ->
                nearby.payee.name.takeIf { it.isNotBlank() && it != "Unknown" }?.let { name ->
                    NearbyPayeeSummary(
                        locationId = nearby.location.id,
                        payeeName = name,
                        distanceMeters = nearby.distanceMeters,
                    )
                }
            }
            .orEmpty()

    fun rules(): List<Rule> = actualDatabase?.fetchRules().orEmpty()

    fun rulesSupported(): Boolean = actualDatabase?.rulesSupported() == true

    fun scheduleOwnedRuleIds(): Set<String> = actualDatabase?.scheduleOwnedRuleIds().orEmpty()

    /**
     * The schedules with their due dates shown for the user's [nonWorkingDays] (weekend and holidays). A weekend-skipping schedule's
     * stored `next_date` stays Actual's Saturday/Sunday result; only [ScheduleListItem.dueDate] (and
     * the status from it) follows the user's weekend, so nothing here changes what syncs.
     */
    fun schedules(
        today: DayDate = DayDate.today(),
        nonWorkingDays: com.azimulkabir.actua.data.home.NonWorkingDays = com.azimulkabir.actua.data.home.NonWorkingDays(),
    ): List<ScheduleListItem> {
        val db = actualDatabase ?: return emptyList()
        val schedules = db.fetchScheduleSummaries()
        val paid = db.fetchPaidScheduleIds(schedules)
        val accounts = db.fetchAccounts().associate { it.id to it.name }
        val payees = db.fetchPayees().associate { it.id to it.name }
        val upcomingLength = db.upcomingScheduledTransactionLength()
        return schedules.map { schedule ->
            val recurring = schedule.dateCondition as? com.azimulkabir.actua.data.schedules.ScheduleDateCondition.Recurring
            val displayDate = if (schedule.completed || recurring == null) null else {
                schedule.nextDate
                    ?.let { ScheduleRecurrence.displayDate(recurring.config, it, nonWorkingDays) }
                    ?.takeIf { it != schedule.nextDate }
            }
            ScheduleListItem(
                schedule,
                ScheduleStatusCalculator.status(
                    displayDate ?: schedule.nextDate, schedule.completed, schedule.id in paid,
                    ScheduleUpcomingLength.effective(schedule.customUpcomingLength, upcomingLength), today,
                ),
                schedule.accountId?.let(accounts::get),
                schedule.payeeId?.let(payees::get),
                displayDate,
            )
        }.sortedForDisplay()
    }

    /** Null when [transactionId] can be made into a one-time schedule; otherwise why not. */
    fun oneTimeScheduleProblem(transactionId: String): OneTimeScheduleProblem? {
        val transaction = actualDatabase?.fetchTransaction(transactionId) ?: return OneTimeScheduleProblem.NOT_FUTURE
        return OneTimeSchedule.problem(transaction, DayDate.today())
    }

    /** The transaction's distance from the upcoming window, shown before converting it. */
    fun oneTimeScheduleWindow(transactionId: String): OneTimeScheduleWindow? {
        val db = actualDatabase ?: return null
        val transaction = db.fetchTransaction(transactionId) ?: return null
        return OneTimeSchedule.window(transaction, DayDate.today(), db.upcomingScheduledTransactionLength())
    }

    /**
     * Actual's mobile "Schedule" action for a future transaction (`createSingleTimeScheduleFromTransaction`
     * then `transaction-delete`): a non-recurring posting schedule that carries the transaction's payee,
     * account, amount, category and notes (per line for a split), and the original row is removed. Both
     * writes commit as one batch, so a failure leaves the transaction in place with no schedule.
     * Returns the new schedule's id.
     */
    fun convertTransactionToOneTimeSchedule(transactionId: String): String {
        val database = actualDatabase ?: error("No budget is open")
        val transaction = database.fetchTransaction(transactionId)
            ?: throw IllegalArgumentException("That transaction no longer exists.")
        OneTimeSchedule.problem(transaction, DayDate.today())?.let { throw IllegalArgumentException(it.message) }
        val children = if (transaction.isParent) database.fetchChildTransactions(transaction.id) else emptyList()
        val scheduleId = java.util.UUID.randomUUID().toString().lowercase()
        val plan = ScheduleWriteBuilder.createOneTime(
            source = OneTimeSchedule.source(transaction, children),
            scheduleId = scheduleId,
            ruleId = java.util.UUID.randomUUID().toString().lowercase(),
            nextDateRowId = java.util.UUID.randomUUID().toString().lowercase(),
            now = System.currentTimeMillis(),
        )
        database.atomically {
            actualSchedules!!.apply(plan)
            actualWriter!!.deleteTransaction(transaction)
        }
        return scheduleId
    }

    /** The budget's default schedule upcoming window (`upcomingScheduledTransactionLength`), or null for 7 days. */
    fun upcomingScheduleLength(): String? = actualDatabase?.upcomingScheduledTransactionLength()

    fun scheduleTransactions(scheduleId: String): List<ScheduleLinkedTransaction> {
        val database = actualDatabase ?: return emptyList()
        val accounts = database.fetchAccounts().associate { it.id to it.name }
        return database.fetchScheduleTransactions(scheduleId).map { transaction ->
            ScheduleLinkedTransaction(
                id = transaction.id,
                date = DayDate.fromYyyymmdd(transaction.date),
                payeeName = transaction.payeeName ?: if (transaction.isParent) "Split" else "No payee",
                accountName = accounts[transaction.accountId] ?: "Unknown account",
                amountCents = transaction.amountCents,
            )
        }
    }

    fun discoverSchedules(): List<ScheduleDiscovery.DisplayProposal> {
        val database = actualDatabase ?: return emptyList()
        val accounts = database.fetchAccounts().associate { it.id to it.name }
        val payees = database.fetchPayees().associate { it.id to it.name }
        return database.discoverSchedules().map { proposal ->
            ScheduleDiscovery.DisplayProposal(
                proposal = proposal,
                payeeName = payees[proposal.payeeId] ?: "Unknown payee",
                accountName = accounts[proposal.accountId] ?: "Unknown account",
            )
        }
    }

    fun billCalendarItems(
        year: Int,
        month: Int,
        cardBills: Boolean,
        nonWorkingDays: com.azimulkabir.actua.data.home.NonWorkingDays = com.azimulkabir.actua.data.home.NonWorkingDays(),
    ): List<BillCalendarItem> {
        if (cardBills) return BillsCalendarEngine.itemsForCreditCards(creditCards(), year, month)
        val database = actualDatabase ?: return emptyList()
        val schedules = schedules(nonWorkingDays = nonWorkingDays)
        val categoryNames = database.fetchCategoryGroups().flatMap { it.categories }.associate { it.id to it.name }
        return BillsCalendarEngine.itemsForSchedules(
            schedules = schedules,
            paymentDates = database.fetchSchedulePaymentDates(schedules.map { it.schedule.id }),
            categoryNames = categoryNames,
            year = year,
            month = month,
            nonWorkingDays = nonWorkingDays,
        )
    }

    fun createDiscoveredSchedules(proposals: List<ScheduleDiscovery.Proposal>): Boolean {
        if (proposals.isEmpty()) return false
        val writer = actualSchedules ?: return false
        proposals.forEach { proposal ->
            writer.apply(ScheduleWriteBuilder.create(
                fields = proposal.formFields,
                scheduleId = java.util.UUID.randomUUID().toString().lowercase(),
                ruleId = java.util.UUID.randomUUID().toString().lowercase(),
                nextDateRowId = java.util.UUID.randomUUID().toString().lowercase(),
                now = System.currentTimeMillis(),
                today = DayDate.today(),
            ))
        }
        return true
    }

    fun unlinkScheduleTransaction(scheduleId: String, transactionId: String): Boolean {
        val transaction = actualDatabase?.fetchTransaction(transactionId) ?: return false
        require(transaction.scheduleId == scheduleId) { "This transaction is not linked to the schedule." }
        actualWriter!!.setScheduleLink(transaction, null)
        return true
    }

    fun setScheduleCompleted(scheduleId: String, completed: Boolean): Boolean {
        val schedule = actualDatabase?.fetchScheduleSummaries()?.firstOrNull { it.id == scheduleId }
            ?: return false
        if (schedule.completed == completed) return true
        actualSchedules!!.apply(ScheduleWriteBuilder.columns(
            schedule.id, "completed" to if (completed) 1 else 0,
        ))
        if (!completed) {
            val date = schedule.dateCondition ?: return true
            val next = com.azimulkabir.actua.data.schedules.ScheduleConditions.nextDate(
                date, DayDate.today(),
            ) ?: return true
            ScheduleWriteBuilder.nextDate(
                schedule, next, reset = true, now = System.currentTimeMillis(),
            )?.let(actualSchedules::apply)
        }
        return true
    }

    fun updateSchedule(scheduleId: String, fields: ScheduleFormFields, payeeName: String): Boolean {
        val database = actualDatabase ?: return false
        val schedule = database.fetchScheduleSummaries().firstOrNull { it.id == scheduleId } ?: return false
        // Actual's `updateSchedule` rejects another schedule's name (`checkIfScheduleExists`).
        fields.normalizedName?.let { name ->
            require(!database.scheduleNameExists(name, excludingId = schedule.id)) {
                "A schedule named $name already exists."
            }
        }
        val payeeId = payeeName.trim().takeIf(String::isNotEmpty)?.let {
            actualWriter!!.resolveOrCreatePayee(it).id
        }
        if (fields.postsTransaction) allowAutoPostingToRunAgainToday()
        val plan = ScheduleWriteBuilder.update(
            schedule = schedule,
            fields = fields.copy(payeeId = payeeId),
            now = System.currentTimeMillis(),
            today = DayDate.today(),
            newNextDateRowId = { java.util.UUID.randomUUID().toString() },
            newRuleId = { java.util.UUID.randomUUID().toString() },
        )
        actualSchedules!!.apply(plan)
        return true
    }

    /** Lets the next sync post a due-today occurrence of a schedule created or edited after today's run (#1411). */
    private fun allowAutoPostingToRunAgainToday() {
        activeMetadata?.id?.let { com.azimulkabir.actua.data.schedules.SchedulePoster.allowToRunAgainToday(appContext, it) }
    }

    fun createSchedule(fields: ScheduleFormFields, payeeName: String): Boolean {
        val database = actualDatabase ?: return false
        fields.normalizedName?.let { name ->
            require(!database.scheduleNameExists(name)) { "A schedule named $name already exists." }
        }
        val payeeId = payeeName.trim().takeIf(String::isNotEmpty)?.let {
            actualWriter!!.resolveOrCreatePayee(it).id
        }
        if (fields.postsTransaction) allowAutoPostingToRunAgainToday()
        val plan = ScheduleWriteBuilder.create(
            fields = fields.copy(payeeId = payeeId),
            scheduleId = java.util.UUID.randomUUID().toString().lowercase(),
            ruleId = java.util.UUID.randomUUID().toString().lowercase(),
            nextDateRowId = java.util.UUID.randomUUID().toString().lowercase(),
            now = System.currentTimeMillis(),
            today = DayDate.today(),
        )
        actualSchedules!!.apply(plan)
        return true
    }

    /**
     * Posts one linked transaction, dated today when [today] is set, else on the due date shown for
     * [nonWorkingDays]. A post before the due date pays that occurrence and moves the schedule on (see
     * [completeEarlyPost]); a post on or after it leaves `next_date` alone.
     */
    fun postScheduleTransaction(
        scheduleId: String,
        today: Boolean,
        nonWorkingDays: com.azimulkabir.actua.data.home.NonWorkingDays = com.azimulkabir.actua.data.home.NonWorkingDays(),
    ): Boolean {
        val schedule = actualDatabase?.fetchScheduleSummaries()?.firstOrNull { it.id == scheduleId }
            ?: return false
        require(!schedule.completed) { "Restart this schedule before posting a transaction" }
        val accountId = requireNotNull(schedule.accountId) { "This schedule has no account" }
        // Read the day once: it can change while the transaction is saved (upstream `postDay`).
        val postDay = DayDate.today()
        val date = if (today) postDay else schedule.nextDate?.let { stored ->
            val recurring = schedule.dateCondition as? com.azimulkabir.actua.data.schedules.ScheduleDateCondition.Recurring
            ScheduleStatusCalculator.postedDate(
                stored,
                recurring?.let { ScheduleRecurrence.displayDate(it.config, stored, nonWorkingDays) },
                schedule.dateOp,
                schedule.postsTransaction,
            )
        } ?: postDay
        actualWriter!!.createTransaction(
            ActualTransaction(
                id = java.util.UUID.randomUUID().toString().lowercase(),
                accountId = accountId,
                date = date.yyyymmdd,
                amountCents = schedule.postAmount,
                payeeId = schedule.payeeId,
                payeeName = null,
                categoryId = schedule.categoryId,
                categoryName = null,
                notes = null,
                cleared = false,
                reconciled = false,
                transferId = null,
                isParent = false,
                parentId = null,
                tombstone = false,
                sortOrder = null,
                importedPayee = null,
                scheduleId = schedule.id,
                transferAccountId = null,
            ),
            applyRules = true,
            runTransfers = true,
        )
        completeEarlyPost(schedule, postDay)
        return true
    }

    /**
     * Upstream `postTransactionForSchedule` (#9132): posting before the due date pays the upcoming
     * occurrence, so a recurring schedule moves to its next occurrence and a one-off schedule, or a
     * recurring one with no later occurrence, is completed. Otherwise the transaction dated before
     * `next_date` would not count as paid and the occurrence would come back.
     */
    private fun completeEarlyPost(schedule: ActualScheduleSummary, postDay: DayDate) {
        val current = schedule.nextDate ?: return
        if (current <= postDay) return
        when (val date = schedule.dateCondition) {
            is com.azimulkabir.actua.data.schedules.ScheduleDateCondition.Recurring -> {
                // `nextOccurrence` falls back to a bounded recurrence's final date; this returns null past the end.
                val next = ScheduleRecurrence.nextOccurrenceAfter(date.config, current)
                if (next == null) {
                    actualSchedules!!.apply(ScheduleWriteBuilder.columns(schedule.id, "completed" to 1))
                } else if (next > current) {
                    ScheduleWriteBuilder.nextDate(schedule, next, reset = false, now = System.currentTimeMillis())
                        ?.let(actualSchedules!!::apply)
                }
            }
            is com.azimulkabir.actua.data.schedules.ScheduleDateCondition.Fixed ->
                actualSchedules!!.apply(ScheduleWriteBuilder.columns(schedule.id, "completed" to 1))
            else -> Unit
        }
    }

    fun deleteSchedule(scheduleId: String): Boolean {
        val schedule = actualDatabase?.fetchScheduleSummaries()?.firstOrNull { it.id == scheduleId }
            ?: return false
        actualSchedules!!.apply(ScheduleWriteBuilder.delete(schedule))
        return true
    }

    fun skipScheduleNextDate(scheduleId: String): Boolean {
        val schedule = actualDatabase?.fetchScheduleSummaries()?.firstOrNull { it.id == scheduleId }
            ?: return false
        val current = schedule.nextDate ?: return false
        val recurring = schedule.dateCondition as? com.azimulkabir.actua.data.schedules.ScheduleDateCondition.Recurring
            ?: return false
        val next = ScheduleRecurrence.nextOccurrence(
            recurring.config, ScheduleRecurrence.skipSearchStart(current, recurring.config),
        ) ?: return false
        if (next == current) return false
        val plan = ScheduleWriteBuilder.nextDate(schedule, next, reset = false,
            now = System.currentTimeMillis()) ?: return false
        actualSchedules!!.apply(plan)
        return true
    }

    fun ruleEditorData(): RuleEditorData {
        val db = actualDatabase ?: return RuleEditorData()
        val groups = db.fetchCategoryGroups()
        val allAccounts = db.fetchAccounts()
        val allPayees = db.fetchPayees()
        val allCategories = groups.flatMap { it.categories }
        val accountNames = allAccounts.associate { it.id to it.name }
        val allNames = (allAccounts.map { it.id to it.name } + allPayees.map { payee ->
            val name = payee.name.takeIf { it.isNotBlank() }
                ?: payee.transferAccountId?.let(accountNames::get)?.let { "Transfer: $it" }
                ?: "Unknown payee"
            payee.id to name
        } +
            allCategories.map { it.id to it.name } + groups.map { it.id to it.name }).toMap()
        return RuleEditorData(
            accounts = allAccounts.filterNot { it.closed }.map { RuleChoice(it.id, it.name) },
            payees = allPayees.filter { it.transferAccountId == null && it.name.isNotBlank() && it.name != "Unknown" }
                .map { RuleChoice(it.id, it.name) },
            categories = groups.filterNot { it.hidden }.flatMap { it.categories }.filterNot { it.hidden }
                .map { RuleChoice(it.id, it.name) },
            categoryGroups = groups.filterNot { it.hidden }.map { RuleChoice(it.id, it.name) },
            names = allNames,
            transferPayees = allPayees.mapNotNull { payee ->
                val account = allAccounts.firstOrNull { it.id == payee.transferAccountId && !it.closed }
                account?.let { RuleChoice(payee.id, allNames.getValue(payee.id)) }
            },
        )
    }

    fun saveRule(rule: Rule): Boolean {
        require(rule.conditions.isNotEmpty()) { "Add at least one condition" }
        require(rule.actions.isNotEmpty()) { "Add at least one action" }
        actualEntities?.saveRule(rule) ?: return false
        return true
    }

    fun deleteRule(ruleId: String): Boolean {
        val db = actualDatabase ?: return false
        require(ruleId !in db.scheduleOwnedRuleIds()) { "This rule belongs to a schedule" }
        actualEntities!!.deleteRule(ruleId)
        return true
    }

    fun matchingTransactions(rule: Rule): List<ActualTransaction> {
        val db = actualDatabase ?: return emptyList()
        if (rule.conditions.isEmpty()) return emptyList()
        val context = db.ruleContext()
        return db.fetchAllAliveTransactions().filter {
            com.azimulkabir.actua.data.rules.RulesEngine.matches(it, rule.conditions, rule.conditionsOp, context)
        }
    }

    fun applyRuleNow(rule: Rule): Int {
        val db = actualDatabase ?: return 0
        val writer = actualWriter ?: return 0
        if (rule.conditions.isEmpty() || rule.actions.isEmpty()) return 0
        val context = db.ruleContext()
        val matching = db.fetchAllAliveTransactions().filter {
            com.azimulkabir.actua.data.rules.RulesEngine.matches(it, rule.conditions, rule.conditionsOp, context)
        }
        if (matching.isEmpty()) return 0

        val updates = mutableListOf<Pair<ActualTransaction, ActualTransaction>>()
        val inserts = mutableListOf<ActualTransaction>()
        val tombstones = mutableListOf<String>()

        for (tx in matching) {
            val result = com.azimulkabir.actua.data.rules.RulesEngine.apply(tx, listOf(rule), context)
            if (result.isDeleted) {
                tombstones += tx.id
                tx.transferId?.let { partnerId ->
                    val partner = db.fetchTransactionRow(partnerId)
                    if (partner != null) tombstones += partner.id
                }
            } else if (result.splitChildren.isNotEmpty()) {
                val parent = result.transaction.copy(
                    isParent = true, categoryId = null, categoryName = null,
                )
                updates += tx to parent
                var nextSort = tx.sortOrder ?: System.currentTimeMillis().toDouble()
                result.splitChildren.forEach { child ->
                    nextSort -= 1
                    val childTx = child.transaction.copy(
                        id = java.util.UUID.randomUUID().toString(),
                        parentId = tx.id,
                        isParent = false,
                        sortOrder = nextSort,
                    )
                    inserts += childTx
                }
            } else if (result.changedFields.isNotEmpty()) {
                val targetAccount = db.fetchPayees().firstOrNull { it.id == result.transaction.payeeId }?.transferAccountId
                if (targetAccount != null && targetAccount != tx.accountId && tx.transferId == null) {
                    val legs = writer.transferLegsFor(result.transaction)
                    if (legs != null) {
                        updates += tx to legs.first
                        inserts += legs.second
                    } else {
                        updates += tx to result.transaction
                    }
                } else {
                    updates += tx to result.transaction
                }
            }
        }

        if (updates.isEmpty() && inserts.isEmpty() && tombstones.isEmpty()) return 0
        writer.mutate(updates, inserts, tombstones)
        scheduleSync()
        return updates.size + tombstones.size + inserts.size
    }

    /** The months Actual has a budget for (`getBudgetRange`); null without an open budget. */
    fun budgetMonthRange(): ClosedRange<java.time.YearMonth>? = actualDatabase?.budgetRange()

    /**
     * Daily spending for the categories that carry an "Average of previous weeks" automation, over
     * the longest window any of them averages: weeks before the month starts, or before today for
     * a month that has not started.
     */
    private fun weeklyAverageHistories(
        db: com.azimulkabir.actua.data.budget.ActualBudgetDatabase,
        budget: com.azimulkabir.actua.data.budget.model.ActualBudgetMonth,
        month: java.time.YearMonth,
    ): Map<String, com.azimulkabir.actua.model.WeeklySpendingHistory> {
        val today = java.time.LocalDate.now()
        val weeksByCategory = (budget.categories + budget.hiddenCategories).mapNotNull { row ->
            val weeks = BudgetAutomationDocument.decode(row.goalDef, row.templateSource).supported
                .filter { it.type == BudgetTarget.Type.HISTORICAL && it.historicalMode == BudgetTarget.HistoricalMode.WEEKLY_AVERAGE }
                .maxOfOrNull { it.historicalWeeks }
            weeks?.let { row.categoryId to it }
        }
        if (weeksByCategory.isEmpty()) return emptyMap()
        val widest = com.azimulkabir.actua.model.WeeklyAverage.window(month, weeksByCategory.maxOf { it.second }, today)
        fun java.time.LocalDate.yyyymmdd() = year * 10_000 + monthValue * 100 + dayOfMonth
        return db.weeklySpendingHistory(weeksByCategory.map { it.first }, widest.start.yyyymmdd(), widest.end.yyyymmdd())
    }

    /** Each category's budgeted cents in [month], keyed by category id, hidden and income categories included. */
    fun budgetedCentsByCategoryId(month: java.time.YearMonth): Map<String, Long> {
        val db = actualDatabase ?: return emptyMap()
        val budget = runCatching { db.fetchBudgetMonth(month.toString()) }.getOrNull() ?: return emptyMap()
        return (budget.categories + budget.hiddenCategories).associate { it.categoryId to it.budgetedCents } +
            (budget.incomeCategories + budget.hiddenIncomeCategories).associate { it.categoryId to it.budgetedCents }
    }

    fun budgetGroups(month: String = currentMonth()): List<BudgetGroup> {
        actualDatabase?.let { db ->
            val budget = db.fetchBudgetMonth(month)
            val selectedMonth = java.time.YearMonth.parse(month)
            val histories = (1L..6L).map { offset -> db.fetchBudgetMonth(selectedMonth.minusMonths(offset).toString()) }
            val percentageSources = setOf("available funds", "all income") +
                (budget.incomeCategories + budget.hiddenIncomeCategories).flatMap {
                    listOfNotNull(it.categoryId, it.categoryName)
                }
            // One query for every category's note instead of one query (plus a hasTable check)
            // per category — this ran synchronously during composition on every dataVersion or
            // month change, so an O(categories) round-trip count mattered.
            val allCategoryIds = (budget.categories + budget.hiddenCategories).map { it.categoryId } +
                (budget.incomeCategories + budget.hiddenIncomeCategories).map { it.categoryId }
            val notes = db.fetchNotes(allCategoryIds)
            val weeklyHistories = weeklyAverageHistories(db, budget, selectedMonth)
            val expenseGroups = (budget.categories + budget.hiddenCategories).groupBy { it.groupId }.values
                .sortedBy { it.first().groupSortOrder }
                .map { rows ->
                    BudgetGroup(rows.first().groupName, rows.sortedBy { it.categorySortOrder }.map {
                        val automationDocument = BudgetAutomationDocument.decode(
                            it.goalDef, it.templateSource, percentageSources,
                        )
                        val cleanupDefinition = CleanupTarget.decode(it.cleanupDef)
                        BudgetCategory(
                            it.categoryName,
                            centsToDisplayUnits(it.budgetedCents),
                            centsToDisplayUnits(-it.spentCents),
                            centsToDisplayUnits(it.availableCents),
                            it.budgetedCents,
                            it.categoryId,
                            it.availableCents,
                            it.hidden,
                            -it.spentCents,
                            it.carryoverEnabled,
                            notes[it.categoryId].orEmpty(),
                            histories.mapNotNull { historyMonth ->
                                (historyMonth.categories + historyMonth.hiddenCategories)
                                    .firstOrNull { row -> row.categoryId == it.categoryId }
                                    ?.let { row -> BudgetHistory(historyMonth.month, row.budgetedCents, row.spentCents, row.goalCents) }
                            },
                            target = automationDocument.supported.singleOrNull(),
                            hasUnsupportedTarget = automationDocument.hasUnsupported,
                            automations = automationDocument.supported,
                            unsupportedAutomationTypes = automationDocument.unsupportedTypes,
                            automationReadOnly = !automationDocument.editable,
                            goalCents = it.goalCents,
                            longGoal = it.longGoal,
                            cleanupTargets = cleanupDefinition.targets,
                            cleanupInvalid = cleanupDefinition.invalid,
                            weeklyHistory = weeklyHistories[it.categoryId],
                        )
                    }, hidden = rows.first().groupHidden)
                }

            val incomeGroups = (budget.incomeCategories + budget.hiddenIncomeCategories)
                .groupBy { it.groupName }
                .map { (groupName, rows) ->
                    BudgetGroup(
                        name = groupName,
                        categories = rows.sortedBy { it.sortOrder }.map {
                            BudgetCategory(
                                name = it.categoryName,
                                assigned = centsToDisplayUnits(it.budgetedCents),
                                spent = centsToDisplayUnits(it.receivedCents),
                                actualAvailable = centsToDisplayUnits(it.receivedCents),
                                actualAssignedCents = it.budgetedCents,
                                id = it.categoryId,
                                availableCents = it.receivedCents,
                                hidden = it.hidden,
                                spentCents = -it.receivedCents,
                                carryoverEnabled = it.carryoverEnabled,
                                note = notes[it.categoryId].orEmpty(),
                                // spentCents holds the month's raw `sum-amount` (income received).
                                history = histories.mapNotNull { historyMonth ->
                                    (historyMonth.incomeCategories + historyMonth.hiddenIncomeCategories)
                                        .firstOrNull { row -> row.categoryId == it.categoryId }
                                        ?.let { row -> BudgetHistory(historyMonth.month, row.budgetedCents, row.receivedCents) }
                                },
                                isIncome = true,
                            )
                        },
                        hidden = rows.first().groupHidden,
                        isIncome = true,
                    )
                }
            return expenseGroups + incomeGroups
        }
        return emptyList()
    }

    /** The budget's synced number, date, fraction, privacy and currency preferences. */
    fun budgetDisplayFormats(): BudgetDisplayFormats =
        BudgetDisplayFormats.from(
            actualDatabase?.fetchPreferences(BudgetDisplayFormats.KEYS).orEmpty(),
            brazilian = isBrazilian(),
        )

    /** Fraction digits shown for the budget's synced `defaultCurrencyCode`: 0 for JPY, KRW and IRR, otherwise 2. Stored amounts always have two. */
    fun budgetDecimalPlaces(): Int =
        com.azimulkabir.actua.data.budget.CurrencyDecimals.of(actualDatabase?.defaultCurrencyCode())

    /** The budget's synced `hideFraction` preference, which budget templates round with. */
    fun budgetHidesFraction(): Boolean = actualDatabase?.hideFraction() ?: false

    /** The active budget type: [ActualBudgetDatabase.BUDGET_TYPE_ENVELOPE] or [ActualBudgetDatabase.BUDGET_TYPE_TRACKING]. */
    fun budgetType(): String = actualDatabase?.fetchBudgetType() ?: ActualBudgetDatabase.BUDGET_TYPE_ENVELOPE

    /**
     * Updates the synced `preferences.budgetType` to [type] (`"envelope"` or `"tracking"`).
     *
     * Persists via CRDT messages and triggers sync.
     */
    fun setBudgetType(type: String): Boolean {
        require(type == ActualBudgetDatabase.BUDGET_TYPE_ENVELOPE || type == ActualBudgetDatabase.BUDGET_TYPE_TRACKING) {
            "Unsupported budget type: $type"
        }
        actualEntities?.setPreference("budgetType", type) ?: return false
        return true
    }

    fun budgetScheduleFunding(month: String = currentMonth()): List<BudgetScheduleFunding> {
        val db = actualDatabase ?: return emptyList()
        val selected = runCatching { java.time.YearMonth.parse(month) }.getOrNull() ?: return emptyList()
        val monthStart = DayDate(selected.year, selected.monthValue, 1)
        val monthEnd = DayDate(selected.year, selected.monthValue, selected.lengthOfMonth())
        return db.fetchScheduleSummaries().mapNotNull { schedule ->
            // A schedule whose rule has no amount condition budgets 0, as upstream does (#9613), instead
            // of leaving the category's automation unresolved.
            val amount = kotlin.math.abs(schedule.amount?.postAmount ?: 0L)
            if (schedule.completed) return@mapNotNull null
            val condition = schedule.dateCondition ?: return@mapNotNull null
            val dates = when (condition) {
                is com.azimulkabir.actua.data.schedules.ScheduleDateCondition.Fixed ->
                    listOf(condition.day)
                is com.azimulkabir.actua.data.schedules.ScheduleDateCondition.Recurring ->
                    com.azimulkabir.actua.data.schedules.ScheduleRecurrence
                        .upcomingDates(condition.config, 64, monthStart)
                com.azimulkabir.actua.data.schedules.ScheduleDateCondition.Unsupported ->
                    return@mapNotNull null
            }
            val inMonth = dates.count { it >= monthStart && it <= monthEnd }
            val next = dates.firstOrNull { it >= monthStart }
                ?: schedule.nextDate
                ?: return@mapNotNull null
            val monthsUntil = (next.year - selected.year) * 12 +
                next.month - selected.monthValue
            val recurring = condition as? com.azimulkabir.actua.data.schedules.ScheduleDateCondition.Recurring
            BudgetScheduleFunding(
                id = schedule.id,
                name = schedule.name,
                amountCents = amount,
                hasAmount = schedule.amount != null,
                occurrencesInMonth = inMonth,
                monthsUntilNextOccurrence = monthsUntil,
                categoryId = schedule.categoryId,
                active = next >= monthStart,
                frequency = recurring?.config?.frequency?.name?.lowercase(),
                interval = recurring?.config?.interval ?: 1,
                nextDate = java.time.LocalDate.of(next.year, next.month, next.day),
                occurrencesInDueMonth = dates.count { it >= next && it.year == next.year && it.month == next.month },
            )
        }
    }

    fun budgetOverview(month: String = currentMonth()): BudgetOverview {
        actualDatabase?.let { db ->
            val budget = db.fetchBudgetMonth(month)
            // Actual's month totals: envelope budgets count hidden categories and groups, tracking
            // budgets leave them out (loot-core budget/envelope.ts, budget/tracking.ts).
            val totalled = if (budget.isTracking) budget.categories else budget.categories + budget.hiddenCategories
            val budgeted = totalled.sumOf { it.budgetedCents }
            val spent = totalled.sumOf { it.spentCents }
            val projected = month >= currentMonth()
            return BudgetOverview(
                toBudgetCents = budget.toBudgetCents,
                budgetedCents = budgeted,
                spentCents = spent,
                availableCents = totalled.sumOf { it.availableCents },
                bufferedCents = budget.bufferedCents,
                autoBufferedCents = budget.autoBufferedCents,
                savedCents = if (!budget.isTracking) null else if (projected) {
                    budget.incomeCategories.sumOf { it.budgetedCents } - budgeted
                } else {
                    budget.incomeCategories.sumOf { it.receivedCents } + spent
                },
                projectedSavings = budget.isTracking && projected,
            )
        }
        return BudgetOverview(null, 0, 0, 0)
    }

    /** The counts for the supporter greeting; zeros when no budget is open. */
    fun greetingStats(fromDay: Int, toDay: Int): ActualBudgetDatabase.GreetingStats =
        actualDatabase?.fetchGreetingStats(fromDay, toDay) ?: ActualBudgetDatabase.GreetingStats(0, 0)

    fun accounts(): List<Account> {
        actualDatabase?.let { db ->
            val fetched = db.fetchAccounts()
            val bankLinks = db.fetchBankSyncAccounts().associateBy { it.id }
            val notes = db.fetchNotes(fetched.map { "account-${it.id}" })
            val groups = db.fetchAccountGroups().associateBy { it.id }
            val snapshots = if (bankLinks.values.none { it.source == "pluggyai" }) emptyMap() else bankSnapshots()
            return fetched.map {
                val group = it.groupId?.let(groups::get)
                Account(
                    name = it.name,
                    balance = centsToDisplayUnits(it.balanceCents),
                    type = it.type.name.lowercase().replaceFirstChar(Char::uppercase),
                    offBudget = it.offBudget,
                    closed = it.closed,
                    balanceCents = it.balanceCents,
                    id = it.id,
                    clearedCents = it.clearedCents,
                    unclearedCents = it.unclearedCents,
                    reconciledCents = it.reconciledCents,
                    note = notes["account-${it.id}"].orEmpty(),
                    bankSyncSource = bankLinks[it.id]?.source,
                    bankSyncStatus = bankLinks[it.id]?.status,
                    bankSyncLastSync = bankLinks[it.id]?.lastSync,
                    groupId = group?.id,
                    groupName = group?.name,
                    groupSortOrder = group?.sortOrder ?: 0.0,
                    lastReconciled = it.lastReconciled,
                    lastSyncedBalanceCents = it.balanceCurrentCents,
                    isCofrinho = bankLinks[it.id]?.let { link ->
                        link.source == "pluggyai" && link.externalId.startsWith(PluggyInvestmentFeed.INVESTMENT_PREFIX)
                    } == true,
                    institutionId = bankLinks[it.id]?.let { link -> institutionOf(link, snapshots[link.id]) }?.id,
                    bankReportsUsedLimit = snapshots[it.id]?.kind == SnapshotKind.CARD,
                )
            }
        }
        return emptyList()
    }

    /**
     * [liveBalances] asks the bank itself for the balances (Pluggy on this device only); it spends the
     * bank's monthly quota, so only a refresh the user asks for sets it.
     */
    fun syncBanks(
        accountId: String? = null, onlyAccountIds: Set<String>? = null,
        trigger: SyncTrigger = SyncTrigger.MANUAL, liveBalances: Boolean = false,
    ): BankSyncResult {
        val database = actualDatabase ?: error("Open an Actual budget before syncing banks.")
        if (activeMetadata?.isDemo == true) return BankSyncResult(0, 0, problems = emptyList())
        // Local budgets sync Pluggy directly, regardless of other saved server sessions.
        val client = serverBankSyncClientOrNull()
        val result = runCatching {
            BankSyncLock.withLock {
                BankSyncService(
                    database, requireNotNull(actualWriter), requireNotNull(actualEntities), client?.server,
                    cloudFileId = serverBudgetFileId(),
                    pluggy = if (pluggyOnDevice()) devicePluggySource(liveBalances) else null,
                    pluggyOrigin = ::pluggyOrigin,
                    noServerMessage = appContext.getString(R.string.bank_sync_needs_server),
                    missingPluggyCredentials = appContext.getString(R.string.pluggy_device_not_saved),
                    pluggyMessages = DevicePluggyMessages(
                        rejected = appContext.getString(R.string.pluggy_credentials_rejected),
                        accountMissing = appContext.getString(R.string.pluggy_account_missing),
                        unreachable = appContext.getString(R.string.pluggy_unreachable),
                        refused = { status -> appContext.getString(R.string.pluggy_refused, status) },
                        invalidResponse = appContext.getString(R.string.pluggy_device_invalid_response),
                    ),
                    yieldPayee = appContext.getString(R.string.investment_yield_payee),
                    onProgress = { done, total, name -> BankSyncProgress.report(SyncProgress(done, total, name)) },
                ).sync(client?.serverUrl, client?.token, accountId, onlyAccountIds)
            }
        }.also { BankSyncProgress.report(null) }.onFailure { DiagnosticsLog.bankSyncFailed(it) }.getOrThrow()
        linkInvestmentTransfers(database, result.added, result.mapped)
        linkOwnMoves(database, result)
        recordPots(database, result.snapshots)
        // Diagnostics get counts and each synced account's status code, never account names (#225).
        val statuses = database.fetchBankSyncAccounts()
            .filter { !it.closed && (accountId == null || it.id == accountId) && (onlyAccountIds == null || it.id in onlyAccountIds) }
            .map { it.status ?: "none" }
        DiagnosticsLog.bankSync(result.accountsSynced, result.imported, result.matched, result.updated, statuses)
        ActiveBudgetStore(appContext).budgetId?.let {
            NewBankTransactions(appContext).record(it, result.added)
            InvestedBalanceStore(appContext).record(it, result.invested, DayDate.today().yyyymmdd)
            BankSnapshotStore(appContext).record(it, result.snapshots)
            if (result.outcomes.isNotEmpty()) SyncHistoryStore(appContext).record(it, SyncRun(
                System.currentTimeMillis(), trigger,
                result.outcomes.map { one -> SyncRunAccount(one.accountId, one.imported, one.updated, one.matched, one.problem, one.downloaded) },
            ))
        }
        return result
    }

    /**
     * Groschen only: money moved into or out of a cofrinho shows up in the cofrinho and in the
     * checking account. Each new cofrinho row with exactly one opposite row in another Pluggy
     * account (see [InvestmentSync.pairTransfers]) becomes a transfer, so it is not an expense.
     */
    private fun linkInvestmentTransfers(database: ActualBudgetDatabase, added: Map<String, List<String>>, mapped: Set<String> = emptySet()) {
        val pluggyAccounts = database.fetchBankSyncAccounts().filter { it.source == "pluggyai" && !it.closed }
        pluggyAccounts.groupBy(::pluggyScope).values.forEach { links ->
            linkProfileInvestmentTransfers(database, added, mapped, links)
        }
    }

    // A match on amount and date (or on a generic transfer label) does not establish shared ownership.
    private fun pluggyScope(link: ActualBudgetDatabase.BankSyncAccount): String =
        pluggyOrigin(link).takeUnless { it == PluggyOrigins.UNKNOWN } ?: "unverified-link:${link.id}"

    private fun pluggyOrigin(link: ActualBudgetDatabase.BankSyncAccount): String {
        val key = PluggyOrigins.key(link.id)
        val bound = actualDatabase?.fetchPreferences(listOf(key))?.get(key)
        val baseline = if (bound != null || PluggyProfileIds.embeddedTag(link.externalId) != null) PluggyOrigins.UNKNOWN
            else PluggyCredentialStore(appContext).legacyPrimary()
        return PluggyOrigins.resolve(link.externalId, bound, baseline, isServerBacked)
    }

    private fun currentPluggySlot(link: ActualBudgetDatabase.BankSyncAccount): PluggyProfileSlot? {
        val tag = pluggyOrigin(link)
        if (!PluggyOrigins.app(tag)) return null
        return PluggyCredentialStore(appContext).loadProfiles().entries.singleOrNull {
            PluggyProfileIds.applicationTag(it.value.clientId) == tag
        }?.key
    }

    /** Pin legacy records while the original settings and budget route still exist. No ledger rows are changed. */
    private fun preserveOpenBudgetPluggyOrigins() {
        val db = actualDatabase ?: return
        val writer = actualEntities ?: return
        db.batchLocalWrite {
            for (link in db.fetchBankSyncAccounts().filter { it.source == "pluggyai" }) {
                val key = PluggyOrigins.key(link.id)
                if (db.fetchPreferences(listOf(key))[key] == null) {
                    writer.setPreference(key, PluggyOrigins.encoded(pluggyOrigin(link), link.externalId))
                }
            }
        }
    }

    private fun linkProfileInvestmentTransfers(
        database: ActualBudgetDatabase, added: Map<String, List<String>>, mapped: Set<String>,
        accounts: List<ActualBudgetDatabase.BankSyncAccount>,
    ) {
        val (investments, others) = accounts.partition { it.externalId.startsWith(PluggyInvestmentFeed.INVESTMENT_PREFIX) }
        fun ActualTransaction.candidate() = TransferCandidate(id, accountId, date, amountCents)
        val newRows = investments.flatMap { account -> added[account.id].orEmpty() }
            .mapNotNull(database::fetchTransactionRow)
            .filter { it.transferId == null && !it.isParent && it.parentId == null && !it.tombstone }
            .map { it.candidate() }
        if (newRows.isEmpty() || others.isEmpty()) return
        val from = newRows.minOf { it.date }.let { InvestmentSync.shiftDays(it, -3) }
        val to = newRows.maxOf { it.date }.let { InvestmentSync.shiftDays(it, 3) }
        val checkingRows = others.flatMap { account ->
            database.fetchTransactions(accountId = account.id, limit = 1000, startDate = from, endDate = to)
        }.filter { it.transferId == null && !it.isParent && it.parentId == null }.map { it.candidate() }
        val linked = InvestmentSync.pairTransfers(newRows, checkingRows).filter { (investmentRow, checkingRow) ->
            runCatching { linkAsTransfer(checkingRow, investmentRow) }
                .onFailure { DiagnosticsLog.bankSyncFailed(it) }.isSuccess
        }
        // A transfer is never mapped: a category the bank map gave the checking row on this sync goes.
        val toClear = BankCategoryMap.mappedToClear(linked, mapped)
        if (toClear.isNotEmpty()) runCatching { actualWriter?.clearCategories(toClear) }.onFailure { DiagnosticsLog.bankSyncFailed(it) }
    }

    /**
     * Groschen only: a card bill paid from a linked account, or money sent between two accounts of the
     * same holder, becomes a transfer when both rows say so (see [OwnMoves]). No money moves: the two
     * rows already exist and only get linked, as "Make transfer" does.
     */
    private fun linkOwnMoves(database: ActualBudgetDatabase, result: BankSyncResult) {
        val newIds = result.added.values.flatten().toSet()
        if (newIds.isEmpty()) return
        val snapshots = bankSnapshots() + result.snapshots
        val links = database.fetchBankSyncAccounts().filter {
            it.source == "pluggyai" && !it.closed && !it.externalId.startsWith(PluggyInvestmentFeed.INVESTMENT_PREFIX)
        }
        if (links.size < 2) return
        val dates = newIds.mapNotNull(database::fetchTransactionRow).map { it.date }.ifEmpty { return }
        val accounts = database.fetchAccounts().associateBy { it.id }
        fun candidateRows(link: ActualBudgetDatabase.BankSyncAccount): List<OwnMove> {
            val card = accountKind(link, snapshots[link.id], accounts[link.id]?.type) == SnapshotKind.CARD
            val institution = institutionOf(link, snapshots[link.id])
            return database.fetchTransactions(accountId = link.id, limit = Int.MAX_VALUE,
                startDate = InvestmentSync.shiftDays(dates.min(), -3), endDate = InvestmentSync.shiftDays(dates.max(), 3))
                .filter { it.transferId == null && !it.isParent && it.parentId == null }
                .map { OwnMove(it.id, it.accountId, com.azimulkabir.actua.data.bank.institution.day(it.date), it.amountCents, card, BankPanels.read(it, card, institution).kind) }
        }
        val linked = links.groupBy(::pluggyScope).values.filter { it.size >= 2 }.flatMap { group ->
            OwnMoves.pairs(group.flatMap(::candidateRows), newIds)
        }.filter { (from, to) ->
            runCatching { linkAsTransfer(from, to) }.onFailure { DiagnosticsLog.bankSyncFailed(it) }.isSuccess
        }
        val toClear = linked.flatMap { listOf(it.first, it.second) }.filter { it in result.mapped }
        if (toClear.isNotEmpty()) runCatching { actualWriter?.clearCategories(toClear) }.onFailure { DiagnosticsLog.bankSyncFailed(it) }
    }

    private fun bankSnapshots(): Map<String, BankAccountSnapshot> =
        ActiveBudgetStore(appContext).budgetId?.let { BankSnapshotStore(appContext).read(it) } ?: emptyMap()

    /** The bank behind a Pluggy account: what the last sync learned, or the account's own name before one. */
    private fun institutionOf(link: ActualBudgetDatabase.BankSyncAccount, snapshot: BankAccountSnapshot?): Institution? =
        if (link.source != "pluggyai") null else Institutions.byId(snapshot?.institutionId) ?: Institutions.byName(link.name)

    private fun accountKind(
        link: ActualBudgetDatabase.BankSyncAccount, snapshot: BankAccountSnapshot?, type: com.azimulkabir.actua.data.budget.model.ActualAccountType?,
    ): SnapshotKind = snapshot?.kind ?: when {
        link.externalId.startsWith(PluggyInvestmentFeed.INVESTMENT_PREFIX) -> SnapshotKind.INVESTMENT
        type == com.azimulkabir.actua.data.budget.model.ActualAccountType.CREDIT -> SnapshotKind.CARD
        else -> SnapshotKind.BANK
    }

    /** Groschen only: everything the panel of [accountId]'s bank shows, or null when that bank has no panel. */
    fun bankPanel(accountId: String, today: java.time.LocalDate = java.time.LocalDate.now(), now: java.time.Instant = java.time.Instant.now()): BankPanel? {
        val db = actualDatabase ?: return null
        val links = db.fetchBankSyncAccounts().filter { it.source == "pluggyai" && !it.closed }
        val snapshots = bankSnapshots()
        val opened = links.firstOrNull { it.id == accountId } ?: return null
        val institution = institutionOf(opened, snapshots[opened.id])?.takeIf { it.hasPanel } ?: return null
        val scope = pluggyScope(opened)
        val members = links.filter { pluggyScope(it) == scope && institutionOf(it, snapshots[it.id])?.id == institution.id }
        return buildPanel(db, institution, members, snapshots, accountId, today, now)
    }

    /**
     * Groschen only: the same reading for every Pluggy bank, with a panel of its own or not, so cofrinhos of
     * any institution are listed together. A bank Groschen does not know is a group of one account.
     */
    fun bankPanels(today: java.time.LocalDate = java.time.LocalDate.now(), now: java.time.Instant = java.time.Instant.now()): List<BankPanel> {
        val db = actualDatabase ?: return emptyList()
        val snapshots = bankSnapshots()
        return db.fetchBankSyncAccounts().filter { it.source == "pluggyai" && !it.closed }.groupBy { link ->
            val institution = institutionOf(link, snapshots[link.id]) ?: Institution("account:${link.id}", snapshots[link.id]?.connectorName ?: link.name)
            institution to pluggyScope(link)
        }.map { (group, links) -> buildPanel(db, group.first, links, snapshots, links.first().id, today, now) }
    }

    private fun buildPanel(
        db: ActualBudgetDatabase, institution: Institution, links: List<ActualBudgetDatabase.BankSyncAccount>, snapshots: Map<String, BankAccountSnapshot>,
        accountId: String, today: java.time.LocalDate, now: java.time.Instant,
    ): BankPanel {
        val cardConfigs = db.fetchCreditCardConfigs()
        val accounts = db.fetchAccounts().associateBy { it.id }
        val members = links.mapNotNull { link ->
            val account = accounts[link.id] ?: return@mapNotNull null
            val kind = accountKind(link, snapshots[link.id], account.type).let { if (snapshots[link.id] == null && link.id in cardConfigs) SnapshotKind.CARD else it }
            PanelAccount(link.id, account.name, kind, account.balanceCents, account.clearedCents, account.balanceCurrentCents, snapshots[link.id], link.lastSync?.toLongOrNull())
        }
        val memberIds = members.mapTo(HashSet()) { it.id }
        val history = syncHistory().mapNotNull { run ->
            run.accounts.filter { it.accountId in memberIds }.takeIf { it.isNotEmpty() }?.let { run.copy(accounts = it) }
        }
        fun stripped(prefix: String) = db.fetchPreferencesWithPrefix(prefix).mapKeys { it.key.removePrefix(prefix) }
        return BankPanels.build(PanelInput(
            institution = institution, accounts = members, openedAccountId = accountId,
            transactions = members.flatMap { db.fetchTransactions(accountId = it.id, limit = Int.MAX_VALUE) },
            potSettings = stripped(PotSettings.PREFERENCE_PREFIX).mapNotNull { (key, value) -> PotSettings.parse(key, value) },
            potRules = stripped(PotRules.PREFERENCE_PREFIX).mapNotNull { (id, value) -> PotRules.parse(value)?.let { id to it } }.toMap(),
            defaultWords = cofrinhoKeywords(db), potAnswers = stripped(PotAssignments.PREFERENCE_PREFIX),
            refundAnswers = stripped(RefundMatcher.PREFERENCE_PREFIX),
            history = history, investedChoice = investedRelation(db, accountId), now = now, today = today,
            reservedChoices = members.mapNotNull { member -> reservedRelation(db, member.id)?.let { member.id to it } }.toMap(),
            potRecords = stripped(PotRecord.PREFERENCE_PREFIX).mapNotNull { (key, value) -> PotRecord.parse(value)?.let { key to it } }.toMap(),
            potHistory = PotHistory.parse(db.fetchPreferencesWithPrefix(PotHistory.PREFERENCE_PREFIX)),
            operationAnswers = stripped(OperationAnswers.PREFERENCE_PREFIX), loanAnswers = stripped(LoanPayments.PREFERENCE_PREFIX),
        )).copy(profileNumber = links.firstOrNull { it.id == accountId }?.let(::currentPluggySlot)?.let { it.ordinal + 1 })
    }

    private fun reservedRelation(db: ActualBudgetDatabase, accountId: String): ReservedRelation? =
        ReservedRelation.preference(accountId).let { id -> ReservedRelation.of(db.fetchPreferences(listOf(id))[id]) }

    /** Saves whether an account's cofrinhos are in its balance, as the user checked in the bank's app; null goes back to not knowing. */
    fun setReservedRelation(accountId: String, relation: ReservedRelation?): Boolean = savePreferences(mapOf(ReservedRelation.preference(accountId) to relation?.code))

    /** Saves the kind the user gave a row, or null to follow the bank again. The row itself does not change. */
    fun setOperationKind(transactionId: String, kind: OperationKind?): Boolean = savePreferences(mapOf(OperationAnswers.PREFERENCE_PREFIX + transactionId to kind?.name))

    /** The user's answer for a contract's payment: the row it is, an empty string for none, or null to ask again. */
    fun answerLoanPayment(paymentKey: String, rowId: String?): Boolean = savePreferences(mapOf(LoanPayments.PREFERENCE_PREFIX + paymentKey to rowId))

    /** Gives each row in [answers] its cofrinho in one write; null takes the answer back. */
    fun assignPotRows(answers: Map<String, String?>): Boolean = savePreferences(answers.mapKeys { PotAssignments.PREFERENCE_PREFIX + it.key })

    /** Saves several cofrinhos' settings in one write (a new order, or one that continues another). */
    fun savePots(pots: List<PotSettings>): Boolean = savePreferences(pots.associate { PotSettings.PREFERENCE_PREFIX + it.key to it.toJson() })

    /** How the cofrinhos list is sorted. */
    fun potSort(): PotSort = actualDatabase?.fetchPreferences(listOf(PotSort.PREFERENCE_ID))?.get(PotSort.PREFERENCE_ID)
        .let { saved -> PotSort.entries.firstOrNull { it.name == saved } } ?: PotSort.BALANCE_HIGH

    fun savePotSort(sort: PotSort): Boolean = savePreferences(mapOf(PotSort.PREFERENCE_ID to sort.name))

    /** Gives uncategorized rows the category the user accepted. Rows that got one meanwhile are left alone. */
    fun categorizeRows(rowIds: List<String>, categoryId: String): Boolean = (actualWriter?.setCategories(rowIds.associateWith { categoryId }) ?: 0) > 0

    /**
     * Groschen only: how much can be spent each day until the end of the month, from the money already there.
     * Reads only; null without an open account to spend from.
     */
    fun dailyForecast(
        today: java.time.LocalDate = java.time.LocalDate.now(),
        nonWorkingDays: com.azimulkabir.actua.data.home.NonWorkingDays = com.azimulkabir.actua.data.home.NonWorkingDays(),
        now: java.time.Instant = java.time.Instant.now(),
    ): DailyForecast? {
        val db = actualDatabase ?: return null
        val day = DayDate.from(today)
        val accounts = db.fetchAccounts()
        val panels = bankPanels(today, now)
        val configs = db.fetchCreditCardConfigs()
        val bankCards = panels.flatMap { it.accounts }.filter { it.kind == SnapshotKind.CARD }.mapTo(HashSet()) { it.id }
        val cards = accounts.filter { !it.closed && (it.id in configs || it.id in bankCards || it.type == com.azimulkabir.actua.data.budget.model.ActualAccountType.CREDIT) }
        val from = DayDate(today.year, today.monthValue, 1).addingMonths(-1).yyyymmdd
        val recent = db.fetchTransactions(limit = Int.MAX_VALUE, startDate = from).filter { it.parentId == null && !it.tombstone }
        // The ledger includes old pending rows too. Read those beyond the recent statement window
        // without pulling the entire settled transaction history into each forecast.
        val olderPending = db.fetchTransactions(limit = Int.MAX_VALUE, unclearedOnly = true,
            endDate = DayDate.fromYyyymmdd(from)!!.addingDays(-1).yyyymmdd)
            .filter { it.parentId == null && !it.tombstone && it.pending && it.amountCents > 0 }
        val forecastRows = recent + olderPending
        val notYetAvailable = forecastRows.filter { it.date > day.yyyymmdd || (it.pending && !it.cleared && it.amountCents > 0) }
            .groupBy { it.accountId }.mapValues { (_, rows) -> rows.sumOf { it.amountCents } }
        fun balanceToday(account: com.azimulkabir.actua.data.budget.model.ActualAccount) = account.balanceCents - (notYetAvailable[account.id] ?: 0L)
        val dues = db.fetchCreditCardStatementDues(cards.flatMap { account ->
            val cycle = configs[account.id]?.let { CreditCardCycle(it.statementDay, it.paymentDue) } ?: return@flatMap emptyList()
            // The open statement goes last: it may still close and fall due this month.
            val open = cycle.cycleRange(day).second
            (cycle.statementDueCycles(day).map { it.end to it.dueDate } + (open to cycle.dueDate(open))).map { (end, due) ->
                ActualBudgetDatabase.StatementDueRequest(account.id, end, due, balanceToday(account))
            }
        }, through = day, ignorePendingCredits = true)
        val links = strippedPreferences(db, ForecastPreferences.LINK_PREFIX)
        val linked = links.values.mapNotNull(ForecastPreferences::transactionId).toSet() - forecastRows.mapTo(HashSet()) { it.id }
        val payees = db.fetchPayees().associate { it.id to it.transferAccountId }
        // What the bank, or the user correcting it, says each row is.
        val kinds = panels.flatMap { it.rows }.associate { it.id to it.reading.kind }
        val accountNames = accounts.associate { it.id to com.azimulkabir.actua.util.PrivacyText.mask(it.name) }
        return ForecastBuilder.build(ForecastSource(
            today = today, now = now, accounts = accounts, panels = panels,
            schedules = schedules(day, nonWorkingDays).map { ForecastSchedule(it, it.schedule.payeeId?.let(payees::get)) },
            cards = cards.map { ForecastCard(it.id, it.name, balanceToday(it), dues[it.id]) },
            loans = loans().map { it.copy(balanceCents = it.balanceCents - (notYetAvailable[it.accountId] ?: 0L)) },
            rows = (forecastRows + db.fetchTransactionsByIds(linked.toList())).map { row ->
                val text = row.payeeName ?: row.importedPayee ?: row.notes.orEmpty()
                StatementRow(row.id, row.accountId, com.azimulkabir.actua.data.bank.institution.day(row.date), row.amountCents,
                    com.azimulkabir.actua.util.PrivacyText.title(text, row.notes), row.scheduleId, row.transferAccountId, row.startingBalance,
                    com.azimulkabir.actua.data.finance.MoneyClassifier.onlyMoved(row.categoryId, kinds[row.id]),
                    pending = row.pending && !row.cleared, accountName = accountNames[row.accountId])
            },
            marginCents = ForecastPreferences.margin(db.fetchPreferences(listOf(ForecastPreferences.MARGIN))[ForecastPreferences.MARGIN]),
            links = links,
            overrides = strippedPreferences(db, ForecastPreferences.OVERRIDE_PREFIX).mapNotNull { (key, value) -> ForecastOverride.parse(value)?.let { key to it } }.toMap(),
            nonWorkingDays = nonWorkingDays,
        ))
    }

    private fun strippedPreferences(db: ActualBudgetDatabase, prefix: String): Map<String, String> =
        db.fetchPreferencesWithPrefix(prefix).mapKeys { it.key.removePrefix(prefix) }

    /** Saves what the user wants left at the end of the month. */
    fun saveForecastMargin(cents: Long): Boolean {
        require(cents >= 0) { "The safety margin can't be negative" }
        return savePreferences(mapOf(ForecastPreferences.MARGIN to cents.toString()))
    }

    /**
     * Says which transaction pays a commitment; null undoes the link and keeps it undone. The transaction
     * itself never changes. False when it no longer exists or already pays another commitment.
     */
    @Synchronized
    fun linkForecast(commitmentKey: String, transactionId: String?): Boolean {
        val db = actualDatabase ?: return false
        val value = transactionId?.let { id ->
            val row = db.fetchTransaction(id) ?: return false
            if (row.startingBalance || row.amountCents == 0L) return false
            ForecastPreferences.transaction(id).also { link ->
                if (strippedPreferences(db, ForecastPreferences.LINK_PREFIX).any { it.key != commitmentKey && it.value == link }) return false
            }
        } ?: ForecastPreferences.NONE
        return savePreferences(mapOf(ForecastPreferences.LINK_PREFIX + commitmentKey to value))
    }

    /**
     * Compare the exact evidence shown by the dialog (or by Undo) with the current projection.
     * Check and preference write share one SQLite transaction: a bank update cannot replace a
     * posting between them. Neither confirmation nor Undo edits the posting itself.
     */
    @Synchronized
    fun linkReviewedForecast(
        budgetId: String, expected: ForecastCommitment, selected: StatementRow?,
        today: java.time.LocalDate = java.time.LocalDate.now(),
        nonWorkingDays: com.azimulkabir.actua.data.home.NonWorkingDays = com.azimulkabir.actua.data.home.NonWorkingDays(),
    ): Boolean {
        val db = actualDatabase ?: return false
        fun sameBudget() = !closeRequested && activeMetadata?.id == budgetId && ActiveBudgetStore(appContext).budgetId == budgetId
        if (!sameBudget()) return false
        return deferringSync {
            db.atomically {
                val forecast = dailyForecast(today, nonWorkingDays) ?: return@atomically false
                val current = (forecast.commitments + forecast.postponed).singleOrNull { it.key == expected.key }
                    ?: return@atomically false
                // Includes status, due date, amount, account, exact candidate evidence and former match.
                if (current != expected) return@atomically false
                if (selected != null) {
                    val offered = ReconciliationReview.forCommitment(forecast, current).any { it.row == selected } ||
                        selected in ReconciliationReview.forManualSelection(forecast, current)
                    if (!offered) return@atomically false
                } else if (current.status != CommitmentStatus.NEEDS_REVIEW &&
                    !(current.status == CommitmentStatus.PAID && current.matched != null)) return@atomically false
                sameBudget() && linkForecast(current.key, selected?.id)
            }
        }
    }

    /** Reopen the exact rejected association the user saw; never erase a subsequent synced match. */
    @Synchronized
    fun forgetReviewedForecastLink(
        budgetId: String, expected: ForecastCommitment, today: java.time.LocalDate,
        nonWorkingDays: com.azimulkabir.actua.data.home.NonWorkingDays = com.azimulkabir.actua.data.home.NonWorkingDays(),
    ): Boolean {
        val db = actualDatabase ?: return false
        fun sameBudget() = !closeRequested && activeMetadata?.id == budgetId && ActiveBudgetStore(appContext).budgetId == budgetId
        if (!expected.unlinked || !sameBudget()) return false
        val key = ForecastPreferences.LINK_PREFIX + expected.key
        return deferringSync {
            db.atomically {
                if (db.fetchPreferences(listOf(key))[key] != ForecastPreferences.NONE) return@atomically false
                val forecast = dailyForecast(today, nonWorkingDays) ?: return@atomically false
                val current = (forecast.commitments + forecast.postponed).singleOrNull { it.key == expected.key }
                current == expected && sameBudget() && forgetForecastLink(expected.key)
            }
        }
    }

    /** Forgets the user's answer, so the statement is searched again. */
    fun forgetForecastLink(commitmentKey: String): Boolean = savePreferences(mapOf(ForecastPreferences.LINK_PREFIX + commitmentKey to null))

    /** Saves a corrected due date or a dismissal; an empty one goes back to the original. */
    fun overrideForecast(commitmentKey: String, override: ForecastOverride): Boolean =
        savePreferences(mapOf(ForecastPreferences.OVERRIDE_PREFIX + commitmentKey to override.toJson()))

    private fun savePreferences(values: Map<String, String?>): Boolean {
        val entities = actualEntities ?: return false
        if (values.isNotEmpty()) entities.setPreferences(values)
        return true
    }

    /** Groschen only: what Home shows of the linked banks, or null when none has cofrinhos or contracts. */
    fun homeBank(today: java.time.LocalDate = java.time.LocalDate.now(), panels: List<BankPanel> = bankPanels(today)): HomeBank? {
        val db = actualDatabase ?: return null
        val cards = db.fetchCreditCardConfigs().keys
        return HomeBank.of(panels, db.fetchAccounts().filter { !it.closed }.map {
            HomeBank.Ledger(it.id, it.balanceCents, card = it.id in cards || it.type == com.azimulkabir.actua.data.budget.model.ActualAccountType.CREDIT,
                debt = it.type == com.azimulkabir.actua.data.budget.model.ActualAccountType.DEBT || it.type == com.azimulkabir.actua.data.budget.model.ActualAccountType.MORTGAGE)
        }, today)
    }

    /**
     * Keeps what this sync said about each cofrinho: a new balance, a new name, or its absence from a
     * complete listing. Read and written under the sync lock, so two syncs cannot drop each other's day.
     */
    internal fun recordPots(database: ActualBudgetDatabase? = actualDatabase, snapshots: Map<String, BankAccountSnapshot>) = com.azimulkabir.actua.data.bank.BankSyncLock.withLock {
        val banks = snapshots.filterValues { it.kind == SnapshotKind.BANK }
        if (database == null) return@withLock
        if (banks.isEmpty()) return@withLock
        runCatching {
            val records = database.fetchPreferencesWithPrefix(PotRecord.PREFERENCE_PREFIX)
                .mapNotNull { (id, value) -> PotRecord.parse(value)?.let { id.removePrefix(PotRecord.PREFERENCE_PREFIX) to it } }.toMap()
            val history = PotHistory.parse(database.fetchPreferencesWithPrefix(PotHistory.PREFERENCE_PREFIX))
            savePreferences(banks.flatMap { (id, snapshot) -> PotTracker.changes(id, snapshot, records, history).entries }.associate { it.key to it.value })
        }.onFailure { DiagnosticsLog.bankSyncFailed(it) }
    }

    /** The last bank syncs of the open budget, newest first, kept on this device. */
    fun syncHistory(): List<SyncRun> = ActiveBudgetStore(appContext).budgetId?.let { SyncHistoryStore(appContext).read(it) }.orEmpty()

    private fun investedRelation(db: ActualBudgetDatabase, accountId: String): InvestedRelation? =
        BankBalance.relationPreference(accountId).let { id -> InvestedRelation.of(db.fetchPreferences(listOf(id))[id]) }

    /**
     * Saves how the bank's invested figure relates to its balance, as the user read it in the bank's
     * own app, and recomputes the bank balance Groschen compares with. No transaction changes.
     */
    fun setInvestedRelation(accountId: String, relation: InvestedRelation?): Boolean {
        val db = actualDatabase ?: return false
        val entities = actualEntities ?: return false
        entities.setPreference(BankBalance.relationPreference(accountId), relation?.code)
        val budgetId = ActiveBudgetStore(appContext).budgetId ?: return true
        val snapshot = bankSnapshots()[accountId] ?: return true
        val old = snapshot.balance ?: return true
        val balance = BankBalance.resolve(old.availableCents, old.investedCents, Institutions.byId(snapshot.institutionId), relation)
        BankSnapshotStore(appContext).record(budgetId, mapOf(accountId to snapshot.copy(balance = balance)))
        val status = db.fetchBankSyncAccounts().firstOrNull { it.id == accountId }?.status ?: "ok"
        entities.recordBankSyncStatus(accountId, status, balanceCurrent = balance.totalCents)
        return true
    }

    /** Saves a cofrinho's name, look, goal or, for a local one, its account and opening balance. */
    fun savePotSettings(settings: PotSettings): Boolean {
        val entities = actualEntities ?: return false
        entities.setPreference(PotSettings.PREFERENCE_PREFIX + settings.key, settings.toJson())
        return true
    }

    /** Forgets a local cofrinho and the answers that pointed to it. Its statement rows stay as they are. */
    fun deleteLocalPot(key: String): Boolean {
        val db = actualDatabase ?: return false
        val entities = actualEntities ?: return false
        require(key.startsWith(PotSettings.LOCAL_PREFIX))
        db.fetchPreferencesWithPrefix(PotAssignments.PREFERENCE_PREFIX).filterValues { it == key }.keys.forEach { entities.setPreference(it, null) }
        entities.setPreference(PotSettings.PREFERENCE_PREFIX + key, null)
        return true
    }

    /** Account id → its own cofrinho words. */
    fun potRules(): Map<String, PotRules> = actualDatabase?.fetchPreferencesWithPrefix(PotRules.PREFERENCE_PREFIX).orEmpty()
        .mapNotNull { (id, value) -> PotRules.parse(value)?.let { id.removePrefix(PotRules.PREFERENCE_PREFIX) to it } }.toMap()

    /** Saves one account's own cofrinho words; null goes back to the budget-wide ones. */
    fun savePotRules(accountId: String, rules: PotRules?): Boolean {
        val entities = actualEntities ?: return false
        entities.setPreference(PotRules.PREFERENCE_PREFIX + accountId, rules?.toJson())
        return true
    }

    /**
     * The user's answer for one statement row: a local cofrinho's key, [PotAssignments.NOT_A_POT], or null
     * to forget the answer. With [remember], rows with the same description follow it from now on.
     */
    fun assignPotRow(transactionId: String, answer: String?, text: String, remember: Boolean): Boolean {
        val db = actualDatabase ?: return false
        val entities = actualEntities ?: return false
        entities.setPreference(PotAssignments.PREFERENCE_PREFIX + transactionId, answer)
        if (!remember || answer == null || answer == PotAssignments.NOT_A_POT) return true
        val remembered = PotAssignments.rememberedText(text).ifEmpty { return true }
        val saved = db.fetchPreferencesWithPrefix(PotSettings.PREFERENCE_PREFIX)
            .mapNotNull { (id, value) -> PotSettings.parse(id.removePrefix(PotSettings.PREFERENCE_PREFIX), value) }
        // A cofrinho the bank lists has no settings until the user touches it.
        (if (saved.any { it.key == answer }) saved else saved + PotSettings(answer)).forEach { pot ->
            // One description belongs to one cofrinho.
            val words = if (pot.key == answer) (pot.remembered + remembered).distinct() else pot.remembered - remembered
            if (words != pot.remembered) savePotSettings(pot.copy(remembered = words))
        }
        return true
    }

    /** The user's answer for a refund: the purchase it undoes, an empty string for none, or null to ask again. */
    fun answerRefund(refundId: String, purchaseId: String?): Boolean {
        val entities = actualEntities ?: return false
        entities.setPreference(RefundMatcher.PREFERENCE_PREFIX + refundId, purchaseId)
        return true
    }

    /** Device-only diagnostics: one expired login or a network failure cannot suppress the other profile. */
    fun bankDiagnostics(): DiagnosticsReport? {
        val store = PluggyCredentialStore(appContext)
        val slots = store.configuredSlots
        if (slots.isEmpty()) return null
        val profiles = store.loadProfiles()
        val at = java.time.Instant.now()
        fun failed(slot: PluggyProfileSlot) =
            ConnectionReport(null, null, null, DataState.ERROR, null, null, null, null, null,
                emptyList(), emptyList(), emptyMap(), emptyList(), profileNumber = slot.ordinal + 1)
        val connections = slots.flatMap { slot ->
            val credentials = profiles[slot] ?: return@flatMap listOf(failed(slot))
            val diagnostics = BankDiagnostics(PluggyApiClient(credentials.clientId, credentials.clientSecret)) { at }
            credentials.itemIds.flatMap { item ->
                try {
                    diagnostics.run(listOf(item)).connections.map { it.copy(profileNumber = slot.ordinal + 1) }
                } catch (error: Exception) {
                    if (error is java.util.concurrent.CancellationException || error is InterruptedException ||
                        (error is java.io.InterruptedIOException && Thread.currentThread().isInterrupted)) throw error
                    // The visible report never includes a raw exception, client/item ID or response body.
                    listOf(failed(slot))
                }
            }
        }
        return DiagnosticsReport(at, connections)
    }

    /** Linked accounts whose last bank sync is older than the app-open cooldown (see [BankSyncOnOpen]). */
    fun bankSyncDueAccountIds(nowMillis: Long = System.currentTimeMillis()): Set<String> {
        val database = actualDatabase ?: return emptySet()
        return BankSyncOnOpen.dueAccountIds(database.fetchBankSyncAccounts(), nowMillis)
    }

    /** The open budget's file id on the server, or null for a local-only or demo budget. */
    private fun serverBudgetFileId(): String? = openedBudget?.second?.takeIf { it.isServerBacked }?.cloudFileId

    /** Whether Pluggy.ai credentials can be stored for the open budget alone. */
    fun canStorePerBudgetCredentials(): Boolean = serverBudgetFileId() != null

    private data class BankSyncClient(val server: ActualServerClient, val serverUrl: String, val token: String)

    private fun bankSyncClient(): BankSyncClient {
        check(isServerBacked) { appContext.getString(R.string.bank_sync_needs_server) }
        val credentials = CredentialStore(appContext)
        val token = credentials.token() ?: error("Connect to your Actual server before configuring bank sync.")
        val serverUrl = credentials.serverUrl.takeIf(String::isNotBlank)
            ?: error("Connect to your Actual server before configuring bank sync.")
        val server = ActualServerClient(
            UrlConnectionTransport(TrustedCertificateStore(appContext), ClientCertificateStore(appContext)),
        ).apply { customHeaders = credentials.customHeaders }
        return BankSyncClient(server, serverUrl, token)
    }

    /** A saved session for another budget must never route a local bank request to Actual. */
    private fun serverBankSyncClientOrNull(): BankSyncClient? {
        if (!isServerBacked) return null
        val credentials = CredentialStore(appContext)
        if (credentials.serverUrl.isBlank() || credentials.token() == null) return null
        return bankSyncClient()
    }

    /** Whether Pluggy credentials are saved on this device (never on a server). */
    val pluggyStoredOnDevice: Boolean get() = PluggyCredentialStore(appContext).configured

    /** Whether Pluggy goes straight from this device instead of through the Actual server. */
    fun pluggyOnDevice(): Boolean = PluggyRouting.useDevice(
        deviceConfigured = pluggyStoredOnDevice,
        serverBackedBudget = isServerBacked,
        serverConnected = serverBankSyncClientOrNull() != null,
    )

    /** Never hands a secret to the UI or to the Actual server. */
    fun devicePluggyProfileSlots(): Set<PluggyProfileSlot> = PluggyCredentialStore(appContext).configuredSlots

    private fun devicePluggySource(
        liveBalances: Boolean = false,
        only: PluggyProfileSlot? = null,
    ): DevicePluggyProfilesSource? {
        val store = PluggyCredentialStore(appContext)
        val slots = store.configuredSlots.filterTo(mutableSetOf()) { only == null || only == it }
        if (slots.isEmpty()) return null
        // A present but unreadable local record must not silently switch a download to the Actual server.
        val profiles = store.loadProfiles().filterKeys { it in slots }
        val relations = actualDatabase?.let { db ->
            db.fetchBankSyncAccounts().filter { link -> link.source == "pluggyai" }
                .mapNotNull { link -> investedRelation(db, link.id)?.let { relation ->
                    (pluggyOrigin(link) to PluggyProfileIds.providerId(link.externalId)) to relation
                } }.toMap()
        }.orEmpty()
        return DevicePluggyProfilesSource(
            profiles,
            profileLabel = { slot -> appContext.getString(R.string.pluggy_profile_number, slot.ordinal + 1) },
            failureMessage = ::pluggyDiscoveryFailure,
            unreadableSlots = slots - profiles.keys,
            legacyLoanOrigin = store.legacyPrimary(),
        ) { _, credentials ->
            val appTag = PluggyProfileIds.applicationTag(credentials.clientId)
            DevicePluggySource(
                PluggyApiClient(credentials.clientId, credentials.clientSecret), credentials.itemIds,
                renewMessage = { bank -> appContext.getString(R.string.pluggy_renew_connection, bank) },
                unknownBank = appContext.getString(R.string.pluggy_unknown_bank),
                itemNotFound = { appContext.getString(R.string.pluggy_connection_missing_private) },
                outdatedMessage = { bank -> appContext.getString(R.string.pluggy_outdated, bank) },
                refused = { status -> appContext.getString(R.string.pluggy_refused, status) },
                noInvestments = { bank -> appContext.getString(R.string.pluggy_no_investments, bank) },
                investmentsFailed = { bank, status -> appContext.getString(R.string.pluggy_investments_failed, bank, status) },
                partialMessage = { bank -> appContext.getString(R.string.pluggy_partial_update, bank) },
                investedRelation = { raw -> relations[appTag to raw] },
                liveBalances = liveBalances,
            )
        }
    }

    /** Forget only this slot. Removing the first must not disable the other one's existing schedule. */
    fun removeDevicePluggyCredentials(slot: PluggyProfileSlot = PluggyProfileSlot.PRIMARY) = BankSyncLock.withLock {
        val store = PluggyCredentialStore(appContext)
        preserveOpenBudgetPluggyOrigins()
        store.clear(slot)
        if (!store.configured) PluggyDailySync.cancel(appContext)
    }

    /** Explicitly local, regardless of which budget or route is active when the form is saved. */
    fun setDevicePluggyProfile(slot: PluggyProfileSlot, clientId: String, clientSecret: String, itemIds: String) = BankSyncLock.withLock {
        val ids = PluggyItemIds.parse(itemIds)
        require(clientId.isNotBlank() && clientSecret.isNotBlank() && ids.isNotEmpty()) {
            appContext.getString(R.string.pluggy_device_not_saved)
        }
        preserveOpenBudgetPluggyOrigins()
        PluggyCredentialStore(appContext).save(clientId, clientSecret, ids, slot)
        PluggyDailySync.schedule(appContext)
    }

    /** `simpleFin` or `goCardless` — whether the server has that provider's credentials configured. */
    fun bankSyncProviderConfigured(provider: String): Boolean {
        if (provider == "pluggyai" && pluggyOnDevice()) return pluggyStoredOnDevice
        val (server, serverUrl, token) = bankSyncClient()
        return when (provider) {
            "simpleFin" -> server.simpleFinStatus(serverUrl, token)
            "goCardless" -> server.goCardlessStatus(serverUrl, token)
            "enableBanking" -> server.enableBankingStatus(serverUrl, token)
            "pluggyai" -> server.pluggyAiStatus(serverUrl, token, serverBudgetFileId())
            "akahu" -> server.akahuStatus(serverUrl, token)
            else -> false
        }
    }

    fun setSimpleFinToken(setupToken: String) {
        val (server, serverUrl, token) = bankSyncClient()
        server.setSecret(serverUrl, token, "simplefin_token", setupToken)
    }

    fun setGoCardlessCredentials(secretId: String, secretKey: String) {
        val (server, serverUrl, token) = bankSyncClient()
        server.setSecret(serverUrl, token, "gocardless_secretId", secretId)
        server.setSecret(serverUrl, token, "gocardless_secretKey", secretKey)
    }

    /**
     * Without a server (or once credentials are on this device) they are kept here, encrypted.
     * Otherwise Actual's `pluggyai_clientId`, `pluggyai_clientSecret` and `pluggyai_itemIds` server secrets.
     */
    fun setPluggyAiCredentials(clientId: String, clientSecret: String, itemIds: String, perBudget: Boolean = false) {
        if (pluggyOnDevice()) {
            setDevicePluggyProfile(PluggyProfileSlot.PRIMARY, clientId, clientSecret, itemIds)
            return
        }
        val (server, serverUrl, token) = bankSyncClient()
        // Like Actual's Pluggy.ai dialog: per-budget secrets are scoped by the budget's file id.
        val fileId = if (perBudget) serverBudgetFileId() ?: error("Sync this budget to your server before storing credentials for it.") else null
        server.setSecret(serverUrl, token, "pluggyai_clientId", clientId, fileId)
        server.setSecret(serverUrl, token, "pluggyai_clientSecret", clientSecret, fileId)
        server.setSecret(serverUrl, token, "pluggyai_itemIds", itemIds, fileId)
    }

    /** Actual's `akahu_userToken` and `akahu_appToken` server secrets; nothing is stored on the device. */
    fun setAkahuCredentials(userToken: String, appToken: String) {
        val (server, serverUrl, token) = bankSyncClient()
        server.setSecret(serverUrl, token, "akahu_userToken", userToken)
        server.setSecret(serverUrl, token, "akahu_appToken", appToken)
    }

    private fun pluggyDiscoveryFailure(error: Throwable): String = when (error) {
        is PluggyCredentialsRejected -> appContext.getString(R.string.pluggy_credentials_rejected)
        is PluggyHttpException -> appContext.getString(R.string.pluggy_refused, error.status)
        is java.io.IOException -> appContext.getString(R.string.pluggy_unreachable)
        else -> appContext.getString(R.string.pluggy_device_invalid_response)
    }

    /** Discover locally, using only the selected profile; never substitutes another profile/server. */
    fun discoverDevicePluggyAccounts(slot: PluggyProfileSlot): ProviderAccountsResult = discoverLocalPluggy(slot)

    private fun discoverLocalPluggy(only: PluggyProfileSlot? = null): ProviderAccountsResult {
        val source = devicePluggySource(only = only)
            ?: return ProviderAccountsResult.Error(appContext.getString(R.string.pluggy_device_not_saved))
        return source.accounts()
    }

    fun discoverPluggyAiAccounts(): ProviderAccountsResult {
        if (pluggyOnDevice()) return discoverLocalPluggy()
        val (server, serverUrl, token) = bankSyncClient()
        return when (val result = server.pluggyAiAccounts(serverUrl, token, serverBudgetFileId())) {
            is ProviderAccountsResult.Error -> result
            is ProviderAccountsResult.Available -> result.copy(accounts = result.accounts.map { it.copy(pluggyOrigin = PluggyOrigins.SERVER) })
        }
    }

    fun discoverAkahuAccounts(): ProviderAccountsResult {
        val (server, serverUrl, token) = bankSyncClient()
        return server.akahuAccounts(serverUrl, token)
    }

    /** Sends the Enable Banking Application ID and private key to the server; nothing is stored on the device. */
    fun setEnableBankingCredentials(applicationId: String, secretKey: String) {
        val (server, serverUrl, token) = bankSyncClient()
        server.enableBankingConfigure(serverUrl, token, applicationId, secretKey)
    }

    fun discoverEnableBankingBanks(country: String): List<EnableBankingBank> {
        val (server, serverUrl, token) = bankSyncClient()
        return server.enableBankingBanks(serverUrl, token, country)
    }

    /** Starts an Enable Banking authorization; open the returned URL in a browser, then [awaitEnableBankingAuthorization]. */
    fun startEnableBankingAuthorization(bank: EnableBankingBank): EnableBankingAuthStart {
        val (server, serverUrl, token) = bankSyncClient()
        // The server's own callback page receives the bank's redirect; it must be an allowed redirect
        // URL of the Enable Banking application (`<server>/enablebanking/auth_callback`).
        return server.enableBankingStartAuth(
            serverUrl, token, bank, redirectUrl = server.normalizeServerUrl(serverUrl) + "/enablebanking/auth_callback",
        )
    }

    /** Blocks until the user finishes authorizing in the browser (up to 5 minutes); call off the main thread. */
    fun awaitEnableBankingAuthorization(state: String): EnableBankingAuthResult {
        val (server, serverUrl, token) = bankSyncClient()
        return server.enableBankingPollAuth(serverUrl, token, state)
    }

    fun discoverSimpleFinAccounts(): SimpleFinAccountsResult {
        val (server, serverUrl, token) = bankSyncClient()
        return server.simpleFinAccounts(serverUrl, token)
    }

    fun discoverGoCardlessInstitutions(country: String): List<GoCardlessInstitution> {
        val (server, serverUrl, token) = bankSyncClient()
        return server.goCardlessInstitutions(serverUrl, token, country)
    }

    /** Starts a GoCardless bank authorization; open the returned link in a browser. */
    fun startGoCardlessAuthorization(institutionId: String): GoCardlessWebToken {
        val (server, serverUrl, token) = bankSyncClient()
        return server.goCardlessCreateWebToken(serverUrl, token, institutionId, serverUrl)
    }

    fun goCardlessAccountsForRequisition(requisitionId: String): GoCardlessAccountsResult {
        val (server, serverUrl, token) = bankSyncClient()
        return server.goCardlessAccounts(serverUrl, token, requisitionId)
    }

    /** The account's Bank Sync toggles, as Actual's Bank Sync page shows them. */
    fun bankSyncSettings(accountId: String): BankSyncAccountSettings? =
        actualDatabase?.let { BankSyncAccountSettings.read(it, accountId) }

    /** Saves the account's payment and deposit field mappings as Actual's `custom-sync-mappings-<id>` JSON. */
    fun setBankSyncMappings(accountId: String, payment: Map<String, String>, deposit: Map<String, String>): Boolean {
        val entities = actualEntities ?: return false
        entities.setPreference(BankSyncMappings.preferenceId(accountId), BankSyncMappings.toJson(payment, deposit))
        return true
    }

    /** Writes one of Actual's per-account Bank Sync toggles through the synced `preferences` table. */
    fun setBankSyncFlag(accountId: String, flag: BankSyncFlag, value: Boolean): Boolean {
        val entities = actualEntities ?: return false
        entities.setPreference(flag.preferenceId(accountId), value.toString())
        return true
    }

    /** Links the discovered identity and its non-secret origin as a single synced budget transaction. */
    fun linkBankAccount(
        accountId: String, externalAccountId: String, source: String, requisitionId: String? = null,
        bankName: String? = null, pluggyOrigin: String? = null,
    ): Boolean = BankSyncLock.withLock {
        val db = actualDatabase ?: return@withLock false
        val entities = actualEntities ?: return@withLock false
        val origin = checkedPluggyLink(source, externalAccountId, pluggyOrigin, accountId)
        db.batchLocalWrite {
            entities.linkBankAccount(accountId, externalAccountId, source, requisitionId, bankName, createBank = createsBankRow(source, requisitionId))
            if (origin != null) entities.setPreference(PluggyOrigins.key(accountId), PluggyOrigins.encoded(origin, externalAccountId))
        }
        true
    }

    private fun checkedPluggyLink(source: String, externalId: String, captured: String?, current: String?): String? {
        if (source != "pluggyai") return null
        require(PluggyProfileIds.providerId(externalId) != null) { PluggyOrigins.RELINK_MESSAGE }
        val tag = PluggyProfileIds.embeddedTag(externalId)
        val origin = captured ?: tag ?: PluggyOrigins.UNKNOWN
        require((PluggyOrigins.app(origin) || origin == PluggyOrigins.SERVER || origin == PluggyOrigins.UNKNOWN) &&
            (tag == null || tag == origin)) { PluggyOrigins.RELINK_MESSAGE }
        val links = actualDatabase?.fetchBankSyncAccounts().orEmpty().filter { it.source == source }
        // Never append an unrelated provider's rows to an already linked local ledger. Intentional
        // reassignment requires unlink first; same-origin and unverified same-raw explicit relinks are OK.
        links.firstOrNull { it.id == current }?.let { existing ->
            val old = pluggyOrigin(existing)
            require(PluggyProfileIds.providerId(existing.externalId) == PluggyProfileIds.providerId(externalId) &&
                (old == origin || old == PluggyOrigins.UNKNOWN)) { PluggyOrigins.RELINK_MESSAGE }
        }
        require(links.none { it.id != current && PluggyOrigins.conflicts(externalId, origin, it.externalId, pluggyOrigin(it)) }) {
            appContext.getString(R.string.pluggy_device_already_linked)
        }
        return origin
    }

    /** Actual's link handlers all call `findOrCreateBank`; SimpleFIN does so even without an org id. */
    private fun createsBankRow(source: String, bankId: String?) = source == "simpleFin" || bankId != null

    fun unlinkBankAccount(accountId: String): Boolean {
        val entities = actualEntities ?: return false
        val db = actualDatabase ?: return false
        val requisitionId = BankSyncLock.withLock {
            db.batchLocalWrite {
                val key = PluggyOrigins.key(accountId)
                if (db.fetchPreferences(listOf(key))[key] != null) entities.setPreference(key, null)
                entities.unlinkBankAccount(accountId)
            }
        }
        // Best effort, as in Actual: the unlink stands even if the server can't be reached.
        if (requisitionId != null) runCatching {
            val (server, serverUrl, token) = bankSyncClient()
            server.goCardlessRemoveAccount(serverUrl, token, requisitionId)
        }
        return true
    }

    /** Creates a new local Actual account and immediately links it to a discovered provider account. */
    fun createLinkedAccount(
        name: String, offBudget: Boolean, externalAccountId: String, source: String, requisitionId: String? = null,
        bankName: String? = null, pluggyOrigin: String? = null,
    ): Boolean = BankSyncLock.withLock {
        val db = actualDatabase ?: return@withLock false
        val entities = actualEntities ?: return@withLock false
        val origin = checkedPluggyLink(source, externalAccountId, pluggyOrigin, null)
        db.batchLocalWrite {
            // Separate Pluggy applications may both return the same display name. Keep the
            // original institution/bankName and identity; disambiguate only the local account label.
            // Numeric suffixes are not slot numbers (a user may move an application between slots).
            val label = if (source == "pluggyai") distinctLinkedAccountName(db, name) else name
            val accountId = entities.createAccount(label, offBudget, 0L, ActualAccountType.CHECKING.name.lowercase())
            entities.linkBankAccount(accountId, externalAccountId, source, requisitionId, bankName, createBank = createsBankRow(source, requisitionId))
            if (origin != null) entities.setPreference(PluggyOrigins.key(accountId), PluggyOrigins.encoded(origin, externalAccountId))
        }
        true
    }

    private fun distinctLinkedAccountName(db: ActualBudgetDatabase, name: String): String {
        val base = name.trim()
        if (base.isEmpty()) return name // Let the writer enforce its usual non-empty-name rule.
        val existing = db.fetchAccounts().map { it.name }
        fun used(label: String) = existing.any { it.equals(label, ignoreCase = true) }
        return if (!used(base)) base else generateSequence(2) { it + 1 }
            .map { "$base ($it)" }.first { !used(it) }
    }

    fun creditCards(includeClosed: Boolean = false): List<CreditCardStatus> {
        val db = actualDatabase ?: return emptyList()
        val configs = db.fetchCreditCardConfigs()
        val today = DayDate.today()
        val cards = db.fetchAccounts().mapNotNull { account ->
            val config = configs[account.id] ?: return@mapNotNull null
            if (account.closed && !includeClosed) return@mapNotNull null
            account to config
        }
        // Closed cards are inactive, so only open ones get statement dues (as in Actuali).
        val dues = db.fetchCreditCardStatementDues(cards.filterNot { it.first.closed }.flatMap { (account, config) ->
            CreditCardCycle(config.statementDay, config.paymentDue).statementDueCycles(today).map {
                ActualBudgetDatabase.StatementDueRequest(account.id, it.end, it.dueDate, account.balanceCents)
            }
        })
        return cards.map { (account, config) ->
            val cycle = CreditCardCycle(config.statementDay, config.paymentDue)
            val range = cycle.cycleRange(today)
            CreditCardStatus(
                account.id, account.name, account.balanceCents, config,
                db.fetchAccountSpend(account.id, range.first.yyyymmdd, range.second.yyyymmdd),
                config.limitCents?.plus(account.balanceCents), account.closed,
                dues[account.id],
                previousCycleSpendCents = cycle.cycleRange(range.first.addingDays(-1)).let { previous ->
                    db.fetchAccountSpend(account.id, previous.first.yyyymmdd, previous.second.yyyymmdd)
                },
            )
        }.sortedForPaymentPriority(today)
    }

    /** Tracked loans, open accounts first by name; closed ones only when [includeClosed]. */
    fun loans(includeClosed: Boolean = false): List<LoanStatus> {
        val db = actualDatabase ?: return emptyList()
        val configs = db.fetchLoanConfigs()
        return db.fetchAccounts().mapNotNull { account ->
            val config = configs[account.id] ?: return@mapNotNull null
            if (account.closed && !includeClosed) return@mapNotNull null
            LoanStatus(account.id, account.name, account.balanceCents, config, account.closed,
                totalPaidCents = db.fetchTotalPaidInto(account.id))
        }.sortedWith(compareBy({ it.accountName.lowercase(java.util.Locale.ROOT) }, { it.accountId }))
    }

    /**
     * Records a loan payment: interest and escrow charge rows on the loan plus a transfer from
     * [fromAccountId] carrying the loan's paired category, written atomically. [interestCents] and
     * [escrowCents] are passed in so the caller can correct them to what the lender charged.
     */
    fun recordLoanPayment(
        loanAccountId: String, fromAccountId: String, paymentCents: Long, interestCents: Long,
        escrowCents: Long, date: Int, notes: String? = null, cleared: Boolean = true,
    ): Boolean {
        val db = actualDatabase ?: return false
        val writer = actualWriter ?: return false
        val config = db.fetchLoanConfigs()[loanAccountId] ?: error("That account is not tracked as a loan")
        val accounts = db.fetchAccounts().associateBy { it.id }
        val loan = accounts[loanAccountId] ?: error("That account no longer exists")
        val from = accounts[fromAccountId] ?: error("The funding account no longer exists")
        require(loan.offBudget && !loan.closed) { "Loans are tracked on open, off-budget accounts" }
        require(!from.offBudget && !from.closed && from.id != loan.id) { "A loan payment has to come from an open, on-budget account" }
        require(paymentCents > 0) { "Enter a payment amount" }
        require(interestCents >= 0 && escrowCents >= 0) { "Interest and escrow can't be negative" }
        require(escrowCents == 0L || config.escrowOrFeesCents != null) { "This loan has no escrow or fees" }
        // A category deleted after pairing leaves the payment uncategorized rather than dangling.
        val categoryId = config.categoryId?.takeIf { id -> db.fetchCategoryGroups().any { group -> group.categories.any { it.id == id } } }
        val transferPayee = db.transferPayeeId(loanAccountId) ?: error("The loan account has no transfer payee")
        fun row(account: String, amount: Long, payee: String?, category: String?) = ActualTransaction(
            java.util.UUID.randomUUID().toString(), account, date, amount, payee, null, category, null,
            notes?.takeIf(String::isNotBlank), cleared, false, null, false, null, false, null, null, null, null,
        )
        val charges = buildList {
            if (interestCents > 0) add(row(loanAccountId, -interestCents, writer.resolveOrCreatePayee(LOAN_INTEREST_PAYEE).id, null))
            if (escrowCents > 0) add(row(loanAccountId, -escrowCents, writer.resolveOrCreatePayee(LOAN_ESCROW_PAYEE).id, null))
        }
        writer.createLoanPayment(charges, row(fromAccountId, -paymentCents, transferPayee, categoryId))
        return true
    }

    /**
     * What the loan's paired category's automations would budget in [month], read from the same
     * dry run as the automations editor's estimate. A read, not a writer: automations are created
     * in one place, the editor, so the loan screen shows the number rather than writing templates.
     */
    fun loanTargetMonthly(categoryId: String, month: String): Long? {
        val schedules = budgetScheduleFunding(month)
        for (group in budgetGroups(month)) {
            val category = group.categories.firstOrNull { it.id == categoryId } ?: continue
            return BudgetTemplatePlanner.monthlyTarget(group, category, month, schedules, budgetHidesFraction())
        }
        return null
    }

    /** Skips this loan's target for [month] (`YYYY-MM`), or clears the skip with null. */
    fun snoozeLoanTarget(accountId: String, month: String?): Boolean {
        val db = actualDatabase ?: return false
        val config = db.fetchLoanConfigs()[accountId] ?: return false
        return setLoan(accountId, config.copy(targetSnoozedMonth = month))
    }

    /** Paired category id → the month its loan's target is skipped for, for open loans. */
    fun loanSnoozedMonths(): Map<String, String> = snoozedMonthsOf(loans())

    /** [loanSnoozedMonths] for loans already in hand, so a caller that loaded them needn't read twice. */
    fun snoozedMonthsOf(loans: List<LoanStatus>): Map<String, String> = loans.mapNotNull { loan ->
        val category = loan.config.categoryId ?: return@mapNotNull null
        loan.config.targetSnoozedMonth?.let { category to it }
    }.toMap()

    /** Saves a loan's terms, or stops tracking it when [config] is null. */
    fun setLoan(accountId: String, config: LoanConfig?): Boolean {
        val db = actualDatabase ?: return false
        require(db.fetchAccounts().any { it.id == accountId }) { "That account no longer exists" }
        actualEntities!!.setPreference(
            ActualBudgetDatabase.LOAN_PREFERENCE_PREFIX + accountId,
            config?.let(ActualBudgetDatabase::encodeLoanConfig),
        )
        return true
    }

    fun setCreditCard(accountId: String, statementDay: Int?,
        paymentDue: CreditCardCycle.PaymentDue = CreditCardCycle.PaymentDue.DaysAfter(CreditCardCycle.DEFAULT_DUE_OFFSET_DAYS),
        limitCents: Long? = null): Boolean {
        val db = actualDatabase ?: return false
        require(db.fetchAccounts().any { it.id == accountId }) { "That account no longer exists" }
        val value = statementDay?.let {
            require(it in 1..31) { "Statement day must be between 1 and 31" }
            val cycle = CreditCardCycle(it, paymentDue)
            val fallbackOffset = when (paymentDue) {
                is CreditCardCycle.PaymentDue.DaysAfter -> paymentDue.days
                is CreditCardCycle.PaymentDue.DayOfMonth -> {
                    val statement = cycle.previousStatementDate()
                    maxOf(1, statement.daysUntil(cycle.dueDate(statement)))
                }
            }
            JSONObject().put("statementDay", it).put("dueOffsetDays", fallbackOffset).apply {
                if (paymentDue is CreditCardCycle.PaymentDue.DayOfMonth) put("dueDay", paymentDue.day)
                if (limitCents != null && limitCents > 0) put("limit", limitCents)
            }.toString()
        }
        actualEntities!!.setPreference(ActualBudgetDatabase.CREDIT_CARD_PREFERENCE_PREFIX + accountId, value)
        return true
    }

    fun transactions(query: String? = null, limit: Int = Int.MAX_VALUE, offset: Int = 0,
        unclearedOnly: Boolean = false, hideReconciled: Boolean = false,
        statusFilter: TransactionStatusFilter = TransactionStatusFilter.ALL): List<Transaction> {
        actualDatabase?.let { db ->
            val accounts = db.fetchAccounts()
            val accountNames = accounts.associate { it.id to it.name }
            val offBudgetAccountIds = accounts.filter { it.offBudget }.mapTo(mutableSetOf()) { it.id }
            // The database API defaults to a 500-row page. This repository currently backs
            // an in-memory Compose list, so explicitly load the complete history; otherwise
            // older synced transactions exist locally but silently disappear from Accounts.
            return db.fetchTransactions(limit = limit, offset = offset, query = query,
                unclearedOnly = unclearedOnly, hideReconciled = hideReconciled, statusFilter = statusFilter)
                .let { rows -> toTransactions(db, rows, accountNames, offBudgetAccountIds) }
        }
        return emptyList()
    }

    /**
     * Writes every live transaction of [accountId], newest first with split lines after their
     * parent, as CSV to [output] (Actual's account export layout). Read-only; returns the number
     * of transactions written. Blocking: call off the main thread.
     */
    fun exportAccountTransactionsCsv(accountId: String, output: Appendable): Int {
        val db = openBudgetForExport()
        return writeTransactionsCsv(db, db.fetchTransactions(accountId = accountId, limit = Int.MAX_VALUE), output)
    }

    /**
     * Writes exactly the transactions with [transactionIds], in that order, as CSV: the rows a
     * filtered register is showing. Ids that no longer exist are skipped. Read-only and blocking.
     */
    fun exportTransactionsCsv(transactionIds: List<String>, output: Appendable): Int {
        val db = openBudgetForExport()
        return writeTransactionsCsv(db, db.fetchTransactionsByIds(transactionIds), output)
    }

    /**
     * Writes every transaction matching the Global Search [query] and [statusFilter] as CSV, not
     * just the pages loaded on screen: it runs the same query unpaged. Read-only and blocking.
     */
    fun exportSearchTransactionsCsv(query: String, statusFilter: TransactionStatusFilter, output: Appendable): Int {
        require(query.isNotBlank()) { "A search export needs a search term" }
        val db = openBudgetForExport()
        val rows = db.fetchTransactions(limit = Int.MAX_VALUE, query = query, statusFilter = statusFilter)
        return writeTransactionsCsv(db, rows, output)
    }

    private fun openBudgetForExport(): ActualBudgetDatabase =
        actualDatabase ?: throw IllegalStateException("No Actual budget is open")

    private fun writeTransactionsCsv(db: ActualBudgetDatabase, rows: List<ActualTransaction>, output: Appendable): Int {
        val accountNames = db.fetchAccounts().associate { it.id to it.name }
        val categoryGroupNames = db.fetchCategoryGroups()
            .flatMap { group -> group.categories.map { it.id to group.name } }
            .toMap()
        return TransactionCsv.write(rows.map { it.toCsvTransaction(accountNames, categoryGroupNames) }, output)
    }

    /** List rows, each flagged when its other transfer leg is reconciled (#746). */
    private fun toTransactions(
        db: ActualBudgetDatabase,
        rows: List<ActualTransaction>,
        accountNames: Map<String, String>,
        offBudgetAccountIds: Set<String>,
    ): List<Transaction> {
        val reconciledPartners = db.fetchReconciledIds(rows.mapNotNull { it.transferId })
        val statementAccounts = cofrinhoStatementAccountIds(db)
        val keywords = if (statementAccounts.isEmpty()) emptyList() else cofrinhoKeywords(db)
        val potRules = if (statementAccounts.isEmpty()) emptyMap() else db.fetchPreferencesWithPrefix(PotRules.PREFERENCE_PREFIX)
            .mapNotNull { (id, value) -> PotRules.parse(value)?.let { id.removePrefix(PotRules.PREFERENCE_PREFIX) to it } }.toMap()
        val potAnswers = if (statementAccounts.isEmpty()) emptyMap() else db.fetchPreferencesWithPrefix(PotAssignments.PREFERENCE_PREFIX)
        val kinds = bankKinds(db)
        return rows.map { row ->
            val kind = kinds.of(row)
            toTransaction(row, accountNames, offBudgetAccountIds, reconciledPartners).copy(bankKind = kind).let { transaction ->
                if (row.accountId in statementAccounts && row.transferId == null && !row.isParent &&
                    // Money a cofrinho earned is not money moved.
                    (kind != com.azimulkabir.actua.data.bank.institution.OperationKind.YIELD || PotAssignments.PREFERENCE_PREFIX + row.id in potAnswers) &&
                    (potAnswers[PotAssignments.PREFERENCE_PREFIX + row.id]?.let { it != PotAssignments.NOT_A_POT }
                        ?: (potRules[row.accountId] ?: PotRules(keywords)).matches(listOf(row.payeeName, row.importedPayee, row.notes)))
                ) transaction.copy(isCofrinhoStatement = true) else transaction
            }
        }
    }

    /** Pluggy checking accounts (not cofrinhos listed as `investment:`), where statement words are looked for. */
    private fun cofrinhoStatementAccountIds(db: ActualBudgetDatabase): Set<String> = db.fetchBankSyncAccounts()
        .filter { it.source == "pluggyai" && !it.closed && !it.externalId.startsWith(PluggyInvestmentFeed.INVESTMENT_PREFIX) }
        .mapTo(HashSet()) { it.id }

    private fun bankKinds(
        db: ActualBudgetDatabase, snapshots: Map<String, BankAccountSnapshot> = bankSnapshots(),
    ): com.azimulkabir.actua.data.bank.BankKinds {
        return com.azimulkabir.actua.data.bank.BankKinds.of(
            db, institutionOf = { institutionOf(it, snapshots[it.id]) },
            isCard = { link, type -> accountKind(link, snapshots[link.id], type) == SnapshotKind.CARD },
        )
    }

    private fun cofrinhoKeywords(db: ActualBudgetDatabase): List<String> =
        CofrinhoStatement.keywords(db.fetchPreferences(listOf(CofrinhoStatement.PREFERENCE_ID))[CofrinhoStatement.PREFERENCE_ID])

    /** Groschen only: the words that mark a statement row as a cofrinho movement. */
    fun cofrinhoKeywords(): List<String> = actualDatabase?.let(::cofrinhoKeywords) ?: CofrinhoStatement.DEFAULT_KEYWORDS

    /** Saves the statement words (a synced preference Actual ignores); an empty list turns recognition off. */
    fun saveCofrinhoKeywords(keywords: List<String>): Boolean {
        val entities = actualEntities ?: return false
        entities.setPreference(CofrinhoStatement.PREFERENCE_ID, CofrinhoStatement.serialize(keywords))
        return true
    }

    /** Groschen only: the bank's last "rendendo" figure per account of the open budget, kept on this device. */
    fun investedBalances(): Map<String, InvestedBalance> =
        ActiveBudgetStore(appContext).budgetId?.let { InvestedBalanceStore(appContext).read(it) } ?: emptyMap()

    /** Every recognized cofrinho movement in Pluggy checking accounts, all dates, newest first. */
    fun cofrinhoStatementRows(): List<Transaction> {
        val db = actualDatabase ?: return emptyList()
        val ids = cofrinhoStatementAccountIds(db)
        if (ids.isEmpty()) return emptyList()
        val accounts = db.fetchAccounts()
        val names = accounts.associate { it.id to it.name }
        val offBudget = accounts.filter { it.offBudget }.mapTo(HashSet()) { it.id }
        return ids.flatMap { id -> toTransactions(db, db.fetchTransactions(accountId = id, limit = Int.MAX_VALUE), names, offBudget) }
            .filter { it.isCofrinhoStatement }
            .sortedByDescending { it.date }
    }

    private fun toTransaction(
        it: ActualTransaction,
        accountNames: Map<String, String>,
        offBudgetAccountIds: Set<String> = emptySet(),
        reconciledPartnerIds: Set<String> = emptySet(),
    ): Transaction {
        val isTransfer = it.transferId != null
        val accountOffBudget = it.accountId in offBudgetAccountIds
        return Transaction(
            id = it.id,
            date = it.date.toString(),
            payee = it.payeeName ?: if (it.isParent) "Split" else "",
            category = when {
                // Only the on-budget leg of an on/off-budget transfer has one (loot-core `clearCategory`).
                isTransfer -> it.categoryName.orEmpty()
                it.isParent -> "Split"
                it.categoryName != null -> it.categoryName
                // Actual never requires a category for off-budget accounts, so leave it blank
                // instead of the "Uncategorized" fallback used for on-budget transactions.
                accountOffBudget -> ""
                else -> "Uncategorized"
            },
            account = accountNames[it.accountId] ?: "Unknown",
            amount = centsToDisplayUnits(it.amountCents),
            cleared = it.cleared,
            reconciled = it.reconciled,
            amountCents = it.amountCents,
            type = when {
                isTransfer -> Type.TRANSFER
                it.amountCents >= 0 -> Type.INCOME
                else -> Type.EXPENSE
            },
            transferAccount = it.transferAccountId?.let(accountNames::get),
            notes = it.notes.orEmpty(),
            categoryIsIncome = it.categoryIsIncome,
            scheduleId = it.scheduleId,
            accountOffBudget = accountOffBudget,
            accountId = it.accountId,
            transferAccountId = it.transferAccountId,
            categoryId = if (it.isParent) null else it.categoryId,
            transferReconciled = it.transferId != null && it.transferId in reconciledPartnerIds,
            transferTransactionId = it.transferId,
            startingBalance = it.startingBalance,
            isYield = it.financialId?.startsWith(InvestmentSync.YIELD_ID_PREFIX) == true,
            splits = it.splitPortions.map { part ->
                SplitLine(
                    category = part.categoryName.orEmpty(),
                    amountCents = kotlin.math.abs(part.amountCents),
                    notes = part.notes.orEmpty(),
                    payee = part.payeeName.takeUnless { name -> name == it.payeeName }.orEmpty(),
                    isOpposite = (part.amountCents < 0) != (it.amountCents < 0),
                    childId = part.id,
                    categoryIsIncome = part.categoryIsIncome,
                    categoryId = part.categoryId,
                )
            },
        )
    }

    /** Closed statements for an open credit card account (up to 3), newest first. */
    fun fetchRecentStatements(accountId: String): List<CreditCardCycle.StatementRecord> {
        val db = actualDatabase ?: return emptyList()
        val config = db.fetchCreditCardConfigs()[accountId] ?: return emptyList()
        // A closed card is inactive, so it has no statement history (as in Actuali).
        val account = db.fetchAccounts().firstOrNull { it.id == accountId && !it.closed } ?: return emptyList()
        val cycle = CreditCardCycle(config.statementDay, config.paymentDue)
        return db.fetchRecentStatements(accountId, cycle.recentStatementCycles(), account.balanceCents)
    }

    /** Transactions within a credit card billing statement date range [startDate, endDate]. */
    fun fetchStatementTransactions(accountId: String, startDate: Int, endDate: Int): List<Transaction> {
        val db = actualDatabase ?: return emptyList()
        val accounts = db.fetchAccounts()
        val accountNames = accounts.associate { it.id to it.name }
        val offBudgetAccountIds = accounts.filter { it.offBudget }.mapTo(mutableSetOf()) { it.id }
        return db.fetchTransactions(accountId = accountId, limit = Int.MAX_VALUE, startDate = startDate, endDate = endDate)
            .let { rows -> toTransactions(db, rows, accountNames, offBudgetAccountIds) }
    }

    /** Rules-processed import rows and the existing transaction each would merge into (#1009). */
    private class ImportPlan(
        val prepared: List<com.azimulkabir.actua.data.importing.ImportRules.Prepared>,
        val matches: List<com.azimulkabir.actua.data.bank.BankSyncMatchCandidate?>,
    )

    /**
     * Actual's file import with "Merge with existing transactions" (`reconcileTransactions`,
     * `strictIdChecking`): rules run on each row with its payee resolved by name, then each row
     * looks for a live transaction in the account with the same amount within seven days, first
     * one with the same payee, then the closest date, each existing row claimed once.
     */
    private fun planImport(db: ActualBudgetDatabase, accountId: String, candidates: List<ImportCandidate>, cleared: Boolean): ImportPlan {
        val drafts = candidates.map { candidate ->
            ActualTransaction(
                id = java.util.UUID.randomUUID().toString().lowercase(),
                accountId = accountId,
                date = candidate.date,
                amountCents = candidate.amountCents,
                payeeId = null,
                payeeName = null,
                categoryId = candidate.categoryId,
                categoryName = null,
                notes = listOfNotNull(candidate.notes.takeIf(String::isNotBlank), candidate.reference?.let { "Reference: $it" })
                    .joinToString(" · ").takeIf(String::isNotBlank),
                cleared = cleared,
                reconciled = false,
                transferId = null,
                isParent = false,
                parentId = null,
                tombstone = false,
                sortOrder = null,
                importedPayee = candidate.importedPayeeName(),
                scheduleId = null,
                transferAccountId = null,
                financialId = candidate.financialId,
            )
        }
        val newId = { java.util.UUID.randomUUID().toString().lowercase() }
        // Deleted rows are kept so indexes line up; a rule-deleted row is only skipped when inserting.
        val prepared = com.azimulkabir.actua.data.importing.ImportRules.apply(
            drafts, db.fetchRules(), db.ruleContext(),
            existingPayeeId = { db.findPayeeByName(it)?.id },
            newId = newId,
            keepDeleted = true,
            idFactory = newId,
        )
        fun shift(day: Int, days: Long): Int {
            val date = java.time.LocalDate.of(day / 10000, day / 100 % 100, day % 100).plusDays(days)
            return date.year * 10000 + date.monthValue * 100 + date.dayOfMonth
        }
        val financialIds = prepared.mapNotNull { it.transaction.financialId }.toSet()
        val knownFinancialIds = if (financialIds.isNotEmpty()) db.financialIdRows(accountId, financialIds) else emptyMap()
        val exactMatches = mutableMapOf<Int, com.azimulkabir.actua.data.bank.BankSyncMatchCandidate>()
        prepared.forEachIndexed { index, item ->
            val fid = item.transaction.financialId
            if (fid != null && fid in knownFinancialIds) {
                val targetId = knownFinancialIds[fid]
                if (targetId != null) {
                    val existing = db.fetchTransactionRow(targetId)
                    if (existing != null) {
                        exactMatches[index] = com.azimulkabir.actua.data.bank.BankSyncMatchCandidate(
                            existing.id, existing.date, existing.payeeId, existing.reconciled
                        )
                    }
                }
            }
        }
        val claimedTargetIds = exactMatches.values.map { it.id }.toSet()
        val rows = prepared.mapIndexed { index, item ->
            // A new payee's provisional id never matches an existing row.
            val payee = item.createPayeeName?.let { db.findPayeeByName(it)?.id }
                ?: item.transaction.payeeId.takeIf { item.createPayeeName == null }
            com.azimulkabir.actua.data.bank.BankSyncMatchRow("$index", item.transaction.date, payee)
        }
        val candidatesByRow = prepared.withIndex().associate { (index, item) ->
            if (index in exactMatches) {
                "$index" to emptyList()
            } else {
                "$index" to db.fuzzyMatchCandidates(
                    accountId, item.transaction.amountCents,
                    dateFrom = shift(item.transaction.date, -7), dateTo = shift(item.transaction.date, 7),
                ).filterNot { it.id in claimedTargetIds }
                 .map { com.azimulkabir.actua.data.bank.BankSyncMatchCandidate(it.id, it.date, it.payeeId, it.reconciled) }
            }
        }
        val fuzzyMatches = com.azimulkabir.actua.data.bank.BankSyncMatcher.match(rows, candidatesByRow)
        val finalMatches = prepared.indices.map { index ->
            exactMatches[index] ?: fuzzyMatches["$index"]
        }
        return ImportPlan(prepared, finalMatches)
    }

    /**
     * The existing transaction each candidate would update instead of being added (null when it
     * would be added), for the review screen. Read-only; call off the main thread.
     */
    fun importMatches(accountId: String, candidates: List<ImportCandidate>): List<ImportMatch?> {
        val db = actualDatabase ?: return candidates.map { null }
        if (candidates.isEmpty()) return emptyList()
        val payees = db.fetchPayees().associate { it.id to it.name }
        return planImport(db, accountId, candidates, cleared = true).matches.map { match ->
            match?.let { ImportMatch(it.id, it.date, it.payeeId?.let(payees::get), it.reconciled) }
        }
    }

    /**
     * Commits reviewed candidates as one CRDT batch. A candidate that matches an existing
     * transaction updates it as Actual's `reconcileTransactions` does (fill-only payee, category and
     * notes, imported payee, OR'd cleared; a reconciled match is left alone), unless its index is in
     * [addAsNew], Actual's `forceAddTransaction`. Returns how many candidates were handled.
     */
    fun importTransactions(
        accountId: String, candidates: List<ImportCandidate>, cleared: Boolean = true, addAsNew: Set<Int> = emptySet(),
    ): Int = importTransactions(listOf(ImportGroup(accountId, candidates, addAsNew)), cleared)

    /**
     * Commits several accounts' reviewed candidates as one CRDT batch, each [ImportGroup] matched
     * and planned against its own account as [importTransactions] does for one (#1037).
     */
    fun importTransactions(groups: List<ImportGroup>, cleared: Boolean = true): Int {
        val nonEmpty = groups.filter { it.candidates.isNotEmpty() }
        if (nonEmpty.isEmpty()) return 0
        val db = actualDatabase ?: return 0
        val writer = actualWriter ?: return 0
        fun commit(todo: List<ImportGroup>) {
            if (todo.isEmpty()) return
            val accounts = db.fetchAccounts()
            todo.forEach { group ->
                require(accounts.any { it.id == group.accountId && !it.closed }) { "That account is unavailable" }
            }
            // One batch for every account: payees, rows, splits, updates and any transfer a rule's payee
            // implies, with Actual's `now - index × increment` sort order to keep the file order (#1007).
            val batch = writer.importBatch()
            val now = System.currentTimeMillis()
            var addedCount = 0
            fun nextSortOrder() = (now - addedCount++ * ActualTransactionWriter.TRANSACTION_SORT_INCREMENT).toDouble()
            todo.forEach { group ->
                stageImport(db, batch, group, cleared, accounts.any { it.id == group.accountId && it.offBudget }, ::nextSortOrder)
            }
            batch.commit()
        }
        val captureIds = nonEmpty.flatMap { group -> group.candidates.mapNotNull { it.queueId } }
        if (captureIds.isEmpty()) {
            commit(nonEmpty) // unchanged statement/file path; does not create a local table
        } else {
            require(captureIds.size == captureIds.distinct().size) { "Capture appears twice in the same batch" }
            // Keep receipts, ledger, CRDT clock and messages in the same SQLite transaction.
            // No sync notification before successful commit. Replaying a capture does NOT run its
            // rules again, undo a later manual edit, replace a bank FITID, or force a second insert.
            writer.batch {
                val fresh = db.reserveCaptureReceipts(captureIds.toSet())
                val todo = nonEmpty.mapNotNull { group ->
                    val kept = group.candidates.withIndex().filter { it.value.queueId == null || it.value.queueId in fresh }
                    if (kept.isEmpty()) null else ImportGroup(
                        group.accountId, kept.map { it.value }, kept.mapIndexedNotNull { i, e ->
                            i.takeIf { e.index in group.addAsNew }
                        }.toSet(),
                    )
                }
                commit(todo)
            }
        }
        return nonEmpty.sumOf { it.candidates.size }
    }

    private fun stageImport(
        db: ActualBudgetDatabase,
        batch: ActualTransactionWriter.ImportBatch,
        group: ImportGroup,
        cleared: Boolean,
        offBudget: Boolean,
        nextSortOrder: () -> Double,
    ) {
        val addAsNew = group.addAsNew
        val plan = planImport(db, group.accountId, group.candidates, cleared)
        plan.prepared.forEachIndexed { index, item ->
            val match = plan.matches[index]?.takeIf { index !in addAsNew }
            if (match != null) {
                if (match.reconciled) return@forEachIndexed
                val original = db.fetchTransactionRow(match.id) ?: return@forEachIndexed
                val bank = item.transaction
                val isCleared = original.cleared || bank.cleared
                // Actual's `imported_id: trans.imported_id || null`: preserves FITID / CAMT ID from structured imports (#1149).
                batch.update(original, original.copy(
                    financialId = bank.financialId ?: original.financialId,
                    payeeId = original.payeeId ?: (item.createPayeeName?.let(batch::payee) ?: bank.payeeId),
                    categoryId = original.categoryId ?: bank.categoryId,
                    notes = original.notes ?: bank.notes,
                    importedPayee = bank.importedPayee,
                    cleared = isCleared,
                    pending = original.pending && !isCleared,
                ))
                if (original.isParent && original.cleared != isCleared) {
                    db.fetchChildTransactions(original.id).filter { it.cleared != isCleared }
                        .forEach { batch.update(it, it.copy(cleared = isCleared)) }
                }
                return@forEachIndexed
            }
            if (item.deleted) return@forEachIndexed
            if (item.splitChildren.isEmpty()) {
                val payeeId = item.createPayeeName?.let(batch::payee) ?: item.transaction.payeeId
                batch.insert(item.transaction.copy(payeeId = payeeId, sortOrder = nextSortOrder()))
            } else {
                val parent = item.transaction.copy(payeeId = null, categoryId = null, isParent = true, sortOrder = nextSortOrder())
                val children = item.splitChildren.mapIndexed { childIndex, child ->
                    nextSortOrder()
                    child.transaction.copy(
                        payeeId = child.pendingPayeeName?.let(batch::payee) ?: child.transaction.payeeId,
                        categoryId = child.transaction.categoryId.takeUnless { offBudget },
                        sortOrder = (0 - childIndex).toDouble(),
                    )
                }
                batch.insertSplit(parent, children)
            }
        }
    }

    /** Read-only drill-down: the transactions behind a report segment, newest first. */
    fun reportTransactions(ids: List<String>): List<Transaction> {
        val db = actualDatabase ?: return emptyList()
        val accounts = db.fetchAccounts()
        val accountNames = accounts.associate { it.id to it.name }
        val offBudgetAccountIds = accounts.filter { it.offBudget }.mapTo(mutableSetOf()) { it.id }
        return ids.mapNotNull(db::fetchTransaction).filterNot { it.tombstone }
            .sortedWith(compareByDescending<ActualTransaction> { it.date }.thenBy { it.id })
            .let { rows -> toTransactions(db, rows, accountNames, offBudgetAccountIds) }
    }

    /** Resolves transactions for report drill-down on demand via parameterized SQL. */
    fun drillDownTransactions(query: DrillDownQuery): List<Transaction> {
        val db = actualDatabase ?: return emptyList()
        val accounts = db.fetchAccounts()
        val accountNames = accounts.associate { it.id to it.name }
        val offBudgetAccountIds = accounts.filter { it.offBudget }.mapTo(mutableSetOf()) { it.id }
        val rows = db.fetchTransactionsForDrillDown(query)
        return toTransactions(db, rows, accountNames, offBudgetAccountIds)
    }

    private class ReportInputs(
        val version: Int,
        val database: Any,
        val accounts: List<com.azimulkabir.actua.data.budget.model.ActualAccount>,
        val groups: List<com.azimulkabir.actua.data.budget.model.ActualCategoryGroup>,
        val rows: List<ActualTransaction>,
    )

    @Volatile private var reportInputs: ReportInputs? = null

    /** Device-local day the report month presets start on (the Home summary start day); 1 = calendar month. */
    @Volatile var reportMonthStart: com.azimulkabir.actua.data.home.MonthStartRule = com.azimulkabir.actua.data.home.MonthStartRule.CALENDAR_MONTH

    /** Report inputs are read once per data version so filter changes don't reload the whole ledger. */
    private fun reportInputs(db: ActualBudgetDatabase, version: Int): ReportInputs {
        reportInputs?.takeIf { it.version == version && it.database === db }?.let { return it }
        return ReportInputs(version, db, db.fetchAccounts(), db.fetchCategoryGroups(), withBankKinds(db, db.fetchTransactionsForReports()))
            .also { reportInputs = it }
    }

    private fun withBankKinds(db: ActualBudgetDatabase, rows: List<ActualTransaction>): List<ActualTransaction> {
        val kinds = bankKinds(db)
        return rows.map { row -> kinds.of(row)?.let { row.copy(bankKind = it) } ?: row }
    }

    /**
     * The last [months] months of spending for the Spending trend home-screen widget, or null without an
     * open Actual budget. Counted by the same code as the Spending report, so the two agree, from the report
     * data shared by every report widget ([SharedReportData]), which is read once per change however many
     * widgets are updating.
     */
    fun spendingTrend(
        months: Int = com.azimulkabir.actua.data.reports.SpendingTrendBuilder.DEFAULT_MONTHS,
        today: java.time.LocalDate = java.time.LocalDate.now(),
        monthStart: com.azimulkabir.actua.data.home.MonthStartRule = reportMonthStart,
    ): com.azimulkabir.actua.data.reports.SpendingTrend? {
        val data = reportDataForWidgets() ?: return null
        return com.azimulkabir.actua.data.reports.SpendingTrendBuilder.build(
            transactions = data.transactions,
            offBudgetAccountIds = data.offBudgetAccountIds,
            incomeCategoryIds = data.incomeCategoryIds,
            today = today,
            months = months,
            monthStart = monthStart,
        )
    }

    /**
     * The last [months] months of income and spending for the Income and spending home-screen widget, or
     * null without an open Actual budget. Counted by the same code as the Income vs expenses report, from
     * the report data shared by every report widget ([SharedReportData]).
     */
    fun incomeSpending(
        months: Int = com.azimulkabir.actua.data.reports.IncomeSpendingBuilder.DEFAULT_MONTHS,
        today: java.time.LocalDate = java.time.LocalDate.now(),
        monthStart: com.azimulkabir.actua.data.home.MonthStartRule = reportMonthStart,
    ): com.azimulkabir.actua.data.reports.IncomeSpending? {
        val data = reportDataForWidgets() ?: return null
        return com.azimulkabir.actua.data.reports.IncomeSpendingBuilder.build(
            transactions = data.transactions,
            accounts = data.accounts,
            groups = data.groups,
            today = today,
            months = months,
            monthStart = monthStart,
        )
    }

    /**
     * The open budget's report data for the report widgets, or null without an open Actual budget. Shared
     * between widgets, so use it rather than fetching report transactions again.
     */
    internal fun reportDataForWidgets(): com.azimulkabir.actua.data.reports.ReportDataSnapshot? {
        val db = actualDatabase ?: return null
        return com.azimulkabir.actua.data.reports.SharedReportData.get(activeMetadata?.id, db) { withBankKinds(db, it) }
    }

    /** Close-specific projection; do not change raw flags, the ledger or other reports' semantics.
     * Read parents and legs in one snapshot, including bank hints from this exact budget. */
    internal fun monthlyCloseData(): com.azimulkabir.actua.data.reports.MonthlyCloseLedger? {
        val (db, metadata) = openedBudget ?: return null
        val selected = ActiveBudgetStore(appContext)
        if (selected.budgetId != metadata.id) return null
        val hints = BankSnapshotStore(appContext).read(metadata.id)
        return db.atomically {
            val unpostedParents = db.unpostedSplitParentIdsForMonthlyClose()
            val kinds = bankKinds(db, hints)
            val rows = db.fetchTransactionsForReports().map { row ->
                val kind = kinds.of(row)
                when {
                    row.parentId in unpostedParents -> row.copy(pending = true, cleared = false, bankKind = kind)
                    kind != null -> row.copy(bankKind = kind)
                    else -> row
                }
            }
            val accounts = db.fetchAccounts()
            val pots = db.fetchBankSyncAccounts().filter {
                it.source == "pluggyai" && it.externalId.startsWith(PluggyInvestmentFeed.INVESTMENT_PREFIX)
            }.mapTo(mutableSetOf()) { it.id }
            val openIds = accounts.filterNot { it.closed }.mapTo(mutableSetOf()) { it.id }
            com.azimulkabir.actua.data.reports.MonthlyCloseLedger(
                com.azimulkabir.actua.data.reports.ReportDataSnapshot(accounts, db.fetchCategoryGroups(), rows),
                pots, pots.intersect(openIds), db.fetchLoanConfigs().keys.intersect(openIds),
            )
        }.takeIf { selected.budgetId == metadata.id }
    }

    /** The dashboard cards the Report card home-screen widget can show, in dashboard order. */
    fun reportCardChoices(): List<com.azimulkabir.actua.data.reports.ReportCardChoice> {
        val db = actualDatabase ?: return emptyList()
        return com.azimulkabir.actua.data.reports.ReportCards.offered(db.fetchDashboardPages(), db::fetchDashboardWidgets)
    }

    /**
     * One dashboard card for the Report card home-screen widget, computed by the dashboard's own code over
     * the card's saved settings, so the widget and Reports agree. It reads the report data shared by every
     * report widget, and computes only this card. Set [reportMonthStart] first, as Reports does. Null when
     * the card is gone.
     */
    fun reportCard(cardId: String): com.azimulkabir.actua.model.ReportWidget? {
        val db = actualDatabase ?: return null
        val data = reportDataForWidgets() ?: return null
        // The single-value cards read no saved reports and no payees, so neither is loaded.
        return computeDashboards(
            db, ReportInputs(-1, db, data.accounts, data.groups, data.transactions), db.fetchDashboardPages(),
            emptyList(), emptyList(), db.firstDayOfWeekPreference(), mutableMapOf(), mutableMapOf(),
            widgetFilter = { it.id == cardId },
        ).asSequence().flatMap { it.widgets.asSequence() }.firstOrNull { it.id == cardId }
    }

    /** Saved Actual reports evaluated with an optional viewer-side date/account override. */
    fun savedReportWidgets(
        view: com.azimulkabir.actua.model.ReportViewFilter,
        dataVersion: Int = -1,
    ): List<com.azimulkabir.actua.model.ReportWidget> {
        val db = actualDatabase ?: return emptyList()
        val inputs = if (dataVersion < 0) ReportInputs(-1, db, db.fetchAccounts(), db.fetchCategoryGroups(),
            db.fetchTransactionsForReports()) else reportInputs(db, dataVersion)
        val budgetMonths = mutableMapOf<java.time.YearMonth, com.azimulkabir.actua.data.budget.model.ActualBudgetMonth?>()
        return com.azimulkabir.actua.data.reports.SavedReportEngine.computeAll(
            db.fetchSavedReports(), inputs.rows, inputs.accounts, inputs.groups, view,
            budgetMonth = { month -> budgetMonths.getOrPut(month) { runCatching { db.fetchBudgetMonth(month.toString()) }.getOrNull() } },
            payees = db.fetchPayees(),
            firstDayOfWeek = db.firstDayOfWeekPreference(),
            monthStart = reportMonthStart,
            tags = db.fetchTags(),
        )
    }

    /** Computes the dashboard widgets; with [range] only [widgetFilter] widgets, over the viewer's range. */
    private fun computeDashboards(
        db: ActualBudgetDatabase,
        inputs: ReportInputs,
        dashboardPages: List<com.azimulkabir.actua.data.reports.DashboardPageRow>,
        savedReportRows: List<com.azimulkabir.actua.data.reports.SavedReportRow>,
        payees: List<com.azimulkabir.actua.data.budget.model.ActualPayee>,
        firstDayOfWeek: Int,
        reportBudgets: MutableMap<java.time.YearMonth, Map<String, Long>>,
        reportBudgetMonths: MutableMap<java.time.YearMonth, com.azimulkabir.actua.data.budget.model.ActualBudgetMonth?>,
        widgetFilter: (com.azimulkabir.actua.data.reports.DashboardWidgetRow) -> Boolean = { true },
        range: com.azimulkabir.actua.model.ReportRange? = null,
        periodEnd: java.time.LocalDate? = null,
        pageFilter: (com.azimulkabir.actua.data.reports.DashboardPageRow) -> Boolean = { true },
    ): List<com.azimulkabir.actua.model.ReportDashboardPage> {
        val accounts = inputs.accounts
        val groups = inputs.groups
        val allRows = inputs.rows
        return com.azimulkabir.actua.data.reports.CoreReportEngine.dashboards(
            dashboardPages,
            widgets = db::fetchDashboardWidgets,
            transactions = allRows,
            accounts = accounts,
            groups = groups,
            savedReports = savedReportRows,
            schedules = db.fetchScheduleSummaries(),
            transferAccountByPayee = payees
                .mapNotNull { payee -> payee.transferAccountId?.let { payee.id to it } }.toMap(),
            payees = payees,
            firstDayOfWeek = firstDayOfWeek,
            budgetedByCategory = { month ->
                reportBudgets.getOrPut(month) {
                    reportBudgetMonths.getOrPut(month) { runCatching { db.fetchBudgetMonth(month.toString()) }.getOrNull() }
                        ?.let { it.categories + it.hiddenCategories }
                        ?.associate { it.categoryId to it.budgetedCents }
                        .orEmpty()
                }
            },
            budgetMonth = { month ->
                reportBudgetMonths.getOrPut(month) { runCatching { db.fetchBudgetMonth(month.toString()) }.getOrNull() }
            },
            monthStart = reportMonthStart,
            tags = db.fetchTags(),
            widgetFilter = widgetFilter,
            range = range,
            periodEnd = periodEnd,
            pageFilter = pageFilter,
        ).map(::localizedReports)
    }

    /** Actual's default names in the app's language; a name the user gave is shown as it is. The saved cards do not change. */
    private fun localizedReports(page: com.azimulkabir.actua.model.ReportDashboardPage): com.azimulkabir.actua.model.ReportDashboardPage {
        val context = appContext.withAppLanguage()
        fun name(saved: String) = com.azimulkabir.actua.data.reports.DefaultReportNames.of(saved)?.let(context::getString) ?: saved
        return page.copy(name = name(page.name), widgets = page.widgets.map { widget ->
            widget.copy(name = name(widget.name), markdown = widget.markdown?.let { if (it.startsWith("## Dashboard Tips")) context.getString(R.string.report_tips) else it })
        })
    }

    /**
     * One dashboard page recomputed as of [periodEnd], for the period arrows. Only live, date-based
     * widgets move; the saved page and widget settings are untouched.
     */
    fun reportDashboardForPeriod(
        pageId: String,
        periodEnd: java.time.LocalDate,
        dataVersion: Int = -1,
    ): List<com.azimulkabir.actua.model.ReportWidget>? {
        val db = actualDatabase ?: return null
        val inputs = if (dataVersion < 0) ReportInputs(-1, db, db.fetchAccounts(), db.fetchCategoryGroups(),
            db.fetchTransactionsForReports()) else reportInputs(db, dataVersion)
        return computeDashboards(
            db, inputs, db.fetchDashboardPages(), db.fetchSavedReports(), db.fetchPayees(), db.firstDayOfWeekPreference(),
            mutableMapOf(), mutableMapOf(), periodEnd = periodEnd, pageFilter = { it.id == pageId },
        ).firstOrNull()?.widgets
    }

    /**
     * One dashboard widget recomputed over a viewer-chosen [range], for the full-screen view.
     * Nothing is written: the widget's synced time frame is untouched.
     */
    fun reportWidgetForRange(
        widgetId: String,
        range: com.azimulkabir.actua.model.ReportRange,
        dataVersion: Int = -1,
    ): com.azimulkabir.actua.model.ReportWidget? {
        val db = actualDatabase ?: return null
        val inputs = if (dataVersion < 0) ReportInputs(-1, db, db.fetchAccounts(), db.fetchCategoryGroups(),
            db.fetchTransactionsForReports()) else reportInputs(db, dataVersion)
        return computeDashboards(
            db, inputs, db.fetchDashboardPages(), db.fetchSavedReports(), db.fetchPayees(), db.firstDayOfWeekPreference(),
            mutableMapOf(), mutableMapOf(), widgetFilter = { it.id == widgetId }, range = range,
        ).asSequence().flatMap { it.widgets.asSequence() }.firstOrNull { it.id == widgetId }
    }

    fun reports(dataVersion: Int = -1): ReportSnapshot {
        val db = actualDatabase ?: return ReportSnapshot(emptyList(), emptyList(), 0)
        val inputs = if (dataVersion < 0) ReportInputs(-1, db, db.fetchAccounts(), db.fetchCategoryGroups(),
            db.fetchTransactionsForReports()) else reportInputs(db, dataVersion)
        val accounts = inputs.accounts
        val groups = inputs.groups
        val onBudgetIds = accounts.filter { !it.offBudget && !it.closed }.mapTo(mutableSetOf()) { it.id }
        val allRows = inputs.rows
        val rows = allRows.filter { it.accountId in onBudgetIds }
        val currentMonth = currentMonth()
        val monthRows = rows.filter { it.transferId == null }.groupBy { dateMonth(it.date) }
        val end = java.time.YearMonth.parse(currentMonth)
        val months = (5 downTo 0).map { offset ->
            val month = end.minusMonths(offset.toLong()).toString()
            val transactions = monthRows[month].orEmpty()
            ReportMonth(
                month,
                transactions.filter { it.amountCents >= 0 }.sumOf { it.amountCents },
                transactions.filter { it.amountCents < 0 }.sumOf { -it.amountCents },
            )
        }
        val categories = rows.asSequence()
            .filter { it.transferId == null && it.amountCents < 0 && dateMonth(it.date) == currentMonth }
            .groupBy { it.categoryName ?: "Uncategorized" }
            .map { (name, transactions) -> ReportCategory(name, transactions.sumOf { -it.amountCents }) }
            .sortedByDescending { it.spentCents }
        val dashboardPages = db.fetchDashboardPages()
        val reportBudgets = mutableMapOf<java.time.YearMonth, Map<String, Long>>()
        val reportBudgetMonths = mutableMapOf<java.time.YearMonth, com.azimulkabir.actua.data.budget.model.ActualBudgetMonth?>()
        val savedReportRows = db.fetchSavedReports()
        val payees = db.fetchPayees()
        val firstDayOfWeek = db.firstDayOfWeekPreference()
        val dashboards = computeDashboards(db, inputs, dashboardPages, savedReportRows, payees, firstDayOfWeek,
            reportBudgets, reportBudgetMonths)
        val savedWidgets = com.azimulkabir.actua.data.reports.SavedReportEngine.computeAll(
            savedReportRows, allRows, accounts, groups,
            budgetMonth = { month ->
                reportBudgetMonths.getOrPut(month) { runCatching { db.fetchBudgetMonth(month.toString()) }.getOrNull() }
            },
            payees = payees,
            firstDayOfWeek = firstDayOfWeek,
            monthStart = reportMonthStart,
            tags = db.fetchTags(),
        )
        val pages = dashboards + com.azimulkabir.actua.model.ReportDashboardPage("saved-reports", "Overview", savedWidgets)
        return ReportSnapshot(
            months,
            categories,
            accounts.filterNot { it.closed }.sumOf { it.balanceCents },
            pages,
            accounts.filterNot { it.closed }.map { com.azimulkabir.actua.model.ReportAccountOption(it.id, it.name) },
            groups.filterNot { it.hidden }.map { com.azimulkabir.actua.model.ReportAccountOption(it.id, it.name) },
        )
    }

    fun savedReports(): List<SavedReportRow> {
        val db = actualDatabase ?: return emptyList()
        return db.fetchSavedReports()
    }

    fun savedReport(id: String): SavedReportRow? {
        val db = actualDatabase ?: return null
        return db.fetchSavedReport(id)
    }

    fun saveCustomReport(report: SavedReportRow): String {
        val entities = actualEntities ?: error("No active budget")
        val weekStart = actualDatabase?.firstDayOfWeekPreference() ?: 0
        return entities.saveCustomReport(com.azimulkabir.actua.data.reports.SavedReportEngine.widenWeeklyStaticRange(report, weekStart))
    }

    fun deleteCustomReport(id: String): Boolean {
        val entities = actualEntities ?: return false
        entities.deleteCustomReport(id)
        return true
    }

    fun addDashboardWidget(pageId: String?, type: String, metaJson: String?): String {
        val entities = actualEntities ?: error("No active budget")
        return entities.addDashboardWidget(pageId, type, metaJson)
    }

    fun deleteDashboardWidget(widgetId: String): Boolean {
        val entities = actualEntities ?: return false
        entities.deleteDashboardWidget(widgetId)
        return true
    }

    fun reorderDashboardWidgets(pageId: String?, widgetIds: List<String>): Boolean {
        val entities = actualEntities ?: return false
        entities.reorderDashboardWidgets(pageId, widgetIds)
        return true
    }

    fun createDashboardPage(name: String): String {
        val entities = actualEntities ?: error("No active budget")
        return entities.createDashboardPage(name)
    }

    internal fun exportDashboardTemplate(pageId: String): String {
        val db = actualDatabase ?: error("No active budget")
        val page = db.fetchDashboardPages().firstOrNull { it.id == pageId } ?: error("Dashboard page not found")
        val reports = db.fetchSavedReports().associateBy { it.id }
        val included = linkedMapOf<String, SavedReportRow>()
        val widgets = db.fetchDashboardWidgets(pageId).filter { widget ->
            if (widget.type != "custom-report") true else {
                val id = widget.metaJson?.let { runCatching { org.json.JSONObject(it).getString("id") }.getOrNull() }
                val report = reports[id]
                if (report == null) false else {
                    included[report.id] = report
                    true
                }
            }
        }
        return DashboardTemplateJson.encode(DashboardTemplate(page.name, widgets, included.values.toList()), dashboardReferences(db))
    }

    internal fun importDashboardTemplate(input: java.io.InputStream): Int {
        val db = actualDatabase ?: error("No active budget")
        val entities = actualEntities ?: error("No active budget")
        val template = DashboardTemplateJson.read(input, dashboardReferences(db))
        entities.importDashboardTemplate(template)
        return template.unmatchedReferences
    }

    private fun dashboardReferences(db: ActualBudgetDatabase): Map<String, List<String>> = buildMap {
        val accounts = db.fetchAccounts().associate { it.id to it.name }
        accounts.forEach { (id, name) -> put(id, listOf("account", name)) }
        db.fetchAccountGroups().forEach { put(it.id, listOf("account_group", it.name)) }
        db.fetchCategoryGroups().forEach { group ->
            put(group.id, listOf("category_group", group.name))
            group.categories.forEach { put(it.id, listOf("category", group.name, it.name)) }
        }
        db.fetchPayees().forEach { payee ->
            val transfer = payee.transferAccountId?.let(accounts::get)
            put(payee.id, if (transfer == null) listOf("payee", payee.name) else listOf("transfer_payee", transfer))
        }
        db.fetchScheduleSummaries().forEach { schedule ->
            schedule.name?.let { put(schedule.id, listOf("schedule", it)) }
        }
    }

    fun renameDashboardPage(pageId: String, name: String): Boolean {
        val entities = actualEntities ?: return false
        entities.renameDashboardPage(pageId, name)
        return true
    }

    fun deleteDashboardPage(pageId: String): Boolean {
        val entities = actualEntities ?: return false
        entities.deleteDashboardPage(pageId)
        return true
    }

    fun computeCustomReportPreview(draft: SavedReportRow): com.azimulkabir.actua.model.ReportWidget? {
        val db = actualDatabase ?: return null
        val inputs = reportInputs(db, -1)
        val payees = db.fetchPayees()
        val firstDayOfWeek = db.firstDayOfWeekPreference()
        val report = com.azimulkabir.actua.data.reports.SavedReportEngine.widenWeeklyStaticRange(draft, firstDayOfWeek)
        val shared = com.azimulkabir.actua.data.reports.SavedReportEngine.Shared(
            transactions = inputs.rows,
            accounts = inputs.accounts,
            groups = inputs.groups,
            payees = payees,
            firstDayOfWeek = firstDayOfWeek,
            monthStart = reportMonthStart,
            tags = db.fetchTags(),
        )
        return runCatching {
            com.azimulkabir.actua.data.reports.SavedReportEngine.compute(
                row = report,
                transactions = inputs.rows,
                accounts = inputs.accounts,
                groups = inputs.groups,
                today = java.time.LocalDate.now(),
                view = com.azimulkabir.actua.model.ReportViewFilter(),
                shared = shared,
                budgetMonth = { month -> runCatching { db.fetchBudgetMonth(month.toString()) }.getOrNull() },
            )
        }.getOrNull()
    }

    /** Saves [transaction]. Returns the id of a newly created ordinary or split transaction, else null. */
    fun saveTransaction(transaction: Transaction): String? = saveTransactionRow(transaction).also { (db, before) ->
        if (db != null) learnCategoriesFromSave(db, before)
    }.third

    /**
     * Saves [transactions] atomically: one database transaction, one clock save, one sync and widget
     * notification. Each row writes the same messages as [saveTransaction]; category learning runs once
     * afterwards over the whole batch. If any row fails nothing is saved. Returns each row's new id, or null.
     */
    fun saveTransactions(transactions: List<Transaction>): List<String?> {
        val writer = actualWriter ?: error("Connect to Actual and download a budget before adding transactions")
        if (transactions.isEmpty()) return emptyList()
        return deferringSync {
            var db: ActualBudgetDatabase? = null
            var before: String? = null
            val ids = writer.batch {
                transactions.mapIndexed { index, transaction ->
                    val saved = saveTransactionRow(transaction)
                    if (index == 0) { db = saved.first; before = saved.second }
                    saved.third
                }
            }
            // Outside the batch: a learning failure must not roll back the saved rows.
            db?.let { learnCategoriesFromSave(it, before) }
            ids
        }
    }

    /** Reads only selected, currently eligible transactions from this budget for the consent preview. */
    internal fun categorySuggestionRequest(ids: List<String>): CategorySuggestions.Request? {
        val db = actualDatabase ?: return null
        val budgetId = activeMetadata?.id ?: return null
        val selected = ids.distinct()
        if (selected.size !in 1..CategorySuggestions.MAX_TRANSACTIONS ||
            ActiveBudgetStore(appContext).budgetId != budgetId
        ) return null
        val accounts = openOnBudgetAccountIds(db)
        val entries = db.fetchTransactionsByIds(selected).mapNotNull { CategorySuggestions.candidate(it, accounts) }
        val categories = suggestionCategories(db)
        return if (entries.isEmpty() || categories.isEmpty()) null
        else CategorySuggestions.Request(budgetId, entries, categories)
    }

    /** Reads only the payee names of the selected rows and the category names for the consent preview. */
    internal fun ruleDraftRequest(ids: List<String>): RuleDraft.Request? {
        val db = actualDatabase ?: return null
        val budgetId = activeMetadata?.id ?: return null
        if (ActiveBudgetStore(appContext).budgetId != budgetId) return null
        val payees = RuleDraft.payees(db.fetchTransactionsByIds(ids.distinct()))
        val categories = suggestionCategories(db).map { RuleDraft.Category(it.id, it.name, it.group) }
        return if (payees.isEmpty() || payees.size > RuleDraft.MAX_PAYEES || categories.isEmpty()) null
        else RuleDraft.Request(budgetId, payees, categories)
    }

    /** Updates only the category cell, with the same CRDT mutation and learning as a register edit. */
    internal fun applyCategorySuggestions(
        budgetId: String,
        approved: List<CategorySuggestions.Suggestion>,
    ): Int {
        val db = actualDatabase ?: return 0
        val writer = actualWriter ?: return 0
        if (approved.size !in 1..CategorySuggestions.MAX_TRANSACTIONS || budgetId != activeMetadata?.id) return 0
        return deferringSync {
            var before: String? = null
            val applied = writer.batch {
                if (ActiveBudgetStore(appContext).budgetId != budgetId) return@batch 0
                val accounts = openOnBudgetAccountIds(db)
                val categories = suggestionCategories(db).associateBy { it.id }
                val byId = approved.groupBy { it.entry.id }.mapValues { (_, matches) -> matches.singleOrNull() }
                val updates = db.fetchTransactionsByIds(byId.keys.toList()).mapNotNull { row ->
                    val suggestion = byId[row.id] ?: return@mapNotNull null
                    val category = categories[suggestion.category.id] ?: return@mapNotNull null
                    if (category != suggestion.category || CategorySuggestions.candidate(row, accounts) != suggestion.entry) {
                        return@mapNotNull null
                    }
                    row to row.copy(categoryId = category.id)
                }
                if (updates.isNotEmpty()) {
                    before = db.maxMessageTimestamp()
                    writer.mutate(updates = updates)
                }
                updates.size
            }
            if (applied > 0) learnCategoriesFromSave(db, before)
            applied
        }
    }

    private fun suggestionCategories(db: ActualBudgetDatabase): List<CategorySuggestions.Category> =
        db.fetchCategoryGroups().filterNot { it.hidden }.flatMap { group ->
            group.categories.filterNot { it.hidden }.map {
                CategorySuggestions.Category(it.id, it.name, group.name, it.isIncome)
            }
        }

    private fun openOnBudgetAccountIds(db: ActualBudgetDatabase): Set<String> =
        db.fetchAccounts().filter { !it.closed && !it.offBudget }.mapTo(mutableSetOf()) { it.id }

    /** Saves one row; returns the database, the log position before the save, and the created id. */
    private fun saveTransactionRow(transaction: Transaction): Triple<ActualBudgetDatabase?, String?, String?> {
        actualDatabase?.let { db ->
            val accounts = db.fetchAccounts().filterNot { it.closed }
            val account = accounts.byIdOrName(transaction.accountId, transaction.account, { it.id }, { it.name })
                ?: error("Select an account")
            val transferAccount = transaction.transferAccount?.let { name ->
                accounts.byIdOrName(transaction.transferAccountId, name, { it.id }, { it.name })
                    ?: error("Select a destination account")
            }
            // A transfer carries a category only on the on-budget leg of an on/off-budget pair.
            val categoriesAllowed = if (transaction.type == Type.TRANSFER) {
                transferAccount != null && account.offBudget != transferAccount.offBudget
            } else !account.offBudget
            val categories = db.fetchCategoryGroups().flatMap { it.categories }
            val category = categories.filterNot { it.hidden }
                .byIdOrName(transaction.categoryId, transaction.category, { it.id }, { it.name })
                ?.takeIf { categoriesAllowed }
            if (categoriesAllowed && transaction.splits.isEmpty() && transaction.category.isNotBlank() &&
                transaction.category != "Uncategorized" && category == null) {
                error("Select a category from the list")
            }
            val original = transaction.id.takeIf(String::isNotBlank)?.let(db::fetchTransaction)
            val logBeforeSave = db.maxMessageTimestamp()
            val createdId = actualForms!!.save(
                ActualTransactionForm(
                    accountId = account.id,
                    type = when (transaction.type) {
                        Type.EXPENSE -> ActualTransactionType.EXPENSE
                        Type.INCOME -> ActualTransactionType.INCOME
                        Type.TRANSFER -> ActualTransactionType.TRANSFER
                    },
                    amount = com.azimulkabir.actua.ui.components.centsToInput(kotlin.math.abs(transaction.amountCents)),
                    payeeName = transaction.payee,
                    transferToAccountId = transferAccount?.id,
                    categoryId = category?.id,
                    notes = transaction.notes,
                    date = parseDate(transaction.date),
                    cleared = transaction.cleared,
                    splits = transaction.splits.map { line ->
                        val lineTransferTarget = if (line.payee.startsWith("Transfer: ")) line.payee.removePrefix("Transfer: ").trim().takeIf(String::isNotBlank) else null
                        val lineCategoriesAllowed = if (lineTransferTarget != null) {
                            val destAccount = accounts.byIdOrName(null, lineTransferTarget, { it.id }, { it.name })
                            destAccount != null && account.offBudget != destAccount.offBudget
                        } else categoriesAllowed
                        val existingUncategorizedLine = original?.isParent == true &&
                            line.childId != null && line.category.isBlank() && line.categoryId == null
                        val lineCategory = if (lineCategoriesAllowed && !existingUncategorizedLine) {
                            categories.byIdOrName(line.categoryId, line.category, { it.id }, { it.name })
                                ?: error("Select a category for every split")
                        } else null
                        ActualSplitLineForm(
                            childId = line.childId,
                            categoryId = lineCategory?.id,
                            amount = com.azimulkabir.actua.ui.components.centsToInput(line.amountCents),
                            isOpposite = line.isOpposite,
                            notes = line.notes,
                            payeeName = line.payee,
                        )
                    },
                    collapseSplit = original?.isParent == true && transaction.splits.isEmpty(),
                    categoryIsExplicit = transaction.categoryIsExplicit,
                ),
                original = original,
                applyRules = !transaction.rulesApplied,
            )
            return Triple(db, logBeforeSave, createdId)
        }
        error("Connect to Actual and download a budget before adding transactions")
    }

    /**
     * Actual's register saves pass `learnCategories`, so rows the save added with a category or
     * whose category it set (a non-null `category` cell written since [logBeforeSave]) feed
     * category learning. The transaction is already saved, so a learning failure doesn't fail it.
     */
    private fun learnCategoriesFromSave(db: ActualBudgetDatabase, logBeforeSave: String?) {
        runCatching {
            val touched = db.getMessagesSince(logBeforeSave ?: "")
                .filter { it.dataset == "transactions" && it.column == "category" && it.value != CrdtValue.serialize(null) }
                .map(CrdtMessage::row)
                .distinct()
                .mapNotNull(db::fetchTransactionRow)
            actualEntities?.learnCategories(touched)
        }
    }

    /** The id of the open account [payeeName] is usually paid from, or null without a clear winner. */
    internal fun usualAccountIdForPayee(payeeName: String): String? =
        actualDatabase?.fetchRecentPayeeAccountIds(payeeName, PayeeUsualAccount.RECENT_TRANSACTIONS)
            ?.let(PayeeUsualAccount::pick)

    fun previewRules(transaction: Transaction): Transaction = previewRules(transaction, draftFields = null)

    internal fun previewDraftPayee(transaction: Transaction, fields: DraftRuleFields): Transaction =
        previewRules(transaction, draftFields = fields)

    private fun previewRules(transaction: Transaction, draftFields: DraftRuleFields?): Transaction {
        val db = actualDatabase ?: return transaction
        if (transaction.splits.isNotEmpty()) return transaction
        val accounts = db.fetchAccounts().filterNot { it.closed }
        val account = accounts.byIdOrName(transaction.accountId, transaction.account, { it.id }, { it.name })
            ?: return transaction
        val categories = db.fetchCategoryGroups().filterNot { it.hidden }
            .flatMap { group -> group.categories.filterNot { it.hidden } }
        val payees = db.fetchPayees()
        val ruleTransaction = if (transaction.type == Type.TRANSFER) {
            val destination = transaction.transferAccount?.let { name ->
                accounts.byIdOrName(transaction.transferAccountId, name, { it.id }, { it.name })
            } ?: return transaction
            // Actual represents a transfer's destination through the destination account's
            // canonical transfer payee, not a plain account id, so rules keyed to that
            // destination match on this payee rather than on `transferAccountId` directly.
            val transferPayee = payees.firstOrNull { it.transferAccountId == destination.id }
                ?: return transaction
            com.azimulkabir.actua.data.budget.model.ActualTransaction(
                id = "rule-preview",
                accountId = account.id,
                date = parseDate(transaction.date),
                amountCents = transaction.amountCents,
                payeeId = transferPayee.id,
                payeeName = transferPayee.name,
                categoryId = null,
                categoryName = null,
                notes = transaction.notes.takeIf(String::isNotEmpty),
                cleared = transaction.cleared,
                reconciled = false,
                transferId = null,
                isParent = false,
                parentId = null,
                tombstone = false,
                sortOrder = null,
                importedPayee = null,
                scheduleId = null,
                transferAccountId = destination.id,
            )
        } else {
            val matchingPayees = payees.filter {
                it.transferAccountId == null && it.name.equals(transaction.payee.trim(), ignoreCase = true)
            }
            val payee = if (draftFields == null) matchingPayees.firstOrNull()
                else matchingPayees.singleOrNull() ?: return transaction
            val currentCategory = categories
                .byIdOrName(transaction.categoryId, transaction.category, { it.id }, { it.name })?.id
            val signedAmount = when (transaction.type) {
                Type.EXPENSE -> -kotlin.math.abs(transaction.amountCents)
                Type.INCOME -> kotlin.math.abs(transaction.amountCents)
                Type.TRANSFER -> transaction.amountCents
            }
            com.azimulkabir.actua.data.budget.model.ActualTransaction(
                id = "rule-preview",
                accountId = account.id,
                date = parseDate(transaction.date),
                amountCents = signedAmount,
                payeeId = payee?.id,
                payeeName = payee?.name ?: transaction.payee.trim().takeIf(String::isNotEmpty),
                categoryId = currentCategory,
                categoryName = transaction.category.takeIf(String::isNotEmpty),
                notes = transaction.notes.takeIf(String::isNotEmpty),
                cleared = transaction.cleared,
                reconciled = false,
                transferId = null,
                isParent = false,
                parentId = null,
                tombstone = false,
                sortOrder = null,
                importedPayee = null,
                scheduleId = null,
                transferAccountId = null,
            )
        }
        val preview = com.azimulkabir.actua.data.rules.RulesEngine.apply(
            ruleTransaction,
            db.fetchRules(),
            db.ruleContext(),
        )
        val choices = RulePreviewChoices(
            accountNames = accounts.associate { it.id to it.name },
            offBudgetAccountIds = accounts.filter { it.offBudget }.mapTo(mutableSetOf()) { it.id },
            categoryNames = categories.associate { it.id to it.name },
            payeeNames = payees.filter { it.transferAccountId == null }.associate { it.id to it.name },
        )
        if (draftFields == null) return TransactionRulePreview.map(transaction, preview, choices)
        return TransactionRulePreview.mapDraft(transaction, preview, choices, draftFields) {
            val payeeId = ruleTransaction.payeeId ?: return@mapDraft null
            val today = DayDate.today()
            db.fetchMostUsedPayeeCategory(
                payeeId, today.addingDays(-CategoryLearning.WINDOW_DAYS).yyyymmdd, today.yyyymmdd,
            )
        }
    }

    /** Whether Actual's close would delete the account outright because it has no transactions. */
    fun accountHasTransactions(accountId: String): Boolean =
        actualDatabase?.fetchAccountCloseState(accountId)?.transactions?.isNotEmpty() ?: false

    /** Actual's close flow; see [ActualEntityWriter.closeAccount]. */
    fun closeAccount(accountId: String, transferAccountId: String?, categoryId: String?, forced: Boolean): Boolean =
        actualEntities?.closeAccount(accountId, transferAccountId, categoryId, forced) != null

    /** Reopening only clears `closed`, as Actual's `reopenAccount` does. */
    fun reopenAccount(accountId: String): Boolean {
        val db = actualDatabase ?: return false
        if (db.fetchAccounts().none { it.id == accountId && it.closed }) return false
        actualEntities!!.setAccountClosed(accountId, false)
        return true
    }

    // Account mutations take ids: Actual allows duplicate account names, so a name can match another account.
    fun renameAccount(accountId: String, newName: String): Boolean {
        val account = actualDatabase?.fetchAccounts()?.firstOrNull { it.id == accountId } ?: return false
        actualEntities!!.renameAccount(account.id, newName); return true
    }

    fun setAccountType(accountId: String, type: String): Boolean {
        val db = actualDatabase ?: return false
        val account = db.fetchAccounts().firstOrNull { it.id == accountId } ?: return false
        val normalized = ActualAccountType.entries.firstOrNull { it.name.equals(type, ignoreCase = true) } ?: return false
        actualEntities!!.setAccountType(account.id, normalized.name.lowercase())
        return true
    }

    fun renameCategory(groupName: String, oldName: String, newName: String): Boolean {
        val category = actualDatabase?.fetchCategoryGroups()?.firstOrNull { it.name == groupName }
            ?.categories?.firstOrNull { it.name == oldName } ?: return false
        actualEntities!!.renameCategory(category.id, newName); return true
    }

    fun renameCategoryGroup(oldName: String, newName: String): Boolean {
        val group = actualDatabase?.fetchCategoryGroups()?.firstOrNull { it.name == oldName } ?: return false
        actualEntities!!.renameCategoryGroup(group.id, newName); return true
    }

    fun createAccount(
        name: String,
        offBudget: Boolean,
        startingBalance: String,
        type: String = "Checking",
        groupId: String? = null,
    ): Boolean {
        val cents = ActualTransactionFormService.cents(startingBalance.ifBlank { "0" }) ?: return false
        val normalized = ActualAccountType.entries.firstOrNull { it.name.equals(type, ignoreCase = true) } ?: return false
        actualEntities?.createAccount(name, offBudget, cents, normalized.name.lowercase(), groupId) ?: return false
        return true
    }

    fun createAccountGroup(name: String): Boolean {
        actualEntities?.createAccountGroup(name) ?: return false
        return true
    }

    fun renameAccountGroup(groupId: String, newName: String): Boolean {
        actualEntities?.renameAccountGroup(groupId, newName) ?: return false
        return true
    }

    fun deleteAccountGroup(groupId: String): Boolean {
        actualEntities?.deleteAccountGroup(groupId) ?: return false
        return true
    }

    fun setAccountGroup(accountId: String, groupId: String?): Boolean {
        actualEntities?.setAccountGroup(accountId, groupId) ?: return false
        return true
    }

    fun createCategory(groupName: String, name: String): Boolean {
        val group = actualDatabase?.fetchCategoryGroups()?.firstOrNull { it.name == groupName } ?: return false
        actualEntities!!.createCategory(name, group.id); return true
    }

    fun createCategoryGroup(name: String): Boolean {
        actualEntities?.createCategoryGroup(name) ?: return false
        return true
    }

    fun setCategoryHidden(groupName: String, categoryName: String, hidden: Boolean): Boolean {
        val db = actualDatabase ?: return false
        val group = db.fetchCategoryGroups().firstOrNull { it.name == groupName } ?: return false
        val category = group.categories.firstOrNull { it.name == categoryName } ?: return false
        actualEntities!!.setCategoryHidden(category.id, hidden)
        return true
    }

    /** What deleting the category needs: a transfer target or not, and the targets to offer. */
    fun categoryDeletePlan(groupName: String, categoryName: String): CategoryDeletePlan? {
        val db = actualDatabase ?: return null
        val groups = db.fetchCategoryGroups()
        val category = groups.firstOrNull { it.name == groupName }?.categories?.firstOrNull { it.name == categoryName }
            ?: return null
        return CategoryDeletePlan(
            requiresTransfer = db.categoryDeleteRequiresTransfer(category.id),
            isIncome = category.isIncome,
            targets = CategoryDeletePlan.targets(groups, category.id),
        )
    }

    /**
     * Deletes the category; with [transferToId] its transactions and budget amounts move to that
     * category first, as Actual's delete with a transfer does. A category that needs a transfer
     * ([categoryDeletePlan]) is never deleted without one.
     */
    internal fun deleteCategoryWithUndo(
        groupName: String, categoryName: String, transferToId: String?,
    ): ActualBudgetDatabase.Undo? {
        val group = actualDatabase?.fetchCategoryGroups()?.firstOrNull { it.name == groupName } ?: return null
        val category = group.categories.firstOrNull { it.name == categoryName } ?: return null
        return actualEntities?.deleteCategoryWithUndo(category.id, transferToId)
    }

    fun setCategoryGroupHidden(groupName: String, hidden: Boolean): Boolean {
        val group = actualDatabase?.fetchCategoryGroups()?.firstOrNull { it.name == groupName } ?: return false
        actualEntities!!.setCategoryGroupHidden(group.id, hidden)
        return true
    }

    /**
     * Deletes the category group identified by [groupIdOrName] by moving its child categories
     * to [targetGroupIdOrName] and tombstoning the source group in one atomic CRDT batch.
     * The income category group cannot be deleted or used as a destination.
     */
    fun deleteCategoryGroup(groupIdOrName: String, targetGroupIdOrName: String): Boolean {
        val db = actualDatabase ?: return false
        val groups = db.fetchCategoryGroups()
        val source = groups.firstOrNull { it.id == groupIdOrName || it.name == groupIdOrName } ?: return false
        val target = groups.firstOrNull { it.id == targetGroupIdOrName || it.name == targetGroupIdOrName } ?: return false
        require(!source.isIncome) { "The income category group cannot be deleted" }
        require(!target.isIncome) { "Cannot move categories to the income category group" }
        require(source.id != target.id) { "Source and target category groups must be different" }
        actualEntities?.deleteCategoryGroup(source.id, target.id) ?: return false
        return true
    }

    /** Category groups and categories sorted for the drag-to-reorder management screen. */
    fun categoryGroupsForReorder(): List<ActualCategoryGroup> =
        actualDatabase?.fetchCategoryGroups()
            ?.sortedWith(compareBy({ it.sortOrder }, { it.id }))
            ?.map { it.copy(categories = it.categories.sortedWith(compareBy({ category -> category.sortOrder }, { category -> category.id }))) }
            .orEmpty()

    fun moveCategory(move: CategoryReorderPlanner.CategoryMove): Boolean {
        actualEntities?.moveCategory(move.categoryId, move.groupId, move.beforeCategoryId) ?: return false
        return true
    }

    fun sortCategories(groupId: String, descending: Boolean): Boolean {
        actualEntities?.sortCategories(groupId, descending) ?: return false
        return true
    }

    fun moveCategoryGroup(move: CategoryReorderPlanner.GroupMove): Boolean {
        actualEntities?.moveCategoryGroup(move.groupId, move.beforeGroupId) ?: return false
        return true
    }

    /** Accounts sorted for the drag-to-reorder accounts screen. */
    fun accountsForReorder(): List<ActualAccount> =
        actualDatabase?.fetchAccounts()?.sortedWith(compareBy({ it.sortOrder }, { it.id })).orEmpty()

    /** Actual's experimental account groups, for rendering group headers on the drag-to-reorder accounts screen. */
    fun accountGroupsForReorder(): List<ActualAccountGroup> = actualDatabase?.fetchAccountGroups().orEmpty()

    fun moveAccount(move: AccountReorderPlanner.AccountMove): Boolean {
        actualEntities?.moveAccount(move.accountId, move.beforeAccountId, move.targetGroupId, move.updateGroupId) ?: return false
        return true
    }

    /** Puts the accounts in [orderedIds] in that order in the places they hold now, as one write. */
    fun reorderAccounts(orderedIds: List<String>): Boolean {
        actualEntities?.reorderAccounts(orderedIds) ?: return false
        return true
    }

    fun moveAccountGroup(move: AccountGroupReorderPlanner.GroupMove): Boolean {
        actualEntities?.moveAccountGroup(move.groupId, move.beforeGroupId) ?: return false
        return true
    }

    fun setBudgetAmount(groupName: String, categoryName: String, amountCents: Long, month: String = currentMonth()): Boolean {
        val db = actualDatabase ?: return false
        val category = db.fetchCategoryGroups().firstOrNull { it.name == groupName }
            ?.categories?.firstOrNull { it.name == categoryName } ?: return false
        actualBudgets!!.setAmount(month, category.id, amountCents)
        return true
    }

    /**
     * Actual's `copyPreviousMonth`: copies the budget rows the month before [month] has for visible
     * categories (income too in tracking budgets) into [month]. Hidden categories, and categories
     * with no row last month, are left unchanged.
     */
    fun copyPreviousMonthBudget(month: String): Boolean {
        val db = actualDatabase ?: return false
        val previousMonth = java.time.YearMonth.parse(month).minusMonths(1).toString()
        val previous = db.fetchBudgetMonth(previousMonth)
        val visible = previous.categories.map { it.categoryId } +
            if (previous.isTracking) previous.incomeCategories.map { it.categoryId } else emptyList()
        val stored = db.storedBudgetAmounts(previousMonth)
        val amounts = visible.mapNotNull { id -> stored[id]?.let { id to it } }.toMap()
        if (amounts.isEmpty()) return true
        actualBudgets!!.setAmounts(month, amounts)
        return true
    }

    /**
     * Actual's `set3MonthAvg`/`set6MonthAvg`/`set12MonthAvg` as a preview: every visible category
     * (income too in tracking budgets) budgeted to its [months]-month average. Apply it with
     * [applyBudgetTemplate].
     */
    fun averageBudgetPreview(month: String, months: Int): BudgetTemplatePreview {
        val db = actualDatabase ?: return BudgetTemplatePreview(month, emptyList(), 0, emptyList())
        val budget = db.fetchBudgetMonth(month)
        data class Row(val group: String, val id: String, val name: String, val current: Long, val income: Boolean)
        val rows = budget.categories.map { Row(it.groupName, it.categoryId, it.categoryName, it.budgetedCents, false) } +
            if (budget.isTracking) budget.incomeCategories.map { Row(it.groupName, it.categoryId, it.categoryName, it.budgetedCents, true) } else emptyList()
        val averages = categoryAverages(db, month, months, rows.associate { it.id to it.income })
        val changes = rows.mapNotNull { row ->
            val proposed = averages.getValue(row.id)
            if (proposed == row.current) null else BudgetTemplateChange(row.group, row.id, row.name, row.current, proposed)
        }
        return BudgetTemplatePreview(month, changes, rows.size - changes.size, emptyList())
    }

    /** Actual's `setNMonthAvg`: budgets one category to its [months]-month average. */
    fun setCategoryAverage(categoryId: String, month: String, months: Int): Boolean {
        val db = actualDatabase ?: return false
        val budget = db.fetchBudgetMonth(month)
        val isIncome = (budget.incomeCategories + budget.hiddenIncomeCategories).any { it.categoryId == categoryId }
        val amount = categoryAverages(db, month, months, mapOf(categoryId to isIncome)).getValue(categoryId)
        actualBudgets?.setAmount(month, categoryId, amount) ?: return false
        return true
    }

    /** Upstream `getCategoryAverage` (with the expense sign flip) for each category id → is income. */
    private fun categoryAverages(db: ActualBudgetDatabase, month: String, months: Int, categories: Map<String, Boolean>): Map<String, Long> {
        val now = java.time.YearMonth.now()
        val start = BudgetAverages.startMonth(java.time.YearMonth.parse(month), now)
        val activity = db.categoryActivity(start.minusMonths(months - 1L).toString(), start.toString())
        return categories.mapValues { (id, isIncome) ->
            val first = db.firstActivityMonth(id, start.toString())?.let(java.time.YearMonth::parse)
            val window = BudgetAverages.months(java.time.YearMonth.parse(month), months, first, now)
            BudgetAverages.budgetAmount(
                BudgetAverages.average(window.map { activity[it.toString()]?.get(id) ?: 0L }), isIncome,
            )
        }
    }

    /** Actual's `copySinglePreviousMonth`: last month's budget for one category, 0 when it had none. */
    fun copyCategoryFromPreviousMonth(categoryId: String, month: String): Boolean {
        val db = actualDatabase ?: return false
        val previous = java.time.YearMonth.parse(month).minusMonths(1).toString()
        actualBudgets?.setAmount(month, categoryId, db.storedBudgetAmounts(previous)[categoryId] ?: 0L) ?: return false
        return true
    }

    /** Actual's `copyUntilYearEnd`: this month's budget for one category, written to every later month through December. */
    fun copyCategoryToYearEnd(categoryId: String, month: String): Boolean {
        val db = actualDatabase ?: return false
        val amount = db.storedBudgetAmounts(month)[categoryId] ?: 0L
        val months = BudgetAverages.monthsUntilYearEnd(java.time.YearMonth.parse(month), db.budgetRange().endInclusive)
        actualBudgets?.setAmountInMonths(months.map(java.time.YearMonth::toString), categoryId, amount) ?: return false
        return true
    }

    /**
     * Actual's `resetIncomeCarryover`: turns off "automatically hold" for every income category in
     * [month] only. Envelope budgets only.
     */
    fun resetIncomeHold(month: String): Boolean {
        val db = actualDatabase ?: return false
        val incomeIds = db.fetchCategoryGroups().flatMap { it.categories }.filter { it.isIncome }.map { it.id }
        actualBudgets?.setCarryover(incomeIds.map { month to it }, false) ?: return false
        return true
    }

    fun setCategoryNote(categoryId: String, note: String): Boolean {
        val normalized = normalizeNote(note)
        actualEntities?.setNote(categoryId, normalized) ?: return false
        val parsed = BudgetNoteAutomationParser.parse(normalized)
        if (parsed.valid) {
            actualEntities.setCategoryNoteTarget(categoryId, BudgetAutomationDocument.encode(parsed.targets))
        }
        refreshCleanupDefinitions()
        return true
    }

    /** Account ids whose register hides reconciled transactions (Actual's synced per-account preference). */
    fun hideReconciledAccountIds(): Set<String> = actualDatabase?.fetchHideReconciledAccountIds().orEmpty()

    fun setHideReconciled(accountId: String, hide: Boolean): Boolean {
        // Actual's PWA stores this synced preference as the string "true"/"false".
        actualEntities?.setPreference(ActualBudgetDatabase.HIDE_RECONCILED_PREFERENCE_PREFIX + accountId, hide.toString())
            ?: return false
        return true
    }

    /** The synced `budget-<YYYY-MM>` note for [month], read fresh so movement lines from other clients show. */
    fun monthNote(month: String): String = actualDatabase?.fetchNote(BudgetMovementNote.noteId(month)).orEmpty()

    fun setMonthNote(month: String, note: String): Boolean {
        actualEntities?.setNote(BudgetMovementNote.noteId(month), normalizeNote(note)) ?: return false
        return true
    }

    fun setAccountNote(accountId: String, note: String): Boolean {
        actualEntities?.setNote("account-$accountId", normalizeNote(note)) ?: return false
        return true
    }

    fun setCategoryCarryover(categoryId: String, enabled: Boolean, month: String = currentMonth()): Boolean {
        val start = java.time.YearMonth.parse(month)
        val end = actualDatabase?.budgetRange()?.endInclusive ?: java.time.YearMonth.now().plusMonths(12)
        val months = generateSequence(start) { current -> current.plusMonths(1).takeIf { it <= end } }.toList()
            .ifEmpty { listOf(start) }.map(java.time.YearMonth::toString)
        actualBudgets?.setCarryover(months, categoryId, enabled) ?: return false
        return true
    }

    /** Holds part or all of [month]'s To Budget amount for next month. Envelope budgets only. */
    fun setBufferedAmount(month: String, amountCents: Long): Boolean {
        val db = actualDatabase ?: return false
        val writer = actualBudgets ?: return false
        val budget = db.fetchBudgetMonth(month)
        val toBudget = budget.toBudgetCents ?: return false
        // Actual's `holdForNextMonth` only holds while To Budget is positive, and adds to the current hold.
        if (toBudget <= 0L) return false
        writer.setBuffered(month, heldAfterHold(toBudget, budget.bufferedCents, amountCents))
        // The hold UI also runs `resetIncomeCarryover`, so a manual hold replaces any automatic one.
        resetIncomeHold(month)
        return true
    }

    /** Cancels a manual hold on [month], returning the full amount to this month's To Budget. */
    fun resetNextMonthBuffer(month: String): Boolean {
        actualBudgets?.resetBuffer(month) ?: return false
        return true
    }

    fun setCategoryTarget(categoryId: String, target: BudgetTarget?): Boolean {
        if (categoryId.isBlank()) return false
        actualEntities?.setCategoryTarget(categoryId, target?.toGoalDef()) ?: return false
        return true
    }

    fun setCategoryAutomations(categoryId: String, targets: List<BudgetTarget>): Boolean {
        if (categoryId.isBlank()) return false
        actualEntities?.setCategoryTarget(categoryId, BudgetAutomationDocument.encode(targets)) ?: return false
        return true
    }

    fun applyBudgetTemplate(preview: BudgetTemplatePreview): Boolean {
        if (preview.changes.isEmpty() && preview.goalChanges.isEmpty()) return true
        actualBudgets?.applyTemplate(
            preview.month,
            preview.changes.associate { it.categoryId to it.proposedCents },
            preview.changes.associate { it.categoryId to it.currentCents },
            preview.goalChanges.associate { it.categoryId to it.proposedCents },
            preview.goalChanges.associate { it.categoryId to it.currentCents },
            // Actual writes long_goal 1 only for #goal and null otherwise (goal-template.ts processTemplate).
            preview.goalChanges.associate { it.categoryId to (if (it.longGoal) 1 else null) },
        ) ?: return false
        return true
    }

    fun cleanupGroups(): List<CleanupGroup> = actualDatabase?.fetchCleanupGroups()?.map { CleanupGroup(it.id, it.name) } ?: emptyList()

    /** Re-reads notes-managed `#template`/`#goal` definitions before templates are previewed (#855). */
    fun refreshNoteTemplates(): Boolean {
        val db = actualDatabase ?: return false
        val writer = actualEntities ?: return false
        val plan = com.azimulkabir.actua.model.NoteTemplateRefresh.plan(
            db.fetchCategoryTemplateDefinitions().map { (id, goalDef, source) ->
                com.azimulkabir.actua.model.NoteTemplateRefresh.Category(id, goalDef, source, db.fetchNote(id))
            },
        )
        if (!plan.isEmpty) writer.refreshNoteTemplates(plan.goalDefs, plan.resets)
        return true
    }

    /**
     * Re-scans every category note for `#cleanup` directives and rewrites `cleanup_def` plus
     * `cleanup_groups` in one atomic batch, mirroring Actual's `storeNoteCleanups()`. Group
     * names are resolved case-insensitively; groups no longer referenced by any category are
     * tombstoned rather than deleted, matching upstream's `tombstoneOrphanCleanupGroups()`.
     */
    fun refreshCleanupDefinitions(): Boolean {
        val db = actualDatabase ?: return false
        val writer = actualEntities ?: return false
        val categories = db.fetchCategoryGroups().flatMap { it.categories }
        val parsedByCategory = categories.mapNotNull { cat ->
            val rows = CleanupNoteParser.parse(db.fetchNote(cat.id))
            if (rows.isEmpty()) null else cat.id to rows
        }.toMap()
        val existingGroups = db.fetchCleanupGroups(includeTombstoned = true).associateBy { it.name.lowercase() }
        val allNames = parsedByCategory.values.flatten().mapNotNull { it.groupName?.trim()?.ifBlank { null } }.distinct()
        val nameToId = mutableMapOf<String, String>()
        val groupUpserts = mutableMapOf<String, String>()
        allNames.forEach { name ->
            val key = name.lowercase()
            val existing = existingGroups[key]
            val id = existing?.id ?: java.util.UUID.randomUUID().toString()
            nameToId[key] = id
            if (existing == null || existing.tombstone) groupUpserts[id] = name
        }
        val cleanupDefs = categories.associate { cat ->
            val rows = parsedByCategory[cat.id]
            val targets = rows?.mapNotNull { row ->
                val groupId = row.groupName?.let { nameToId[it.trim().lowercase()] }
                if (row.role == CleanupTarget.Role.OVERSPEND && groupId == null) null
                else CleanupTarget(row.role, groupId, row.weight)
            }.orEmpty()
            cat.id to CleanupTarget.encode(targets)
        }
        val referencedGroupIds = cleanupDefs.values.flatMap { raw -> CleanupTarget.decode(raw).targets.mapNotNull(CleanupTarget::groupId) }.toSet()
        val orphanGroupIds = existingGroups.values.filterNot { it.tombstone }.map { it.id }.toSet() - referencedGroupIds
        val changedDefs = cleanupDefs.filter { (id, raw) -> raw != categories.first { it.id == id }.cleanupDef }
        if (changedDefs.isEmpty() && groupUpserts.isEmpty() && orphanGroupIds.isEmpty()) return true
        writer.refreshCleanupDefinitions(changedDefs, groupUpserts, orphanGroupIds)
        return true
    }

    /** Read-only dry run for Actual's month-end cleanup source/sink groups. */
    fun previewCleanup(month: String = currentMonth()): CleanupPreview {
        val toBudget = budgetOverview(month).toBudgetCents ?: return CleanupPreview(month)
        val groups = budgetGroups(month)
        val cleanupGroupNames = actualDatabase?.fetchCleanupGroups()?.associate { it.id to it.name } ?: emptyMap()
        return CleanupTemplatePlanner.preview(groups, cleanupGroupNames, month, toBudget)
    }

    /** Applies a confirmed [CleanupPreview] as one synchronized CRDT/database batch. */
    fun applyCleanup(preview: CleanupPreview): Boolean {
        if (preview.isUpToDate) return true
        actualBudgets?.applyTemplate(
            preview.month,
            preview.changes.associate { it.categoryId to it.proposedCents },
            preview.changes.associate { it.categoryId to it.currentCents },
            preview.goalChanges.associate { it.categoryId to it.proposedCents },
            preview.goalChanges.associate { it.categoryId to it.currentCents },
            // Actual's cleanup writes long_goal 0 for global sources (cleanup-template.ts).
            preview.goalChanges.associate { it.categoryId to 0 },
        ) ?: return false
        return true
    }

    /**
     * Which Actual budget action a move is, which decides its month note: `transferCategory` and
     * `coverOverspending` note every move out of a category and every cover of an overspent category;
     * `transferAvailable` (To Budget into a category) adds none; `coverOverbudgeted` notes the
     * category → "Overbudgeted".
     */
    enum class BudgetMoveKind { TRANSFER, FROM_TO_BUDGET, COVER_OVERBUDGETED }

    fun transferBudget(fromGroup: String?, fromCategory: String?, toGroup: String?, toCategory: String?,
        amountCents: Long, month: String = currentMonth(), kind: BudgetMoveKind = BudgetMoveKind.TRANSFER): Boolean {
        val db = actualDatabase ?: return false
        val groups = db.fetchCategoryGroups()
        val from = if (fromGroup == null || fromCategory == null) null else
            groups.firstOrNull { it.name == fromGroup }?.categories?.firstOrNull { it.name == fromCategory } ?: return false
        val to = if (toGroup == null || toCategory == null) null else
            groups.firstOrNull { it.name == toGroup }?.categories?.firstOrNull { it.name == toCategory } ?: return false
        val noteEnds: Pair<String, String>? = when (kind) {
            BudgetMoveKind.FROM_TO_BUDGET -> null
            BudgetMoveKind.COVER_OVERBUDGETED -> from?.let { it.name to BudgetMovementNote.OVERBUDGETED }
            BudgetMoveKind.TRANSFER -> when {
                from != null -> from.name to (to?.name ?: BudgetMovementNote.TO_BUDGET)
                to != null && targetIsOverspent(db, month, to.id) -> BudgetMovementNote.TO_BUDGET to to.name
                else -> null
            }
        }
        val noteLine = noteEnds?.let { (fromName, toName) ->
            BudgetMovementNote.line(amountCents, fromName, toName, db.defaultCurrencyCode(), java.time.LocalDate.now())
        }
        actualBudgets!!.transfer(month, from?.id, to?.id, amountCents, noteLine)
        return true
    }

    /** A move from To Budget into an overspent category is Actual's `coverOverspending`. */
    private fun targetIsOverspent(db: ActualBudgetDatabase, month: String, categoryId: String): Boolean {
        val budget = db.fetchBudgetMonth(month)
        return (budget.categories + budget.hiddenCategories).firstOrNull { it.categoryId == categoryId }
            ?.let { it.availableCents < 0 } == true
    }

    fun setTransactionCleared(id: String, cleared: Boolean): Boolean {
        val transaction = actualDatabase?.fetchTransaction(id) ?: return false
        actualWriter!!.setCleared(transaction, cleared)
        return true
    }

    fun unlockTransaction(id: String): Boolean {
        val transaction = actualDatabase?.fetchTransactionRow(id) ?: return false
        actualWriter!!.unlockTransaction(transaction)
        return true
    }

    fun reconcileAccount(accountId: String): Boolean {
        val writer = actualWriter ?: return false
        writer.reconcileClearedTransactions(accountId, reconciledAt = System.currentTimeMillis())
        return true
    }

    fun createReconciliationAdjustment(accountId: String, amountCents: Long): Boolean {
        require(amountCents != 0L) { "The balances already match" }
        val db = actualDatabase ?: return false
        val writer = actualWriter ?: return false
        require(db.fetchAccounts().any { it.id == accountId && !it.closed }) { "That account is unavailable" }
        writer.createReconciliationAdjustment(accountId, amountCents, DayDate.today().yyyymmdd)
        return true
    }

    internal fun deleteTransactionsWithUndo(ids: Collection<String>) =
        actualWriter?.deleteWithUndo(ids)

    internal fun undoTransactionDeletion(deleted: ActualTransactionWriter.DeletedTransactions): Boolean =
        actualWriter?.undoDeletion(deleted) == true

    internal fun finalizeTransactionDeletion(deleted: ActualTransactionWriter.DeletedTransactions) {
        // A sync may already have restored a row. Keep its attachment in that case.
        try {
            withRetainedAccess {
                val database = actualDatabase ?: return@withRetainedAccess
                database.atomically {
                    forgetReceiptPhotos(deleted.tombstoneIds.filterNot(database::hasLiveTransactionRow))
                }
            }
        } catch (_: CancellationException) {
            // A closed budget may have been replaced. Leave its files alone.
        }
    }

    private val receiptPhotos = ReceiptPhotoStore(appContext)

    /** The kept receipt photo of [transactionId] in the open budget, if there is one here (private storage or the chosen folder). */
    fun receiptPhoto(transactionId: String): ReceiptPhoto? =
        activeMetadata?.id?.let { receiptPhotos.photo(it, transactionId) }

    /**
     * Keeps [pending] (a compressed copy made by a scan) as the receipt photo of [transactionId], in the chosen
     * receipt photo folder if there is one and it works, otherwise in private storage.
     */
    fun keepReceiptPhoto(transactionId: String, pending: java.io.File): ReceiptKeepResult =
        activeMetadata?.id?.let { receiptPhotos.keepPreferred(it, transactionId, pending) } ?: ReceiptKeepResult.FAILED

    /** Removes the kept receipt photo of [transactionId]; the transaction itself is not changed. */
    fun deleteReceiptPhoto(transactionId: String) = forgetReceiptPhotos(listOf(transactionId))

    /** A deleted transaction takes its photo with it. The photo is local only, so nothing is synced. */
    private fun forgetReceiptPhotos(transactionIds: Collection<String>) {
        activeMetadata?.id?.let { receiptPhotos.delete(it, transactionIds) }
    }

    /**
     * Merge two transactions, in selection order, into one (Actual's `transactions-merge`). A receipt photo
     * kept with the dropped transaction moves to the kept one, unless that already has its own.
     */
    fun mergeTransactions(firstId: String, secondId: String): Boolean {
        val writer = actualWriter ?: return false
        val keptId = writer.mergeTransactions(firstId, secondId)
        val droppedId = if (keptId == firstId) secondId else firstId
        activeMetadata?.id?.let { budgetId -> runCatching { receiptPhotos.move(budgetId, droppedId, keptId) } }
        return true
    }

    private fun isBrazilian(): Boolean = BudgetDisplayFormats.isBrazilian(appContext.withAppLanguage().resources.configuration.locales[0])

    /** Groschen only: Portuguese names for the budget's untouched English defaults; empty when there is nothing to offer. */
    fun brazilianCategoryPlan(): List<com.azimulkabir.actua.data.budget.BrazilianCategories.Change> {
        val db = actualDatabase ?: return emptyList()
        return if (isBrazilian()) com.azimulkabir.actua.data.budget.BrazilianCategories.plan(db.fetchCategoryGroups()) else emptyList()
    }

    fun useBrazilianCategories(): Boolean {
        val entities = actualEntities ?: return false
        val changes = brazilianCategoryPlan()
        entities.useBrazilianCategories(changes)
        return changes.isNotEmpty()
    }

    /**
     * Groschen only: uncategorized movements grouped by party with a proposed category. [month] (`YYYY-MM`) limits
     * them; what the user did before is learned from every month. Nothing is written. Blocking.
     */
    fun categoryReview(month: String? = null): CategoryReview {
        val db = actualDatabase ?: return CategoryReview()
        val accounts = db.fetchAccounts()
        val names = accounts.associate { it.id to it.name }
        val offBudget = accounts.filter { it.offBudget }.mapTo(HashSet()) { it.id }
        val rows = db.fetchTransactions(limit = Int.MAX_VALUE).filter { !it.isParent && it.transferId == null && !it.startingBalance && it.accountId !in offBudget }
        val snapshots = bankSnapshots()
        val types = accounts.associate { it.id to it.type }
        val links = db.fetchBankSyncAccounts().associateBy { it.id }
        fun partyKey(row: ActualTransaction): String? = links[row.accountId]?.takeIf { row.rawSyncedData != null }
            ?.let { BankPanels.read(row, accountKind(it, snapshots[it.id], types[it.id]) == SnapshotKind.CARD, institutionOf(it, snapshots[it.id])).partyKey } ?: row.payeeId?.let { "payee:$it" }
        val groups = db.fetchCategoryGroups()
        val rules = db.fetchRules()
        val context = db.ruleContext()
        val prefix = month?.replace("-", "")
        val open = rows.filter { it.categoryId == null && (prefix == null || it.date.toString().startsWith(prefix)) }
        val shown = toTransactions(db, open, names, offBudget).associateBy { it.id }
        return CategoryReview(
            groups = CategoryAssistant.propose(
                rows = open.mapNotNull { row ->
                    val item = shown.getValue(row.id)
                    // Money that only changed place never needs a category.
                    if (item.isCofrinhoStatement || com.azimulkabir.actua.data.finance.MoneyClassifier.onlyMoved(null, item.bankKind)) return@mapNotNull null
                    AssistantRow(
                        row.id, row.date, row.amountCents, com.azimulkabir.actua.util.PrivacyText.title(row.payeeName ?: row.importedPayee.orEmpty(), row.notes),
                        partyKey(row), BankCategories.fromRaw(row.rawSyncedData), item.bankKind,
                        ruleCategoryId = if (rules.isEmpty()) null else runCatching {
                            com.azimulkabir.actua.data.rules.RulesEngine.apply(row, rules, context) { java.util.UUID.randomUUID().toString() }.transaction.categoryId
                        }.getOrNull(),
                    )
                },
                categories = groups.filter { !it.hidden }.flatMap { it.categories }.filter { !it.hidden }.map { AssistantCategory(it.id, it.name, it.isIncome) },
                map = savedBankCategoryMap(db),
                learned = rows.mapNotNull { row -> row.categoryId?.let { category -> partyKey(row)?.let { LearnedRow(it, category, row.amountCents > 0) } } },
            ),
            categories = groups.filter { !it.hidden }.flatMap { group -> group.categories.filter { !it.hidden }.map { AssistantCategory(it.id, it.name, it.isIncome) } },
        )
    }

    /** Gives each uncategorized row its reviewed category; returns how many were written. */
    fun applyCategories(changes: Map<String, String>): Int = actualWriter?.setCategories(changes) ?: 0

    /** Takes a reviewed batch back, leaving alone what changed since. */
    fun undoCategories(changes: Map<String, String>): Int = actualWriter?.undoCategories(changes) ?: 0

    /** Groschen only: the Pluggy categories seen in this budget and the budget categories to map them to. */
    fun bankCategoriesState(): BankCategoriesState {
        val db = actualDatabase ?: return BankCategoriesState(emptyList(), emptyList())
        val budget = db.fetchCategoryGroups().flatMap { group -> group.categories }
            .filter { !it.hidden }.map { it.id to it.name }
        val rows = db.fetchPluggyRawRows()
        val saved = savedBankCategoryMap(db)
        val operations = pluggyOperations(db)
        return BankCategoriesState(
            BankCategoryScreenData.rows(rows.map { it.rawSyncedData }, saved, budget) +
                BankCategoryScreenData.operationRows(rows.mapNotNull(operations), saved),
            budget,
        )
    }

    /** Reads the kind of operation of a Pluggy row, or null when nothing in it says. */
    private fun pluggyOperations(db: ActualBudgetDatabase): (ActualTransaction) -> com.azimulkabir.actua.data.bank.institution.OperationKind? {
        val kinds = bankKinds(db)
        return kinds::of
    }

    private fun savedBankCategoryMap(db: ActualBudgetDatabase): Map<String, String> =
        BankCategoryMap.parse(db.fetchPreferences(listOf(BankCategoryMap.PREFERENCE_ID))[BankCategoryMap.PREFERENCE_ID])

    /** Saves the Pluggy → budget category map (a synced preference Actual ignores). */
    fun saveBankCategoryMap(map: Map<String, String>): Boolean {
        val entities = actualEntities ?: return false
        entities.setPreference(BankCategoryMap.PREFERENCE_ID, BankCategoryMap.serialize(map))
        return true
    }

    private fun bankCategoryChanges(map: Map<String, String>): Map<String, String> {
        val db = actualDatabase ?: return emptyMap()
        val accounts = db.fetchAccounts().associateBy { it.id }
        val sources = db.fetchBankSyncAccounts().associate { it.id to it.source }
        val operations = pluggyOperations(db)
        val rows = db.fetchPluggyRawRows().map {
            ApplyRow(it.id, sources[it.accountId], accounts[it.accountId]?.offBudget == true, it.categoryId, it.transferId,
                it.isParent, it.parentId, it.rawSyncedData, operations(it))
        }
        return BankCategoryScreenData.applyCandidates(rows, map, db.fetchLiveCategoryIds())
    }

    /** How many stored rows "Aplicar às transações sem categoria" would categorize with [map]. */
    fun bankCategoryApplyCount(map: Map<String, String>): Int = bankCategoryChanges(map).size

    /** Categorizes the stored uncategorized Pluggy rows with [map]; returns the rows written. */
    fun applyBankCategories(map: Map<String, String>): Int {
        val writer = actualWriter ?: return 0
        return writer.setCategories(bankCategoryChanges(map))
    }

    /** Link two existing transactions in different accounts as a transfer (Actual's "Make transfer"). */
    fun linkAsTransfer(firstId: String, secondId: String): Boolean {
        val writer = actualWriter ?: return false
        writer.linkAsTransfer(firstId, secondId)
        return true
    }

    fun linkScheduleTransactions(scheduleId: String, transactionIds: Collection<String>): Int {
        val db = actualDatabase ?: return 0
        val writer = actualWriter ?: return 0
        require(db.fetchScheduleSummaries().any { it.id == scheduleId }) { "That schedule no longer exists" }
        var count = 0
        for (id in transactionIds) {
            val transaction = db.fetchTransaction(id) ?: continue
            writer.setScheduleLink(transaction, scheduleId)
            count++
        }
        return count
    }

    fun unlinkScheduleFromTransactions(transactionIds: Collection<String>): Int {
        val db = actualDatabase ?: return 0
        val writer = actualWriter ?: return 0
        var count = 0
        for (id in transactionIds) {
            val transaction = db.fetchTransaction(id) ?: continue
            if (transaction.scheduleId == null) continue
            writer.setScheduleLink(transaction, null)
            count++
        }
        return count
    }

    private fun parseDate(value: String): Int {
        value.filter(Char::isDigit).toIntOrNull()?.takeIf { it in 19000101..29991231 }?.let { return it }
        error("Enter a valid date as YYYY-MM-DD")
    }

    private fun centsToDisplayUnits(cents: Long): Int =
        (cents / 100L).coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt()

    private fun normalizeNote(note: String): String = if (note.isBlank()) "" else note

    private fun currentMonth(): String = java.text.SimpleDateFormat("yyyy-MM", java.util.Locale.US)
        .format(java.util.Date())

    private fun dateMonth(date: Int): String = formatIsoMonth(date / 10_000, date / 100 % 100)
}
