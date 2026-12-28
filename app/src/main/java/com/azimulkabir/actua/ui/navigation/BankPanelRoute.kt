package com.azimulkabir.actua.ui.navigation

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.azimulkabir.actua.BuildConfig
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.ActuaRepository
import com.azimulkabir.actua.data.bank.institution.BankPanel
import com.azimulkabir.actua.data.bank.institution.BankSyncProgress
import com.azimulkabir.actua.data.bank.institution.CdiClient
import com.azimulkabir.actua.data.bank.institution.DiagnosticsExport
import com.azimulkabir.actua.data.bank.institution.DiagnosticsFile
import com.azimulkabir.actua.data.bank.institution.DiagnosticsReport
import com.azimulkabir.actua.data.bank.institution.Institutions
import com.azimulkabir.actua.data.bank.institution.SyncRun
import com.azimulkabir.actua.data.bank.pluggy.PluggyCredentialsRejected
import com.azimulkabir.actua.data.bank.pluggy.PluggyDailySync
import com.azimulkabir.actua.data.diagnostics.DiagnosticsLog
import com.azimulkabir.actua.data.sync.ActualSyncRunner
import com.azimulkabir.actua.model.Account
import com.azimulkabir.actua.model.CreditCardCycle
import com.azimulkabir.actua.ui.bankpanel.BankDiagnosticsScreen
import com.azimulkabir.actua.ui.bankpanel.BankPanelActions
import com.azimulkabir.actua.ui.bankpanel.BankPanelScreen
import com.azimulkabir.actua.ui.bankpanel.DiagnosticsDivergence
import com.azimulkabir.actua.ui.bankpanel.DiagnosticsState
import com.azimulkabir.actua.ui.bankpanel.PanelPotRules
import com.azimulkabir.actua.ui.transactions.bankBalanceDifference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.azimulkabir.actua.data.home.NonWorkingDays
import com.azimulkabir.actua.ui.bankpanel.BankReviewCard
import com.azimulkabir.actua.ui.bankpanel.BankReviewEvidence
import com.azimulkabir.actua.ui.bankpanel.bankReviewEvidence
import com.azimulkabir.actua.ui.bankpanel.nextBankReview
import java.time.Instant
import java.time.LocalDate
import java.io.IOException

/** Whether opening [account] shows its bank's panel. A cofrinho opens its own register from there. */
internal fun hasBankPanel(account: Account): Boolean =
    !account.closed && !account.isCofrinho && Institutions.byId(account.institutionId)?.hasPanel == true

private class BankReviewLoad(val next: String?)

private class PanelLoad(val panel: BankPanel?, val rules: PanelPotRules)

