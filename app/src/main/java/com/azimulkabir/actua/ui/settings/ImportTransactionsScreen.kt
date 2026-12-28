package com.azimulkabir.actua.ui.settings

import android.Manifest
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.PersistableBundle
import android.content.Intent
import android.provider.OpenableColumns
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.azimulkabir.actua.ui.navigation.floatingBarClearance
import com.azimulkabir.actua.data.notifications.CapturedTransactionNotifications
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.schedules.formatIsoDay
import com.azimulkabir.actua.data.budget.ActiveBudgetStore
import com.azimulkabir.actua.data.importing.accountForImportHint
import com.azimulkabir.actua.data.importing.importAccountMemoryKey
import com.azimulkabir.actua.data.importing.prefilledImportAccount
import com.azimulkabir.actua.data.importing.AutomationIntent
import com.azimulkabir.actua.data.importing.CsvTransactionCandidateSource
import com.azimulkabir.actua.data.importing.ImportCandidate
import com.azimulkabir.actua.data.importing.ImportGroup
import com.azimulkabir.actua.data.importing.ReviewedCandidate
import com.azimulkabir.actua.data.importing.groupImportRows
import com.azimulkabir.actua.data.importing.ImportColumnMapping
import com.azimulkabir.actua.data.importing.ImportColumnRole
import com.azimulkabir.actua.data.importing.checkedReviewMatches
import com.azimulkabir.actua.data.importing.repeatedReviewIndexes
import com.azimulkabir.actua.data.importing.ReviewSubmission
import com.azimulkabir.actua.data.importing.ImportMatch
import com.azimulkabir.actua.data.importing.ImportHistoryEntry
import com.azimulkabir.actua.data.importing.ImportPreferences
import com.azimulkabir.actua.data.importing.ImportProblem
import com.azimulkabir.actua.data.importing.ImportProblemCode
import com.azimulkabir.actua.data.importing.ImportStatementException
import com.azimulkabir.actua.data.importing.ImportTable
import com.azimulkabir.actua.data.importing.ImportConfidence
import com.azimulkabir.actua.data.importing.FinancialMessageParser
import com.azimulkabir.actua.data.importing.NotificationImportPreferences
import com.azimulkabir.actua.data.importing.FinancialMessageProfile
import com.azimulkabir.actua.data.importing.StatementFormat
import com.azimulkabir.actua.data.importing.StatementAiAttachment
import com.azimulkabir.actua.data.importing.StatementDocumentReader
import com.azimulkabir.actua.data.importing.StatementReadResult
import com.azimulkabir.actua.data.receipts.ReceiptAiConfig
import com.azimulkabir.actua.data.receipts.ReceiptAiCost
import com.azimulkabir.actua.data.receipts.ReceiptAiProvider
import com.azimulkabir.actua.data.security.CredentialStore
import com.azimulkabir.actua.data.importing.StatementFormatDetector
import com.azimulkabir.actua.model.Account
import com.azimulkabir.actua.ui.components.ActuaScreenHeader
import com.azimulkabir.actua.util.suspendRunCatching
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.time.LocalDate
import com.azimulkabir.actua.ui.components.ActuaCardDivider
import com.azimulkabir.actua.ui.components.ActuaFormCard
import com.azimulkabir.actua.ui.components.ActuaFormRow
import com.azimulkabir.actua.ui.components.ActuaFormTextField
import com.azimulkabir.actua.ui.components.ActuaGroupLabel
import com.azimulkabir.actua.ui.components.ActuaMenuRow
import com.azimulkabir.actua.ui.components.ActuaPrimaryActionBar
import com.azimulkabir.actua.ui.components.ActuaSecondaryButton
import com.azimulkabir.actua.ui.theme.Spacing
import com.azimulkabir.actua.data.budget.ActiveTagRepository
import com.azimulkabir.actua.ui.transactions.PickerTextField
import com.azimulkabir.actua.ui.transactions.TRANSFER_PAYEE_PREFIX
import com.azimulkabir.actua.ui.transactions.TagAutocompleteField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PersonOff
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height

/** The selected statement document could not be opened at all; localized at display. */
private class SelectedStatementUnreadableException : Exception()
private class UnsupportedStatementTypeException : Exception()

/** Statements above the size limit are refused before parsing; localized at display. */
private class StatementTooLargeException : Exception()

private data class StatementAiOffer(
    val name: String,
    val attachment: StatementAiAttachment,
    val pageCount: Int,
    val config: ReceiptAiConfig,
    val endpoint: String,
)

private data class LoadedStatement(
    val name: String,
    val format: StatementFormat,
    val result: StatementReadResult,
    val aiOffer: StatementAiOffer?,
    val tooManyPages: Boolean,
)

private data class ReviewRow(
    val sourceRow: Int,
    val date: String,
    val payee: String,
    val amount: String,
    val notes: String,
    val reference: String?,
    val selected: Boolean,
    val confidence: ImportConfidence = ImportConfidence.HIGH,
    val sourceLabel: String = "Statement",
    /** Add the row even though it matches an existing transaction (Actual's `forceAddTransaction`). */
    val forceMatchId: String? = null,
    /** This row's own account when queued rows are reviewed (#1037); null until one is chosen. */
    val accountId: String? = null,
    val accountHint: String? = null,
    /** The captured row's queue id, so its notification can be dismissed once handled (#1046). */
    val queueId: String? = null,
    val captureBudgetId: String? = null,
    val keepPayeeCase: Boolean = false,
    val financialId: String? = null,
    /** The category picked in the review; null leaves the row uncategorized for the rules. */
    val categoryId: String? = null,
)

