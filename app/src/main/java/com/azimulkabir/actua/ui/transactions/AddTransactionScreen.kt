package com.azimulkabir.actua.ui.transactions

import com.azimulkabir.actua.data.preferences.ForeignRatePreferences
import com.azimulkabir.actua.model.ForeignAmount
import com.azimulkabir.actua.ui.components.formatMoneyCents
import androidx.activity.compose.rememberLauncherForActivityResult
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.locationbutton.compose.LocationButton
import androidx.core.locationbutton.compose.LocationButtonTextType
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Percent
import androidx.compose.material.icons.outlined.Balance
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.Surface
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.automirrored.outlined.CallSplit
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.azimulkabir.actua.data.security.CredentialStore
import com.azimulkabir.actua.data.ai.resolveTransactionDraftChoice
import com.azimulkabir.actua.data.ai.resolveTransactionDraftPayee
import com.azimulkabir.actua.data.rules.DraftRuleFields
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.budget.ActiveTagRepository
import com.azimulkabir.actua.data.location.ForegroundLocationPermission
import com.azimulkabir.actua.model.PickerChoices
import com.azimulkabir.actua.model.Transaction
import com.azimulkabir.actua.model.SplitLine
import com.azimulkabir.actua.model.SplitDivision
import com.azimulkabir.actua.model.Type
import com.azimulkabir.actua.model.resolveChoices
import com.azimulkabir.actua.model.withChoiceLabels
import com.azimulkabir.actua.ui.components.centsToInput
import com.azimulkabir.actua.ui.components.currencyInputPrefix
import com.azimulkabir.actua.ui.components.withCurrencySymbol
import com.azimulkabir.actua.ui.components.CalculatorAmountSheet
import com.azimulkabir.actua.data.receipts.ParsedReceipt
import com.azimulkabir.actua.data.receipts.ReceiptAccountMapping
import com.azimulkabir.actua.data.receipts.ReceiptPhoto
import com.azimulkabir.actua.data.receipts.ReceiptScanner
import com.azimulkabir.actua.data.receipts.ReceiptSplits
import com.azimulkabir.actua.data.receipts.ReceiptTextParser
import com.azimulkabir.actua.ui.components.CurrencyDisplay
import com.azimulkabir.actua.ui.components.formatDate
import com.azimulkabir.actua.ui.components.parseStoredDate
import com.azimulkabir.actua.ui.components.storageDate
import com.azimulkabir.actua.ui.components.ActuaScreenHeader
import com.azimulkabir.actua.ui.components.ActuaCardDivider
import com.azimulkabir.actua.ui.components.ActuaFormCard
import com.azimulkabir.actua.ui.components.ActuaFormRow
import com.azimulkabir.actua.ui.components.ActuaGroupLabel
import com.azimulkabir.actua.ui.components.ActuaHeroAmount
import com.azimulkabir.actua.ui.components.ActuaPrimaryActionBar
import com.azimulkabir.actua.ui.components.ActuaSecondaryButton
import com.azimulkabir.actua.ui.components.CategoryIconLabel
import com.azimulkabir.actua.ui.components.LocalCategoryEmojis
import com.azimulkabir.actua.ui.accounts.LocalAccountEmojis
import com.azimulkabir.actua.ui.theme.Spacing
import com.azimulkabir.actua.ui.theme.success
import com.azimulkabir.actua.util.suspendRunCatching
import java.time.Instant
import java.io.File
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.launch
import kotlin.math.abs
import com.azimulkabir.actua.data.preferences.reservesCategoryIconSlot

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTransactionScreen(
    editing: Transaction?,
    onBack: () -> Unit,
    onSave: (Transaction) -> Unit,
    onDelete: (Transaction) -> Unit = {},
    /** Whether [editing] can become a one-time schedule, and how far it is from the upcoming window; null hides the action. */
    oneTimeScheduleInfo: ((Transaction) -> OneTimeScheduleInfo?)? = null,
    onMakeOneTimeSchedule: ((Transaction) -> Unit)? = null,
    modifier: Modifier = Modifier,
    accountOptions: List<String> = listOf("Everyday account", "Cash", "Credit card"),
    offBudgetAccountOptions: Set<String> = emptySet(),
    categoryOptions: List<String> = listOf("Groceries", "Dining", "Transport", "Rent"),
    payeeOptions: List<String> = emptyList(),
    /** Actual's Suggested Payees (favorites, then frequent payees), shown first in the payee picker. */
    suggestedPayees: List<String> = emptyList(),
    accountBalanceLabels: Map<String, String> = emptyMap(),
    categoryBalanceLabels: Map<String, String> = emptyMap(),
    defaultAccount: String? = null,
    /** [defaultAccount] is the account the user is adding from (not just the default account setting), so the walk skips the account step. */
    accountFromContext: Boolean = false,
    defaultCategory: String? = null,
    defaultType: Type = Type.EXPENSE,
    hideDecimalPlaces: Boolean = false,
    conventionalAmountEntry: Boolean = false,
    newTransactionDate: () -> LocalDate = { LocalDate.now() },
    /** Reads receipts on the device; null hides every scan entry. */
    receiptScanner: ReceiptScanner? = null,
    /** The receipt photo kept with the edited transaction on this device, if any. */
    receiptPhoto: ReceiptPhoto? = null,
    /** Name of the receipt photo folder the user chose, or null while photos are kept in private storage. */
    receiptPhotoFolderName: String? = null,
    /** Called with the scanned photo while "Keep the receipt photo" is on, or null; the caller saves or discards it. */
    onKeptReceiptPhotoChange: (File?) -> Unit = {},
    onDeleteReceiptPhoto: () -> Unit = {},
    onPreviewRules: (Transaction) -> Transaction = { it },
    onPreviewDraftPayee: suspend (Transaction, DraftRuleFields) -> Transaction = { transaction, _ -> transaction },
    /** The id of the open account a payee is usually paid from, or null; used when a text draft names no account. */
    onFindUsualAccount: suspend (String) -> String? = { null },
    onFindNearbyPayees: (suspend () -> NearbyPayeeSearchResult)? = null,
    onSavePayeeLocation: (suspend (String) -> PayeeLocationSaveResult)? = null,
    onForgetPayeeLocation: (suspend (String) -> Boolean)? = null,
    /** Map the account and category option labels to ids; see [PickerChoices]. */
    accountChoices: PickerChoices = PickerChoices.EMPTY,
    categoryChoices: PickerChoices = PickerChoices.EMPTY,
    /** New-transaction prefill, e.g. paying a credit card statement: the receiving account's picker label and the amount in cents. */
    prefill: TransactionPrefill? = null,
    /** An image another app shared with Actua, read as a receipt once the form opens; [onSharedReceiptImageRead] clears it. */
    sharedReceiptImage: android.net.Uri? = null,
    onSharedReceiptImageRead: () -> Unit = {},
    /** The user's payment screenshot mappings for this budget, checked before account names. */
    receiptAccountMappings: List<ReceiptAccountMapping> = emptyList(),
    /** Each category's budgeted cents for a month, keyed by category picker label; null hides "Use budgeted amounts". */
    budgetedCentsByCategory: ((java.time.YearMonth) -> Map<String, Long>)? = null,
) {
    // The form works in picker labels, which stay unique when Actual names repeat.
    val accountEmojis = LocalAccountEmojis.current
    val accountOptionEmojis = remember(accountEmojis, accountChoices) {
        accountChoices.choices.mapNotNull { choice ->
            accountEmojis[choice.id]?.let { choice.label to it }
        }.toMap()
    }
    val transferOptionEmojis = remember(accountOptionEmojis) {
        accountOptionEmojis.mapKeys { TRANSFER_PAYEE_PREFIX + it.key }
    }
    val distinctPayeeOptions = remember(payeeOptions) { payeeOptions.distinct() }
    val editingLabels = remember(editing, accountChoices, categoryChoices) {
        editing?.withChoiceLabels(accountChoices, categoryChoices)
    }
    val start = remember(editing, defaultType, prefill) { transactionFormStart(editingLabels, defaultType, prefill) }
    var amountCents by remember(editing, prefill) { mutableStateOf(abs(editing?.amountCents ?: prefill?.amountCents ?: 0L)) }
    // A new transaction opens straight into the amount calculator, then walks the user through
    // the payee, category and account pickers; each step is skipped if it isn't shown.
    var showCalculator by remember(editing, prefill) { mutableStateOf(editing == null && prefill == null) }
    var autoStep by remember(editing) { mutableStateOf<AddStep?>(null) }
    var amountExpression by remember(editing) { mutableStateOf<String?>(null) }
    var confirmDelete by remember(editing) { mutableStateOf(false) }
    var confirmOneTimeSchedule by remember(editing) { mutableStateOf(false) }
    val oneTimeInfo = remember(editing) { editing?.let { oneTimeScheduleInfo?.invoke(it) } }
    var confirmReconciledSave by remember(editing) { mutableStateOf(false) }
    // Like Actual's mobile editor there is no type selector: a `Transfer: <account>` payee makes a
    // transfer, otherwise the sign decides expense or income. [account] is always the edited
    // transaction's own account, so either side of a transfer is edited without swapping.
    var payee by remember(editing, prefill) { mutableStateOf(start.payee) }
    var incoming by remember(editing, defaultType) { mutableStateOf(start.incoming) }
    var category by remember(editing, defaultCategory) {
        mutableStateOf(
            editingLabels?.category?.let { label ->
                if (editing?.categoryId == null && label == "Uncategorized") "" else label
            }
                ?: defaultCategory?.let { categoryChoices.labelOf(null, it) }?.takeIf(categoryOptions::contains).orEmpty(),
        )
    }
    var account by remember(editing, accountOptions, prefill) {
        mutableStateOf(
            editingLabels?.account ?: defaultAccount?.let { accountChoices.labelOf(null, it) }
                ?.takeIf { it in accountOptions && it != prefill?.transferAccount }
                // A transfer can't start and end in the same account.
                ?: accountOptions.firstOrNull { it != prefill?.transferAccount }.orEmpty(),
        )
    }
    var pickedAccount by remember(editing, accountOptions, prefill) { mutableStateOf<String?>(null) }
    var date by remember(editing) { mutableStateOf(editing?.date?.let(::parseStoredDate) ?: newTransactionDate()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var notes by remember(editing) { mutableStateOf(editing?.notes ?: "") }
    var cleared by remember(editing) { mutableStateOf(editing?.cleared ?: false) }
    var splitLines by remember(editing) { mutableStateOf(editingLabels?.splits.orEmpty()) }
    var splitCalculatorIndex by remember { mutableStateOf<Int?>(null) }
    var showSplitPercent by remember { mutableStateOf(false) }
    var splitAmountExpression by remember(editing) { mutableStateOf<String?>(null) }
    var rulesApplied by remember(editing) { mutableStateOf(false) }
    // A picker choice is explicit and must survive a rule preview triggered by a later payee
    // edit; a category filled in by an earlier rule preview is not.
    var categoryIsExplicit by remember(editing) { mutableStateOf(editing != null && category.isNotBlank()) }
    val context = LocalContext.current
    // Foreign entry (#1377): while it is on, the keypad's numbers are in [foreignCurrency] and
    // [amountCents] is their conversion at [foreignRate]. It stays on for new transactions until turned off.
    val foreignRates = remember(context) { ForeignRatePreferences(context) }
    var foreignCurrency by remember { mutableStateOf(foreignRates.lastCurrency) }
    var foreignRate by remember {
        mutableStateOf(foreignRates.lastCurrency?.let(foreignRates::rate)?.let(ForeignAmount::parseDecimal))
    }
    var foreignActive by remember(editing, prefill) {
        mutableStateOf(editing == null && prefill == null && foreignRates.active && foreignRate != null)
    }
    var showForeignRate by remember { mutableStateOf(false) }
    // What the keypad holds: the amount itself, or the foreign amount while foreign entry is on.
    var keypadCents by remember(editing, prefill) { mutableStateOf(amountCents) }
    // The note record foreign entry last added, replaced rather than repeated when the amount changes.
    var foreignNoteSuffix by remember(editing) { mutableStateOf<String?>(null) }
    fun foreignEntry(): ForeignAmount? {
        if (!foreignActive) return null
        val code = foreignCurrency ?: return null
        val rate = foreignRate ?: return null
        return ForeignAmount.fromKeypad(code, keypadCents, rate)
    }
    fun applyKeypad() {
        amountCents = foreignEntry()?.let { it.budgetCents() ?: 0L } ?: keypadCents
    }
    fun recordForeignNote() {
        val entry = foreignEntry()?.takeIf { it.budgetCents() != null }
        if (entry != null) {
            notes = ForeignAmount.appendToNotes(notes, entry.noteSuffix(), foreignNoteSuffix)
            foreignNoteSuffix = entry.noteSuffix()
        } else {
            notes = ForeignAmount.removeFromNotes(notes, foreignNoteSuffix)
            foreignNoteSuffix = null
        }
    }
    val tagRepository = remember { ActiveTagRepository(context) }
    var tagVersion by remember { mutableStateOf(0L) }
    val availableTags = remember(tagVersion) { tagRepository.tags(tagVersion) }
    val transferTarget = transferTargetOf(payee)
    val isTransfer = transferTarget != null
    val isOffBudget = account in offBudgetAccountOptions
    // Actual's mobile editor: only the on-budget leg of an on/off-budget transfer takes a category,
    // whichever direction the money moves.
    val transferTakesCategory = isTransfer && isOffBudget != (transferTarget in offBudgetAccountOptions)
    LaunchedEffect(isOffBudget, isTransfer) {
        if (isOffBudget && !isTransfer) {
            category = ""
            categoryIsExplicit = false
            splitLines = splitLines.map { it.copy(category = "") }
        }
    }
    // Like Actual's mobile editor, a reconciled row shows a locked Reconciled toggle and stays
    // cleared; moving it to another account unreconciles it there (#746).
    val staysReconciled = editing?.reconciled == true && account == editingLabels?.account
    val isSplit = splitLines.isNotEmpty()
    val splitTotal = splitLines.sumOf { if (it.isOpposite) -it.amountCents else it.amountCents }
    val splitIsValid = !isSplit || (splitLines.size >= 2 && splitLines.all { line ->
        val lineTarget = transferTargetOf(line.payee)
        val lineCatNeeded = !isOffBudget && (lineTarget == null || lineTarget in offBudgetAccountOptions)
        (!lineCatNeeded || line.childId != null || line.category.isNotBlank()) && line.amountCents > 0
    } && splitTotal == amountCents)
    val canSave = amountCents >= 0 && account.isNotBlank() && transferTarget != account && splitIsValid
    val categoryApplies = if (isTransfer) transferTakesCategory else !isSplit && !isOffBudget
    // Steps whose field is already decided are skipped; the fields stay editable by tapping them.
    val accountDecided = account.isNotBlank() && account != transferTarget &&
        (accountFromContext || account == pickedAccount)
    val walkStep = resolveAddStep(autoStep, categoryApplies, category.isNotBlank(), accountDecided)
    LaunchedEffect(walkStep) {
        if (walkStep != autoStep) autoStep = walkStep
    }
    val cursorTransition = rememberInfiniteTransition(label = "Amount cursor")
    val cursorAlpha by cursorTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(520), repeatMode = RepeatMode.Reverse),
        label = "Amount cursor alpha",
    )
    val blinkingCursor = if (cursorAlpha > 0.5f) " │" else ""
    val currencySymbol = currencyInputPrefix()
    val signToggleLabel = when {
        isTransfer -> stringResource(R.string.transaction_reverse_transfer)
        incoming -> stringResource(R.string.transaction_switch_to_expense)
        else -> stringResource(R.string.transaction_switch_to_income)
    }
    val formDraft = { formCategory: String ->
        transactionFromForm(
            id = editing?.id.orEmpty(),
            date = storageDate(date),
            payee = payee,
            category = formCategory,
            account = account,
            incoming = incoming,
            amountCents = amountCents,
            cleared = cleared || staysReconciled,
            notes = notes,
            splits = if (isOffBudget) splitLines.map { it.copy(category = "") } else splitLines,
            rulesApplied = rulesApplied,
            categoryIsExplicit = categoryIsExplicit,
        ).resolveChoices(accountChoices, categoryChoices)
    }
    val draft = {
        formDraft(
            when {
                isTransfer -> if (transferTakesCategory) category else ""
                isOffBudget -> ""
                editing != null -> category
                else -> category.ifBlank { "Uncategorized" }
            },
        )
    }
    val saveWarning = editing?.let { reconciledWarningRes(listOf(it), ReconciledAction.EDIT) }
    val saveTransaction = {
        if (canSave) {
            if (saveWarning != null) confirmReconciledSave = true else onSave(draft())
        }
    }
    var pendingSplitChange by remember(editing, prefill) { mutableStateOf<SplitChange?>(null) }
    val applyPayeeChange: (String) -> Unit = { value ->
        val target = transferTargetOf(value)
        payee = value
        if (target != null) {
            splitLines = emptyList()
            if (isOffBudget == (target in offBudgetAccountOptions)) category = ""
        }
        if (editing == null && !isSplit && (target != null || !isOffBudget)) {
            val preview = onPreviewRules(formDraft(category))
            if (target == null) {
                payee = preview.payee
                // A picker choice survives a rule the payee edit triggers; the rule
                // may still fill in a category the user hasn't touched.
                if (!categoryIsExplicit || category.isBlank()) {
                    category = categoryChoices.labelOf(preview.categoryId, preview.category)
                }
                account = accountChoices.labelOf(preview.accountId, preview.account)
                incoming = preview.type == Type.INCOME
            }
            cleared = preview.cleared
            notes = preview.notes
            parseStoredDate(preview.date)?.let { date = it }
            amountCents = abs(preview.amountCents)
            rulesApplied = preview.rulesApplied
        }
    }

    fun applySplitChange(change: SplitChange) {
        when (change) {
            SplitChange.All -> {
                category = if (isOffBudget) "" else splitLines.firstOrNull()?.category.orEmpty()
                splitLines = emptyList()
            }
            is SplitChange.Line -> if (splitLines.getOrNull(change.index) == change.line && splitLines.size > 2) {
                splitLines = splitLines.toMutableList().also { it.removeAt(change.index) }
            }
            is SplitChange.Transfer -> applyPayeeChange(change.payee)
        }
    }
    fun requestSplitChange(change: SplitChange) {
        val removed = if (change is SplitChange.Line) listOf(change.line) else splitLines
        if (removed.any(::hasEnteredSplitDetails)) pendingSplitChange = change else applySplitChange(change)
    }
    val onPayeeChange: (String) -> Unit = { value ->
        if (transferTargetOf(value) != null && splitLines.isNotEmpty()) requestSplitChange(SplitChange.Transfer(value))
        else applyPayeeChange(value)
    }
    pendingSplitChange?.let { change ->
        AlertDialog(
            onDismissRequest = { pendingSplitChange = null },
            title = { Text(stringResource(if (change is SplitChange.Line) R.string.g080_tx_remove_line else R.string.g080_tx_remove_split)) },
            text = { Text(stringResource(if (change is SplitChange.Transfer) R.string.g080_tx_transfer_warning else R.string.g080_tx_split_warning)) },
            dismissButton = { TextButton(onClick = { pendingSplitChange = null }) { Text(stringResource(R.string.action_cancel)) } },
            confirmButton = { TextButton(onClick = {
                pendingSplitChange = null
                applySplitChange(change)
            }) { Text(stringResource(R.string.action_continue)) } },
        )
    }
    val aiCredentials = remember(context) { CredentialStore(context) }
    var showTextDraft by remember(editing, prefill) { mutableStateOf(false) }
    var transactionDescription by remember(editing, prefill) { mutableStateOf("") }
    if (showTextDraft) {
        TransactionTextDraftDialog(
            credentials = aiCredentials,
            text = transactionDescription,
            onTextChange = { transactionDescription = it },
            currencyCode = CurrencyDisplay.code,
            onDraft = apply@{ draft ->
                val resolvedAccount = resolveTransactionDraftChoice(draft.account, accountChoices, accountOptions)
                val draftPayee = resolveTransactionDraftPayee(draft.payee, payeeOptions, TRANSFER_PAYEE_PREFIX)
                // With no stated account, and not adding from a specific account, the payee's usual
                // account beats the starting one; a rule can still set its own account afterwards.
                val usualAccount = if (resolvedAccount == null && !accountFromContext && editing == null &&
                    draftPayee != null && transferTargetOf(draftPayee) == null
                ) {
                    onFindUsualAccount(draftPayee)?.let { id ->
                        accountChoices.choiceById(id)?.label?.takeIf { it in accountOptions }
                    }
                } else null
                val sourceAccount = resolvedAccount ?: usualAccount ?: account
                val resolvedPayee = draftPayee?.takeUnless { transferTargetOf(it) == sourceAccount }
                val resolvedTransfer = resolvedPayee?.let(::transferTargetOf)
                val sourceOffBudget = sourceAccount in offBudgetAccountOptions
                val takesCategory = if (resolvedTransfer == null) !sourceOffBudget
                    else sourceOffBudget != (resolvedTransfer in offBudgetAccountOptions)
                val resolvedCategory = if (takesCategory) {
                    resolveTransactionDraftChoice(draft.category, categoryChoices, categoryOptions)
                } else null
                if (draft.amountCents == null && draft.incoming == null && draft.date == null &&
                    resolvedPayee == null && draft.notes == null && resolvedAccount == null && resolvedCategory == null
                ) return@apply false
                val draftIncoming = draft.incoming ?: incoming
                val draftNotes = draft.notes ?: if (draft.amountCents != null) {
                    ForeignAmount.removeFromNotes(notes, foreignNoteSuffix)
                } else notes
                val form = transactionFromForm(
                    id = "",
                    date = storageDate(draft.date ?: date),
                    payee = resolvedPayee ?: payee,
                    category = if (takesCategory) resolvedCategory ?: category else "",
                    account = sourceAccount,
                    incoming = draftIncoming,
                    amountCents = draft.amountCents ?: amountCents,
                    cleared = cleared,
                    notes = draftNotes,
                    splits = emptyList(),
                    rulesApplied = rulesApplied && (resolvedPayee == null || resolvedPayee == payee),
                    categoryIsExplicit = takesCategory && (resolvedCategory != null || categoryIsExplicit),
                ).resolveChoices(accountChoices, categoryChoices)
                val preview = if (resolvedPayee != null && resolvedPayee in payeeOptions &&
                    (resolvedTransfer != null || !sourceOffBudget)
                ) {
                    onPreviewDraftPayee(form, DraftRuleFields(
                        account = resolvedAccount != null,
                        amount = draft.amountCents != null,
                        date = draft.date != null,
                        direction = draft.incoming != null,
                        notes = draft.notes != null,
                    ))
                } else form

                val previewAmount = abs(preview.amountCents)
                if (draft.amountCents != null) {
                    foreignActive = false
                    foreignNoteSuffix = null
                    amountCents = previewAmount
                    keypadCents = previewAmount
                } else if (previewAmount != amountCents) {
                    amountCents = previewAmount
                    if (!foreignActive) keypadCents = previewAmount
                }
                if (resolvedPayee != null) payee = if (resolvedTransfer == null) preview.payee else resolvedPayee
                account = if (resolvedTransfer == null) accountChoices.labelOf(preview.accountId, preview.account)
                    else sourceAccount
                resolvedAccount?.let { pickedAccount = it }
                category = categoryChoices.labelOf(preview.categoryId, preview.category)
                categoryIsExplicit = preview.categoryIsExplicit
                incoming = if (resolvedTransfer != null) draftIncoming else preview.type == Type.INCOME
                parseStoredDate(preview.date)?.let { date = it }
                notes = preview.notes
                cleared = preview.cleared
                rulesApplied = preview.rulesApplied
                amountExpression = null
                autoStep = null
                showTextDraft = false
                transactionDescription = ""
                true
            },
            onDismiss = { showTextDraft = false },
        )
    }

    var showReceiptScan by remember { mutableStateOf(false) }
    // A scan of an existing transaction waits here until the user picks what it may change.
    var pendingEditScan by remember { mutableStateOf<ReceiptScan?>(null) }
    var receiptSplitOffer by remember { mutableStateOf<ParsedReceipt?>(null) }
    val scanContext = LocalContext.current
    val scanLocale = LocalConfiguration.current.locales[0]
    var scannedPhoto by remember { mutableStateOf<File?>(null) }
    var keepScannedPhoto by remember { mutableStateOf(false) }
    var showReceiptPhoto by remember { mutableStateOf(false) }
    // What a scanned payment screenshot said about the paying account, until the form closes.
    var receiptAccountNotice by remember(editing) { mutableStateOf<ReceiptAccountNoticeText?>(null) }
    LaunchedEffect(scannedPhoto, keepScannedPhoto) {
        onKeptReceiptPhotoChange(scannedPhoto.takeIf { keepScannedPhoto })
    }
    // The scanned photo is only a cache file until a save moves it into the receipt photo folder (before this
    // form goes away); anything left when the form closes is deleted.
    DisposableEffect(Unit) {
        onDispose {
            scannedPhoto?.delete()
            pendingEditScan?.photo?.delete()
        }
    }
    val applyReceipt: (ReceiptScan) -> Unit = { (rows, photo, ai) ->
        scannedPhoto?.delete()
        scannedPhoto = photo
        keepScannedPhoto = false
        val local = ReceiptTextParser.parse(
            rows = rows,
            decimalPlaces = CurrencyDisplay.decimalPlaces,
            today = LocalDate.now(),
            knownPayees = distinctPayeeOptions,
            dayFirst = localeIsDayFirst(scanLocale),
        )
        val parsed = if (ai == null) local else local.copy(
            payee = ai.payee?.takeUnless { transferTargetOf(it) != null } ?: local.payee,
            date = ai.date ?: local.date,
            totalCents = ai.totalCents,
            paymentMethods = ai.paymentMethod?.let { listOf(it) } ?: local.paymentMethods,
        )
        // The photo only suggests values; every field stays editable and nothing is saved here.
        receiptSplitOffer = null
        showCalculator = false
        amountExpression = null
        autoStep = null
        parsed.payee?.let(onPayeeChange)
        parsed.date?.let { date = it }
        receiptAccountNotice = suggestReceiptAccount(
            parsed = parsed,
            accountChoices = accountChoices,
            accountOptions = accountOptions,
            mappings = receiptAccountMappings,
            excluded = transferTargetOf(payee),
            onAccount = { account = it },
        )
        val total = parsed.totalCents
        if (total != null) {
            amountCents = total
            incoming = ai?.incoming ?: false
            // Tax and items are only offered as split lines; the user decides.
            val hasTax = parsed.taxCents != null
            if (!incoming && (hasTax || parsed.items.size >= 2) && transferTargetOf(payee) == null &&
                (ai == null || local.totalCents == ai.totalCents)
            ) receiptSplitOffer = parsed
        } else {
            Toast.makeText(scanContext, R.string.scan_receipt_no_total, Toast.LENGTH_LONG).show()
        }
        if (notes.isBlank()) ai?.itemName?.let { notes = it }
        if (category.isBlank() && categoryApplies && account !in offBudgetAccountOptions && transferTargetOf(payee) == null) {
            ai?.categoryHint?.let { hint ->
                categoryOptions.singleOrNull { it.equals(hint, ignoreCase = true) }?.let {
                    category = it
                    categoryIsExplicit = true
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().imePadding()) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_cancel))
            }
            Text(if (editing == null) stringResource(R.string.transaction_add) else stringResource(R.string.transaction_edit),
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f))
            if (editing != null) {
                IconButton(onClick = { confirmDelete = true }) {
                    Icon(
                        Icons.Outlined.Delete,
                        contentDescription = stringResource(R.string.transaction_delete),
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())
                .padding(start = Spacing.screenHorizontal, end = Spacing.screenHorizontal, bottom = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            if (receiptScanner != null && prefill == null) {
                ActuaSecondaryButton(
                    text = stringResource(R.string.scan_receipt),
                    onClick = { showReceiptScan = true },
                    icon = Icons.Outlined.CameraAlt,
                )
            }
            if (editing == null && prefill == null && !isSplit && !isTransfer && aiCredentials.receiptAiEnabled) {
                ActuaSecondaryButton(
                    text = stringResource(R.string.transaction_ai_draft_title),
                    onClick = {
                        showCalculator = false
                        autoStep = null
                        showTextDraft = true
                    },
                    icon = Icons.Outlined.AutoAwesome,
                )
            }
            receiptAccountNotice?.let { notice -> ReceiptAccountNotice(notice) { receiptAccountNotice = null } }
            // While the keypad takes a foreign amount, the hero shows it in that currency with the conversion below.
            val showForeignInHero = showCalculator && foreignActive && foreignCurrency != null
            val heroCents = if (showForeignInHero) keypadCents else amountCents
            AmountHero(
                amountText = when {
                    showCalculator && amountExpression != null -> amountExpression.orEmpty()
                    heroCents == 0L -> "0"
                    else -> centsToInput(heroCents)
                },
                currencySymbol = if (showForeignInHero) "${foreignCurrency.orEmpty()} " else currencySymbol,
                kind = when {
                    isTransfer -> AmountKind.Transfer
                    incoming -> AmountKind.Income
                    else -> AmountKind.Expense
                },
                isZero = amountCents == 0L && amountExpression.isNullOrEmpty(),
                direction = transferTarget?.let { target ->
                    if (incoming) stringResource(R.string.transaction_transfer_direction, target, account)
                    else stringResource(R.string.transaction_transfer_direction, account, target)
                },
                editing = showCalculator,
                cursorAlpha = cursorAlpha,
                toggleLabel = signToggleLabel,
                hint = when {
                    showForeignInHero -> stringResource(
                        R.string.amount_foreign_result,
                        formatMoneyCents(amountCents, hideDecimalPlaces = false),
                    )
                    hideDecimalPlaces -> stringResource(R.string.transaction_decimal_hidden)
                    else -> null
                },
                onAmountClick = {
                    amountExpression = null
                    if (!foreignActive) keypadCents = amountCents
                    showCalculator = true
                },
                onToggleSign = { incoming = !incoming },
            )
            ActuaFormCard {
                PickerTextField(
                    label = stringResource(R.string.transaction_payee), value = payee,
                    options = distinctPayeeOptions.filterNot { it == TRANSFER_PAYEE_PREFIX + account },
                    suggested = suggestedPayees,
                    pickerEmojis = transferOptionEmojis,
                    supportingValues = accountBalanceLabels.mapKeys { TRANSFER_PAYEE_PREFIX + it.key },
                    onValueChange = onPayeeChange,
                    allowCustom = true,
                    autoOpen = walkStep == AddStep.Payee,
                    onAutoOpenHandled = { autoStep = null },
                    onPicked = { if (editing == null && pendingSplitChange == null) autoStep = AddStep.Category },
                    onFindNearby = onFindNearbyPayees,
                    onSavePayeeLocation = onSavePayeeLocation,
                    onForgetPayeeLocation = onForgetPayeeLocation,
                    rowIcon = if (isTransfer) Icons.Outlined.SwapHoriz else Icons.Outlined.Storefront,
                    rowValue = transferTarget,
                    rowCaption = if (isTransfer) stringResource(R.string.transaction_type_transfer) else null,
                    placeholder = stringResource(R.string.transaction_choose_payee),
                )
                if (!isSplit) {
                    ActuaCardDivider()
                    if (categoryApplies) {
                        PickerTextField(
                            label = stringResource(R.string.transaction_category), value = category, options = categoryOptions,
                            sections = categoryChoices.sections,
                            iconCategories = categoryChoices,
                            supportingValues = categoryBalanceLabels,
                            onValueChange = { category = it; categoryIsExplicit = true },
                            clearOptionLabel = stringResource(R.string.transaction_uncategorized)
                                .takeIf { editing != null && category.isNotBlank() },
                            autoOpen = walkStep == AddStep.Category,
                            onAutoOpenHandled = { autoStep = null },
                            onPicked = { if (editing == null) autoStep = AddStep.Account },
                            rowIcon = Icons.Outlined.Category,
                            placeholder = stringResource(R.string.transaction_uncategorized),
                        )
                    } else {
                        ActuaFormRow(
                            icon = Icons.Outlined.Category,
                            label = stringResource(R.string.transaction_category),
                            value = if (isOffBudget) stringResource(R.string.entity_off_budget)
                            else stringResource(R.string.transaction_type_transfer),
                            caption = when {
                                isOffBudget -> stringResource(R.string.transaction_off_budget_no_categories)
                                else -> stringResource(R.string.transaction_transfer_not_categorized)
                            },
                            enabled = false,
                        )
                    }
                }
                ActuaCardDivider()
                PickerTextField(
                    label = stringResource(R.string.transaction_account),
                    value = account, options = accountOptions.filterNot { it == transferTarget },
                    supportingValues = accountBalanceLabels,
                    pickerEmojis = accountOptionEmojis,
                    onValueChange = {
                        account = it
                        pickedAccount = it
                        if (it in offBudgetAccountOptions && !isTransfer) {
                            category = ""
                            splitLines = splitLines.map { line -> line.copy(category = "") }
                        }
                    },
                    autoOpen = walkStep == AddStep.Account,
                    onAutoOpenHandled = { autoStep = null },
                    rowIcon = Icons.Outlined.AccountBalanceWallet,
                    placeholder = stringResource(R.string.transaction_choose_account),
                )
            }
            if (!isTransfer) {
                if (!isSplit) {
                    ActuaSecondaryButton(
                        text = if (isOffBudget) stringResource(R.string.transaction_split)
                        else stringResource(R.string.transaction_split_multiple_categories),
                        onClick = {
                            splitLines = if (editing == null) listOf(SplitLine(), SplitLine())
                            else listOf(
                                SplitLine(category = category, amountCents = amountCents), SplitLine(),
                            )
                        },
                        icon = Icons.AutoMirrored.Outlined.CallSplit,
                    )
                } else {
                    SplitHeader(
                        title = if (isOffBudget) stringResource(R.string.transaction_split)
                        else stringResource(R.string.transaction_split_categories),
                        onRemove = { requestSplitChange(SplitChange.All) },
                    )
                    // Divide the total across the lines (#1376): only the form changes until Save. Every
                    // line takes the parent's direction so the shares add up to the total.
                    fun divideSplit(amounts: List<Long>) {
                        splitLines = splitLines.zip(amounts) { line, cents -> line.copy(amountCents = cents, isOpposite = false) }
                    }
                    if (showSplitPercent) SplitPercentDialog(
                        lineCount = splitLines.size,
                        totalCents = amountCents,
                        currencySymbol = currencySymbol,
                        onDismiss = { showSplitPercent = false },
                        onApply = { amounts ->
                            divideSplit(amounts)
                            showSplitPercent = false
                        },
                    )
                    splitLines.forEachIndexed { index, line ->
                        fun update(changed: SplitLine) {
                            splitLines = splitLines.toMutableList().also { it[index] = changed }
                        }
                        val remaining = amountCents - splitTotal
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    stringResource(R.string.transaction_split_number, index + 1),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f).padding(start = Spacing.xs),
                                )
                                if (splitLines.size > 2) {
                                    TextButton(onClick = {
                                        requestSplitChange(SplitChange.Line(index, line))
                                    }) { Text(stringResource(R.string.transaction_remove_this_split), color = MaterialTheme.colorScheme.error) }
                                }
                            }
                            ActuaFormCard {
                                val lineTransferTarget = transferTargetOf(line.payee)
                                val lineCategoryApplies = when {
                                    isOffBudget -> false
                                    lineTransferTarget != null -> lineTransferTarget in offBudgetAccountOptions
                                    else -> true
                                }
                                if (lineCategoryApplies) {
                                    PickerTextField(
                                        label = stringResource(R.string.transaction_category),
                                        value = line.category,
                                        options = categoryOptions,
                                        sections = categoryChoices.sections,
                                        iconCategories = categoryChoices,
                                        supportingValues = categoryBalanceLabels,
                                        onValueChange = { value -> update(line.copy(category = value)) },
                                        clearOptionLabel = stringResource(R.string.transaction_uncategorized)
                                            .takeIf { line.childId != null && line.category.isNotBlank() },
                                        rowIcon = Icons.Outlined.Category,
                                        placeholder = stringResource(R.string.transaction_uncategorized),
                                    )
                                    ActuaCardDivider()
                                }
                                val splitAmountInput = when {
                                    splitCalculatorIndex == index && splitAmountExpression != null ->
                                        splitAmountExpression.orEmpty()
                                    line.amountCents == 0L -> ""
                                    else -> centsToInput(line.amountCents)
                                }
                                val splitAmountPresentation = amountFieldPresentation(
                                    currencySymbol = currencySymbol,
                                    input = splitAmountInput,
                                    active = splitCalculatorIndex == index,
                                    cursor = blinkingCursor,
                                    amountPlaceholder = stringResource(R.string.transaction_amount_label),
                                )
                                ActuaFormRow(
                                    icon = Icons.Outlined.Calculate,
                                    label = stringResource(R.string.transaction_amount_label),
                                    value = splitAmountPresentation.value.ifEmpty {
                                        if (splitAmountPresentation.showEmptyCaret) withCurrencySymbol(blinkingCursor.trim(), currencySymbol)
                                        else stringResource(R.string.transaction_add_amount)
                                    },
                                    valueIsPlaceholder = line.amountCents == 0L,
                                    caption = if (line.amountCents == 0L && remaining > 0) {
                                        stringResource(
                                            R.string.transaction_remaining_amount,
                                            withCurrencySymbol(centsToInput(remaining), currencySymbol),
                                        )
                                    } else null,
                                    trailing = if (line.amountCents == 0L && remaining > 0) {
                                        {
                                            TextButton(onClick = { update(line.copy(amountCents = remaining)) }) {
                                                Text(stringResource(R.string.transaction_use_remaining_button))
                                            }
                                        }
                                    } else null,
                                    onClick = {
                                        splitAmountExpression = null
                                        splitCalculatorIndex = index
                                    },
                                )
                                ActuaCardDivider()
                                ActuaFormRow(
                                    icon = Icons.Outlined.SwapVert,
                                    label = stringResource(R.string.transaction_opposite_direction),
                                    value = null,
                                    caption = if (line.isOpposite) stringResource(R.string.transaction_opposite_direction_hint)
                                        else stringResource(R.string.transaction_same_direction_hint),
                                    checked = line.isOpposite,
                                    onClick = { update(line.copy(isOpposite = !line.isOpposite)) },
                                )
                                ActuaCardDivider()
                                PickerTextField(
                                    label = stringResource(R.string.transaction_payee),
                                    value = line.payee,
                                    options = splitLinePayeeOptions(distinctPayeeOptions, account),
                                    pickerEmojis = transferOptionEmojis,
                                    onValueChange = { value -> update(line.copy(payee = value)) },
                                    allowCustom = true,
                                    rowIcon = Icons.Outlined.Storefront,
                                    placeholder = stringResource(R.string.transaction_optional),
                                )
                                ActuaCardDivider()
                                TagAutocompleteField(
                                    value = line.notes,
                                    tags = availableTags,
                                    onValueChange = { value -> update(line.copy(notes = value)) },
                                    onCreateTag = { name -> tagRepository.create(name)?.also { tagVersion += 1 } },
                                    label = stringResource(R.string.transaction_split_note),
                                    modifier = Modifier.fillMaxWidth(),
                                    rowIcon = Icons.AutoMirrored.Outlined.Notes,
                                    placeholder = stringResource(R.string.transaction_add_note_or_tag),
                                )
                            }
                        }
                    }
                    ActuaSecondaryButton(
                        text = stringResource(R.string.transaction_add_another_split),
                        onClick = { splitLines = splitLines + SplitLine() },
                        icon = Icons.Outlined.Add,
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        SplitDivideButton(
                            text = stringResource(R.string.transaction_split_divide_evenly),
                            icon = Icons.Outlined.Balance,
                            enabled = amountCents >= splitLines.size,
                            onClick = { divideSplit(SplitDivision.evenly(amountCents, splitLines.size)) },
                            modifier = Modifier.weight(1f).testTag("splitDivideEvenly"),
                        )
                        SplitDivideButton(
                            text = stringResource(R.string.transaction_split_divide_percent),
                            icon = Icons.Outlined.Percent,
                            enabled = amountCents > 0,
                            onClick = { showSplitPercent = true },
                            modifier = Modifier.weight(1f).testTag("splitDividePercent"),
                        )
                    }
                    if (budgetedCentsByCategory != null) {
                        val budgetedAmounts = remember(splitLines.map { it.category }, date, budgetedCentsByCategory) {
                            SplitDivision.budgeted(
                                splitLines.map { it.category },
                                splitLines.map { it.amountCents },
                                budgetedCentsByCategory(java.time.YearMonth.from(date)),
                            )
                        }
                        SplitDivideButton(
                            text = stringResource(R.string.transaction_split_use_budgeted),
                            icon = Icons.Outlined.AccountBalanceWallet,
                            enabled = budgetedAmounts != null,
                            onClick = { budgetedAmounts?.let(::divideSplit) },
                            modifier = Modifier.fillMaxWidth().testTag("splitUseBudgeted"),
                        )
                    }
                    Text(
                        if (splitTotal == amountCents) stringResource(R.string.transaction_split_total_matches)
                        else stringResource(
                            R.string.transaction_remaining,
                            withCurrencySymbol(centsToInput(amountCents - splitTotal), currencySymbol),
                        ),
                        color = if (splitTotal == amountCents) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = Spacing.xs),
                    )
                }
            }
            ActuaFormCard {
                ActuaFormRow(
                    icon = Icons.Outlined.CalendarMonth,
                    label = stringResource(R.string.transaction_date),
                    value = formatDate(date),
                    onClick = { showDatePicker = true },
                )
                ActuaCardDivider()
                if (staysReconciled) {
                    ActuaFormRow(
                        icon = Icons.Outlined.Lock,
                        label = stringResource(R.string.transaction_reconciled),
                        value = null,
                        caption = stringResource(R.string.transaction_reconciled_stays_cleared),
                        checked = true,
                        enabled = false,
                    )
                } else {
                    ActuaFormRow(
                        icon = Icons.Outlined.CheckCircleOutline,
                        label = stringResource(R.string.transaction_cleared),
                        value = null,
                        checked = cleared,
                        onClick = { cleared = !cleared },
                    )
                }
                ActuaCardDivider()
                TagAutocompleteField(
                    value = notes,
                    tags = availableTags,
                    onValueChange = { notes = it },
                    onCreateTag = { name -> tagRepository.create(name)?.also { tagVersion += 1 } },
                    label = stringResource(R.string.transaction_notes),
                    modifier = Modifier.fillMaxWidth(),
                    rowIcon = Icons.AutoMirrored.Outlined.Notes,
                    placeholder = stringResource(R.string.transaction_add_note_or_tag),
                )
            }
        }
        if (editing != null && onMakeOneTimeSchedule != null && oneTimeInfo != null && oneTimeInfo.problem == null) {
            ActuaSecondaryButton(
                text = stringResource(R.string.transaction_make_one_time_schedule),
                onClick = { confirmOneTimeSchedule = true },
                icon = Icons.Outlined.Event,
            )
        }
        if (scannedPhoto != null) {
            ActuaFormCard {
                ActuaFormRow(
                    icon = Icons.Outlined.CameraAlt,
                    label = stringResource(R.string.receipt_photo_keep),
                    value = null,
                    caption = if (receiptPhotoFolderName != null) {
                        stringResource(R.string.receipt_photo_keep_caption_folder, receiptPhotoFolderName)
                    } else {
                        stringResource(R.string.receipt_photo_keep_caption)
                    },
                    checked = keepScannedPhoto,
                    onClick = { keepScannedPhoto = !keepScannedPhoto },
                )
            }
        }
        if (editing != null && receiptPhoto != null) {
            ActuaFormCard {
                ActuaFormRow(
                    icon = Icons.Outlined.CameraAlt,
                    label = stringResource(R.string.receipt_photo_title),
                    value = stringResource(R.string.receipt_photo_view),
                    caption = stringResource(
                        if (receiptPhoto?.inFolder == true) R.string.receipt_photo_in_folder_caption
                        else R.string.receipt_photo_keep_caption,
                    ),
                    onClick = { showReceiptPhoto = true },
                )
            }
        }
        ActuaPrimaryActionBar(
            text = stringResource(R.string.action_save),
            onClick = saveTransaction,
            enabled = canSave,
            icon = Icons.Outlined.Check,
        )
        }
    }
    if (showReceiptPhoto && receiptPhoto != null) {
        ReceiptPhotoDialog(
            photo = receiptPhoto,
            onDismiss = { showReceiptPhoto = false },
            onRemove = { showReceiptPhoto = false; onDeleteReceiptPhoto() },
        )
    }
    receiptSplitOffer?.let { offer ->
        val taxNote = stringResource(R.string.receipt_split_tax_note)
        ReceiptSplitDialog(
            taxText = offer.taxCents?.let { withCurrencySymbol(centsToInput(it), currencySymbol) },
            itemCount = offer.items.size,
            onConfirm = { includeTax, includeItems ->
                val lines = ReceiptSplits.build(
                    totalCents = amountCents,
                    taxCents = offer.taxCents,
                    items = offer.items,
                    includeTax = includeTax,
                    includeItems = includeItems,
                    category = category,
                    taxNote = taxNote,
                )
                if (lines.isNotEmpty()) splitLines = lines
                receiptSplitOffer = null
            },
            onDismiss = { receiptSplitOffer = null },
        )
    }
    if (receiptScanner != null) {
        ReceiptScanHost(
            scanner = receiptScanner,
            show = showReceiptScan,
            onDismiss = { showReceiptScan = false },
            onScanned = { scan ->
                if (editing != null) pendingEditScan = scan else applyReceipt(scan)
            },
            decimalPlaces = CurrencyDisplay.decimalPlaces,
            sharedImage = sharedReceiptImage.takeIf { editing == null },
            onSharedImageRead = onSharedReceiptImageRead,
        )
    } else if (sharedReceiptImage != null) {
        // This build cannot read images: open the empty form and say so.
        LaunchedEffect(sharedReceiptImage) {
            Toast.makeText(scanContext, R.string.scan_shared_image_unavailable, Toast.LENGTH_LONG).show()
            onSharedReceiptImageRead()
        }
    }
    pendingEditScan?.let { scan ->
        val photo = scan.photo
        ReceiptEditChoiceDialog(
            canAttachPhoto = photo != null,
            onAttachOnly = {
                scannedPhoto?.delete()
                scannedPhoto = photo
                keepScannedPhoto = true
                pendingEditScan = null
            },
            onReplaceDetails = {
                pendingEditScan = null
                applyReceipt(scan)
                keepScannedPhoto = photo != null
            },
            onDismiss = {
                photo?.delete()
                pendingEditScan = null
            },
        )
    }
    // The type the keypad's own sign is applied to: the form's type when it opened, flipped by ±.
    var keypadIncoming by remember(showCalculator) { mutableStateOf(incoming) }
    if (showCalculator) CalculatorAmountSheet(
        title = if (editing == null) stringResource(R.string.transaction_amount)
        else stringResource(R.string.transaction_edit_amount),
        initialCents = if (foreignActive) keypadCents else amountCents,
        conventionalAmountEntry = conventionalAmountEntry,
        onDismiss = {
            showCalculator = false
            amountExpression = null
            recordForeignNote()
        },
        // The keypad does signed arithmetic: the amount is the size of the result and a negative
        // result is the opposite of the keypad's own type (see [incomingAfterEntry]). ± flips that
        // type, as the chip does.
        signedEntry = true,
        onApply = { signed ->
            keypadCents = abs(signed)
            applyKeypad()
            incoming = incomingAfterEntry(keypadIncoming, signed)
        },
        onExpressionChange = { amountExpression = it },
        onDone = { if (editing == null) autoStep = AddStep.Payee },
        onToggleSign = {
            keypadIncoming = !keypadIncoming
            incoming = !incoming
        },
        toggleSignLabel = signToggleLabel,
        foreignLabel = foreignCurrency?.let { code -> foreignRate?.let { "$code @ ${it.toPlainString()}" } }
            ?: stringResource(R.string.amount_foreign_currency),
        foreignActive = foreignActive,
        onForeignToggle = {
            if (foreignCurrency == null || foreignRate == null) {
                showCalculator = false
                amountExpression = null
                showForeignRate = true
            } else {
                foreignActive = !foreignActive
                if (editing == null) foreignRates.active = foreignActive
                applyKeypad()
            }
        },
        onForeignEdit = if (foreignCurrency != null && foreignRate != null) {
            {
                showCalculator = false
                amountExpression = null
                showForeignRate = true
            }
        } else null,
    )
    if (showForeignRate) ForeignRateDialog(
        rates = foreignRates,
        onDismiss = {
            showForeignRate = false
            showCalculator = true
        },
        onApply = { code, rate ->
            foreignCurrency = code
            foreignRate = rate
            foreignActive = true
            if (editing == null) foreignRates.active = true
            showForeignRate = false
            applyKeypad()
            showCalculator = true
        },
    )
    splitCalculatorIndex?.let { index ->
        val line = splitLines.getOrNull(index)
        if (line != null) CalculatorAmountSheet(
            title = stringResource(R.string.transaction_split_amount, index + 1),
            initialCents = line.amountCents,
            conventionalAmountEntry = conventionalAmountEntry,
            onDismiss = {
                splitCalculatorIndex = null
                splitAmountExpression = null
            },
            onApply = { value ->
                splitLines = splitLines.toMutableList().also { it[index] = line.copy(amountCents = value) }
            },
            onExpressionChange = { splitAmountExpression = it },
        ) else splitCalculatorIndex = null
    }
    if (confirmReconciledSave && saveWarning != null) {
        ReconciledConfirmDialog(
            messageRes = saveWarning,
            onConfirm = {
                confirmReconciledSave = false
                if (canSave) onSave(draft())
            },
            onDismiss = { confirmReconciledSave = false },
        )
    }
    if (confirmOneTimeSchedule && editing != null && oneTimeInfo != null) {
        AlertDialog(
            onDismissRequest = { confirmOneTimeSchedule = false },
            title = { Text(stringResource(R.string.transaction_make_one_time_schedule_question)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.transaction_make_one_time_schedule_message, parseStoredDate(editing.date)?.let(::formatDate) ?: editing.date))
                    oneTimeInfo.window?.takeIf { it.beyondWindow }?.let { window ->
                        Text(
                            pluralStringResource(
                                R.plurals.transaction_one_time_schedule_beyond_window,
                                window.daysUntil, window.daysUntil, window.upcomingDays,
                            ),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmOneTimeSchedule = false
                    onMakeOneTimeSchedule?.invoke(editing)
                }) { Text(stringResource(R.string.transaction_make_one_time_schedule_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmOneTimeSchedule = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
    if (confirmDelete && editing != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.transaction_delete_question)) },
            text = {
                Text(
                    stringResource(
                        reconciledWarningRes(listOf(editing), ReconciledAction.DELETE)
                            ?: R.string.transaction_delete_budget_message,
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDelete(editing)
                }) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    showDatePicker = false
                }) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text(stringResource(R.string.action_cancel)) } },
        ) { DatePicker(state = pickerState) }
    }
}

