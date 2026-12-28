package com.azimulkabir.actua.ui.transactions

import com.azimulkabir.actua.ui.theme.actuaPillShape
import com.azimulkabir.actua.ui.theme.actuaButtonShape
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.ColumnScope
import com.azimulkabir.actua.ui.theme.isFlatLayout
import com.azimulkabir.actua.ui.components.actuaFlatBandColor
import com.azimulkabir.actua.ui.navigation.RootRequestEffect
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.FileDownload
import com.azimulkabir.actua.ui.components.ActuaRaisedDropdownMenu
import com.azimulkabir.actua.ui.components.ActuaMenuItem
import com.azimulkabir.actua.ui.components.ActuaExpandableMenuItem
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Upcoming
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.Surface
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.TextButton
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import com.azimulkabir.actua.model.TransactionStatusFilter
import com.azimulkabir.actua.data.ai.CategorySuggestions
import com.azimulkabir.actua.data.transactions.SavedTransactionFilter
import com.azimulkabir.actua.data.transactions.MissingRefs
import com.azimulkabir.actua.data.transactions.TransactionDateRange
import com.azimulkabir.actua.data.transactions.TransactionAmountFilter
import com.azimulkabir.actua.data.transactions.TransactionRefFilter
import com.azimulkabir.actua.data.security.CredentialStore
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.AssistChip
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import androidx.compose.runtime.Composable
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.layout.size
import com.azimulkabir.actua.model.Transaction
import com.azimulkabir.actua.model.Type
import com.azimulkabir.actua.model.Account
import com.azimulkabir.actua.model.CreditCardStatus
import com.azimulkabir.actua.model.LoanStatus
import com.azimulkabir.actua.model.PickerChoices
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import com.azimulkabir.actua.ui.settings.payoffMonthText
import com.azimulkabir.actua.ui.settings.paidOffPercentText
import com.azimulkabir.actua.data.loans.schedule
import androidx.compose.material3.LinearProgressIndicator
import com.azimulkabir.actua.ui.components.ActuaSwitchMenuItem
import com.azimulkabir.actua.ui.components.BalanceVisibility
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.components.formatDate
import com.azimulkabir.actua.ui.components.formatStoredDate
import com.azimulkabir.actua.ui.components.CalculatorAmountState
import com.azimulkabir.actua.ui.components.CompactCalculatorPad
import com.azimulkabir.actua.ui.components.TagNoteSegment
import com.azimulkabir.actua.ui.components.coloredTagText
import com.azimulkabir.actua.ui.components.tagChipBackground
import com.azimulkabir.actua.ui.components.tagChipForeground
import com.azimulkabir.actua.ui.components.tagSegments
import com.azimulkabir.actua.ui.components.rememberActualTagColors
import com.azimulkabir.actua.ui.components.ActuaFormCard
import com.azimulkabir.actua.ui.components.ActuaGroupedItem
import com.azimulkabir.actua.ui.components.ActuaScreenHeader
import com.azimulkabir.actua.ui.components.GroupPosition
import com.azimulkabir.actua.ui.components.HeroFigure
import com.azimulkabir.actua.ui.components.HeroSlab
import com.azimulkabir.actua.ui.components.SheetAction
import com.azimulkabir.actua.ui.components.ActuaSheetTitle
import com.azimulkabir.actua.ui.components.ActuaSheetContent
import com.azimulkabir.actua.ui.components.ActuaSheetCard
import com.azimulkabir.actua.ui.components.ActuaSheetAction
import com.azimulkabir.actua.ui.components.ActuaFormRow
import com.azimulkabir.actua.ui.components.ActuaNoteEditorSheet
import com.azimulkabir.actua.ui.components.ActuaCardDivider
import com.azimulkabir.actua.ui.components.LocalCategoryEmojis
import com.azimulkabir.actua.ui.accounts.LocalAccountEmojis
import com.azimulkabir.actua.data.budget.ActiveTagRepository
import com.azimulkabir.actua.ui.theme.AmountTypography
import com.azimulkabir.actua.ui.theme.Spacing
import com.azimulkabir.actua.ui.theme.danger
import com.azimulkabir.actua.ui.theme.success
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.azimulkabir.actua.R
import com.azimulkabir.actua.util.PrivacyText
import com.azimulkabir.actua.ui.celebrations.LocalCelebrate
import com.azimulkabir.actua.ui.navigation.bottomContentInset
import com.azimulkabir.actua.ui.navigation.floatingBarClearance
import com.azimulkabir.actua.data.preferences.reservesCategoryIconSlot