/** The bank's panel, kept out of AppNavigation's destination lambda (JVM method size). */
@Composable
internal fun BankPanelRoute(
    modifier: Modifier,
    repository: ActuaRepository,
    dataVersion: Int,
    accountId: String?,
    today: LocalDate,
    nonWorkingDays: NonWorkingDays,
    onOpenForecastReview: (String?) -> Unit,
    hideDecimals: Boolean,
    onChanged: () -> Unit,
    onMessage: (String) -> Unit,
    onOpenRegister: (accountId: String) -> Unit,
    onEditTransaction: (transactionId: String) -> Unit,
    onDiagnostics: () -> Unit,
    onBack: () -> Unit,
    mutate: (label: Int, action: () -> Boolean) -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val progress by BankSyncProgress.current.collectAsState()
    var refreshing by remember { mutableStateOf(false) }
    val failed = stringResource(R.string.pluggy_unreachable)
    val loaded = rememberLoaded(repository, dataVersion, today, initial = PanelLoad(null, PanelPotRules()), selectionKey = accountId) {
        PanelLoad(accountId?.let { repository.bankPanel(it, today) }, PanelPotRules(repository.potRules(), repository.cofrinhoKeywords()))
    }
    // BankPanel scopes its accounts by budget, institution and Pluggy source. Use the actual opened
    // member: panel.main may be a different checking account when the user opened a card.
    val member = loaded.panel?.accounts?.singleOrNull { it.id == accountId }
    val evidence = bankReviewEvidence(member?.snapshot, Instant.now())
    val sourceKey = Triple(accountId, member?.snapshot?.productScope, loaded.panel?.profileNumber)
    var reviewRequested by remember(repository, sourceKey) { mutableStateOf(false) }
    val review = rememberLoaded<BankReviewLoad?>(repository, initial = null,
        selectionKey = listOf(sourceKey, loaded, today, dataVersion, nonWorkingDays, evidence),
        enabled = reviewRequested && member != null && evidence == BankReviewEvidence.DATED) {
        // Reading the consolidated forecast is expensive; only do it on request and off the UI thread.
        val selected = member ?: return@rememberLoaded BankReviewLoad(null)
        val id = selected.id
        val rows = loaded.panel.rows.asSequence().filter { it.transaction.accountId == id }.map { it.id }.toHashSet()
        val forecast = if (rows.isEmpty()) null else repository.dailyForecast(today, nonWorkingDays)
        BankReviewLoad(nextBankReview(id, bankReviewEvidence(selected.snapshot, Instant.now()), rows, forecast))
    }
    fun refresh() {
        val ids = loaded.panel?.accounts?.mapTo(HashSet()) { it.id } ?: return
        refreshing = true
        scope.launch {
            try {
                val result = repository.withBackgroundOperation { repository.syncBanks(onlyAccountIds = ids, liveBalances = true) }
                onChanged()
                onMessage(result.summary)
                withContext(Dispatchers.IO) { ActualSyncRunner.run(context, trigger = "Bank panel") }
                onChanged()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                DiagnosticsLog.actionFailed("Bank panel refresh", error)
                onMessage(error.message?.takeIf(String::isNotBlank) ?: failed)
            } finally {
                refreshing = false
            }
        }
    }
    val save = R.string.panel_saving
    BankPanelScreen(
        panel = loaded.panel, rules = loaded.rules, progress = progress, refreshing = refreshing, hideDecimals = hideDecimals, modifier = modifier,
        actions = BankPanelActions(
            onBack = onBack, onRefresh = ::refresh, onOpenRegister = onOpenRegister, onEditTransaction = onEditTransaction, onDiagnostics = onDiagnostics,
            paymentReview = {
                BankReviewCard(evidence, reviewRequested,
                    loading = reviewRequested && evidence == BankReviewEvidence.DATED && review == null,
                    next = review?.next, onCheck = { reviewRequested = true }, onOpen = onOpenForecastReview)
            },
            onSavePot = { pot -> mutate(save) { repository.savePotSettings(pot) } },
            onDeletePot = { key -> mutate(save) { repository.deleteLocalPot(key) } },
            onSaveRules = { id, rules -> mutate(save) { repository.savePotRules(id, rules) } },
            onAssignRow = { id, answer, text, remember -> mutate(save) { repository.assignPotRow(id, answer, text, remember) } },
            onAnswerRefund = { refund, purchase -> mutate(save) { repository.answerRefund(refund, purchase) } },
            onInvestedChoice = { id, relation -> mutate(save) { repository.setInvestedRelation(id, relation) } },
            onAdjust = { id, cents -> mutate(R.string.navigation_creating_reconciliation_adjustment) { repository.createReconciliationAdjustment(id, cents) } },
            onUseCardData = { id, close, due, limit ->
                mutate(save) { repository.setCreditCard(id, close, CreditCardCycle.PaymentDue.DayOfMonth(due), limit) }
            },
            onReservedChoice = { id, relation -> mutate(save) { repository.setReservedRelation(id, relation) } },
            onAssignRows = { answers -> mutate(save) { repository.assignPotRows(answers) } },
            onOperationKind = { id, kind -> mutate(save) { repository.setOperationKind(id, kind) } },
            onLoanPayment = { key, row -> mutate(save) { repository.answerLoanPayment(key, row) } },
            onCategorize = { rows, category -> mutate(save) { repository.categorizeRows(rows, category) } },
            fetchCdi = { withContext(Dispatchers.IO) { try { CdiClient().latest() } catch (_: IOException) { null } } },
        ),
    )
}