internal enum class AddStep { Payee, Category, Account }

/**
 * The step of the automatic walk (payee, then category, then account) to open for [step], skipping a step
 * whose field is already decided: the category when it does not apply (off budget, split, transfer) or was
 * already filled in (a payee's usual category or a rule), the account when it was picked or came from
 * the account being viewed. Null when the walk has ended.
 */
internal fun resolveAddStep(
    step: AddStep?,
    categoryApplies: Boolean,
    categoryFilled: Boolean,
    accountDecided: Boolean,
): AddStep? = when (step) {
    AddStep.Category ->
        if (!categoryApplies || categoryFilled) resolveAddStep(AddStep.Account, categoryApplies, categoryFilled, accountDecided)
        else AddStep.Category
    AddStep.Account -> if (accountDecided) null else AddStep.Account
    else -> step
}

internal const val TRANSFER_PAYEE_PREFIX = "Transfer: "

/** Whether the locale writes the day before the month in a short date (04/05/2026 is 4 May). */
internal fun localeIsDayFirst(locale: java.util.Locale): Boolean? {
    val pattern = java.time.format.DateTimeFormatterBuilder.getLocalizedDateTimePattern(
        java.time.format.FormatStyle.SHORT, null, java.time.chrono.IsoChronology.INSTANCE, locale,
    )
    val day = pattern.indexOf('d')
    val month = pattern.indexOf('M')
    return if (day < 0 || month < 0) null else day < month
}