private val sampleTransactions = listOf(
    Transaction("1", "Today", "Agora Super Shop", "Groceries", "Everyday account", -2_450, true),
    Transaction("2", "Today", "Salary", "Income", "Everyday account", 72_000, true),
    Transaction("3", "Today", "Pathao", "Transport", "Credit card", -380, false),
    Transaction("4", "Yesterday", "DESCO", "Electricity", "Everyday account", -2_700, true),
    Transaction("5", "Yesterday", "Coffee World", "Dining", "Credit card", -620, false),
    Transaction("6", "1 Sep 2026", "Landlord", "Rent", "Everyday account", -35_000, true),
    Transaction("7", "1 Sep 2026", "ISP", "Internet", "Everyday account", -1_500, true),
)

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(
    accountName: String?,
    /** Transactions bank sync just added to this account, marked until the account is left (#1066). */
    newTransactionIds: Set<String> = emptySet(),
    categoryName: String? = null,
    month: String? = null,
    onBack: () -> Unit,
    onEdit: (Transaction) -> Unit,
    modifier: Modifier = Modifier,
    transactions: List<Transaction> = sampleTransactions,
    transactionStatusFilter: TransactionStatusFilter = TransactionStatusFilter.ALL,
    onTransactionStatusFilterChange: (TransactionStatusFilter) -> Unit = {},
    /** Saved filters shown as chips above the status chips; [onSaveFilter] null (account and category views) hides them. */
    savedFilters: List<SavedTransactionFilter> = emptyList(),
    onSaveFilter: ((name: String, search: String, status: TransactionStatusFilter, dateRange: TransactionDateRange, refs: TransactionRefFilter, amount: TransactionAmountFilter) -> Unit)? = null,
    /**
     * Shows the category, amount and AI filters without saved filters, as account registers do. The account filter
     * appears only when [accountName] is null; a single account's register already fixes the account.
     */
    showRefFilters: Boolean = false,
    onRenameFilter: (SavedTransactionFilter, String) -> Unit = { _, _ -> },
    onDeleteFilter: (SavedTransactionFilter) -> Unit = {},
    hideDecimalPlaces: Boolean = false,
    conventionalAmountEntry: Boolean = true,
    groupTransactionsByDate: Boolean = true,
    onGroupTransactionsByDateChange: (Boolean) -> Unit = {},
    hideReconciledTransactions: Boolean = false,
    onHideReconciledTransactionsChange: (Boolean) -> Unit = {},
    onSetCleared: (Transaction, Boolean) -> Unit = { _, _ -> },
    onUnlockTransaction: (Transaction) -> Unit = {},
    onReconcileAccount: (Account, onReconciled: () -> Unit) -> Unit = { _, _ -> },
    onCreateReconciliationAdjustment: (Account, Long, onCreated: () -> Unit) -> Unit = { _, _, _ -> },
    onDelete: (Transaction) -> Unit = {},
    onDuplicate: (Transaction) -> Unit = {},
    swipeRightAction: TransactionSwipeAction = DefaultSwipeRightAction,
    swipeLeftAction: TransactionSwipeAction = DefaultSwipeLeftAction,
    onDuplicateMultiple: (List<Transaction>) -> Unit = {},
    account: Account? = null,
    creditCard: CreditCardStatus? = null,
    loan: LoanStatus? = null,
    loanTarget: Long? = null,
    onSnoozeLoanTarget: ((String?) -> Unit)? = null,
    loanFundingAccounts: List<Account> = emptyList(),
    onRecordLoanPayment: ((LoanPaymentRequest) -> Unit)? = null,
    onSaveAccountNote: (String) -> Unit = {},
    searchTransactions: (suspend (String) -> List<Transaction>)? = null,
    initialSearch: String = "",
    showBackButton: Boolean = true,
    showCurrentBalanceSummary: Boolean = true,
    onShowCurrentBalanceSummaryChange: (Boolean) -> Unit = {},
    showRunningBalance: Boolean = false,
    onShowRunningBalanceChange: (Boolean) -> Unit = {},
    /** Writes the account's transactions as CSV to the chosen document; null hides the menu entry. */
    onExportCsv: ((Account, Uri) -> Unit)? = null,
    /**
     * Writes exactly the given transactions (the rows currently shown, upcoming projections
     * excluded) as CSV to the chosen document; null hides the menu entry.
     */
    onExportShownCsv: ((List<String>, Uri) -> Unit)? = null,
    showNotes: Boolean = true,
    allTransactions: List<Transaction> = transactions,
    onReconcileVisibilityChange: (Boolean) -> Unit = {},
    returnToRootRequest: Int = 0,
    onDeleteMultiple: (List<Transaction>) -> Unit = {},
    onLinkSchedule: (List<Transaction>, String) -> Unit = { _, _ -> },
    onUnlinkSchedule: (List<Transaction>) -> Unit = {},
    onViewSchedule: (String) -> Unit = {},
    onCreateSchedule: ((Transaction) -> Unit)? = null,
    linkableSchedules: List<ScheduleOption> = emptyList(),
    onViewStatements: (() -> Unit)? = null,
    onPayStatement: ((remainingDueCents: Long) -> Unit)? = null,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    upcomingTransactions: List<Transaction> = emptyList(),
    showUpcomingTransactions: Boolean = true,
    onShowUpcomingTransactionsChange: (Boolean) -> Unit = {},
    recurringScheduleIds: Set<String> = emptySet(),
    onUpcomingAction: (Transaction, UpcomingTransactionAction) -> Unit = { _, _ -> },
    hasFab: Boolean = true,
    categoryOptions: List<String> = emptyList(),
    categorizeChoices: PickerChoices = PickerChoices.EMPTY,
    onCategorizeMultiple: (List<Transaction>, String) -> Unit = { _, _ -> },
    onSuggestCategories: ((List<String>, onApplied: () -> Unit) -> Unit)? = null,
    onDraftRule: ((List<String>) -> Unit)? = null,
    accountOptions: List<String> = emptyList(),
    /** Account rows behind [accountOptions]; with [categorizeChoices] they back the category and account filters on the main Transactions tab. */
    accountChoices: PickerChoices = PickerChoices.EMPTY,
    onMoveMultiple: (List<Transaction>, String) -> Unit = { _, _ -> },
    onLabelMultiple: (List<Transaction>, String) -> Unit = { _, _ -> },
    onMergeTransactions: (Transaction, Transaction) -> Unit = { _, _ -> },
    onMakeTransfer: (Transaction, Transaction) -> Unit = { _, _ -> },
    /** A register row to scroll to and briefly highlight when the screen opens, e.g. the other side of a transfer. */
    focusTransactionId: String? = null,
    /** Opens the other side of a transfer: the transaction the sheet is for, then its partner row. Null hides the action. */
    onGoToTransferPartner: ((Transaction, Transaction) -> Unit)? = null,
    // Persist the ID independently of the loaded account (e.g. during activity restoration).
    registerAccountId: String? = account?.id,
    allowNameOnlyRows: Boolean = true,
) {
    val listState = rememberLazyListState()
    // Reveals a reconciled row the account hides, for this visit only, without changing the synced setting.
    var revealHiddenReconciled by remember { mutableStateOf(false) }
    var highlightedId by remember { mutableStateOf<String?>(null) }
    var handledFocusId by remember { mutableStateOf<String?>(null) }
    var search by remember(initialSearch) { mutableStateOf(initialSearch) }
    var showSearch by remember(initialSearch) { mutableStateOf(initialSearch.isNotBlank()) }
    // Focus only on a deliberate tap; loading a saved search must not cover the results with the IME.
    var requestSearchFocus by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    fun closeSearch() {
        search = ""
        showSearch = false
        requestSearchFocus = false
        focusManager.clearFocus()
    }
    var dateRange by remember { mutableStateOf(TransactionDateRange()) }
    var pickingDateRange by remember { mutableStateOf(false) }
    var refFilter by remember { mutableStateOf(TransactionRefFilter()) }
    var amountFilter by remember { mutableStateOf(TransactionAmountFilter()) }
    var describingFilter by remember { mutableStateOf(false) }
    val refFiltersShown = onSaveFilter != null || showRefFilters
    var pickingCategoryFilter by remember { mutableStateOf(false) }
    var pickingAccountFilter by remember { mutableStateOf(false) }
    // While the category and account lists are still loading, nothing counts as missing.
    val savedFilterMissing: (SavedTransactionFilter) -> MissingRefs = { saved ->
        saved.refs.missing(
            hasCategory = { categorizeChoices.choices.isEmpty() || categorizeChoices.choiceById(it) != null },
            hasAccount = { accountChoices.choices.isEmpty() || accountChoices.choiceById(it) != null },
        )
    }
    var savingFilter by remember { mutableStateOf(false) }
    var newFilterName by remember { mutableStateOf("") }
    var managingFilter by remember { mutableStateOf<SavedTransactionFilter?>(null) }
    var renamingFilter by remember { mutableStateOf<SavedTransactionFilter?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var viewed by remember { mutableStateOf<Transaction?>(null) }
    var upcomingMenuFor by remember { mutableStateOf<Transaction?>(null) }
    var selectionModeOn by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    LaunchedEffect(selectionModeOn) { if (!selectionModeOn) selectedIds = emptySet() }
    var bulkMenuOpen by remember { mutableStateOf(false) }
    var showLinkSchedulePicker by remember { mutableStateOf(false) }
    var confirmBulkDelete by remember { mutableStateOf(false) }
    // A bulk edit of reconciled rows waits here for confirmation (#746).
    var pendingReconciledEdit by remember { mutableStateOf<Pair<Int, () -> Unit>?>(null) }
    fun confirmReconciled(rows: List<Transaction>, edit: () -> Unit) {
        val warning = reconciledWarningRes(rows, ReconciledAction.BULK_EDIT)
        if (warning == null) edit() else pendingReconciledEdit = warning to edit
    }
    val toggleCleared = rememberClearedToggle(onSetCleared, onUnlockTransaction)
    var swipeDeleteConfirm by remember { mutableStateOf<Transaction?>(null) }
    // The row a Categorize swipe opened the category list for; null when the list is for the selection.
    var swipeCategorizeTarget by remember { mutableStateOf<Transaction?>(null) }
    val runSwipeAction: (Transaction, TransactionSwipeAction) -> Unit = { transaction, action ->
        when (action) {
            TransactionSwipeAction.NONE -> Unit
            TransactionSwipeAction.EDIT -> onEdit(transaction)
            // A reconciled row (or transfer leg) keeps the confirmation the editor shows before deleting.
            TransactionSwipeAction.DELETE ->
                if (reconciledWarningRes(listOf(transaction), ReconciledAction.DELETE) != null) swipeDeleteConfirm = transaction
                else onDelete(transaction)
            TransactionSwipeAction.TOGGLE_CLEARED -> toggleCleared(transaction)
            TransactionSwipeAction.DUPLICATE -> onDuplicate(transaction)
            TransactionSwipeAction.CATEGORIZE ->
                if (swipeCategorizesDirectly(transaction)) swipeCategorizeTarget = transaction else onEdit(transaction)
        }
    }
    swipeDeleteConfirm?.let { transaction ->
        reconciledWarningRes(listOf(transaction), ReconciledAction.DELETE)?.let { messageRes ->
            ReconciledConfirmDialog(
                messageRes = messageRes,
                onConfirm = { swipeDeleteConfirm = null; onDelete(transaction) },
                onDismiss = { swipeDeleteConfirm = null },
            )
        }
    }
    if (pickingDateRange) {
        DateRangeFilterDialog(
            initial = dateRange,
            onDismiss = { pickingDateRange = false },
            onConfirm = { dateRange = it; pickingDateRange = false },
        )
    }
    if (pickingCategoryFilter) {
        RefFilterPickerDialog(
            title = stringResource(R.string.transactions_filter_category),
            choices = categorizeChoices,
            selectedId = refFilter.categoryId,
            onPick = { refFilter = refFilter.copy(categoryId = it); pickingCategoryFilter = false },
            onDismiss = { pickingCategoryFilter = false },
        )
    }
    if (pickingAccountFilter) {
        RefFilterPickerDialog(
            title = stringResource(R.string.transactions_filter_account),
            choices = accountChoices,
            selectedId = refFilter.accountId,
            onPick = { refFilter = refFilter.copy(accountId = it); pickingAccountFilter = false },
            onDismiss = { pickingAccountFilter = false },
        )
    }
    if (describingFilter && refFiltersShown) {
        NaturalLanguageFilterDialog(
            categories = categorizeChoices,
            // A single account's register sends no account names and never sets an account condition.
            accounts = if (accountName == null) accountChoices else PickerChoices.EMPTY,
            hideDecimalPlaces = hideDecimalPlaces,
            onDismiss = { describingFilter = false },
            onApply = {
                search = it.search
                onTransactionStatusFilterChange(it.status)
                dateRange = it.dateRange
                amountFilter = it.amount
                refFilter = TransactionRefFilter(it.categoryId, it.accountId)
                if (it.search.isNotBlank()) showSearch = true
                describingFilter = false
            },
        )
    }
    if (savingFilter && onSaveFilter != null) {
        AlertDialog(
            onDismissRequest = { savingFilter = false },
            title = { Text(stringResource(R.string.transactions_saved_filter_save)) },
            text = {
                OutlinedTextField(
                    value = newFilterName,
                    onValueChange = { newFilterName = it },
                    label = { Text(stringResource(R.string.transactions_saved_filter_name)) },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    enabled = newFilterName.isNotBlank(),
                    onClick = {
                        onSaveFilter(newFilterName.trim(), search.trim(), transactionStatusFilter, dateRange, refFilter, amountFilter)
                        savingFilter = false
                    },
                ) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = { TextButton(onClick = { savingFilter = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    managingFilter?.let { saved ->
        AlertDialog(
            onDismissRequest = { managingFilter = null },
            title = { Text(saved.name) },
            text = if (savedFilterMissing(saved).any) {
                { Text(stringResource(R.string.transactions_saved_filter_missing)) }
            } else null,
            confirmButton = {
                TextButton(onClick = { newFilterName = saved.name; renamingFilter = saved; managingFilter = null }) {
                    Text(stringResource(R.string.transactions_saved_filter_rename))
                }
            },
            dismissButton = {
                TextButton(onClick = { onDeleteFilter(saved); managingFilter = null }) {
                    Text(stringResource(R.string.action_delete))
                }
            },
        )
    }
    renamingFilter?.let { saved ->
        AlertDialog(
            onDismissRequest = { renamingFilter = null },
            title = { Text(stringResource(R.string.transactions_saved_filter_rename)) },
            text = {
                OutlinedTextField(
                    value = newFilterName,
                    onValueChange = { newFilterName = it },
                    label = { Text(stringResource(R.string.transactions_saved_filter_name)) },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    enabled = newFilterName.isNotBlank(),
                    onClick = { onRenameFilter(saved, newFilterName.trim()); renamingFilter = null },
                ) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = { TextButton(onClick = { renamingFilter = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    var showCategorizePicker by remember { mutableStateOf(false) }
    var showMovePicker by remember { mutableStateOf(false) }
    var showLabelPicker by remember { mutableStateOf(false) }
    var newTagName by remember { mutableStateOf("") }
    var tagVersion by remember { mutableStateOf(0L) }
    val celebrate = LocalCelebrate.current
    var reconcileOpen by remember(account?.id) { mutableStateOf(false) }
    LaunchedEffect(reconcileOpen) { onReconcileVisibilityChange(reconcileOpen) }
    DisposableEffect(Unit) {
        onDispose { onReconcileVisibilityChange(false) }
    }
    RootRequestEffect(returnToRootRequest) {
        when {
            viewed != null -> viewed = null
            showSearch -> closeSearch()
            else -> listState.animateScrollToItem(0)
        }
    }
    var accountNote by remember(account) { mutableStateOf(account?.note.orEmpty()) }
    val context = LocalContext.current
    val exportCsvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null && account != null) onExportCsv?.invoke(account, uri)
    }
    val tagColors = rememberActualTagColors(transactions)
    val tagRepository = remember(context) { ActiveTagRepository(context) }
    val availableTags = remember(tagVersion) { tagRepository.tags(tagVersion) }
    val accountDetailPreferences = remember(context) {
        context.applicationContext.getSharedPreferences(
            "account_detail_preferences",
            android.content.Context.MODE_PRIVATE,
        )
    }
    var showAccountNotes by remember(account?.id) {
        mutableStateOf(account?.let {
            accountDetailPreferences.getBoolean("show_notes_${it.id}", true)
        } ?: true)
    }
    var showCreditCardSection by remember(account?.id) {
        mutableStateOf(account?.let {
            accountDetailPreferences.getBoolean("show_credit_card_section_${it.id}", true)
        } ?: true)
    }

    var searchResults by remember { mutableStateOf<List<Transaction>>(emptyList()) }
    var completedQuery by remember { mutableStateOf<String?>(null) }
    var searchError by remember { mutableStateOf(false) }
    var searchAttempt by remember { mutableStateOf(0) }
    val query = search.trim()
    LaunchedEffect(query, transactions, searchTransactions, searchAttempt) {
        completedQuery = null
        searchError = false
        if (query.isNotEmpty() && searchTransactions != null) {
            delay(200)
            try {
                searchResults = searchTransactions(query)
                completedQuery = query
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                searchError = true
            }
        }
    }
    val searchingDatabase = query.isNotEmpty() && searchTransactions != null
    val searchUnresolved = searchingDatabase && completedQuery != query
    val candidates = if (searchingDatabase) {
        if (!searchUnresolved) searchResults else emptyList()
    } else transactions
    // Upcoming rows are a display-only projection: they're merged in here (and re-sorted, since
    // `transactions` is already newest-first) rather than upstream, so search results, the
    // reconciliation register, and running-balance folds never see synthetic rows.
    val candidatesWithUpcoming = remember(candidates, showUpcomingTransactions, upcomingTransactions, searchingDatabase, transactionStatusFilter) {
        if (!searchingDatabase && showUpcomingTransactions && transactionStatusFilter == TransactionStatusFilter.ALL && upcomingTransactions.isNotEmpty()) {
            (candidates + upcomingTransactions).sortedByDescending { it.date }
        } else candidates
    }
    // `candidatesWithUpcoming`/filters change far less often than this composable recomposes
    // (e.g. every row tap in selection mode), so this needs its own remember rather than
    // recomputing the filter over the whole transaction list on every recomposition.
    val visible = remember(candidatesWithUpcoming, accountName, registerAccountId, allowNameOnlyRows, categoryName, month, hideReconciledTransactions, revealHiddenReconciled, transactionStatusFilter, searchingDatabase, query, dateRange, refFilter, amountFilter) {
        candidatesWithUpcoming.filter {
            matchesRegisterAccount(it, accountName, registerAccountId, allowNameOnlyRows) &&
                (categoryName == null || inCategory(it, categoryName)) &&
                (month == null || it.date.filter(Char::isDigit).startsWith(month.replace("-", ""))) &&
                dateRange.containsStored(it.date) &&
                refFilter.matches(it) &&
                amountFilter.matches(it) &&
                !hiddenAsReconciled(it, transactionStatusFilter, hideReconciledTransactions && !revealHiddenReconciled) &&
                (searchingDatabase || query.isEmpty() ||
                    (listOf(it.payee, it.category, it.account, it.notes, it.transferAccount.orEmpty()) +
                        it.splits.flatMap { split -> listOf(split.payee, split.notes, split.category) })
                        .any { text -> text.contains(query, ignoreCase = true) })
        }
    }
    // Upcoming rows are a display projection of schedules, not transactions, so they never export.
    val shownTransactionIds = remember(visible) { visible.filterNot { it.isUpcoming }.map { it.id } }
    val exportShownLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) onExportShownCsv?.invoke(shownTransactionIds, uri)
    }
    // A single account's whole register already has "Export to CSV"; this entry is for what a
    // filter or search narrowed down, and for views that span accounts or a category.
    val currentFilterActive = query.isNotEmpty() || transactionStatusFilter != TransactionStatusFilter.ALL ||
        dateRange.isActive || refFilter.isActive || amountFilter.isActive
    val filtersActive = currentFilterActive || hideReconciledTransactions || categoryName != null || month != null
    fun clearFilters() {
        closeSearch()
        dateRange = TransactionDateRange()
        refFilter = TransactionRefFilter()
        amountFilter = TransactionAmountFilter()
        if (transactionStatusFilter != TransactionStatusFilter.ALL) onTransactionStatusFilterChange(TransactionStatusFilter.ALL)
        // The caller's account/category/month, stored filters and display preferences remain unchanged.
    }
    val postedSummary = remember(visible, categoryName, refFilter.categoryId) {
        registerSummary(visible, categoryName, refFilter.categoryId)
    }
    // Otherwise re-grouped inside the LazyColumn content block on every recomposition of this
    // screen (e.g. every selection-mode tap), not just when `visible` actually changes.
    val groupedByDate = remember(visible) { visible.groupBy { it.date } }
    // Opening the other side of a transfer: show the row if a filter or the reconciled setting hides it, scroll to
    // it, and highlight it for a moment.
    LaunchedEffect(focusTransactionId, visible) {
        val id = focusTransactionId ?: return@LaunchedEffect
        if (handledFocusId == id) return@LaunchedEffect
        val index = registerItemIndex(account != null, groupTransactionsByDate, visible, groupedByDate, id,
            hasBankBalanceNotice = account?.let(::bankBalanceDifference) != null)
        if (index == null) {
            if (transactionStatusFilter != TransactionStatusFilter.ALL) onTransactionStatusFilterChange(TransactionStatusFilter.ALL)
            else if (hideReconciledTransactions && !revealHiddenReconciled) revealHiddenReconciled = true
            return@LaunchedEffect
        }
        handledFocusId = id
        // One row up keeps the date header (or the row above) in view with the target.
        listState.scrollToItem((index - 1).coerceAtLeast(0))
        highlightedId = id
        delay(3_000)
        highlightedId = null
    }
    val selectedTransactions = remember(visible, selectedIds) { visible.filter { it.id in selectedIds } }
    // Selection order, not list order: on a tie Actual keeps the second transaction picked.
    val mergePair = remember(visible, selectedIds) {
        val byId = visible.associateBy { it.id }
        mergeablePair(selectedIds.mapNotNull(byId::get))
    }
    val transferPair = remember(visible, selectedIds) {
        val byId = visible.associateBy { it.id }
        transferablePair(selectedIds.mapNotNull(byId::get))
    }
    // An account's register shows the account balance after each row. A category list has no balance of its
    // own, so it shows the running total of exactly the rows listed (Actua only; see categoryRunningBalances).
    val runningBalances = remember(allTransactions, visible, accountName, registerAccountId, allowNameOnlyRows, categoryName, showRunningBalance) {
        when {
            !showRunningBalance -> emptyMap()
            categoryName != null -> categoryRunningBalances(visible, categoryName)
            accountName != null -> accountRunningBalances(allTransactions, accountName, registerAccountId, allowNameOnlyRows)
            else -> emptyMap()
        }
    }

    AnimatedContent(
        targetState = reconcileOpen && account != null,
        transitionSpec = {
            if (targetState) {
                (fadeIn(tween(220)) + slideInHorizontally(tween(300)) { it / 5 }) togetherWith
                    (fadeOut(tween(140)) + slideOutHorizontally(tween(220)) { -it / 10 })
            } else {
                (fadeIn(tween(220)) + slideInHorizontally(tween(300)) { -it / 5 }) togetherWith
                    (fadeOut(tween(140)) + slideOutHorizontally(tween(220)) { it / 10 })
            // Reconciliation and the register are both large trees. Only their layers should
            // move during navigation; interpolating bounds causes avoidable list remeasurement.
            }.using(SizeTransform(sizeAnimationSpec = { _, _ -> snap() }, clip = false))
        },
        label = "Reconcile navigation motion",
    ) { showingReconcile ->
    if (showingReconcile && account != null) {
        ReconcileAccountScreen(
            modifier = modifier,
            account = account,
            // Otherwise re-filtered on every recomposition of this AnimatedContent branch, not
            // just when `transactions`/`account` actually change.
            transactions = remember(transactions, account.id, account.name, allowNameOnlyRows) {
                transactions.filter { matchesRegisterAccount(it, account.name, account.id, allowNameOnlyRows) }
            },
            // Reconciliation always shows exact cents, even when normal lists hide decimals.
            hideDecimalPlaces = false,
            conventionalAmountEntry = conventionalAmountEntry,
            onBack = { reconcileOpen = false },
            onSetCleared = onSetCleared,
            onReconcile = { onReconcileAccount(account) { reconcileOpen = false; celebrate() } },
            onCreateAdjustment = { difference, onCreated -> onCreateReconciliationAdjustment(account, difference, onCreated) },
        )
    } else Column(modifier = modifier.fillMaxSize()) {
        ActuaScreenHeader(
            title = categoryName ?: accountName
                ?: if (showBackButton) stringResource(R.string.transactions_all_accounts)
                else stringResource(R.string.transactions_title),
            onBack = if (showBackButton) onBack else null,
            titleEmoji = account?.takeIf { categoryName == null }?.let { LocalAccountEmojis.current[it.id] },
        ) {
            Surface(
                // Flat drops the tinted, raised pill behind the header actions.
                shape = MaterialTheme.shapes.extraLarge,
                // The same bare actions as every other screen's header.
                    color = androidx.compose.ui.graphics.Color.Transparent,
                tonalElevation = if (isFlatLayout()) 0.dp else 2.dp,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        if (showSearch) closeSearch()
                        else { requestSearchFocus = true; showSearch = true }
                    }) {
                        Icon(if (showSearch) Icons.Outlined.Close else Icons.Outlined.Search,
                            contentDescription = stringResource(if (showSearch) R.string.g080_tx_close_search else R.string.transactions_search))
                    }
                    androidx.compose.foundation.layout.Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.transactions_options))
                        }
                        // Styled and folded like the Budget menu: account actions, the view switches under Display, then exports.
                        var displayExpanded by remember(menuOpen) { mutableStateOf(false) }
                        ActuaRaisedDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            account?.takeIf { !it.closed }?.let {
                                ActuaMenuItem(stringResource(R.string.transactions_reconcile), Icons.Outlined.Lock) {
                                    menuOpen = false; reconcileOpen = true
                                }
                                HorizontalDivider()
                            }
                            ActuaExpandableMenuItem(
                                label = stringResource(R.string.transactions_menu_display),
                                icon = Icons.Outlined.Tune,
                                expanded = displayExpanded,
                                onToggle = { displayExpanded = !displayExpanded },
                            )
                            if (displayExpanded) {
                                ActuaSwitchMenuItem(stringResource(R.string.transactions_group_by_date), groupTransactionsByDate,
                                    onGroupTransactionsByDateChange, icon = Icons.Outlined.CalendarToday, indented = true)
                                ActuaSwitchMenuItem(stringResource(R.string.transactions_show_upcoming), showUpcomingTransactions,
                                    onShowUpcomingTransactionsChange, icon = Icons.Outlined.Upcoming, indented = true)
                                // The All Accounts list and an account each have a synced hide-reconciled switch (Actual 26.11).
                                if (account != null || (categoryName == null && month == null)) {
                                    ActuaSwitchMenuItem(stringResource(R.string.transactions_hide_reconciled), hideReconciledTransactions,
                                        onHideReconciledTransactionsChange, icon = Icons.Outlined.VisibilityOff, indented = true)
                                }
                                if (categoryName != null && account == null) {
                                    ActuaSwitchMenuItem(stringResource(R.string.transactions_running_total_category), showRunningBalance,
                                        onShowRunningBalanceChange, icon = Icons.Outlined.Timeline, indented = true)
                                }
                                account?.let { selectedAccount ->
                                    ActuaSwitchMenuItem(stringResource(R.string.transactions_show_balance_summary), showCurrentBalanceSummary,
                                        onShowCurrentBalanceSummaryChange, icon = Icons.Outlined.AccountBalanceWallet, indented = true)
                                    ActuaSwitchMenuItem(stringResource(R.string.transactions_running_balance), showRunningBalance,
                                        onShowRunningBalanceChange, icon = Icons.Outlined.Timeline, indented = true)
                                    if (showNotes) {
                                        ActuaSwitchMenuItem(stringResource(R.string.transactions_show_notes), showAccountNotes, onCheckedChange = { show ->
                                            showAccountNotes = show
                                            accountDetailPreferences.edit()
                                                .putBoolean("show_notes_${selectedAccount.id}", show).apply()
                                        }, icon = Icons.AutoMirrored.Outlined.Notes, indented = true)
                                    }
                                    if (creditCard != null) {
                                        ActuaSwitchMenuItem(stringResource(R.string.transactions_show_credit_card), showCreditCardSection, onCheckedChange = { show ->
                                            showCreditCardSection = show
                                            accountDetailPreferences.edit()
                                                .putBoolean("show_credit_card_section_${selectedAccount.id}", show).apply()
                                        }, icon = Icons.Outlined.CreditCard, indented = true)
                                    }
                                }
                            }
                            val showExport = account != null && onExportCsv != null
                            val showExportShown = onExportShownCsv != null && shownTransactionIds.isNotEmpty() && (account == null || filtersActive)
                            if (showExport || showExportShown) HorizontalDivider()
                            if (showExport) {
                                val exportFileName = stringResource(R.string.transactions_export_csv_filename, account!!.name)
                                ActuaMenuItem(stringResource(R.string.transactions_export_csv), Icons.Outlined.FileDownload) {
                                    menuOpen = false
                                    exportCsvLauncher.launch(exportFileName)
                                }
                            }
                            if (showExportShown) {
                                val exportShownFileName = stringResource(R.string.transactions_export_shown_csv_filename)
                                ActuaMenuItem(stringResource(R.string.transactions_export_shown_csv), Icons.Outlined.FileDownload) {
                                    menuOpen = false
                                    exportShownLauncher.launch(exportShownFileName)
                                }
                            }
                        }
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = showSearch,
            enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { -it / 3 },
            exit = fadeOut(tween(120)) + slideOutVertically(tween(180)) { -it / 3 },
        ) {
            val focus = remember { FocusRequester() }
            LaunchedEffect(requestSearchFocus) {
                if (requestSearchFocus) {
                    focus.requestFocus()
                    requestSearchFocus = false
                }
            }
            OutlinedTextField(
                value = search, onValueChange = { search = it },
                label = { Text(stringResource(R.string.transactions_search)) }, singleLine = true,
                trailingIcon = if (search.isNotEmpty()) ({
                    IconButton(onClick = { search = "" }) {
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.widget_clear_search))
                    }
                }) else null,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).focusRequester(focus),
            )
        }
        AnimatedVisibility(
            visible = selectionModeOn,
            enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { -it / 3 },
            exit = fadeOut(tween(120)) + slideOutVertically(tween(180)) { -it / 3 },
        ) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (selectedTransactions.isEmpty()) stringResource(R.string.transactions_tap_to_select)
                        else pluralStringResource(R.plurals.transactions_selected, selectedTransactions.size, selectedTransactions.size),
                        modifier = Modifier.weight(1f),
                        fontWeight = FontWeight.SemiBold,
                    )
                    TextButton(onClick = { selectionModeOn = false }) { Text(stringResource(R.string.action_cancel)) }
                    IconButton(onClick = { showCategorizePicker = true }, enabled = selectedTransactions.isNotEmpty()) {
                        Icon(Icons.Outlined.Category, contentDescription = stringResource(R.string.transactions_categorize))
                    }
                    IconButton(onClick = { newTagName = ""; showLabelPicker = true }, enabled = selectedTransactions.isNotEmpty()) {
                        Icon(Icons.Outlined.Sell, contentDescription = stringResource(R.string.transactions_label))
                    }
                    androidx.compose.foundation.layout.Box {
                        IconButton(onClick = { bulkMenuOpen = true }, enabled = selectedTransactions.isNotEmpty()) {
                            Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.transactions_more_actions))
                        }
                        ActuaRaisedDropdownMenu(expanded = bulkMenuOpen, onDismissRequest = { bulkMenuOpen = false }) {
                            if (onSuggestCategories != null && transactionStatusFilter == TransactionStatusFilter.UNCATEGORIZED) {
                                val eligible = selectedTransactions.filter(CategorySuggestions::canSelect)
                                if (eligible.isNotEmpty()) {
                                    DropdownMenuItem(text = { Text(stringResource(R.string.category_ai_title)) }, leadingIcon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null) }, onClick = {
                                        bulkMenuOpen = false
                                        onSuggestCategories(eligible.map { it.id }) { selectionModeOn = false }
                                    })
                                }
                            }
                            if (onDraftRule != null) {
                                DropdownMenuItem(text = { Text(stringResource(R.string.rule_ai_action)) }, leadingIcon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null) }, onClick = {
                                    bulkMenuOpen = false
                                    onDraftRule(selectedTransactions.map { it.id })
                                })
                            }
                            if (selectedTransactions.size == 1) {
                                DropdownMenuItem(text = { Text(stringResource(R.string.action_edit)) }, onClick = {
                                    bulkMenuOpen = false
                                    selectionModeOn = false
                                    onEdit(selectedTransactions.first())
                                })
                            }
                            DropdownMenuItem(text = { Text(stringResource(R.string.transactions_mark_cleared)) }, onClick = {
                                bulkMenuOpen = false
                                bulkClearedTargets(selectedTransactions, cleared = true).forEach { onSetCleared(it, true) }
                            })
                            DropdownMenuItem(text = { Text(stringResource(R.string.transactions_mark_uncleared)) }, onClick = {
                                bulkMenuOpen = false
                                bulkClearedTargets(selectedTransactions, cleared = false).forEach { onSetCleared(it, false) }
                            })
                            DropdownMenuItem(text = { Text(stringResource(R.string.action_duplicate)) }, onClick = {
                                bulkMenuOpen = false
                                onDuplicateMultiple(selectedTransactions)
                                selectionModeOn = false
                            })
                            DropdownMenuItem(text = { Text(stringResource(R.string.action_move)) }, onClick = {
                                bulkMenuOpen = false
                                showMovePicker = true
                            })
                            DropdownMenuItem(text = { Text(stringResource(R.string.transactions_link_schedule)) }, onClick = {
                                bulkMenuOpen = false
                                showLinkSchedulePicker = true
                            })
                            if (onCreateSchedule != null && selectedTransactions.size == 1) {
                                val source = selectedTransactions.first()
                                val available = com.azimulkabir.actua.data.schedules.SchedulePrefill.isAvailable(source)
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(
                                                if (available) R.string.transactions_create_schedule
                                                else R.string.transactions_create_schedule_unavailable,
                                            ),
                                        )
                                    },
                                    enabled = available,
                                    onClick = {
                                        bulkMenuOpen = false
                                        selectionModeOn = false
                                        onCreateSchedule(source)
                                    },
                                )
                            }
                            if (selectedTransactions.any { it.scheduleId != null }) {
                                DropdownMenuItem(text = { Text(stringResource(R.string.transactions_unlink_schedule)) }, onClick = {
                                    bulkMenuOpen = false
                                    onUnlinkSchedule(selectedTransactions.filter { it.scheduleId != null })
                                    selectionModeOn = false
                                })
                            }
                            if (selectedTransactions.size == 1) {
                                selectedTransactions.first().scheduleId?.let { scheduleId ->
                                    DropdownMenuItem(text = { Text(stringResource(R.string.transactions_view_schedule)) }, onClick = {
                                        bulkMenuOpen = false
                                        selectionModeOn = false
                                        onViewSchedule(scheduleId)
                                    })
                                }
                            }
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.transactions_merge)) },
                                enabled = mergePair != null,
                                onClick = {
                                    bulkMenuOpen = false
                                    mergePair?.let { (first, second) ->
                                        confirmReconciled(listOf(first, second)) {
                                            onMergeTransactions(first, second)
                                            selectionModeOn = false
                                        }
                                    }
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.transactions_make_transfer)) },
                                enabled = transferPair != null,
                                onClick = {
                                    bulkMenuOpen = false
                                    transferPair?.let { (first, second) ->
                                        confirmReconciled(listOf(first, second)) {
                                            onMakeTransfer(first, second)
                                            selectionModeOn = false
                                        }
                                    }
                                },
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) },
                                onClick = { bulkMenuOpen = false; confirmBulkDelete = true },
                            )
                        }
                    }
                }
                if (selectedTransactions.size > 1) {
                    val totalCents = selectedTransactions.sumOf { it.amountCents }
                    Text(
                        stringResource(
                            R.string.transactions_selection_total,
                            formatMoneyCents(totalCents, hideDecimalPlaces, showPositiveSign = true),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                }
            }
        }
        if (searchUnresolved) {
            Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.screenHorizontal), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(if (searchError) R.string.g080_tx_search_failed else R.string.search_searching),
                    modifier = Modifier.weight(1f).padding(vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite })
                if (searchError) TextButton(onClick = { searchAttempt++ }) { Text(stringResource(R.string.g080_tx_retry)) }
            }
        }
        if (onSaveFilter != null) {
            val currentSaved = savedFilters.any { it.search == search.trim() && it.status == transactionStatusFilter && it.dateRange == dateRange && it.refs == refFilter && it.amount == amountFilter }
            if (savedFilters.isNotEmpty() || currentFilterActive) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    savedFilters.forEach { saved ->
                        val selected = saved.search == search.trim() && saved.status == transactionStatusFilter && saved.dateRange == dateRange && saved.refs == refFilter && saved.amount == amountFilter
                        val missing = savedFilterMissing(saved)
                        val missingDescription = stringResource(R.string.transactions_saved_filter_missing_description, saved.name)
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                            border = when {
                                missing.any -> androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                                selected -> null
                                else -> androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            },
                            modifier = Modifier.combinedClickable(
                                role = Role.Button,
                                onClickLabel = stringResource(R.string.transactions_saved_filter_apply),
                                onLongClickLabel = stringResource(R.string.transactions_saved_filter_manage),
                                onClick = {
                                    // A filter whose category or account was deleted can't reproduce its results, so it
                                    // opens the rename/delete dialog (which says why) instead of applying a partial filter.
                                    if (missing.any) managingFilter = saved
                                    else {
                                        search = saved.search
                                        showSearch = saved.search.isNotBlank()
                                        onTransactionStatusFilterChange(saved.status)
                                        dateRange = saved.dateRange
                                        refFilter = saved.refs
                                        amountFilter = saved.amount
                                    }
                                },
                                onLongClick = { managingFilter = saved },
                            ).then(if (missing.any) Modifier.semantics { contentDescription = missingDescription } else Modifier),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                if (missing.any) {
                                    Icon(
                                        Icons.Outlined.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                Text(
                                    saved.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (missing.any) MaterialTheme.colorScheme.error else Color.Unspecified,
                                )
                            }
                        }
                    }
                    if (currentFilterActive && !currentSaved) {
                        TextButton(onClick = { newFilterName = ""; savingFilter = true }) {
                            Text(stringResource(R.string.transactions_saved_filter_save))
                        }
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (currentFilterActive) {
                AssistChip(onClick = ::clearFilters, label = { Text(stringResource(R.string.g080_tx_clear_filters)) },
                    leadingIcon = { Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(18.dp)) })
            }
            if (refFiltersShown) {
                val aiContext = LocalContext.current
                if (remember(aiContext) { CredentialStore(aiContext) }.receiptAiEnabled) {
                    AssistChip(
                        onClick = { describingFilter = true },
                        label = { Text(stringResource(R.string.filter_ai_chip)) },
                        leadingIcon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    )
                }
            }
            FilterChip(
                selected = transactionStatusFilter == TransactionStatusFilter.ALL,
                onClick = { onTransactionStatusFilterChange(TransactionStatusFilter.ALL) },
                label = { Text(stringResource(R.string.transactions_filter_all)) }
            )
            FilterChip(
                selected = transactionStatusFilter == TransactionStatusFilter.UNCATEGORIZED,
                onClick = { onTransactionStatusFilterChange(TransactionStatusFilter.UNCATEGORIZED) },
                label = { Text(stringResource(R.string.transactions_filter_uncategorized)) }
            )
            FilterChip(
                selected = transactionStatusFilter == TransactionStatusFilter.UNCLEARED,
                onClick = { onTransactionStatusFilterChange(TransactionStatusFilter.UNCLEARED) },
                label = { Text(stringResource(R.string.transactions_filter_uncleared)) }
            )
            FilterChip(
                selected = transactionStatusFilter == TransactionStatusFilter.CLEARED,
                onClick = { onTransactionStatusFilterChange(TransactionStatusFilter.CLEARED) },
                label = { Text(stringResource(R.string.transactions_filter_cleared)) }
            )
            FilterChip(
                selected = transactionStatusFilter == TransactionStatusFilter.RECONCILED,
                onClick = { onTransactionStatusFilterChange(TransactionStatusFilter.RECONCILED) },
                label = { Text(stringResource(R.string.transactions_filter_reconciled)) }
            )
            val rangeLabel = dateRangeLabel(dateRange)
            FilterChip(
                selected = dateRange.isActive,
                onClick = { pickingDateRange = true },
                label = { Text(rangeLabel ?: stringResource(R.string.transactions_filter_date_range)) },
                leadingIcon = { Icon(Icons.Outlined.DateRange, contentDescription = null, modifier = Modifier.size(18.dp)) },
                trailingIcon = if (dateRange.isActive) {
                    {
                        Icon(
                            Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.transactions_filter_date_range_clear),
                            modifier = Modifier.size(18.dp).clickable(role = Role.Button) { dateRange = TransactionDateRange() },
                        )
                    }
                } else null,
            )
            if (refFiltersShown) {
                RefFilterChip(
                    label = stringResource(R.string.transactions_filter_category),
                    selectedLabel = refFilter.categoryId?.let { categorizeChoices.choiceById(it)?.label },
                    active = refFilter.categoryId != null,
                    onClick = { pickingCategoryFilter = true },
                    onClear = { refFilter = refFilter.copy(categoryId = null) },
                )
                if (accountName == null) {
                    RefFilterChip(
                        label = stringResource(R.string.transactions_filter_account),
                        selectedLabel = refFilter.accountId?.let { accountChoices.choiceById(it)?.label },
                        active = refFilter.accountId != null,
                        onClick = { pickingAccountFilter = true },
                        onClear = { refFilter = refFilter.copy(accountId = null) },
                    )
                }
                if (amountFilter.isActive) {
                    val amountLabel = amountFilterLabel(amountFilter, hideDecimalPlaces)
                    RefFilterChip(
                        label = stringResource(R.string.filter_amount),
                        selectedLabel = amountLabel,
                        active = true,
                        onClick = {},
                        onClear = { amountFilter = TransactionAmountFilter() },
                    )
                }
            }
        }
        val haptics = com.azimulkabir.actua.ui.components.rememberActuaHaptics()
        val flatLayout = isFlatLayout()
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { haptics.refresh(); onRefresh() },
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = bottomContentInset(hasFab)),
            ) {
                account?.let { selectedAccount ->
                    item("account-details") {
                        AccountDetails(
                            selectedAccount,
                            creditCard,
                            accountNote,
                            { savedNote -> accountNote = savedNote; onSaveAccountNote(savedNote) },
                            hideDecimalPlaces,
                            showCurrentBalanceSummary,
                            showNotes && showAccountNotes,
                            onViewStatements,
                            showCreditCardSection,
                            onPayStatement,
                            loan,
                            loanFundingAccounts,
                            onRecordLoanPayment,
                            loanTarget,
                            onSnoozeLoanTarget,
                        )
                    }
                    bankBalanceDifference(selectedAccount)?.let { difference ->
                        item("bank-balance-notice") {
                            BankBalanceNotice(selectedAccount, difference, hideDecimalPlaces, onMatchBank = {
                                onCreateReconciliationAdjustment(selectedAccount, difference) {}
                            })
                        }
                    }
                }
                if (!searchUnresolved) item("transaction-total") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screenHorizontal, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            pluralStringResource(R.plurals.transactions_count, postedSummary.count, postedSummary.count),
                            modifier = Modifier.weight(1f).padding(end = Spacing.sm),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Column(horizontalAlignment = Alignment.End) {
                            Text(stringResource(if (categoryName != null || refFilter.categoryId != null)
                                R.string.g080_tx_category_net else R.string.g080_tx_net),
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Amount(postedSummary.netCents, FontWeight.Bold, hideDecimalPlaces)
                        }
                    }
                }
                if (visible.isEmpty() && !searchUnresolved) item("empty-transactions") {
                    Text(
                        when {
                            search.isNotBlank() -> stringResource(R.string.search_no_matching_transactions)
                            transactionStatusFilter == TransactionStatusFilter.UNCATEGORIZED -> stringResource(R.string.transactions_empty_uncategorized)
                            transactionStatusFilter == TransactionStatusFilter.UNCLEARED -> stringResource(R.string.transactions_empty_uncleared)
                            transactionStatusFilter == TransactionStatusFilter.CLEARED -> stringResource(R.string.transactions_empty_cleared)
                            transactionStatusFilter == TransactionStatusFilter.RECONCILED -> stringResource(R.string.transactions_empty_reconciled)
                            currentFilterActive -> stringResource(R.string.search_no_matching_transactions)
                            hideReconciledTransactions -> stringResource(R.string.transactions_empty_unreconciled)
                            else -> stringResource(R.string.transactions_empty)
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(Spacing.screenHorizontal),
                    )
                }
                if (groupTransactionsByDate) {
                    groupedByDate.forEach { (date, transactions) ->
                        stickyHeader(key = date) {
                            // Sticky, so it keeps an opaque background under the day label: the page in
                            // Card, a full-width date band in Flat with the label over the row text.
                            Text(formatTransactionDate(date), style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = (if (flatLayout) {
                                    Modifier.fillMaxWidth().background(actuaFlatBandColor())
                                        .padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.sm)
                                } else {
                                    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)
                                        .padding(start = Spacing.screenHorizontal + Spacing.xs, end = Spacing.screenHorizontal,
                                            top = Spacing.md, bottom = Spacing.xs)
                                }).semantics { heading() })
                        }
                        itemsIndexed(transactions, key = { _, transaction -> transaction.id }) { index, transaction ->
                            // Every visible row reads the same `selectedIds` set, so a plain
                            // `transaction.id in selectedIds` recomposes every visible row on any
                            // selection toggle. derivedStateOf only reports a change (and thus only
                            // recomposes) the row(s) whose membership actually flipped.
                            val isSelected by remember(transaction.id) { derivedStateOf { transaction.id in selectedIds } }
                            ActuaGroupedItem(GroupPosition.of(index, transactions.size), dividerInset = TRANSACTION_DIVIDER_INSET) {
                                SwipeableTransactionRow(transaction, selectionModeOn, swipeRightAction, swipeLeftAction, runSwipeAction) { swipeActions ->
                                TransactionRow(transaction, hideDecimalPlaces, showDate = false, swipeActions = swipeActions,
                                    onClick = {
                                        if (transaction.isUpcoming) {
                                            if (!selectionModeOn) upcomingMenuFor = transaction
                                        } else if (selectionModeOn) {
                                            selectedIds = selectedIds.toggle(transaction.id)
                                        } else viewed = transaction
                                    },
                                    showAccount = accountName == null,
                                    onLongClick = {
                                        if (!transaction.isUpcoming) {
                                            if (selectionModeOn) selectedIds = selectedIds.toggle(transaction.id)
                                            else {
                                                selectionModeOn = true
                                                selectedIds = setOf(transaction.id)
                                            }
                                        }
                                    },
                                    onClearedClick = { toggleCleared(transaction) }, tagColors = tagColors,
                                    selectionMode = selectionModeOn, selected = isSelected,
                                    isNew = transaction.id in newTransactionIds, highlighted = transaction.id == highlightedId,
                                    runningBalanceCents = runningBalances[transaction.id], showDivider = false,
                                    onGoToOtherSide = onGoToTransferPartner?.takeIf { transaction.transferTransactionId != null }?.let { go ->
                                        { transferPartner(transaction, allTransactions)?.let { partner -> go(transaction, partner) }; Unit }
                                    })
                                }
                            }
                        }
                    }
                } else {
                    itemsIndexed(visible, key = { _, transaction -> transaction.id }) { index, transaction ->
                        val isSelected by remember(transaction.id) { derivedStateOf { transaction.id in selectedIds } }
                        ActuaGroupedItem(GroupPosition.of(index, visible.size), dividerInset = TRANSACTION_DIVIDER_INSET) {
                            SwipeableTransactionRow(transaction, selectionModeOn, swipeRightAction, swipeLeftAction, runSwipeAction) { swipeActions ->
                            TransactionRow(transaction, hideDecimalPlaces, showDate = true, swipeActions = swipeActions,
                                onClick = {
                                    if (transaction.isUpcoming) {
                                        if (!selectionModeOn) upcomingMenuFor = transaction
                                    } else if (selectionModeOn) {
                                        selectedIds = selectedIds.toggle(transaction.id)
                                    } else viewed = transaction
                                },
                                showAccount = accountName == null,
                                onLongClick = {
                                    if (!transaction.isUpcoming) {
                                        if (selectionModeOn) selectedIds = selectedIds.toggle(transaction.id)
                                        else {
                                            selectionModeOn = true
                                            selectedIds = setOf(transaction.id)
                                        }
                                    }
                                },
                                onClearedClick = { toggleCleared(transaction) }, tagColors = tagColors,
                                selectionMode = selectionModeOn, selected = isSelected,
                                isNew = transaction.id in newTransactionIds, highlighted = transaction.id == highlightedId,
                                    runningBalanceCents = runningBalances[transaction.id], showDivider = false,
                                    onGoToOtherSide = onGoToTransferPartner?.takeIf { transaction.transferTransactionId != null }?.let { go ->
                                        { transferPartner(transaction, allTransactions)?.let { partner -> go(transaction, partner) }; Unit }
                                    })
                            }
                        }
                    }
                }
            }
        }
    }
    }
    viewed?.let { transaction ->
        TransactionDetailsSheet(
            transaction = transaction,
            hideDecimalPlaces = hideDecimalPlaces,
            onDismiss = { viewed = null },
            onEdit = { viewed = null; onEdit(transaction) },
            onDelete = { viewed = null; onDelete(transaction) },
            onDuplicate = { viewed = null; onDuplicate(transaction) },
            tagColors = tagColors,
            onGoToOtherSide = onGoToTransferPartner?.let { go ->
                transferPartner(transaction, allTransactions)?.let { partner -> { viewed = null; go(transaction, partner) } }
            },
        )
    }
    upcomingMenuFor?.let { transaction ->
        ModalBottomSheet(onDismissRequest = { upcomingMenuFor = null }) {
            ActuaSheetContent {
                val scheduleId = transaction.scheduleId
                ActuaSheetTitle(transaction.payee)
                ActuaSheetCard {
                    ActuaFormRow(icon = Icons.Outlined.CalendarMonth, label = stringResource(R.string.transactions_scheduled_date),
                        value = formatTransactionDate(transaction.date))
                }
                ActuaSheetCard {
                    upcomingTransactionActions(recurring = scheduleId in recurringScheduleIds).forEachIndexed { index, action ->
                        if (index > 0) ActuaCardDivider()
                        ActuaSheetAction(stringResource(action.labelRes), icon = upcomingActionIcon(action), onClick = {
                            upcomingMenuFor = null
                            onUpcomingAction(transaction, action)
                        })
                    }
                    if (scheduleId != null) {
                        ActuaCardDivider()
                        ActuaSheetAction(stringResource(R.string.transactions_edit_schedule), icon = Icons.Outlined.Edit, onClick = {
                            upcomingMenuFor = null
                            onViewSchedule(scheduleId)
                        })
                    }
                }
            }
        }
    }
    if (confirmBulkDelete) {
        val count = selectedTransactions.size
        AlertDialog(
            onDismissRequest = { confirmBulkDelete = false },
            title = {
                Text(pluralStringResource(R.plurals.transactions_delete_count_question, count, count))
            },
            text = {
                Text(
                    stringResource(
                        reconciledWarningRes(selectedTransactions, ReconciledAction.DELETE)
                            ?: R.string.transactions_delete_multiple_message,
                    ),
                )
            },
            confirmButton = {
                TextButton(enabled = selectedTransactions.isNotEmpty(), onClick = {
                    onDeleteMultiple(selectedTransactions)
                    confirmBulkDelete = false
                    selectionModeOn = false
                }) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmBulkDelete = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    pendingReconciledEdit?.let { (warning, edit) ->
        ReconciledConfirmDialog(
            messageRes = warning,
            onConfirm = {
                pendingReconciledEdit = null
                edit()
            },
            onDismiss = { pendingReconciledEdit = null },
        )
    }
    if (showLinkSchedulePicker) {
        ModalBottomSheet(onDismissRequest = { showLinkSchedulePicker = false }) {
            ActuaSheetContent {
                ActuaSheetTitle(stringResource(R.string.transactions_link_schedule))
                if (linkableSchedules.isEmpty()) {
                    Text(stringResource(R.string.transactions_no_schedules), color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = Spacing.screenHorizontal + Spacing.xs))
                } else {
                    val ids = selectedIds
                    ActuaSheetCard {
                        linkableSchedules.forEachIndexed { index, schedule ->
                            if (index > 0) ActuaCardDivider(inset = Spacing.lg)
                            Action(schedule.name) {
                                showLinkSchedulePicker = false
                                onLinkSchedule(visible.filter { it.id in ids }, schedule.id)
                                selectionModeOn = false
                            }
                        }
                    }
                }
            }
        }
    }
    if (showCategorizePicker || swipeCategorizeTarget != null) {
        ModalBottomSheet(onDismissRequest = { showCategorizePicker = false; swipeCategorizeTarget = null }) {
            ActuaSheetContent {
                ActuaSheetTitle(stringResource(R.string.transactions_categorize))
                if (categoryOptions.isEmpty()) {
                    Text(stringResource(R.string.transactions_no_categories), color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = Spacing.screenHorizontal + Spacing.xs))
                } else {
                    val toCategorize = swipeCategorizeTarget?.let(::listOf) ?: selectedTransactions
                    val emojis = LocalCategoryEmojis.current
                    val reserveIconSlot = remember(emojis, categoryOptions, categorizeChoices) {
                        reservesCategoryIconSlot(emojis, categoryOptions.asSequence().map { categorizeChoices.choice(it)?.id })
                    }
                    ActuaSheetCard {
                        categoryOptions.forEachIndexed { index, category ->
                            if (index > 0) ActuaCardDivider(inset = Spacing.lg)
                            ActuaSheetAction(
                                label = category,
                                categoryEmoji = emojis[categorizeChoices.choice(category)?.id],
                                reserveCategoryIconSlot = reserveIconSlot,
                                onClick = {
                                    showCategorizePicker = false
                                    swipeCategorizeTarget = null
                                    confirmReconciled(toCategorize) {
                                        onCategorizeMultiple(toCategorize, category)
                                        selectionModeOn = false
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
    if (showMovePicker) {
        ModalBottomSheet(onDismissRequest = { showMovePicker = false }) {
            ActuaSheetContent {
                ActuaSheetTitle(stringResource(R.string.transactions_move_to_account))
                if (accountOptions.isEmpty()) {
                    Text(stringResource(R.string.transactions_no_accounts), color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = Spacing.screenHorizontal + Spacing.xs))
                } else {
                    val toMove = selectedTransactions
                    ActuaSheetCard {
                        accountOptions.forEachIndexed { index, account ->
                            if (index > 0) ActuaCardDivider(inset = Spacing.lg)
                            Action(account) {
                                showMovePicker = false
                                confirmReconciled(toMove) {
                                    onMoveMultiple(toMove, account)
                                    selectionModeOn = false
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (showLabelPicker) {
        ModalBottomSheet(onDismissRequest = { showLabelPicker = false }) {
            ActuaSheetContent {
                ActuaSheetTitle(stringResource(R.string.transactions_label))
                val toLabel = selectedTransactions
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = Spacing.screenHorizontal),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = newTagName,
                        onValueChange = { newTagName = it },
                        placeholder = { Text(stringResource(R.string.transactions_new_label)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        enabled = newTagName.isNotBlank(),
                        onClick = {
                            val created = runCatching { tagRepository.create(newTagName) }.getOrNull()
                            if (created != null) {
                                tagVersion += 1
                                showLabelPicker = false
                                onLabelMultiple(toLabel, created.tag)
                                selectionModeOn = false
                            }
                        },
                    ) { Text(stringResource(R.string.action_add)) }
                }
                if (availableTags.isEmpty()) {
                    Text(stringResource(R.string.transactions_no_labels), color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = Spacing.screenHorizontal + Spacing.xs))
                } else {
                    ActuaSheetCard {
                        availableTags.forEachIndexed { index, tag ->
                            if (index > 0) ActuaCardDivider(inset = Spacing.lg)
                            Action(tag.tag) {
                                showLabelPicker = false
                                onLabelMultiple(toLabel, tag.tag)
                                selectionModeOn = false
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun Set<String>.toggle(id: String): Set<String> = if (id in this) this - id else this + id

data class ScheduleOption(val id: String, val name: String)

@Composable
private fun ReconcileAccountScreen(
    modifier: Modifier = Modifier,
    account: Account,
    transactions: List<Transaction>,
    hideDecimalPlaces: Boolean,
    conventionalAmountEntry: Boolean,
    onBack: () -> Unit,
    onSetCleared: (Transaction, Boolean) -> Unit,
    onReconcile: () -> Unit,
    onCreateAdjustment: (Long, onCreated: () -> Unit) -> Unit,
) {
    BackHandler(onBack = onBack)
    var revealed by rememberReconciliationReveal(account.id)
    var bankBalance by remember(account.id) { mutableStateOf<Long?>(null) }
    var calculatorKey by remember(account.id) { mutableStateOf(0) }
    val calculator = remember(account.id, calculatorKey) {
        CalculatorAmountState(bankBalance ?: 0L, allowsNegative = true,
            conventionalAmountEntry = conventionalAmountEntry)
    }
    if (BalanceVisibility.hidden && !revealed) {
        // Don't compose the calculator, monetary labels, or mutation actions until the user consents.
        Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            ActuaScreenHeader(stringResource(R.string.transactions_reconcile), onBack = onBack)
            Column(Modifier.fillMaxWidth().padding(Spacing.screenHorizontal),
                verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Text(stringResource(R.string.g080_reconcile_privacy_hint))
                Button(onClick = { revealed = true }) { Text(stringResource(R.string.g080_reconcile_reveal)) }
            }
        }
        return
    }
    var reviewExpanded by remember(account.id) { mutableStateOf(false) }
    var adjustmentConfirmation by remember { mutableStateOf<Long?>(null) }
    // Otherwise re-filtered on every recomposition of this screen, including every digit typed
    // into the bank-balance calculator and every reviewExpanded toggle.
    val uncleared = remember(transactions) { transactions.filter { !it.cleared && !it.reconciled } }
    val difference = bankBalance?.minus(account.clearedCents)

    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.transactions_reconcile), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(account.name, style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.size(48.dp))
        }

        LazyColumn(Modifier.weight(1f),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item("balances") {
                Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.large) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(stringResource(R.string.reconcile_cleared_balance), style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(formatReconciliationMoney(account.clearedCents, hideDecimalPlaces),
                                style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        }
                        HorizontalDivider()
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(stringResource(R.string.reconcile_bank_balance_question), style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                bankBalance?.let { formatReconciliationMoney(it, hideDecimalPlaces) }
                                    ?: stringResource(R.string.reconcile_enter_bank_balance),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (bankBalance == null) MaterialTheme.colorScheme.onSurfaceVariant
                                    else MaterialTheme.colorScheme.onSurface,
                            )
                            TextButton(onClick = {
                                bankBalance = account.clearedCents
                                calculatorKey++
                            }) { Text(stringResource(R.string.reconcile_use_cleared_balance)) }
                            // Actual's "Last Balance from Bank" / "Use last synced total" (#995).
                            account.lastSyncedBalanceCents?.let { synced ->
                                Text(stringResource(
                                    R.string.reconcile_last_bank_balance,
                                    formatReconciliationMoney(synced, hideDecimalPlaces),
                                ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                TextButton(onClick = {
                                    bankBalance = synced
                                    calculatorKey++
                                }) { Text(stringResource(R.string.reconcile_use_last_synced_total)) }
                            }
                        }
                    }
                }
            }

            item("last-reconciled") {
                // Actual's "Reconciled {relative} ({date})" / "Not yet reconciled" line (#994).
                val reconciledAt = lastReconciledMillis(account.lastReconciled)
                Text(
                    if (reconciledAt == null) stringResource(R.string.reconcile_not_yet) else {
                        val relative = android.text.format.DateUtils.getRelativeTimeSpanString(
                            reconciledAt, System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS,
                        )
                        val date = formatDate(java.time.Instant.ofEpochMilli(reconciledAt)
                            .atZone(java.time.ZoneId.systemDefault()).toLocalDate())
                        stringResource(R.string.reconcile_reconciled_at, relative, date)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            difference?.let { amount ->
                if (amount == 0L) {
                    item("match") {
                        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.large) {
                            Column(Modifier.fillMaxWidth().padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Outlined.CheckCircle, contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
                                Text(stringResource(R.string.transaction_reconciled), style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text(stringResource(R.string.reconcile_balance_matches),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                                    textAlign = TextAlign.Center)
                                Button(shape = actuaButtonShape(), onClick = onReconcile, modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.Outlined.Lock, contentDescription = null,
                                        modifier = Modifier.padding(end = 8.dp))
                                    Text(stringResource(R.string.reconcile_lock_transactions))
                                }
                                Text(stringResource(R.string.reconcile_lock_explanation),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                                    textAlign = TextAlign.Center)
                            }
                        }
                    }
                } else {
                    item("difference") {
                        Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = MaterialTheme.shapes.large) {
                            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(stringResource(R.string.reconcile_difference), style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                    Text((if (amount > 0L) "+" else "") + formatReconciliationMoney(amount, hideDecimalPlaces),
                                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer)
                                }
                                FilledTonalButton(shape = actuaButtonShape(), onClick = { reviewExpanded = !reviewExpanded },
                                    modifier = Modifier.fillMaxWidth()) {
                                    Text(if (uncleared.isEmpty()) stringResource(R.string.reconcile_no_uncleared_review)
                                        else pluralStringResource(R.plurals.reconcile_review_uncleared, uncleared.size, uncleared.size))
                                }
                                TextButton(onClick = { adjustmentConfirmation = amount }, modifier = Modifier.align(Alignment.End)) {
                                    Text(stringResource(R.string.reconcile_create_adjustment))
                                }
                            }
                        }
                    }
                    if (reviewExpanded) {
                        if (uncleared.isEmpty()) item("no-uncleared") {
                            Text(stringResource(R.string.reconcile_difference_explanation),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(8.dp))
                        } else items(uncleared, key = { "reconcile-${it.id}" }) { transaction ->
                            ReconciliationTransactionRow(transaction, hideDecimalPlaces) {
                                onSetCleared(transaction, true)
                            }
                        }
                    }
                }
            }
        }

        Surface(color = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 3.dp) {
            // The floating tab bar draws over this screen, so the keypad clears it itself.
            Box(Modifier.padding(bottom = floatingBarClearance())) {
            CompactCalculatorPad(
                calculator = calculator,
                conventionalAmountEntry = conventionalAmountEntry,
                allowSign = true,
                showDisplay = false,
                onValueChange = { bankBalance = it },
                onDone = { bankBalance = calculator.finish() },
            )
            }
        }
    }

    adjustmentConfirmation?.let { amount ->
        AlertDialog(
            onDismissRequest = { adjustmentConfirmation = null },
            title = { Text(stringResource(R.string.reconcile_create_adjustment_question)) },
            text = {
                Text(stringResource(
                    R.string.reconcile_adjustment_message,
                    formatReconciliationMoney(amount, hideDecimalPlaces),
                ))
            },
            confirmButton = { TextButton(onClick = {
                onCreateAdjustment(amount) { adjustmentConfirmation = null }
            }) { Text(stringResource(R.string.reconcile_create_adjustment_action)) } },
            dismissButton = { TextButton(onClick = { adjustmentConfirmation = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
private fun ReconciliationTransactionRow(
    transaction: Transaction,
    hideDecimalPlaces: Boolean,
    onMarkCleared: () -> Unit,
) {
    Surface(onClick = onMarkCleared, color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(transaction.payee.ifBlank { stringResource(R.string.transaction_unknown_payee) }, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(listOf(formatStoredDate(transaction.date), transaction.category)
                    .filter(String::isNotBlank).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(formatReconciliationMoney(transaction.amountCents, hideDecimalPlaces),
                fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 8.dp))
            Checkbox(checked = false, onCheckedChange = { onMarkCleared() })
        }
    }
}

/** Actual's `last_reconciled` (epoch milliseconds as a string), or null when absent or unreadable. */
internal fun lastReconciledMillis(value: String?): Long? = value?.trim()?.toLongOrNull()?.takeIf { it > 0 }

private fun formatReconciliationMoney(cents: Long, hideDecimalPlaces: Boolean): String =
    formatMoneyCents(cents, hideDecimalPlaces, respectBalanceVisibility = false)

private fun com.azimulkabir.actua.data.schedules.DayDate.formatted(): String =
    com.azimulkabir.actua.ui.components.formatDate(java.time.LocalDate.of(year, month, day))

@Composable
internal fun AccountDetails(account: Account, card: CreditCardStatus?, note: String,
    onSaveNote: (String) -> Unit, hideDecimals: Boolean, showSummary: Boolean, showNotes: Boolean,
    onViewStatements: (() -> Unit)? = null, showCreditCardSection: Boolean = true,
    onPayStatement: ((Long) -> Unit)? = null, loan: LoanStatus? = null,
    loanFundingAccounts: List<Account> = emptyList(), onRecordLoanPayment: ((LoanPaymentRequest) -> Unit)? = null,
    loanTarget: Long? = null, onSnoozeLoanTarget: ((String?) -> Unit)? = null) {
    val context = LocalContext.current
    val detailPreferences = remember(context) {
        context.applicationContext.getSharedPreferences("account_detail_preferences", android.content.Context.MODE_PRIVATE)
    }
    var balanceExpanded by remember(account.id) {
        mutableStateOf(detailPreferences.getBoolean("balance_expanded_${account.id}", false))
    }
    var noteEditorOpen by remember(account.id) { mutableStateOf(false) }
    val toggleBalance = {
        balanceExpanded = !balanceExpanded
        detailPreferences.edit().putBoolean("balance_expanded_${account.id}", balanceExpanded).apply()
    }
    val balanceArrowRotation by animateFloatAsState(
        targetValue = if (balanceExpanded) 180f else 0f,
        animationSpec = tween(250),
        label = "Balance disclosure",
    )
    // In Flat the sections reach the screen edges, so only their contents keep the side margins.
    val flat = isFlatLayout()
    // Flat stacks the sections as one continuous block: each opens with a single full-width
    // divider, the note gets a date-style band, and one divider closes the block.
    Column(Modifier.fillMaxWidth().padding(horizontal = if (flat) 0.dp else 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(if (flat) 0.dp else 8.dp)) {
        if (showSummary) {
            val balanceText = formatMoneyCents(account.balanceCents, hideDecimals)
            val balanceDescription = stringResource(R.string.account_balance_description, balanceText)
            // The state of the balance is one line on the slab; the parts open under it.
            HeroSlab(if (flat) Modifier.padding(horizontal = 16.dp) else Modifier, onClick = toggleBalance) {
                HeroFigure(stringResource(R.string.account_balance), balanceText,
                    Modifier.clearAndSetSemantics { contentDescription = balanceDescription })
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (account.unclearedCents == 0L) stringResource(R.string.account_all_cleared)
                        else stringResource(R.string.transaction_uncleared) + ": " + formatMoneyCents(account.unclearedCents, hideDecimals),
                        style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f),
                    )
                    Icon(
                        Icons.Outlined.ExpandMore,
                        contentDescription = if (balanceExpanded) stringResource(R.string.account_reconciled_details_collapse)
                        else stringResource(R.string.account_reconciled_details_show),
                        modifier = Modifier.size(20.dp).rotate(balanceArrowRotation),
                    )
                }
                AnimatedVisibility(
                    visible = balanceExpanded,
                    enter = fadeIn(tween(180)) + expandVertically(tween(260)),
                    exit = fadeOut(tween(120)) + shrinkVertically(tween(220)),
                ) {
                    Column(Modifier.padding(top = Spacing.sm), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        DetailAmount(stringResource(R.string.transaction_cleared), account.clearedCents, hideDecimals)
                        DetailAmount(stringResource(R.string.transaction_uncleared), account.unclearedCents, hideDecimals)
                        DetailAmount(stringResource(R.string.transaction_reconciled), account.reconciledCents, hideDecimals)
                        card?.availableCreditCents?.let { DetailAmount(stringResource(R.string.account_available_credit), it, hideDecimals) }
                        card?.config?.limitCents?.let { DetailAmount(stringResource(R.string.account_credit_limit), it, hideDecimals) }
                    }
                }
            }
        }
        loan?.let { LoanOverviewCard(it, hideDecimals, loanFundingAccounts, onRecordLoanPayment, loanTarget, onSnoozeLoanTarget) }
        if (showCreditCardSection) card?.let {
            RegisterSection {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.account_billing_cycle), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    val (cycleStart, cycleEnd) = it.cycle.cycleRange()
                    val statementDue = it.pendingStatementDue()
                    val closedStatement = statementDue?.let { due ->
                        it.cycle.statementDueCycles().firstOrNull { c -> c.dueDate == due.dueDate }
                    }
                    // The pending payment belongs to the statement that already closed, not to the open cycle.
                    if (statementDue != null) {
                        Text(stringResource(R.string.account_last_statement), style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        closedStatement?.let { closed ->
                            Text(stringResource(R.string.account_statement_closed, closed.end.formatted()),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(it.cycle.dueSummary(dueDate = statementDue.dueDate), style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary)
                        if (statementDue.isPaid) {
                            Row(Modifier.fillMaxWidth()) {
                                Text(stringResource(R.string.account_statement_due), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                Text(stringResource(R.string.account_statement_paid), style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.success)
                            }
                        } else {
                            DetailAmount(stringResource(R.string.account_statement_due), statementDue.remainingDue, hideDecimals)
                            if (onPayStatement != null && !it.closed) {
                                FilledTonalButton(shape = actuaButtonShape(), onClick = { onPayStatement(statementDue.remainingDue) }, modifier = Modifier.fillMaxWidth()) {
                                    Text(stringResource(R.string.account_pay_statement))
                                }
                            }
                        }
                        HorizontalDivider()
                        Text(stringResource(R.string.account_current_cycle), style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(stringResource(R.string.account_cycle_range, cycleStart.formatted(), cycleEnd.formatted()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (statementDue == null) {
                        Text(it.cycle.dueSummary(), style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary)
                    }
                    DetailAmount(stringResource(R.string.account_cycle_spend), it.cycleSpendCents, hideDecimals)
                    it.previousCycleSpendCents?.let { previous ->
                        DetailAmount(stringResource(R.string.account_previous_cycle_spend), previous, hideDecimals)
                    }
                    it.utilizationPercent?.let { percent ->
                        Row(Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.account_credit_utilization), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            Text(stringResource(R.string.account_credit_utilization_value, percent), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if (onViewStatements != null) {
                        HorizontalDivider()
                        Row(
                            Modifier.fillMaxWidth().clickable(onClick = onViewStatements),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                stringResource(R.string.account_statement_history),
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Icon(
                                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.outline,
                            )
                        }
                    }
                }
            }
        }
        if (showNotes && flat) {
            Text(stringResource(R.string.account_note), style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth().background(actuaFlatBandColor())
                    .padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.sm))
        }
        if (showNotes && !flat && note.isNotBlank()) Text(stringResource(R.string.account_note), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        if (showNotes && !flat && note.isBlank()) SheetAction(onClick = { noteEditorOpen = true }) { Text(stringResource(R.string.account_add_note)) }
        else if (showNotes) RegisterSection(divided = !flat) {
            Text(
                text = note.ifBlank { stringResource(R.string.account_add_note) },
                modifier = Modifier.fillMaxWidth().clickable(role = Role.Button) { noteEditorOpen = true }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = if (note.isBlank()) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface,
                maxLines = if (note.isBlank()) 1 else 4,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (flat && (showNotes || showSummary || loan != null || (showCreditCardSection && card != null))) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
    if (noteEditorOpen) {
        ActuaNoteEditorSheet(
            initialNote = note,
            placeholder = stringResource(R.string.account_note_placeholder),
            onDismiss = { noteEditorOpen = false },
            onSave = {
                onSaveNote(it)
                noteEditorOpen = false
            },
        )
    }
}

@Composable
private fun BalanceColumn(label: String, amountCents: Long, hideDecimals: Boolean,
    modifier: Modifier = Modifier, emphasized: Boolean = false, alignment: Alignment.Horizontal = Alignment.CenterHorizontally) {
    val formatted = formatMoneyCents(amountCents, hideDecimals)
    Column(
        modifier = modifier.clearAndSetSemantics { contentDescription = "$label $formatted" },
        horizontalAlignment = alignment,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            formatted,
            style = if (emphasized) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * A card in the account register's header: an [ActuaFormCard] inside the header's own margins in
 * Card. In Flat, where the header drops its margins, a full-width section that opens with one
 * divider ([divided]); the header closes the block, so stacked sections never double their lines.
 */
@Composable
private fun RegisterSection(divided: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    if (!isFlatLayout()) {
        ActuaFormCard(content = content)
        return
    }
    Column(Modifier.fillMaxWidth()) {
        if (divided) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        content()
    }
}

/** Payoff progress, balance, payment schedule and projected payoff for a tracked loan account. */
@Composable
private fun LoanOverviewCard(
    loan: LoanStatus, hideDecimals: Boolean, fundingAccounts: List<Account>, onRecordPayment: ((LoanPaymentRequest) -> Unit)?,
    target: Long?, onSnoozeTarget: ((String?) -> Unit)?,
) {
    var recording by remember(loan.accountId) { mutableStateOf(false) }
    var planning by remember(loan.accountId) { mutableStateOf(false) }
    val config = loan.config
    val schedule = remember(loan.balanceCents, config) {
        if (loan.isPaidOff) null else config.schedule(loan.balanceCents, loan.projectionStart())
    }
    RegisterSection {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.account_loan), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            if (BalanceVisibility.hidden) {
                Text(stringResource(R.string.g080_theme_amount_hidden), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                val progress = if (loan.isPaidOff) stringResource(R.string.loans_paid_off)
                    else stringResource(R.string.loans_paid_off_percent, paidOffPercentText(loan.paidOffPermille))
                Row(Modifier.fillMaxWidth()) {
                    Text(progress, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary)
                    Text(stringResource(R.string.account_loan_of_original, formatMoneyCents(loan.paidOffCents, hideDecimals),
                        formatMoneyCents(config.originalBalanceCents, hideDecimals)),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                LinearProgressIndicator(progress = { loan.paidOffPermille / 1000f }, modifier = Modifier.fillMaxWidth())
            }
            if (!loan.isPaidOff) DetailAmount(stringResource(R.string.account_loan_owed), loan.owedCents, hideDecimals)
            if (loan.totalPaidCents > 0) DetailAmount(stringResource(R.string.account_loan_total_paid), loan.totalPaidCents, hideDecimals)
            val paymentLabel = when (config.paymentFrequency) {
                com.azimulkabir.actua.model.LoanPaymentFrequency.MONTHLY -> stringResource(R.string.account_loan_monthly_payment)
                com.azimulkabir.actua.model.LoanPaymentFrequency.SEMI_MONTHLY -> stringResource(R.string.account_loan_semi_monthly_payment)
                com.azimulkabir.actua.model.LoanPaymentFrequency.BIWEEKLY -> stringResource(R.string.account_loan_biweekly_payment)
                com.azimulkabir.actua.model.LoanPaymentFrequency.WEEKLY -> stringResource(R.string.account_loan_weekly_payment)
            }
            DetailAmount(paymentLabel, config.minimumPaymentCents, hideDecimals)
            config.escrowOrFeesCents?.let { DetailAmount(stringResource(R.string.account_loan_escrow), it, hideDecimals) }
            Row(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.account_loan_rate), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.account_loan_rate_value, BigDecimal.valueOf(config.annualRatePercent).stripTrailingZeros().toPlainString()),
                    style = MaterialTheme.typography.bodyMedium)
            }
            if (!loan.isPaidOff) {
                config.nextPaymentDate()?.let { next ->
                    Row(Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.account_loan_next_payment), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Text(next.formatted(), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                HorizontalDivider()
                val payoff = schedule?.payoffDate
                if (payoff == null) {
                    Text(stringResource(R.string.loans_payment_too_small), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error)
                } else {
                    Row(Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.account_loan_payoff), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Text(payoffMonthText(payoff), style = MaterialTheme.typography.bodyMedium)
                    }
                    DetailAmount(stringResource(R.string.account_loan_remaining_interest), schedule.totalInterest, hideDecimals)
                }
                if (target != null) {
                    val month = remember { java.time.YearMonth.now().toString() }
                    val snoozed = config.targetIsSnoozed(month)
                    DetailAmount(stringResource(R.string.account_loan_target), target, hideDecimals)
                    if (snoozed) Text(stringResource(R.string.account_loan_target_skipped), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (onSnoozeTarget != null && !loan.closed) TextButton(
                        onClick = { onSnoozeTarget(if (snoozed) null else month) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(if (snoozed) R.string.account_loan_resume_target else R.string.account_loan_skip_target))
                    }
                }
                FilledTonalButton(shape = actuaButtonShape(), onClick = { planning = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.account_loan_payoff_planner))
                }
                if (onRecordPayment != null && !loan.closed) {
                    FilledTonalButton(shape = actuaButtonShape(), onClick = { recording = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.account_loan_record_payment))
                    }
                }
            }
        }
    }
    if (planning) LoanPlannerSheet(loan, hideDecimals, onDismiss = { planning = false })
    if (recording && onRecordPayment != null) LoanPaymentSheet(
        loan, loanFundingAccounts(fundingAccounts, loan.accountId), hideDecimals,
        onDismiss = { recording = false },
        onRecord = { request -> recording = false; onRecordPayment(request) },
    )
}

@Composable
private fun DetailAmount(label: String, amount: Long, hideDecimals: Boolean, strong: Boolean = false) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (strong) FontWeight.SemiBold else FontWeight.Normal)
        Text(formatMoneyCents(amount, hideDecimals), style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (strong) FontWeight.Bold else FontWeight.Normal)
    }
}

/**
 * Whether an account's "Hide reconciled transactions" preference hides [transaction]. A status
 * chip (e.g. "Reconciled") supersedes the preference, matching ActualBudgetDatabase.fetchTransactions;
 * otherwise picking "Reconciled" while hiding reconciled rows would filter every result back out.
 */
internal fun hiddenAsReconciled(
    transaction: Transaction,
    statusFilter: TransactionStatusFilter,
    hideReconciled: Boolean,
): Boolean = hideReconciled && statusFilter == TransactionStatusFilter.ALL && transaction.reconciled

/** Card divider inset lining up with a transaction row's text, after its cleared indicator. */
private val TRANSACTION_DIVIDER_INSET = Spacing.screenHorizontal + 18.dp + 10.dp
private val TransactionRowVerticalPadding = 10.dp

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TransactionRow(transaction: Transaction, hideDecimalPlaces: Boolean,
    showDate: Boolean, showAccount: Boolean, onClick: () -> Unit, onLongClick: () -> Unit,
    onClearedClick: (() -> Unit)? = null, tagColors: Map<String, String>? = null,
    selectionMode: Boolean = false, selected: Boolean = false, runningBalanceCents: Long? = null,
    showDivider: Boolean = true, isNew: Boolean = false, highlighted: Boolean = false,
    swipeActions: List<CustomAccessibilityAction> = emptyList(),
    /** Opens the other side of a transfer when its pill is tapped; null leaves the pill inert. */
    onGoToOtherSide: (() -> Unit)? = null) {
    val presentation = transactionRowPresentation(transaction, showAccount, transactionRowLabels())
    val effectiveTagColors = tagColors ?: rememberActualTagColors(transaction)
    val upcoming = transaction.isUpcoming
    val highlightDescription = stringResource(R.string.transaction_other_side_of_transfer)
    val goToOtherSideLabel = stringResource(R.string.transaction_go_to_other_side)
    val pillClick = onGoToOtherSide?.takeIf { transaction.type == Type.TRANSFER && !upcoming && !selectionMode }
    val pillAction = pillClick?.let { go -> CustomAccessibilityAction(goToOtherSideLabel) { go(); true } }
    Row(modifier = Modifier.fillMaxWidth()
        .then(if (isNew) Modifier.background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)) else Modifier)
        .then(if (highlighted) Modifier.background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f))
            .semantics { stateDescription = highlightDescription; liveRegion = LiveRegionMode.Polite } else Modifier)
        .then(if (swipeActions.isNotEmpty() || pillAction != null) Modifier.semantics { customActions = swipeActions + listOfNotNull(pillAction) } else Modifier)
        .combinedClickable(onClick = onClick, onLongClick = onLongClick)
        .padding(horizontal = Spacing.screenHorizontal, vertical = TransactionRowVerticalPadding), verticalAlignment = Alignment.Top) {
        if (selectionMode && !upcoming) {
            Checkbox(checked = selected, onCheckedChange = null, modifier = Modifier.padding(end = 4.dp))
        }
        val upcomingLabel = if (transaction.isMissed) stringResource(R.string.upcoming_missed)
        else stringResource(R.string.upcoming_upcoming)
        val upcomingColor = if (transaction.isMissed) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.onSurfaceVariant
        if (upcoming) {
            Icon(if (transaction.isMissed) Icons.Outlined.ErrorOutline else Icons.Outlined.Repeat,
                contentDescription = upcomingLabel, tint = upcomingColor,
                modifier = Modifier.padding(end = 10.dp, top = 2.dp).size(18.dp))
        } else {
            ClearedIndicator(transaction.cleared, onClearedClick, modifier = Modifier.padding(end = 10.dp, top = 2.dp),
                reconciled = transaction.reconciled)
        }
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(presentation.title,
                style = MaterialTheme.typography.bodyLarge.copy(fontStyle = if (upcoming) FontStyle.Italic else FontStyle.Normal),
                color = if (upcoming) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (isNew) Text(stringResource(R.string.transactions_new_from_bank_sync), style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 2.dp))
            if (upcoming) {
                Spacer(Modifier.height(6.dp))
                Text(upcomingLabel, style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                    color = upcomingColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
            } else {
                presentation.transferContext?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                } ?: Spacer(Modifier.height(7.dp))
            }
            val category = presentation.categoryLabel.takeUnless { upcoming }
            if (transaction.notes.isNotBlank()) {
                TransactionCategoryAndNote(
                    category = category,
                    // A payee that is only a document gave its place to the description, and is shown masked here.
                    notes = if (PrivacyText.isDocument(transaction.payee) && transaction.type != Type.TRANSFER) PrivacyText.mask(transaction.payee) else transaction.notes,
                    transfer = transaction.type == Type.TRANSFER,
                    onCategoryClick = pillClick,
                    tagColors = effectiveTagColors,
                    modifier = Modifier.padding(top = if (upcoming || presentation.transferContext != null) 7.dp else 0.dp),
                )
            } else if (category != null) {
                CategoryChip(category, transaction.type == Type.TRANSFER, onClick = pillClick)
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Amount(transaction.amountCents, FontWeight.SemiBold, hideDecimalPlaces, muted = upcoming)
            val runningBalanceLabel = runningBalanceCents?.let { formatMoneyCents(it, hideDecimalPlaces) }
            val secondaryLine = runningBalanceLabel ?: presentation.accountLabel
            secondaryLine?.let {
                Spacer(Modifier.height(6.dp))
                Text(it, style = MaterialTheme.typography.labelMedium,
                    color = when {
                        runningBalanceCents == null -> MaterialTheme.colorScheme.onSurfaceVariant
                        runningBalanceCents > 0 -> MaterialTheme.colorScheme.onSurfaceVariant
                        runningBalanceCents < 0 -> MaterialTheme.colorScheme.danger
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    // The category and the note need the width more than the account does.
                    modifier = Modifier.widthIn(max = 132.dp),
                    maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End)
            } ?: Spacer(Modifier.height(7.dp))
            if (showDate) {
                Spacer(Modifier.height(if (secondaryLine != null) 5.dp else 0.dp))
                Text(formatTransactionDate(transaction.date), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End)
            }
        }
    }
    if (showDivider) HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
}

internal data class TransactionRowPresentation(
    val title: String,
    /** Null when there is nothing meaningful to show, e.g. an off-budget account with no category. */
    val categoryLabel: String?,
    val accountLabel: String?,
    val transferContext: String?,
)

/**
 * Row labels resolved once per composition site, so [transactionRowPresentation] stays a pure,
 * JVM-testable function while its display text still localizes.
 */
internal data class TransactionRowLabels(
    val unknownPayee: String,
    val uncategorized: String,
    val unknownAccount: String,
    val transferToFormat: String,
    val transferFromFormat: String,
    val transfer: String,
    val fromAccountFormat: String,
    val toAccountFormat: String,
)

@Composable
internal fun transactionRowLabels(): TransactionRowLabels = TransactionRowLabels(
    unknownPayee = stringResource(R.string.transaction_unknown_payee),
    uncategorized = stringResource(R.string.transaction_uncategorized),
    unknownAccount = stringResource(R.string.transaction_unknown_account),
    transferToFormat = stringResource(R.string.transaction_transfer_to),
    transferFromFormat = stringResource(R.string.transaction_transfer_from),
    transfer = stringResource(R.string.transaction_type_transfer),
    fromAccountFormat = stringResource(R.string.transaction_from_account),
    toAccountFormat = stringResource(R.string.transaction_to_account),
)

internal fun transactionRowPresentation(
    transaction: Transaction,
    showAccount: Boolean,
    labels: TransactionRowLabels,
): TransactionRowPresentation {
    if (transaction.type != Type.TRANSFER) {
        return TransactionRowPresentation(
            title = PrivacyText.title(transaction.payee.ifBlank { labels.unknownPayee }, transaction.notes),
            // Actual never requires a category for off-budget accounts, so an empty category
            // there isn't "Uncategorized" the way it is for an on-budget transaction.
            categoryLabel = when {
                // The model's own mark for a row without a category, never a category's name.
                transaction.categoryId == null && transaction.category == "Uncategorized" -> labels.uncategorized
                transaction.category.isNotBlank() -> transaction.category
                transaction.accountOffBudget -> null
                else -> labels.uncategorized
            },
            accountLabel = transaction.account.takeIf { showAccount && it.isNotBlank() },
            transferContext = null,
        )
    }
    val otherAccount = transaction.transferAccount?.ifBlank { null }
        ?: transaction.payee.ifBlank { labels.unknownAccount }
    val outgoing = transaction.amountCents < 0
    return TransactionRowPresentation(
        title = if (outgoing) labels.transferToFormat.format(otherAccount)
        else labels.transferFromFormat.format(otherAccount),
        // An on-budget -> off-budget transfer's on-budget leg carries a category; other transfers don't.
        categoryLabel = transaction.category.ifBlank { labels.transfer },
        accountLabel = null,
        transferContext = if (!showAccount) null
        else if (outgoing) labels.fromAccountFormat.format(transaction.account)
        else labels.toAccountFormat.format(transaction.account),
    )
}

/** Whether [transaction] belongs in a list filtered to [category]: its own category, or any of its split lines'. */
internal fun inCategory(transaction: Transaction, category: String): Boolean =
    transaction.category == category || transaction.splits.any { it.category == category }

/**
 * What [transaction] adds to [category]'s running total, in signed integer cents, or null when it adds nothing.
 * A plain transaction adds its amount when its category matches. A split adds only its lines in [category]
 * (a line's amount is a size, signed here by the parent's direction and the line's opposite flag, as Actual
 * stores it). Transfers without a category, other categories and upcoming schedule projections add nothing.
 */
internal fun categoryContributionCents(transaction: Transaction, category: String): Long? =
    postedContributionCents(transaction, categoryName = category, categoryId = null)

/**
 * Running total of a category's transactions after each row, oldest to newest, for a category-filtered list.
 * Pass exactly the rows shown, newest first (as the list receives them): the total then covers those rows and
 * no others, so with other filters on (account, month, search, hidden reconciled rows) it is the total of what
 * is on screen. It is not the category's budget balance, which includes rollover and the budgeted amount, and
 * Actual has no such figure, so this is Actua-only. Exact integer cents, no floating point.
 */
internal fun categoryRunningBalances(transactions: List<Transaction>, category: String): Map<String, Long> {
    var total = 0L
    val balances = LinkedHashMap<String, Long>()
    for (transaction in transactions.asReversed()) {
        val contribution = categoryContributionCents(transaction, category) ?: continue
        total += contribution
        balances[transaction.id] = total
    }
    return balances
}

private const val InlineTransactionCategory = "transaction-category"
// The Budget tab's balance pill padding, so every pill in the app reads the same.
private val CategoryChipHorizontalPadding = 8.dp
private val CategoryChipVerticalPadding = 2.dp
/** Space between two lines of pills, so a pill never touches the one below it. */
private val PillLineGap = 4.dp

/**
 * One paragraph lets the note wrap beside the category and continue underneath it. The category is plain text;
 * a transfer is a pill, because it opens the other side. Tags are inline pills with that pill's padding and shape, so both read as the same kind of chip.
 */
@Composable
private fun TransactionCategoryAndNote(
    category: String?,
    notes: String,
    transfer: Boolean,
    tagColors: Map<String, String>,
    modifier: Modifier,
    onCategoryClick: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val categoryColor = if (transfer) colors.onSecondaryContainer else colors.onSurfaceVariant
    val dark = isSystemInDarkTheme()
    val segments = remember(notes, tagColors) { tagSegments(notes, tagColors) }
    val text = remember(category, segments, categoryColor) {
        buildAnnotatedString {
            if (category != null) {
                appendInlineContent(InlineTransactionCategory, category)
                withStyle(SpanStyle(color = categoryColor)) { append(" •\u00A0") }
            }
            segments.forEachIndexed { index, segment ->
                when (segment) {
                    is TagNoteSegment.Plain -> append(segment.text)
                    is TagNoteSegment.Tag -> appendInlineContent(inlineTagId(index), segment.text)
                }
            }
        }
    }

    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.bodyMedium
    val tagStyle = style.copy(fontWeight = FontWeight.SemiBold)
    val categorySize = remember(category, style, measurer) {
        category?.let { measurer.measure(it, style, maxLines = 1, softWrap = false).size }
    }
    val tagSizes = remember(segments, tagStyle, measurer) {
        segments.mapIndexedNotNull { index, segment ->
            (segment as? TagNoteSegment.Tag)?.let {
                index to measurer.measure(it.text, tagStyle, maxLines = 1, softWrap = false).size
            }
        }
    }
    BoxWithConstraints(modifier) {
        fun chipPlaceholder(size: IntSize, maxPillWidth: Dp, padding: Dp = CategoryChipHorizontalPadding) = with(density) {
            val pillWidth = size.width.toDp() + padding * 2
            Placeholder(
                width = minOf(pillWidth, maxPillWidth).toSp(),
                height = (size.height.toDp() + CategoryChipVerticalPadding * 2).toSp(),
                placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter,
            )
        }
        val contents = buildMap {
            if (category != null && categorySize != null) {
                // Long category names still leave room for the note on the first line.
                put(InlineTransactionCategory, InlineTextContent(chipPlaceholder(categorySize, maxWidth * 0.65f, if (transfer) CategoryChipHorizontalPadding else 1.dp)) {
                    CategoryChip(category, transfer, Modifier.fillMaxSize().clearAndSetSemantics {}, singleLine = true, onClick = onCategoryClick)
                })
            }
            tagSizes.forEach { (index, size) ->
                val tag = segments[index] as TagNoteSegment.Tag
                val color = tag.color ?: colors.primary
                put(inlineTagId(index), InlineTextContent(chipPlaceholder(size, maxWidth)) {
                    TagChip(tag.text, tagChipForeground(color, dark), tagChipBackground(color, dark), tagStyle)
                })
            }
        }
        // A line holding pills is as tall as a pill plus a small gap, so stacked pills don't overlap.
        val pillHeight = (categorySize ?: tagSizes.firstOrNull()?.second)
            ?.let { with(density) { it.height.toDp() } + CategoryChipVerticalPadding * 2 }
        val lineHeight = pillHeight?.let { with(density) { (it + PillLineGap).toSp() } }
        TransactionNoteParagraph(text, Modifier, contents, lineHeight)
    }
}

private fun inlineTagId(index: Int) = "transaction-tag-$index"

/** A note's #tag, drawn with the same padding and pill shape as [CategoryChip]. */
@Composable
private fun TagChip(label: String, foreground: Color, background: Color, style: TextStyle) {
    Surface(Modifier.fillMaxSize().clearAndSetSemantics {}, color = background, shape = actuaPillShape()) {
        Text(label, style = style, color = foreground, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = CategoryChipHorizontalPadding, vertical = CategoryChipVerticalPadding))
    }
}

@Composable
private fun TransactionNoteParagraph(
    text: AnnotatedString,
    modifier: Modifier,
    inlineContent: Map<String, InlineTextContent> = emptyMap(),
    lineHeight: TextUnit? = null,
) {
    val style = MaterialTheme.typography.bodyMedium
    Text(
        text,
        modifier = modifier,
        inlineContent = inlineContent,
        style = if (lineHeight != null && lineHeight > style.lineHeight) style.copy(lineHeight = lineHeight) else style,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun CategoryChip(label: String, transfer: Boolean, modifier: Modifier = Modifier, singleLine: Boolean = false,
    onClick: (() -> Unit)? = null) {
    if (!transfer) {
        Text(label, modifier, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = if (singleLine) 1 else Int.MAX_VALUE, overflow = if (singleLine) TextOverflow.Ellipsis else TextOverflow.Clip)
        return
    }
    Surface(
        // A transfer's pill opens the other side of the transfer, as Actual's transfer arrow does.
        modifier = if (onClick != null) modifier.clip(actuaPillShape()).clickable(onClick = onClick) else modifier,
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = actuaPillShape(),
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            maxLines = if (singleLine) 1 else Int.MAX_VALUE,
            overflow = if (singleLine) TextOverflow.Ellipsis else TextOverflow.Clip,
            modifier = Modifier.padding(horizontal = CategoryChipHorizontalPadding, vertical = CategoryChipVerticalPadding))
    }
}

@Composable
private fun ClearedIndicator(cleared: Boolean, onClick: (() -> Unit)? = null, modifier: Modifier = Modifier,
    reconciled: Boolean = false) {
    // A reconciled row shows a lock, like Actual's register; tapping it asks to unlock (#992).
    Surface(
        modifier = modifier.size(18.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = CircleShape,
        color = androidx.compose.ui.graphics.Color.Transparent,
        border = if (cleared) null else androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.tertiary),
    ) {
        Icon(
            if (reconciled) Icons.Outlined.Lock else Icons.Rounded.Check,
            contentDescription = when {
                reconciled -> stringResource(R.string.transaction_reconciled)
                cleared -> stringResource(R.string.transaction_cleared)
                else -> stringResource(R.string.transaction_uncleared)
            },
            tint = if (cleared) MaterialTheme.colorScheme.outline else androidx.compose.ui.graphics.Color.Transparent,
            modifier = Modifier.padding(1.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionDetailsSheet(
    transaction: Transaction,
    hideDecimalPlaces: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDuplicate: () -> Unit = {},
    tagColors: Map<String, String>? = null,
    /** Opens the other side of a transfer; null when this isn't a transfer whose other side is loaded. */
    onGoToOtherSide: (() -> Unit)? = null,
) {
    var confirmDelete by remember(transaction.id) { mutableStateOf(false) }
    val presentation = transactionRowPresentation(transaction, showAccount = true, transactionRowLabels())
    val effectiveTagColors = tagColors ?: rememberActualTagColors(transaction)
    ModalBottomSheet(onDismissRequest = onDismiss) {
        ActuaSheetContent {
            Row(Modifier.fillMaxWidth().padding(end = Spacing.xl), verticalAlignment = Alignment.CenterVertically) {
                ActuaSheetTitle(stringResource(R.string.transaction_details), Modifier.weight(1f))
                Amount(transaction.amountCents, FontWeight.Bold, hideDecimalPlaces)
                ClearedIndicator(transaction.cleared, modifier = Modifier.padding(start = Spacing.sm),
                    reconciled = transaction.reconciled)
            }
            ActuaSheetCard {
                Column(
                    Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md),
                    verticalArrangement = Arrangement.spacedBy(Spacing.md),
                ) {
                    TransactionDetail(stringResource(R.string.transaction_payee), presentation.title)
                    TransactionDetail(stringResource(R.string.transaction_date), formatTransactionDate(transaction.date))
                    presentation.categoryLabel?.let { TransactionDetail(stringResource(R.string.transaction_category), it) }
                    TransactionDetail(stringResource(R.string.transaction_account), transaction.account)
                    transaction.transferAccount?.takeIf(String::isNotBlank)?.let {
                        TransactionDetail(stringResource(R.string.transaction_transfer_account), it)
                    }
                    TransactionDetail(
                        stringResource(R.string.transaction_status),
                        if (transaction.cleared) stringResource(R.string.transaction_cleared)
                        else stringResource(R.string.transaction_uncleared),
                    )
                    transaction.notes.takeIf(String::isNotBlank)?.let {
                        TransactionTagDetail(stringResource(R.string.transaction_notes), it, effectiveTagColors)
                    }
                }
            }
            ActuaSheetCard {
                onGoToOtherSide?.let {
                    ActuaSheetAction(stringResource(R.string.transaction_go_to_other_side), icon = Icons.Outlined.SwapHoriz, onClick = it)
                    ActuaCardDivider()
                }
                ActuaSheetAction(stringResource(R.string.action_edit), icon = Icons.Outlined.Edit, onClick = onEdit)
                ActuaCardDivider()
                ActuaSheetAction(stringResource(R.string.action_duplicate), icon = Icons.Outlined.ContentCopy, onClick = onDuplicate)
                ActuaCardDivider()
                ActuaSheetAction(stringResource(R.string.action_delete), icon = Icons.Outlined.DeleteOutline, destructive = true,
                    onClick = { confirmDelete = true })
            }
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.transaction_delete_question)) },
            text = { Text(stringResource(R.string.transaction_delete_message)) },
            confirmButton = { TextButton(onClick = onDelete) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
private fun TransactionDetail(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.4f))
        Text(value, modifier = Modifier.weight(0.6f), textAlign = TextAlign.End)
    }
}

@Composable
private fun TransactionTagDetail(label: String, value: String, tagColors: Map<String, String>) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.4f))
        Text(coloredTagText(value, tagColors), modifier = Modifier.weight(0.6f), textAlign = TextAlign.End)
    }
}

@Composable
private fun amountFilterLabel(filter: TransactionAmountFilter, hideDecimalPlaces: Boolean): String? {
    val min = filter.minCents?.let { formatMoneyCents(it, hideDecimalPlaces) }
    val max = filter.maxCents?.let { formatMoneyCents(it, hideDecimalPlaces) }
    return when {
        min != null && max != null -> stringResource(R.string.filter_ai_amount_between, min, max)
        min != null -> stringResource(R.string.filter_ai_amount_min, min)
        max != null -> stringResource(R.string.filter_ai_amount_max, max)
        else -> null
    }
}

/** "1 Mar – 31 Mar", "From 1 Mar" or "Until 31 Mar" in the budget's date format; null when no range is set. */
@Composable
internal fun dateRangeLabel(range: TransactionDateRange): String? = when {
    range.start != null && range.end != null ->
        stringResource(R.string.transactions_filter_date_range_between, formatDate(range.start), formatDate(range.end))
    range.start != null -> stringResource(R.string.transactions_filter_date_range_from, formatDate(range.start))
    range.end != null -> stringResource(R.string.transactions_filter_date_range_until, formatDate(range.end))
    else -> null
}

/** Picks the start and end day; leaving the end empty means "from that day on", leaving the start empty "up to" it. */
@Composable
private fun RefFilterChip(label: String, selectedLabel: String?, active: Boolean, onClick: () -> Unit, onClear: () -> Unit) {
    FilterChip(
        selected = active,
        onClick = onClick,
        label = { Text(selectedLabel ?: label) },
        trailingIcon = if (active) {
            {
                Icon(
                    Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.transactions_filter_clear_named, label),
                    modifier = Modifier.size(18.dp).clickable(role = Role.Button, onClick = onClear),
                )
            }
        } else null,
    )
}

/** Lists the offered rows of [choices] (plus the current pick, even if hidden) so one can become the filter; "Any" clears it. */
@Composable
private fun RefFilterPickerDialog(
    title: String,
    choices: PickerChoices,
    selectedId: String?,
    onPick: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val options = remember(choices, selectedId) { choices.choices.filter { it.offered || it.id == selectedId } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                item {
                    Text(
                        stringResource(R.string.transactions_filter_any),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (selectedId == null) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.fillMaxWidth().clickable(role = Role.Button) { onPick(null) }.padding(vertical = 12.dp),
                    )
                }
                items(options, key = { it.id }) { choice ->
                    Text(
                        choice.label,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (choice.id == selectedId) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.fillMaxWidth().clickable(role = Role.Button) { onPick(choice.id) }.padding(vertical = 12.dp),
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateRangeFilterDialog(initial: TransactionDateRange, onDismiss: () -> Unit, onConfirm: (TransactionDateRange) -> Unit) {
    fun LocalDate.toUtcMillis() = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val picker = rememberDateRangePickerState(
        initialSelectedStartDateMillis = initial.start?.toUtcMillis(),
        initialSelectedEndDateMillis = initial.end?.toUtcMillis(),
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = picker.selectedStartDateMillis != null,
                onClick = {
                    fun Long.toDay() = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()
                    onConfirm(TransactionDateRange(picker.selectedStartDateMillis?.toDay(), picker.selectedEndDateMillis?.toDay()))
                },
            ) { Text(stringResource(R.string.action_ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    ) {
        DateRangePicker(picker, modifier = Modifier.weight(1f, fill = false))
    }
}

internal fun formatTransactionDate(value: String): String {
    return formatStoredDate(value)
}

@Composable
private fun Amount(value: Long, weight: FontWeight, hideDecimalPlaces: Boolean, modifier: Modifier = Modifier, muted: Boolean = false) {
    val hidden = BalanceVisibility.hidden
    val baseColor = if (hidden) MaterialTheme.colorScheme.onSurfaceVariant else if (value > 0) MaterialTheme.colorScheme.success else MaterialTheme.colorScheme.onSurface
    val hiddenLabel = if (hidden) stringResource(R.string.g080_theme_amount_hidden) else null
    Text(formatMoneyCents(value, hideDecimalPlaces, showPositiveSign = true),
        style = AmountTypography.rowAmount.copy(fontWeight = weight, fontStyle = if (muted) FontStyle.Italic else FontStyle.Normal),
        textAlign = TextAlign.End,
        color = if (muted) baseColor.copy(alpha = 0.7f) else baseColor,
        modifier = if (hiddenLabel == null) modifier else modifier.clearAndSetSemantics { contentDescription = hiddenLabel })
}

/** A text-only choice row in a picker sheet's card. */
@Composable
private fun Action(label: String, onClick: () -> Unit) {
    ActuaSheetAction(label, onClick = onClick)
}

private fun upcomingActionIcon(action: UpcomingTransactionAction): ImageVector = when (action) {
    UpcomingTransactionAction.POST -> Icons.Outlined.AddCircleOutline
    UpcomingTransactionAction.POST_TODAY -> Icons.Outlined.EventAvailable
    UpcomingTransactionAction.SKIP -> Icons.Outlined.SkipNext
    UpcomingTransactionAction.COMPLETE -> Icons.Outlined.CheckCircleOutline
}