@Composable
fun ImportTransactionsScreen(
    accounts: List<Account>,
    /** For an account and candidates, the existing transaction each would update (null: added). Blocking. */
    findMatches: (String, List<ImportCandidate>) -> List<ImportMatch?>,
    /**
     * The reviewed candidates grouped by account, whether to mark them cleared, and a callback once
     * the atomic write finishes (true on success, false on failure). Callback is on the main thread.
     */
    onImport: (List<ImportGroup>, Boolean, complete: (Boolean) -> Unit) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    initialSharedText: String? = null,
    onSharedTextConsumed: () -> Unit = {},
    /** A statement another app shared or opened with Actua (#1333); reviewed like a picked file. */
    initialSharedFile: Uri? = null,
    onSharedFileConsumed: () -> Unit = {},
    /**
     * Shows only the capture review queue on its own page (#1050), opened from the Accounts tab, a
     * captured-transaction notification (#1046) or [onOpenCapturedReview].
     */
    capturedReviewOnly: Boolean = false,
    onOpenCapturedReview: () -> Unit = {},
    /** Category choices (label to id) offered on captured rows (#2089). */
    categories: List<Pair<String, String>> = emptyList(),
    /** Existing payee names offered in the review's payee picker; typing a new name still works. */
    payeeOptions: List<String> = emptyList(),
) {
    val context = LocalContext.current
    val tagRepository = remember { ActiveTagRepository(context) }
    var tagVersion by remember { mutableStateOf(0L) }
    val availableTags = remember(tagVersion) { tagRepository.tags(tagVersion) }
    val distinctPayeeOptions = remember(payeeOptions) { payeeOptions.distinct().filterNot { it.startsWith(TRANSFER_PAYEE_PREFIX) } }
    // Configuration-aware resource access; re-captured on every recomposition (#424 pattern).
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val rows = remember { mutableStateListOf<ReviewRow>() }
    val submission = remember { ReviewSubmission() }
    var submitting by remember { mutableStateOf(false) }
    val openAccounts = accounts.filterNot(Account::closed)
    var pickedAccountId by rememberSaveable { mutableStateOf<String?>(null) }
    var hintedAccountId by remember { mutableStateOf<String?>(null) }
    // Never choose the first of several accounts just because of its position in the list.
    val account = openAccounts.firstOrNull { it.id == pickedAccountId }
        ?: openAccounts.firstOrNull { it.id == hintedAccountId }
        ?: openAccounts.singleOrNull()
    var problems by remember { mutableStateOf<List<ImportProblem>>(emptyList()) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val credentials = remember(context) { CredentialStore(context) }
    val localNetwork = rememberLocalNetworkGate()
    var statementJob by remember { mutableStateOf<Job?>(null) }
    var aiOffer by remember { mutableStateOf<StatementAiOffer?>(null) }
    var aiConsent by remember { mutableStateOf<StatementAiOffer?>(null) }
    var aiProgress by remember { mutableStateOf<Int?>(null) }

    fun cancelStatementRead() {
        statementJob?.cancel()
        aiConsent = null
        aiOffer = null
    }
    val importPreferences = remember { ImportPreferences(context) }
    var table by remember { mutableStateOf<ImportTable?>(null) }
    var mapping by remember { mutableStateOf<ImportColumnMapping?>(null) }
    var sourceName by remember { mutableStateOf("") }
    var sourceFormat by remember { mutableStateOf(StatementFormat.CSV) }
    var profileName by remember { mutableStateOf("") }
    var history by remember { mutableStateOf(importPreferences.history()) }
    var profileMenu by remember { mutableStateOf(false) }
    val notificationPreferences = remember { NotificationImportPreferences(context) }
    val budgetId = remember { ActiveBudgetStore(context).budgetId ?: "no-budget" }
    // Actual's "Clear transactions on import" (#1008), remembered per budget (#1529).
    var markCleared by rememberSaveable { mutableStateOf(notificationPreferences.markCleared(budgetId)) }
    var captureEnabled by remember { mutableStateOf(notificationPreferences.enabled) }
    var queued by remember { mutableStateOf(notificationPreferences.queued()) }
    var automationEnabled by remember { mutableStateOf(notificationPreferences.automationEnabled) }
    var automationToken by remember { mutableStateOf(notificationPreferences.automationToken) }
    var automationRejection by remember { mutableStateOf(notificationPreferences.automationRejection) }
    DisposableEffect(notificationPreferences) {
        val stop = notificationPreferences.observeAutomationRejection {
            automationRejection = notificationPreferences.automationRejection
        }
        onDispose(stop)
    }
    var pastedText by remember { mutableStateOf(initialSharedText.orEmpty()) }
    var debitKeywords by remember { mutableStateOf(notificationPreferences.profile().debitKeywords.joinToString(", ")) }
    var creditKeywords by remember { mutableStateOf(notificationPreferences.profile().creditKeywords.joinToString(", ")) }
    var allowedPackages by remember { mutableStateOf(notificationPreferences.allowedPackages) }
    var blankUnknownPayee by remember { mutableStateOf(notificationPreferences.blankUnknownPayee) }
    var blankNotes by remember { mutableStateOf(notificationPreferences.blankNotes) }
    var notesTemplate by remember { mutableStateOf(notificationPreferences.notesTemplate) }
    var substringKeywords by remember { mutableStateOf(notificationPreferences.substringKeywords) }
    var capturePatterns by remember { mutableStateOf(notificationPreferences.capturePatterns()) }
    var captureTestPackage by rememberSaveable { mutableStateOf<String?>(null) }
    var appMenu by remember { mutableStateOf(false) }
    val notificationApps = remember {
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        context.packageManager.queryIntentActivities(launcher, 0).map { info ->
            info.activityInfo.packageName to info.loadLabel(context.packageManager).toString()
        }.distinctBy { it.first }.sortedBy { it.second.lowercase() }
    }
    val allowedApps = remember(notificationApps, allowedPackages) {
        val appLabels = notificationApps.toMap()
        allowedPackages.associateWith { appLabels[it] ?: it }
    }
    val testPackage = captureTestPackage?.takeIf { it in allowedPackages }
    // Queued notifications and broadcasts can belong to different accounts, so each row picks its
    // own (#1037); statement files and pasted text import into the one chosen account.
    // Read from state on every call, so handlers that switch the source see the new value.
    fun perRowAccounts() = sourceFormat == StatementFormat.NOTIFICATION
    fun ReviewRow.targetAccountId(): String? = if (perRowAccounts()) accountId else account?.id
    // Selected, valid rows with their candidates; matching follows Actual's file import (#1009).
    fun duplicateScope(id: String?, hint: String?, source: String): String? =
        if (!perRowAccounts()) null else id?.let { "account:$it" } ?: importAccountMemoryKey(hint, source)
    val parsedRows = rows.map { it.toCandidateOrNull() }
    val repeated = repeatedReviewIndexes(rows.mapIndexed { index, row ->
        parsedRows[index] to duplicateScope(row.accountId, row.accountHint, row.sourceLabel)
    })
    val readyRows = rows.mapIndexedNotNull { index, row ->
        parsedRows[index]?.takeIf { row.selected }?.let { Triple(index, it, row.targetAccountId()) }
    }
    var matchAttempt by remember { mutableStateOf(0) }
    // Changing an amount or destination invalidates the old preview immediately, even before
    // the new IO job starts. A null result means loading; a failed result never unlocks approval.
    val matchPreview by key(readyRows, matchAttempt) {
        produceState<Result<Map<Int, ImportMatch>>?>(null) {
            value = suspendRunCatching {
                withContext(Dispatchers.IO) { checkedReviewMatches(readyRows, findMatches) }
            }
        }
    }
    val matchesByRow = matchPreview?.getOrNull().orEmpty()

    fun prefilledAccountId(hint: String?, source: String): String? =
        prefilledImportAccount(hint, source, accounts) { notificationPreferences.rememberedAccount(budgetId, it) }?.id

    fun assignUncategorizedRows(categoryId: String) = rows.indices.forEach { index ->
        if (rows[index].categoryId == null) rows[index] = rows[index].copy(categoryId = categoryId)
    }
    fun assignUnassignedRows(accountId: String) = rows.indices.forEach { index ->
        if (rows[index].accountId == null) rows[index] = rows[index].copy(accountId = accountId)
    }

    var defaultAccountId by remember { mutableStateOf(notificationPreferences.defaultAccount(budgetId)) }
    val defaultAccount = openAccounts.firstOrNull { it.id == defaultAccountId }

    @Composable
    fun DefaultAccountRow() = ActuaMenuRow(
        icon = Icons.Outlined.AccountBalanceWallet,
        label = stringResource(R.string.default_account),
        value = defaultAccount?.name ?: stringResource(R.string.none),
        valueIsPlaceholder = defaultAccount == null,
        choices = listOf(stringResource(R.string.none) to null) + openAccounts.map { it.name to it.id },
    ) { id ->
        // Rows still without an account take the new default, as new captures will (#1064).
        notificationPreferences.setDefaultAccount(budgetId, id); defaultAccountId = id
        if (id != null && perRowAccounts()) assignUnassignedRows(id)
    }

    fun reviewCandidates(candidates: List<ImportCandidate>, parseProblems: List<ImportProblem>) {
        if (!perRowAccounts()) {
            hintedAccountId = candidates.mapNotNull(ImportCandidate::accountHint).distinct().singleOrNull()?.let { hint ->
                accountForImportHint(hint, openAccounts)?.id
            }
        }
        rows.clear()
        // Rows the account already holds are matched and updated instead (#1009); only repeats
        // inside this file start unchecked.
        val destinations = candidates.map { candidate ->
            if (perRowAccounts()) prefilledAccountId(candidate.accountHint, candidate.sourceLabel) else null
        }
        val duplicates = repeatedReviewIndexes(candidates.mapIndexed { index, candidate ->
            candidate to duplicateScope(destinations[index], candidate.accountHint, candidate.sourceLabel)
        })
        rows += candidates.mapIndexed { index, candidate ->
            val duplicate = index in duplicates
            ReviewRow(candidate.sourceRow, formatDate(candidate.date), candidate.payee,
                BigDecimal.valueOf(candidate.amountCents, 2).toPlainString(), candidate.notes,
                candidate.reference, selected = !duplicate && (candidate.captureBudgetId == null || candidate.captureBudgetId == budgetId), candidate.confidence, candidate.sourceLabel,
                accountId = destinations[index],
                accountHint = candidate.accountHint, queueId = candidate.queueId, captureBudgetId = candidate.captureBudgetId, keepPayeeCase = candidate.keepPayeeCase,
                financialId = candidate.financialId, categoryId = candidate.categoryId)
        }
        problems = parseProblems
        message = if (rows.isEmpty()) resources.getString(R.string.no_valid_transactions_found) else null
    }

    fun review(parsedTable: ImportTable, selectedMapping: ImportColumnMapping) {
        mapping = selectedMapping
        val result = CsvTransactionCandidateSource.parse(parsedTable, selectedMapping)
        reviewCandidates(result.candidates, result.problems)
    }

    fun reviewText(value: String, source: String, format: StatementFormat, sourcePackage: String? = null) {
        cancelStatementRead()
        val result = FinancialMessageParser.parse(value, source, profile = notificationPreferences.profile(), sourcePackage = sourcePackage)
        sourceName = source; sourceFormat = format; table = null; mapping = null
        reviewCandidates(result.candidates, result.problems)
    }

    fun reviewCaptured() {
        queued = notificationPreferences.queued()
        sourceName = resources.getString(R.string.captured_notifications); sourceFormat = StatementFormat.NOTIFICATION
        table = null; mapping = null; reviewCandidates(queued, emptyList())
    }

    LaunchedEffect(capturedReviewOnly) {
        if (capturedReviewOnly) {
            reviewCaptured()
            if (rows.isEmpty()) message = resources.getString(R.string.no_captured_waiting)
        }
    }

    var confirmNotifications by remember { mutableStateOf(notificationPreferences.confirmNotificationsEnabled) }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        confirmNotifications = granted
        notificationPreferences.confirmNotificationsEnabled = granted
        if (!granted) message = resources.getString(R.string.allow_notifications_message)
    }

    LaunchedEffect(initialSharedText) {
        initialSharedText?.takeIf(String::isNotBlank)?.let {
            reviewText(it, resources.getString(R.string.shared_message), StatementFormat.SHARED_TEXT)
            onSharedTextConsumed()
        }
    }

    fun fallbackMessage(format: StatementFormat): String = resources.getString(
        if (format == StatementFormat.IMAGE) R.string.import_ai_image_unreadable
        else R.string.import_problem_pdf_no_table
    )

    fun load(uri: Uri, requireKnownFormat: Boolean = false) {
        val previous = statementJob
        // A failed second file must never leave the previous file armed for approval.
        rows.clear(); problems = emptyList(); table = null; mapping = null; message = null
        sourceName = ""; profileName = ""; hintedAccountId = null
        aiConsent = null
        aiOffer = null
        statementJob = scope.launch {
            previous?.cancelAndJoin()
            busy = true
            try {
                val loaded = withContext(Dispatchers.IO) {
                    val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                        ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
                        ?: resources.getString(R.string.default_statement_filename)
                    val detected = StatementFormatDetector.detect(name, context.contentResolver.getType(uri))
                    // Keep the picker's CSV fallback. A share of an unrelated type is refused.
                    if (detected == null && requireKnownFormat) throw UnsupportedStatementTypeException()
                    val format = detected ?: StatementFormat.CSV
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readLimitedStatement() }
                        ?: throw SelectedStatementUnreadableException()
                    val result = StatementDocumentReader.read(context, bytes, format, allowAiFallback = true)
                    var offer: StatementAiOffer? = null
                    var tooManyPages = false
                    val offerFallback = result is StatementReadResult.NeedsAi ||
                        (format == StatementFormat.PDF && result is StatementReadResult.Table &&
                            CsvTransactionCandidateSource.parse(result.table).candidates.isEmpty())
                    if (offerFallback && credentials.receiptAiEnabled) {
                        val config = credentials.receiptAiConfig()
                        val endpoint = config?.let { runCatching { it.endpoint().toString() }.getOrNull() }
                        if (config != null && endpoint != null) {
                            val attachment = StatementAiAttachment(bytes, format)
                            val count = runCatching { attachment.pageCount(context) }.getOrDefault(0)
                            tooManyPages = count > StatementAiAttachment.MAX_PAGES
                            if (count in 1..StatementAiAttachment.MAX_PAGES) {
                                offer = StatementAiOffer(name, attachment, count, config, endpoint)
                            }
                        }
                    }
                    LoadedStatement(name, format, result, offer, tooManyPages)
                }
                aiOffer = loaded.aiOffer
                when (val result = loaded.result) {
                    is StatementReadResult.NeedsAi -> {
                        rows.clear()
                        problems = emptyList()
                        table = null; mapping = null; profileName = ""
                        message = fallbackMessage(loaded.format)
                    }
                    is StatementReadResult.Table -> {
                        sourceName = loaded.name; sourceFormat = loaded.format
                        table = result.table; profileName = ""
                        review(result.table, CsvTransactionCandidateSource.suggestedMapping(result.table.headers))
                    }
                    is StatementReadResult.Candidates -> {
                        sourceName = loaded.name; sourceFormat = loaded.format
                        table = null; mapping = null; profileName = ""
                        reviewCandidates(result.parseResult.candidates, result.parseResult.problems)
                    }
                }
                if (loaded.tooManyPages) {
                    message = resources.getString(R.string.import_ai_page_limit, StatementAiAttachment.MAX_PAGES)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                message = when (error) {
                    is SelectedStatementUnreadableException -> resources.getString(R.string.could_not_read_selected_file)
                    is UnsupportedStatementTypeException -> resources.getString(R.string.import_shared_file_unsupported)
                    is StatementTooLargeException -> resources.getString(R.string.statement_too_large)
                    is ImportStatementException -> resources.getString(
                        when (error.code) {
                            ImportProblemCode.XLSX_NO_SHEET -> R.string.import_problem_xlsx_no_sheet
                            ImportProblemCode.PDF_NO_TABLE -> R.string.import_problem_pdf_no_table
                            else -> R.string.could_not_parse_statement
                        }
                    )
                    else -> resources.getString(R.string.could_not_parse_statement)
                }
            } finally {
                busy = false
            }
        }
    }

    fun readWithAi(offer: StatementAiOffer) {
        if (aiConsent !== offer) return
        aiConsent = null
        aiProgress = 0
        statementJob = scope.launch {
            try {
                if (offer.config.provider == ReceiptAiProvider.CUSTOM) {
                    val permission = CompletableDeferred<Boolean>()
                    localNetwork.check(offer.endpoint, { permission.complete(true) }, { permission.complete(false) })
                    if (!permission.await()) {
                        message = resources.getString(R.string.receipt_ai_local_permission)
                        return@launch
                    }
                }
                val result = suspendRunCatching {
                    withContext(Dispatchers.IO) {
                        offer.attachment.read(
                            context, offer.config, offer.pageCount,
                            onPage = { page -> withContext(Dispatchers.Main) { aiProgress = page } },
                            requestAllowed = {
                                credentials.receiptAiEnabled && credentials.receiptAiConfig()?.let { current ->
                                    current.provider == offer.config.provider && current.model == offer.config.model &&
                                        current.baseUrl == offer.config.baseUrl && current.apiKey == offer.config.apiKey &&
                                        current.textOnly == offer.config.textOnly
                                } == true
                            },
                        )
                    }
                }.getOrNull()
                if (result == null) {
                    message = fallbackMessage(offer.attachment.format)
                    return@launch
                }
                sourceName = offer.name
                sourceFormat = offer.attachment.format
                aiOffer = null
                table = null; mapping = null; profileName = ""
                reviewCandidates(result.candidates, result.problems)
            } finally {
                aiProgress = null
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let { load(it) }
    }
    LaunchedEffect(initialSharedFile) {
        initialSharedFile?.let {
            load(it, requireKnownFormat = true)
            onSharedFileConsumed()
        }
    }

    if (submitting) AlertDialog(
        onDismissRequest = {},
        title = { Text(stringResource(R.string.navigation_importing_transactions)) },
        text = { CircularProgressIndicator() },
        confirmButton = {},
    )
    aiConsent?.let { offer ->
        StatementAiConsentDialog(offer, onDismiss = { aiConsent = null }, onConfirm = { readWithAi(offer) })
    }
    aiProgress?.let { page ->
        val cancel = { statementJob?.cancel(); Unit }
        AlertDialog(
            onDismissRequest = cancel,
            title = { Text(stringResource(R.string.import_ai_reading)) },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    CircularProgressIndicator()
                    Text(
                        if (page == 0) stringResource(R.string.import_ai_preparing)
                        else stringResource(R.string.import_ai_progress, page, aiOffer?.pageCount ?: 1)
                    )
                }
            },
            confirmButton = { TextButton(onClick = cancel) { Text(stringResource(R.string.action_cancel)) } },
        )
    }

    val density = LocalDensity.current
    var actionHeight by remember { mutableStateOf(0.dp) }
    Column(modifier.fillMaxSize().imePadding()) {
        ActuaScreenHeader(
            title = stringResource(
                if (capturedReviewOnly) R.string.review_captured_title else R.string.import_transactions_title
            ),
            onBack = onBack,
        )
        Box(Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(start = Spacing.screenHorizontal, end = Spacing.screenHorizontal, bottom = floatingBarClearance() + actionHeight + Spacing.md)) {
                if (!capturedReviewOnly) {
                    Text(stringResource(
                        if (credentials.receiptAiEnabled) R.string.import_review_before_saving else R.string.import_transactions_privacy
                    ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ActuaGroupLabel(stringResource(R.string.statement_file))
                    ActuaFormCard {
                        ActuaMenuRow(
                            icon = Icons.Outlined.AccountBalanceWallet,
                            label = stringResource(R.string.import_into),
                            value = account?.name ?: stringResource(if (openAccounts.isEmpty()) R.string.no_open_account else R.string.choose_an_account),
                            valueIsPlaceholder = account == null,
                            choices = openAccounts.map { it.name to it.id },
                        ) { pickedAccountId = it }
                    }
                    ActuaSecondaryButton(
                        text = stringResource(if (busy) R.string.reading else R.string.choose_statement_file),
                        icon = Icons.Outlined.UploadFile,
                        enabled = !busy && openAccounts.isNotEmpty(),
                        onClick = { picker.launch(arrayOf(
                            "text/csv", "text/comma-separated-values", "text/plain",
                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "application/pdf",
                            "image/png", "image/jpeg",
                            "application/x-ofx", "application/ofx", "application/qfx", "application/x-qfx",
                            "application/qif", "text/qif", "application/xml", "text/xml", "*/*",
                        )) },
                        modifier = Modifier.padding(vertical = Spacing.md),
                    )
                    aiOffer?.takeIf { rows.isEmpty() }?.let { offer ->
                        ActuaSecondaryButton(
                            text = stringResource(R.string.import_ai_read),
                            icon = Icons.Outlined.UploadFile,
                            enabled = !busy && openAccounts.isNotEmpty(),
                            onClick = { aiConsent = offer },
                        )
                    }
                    ActuaGroupLabel(stringResource(R.string.message_group))
                    OutlinedTextField(pastedText, { pastedText = it }, label = { Text(stringResource(R.string.paste_financial_alert)) },
                        minLines = 3, modifier = Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(enabled = pastedText.isNotBlank(), onClick = {
                            reviewText(
                                pastedText, allowedApps[testPackage] ?: resources.getString(R.string.pasted_message),
                                StatementFormat.SHARED_TEXT, sourcePackage = testPackage,
                            )
                        }) { Text(stringResource(R.string.review_text)) }
                        if (queued.isNotEmpty()) TextButton(onClick = onOpenCapturedReview) {
                            Text(pluralStringResource(R.plurals.review_captured, queued.size, queued.size))
                        }
                    }
                    if (capturePatterns.isNotEmpty()) {
                        CapturePatternTest(
                            pastedText, allowedApps, notificationPreferences.profile(), testPackage,
                            onSourceChange = { captureTestPackage = it },
                        )
                    }
                    var showCaptureSettings by rememberSaveable { mutableStateOf(false) }
                    ActuaFormCard(Modifier.padding(vertical = Spacing.sm)) {
                        ActuaFormRow(
                            icon = Icons.Outlined.Notifications,
                            label = stringResource(R.string.g080_capture_settings),
                            value = stringResource(if (showCaptureSettings) R.string.budget_group_expanded else R.string.budget_group_collapsed),
                            onClick = { showCaptureSettings = !showCaptureSettings },
                        )
                    }
                    if (showCaptureSettings) {
                        ActuaGroupLabel(stringResource(R.string.bank_notifications))
                        ActuaFormCard {
                            ActuaFormRow(
                                icon = Icons.Outlined.NotificationsActive,
                                label = stringResource(R.string.capture_bank_notifications),
                                value = null,
                                checked = captureEnabled,
                                onClick = {
                                    val enabled = !captureEnabled
                                    if (enabled && allowedPackages.isEmpty()) {
                                        message = resources.getString(R.string.select_app_before_capture)
                                        appMenu = true
                                    } else {
                                        captureEnabled = enabled; notificationPreferences.enabled = enabled
                                        if (enabled) context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                                    }
                                },
                            )
                            ActuaCardDivider()
                            ActuaFormRow(
                                icon = Icons.Outlined.Notifications,
                                label = stringResource(R.string.notify_about_captures),
                                value = null,
                                caption = stringResource(R.string.notify_captures_caption),
                                checked = confirmNotifications,
                                onClick = {
                                    val enabled = !confirmNotifications
                                    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                                        PackageManager.PERMISSION_GRANTED
                                    ) {
                                        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        confirmNotifications = enabled
                                        notificationPreferences.confirmNotificationsEnabled = enabled
                                    }
                                },
                            )
                            ActuaCardDivider()
                            Box(Modifier.fillMaxWidth()) {
                                ActuaFormRow(
                                    icon = Icons.Outlined.Apps,
                                    label = stringResource(R.string.notification_apps),
                                    value = if (allowedPackages.isEmpty()) stringResource(R.string.select_notification_apps)
                                    else pluralStringResource(R.plurals.selected_apps, allowedPackages.size, allowedPackages.size),
                                    valueIsPlaceholder = allowedPackages.isEmpty(),
                                    onClick = { appMenu = true },
                                )
                                DropdownMenu(appMenu, { appMenu = false }) {
                                    notificationApps.forEach { (packageName, label) ->
                                        DropdownMenuItem(
                                            text = { Row(verticalAlignment = Alignment.CenterVertically) {
                                                Checkbox(packageName in allowedPackages, null)
                                                Text(label)
                                            } },
                                            onClick = {
                                                allowedPackages = allowedPackages.toMutableSet().apply {
                                                    if (!add(packageName)) remove(packageName)
                                                }
                                                notificationPreferences.allowedPackages = allowedPackages
                                                if (allowedPackages.isEmpty()) {
                                                    captureEnabled = false; notificationPreferences.enabled = false
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                            ActuaCardDivider()
                            DefaultAccountRow()
                            ActuaCardDivider()
                            ActuaFormRow(
                                icon = Icons.Outlined.PersonOff,
                                label = stringResource(R.string.leave_unknown_payee_empty),
                                value = null,
                                caption = stringResource(R.string.leave_unknown_payee_empty_caption),
                                checked = blankUnknownPayee,
                                onClick = {
                                    blankUnknownPayee = !blankUnknownPayee
                                    notificationPreferences.blankUnknownPayee = blankUnknownPayee
                                },
                            )
                            ActuaCardDivider()
                            ActuaFormRow(
                                icon = Icons.AutoMirrored.Outlined.Notes,
                                label = stringResource(R.string.leave_notes_empty),
                                value = null,
                                caption = stringResource(R.string.leave_notes_empty_caption),
                                checked = blankNotes,
                                onClick = {
                                    blankNotes = !blankNotes
                                    notificationPreferences.blankNotes = blankNotes
                                },
                            )
                            if (!blankNotes) {
                                ActuaCardDivider()
                                ActuaFormTextField(
                                    icon = Icons.Outlined.Edit,
                                    label = stringResource(R.string.import_note_text),
                                    value = notesTemplate,
                                    placeholder = stringResource(R.string.import_note_text_placeholder),
                                    onValueChange = {
                                        notesTemplate = it.take(FinancialMessageProfile.MAX_NOTES_TEMPLATE_LENGTH)
                                        notificationPreferences.notesTemplate = notesTemplate
                                    },
                                )
                                Text(stringResource(R.string.import_note_text_caption),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs))
                            }
                            ActuaCardDivider()
                            ActuaFormRow(
                                icon = Icons.Outlined.Edit,
                                label = stringResource(R.string.capture_pattern_substring_keywords),
                                value = null,
                                caption = stringResource(R.string.capture_pattern_substring_caption),
                                checked = substringKeywords,
                                onClick = {
                                    substringKeywords = !substringKeywords
                                    notificationPreferences.substringKeywords = substringKeywords
                                },
                            )
                            ActuaCardDivider()
                            ActuaFormTextField(icon = Icons.AutoMirrored.Outlined.TrendingDown, label = stringResource(R.string.debit_keywords),
                                value = debitKeywords, onValueChange = { debitKeywords = it })
                            ActuaCardDivider()
                            ActuaFormTextField(icon = Icons.AutoMirrored.Outlined.TrendingUp, label = stringResource(R.string.credit_keywords),
                                value = creditKeywords, onValueChange = { creditKeywords = it })
                        }
                        Text(stringResource(R.string.notification_access_description),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = Spacing.xs, vertical = Spacing.sm))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton(onClick = {
                                val debit = debitKeywords.split(',').map { it.trim().lowercase() }.filter(String::isNotBlank).toSet()
                                val credit = creditKeywords.split(',').map { it.trim().lowercase() }.filter(String::isNotBlank).toSet()
                                if (debit.isEmpty() || credit.isEmpty()) message = resources.getString(R.string.keep_debit_credit_keyword)
                                else {
                                    notificationPreferences.saveProfile(FinancialMessageProfile(debit, credit))
                                    message = resources.getString(R.string.saved_parser_keywords)
                                }
                            }) { Text(stringResource(R.string.save_parser_words)) }
                            var confirmEraseCapture by remember { mutableStateOf(false) }
                            if (confirmEraseCapture) AlertDialog(
                                onDismissRequest = { confirmEraseCapture = false },
                                title = { Text(stringResource(R.string.delete_notification_data)) },
                                text = { Text(stringResource(R.string.g080_capture_erase_detail)) },
                                confirmButton = { TextButton(onClick = {
                                    confirmEraseCapture = false
                                    CapturedTransactionNotifications.cancel(context, notificationPreferences.queued().mapNotNull { it.queueId })
                                    notificationPreferences.clearAll(); captureEnabled = false; confirmNotifications = false; queued = emptyList()
                                    defaultAccountId = null; markCleared = notificationPreferences.markCleared(budgetId)
                                    automationEnabled = false; automationToken = null
                                    blankUnknownPayee = false; blankNotes = false; notesTemplate = ""
                                    substringKeywords = false; capturePatterns = emptyList(); captureTestPackage = null
                                    allowedPackages = emptySet()
                                    debitKeywords = notificationPreferences.profile().debitKeywords.joinToString(", ")
                                    creditKeywords = notificationPreferences.profile().creditKeywords.joinToString(", ")
                                    message = resources.getString(R.string.deleted_notification_data)
                                }) { Text(stringResource(R.string.delete_notification_data)) } },
                                dismissButton = { TextButton(onClick = { confirmEraseCapture = false }) {
                                    Text(stringResource(R.string.action_cancel))
                                } },
                            )
                            TextButton(onClick = { confirmEraseCapture = true }) { Text(stringResource(R.string.delete_notification_data)) }
                        }
                        CapturePatternSettings(capturePatterns, allowedApps) {
                            notificationPreferences.saveCapturePatterns(it)
                            capturePatterns = it
                        }
                        ActuaGroupLabel(stringResource(R.string.automation_apps))
                        ActuaFormCard {
                            ActuaFormRow(
                                icon = Icons.Outlined.Bolt,
                                label = stringResource(R.string.accept_from_automation_apps),
                                value = null,
                                checked = automationEnabled,
                                onClick = {
                                    automationEnabled = !automationEnabled
                                    notificationPreferences.automationEnabled = automationEnabled
                                    automationToken = notificationPreferences.automationToken
                                },
                            )
                            automationToken?.let { token ->
                                ActuaCardDivider()
                                ActuaFormRow(
                                    icon = Icons.Outlined.Key,
                                    label = stringResource(R.string.token_label),
                                    value = token,
                                    caption = stringResource(R.string.tap_to_copy),
                                    onClick = {
                                        copySensitiveText(context, resources.getString(R.string.automation_token_clipboard_label), token)
                                        message = resources.getString(R.string.copied_automation_token)
                                    },
                                )
                            }
                            automationRejection?.let { rejection ->
                                ActuaCardDivider()
                                ActuaFormRow(
                                    icon = Icons.Outlined.ErrorOutline,
                                    label = stringResource(R.string.last_broadcast_ignored),
                                    value = null,
                                    caption = rejection.reason,
                                    supportingValue = relativeTime(rejection.atMillis),
                                )
                            }
                        }
                        Text(
                            stringResource(
                                R.string.automation_help_text,
                                AutomationIntent.ACTION_QUEUE_TRANSACTION, context.packageName,
                            ),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = Spacing.xs, vertical = Spacing.sm))
                        if (automationToken != null) TextButton(onClick = {
                            automationToken = notificationPreferences.regenerateAutomationToken()
                            message = resources.getString(R.string.token_regenerated)
                        }) { Text(stringResource(R.string.new_token)) }
                    }
                    val activeTable = table
                    val activeMapping = mapping
                    if (activeTable != null && activeMapping != null) {
                        ActuaGroupLabel(stringResource(R.string.column_mapping))
                        ActuaFormCard {
                            activeTable.headers.forEachIndexed { index, header ->
                                if (index > 0) ActuaCardDivider()
                                ActuaMenuRow(
                                    icon = Icons.Outlined.ViewColumn,
                                    label = header.ifBlank { stringResource(R.string.column_number, index + 1) },
                                    value = activeMapping.roles.getOrElse(index) { ImportColumnRole.IGNORE }.displayName(),
                                    choices = ImportColumnRole.entries.map { it.displayName() to it },
                                ) { role ->
                                    val roles = activeMapping.roles.toMutableList().apply { this[index] = role }
                                    review(activeTable, activeMapping.copy(roles = roles))
                                }
                            }
                        }
                        ActuaFormCard(Modifier.padding(top = Spacing.md)) {
                            ActuaFormRow(
                                icon = Icons.Outlined.SwapVert,
                                label = stringResource(R.string.expenses_are_positive),
                                value = null,
                                checked = activeMapping.expensesArePositive,
                                onClick = { review(activeTable, activeMapping.copy(expensesArePositive = !activeMapping.expensesArePositive)) },
                            )
                            ActuaCardDivider()
                            ActuaMenuRow(
                                icon = Icons.Outlined.CalendarMonth,
                                label = stringResource(R.string.date_format_label),
                                value = activeMapping.datePattern,
                                choices = listOf("Auto", "yyyy-MM-dd", "dd/MM/yyyy", "MM/dd/yyyy", "dd-MM-yyyy", "dd MMM yyyy")
                                    .map { it to it },
                            ) { pattern -> review(activeTable, activeMapping.copy(datePattern = pattern)) }
                            ActuaCardDivider()
                            ActuaFormTextField(icon = Icons.Outlined.Edit, label = stringResource(R.string.mapping_profile_name),
                                value = profileName, onValueChange = { profileName = it })
                        }
                        Row {
                            Box {
                                TextButton(enabled = importPreferences.profileNames().isNotEmpty(), onClick = { profileMenu = true }) {
                                    Text(stringResource(R.string.load_profile))
                                }
                                DropdownMenu(profileMenu, { profileMenu = false }) {
                                    importPreferences.profileNames().forEach { name -> DropdownMenuItem(text = { Text(name) }, onClick = {
                                        val saved = importPreferences.profile(name)
                                        profileMenu = false
                                        if (saved?.roles?.size == activeTable.headers.size) {
                                            profileName = name; review(activeTable, saved)
                                        } else message = resources.getString(R.string.profile_column_count_mismatch)
                                    }) }
                                }
                            }
                            TextButton(enabled = profileName.isNotBlank(), onClick = {
                                importPreferences.saveProfile(profileName.trim(), activeMapping)
                                message = resources.getString(R.string.saved_mapping_profile, profileName.trim())
                            }) { Text(stringResource(R.string.save_profile)) }
                        }
                    }
                }
                if (problems.isNotEmpty()) Text(
                    pluralStringResource(R.plurals.malformed_rows_excluded, problems.size, problems.size) + " " +
                        problems.take(3).map {
                            stringResource(R.string.row_problem, it.sourceRow, importProblemMessage(it))
                        }.joinToString(),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                message?.let { Text(it, modifier = Modifier.padding(bottom = 8.dp)) }
                if (!capturedReviewOnly) {
                    if (history.isNotEmpty()) {
                        ActuaGroupLabel(stringResource(R.string.recent_imports))
                        history.take(3).forEach { entry ->
                            Text(stringResource(
                                R.string.g080_import_history,
                                entry.sourceName, entry.imported, entry.skipped, entry.accountName,
                            ),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (rows.isNotEmpty()) {
                    ActuaGroupLabel(stringResource(R.string.g080_import_review))
                    Text(
                        stringResource(R.string.g080_import_selection, rows.count { it.selected }, rows.size),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (rows.isNotEmpty()) ActuaFormCard(Modifier.padding(top = Spacing.md)) {
                    if (perRowAccounts()) {
                        // Account choices come first, ahead of the rows they apply to (#1064).
                        if (rows.any { it.accountId == null }) {
                            ActuaMenuRow(
                                icon = Icons.Outlined.AccountBalanceWallet,
                                label = stringResource(R.string.account_for_all),
                                value = stringResource(R.string.choose_an_account),
                                valueIsPlaceholder = true,
                                choices = openAccounts.map { it.name to it.id },
                            ) { assignUnassignedRows(it) }
                            ActuaCardDivider()
                        }
                        if (categories.isNotEmpty() && rows.any { it.categoryId == null }) {
                            ActuaMenuRow(
                                icon = Icons.Outlined.Category,
                                label = stringResource(R.string.category_for_all),
                                value = stringResource(R.string.choose_a_category),
                                valueIsPlaceholder = true,
                                choices = categories,
                            ) { assignUncategorizedRows(it) }
                            ActuaCardDivider()
                        }
                        DefaultAccountRow()
                        ActuaCardDivider()
                    }
                    ActuaFormRow(
                        icon = Icons.Outlined.Check,
                        label = stringResource(R.string.mark_as_cleared),
                        value = null,
                        checked = markCleared,
                        onClick = {
                            markCleared = !markCleared
                            notificationPreferences.setMarkCleared(budgetId, markCleared)
                        },
                    )
                }
                rows.forEachIndexed { index, row ->
                    val otherBudget = row.captureBudgetId?.let { it != budgetId } == true
                    val invalid = parsedRows[index] == null
                    val duplicateReason = if (index in repeated) stringResource(R.string.repeated_in_file) else null
                    val match = matchesByRow[index]
                    ActuaFormCard(Modifier.padding(top = Spacing.md)) {
                        Column(Modifier.padding(start = Spacing.xs, end = Spacing.md, bottom = Spacing.sm)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = row.selected, enabled = !otherBudget, onCheckedChange = { rows[index] = row.copy(selected = it) })
                            Text(stringResource(R.string.format_row, sourceFormat.displayName(), row.sourceRow),
                                style = MaterialTheme.typography.labelLarge)
                            if (duplicateReason != null) Text(
                                stringResource(R.string.duplicate_reason, duplicateReason),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                        if (otherBudget) Text(stringResource(R.string.g080_capture_budget_changed),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        if (perRowAccounts()) {
                            val rowAccount = accounts.firstOrNull { it.id == row.accountId }
                            ActuaMenuRow(
                                icon = Icons.Outlined.AccountBalanceWallet,
                                label = stringResource(R.string.account_label),
                                value = rowAccount?.name ?: stringResource(R.string.choose_an_account),
                                valueIsPlaceholder = rowAccount == null,
                                choices = accounts.map { it.name to it.id },
                            ) { rows[index] = row.copy(accountId = it) }
                            if (categories.isNotEmpty()) {
                                val rowCategory = categories.firstOrNull { it.second == row.categoryId }
                                ActuaMenuRow(
                                    icon = Icons.Outlined.Category,
                                    label = stringResource(R.string.category_label),
                                    value = rowCategory?.first ?: stringResource(R.string.choose_a_category),
                                    valueIsPlaceholder = rowCategory == null,
                                    choices = categories,
                                ) { rows[index] = row.copy(categoryId = it) }
                            }
                        }
                        Text(stringResource(
                            R.string.confidence_source,
                            row.confidence.displayName(),
                            if (row.sourceLabel == "Statement") stringResource(R.string.statement_source) else row.sourceLabel,
                        ),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (match != null) {
                            val existing = stringResource(
                                R.string.match_on_date,
                                match.payeeName ?: stringResource(R.string.a_transaction),
                                formatDate(match.date),
                            )
                            Text(
                                when {
                                    row.forceMatchId == match.transactionId -> stringResource(R.string.match_add_as_new, existing)
                                    match.reconciled -> stringResource(R.string.match_reconciled, existing)
                                    else -> stringResource(R.string.match_updates, existing)
                                },
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = row.forceMatchId == match.transactionId, onCheckedChange = { force ->
                                    rows[index] = row.copy(forceMatchId = match.transactionId.takeIf { force })
                                })
                                Text(stringResource(R.string.add_as_new), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        OutlinedTextField(row.date, { rows[index] = row.copy(date = it) }, label = { Text(stringResource(R.string.date_iso_label)) },
                            isError = invalid, singleLine = true, modifier = Modifier.fillMaxWidth())
                        PickerTextField(
                            label = stringResource(R.string.payee), value = row.payee,
                            options = distinctPayeeOptions,
                            onValueChange = { rows[index] = row.copy(payee = it) },
                            allowCustom = true,
                            placeholder = stringResource(R.string.transaction_choose_payee),
                        )
                        OutlinedTextField(row.amount, { rows[index] = row.copy(amount = it) }, label = { Text(stringResource(R.string.signed_amount)) },
                            isError = invalid, singleLine = true, modifier = Modifier.fillMaxWidth())
                        TagAutocompleteField(
                            value = row.notes,
                            tags = availableTags,
                            onValueChange = { rows[index] = row.copy(notes = it) },
                            onCreateTag = { name -> tagRepository.create(name)?.also { tagVersion += 1 } },
                            label = stringResource(R.string.notes),
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = stringResource(R.string.transaction_add_note_or_tag),
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = {
                                rows.removeAt(index)
                                // A rejected capture leaves the queue now, not only this page (#1076).
                                row.queueId?.let { id ->
                                    CapturedTransactionNotifications.reject(context, notificationPreferences, id)
                                    queued = notificationPreferences.queued()
                                }
                            }) { Text(stringResource(R.string.reject)) }
                        }
                        }
                    }
                }
                Spacer(Modifier.height(Spacing.md))
            }
            val selected = rows.filter(ReviewRow::selected)
            val reviewed = readyRows.map { (index, candidate, id) ->
                ReviewedCandidate(candidate, id, rows[index].forceMatchId?.let { it == matchesByRow[index]?.transactionId } == true)
            }
            val importPlan = groupImportRows(reviewed)
            val waiting = importPlan.unassigned.size
            Column(Modifier.align(Alignment.BottomCenter).padding(bottom = floatingBarClearance())
                .onSizeChanged { actionHeight = with(density) { it.height.toDp() } }
                    .background(MaterialTheme.colorScheme.background)) {
                if (readyRows.any { it.third != null } && matchPreview?.isSuccess != true) {
                    Text(
                        stringResource(if (matchPreview == null) R.string.g080_import_matching else R.string.g080_import_match_failed),
                        color = if (matchPreview == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = Spacing.screenHorizontal),
                    )
                    if (matchPreview?.isFailure == true) TextButton(onClick = { matchAttempt++ }) {
                        Text(stringResource(R.string.navigation_unopened_budget_try_again))
                    }
                }
                ActuaPrimaryActionBar(
                    text = if (waiting > 0) stringResource(R.string.import_waiting_accounts, importPlan.importCount, waiting)
                        else pluralStringResource(R.plurals.approve_and_import, importPlan.importCount, importPlan.importCount),
                    onClick = {
                        val imported = importPlan.importCount
                        val accountNames = importPlan.groups.mapNotNull { group -> accounts.firstOrNull { it.id == group.accountId }?.name }
                        val submitted = rows.toList()
                        val captured = sourceFormat == StatementFormat.NOTIFICATION
                        val accepted = submitted.filter { it.selected && it.targetAccountId() != null }
                        val acceptedIds = accepted.mapNotNull(ReviewRow::queueId).toSet()
                        if (captured) {
                            val stillQueued = notificationPreferences.queued().mapNotNull(ImportCandidate::queueId).toSet()
                            if (!stillQueued.containsAll(acceptedIds)) {
                                rows.removeAll { it.queueId !in stillQueued }
                                queued = notificationPreferences.queued()
                                message = resources.getString(R.string.g080_queue_changed)
                                return@ActuaPrimaryActionBar
                            }
                        }
                        val importedSource = sourceName
                        val importedFormat = sourceFormat
                        submission.submit(busy = { submitting = it }, completed = completed@{ success ->
                            if (!success) {
                                message = resources.getString(R.string.g080_import_not_saved)
                                return@completed
                            }
                            importPreferences.addHistory(ImportHistoryEntry(importedSource, importedFormat, accountNames.joinToString(", "),
                                imported, submitted.size - imported, System.currentTimeMillis()))
                            history = importPreferences.history()
                            val pending = if (captured) submitted.filter { it.queueId !in acceptedIds } else emptyList()
                            if (captured) {
                                CapturedTransactionNotifications.cancel(context, acceptedIds.toList())
                                notificationPreferences.rememberAccounts(budgetId, accepted.mapNotNull { row ->
                                    row.accountId?.let { importAccountMemoryKey(row.accountHint, row.sourceLabel) to it }
                                }.toMap())
                                val edits = pending.mapNotNull { row ->
                                    row.queueId?.let { id -> row.toCandidateOrNull()?.let { id to it } }
                                }.toMap()
                                queued = notificationPreferences.finishReview(acceptedIds, edits)
                                // Refresh arrivals without reselecting deliberately unchecked rows or losing their edits.
                                reviewCandidates(queued, emptyList())
                                val old = pending.associateBy(ReviewRow::queueId)
                                for (index in rows.indices) {
                                    val fresh = rows[index]
                                    old[fresh.queueId]?.let { row ->
                                        rows[index] = row.copy(accountId = row.accountId ?: fresh.accountId)
                                    }
                                }
                            } else {
                                rows.clear(); problems = emptyList()
                            }
                            // The writer returns HANDLED rows, not necessarily newly created transactions.
                            message = resources.getString(R.string.g080_import_processed, imported)
                        }) { complete -> onImport(importPlan.groups, markCleared, complete) }
                    },
                    enabled = !busy && !submitting && selected.isNotEmpty() && reviewed.size == selected.size &&
                        importPlan.importCount > 0 && matchPreview?.isSuccess == true,
                    icon = Icons.Outlined.Check,
                )
                if (!capturedReviewOnly) {
                    if (history.isNotEmpty()) {
                        TextButton(onClick = { importPreferences.clearHistory(); history = emptyList() },
                            modifier = Modifier.align(Alignment.End)) {
                            Text(pluralStringResource(R.plurals.clear_import_history, history.size, history.size))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatementAiConsentDialog(offer: StatementAiOffer, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val estimate = StatementAiAttachment.estimatedMicroCents(offer.config, offer.pageCount)
    val attachment = if (offer.attachment.format == StatementFormat.IMAGE) {
        stringResource(R.string.import_ai_one_image)
    } else {
        stringResource(R.string.import_ai_pages, offer.pageCount)
    }
    val cost = if (estimate == null) stringResource(R.string.receipt_ai_cost_unknown)
    else stringResource(R.string.import_ai_estimated_cost, ReceiptAiCost.formatUsd(estimate, locale))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.import_ai_read)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(attachment, style = MaterialTheme.typography.titleSmall)
                Text(stringResource(
                    if (offer.config.textOnly) R.string.import_ai_consent_text else R.string.import_ai_consent_images,
                    offer.config.provider.label, offer.endpoint,
                ))
                Text(cost)
            }
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.receipt_ai_send)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun ImportColumnRole.displayName() = stringResource(when (this) {
    ImportColumnRole.IGNORE -> R.string.column_role_ignore
    ImportColumnRole.DATE -> R.string.column_role_date
    ImportColumnRole.PAYEE -> R.string.column_role_payee
    ImportColumnRole.NOTES -> R.string.column_role_notes
    ImportColumnRole.REFERENCE -> R.string.column_role_reference
    ImportColumnRole.AMOUNT -> R.string.column_role_amount
    ImportColumnRole.DEBIT -> R.string.column_role_debit
    ImportColumnRole.CREDIT -> R.string.column_role_credit
})

@Composable
private fun ImportConfidence.displayName() = stringResource(when (this) {
    ImportConfidence.HIGH -> R.string.confidence_high
    ImportConfidence.MEDIUM -> R.string.confidence_medium
    ImportConfidence.LOW -> R.string.confidence_low
})

@Composable
private fun StatementFormat.displayName() = stringResource(when (this) {
    StatementFormat.CSV -> R.string.statement_format_csv
    StatementFormat.XLSX -> R.string.statement_format_xlsx
    StatementFormat.PDF -> R.string.statement_format_pdf
    StatementFormat.IMAGE -> R.string.statement_format_image
    StatementFormat.OFX -> R.string.statement_format_ofx
    StatementFormat.QFX -> R.string.statement_format_qfx
    StatementFormat.QIF -> R.string.statement_format_qif
    StatementFormat.CAMT053 -> R.string.statement_format_camt053
    StatementFormat.SHARED_TEXT -> R.string.statement_format_shared_text
    StatementFormat.NOTIFICATION -> R.string.statement_format_notification
})

/** Localized text for one parse problem; [ImportProblem.detail] only ever carries raw data. */
@Composable
internal fun importProblemMessage(problem: ImportProblem): String = when (problem.code) {
    ImportProblemCode.FILE_EMPTY -> stringResource(R.string.import_problem_file_empty)
    ImportProblemCode.MISSING_REQUIRED_COLUMNS -> {
        val columns = problem.detail.orEmpty().split(',').filter(String::isNotBlank).map { column ->
            stringResource(when (column) {
                "date" -> R.string.import_column_date
                "description/payee" -> R.string.import_column_payee
                else -> R.string.import_column_amount
            })
        }.joinToString()
        stringResource(R.string.import_problem_missing_columns, columns)
    }
    ImportProblemCode.PAYEE_BLANK -> stringResource(R.string.import_problem_payee_blank)
    ImportProblemCode.AMOUNT_BLANK -> stringResource(R.string.import_problem_amount_blank)
    ImportProblemCode.AMOUNT_BLANK_OR_ZERO -> stringResource(R.string.import_problem_amount_blank_or_zero)
    ImportProblemCode.INVALID_AMOUNT -> stringResource(R.string.import_problem_invalid_amount)
    ImportProblemCode.UNSUPPORTED_DATE -> stringResource(R.string.import_problem_unsupported_date, problem.detail.orEmpty())
    ImportProblemCode.UNCLOSED_QUOTED_FIELD -> stringResource(R.string.import_problem_unclosed_quote)
    ImportProblemCode.DEBIT_OR_CREDIT_NOT_RECOGNIZED ->
        stringResource(R.string.import_problem_direction_not_recognized)
    ImportProblemCode.TRANSACTION_AMOUNT_NOT_RECOGNIZED ->
        stringResource(R.string.import_problem_transaction_amount_not_recognized)
    ImportProblemCode.ROW_COULD_NOT_BE_PARSED -> stringResource(R.string.import_problem_row_parse)
    ImportProblemCode.NO_TRANSACTIONS_OFX -> stringResource(R.string.import_problem_no_transactions_ofx)
    ImportProblemCode.INVALID_QIF -> stringResource(R.string.import_problem_invalid_qif, problem.detail.orEmpty())
    ImportProblemCode.CAMT_PARSE_FAILED -> stringResource(R.string.import_problem_camt_parse, problem.detail.orEmpty())
    ImportProblemCode.CAMT_NO_ENTRIES -> stringResource(R.string.import_problem_camt_no_entries)
    ImportProblemCode.XLSX_NO_SHEET -> stringResource(R.string.import_problem_xlsx_no_sheet)
    ImportProblemCode.PDF_NO_TABLE -> stringResource(R.string.import_problem_pdf_no_table)
    ImportProblemCode.NO_AMOUNT_OR_TEXT -> stringResource(R.string.import_problem_no_amount_or_text)
    ImportProblemCode.AMOUNT_TOO_LARGE -> stringResource(R.string.import_problem_amount_too_large)
    ImportProblemCode.INVALID_TYPE -> stringResource(R.string.import_problem_type)
    ImportProblemCode.INVALID_DATE -> stringResource(R.string.import_problem_date_format)
}

private fun ReviewRow.toCandidateOrNull(): ImportCandidate? = runCatching {
    val parsedDate = LocalDate.parse(date.trim())
    val cents = BigDecimal(amount.trim()).setScale(2).movePointRight(2).longValueExact()
    // Rows from messages keep their payee's case and may have none (#1761); file rows always name one.
    require((payee.isNotBlank() || keepPayeeCase) && cents != 0L)
    ImportCandidate(sourceRow, parsedDate.year * 10_000 + parsedDate.monthValue * 100 + parsedDate.dayOfMonth,
        payee.trim(), notes.trim(), cents, reference, confidence = confidence, sourceLabel = sourceLabel,
        accountHint = accountHint, queueId = queueId, keepPayeeCase = keepPayeeCase, financialId = financialId,
        categoryId = categoryId, captureBudgetId = captureBudgetId)
}.getOrNull()

private fun formatDate(value: Int): String = formatIsoDay(value)

internal fun InputStream.readLimitedStatement(maxBytes: Int = 25 * 1024 * 1024): ByteArray {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(8 * 1024)
    while (true) {
        val count = read(buffer)
        if (count < 0) break
        if (output.size() + count > maxBytes) throw StatementTooLargeException()
        output.write(buffer, 0, count)
    }
    return output.toByteArray()
}

private fun copySensitiveText(context: Context, label: String, text: String) {
    val clip = ClipData.newPlainText(label, text)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
    }
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(clip)
}