/**
 * Whether the transaction is incoming after the keypad produced [signedCents]: a negative result is the
 * opposite of [keypadIncoming], the type the keypad works in (the form's type when it opened, flipped by
 * ±), so the amount and the expense or income chip never disagree.
 */
internal fun incomingAfterEntry(keypadIncoming: Boolean, signedCents: Long): Boolean =
    if (signedCents < 0) !keypadIncoming else keypadIncoming

/** A new transfer's starting values: [transferAccount] receives [amountCents]; the sender is picked in the form. */
data class TransactionPrefill(val transferAccount: String, val amountCents: Long)

/** The prefill for paying a statement's [remainingDueCents], or null when nothing is owed. */
fun payStatementPrefill(cardAccountLabel: String, remainingDueCents: Long): TransactionPrefill? =
    remainingDueCents.takeIf { it > 0 }?.let { TransactionPrefill(cardAccountLabel, it) }

/** The other account when [payee] is a `Transfer: <account>` picker entry, else null. */
internal fun transferTargetOf(payee: String): String? = payee
    .takeIf { it.startsWith(TRANSFER_PAYEE_PREFIX) }
    ?.removePrefix(TRANSFER_PAYEE_PREFIX)
    ?.takeIf(String::isNotBlank)

/** A split line's payee choices: transfer split lines are offered, excluding the current account. */
internal fun splitLinePayeeOptions(payeeOptions: List<String>, currentAccount: String? = null): List<String> =
    if (currentAccount != null) payeeOptions.filterNot { it == TRANSFER_PAYEE_PREFIX + currentAccount }
    else payeeOptions