private class DiagnosticsLoad(val history: List<SyncRun>, val interval: Int)

/** The connection diagnostics and its export. */
@Composable
internal fun BankDiagnosticsRoute(
    modifier: Modifier,
    repository: ActuaRepository,
    dataVersion: Int,
    accounts: List<Account>,
    hideDecimals: Boolean,
    onMessage: (String) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var running by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf<DiagnosticsReport?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }
    var version by remember { mutableIntStateOf(0) }
    val rejected = stringResource(R.string.pluggy_credentials_rejected)
    val unreachable = stringResource(R.string.pluggy_unreachable)
    val saved = stringResource(R.string.panel_saved_file)
    val saveFailed = stringResource(R.string.panel_save_failed)
    val loaded = rememberLoaded(repository, dataVersion, version, initial = DiagnosticsLoad(emptyList(), PluggyDailySync.DEFAULT_HOURS)) {
        DiagnosticsLoad(repository.syncHistory(), PluggyDailySync.intervalHours(context))
    }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        val current = report ?: return@rememberLauncherForActivityResult
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    val text = DiagnosticsExport.toJson(current, BuildConfig.VERSION_NAME).toString(2)
                    context.contentResolver.openOutputStream(uri, "w")!!.bufferedWriter(Charsets.UTF_8).use { it.write(text) }
                    true
                } catch (error: IOException) {
                    DiagnosticsLog.actionFailed("Export bank diagnostics", error)
                    false
                }
            }
            onMessage(if (ok) saved else saveFailed)
        }
    }
    var changes by remember { mutableStateOf<List<DiagnosticsFile.Change>?>(null) }
    val notDiagnostics = stringResource(R.string.diag_compare_bad)
    val compare = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        val current = report ?: return@rememberLauncherForActivityResult
        if (uri != null) scope.launch {
            val older = withContext(Dispatchers.IO) {
                try {
                    // A diagnostics file is a few kilobytes; anything much larger is something else.
                    context.contentResolver.openInputStream(uri)?.reader(Charsets.UTF_8)?.use { input ->
                        val text = StringBuilder()
                        val part = CharArray(8_192)
                        while (text.length < 1_000_000) { val read = input.read(part); if (read < 0) break; text.appendRange(part, 0, read) }
                        DiagnosticsFile.parse(text.toString())
                    }
                } catch (_: IOException) { null }
            }
            val now = DiagnosticsFile.parse(DiagnosticsExport.toJson(current, BuildConfig.VERSION_NAME).toString())
            if (older == null || now == null) onMessage(notDiagnostics) else changes = older.changesTo(now)
        }
    }
    BankDiagnosticsScreen(
        state = DiagnosticsState(
            configured = repository.pluggyOnDevice() && repository.pluggyStoredOnDevice, running = running, report = report, problem = problem,
            history = loaded.history, accountNames = accounts.associate { it.id to it.name },
            divergences = accounts.filter { it.bankSyncSource == "pluggyai" }.mapNotNull { account ->
                bankBalanceDifference(account)?.let { DiagnosticsDivergence(account.name, it) }
            },
            intervalHours = loaded.interval, changes = changes,
        ),
        hideDecimals = hideDecimals,
        onRun = {
            running = true; problem = null; changes = null
            scope.launch {
                try {
                    report = withContext(Dispatchers.IO) { repository.bankDiagnostics() }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: PluggyCredentialsRejected) {
                    problem = rejected
                } catch (error: Exception) {
                    DiagnosticsLog.actionFailed("Bank diagnostics", error)
                    problem = unreachable
                } finally {
                    running = false
                }
            }
        },
        onExport = { export.launch("groschen-diagnostico.json") },
        onIntervalChange = { hours -> PluggyDailySync.setIntervalHours(context, hours); version += 1 },
        onBack = onBack,
        modifier = modifier,
        onCompare = { compare.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
    )
}