internal data class TransactionFormStart(val payee: String, val incoming: Boolean)

/**
 * Opening state of the single-page form. A transfer is shown from its own leg: the payee is the
 * other account and money arriving in this account is `incoming`, like Actual's mobile editor.
 */
internal fun transactionFormStart(
    editing: Transaction?,
    defaultType: Type,
    prefill: TransactionPrefill? = null,
): TransactionFormStart = when {
    editing == null && prefill != null -> TransactionFormStart(payee = TRANSFER_PAYEE_PREFIX + prefill.transferAccount, incoming = false)
    editing == null -> TransactionFormStart(payee = "", incoming = defaultType == Type.INCOME)
    editing.type == Type.TRANSFER && editing.transferAccount != null -> TransactionFormStart(
        payee = TRANSFER_PAYEE_PREFIX + editing.transferAccount,
        incoming = editing.amountCents >= 0,
    )
    else -> TransactionFormStart(payee = editing.payee, incoming = editing.type == Type.INCOME)
}

/**
 * The form as the save model. A `Transfer:` payee makes a transfer whose `account` is the sending
 * side: this account for money going out, the payee account for money coming in.
 */
internal fun transactionFromForm(
    id: String,
    date: String,
    payee: String,
    category: String,
    account: String,
    incoming: Boolean,
    amountCents: Long,
    cleared: Boolean,
    notes: String,
    splits: List<SplitLine>,
    rulesApplied: Boolean,
    categoryIsExplicit: Boolean,
): Transaction {
    val target = transferTargetOf(payee)
    val signed = if (incoming && target == null) amountCents else -amountCents
    return Transaction(
        id = id,
        date = date,
        payee = if (target != null) "" else payee,
        category = category,
        account = if (target != null && incoming) target else account,
        amount = (signed / 100L).coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt(),
        cleared = cleared,
        amountCents = signed,
        type = when {
            target != null -> Type.TRANSFER
            incoming -> Type.INCOME
            else -> Type.EXPENSE
        },
        transferAccount = target?.let { if (incoming) account else it },
        notes = notes,
        splits = if (target != null) emptyList() else splits,
        rulesApplied = rulesApplied,
        categoryIsExplicit = categoryIsExplicit,
    )
}

private enum class AmountKind { Expense, Income, Transfer }

/** Centered amount with its sign, direction (for transfers) and a switch for the sign. */
@Composable
private fun AmountHero(
    amountText: String,
    currencySymbol: String,
    kind: AmountKind,
    isZero: Boolean,
    direction: String?,
    editing: Boolean,
    cursorAlpha: Float,
    toggleLabel: String,
    hint: String?,
    onAmountClick: () -> Unit,
    onToggleSign: () -> Unit,
) {
    val kindColor = when (kind) {
        AmountKind.Expense -> MaterialTheme.colorScheme.error
        AmountKind.Income -> MaterialTheme.colorScheme.success
        AmountKind.Transfer -> MaterialTheme.colorScheme.onSurface
    }
    val caption = when (kind) {
        AmountKind.Expense -> stringResource(R.string.transaction_type_expense)
        AmountKind.Income -> stringResource(R.string.transaction_type_income)
        AmountKind.Transfer -> stringResource(R.string.transaction_type_transfer)
    }
    val sign = when (kind) {
        AmountKind.Expense -> "−"
        AmountKind.Income -> "+"
        AmountKind.Transfer -> ""
    }
    val shown = sign + withCurrencySymbol(amountText, currencySymbol)
    ActuaHeroAmount(
        amount = shown,
        caption = caption,
        amountColor = if (isZero) MaterialTheme.colorScheme.onSurfaceVariant else kindColor,
        captionColor = kindColor,
        supportingText = direction,
        contentDescription = stringResource(R.string.transaction_amount_content_description, caption, shown),
        onClickLabel = stringResource(R.string.transaction_edit_amount),
        onClick = onAmountClick,
        amountTrailing = if (editing) {
            {
                Box(
                    Modifier.padding(start = 3.dp).height(36.dp).width(2.dp)
                        .clip(RoundedCornerShape(1.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = cursorAlpha)),
                )
            }
        } else null,
        action = {
            AssistChip(
                onClick = onToggleSign,
                label = { Text(toggleLabel) },
                leadingIcon = {
                    Icon(Icons.Outlined.SwapVert, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize))
                },
            )
        },
        footnote = hint,
    )
}

@Composable
internal fun PickerTextField(
    label: String,
    value: String,
    options: List<String>,
    onValueChange: (String) -> Unit,
    allowCustom: Boolean = false,
    /** Options shown in a "Suggested" group above the alphabetical list while the search is empty. */
    suggested: List<String> = emptyList(),
    /** Headed option groups (e.g. category groups) listed in order instead of A–Z; see [browsePickerGroups]. */
    sections: List<Pair<String, List<String>>> = emptyList(),
    supportingValues: Map<String, String> = emptyMap(),
    iconCategories: PickerChoices = PickerChoices.EMPTY,
    onFindNearby: (suspend () -> NearbyPayeeSearchResult)? = null,
    onSavePayeeLocation: (suspend (String) -> PayeeLocationSaveResult)? = null,
    onForgetPayeeLocation: (suspend (String) -> Boolean)? = null,
    autoOpen: Boolean = false,
    onAutoOpenHandled: () -> Unit = {},
    onPicked: () -> Unit = {},
    /** Shows the field as an icon row inside a [ActuaFormCard] instead of an outlined text field. */
    rowIcon: ImageVector? = null,
    /** Row text when it differs from [value], e.g. the account name for a `Transfer:` payee. */
    rowValue: String? = null,
    rowCaption: String? = null,
    placeholder: String = "",
    /** Offers a separate picker action that passes an empty value to [onValueChange]. */
    clearOptionLabel: String? = null,
    pickerEmojis: Map<String, String> = emptyMap(),
) {
    var showPicker by remember { mutableStateOf(false) }
    val locationStrings = payeeLocationStrings()
    LaunchedEffect(autoOpen) {
        if (autoOpen) {
            showPicker = true
            onAutoOpenHandled()
        }
    }
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var knownNearbyPayees by remember { mutableStateOf<Set<String>?>(null) }
    var locationActionLoading by remember { mutableStateOf(false) }
    var locationActionMessage by remember { mutableStateOf<String?>(null) }
    var pendingPermissionAction by remember { mutableStateOf<PayeeLocationInlineAction?>(null) }
    var showPermissionExplanation by remember { mutableStateOf(false) }
    val inlineAction = payeeLocationInlineAction(
        payee = value,
        ordinaryPayees = options.filterNot { it.startsWith("Transfer: ") }.toSet(),
        knownNearbyPayees = knownNearbyPayees,
        canFindNearby = onFindNearby != null,
        canSaveLocation = onSavePayeeLocation != null,
    )
    val runLocationAction: (PayeeLocationInlineAction) -> Unit = { action ->
        coroutineScope.launch {
            locationActionLoading = true
            locationActionMessage = null
            when (action) {
                PayeeLocationInlineAction.Nearby -> {
                    val result = suspendRunCatching { onFindNearby?.invoke() }.getOrNull()
                    if (result == null) {
                        locationActionMessage = locationStrings.nearbyFailed
                    } else {
                        knownNearbyPayees = result.options.mapTo(mutableSetOf()) { it.payee }
                        val closest = result.options.firstOrNull()
                        if (closest != null) {
                            onValueChange(closest.payee)
                            locationActionMessage = locationStrings.selectedPayeeFormat
                                .format(closest.payee, closest.distance)
                        } else {
                            locationActionMessage = result.message ?: locationStrings.noneWithinRange
                        }
                    }
                }
                PayeeLocationInlineAction.SaveLocation -> {
                    val result = suspendRunCatching { onSavePayeeLocation?.invoke(value) }.getOrNull()
                    if (result == null) {
                        locationActionMessage = locationStrings.saveFailed
                    } else {
                        locationActionMessage = result.message
                        if (result.nowNearby) {
                            knownNearbyPayees = knownNearbyPayees.orEmpty() + value
                        }
                    }
                }
            }
            locationActionLoading = false
        }
    }
    val legacyLocationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val action = pendingPermissionAction
        pendingPermissionAction = null
        if (grants.values.any { it } || ForegroundLocationPermission.isGranted(context)) {
            action?.let(runLocationAction)
        } else {
            locationActionMessage = locationStrings.permissionNotGrantedChoose
        }
    }
    val locationButton: (@Composable () -> Unit)? = inlineAction?.let { action ->
        {
            TextButton(
                onClick = {
                    if (ForegroundLocationPermission.canSkipExplicitPrompt(context)) {
                        runLocationAction(action)
                    } else {
                        pendingPermissionAction = action
                        showPermissionExplanation = true
                    }
                },
                enabled = !locationActionLoading,
            ) {
                if (locationActionLoading) {
                    CircularProgressIndicator(modifier = Modifier.height(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Outlined.LocationOn, contentDescription = null)
                    Text(
                        if (action == PayeeLocationInlineAction.Nearby) stringResource(R.string.location_nearby)
                        else stringResource(R.string.location_save),
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }
        }
    }
    if (rowIcon != null) {
        val shown = rowValue ?: value
        ActuaFormRow(
            icon = rowIcon,
            label = label,
            value = shown.ifEmpty { placeholder },
            valueIsPlaceholder = shown.isEmpty(),
            caption = locationActionMessage ?: rowCaption,
            supportingValue = supportingValues[value],
            leadingEmoji = pickerEmojis[value],
            trailing = locationButton,
            onClick = { showPicker = true },
        )
    } else Box(Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            label = { Text(label) },
            singleLine = true,
            readOnly = true,
            trailingIcon = locationButton,
            supportingText = locationActionMessage?.let { message -> { Text(message) } },
            modifier = Modifier.fillMaxWidth(),
        )
        Box(
            Modifier.matchParentSize()
                .padding(end = if (inlineAction == null) 0.dp else 126.dp)
                .clickable { showPicker = true },
        )
    }
    if (showPicker) SearchableTransactionPicker(
        title = label.removeSuffix(" (optional)"),
        selected = value,
        options = options,
        clearOptionLabel = clearOptionLabel,
        pickerEmojis = pickerEmojis,
        allowCustom = allowCustom,
        suggested = suggested,
        sections = sections,
        supportingValues = supportingValues,
        iconCategories = iconCategories,
        onFindNearby = onFindNearby,
        onForgetPayeeLocation = onForgetPayeeLocation,
        onNearbyResult = { result ->
            knownNearbyPayees = result.options.mapTo(mutableSetOf()) { it.payee }
        },
        onDismiss = { showPicker = false },
        onSelect = {
            onValueChange(it)
            showPicker = false
            onPicked()
        },
    )
    if (showPermissionExplanation) {
        PayeeLocationPermissionDialog(
            explanation = stringResource(R.string.location_explanation_save),
            onDismiss = {
                showPermissionExplanation = false
                pendingPermissionAction = null
            },
            onLegacyContinue = {
                showPermissionExplanation = false
                legacyLocationPermissionLauncher.launch(ForegroundLocationPermission.legacyPermissions)
            },
            onSessionResult = { granted ->
                val action = pendingPermissionAction
                showPermissionExplanation = false
                pendingPermissionAction = null
                if (granted && action == inlineAction) {
                    action?.let(runLocationAction)
                } else if (!granted) {
                    locationActionMessage = locationStrings.permissionNotGrantedChoose
                }
            },
        )
    }
}

@Composable
private fun SearchableTransactionPicker(
    title: String,
    selected: String,
    options: List<String>,
    clearOptionLabel: String?,
    pickerEmojis: Map<String, String>,
    allowCustom: Boolean,
    suggested: List<String>,
    sections: List<Pair<String, List<String>>>,
    supportingValues: Map<String, String>,
    iconCategories: PickerChoices,
    onFindNearby: (suspend () -> NearbyPayeeSearchResult)?,
    onForgetPayeeLocation: (suspend (String) -> Boolean)?,
    onNearbyResult: (NearbyPayeeSearchResult) -> Unit,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var nearbyLoading by remember { mutableStateOf(false) }
    var nearbyOptions by remember { mutableStateOf(emptyList<NearbyPayeeOption>()) }
    var nearbyMessage by remember { mutableStateOf<String?>(null) }
    var showPermissionExplanation by remember { mutableStateOf(false) }
    var forgettingLocationId by remember { mutableStateOf<String?>(null) }
    val locationStrings = payeeLocationStrings()
    val loadNearby = {
        if (!nearbyLoading) onFindNearby?.let { findNearby ->
            coroutineScope.launch {
                nearbyLoading = true
                nearbyMessage = null
                val result = suspendRunCatching { findNearby() }.getOrElse {
                    NearbyPayeeSearchResult(
                        message = locationStrings.findFailed,
                    )
                }
                nearbyOptions = result.options
                nearbyMessage = result.message
                onNearbyResult(result)
                nearbyLoading = false
            }
        }
        Unit
    }
    val legacyLocationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        if (grants.values.any { it } || ForegroundLocationPermission.isGranted(context)) {
            loadNearby()
        } else {
            nearbyOptions = emptyList()
            nearbyMessage = locationStrings.permissionNotGrantedSearch
        }
    }
    LaunchedEffect(Unit) {
        if (onFindNearby != null && ForegroundLocationPermission.isGranted(context)) {
            loadNearby()
        }
    }
    val uniqueOptions = remember(options) { options.distinct() }
    val searchResults = remember(query, uniqueOptions) { filterPickerOptions(uniqueOptions, query) }
    // Only `grouped` (query.isBlank()) or `transferOptions` (also query.isBlank()) are ever
    // shown at once, but both were being sorted/grouped on every keystroke regardless of which
    // (if either) is actually visible; remember them keyed on the option list instead.
    val transferOptions = remember(uniqueOptions) {
        alphabetizePickerOptions(uniqueOptions.filter { it.startsWith("Transfer: ") })
    }
    val suggestedOptions = remember(uniqueOptions, suggested) { suggestedPickerOptions(uniqueOptions, suggested) }
    val grouped = remember(uniqueOptions, suggestedOptions, sections) {
        browsePickerGroups(
            uniqueOptions.filterNot { it.startsWith("Transfer: ") || it in suggestedOptions },
            sections,
        )
    }
    val categoryEmojis = LocalCategoryEmojis.current
    val optionEmojis = remember(categoryEmojis, iconCategories, pickerEmojis) {
        if (categoryEmojis.isEmpty() || iconCategories.choices.isEmpty()) pickerEmojis else iconCategories.choices.mapNotNull {
            categoryEmojis[it.id]?.let { emoji -> it.label to emoji }
        }.toMap()
    }
    val reserveIconSlot = remember(iconCategories, optionEmojis, query, uniqueOptions, searchResults) {
        iconCategories.choices.isNotEmpty() && reservesCategoryIconSlot(optionEmojis, (if (query.isBlank()) uniqueOptions else searchResults).asSequence())
    }
    val clearOption = clearOptionLabel?.takeIf { it.contains(query.trim(), ignoreCase = true) }
    val addValueFormat = stringResource(R.string.picker_add_value)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().imePadding()) {
                ActuaScreenHeader(title = title, onBack = onDismiss)
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = {
                        Text(
                            if (allowCustom) stringResource(R.string.picker_find_or_add, title.lowercase())
                            else stringResource(R.string.picker_search, title.lowercase()),
                        )
                    },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.sm)
                        .focusRequester(focusRequester),
                )
                LaunchedEffect(Unit) {
                    focusRequester.requestFocus()
                    keyboard?.show()
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = Spacing.screenHorizontal, end = Spacing.screenHorizontal, top = Spacing.sm, bottom = Spacing.xxl,
                    ),
                ) {
                    if (selected.isNotBlank() && query.isBlank() && selected in uniqueOptions) {
                        item { ActuaGroupLabel(stringResource(R.string.picker_selected)) }
                        item {
                            PickerGroup(
                                listOf(selected), selected, supportingValues = supportingValues,
                                optionEmojis = optionEmojis, reserveIconSlot = reserveIconSlot,
                                onSelect = onSelect,
                            )
                        }
                    }
                    if (clearOption != null) {
                        item {
                            PickerGroup(
                                options = listOf(clearOption),
                                selected = "",
                                onSelect = { onSelect("") },
                            )
                        }
                    }
                    if (query.isBlank() && onFindNearby != null) {
                        item { ActuaGroupLabel(stringResource(R.string.picker_nearby)) }
                        item {
                            FilledTonalButton(
                                onClick = {
                                    keyboard?.hide()
                                    if (ForegroundLocationPermission.canSkipExplicitPrompt(context)) {
                                        loadNearby()
                                    } else {
                                        showPermissionExplanation = true
                                    }
                                },
                                enabled = !nearbyLoading,
                                modifier = Modifier.fillMaxWidth().height(52.dp),
                                shape = MaterialTheme.shapes.large,
                            ) {
                                if (nearbyLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.height(22.dp),
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Icon(Icons.Outlined.LocationOn, contentDescription = null)
                                    Text(
                                        if (nearbyOptions.isEmpty()) stringResource(R.string.location_find_payees)
                                        else stringResource(R.string.location_refresh_payees),
                                        modifier = Modifier.padding(start = 8.dp),
                                    )
                                }
                            }
                        }
                        if (nearbyOptions.isNotEmpty()) {
                            item {
                                NearbyPickerGroup(
                                    options = nearbyOptions,
                                    selected = selected,
                                    forgettingLocationId = forgettingLocationId,
                                    onSelect = { onSelect(it.payee) },
                                    onForget = onForgetPayeeLocation?.let { forgetLocation ->
                                        { option ->
                                            coroutineScope.launch {
                                                forgettingLocationId = option.locationId
                                                val deleted = suspendRunCatching {
                                                    forgetLocation(option.locationId)
                                                }.getOrDefault(false)
                                                if (deleted) {
                                                    nearbyOptions = nearbyOptions.filterNot {
                                                        it.locationId == option.locationId
                                                    }
                                                    nearbyMessage = locationStrings.forgottenFormat.format(option.payee)
                                                    onNearbyResult(NearbyPayeeSearchResult(nearbyOptions, nearbyMessage))
                                                } else {
                                                    nearbyMessage = locationStrings.forgetFailed
                                                }
                                                forgettingLocationId = null
                                            }
                                        }
                                    },
                                )
                            }
                        }
                        nearbyMessage?.let { message ->
                            item {
                                Text(
                                    message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp),
                                )
                            }
                        }
                    }
                    if (query.isBlank() && suggestedOptions.isNotEmpty()) {
                        item(key = "heading-suggested") { ActuaGroupLabel(stringResource(R.string.picker_suggested)) }
                        item(key = "group-suggested") {
                            PickerGroup(
                                suggestedOptions, selected, supportingValues = supportingValues,
                                onSelect = onSelect,
                            )
                        }
                    }
                    if (query.isNotBlank() && searchResults.isNotEmpty()) {
                        item { ActuaGroupLabel(stringResource(R.string.picker_search_results)) }
                        item {
                            PickerGroup(
                                options = searchResults,
                                selected = selected,
                                optionEmojis = optionEmojis, reserveIconSlot = reserveIconSlot,
                                displayText = { it.removePrefix("Transfer: ") },
                                supportingValues = supportingValues,
                                onSelect = onSelect,
                            )
                        }
                    }
                    if (query.isBlank() && transferOptions.isNotEmpty()) {
                        item { ActuaGroupLabel(stringResource(R.string.picker_payments_transfers)) }
                        item {
                            PickerGroup(
                                options = transferOptions,
                                selected = selected,
                                optionEmojis = optionEmojis, reserveIconSlot = reserveIconSlot,
                                displayText = { it.removePrefix("Transfer: ") },
                                supportingValues = supportingValues,
                                onSelect = onSelect,
                            )
                        }
                    }
                    if (allowCustom && query.isNotBlank() && uniqueOptions.none {
                            it.equals(query.trim(), ignoreCase = true)
                        }
                    ) {
                        item { ActuaGroupLabel(stringResource(R.string.picker_new, title.lowercase())) }
                        item {
                            PickerGroup(
                                options = listOf(query.trim()),
                                selected = "",
                                displayText = { addValueFormat.format(it) },
                                onSelect = onSelect,
                            )
                        }
                    }
                    if (query.isBlank()) {
                        // Indexed keys: category group names can repeat or match another heading.
                        grouped.forEachIndexed { index, (heading, entries) ->
                            item(key = "browse-heading-$index") { ActuaGroupLabel(heading) }
                            item(key = "browse-group-$index") {
                                PickerGroup(
                                    entries, selected, supportingValues = supportingValues,
                                    optionEmojis = optionEmojis, reserveIconSlot = reserveIconSlot,
                                    onSelect = onSelect,
                                )
                            }
                        }
                    }
                    if (query.isNotBlank() && searchResults.isEmpty() && !allowCustom && clearOption == null) {
                        item {
                            Text(
                                stringResource(R.string.picker_no_matches),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 24.dp),
                            )
                        }
                    }
                }
            }
        }
    }
    if (showPermissionExplanation) {
        PayeeLocationPermissionDialog(
            explanation = stringResource(R.string.location_explanation_find),
            onDismiss = { showPermissionExplanation = false },
            onLegacyContinue = {
                showPermissionExplanation = false
                legacyLocationPermissionLauncher.launch(ForegroundLocationPermission.legacyPermissions)
            },
            onSessionResult = { granted ->
                showPermissionExplanation = false
                if (granted) {
                    loadNearby()
                } else {
                    nearbyOptions = emptyList()
                    nearbyMessage = locationStrings.permissionNotGrantedSearch
                }
            },
        )
    }
}

@Composable
private fun PayeeLocationPermissionDialog(
    explanation: String,
    onDismiss: () -> Unit,
    onLegacyContinue: () -> Unit,
    onSessionResult: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    var systemButtonFailed by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.location_use_question)) },
        text = { Text(explanation) },
        confirmButton = {
            if (ForegroundLocationPermission.usesSessionButton) {
                // If the secure control fails, do not replace it with a broad permission prompt.
                if (!systemButtonFailed) {
                    LocationButton(
                        modifier = Modifier.width(192.dp).height(56.dp),
                        textType = LocationButtonTextType.UsePreciseLocation,
                        onRequestPermissions = { systemButtonFailed = true },
                        onError = { systemButtonFailed = true },
                        onPermissionResult = { granted ->
                            onSessionResult(
                                ForegroundLocationPermission.confirmSessionGrant(context, granted),
                            )
                        },
                    )
                } else {
                    TextButton(onClick = { onSessionResult(false) }) {
                        Text(stringResource(R.string.action_not_now))
                    }
                }
            } else {
                TextButton(onClick = onLegacyContinue) { Text(stringResource(R.string.action_continue)) }
            }
        },
        dismissButton = if (systemButtonFailed) null else {
            { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_not_now)) } }
        },
    )
}

data class NearbyPayeeSearchResult(
    val options: List<NearbyPayeeOption> = emptyList(),
    val message: String? = null,
)

data class NearbyPayeeOption(
    val payee: String,
    val distance: String,
    val locationId: String,
)

data class PayeeLocationSaveResult(
    val nowNearby: Boolean,
    val message: String,
)

/**
 * Location-action texts resolved once at composition so the non-composable coroutine callbacks in
 * [PickerTextField] and [SearchableTransactionPicker] stay configuration-aware — the same shape
 * as `TransactionEditorStrings` in AppNavigation.
 */
private data class PayeeLocationStrings(
    val nearbyFailed: String,
    val selectedPayeeFormat: String,
    val noneWithinRange: String,
    val saveFailed: String,
    val permissionNotGrantedChoose: String,
    val findFailed: String,
    val permissionNotGrantedSearch: String,
    val forgottenFormat: String,
    val forgetFailed: String,
)

@Composable
private fun payeeLocationStrings(): PayeeLocationStrings = PayeeLocationStrings(
    nearbyFailed = stringResource(R.string.location_nearby_failed),
    selectedPayeeFormat = stringResource(R.string.location_selected_payee),
    noneWithinRange = stringResource(R.string.location_none_within_range),
    saveFailed = stringResource(R.string.location_save_failed),
    permissionNotGrantedChoose = stringResource(R.string.location_permission_not_granted_choose),
    findFailed = stringResource(R.string.location_find_failed),
    permissionNotGrantedSearch = stringResource(R.string.location_permission_not_granted_search),
    forgottenFormat = stringResource(R.string.location_forgotten),
    forgetFailed = stringResource(R.string.location_forget_failed),
)

internal enum class PayeeLocationInlineAction { Nearby, SaveLocation }

internal fun payeeLocationInlineAction(
    payee: String,
    ordinaryPayees: Set<String>,
    knownNearbyPayees: Set<String>?,
    canFindNearby: Boolean,
    canSaveLocation: Boolean,
): PayeeLocationInlineAction? = when {
    payee.isBlank() && canFindNearby -> PayeeLocationInlineAction.Nearby
    payee in ordinaryPayees && canSaveLocation && knownNearbyPayees?.contains(payee) != true ->
        PayeeLocationInlineAction.SaveLocation
    else -> null
}

internal data class AmountFieldPresentation(
    val value: String,
    val placeholder: String,
    val showEmptyCaret: Boolean,
)

internal fun amountFieldPresentation(
    currencySymbol: String,
    input: String,
    active: Boolean,
    cursor: String,
    amountPlaceholder: String,
): AmountFieldPresentation = if (input.isEmpty()) {
    AmountFieldPresentation(
        value = "",
        placeholder = if (active) "" else amountPlaceholder,
        showEmptyCaret = active,
    )
} else {
    AmountFieldPresentation(
        value = withCurrencySymbol(input + if (active) cursor else "", currencySymbol),
        placeholder = amountPlaceholder,
        showEmptyCaret = false,
    )
}

/** Suggestions in their given order, limited to offered non-transfer options (upstream excludes them from the main list). */
internal fun suggestedPickerOptions(options: List<String>, suggested: List<String>): List<String> {
    val offered = options.toSet()
    return suggested.distinct().filter { it in offered && !it.startsWith(TRANSFER_PAYEE_PREFIX) }
}

internal fun filterPickerOptions(options: List<String>, query: String): List<String> {
    val term = query.trim()
    if (term.isEmpty()) return alphabetizePickerOptions(options)
    return alphabetizePickerOptions(
        options.filter { it.removePrefix("Transfer: ").contains(term, ignoreCase = true) },
    )
}

/**
 * The list shown while the search is empty: [options] under the [sections] headings in their
 * given order, as Actual lists categories by group, then any option no section holds in A–Z
 * letter buckets. Without sections every option is in a letter bucket, `#` for non-letters.
 */
internal fun browsePickerGroups(
    options: List<String>,
    sections: List<Pair<String, List<String>>>,
): List<Pair<String, List<String>>> {
    val offered = options.toSet()
    val headed = sections.mapNotNull { (heading, entries) ->
        entries.filter { it in offered }.takeIf { it.isNotEmpty() }?.let { heading to it }
    }
    val placed = headed.flatMapTo(mutableSetOf()) { it.second }
    val lettered = options.filterNot { it in placed }
        .sortedWith(String.CASE_INSENSITIVE_ORDER)
        .groupBy { it.firstOrNull()?.uppercaseChar()?.takeIf(Char::isLetterOrDigit)?.toString() ?: "#" }
        .toList()
    return headed + lettered
}

internal fun alphabetizePickerOptions(options: List<String>): List<String> = options.distinct()
    .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.removePrefix("Transfer: ") })

@Composable
private fun PickerGroup(
    options: List<String>,
    selected: String,
    displayText: (String) -> String = { it },
    supportingValues: Map<String, String> = emptyMap(),
    optionEmojis: Map<String, String> = emptyMap(),
    reserveIconSlot: Boolean = false,
    onSelect: (String) -> Unit,
) {
    ActuaFormCard {
        options.forEachIndexed { index, option ->
            PickerRow(
                text = displayText(option),
                emoji = optionEmojis[option],
                reserveIconSlot = reserveIconSlot,
                supportingText = supportingValues[option],
                selected = option == selected,
            ) { onSelect(option) }
            if (index < options.lastIndex) ActuaCardDivider(inset = 52.dp)
        }
    }
}

@Composable
private fun NearbyPickerGroup(
    options: List<NearbyPayeeOption>,
    selected: String,
    forgettingLocationId: String?,
    onSelect: (NearbyPayeeOption) -> Unit,
    onForget: ((NearbyPayeeOption) -> Unit)?,
) {
    ActuaFormCard(modifier = Modifier.padding(top = 8.dp)) {
        options.forEachIndexed { index, option ->
            Row(
                modifier = Modifier.fillMaxWidth().clickable { onSelect(option) }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = option.payee == selected, onClick = { onSelect(option) })
                Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                    Text(option.payee, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                    Text(
                        option.distance,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                onForget?.let {
                    TextButton(
                        onClick = { it(option) },
                        enabled = forgettingLocationId == null,
                    ) {
                        if (forgettingLocationId == option.locationId) {
                            CircularProgressIndicator(modifier = Modifier.height(18.dp), strokeWidth = 2.dp)
                        } else {
                            Text(stringResource(R.string.action_forget), color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
            if (index < options.lastIndex) ActuaCardDivider(inset = 52.dp)
        }
    }
}

@Composable
private fun PickerRow(
    text: String,
    supportingText: String? = null,
    selected: Boolean,
    emoji: String? = null,
    reserveIconSlot: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        CategoryIconLabel(
            text,
            emoji = emoji,
            reserveSlot = reserveIconSlot || emoji != null,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
        )
        supportingText?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                textAlign = TextAlign.End,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }
    }
}

/** What the editor needs to offer "Make one-time schedule": [problem] is null when it applies. */
data class OneTimeScheduleInfo(
    val problem: com.azimulkabir.actua.data.schedules.OneTimeScheduleProblem?,
    val window: com.azimulkabir.actua.data.schedules.OneTimeScheduleWindow?,
)

/** One of the two half-width Divide buttons under a split's lines, styled like Add another split (#1376). */
@Composable
private fun SplitDivideButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    androidx.compose.material3.FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(com.azimulkabir.actua.ui.theme.Sizes.secondaryButtonHeight),
        shape = MaterialTheme.shapes.large,
        contentPadding = PaddingValues(horizontal = Spacing.md),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(
            text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = Spacing.sm),
        )
    }
}

/** The heading over a split's lines: its title with the split icon, and a pill to undo the split. */
@Composable
private fun SplitHeader(title: String, onRemove: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(top = Spacing.md, start = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(shape = CircleShape, color = colors.primaryContainer, modifier = Modifier.size(32.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.AutoMirrored.Outlined.CallSplit,
                    contentDescription = null,
                    tint = colors.onPrimaryContainer,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = Spacing.sm),
        )
        androidx.compose.material3.OutlinedButton(
            onClick = onRemove,
            modifier = Modifier.height(36.dp).testTag("removeSplit"),
            shape = CircleShape,
            contentPadding = PaddingValues(horizontal = Spacing.md),
            border = androidx.compose.foundation.BorderStroke(1.dp, colors.error.copy(alpha = 0.5f)),
            colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = colors.error),
        ) {
            Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(
                stringResource(R.string.transaction_remove_split),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(start = Spacing.xs),
            )
        }
    }
}
