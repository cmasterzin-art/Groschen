package com.azimulkabir.actua.ui.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.ai.TransactionFilterSearch
import com.azimulkabir.actua.data.receipts.ReceiptAiConfig
import com.azimulkabir.actua.data.receipts.ReceiptAiProvider
import com.azimulkabir.actua.data.security.CredentialStore
import com.azimulkabir.actua.data.transactions.TransactionAmountFilter
import com.azimulkabir.actua.data.transactions.TransactionDateRange
import com.azimulkabir.actua.model.PickerChoice
import com.azimulkabir.actua.model.PickerChoices
import com.azimulkabir.actua.model.TransactionStatusFilter
import com.azimulkabir.actua.ui.components.KeyboardSafeDialogProperties
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.components.keyboardSafeDialog
import com.azimulkabir.actua.ui.settings.rememberLocalNetworkGate
import com.azimulkabir.actua.ui.theme.Spacing
import com.azimulkabir.actua.util.suspendRunCatching
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The reviewed conditions of a natural-language request. Anything the user cleared is left at its "no filter" value. */
internal data class NaturalLanguageFilter(
    val search: String = "",
    val status: TransactionStatusFilter = TransactionStatusFilter.ALL,
    val dateRange: TransactionDateRange = TransactionDateRange(),
    val amount: TransactionAmountFilter = TransactionAmountFilter(),
    val categoryId: String? = null,
    val accountId: String? = null,
)

/**
 * Asks the configured AI provider to turn a typed request into Transactions filter conditions. Each request starts
 * from the Send button after the data to be sent is shown, and the result is only a proposal: the user can clear
 * conditions and pick unresolved categories or accounts before [onApply]. A failed request keeps the typed text.
 */
@Composable
internal fun NaturalLanguageFilterDialog(
    categories: PickerChoices,
    accounts: PickerChoices,
    today: LocalDate = LocalDate.now(),
    hideDecimalPlaces: Boolean = false,
    interpret: (suspend (ReceiptAiConfig, TransactionFilterSearch.Request) -> TransactionFilterSearch.Draft?)? = null,
    onApply: (NaturalLanguageFilter) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val credentials = remember(context) { CredentialStore(context) }
    val localNetwork = rememberLocalNetworkGate()
    val scope = rememberCoroutineScope()
    var config by remember { mutableStateOf<ReceiptAiConfig?>(null) }
    var loading by remember { mutableStateOf(true) }
    var text by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Int?>(null) }
    var draft by remember { mutableStateOf<TransactionFilterSearch.Draft?>(null) }
    var keep by remember { mutableStateOf(emptySet<Condition>()) }
    var pickedCategory by remember { mutableStateOf<String?>(null) }
    var pickedAccount by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        config = withContext(Dispatchers.IO) {
            if (credentials.receiptAiEnabled) credentials.receiptAiConfig() else null
        }
        loading = false
    }
    val provider = config
    val endpoint = remember(provider) { provider?.let { runCatching { it.endpoint() }.getOrNull() } }
    val offeredCategories = remember(categories) { categories.choices.filter { it.offered } }
    val offeredAccounts = remember(accounts) { accounts.choices.filter { it.offered } }
    val proposal = draft
    val run: suspend (ReceiptAiConfig, TransactionFilterSearch.Request) -> TransactionFilterSearch.Draft? =
        interpret ?: { c, r -> TransactionFilterSearch.interpret(c, r) }

    fun resolved(match: TransactionFilterSearch.NameMatch?, picked: String?) = picked ?: match?.resolvedId
    val categoryId = proposal?.category?.let { resolved(it, pickedCategory) }
    val accountId = proposal?.account?.let { resolved(it, pickedAccount) }
    val canApply = proposal != null && keep.isNotEmpty() &&
        (Condition.CATEGORY !in keep || categoryId != null) && (Condition.ACCOUNT !in keep || accountId != null)

    AlertDialog(
        modifier = Modifier.keyboardSafeDialog(),
        properties = KeyboardSafeDialogProperties,
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(stringResource(R.string.filter_ai_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                if (proposal == null) {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it.take(TransactionFilterSearch.MAX_REQUEST_LENGTH) },
                        enabled = !busy,
                        label = { Text(stringResource(R.string.filter_ai_hint)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    when {
                        endpoint != null -> {
                            val disclosure = if (offeredAccounts.isEmpty()) R.string.filter_ai_disclosure_no_accounts else R.string.filter_ai_disclosure
                            Text(stringResource(disclosure, endpoint.toString(), today.toString()))
                            NameList(stringResource(R.string.filter_ai_categories), offeredCategories.map { it.name }.distinct())
                            NameList(stringResource(R.string.filter_ai_accounts), offeredAccounts.map { it.name }.distinct())
                        }
                        !loading -> Text(stringResource(R.string.transaction_ai_draft_config_unavailable))
                    }
                } else if (proposal.isEmpty) {
                    Text(stringResource(R.string.filter_ai_empty))
                } else {
                    Text(stringResource(R.string.filter_ai_review))
                    ConditionRow(Condition.TEXT, proposal.search != null, keep, { keep = it }) {
                        Text(stringResource(R.string.filter_ai_text, proposal.search.orEmpty()))
                    }
                    ConditionRow(Condition.STATUS, proposal.status != null, keep, { keep = it }) {
                        Text(stringResource(R.string.filter_ai_status, proposal.status?.let { statusLabel(it) }.orEmpty()))
                    }
                    ConditionRow(Condition.DATES, proposal.dateRange.isActive, keep, { keep = it }) {
                        Text(stringResource(R.string.filter_ai_dates, dateRangeLabel(proposal.dateRange).orEmpty()))
                    }
                    ConditionRow(Condition.AMOUNT, proposal.amount.isActive, keep, { keep = it }) {
                        val min = proposal.amount.minCents?.let { formatMoneyCents(it, hideDecimalPlaces) }
                        val max = proposal.amount.maxCents?.let { formatMoneyCents(it, hideDecimalPlaces) }
                        Text(when {
                            min != null && max != null -> stringResource(R.string.filter_ai_amount_between, min, max)
                            min != null -> stringResource(R.string.filter_ai_amount_min, min)
                            else -> stringResource(R.string.filter_ai_amount_max, max.orEmpty())
                        })
                    }
                    ConditionRow(Condition.CATEGORY, proposal.category != null, keep, { keep = it }) {
                        proposal.category?.let { match ->
                            MatchPicker(R.string.filter_ai_category, match, offeredCategories, categoryId, pickedCategory) { pickedCategory = it }
                        }
                    }
                    ConditionRow(Condition.ACCOUNT, proposal.account != null, keep, { keep = it }) {
                        proposal.account?.let { match ->
                            MatchPicker(R.string.filter_ai_account, match, offeredAccounts, accountId, pickedAccount) { pickedAccount = it }
                        }
                    }
                }
                val status = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                if (busy) Text(stringResource(R.string.filter_ai_waiting), modifier = status)
                error?.let { Text(stringResource(it), modifier = status, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            if (proposal == null) {
                TextButton(enabled = !busy && text.isNotBlank() && provider != null && endpoint != null, onClick = {
                    if (busy || provider == null || endpoint == null) return@TextButton
                    busy = true
                    error = null
                    val request = TransactionFilterSearch.Request(text.trim(), today, offeredCategories, offeredAccounts)
                    fun send() {
                        scope.launch {
                            val result = suspendRunCatching {
                                withContext(Dispatchers.IO) {
                                    val current = credentials.receiptAiConfig()
                                    if (credentials.receiptAiEnabled && current != null &&
                                        current.provider == provider.provider && current.baseUrl == provider.baseUrl &&
                                        current.model == provider.model && current.apiKey == provider.apiKey
                                    ) run(provider, request) else null
                                }
                            }.getOrNull()
                            if (result == null) error = R.string.filter_ai_failure else {
                                draft = result
                                keep = buildSet {
                                    if (result.search != null) add(Condition.TEXT)
                                    if (result.status != null) add(Condition.STATUS)
                                    if (result.dateRange.isActive) add(Condition.DATES)
                                    if (result.amount.isActive) add(Condition.AMOUNT)
                                    if (result.category != null) add(Condition.CATEGORY)
                                    if (result.account != null) add(Condition.ACCOUNT)
                                }
                                pickedCategory = null
                                pickedAccount = null
                            }
                            busy = false
                        }
                    }
                    if (provider.provider == ReceiptAiProvider.CUSTOM) {
                        localNetwork.check(endpoint.toString(), ::send) {
                            busy = false
                            error = R.string.receipt_ai_local_permission
                        }
                    } else send()
                }) { Text(stringResource(R.string.receipt_ai_send)) }
            } else if (!proposal.isEmpty) {
                TextButton(enabled = canApply, onClick = {
                    onApply(NaturalLanguageFilter(
                        search = proposal.search.takeIf { Condition.TEXT in keep }.orEmpty(),
                        status = proposal.status?.takeIf { Condition.STATUS in keep } ?: TransactionStatusFilter.ALL,
                        dateRange = proposal.dateRange.takeIf { Condition.DATES in keep } ?: TransactionDateRange(),
                        amount = proposal.amount.takeIf { Condition.AMOUNT in keep } ?: TransactionAmountFilter(),
                        categoryId = categoryId.takeIf { Condition.CATEGORY in keep },
                        accountId = accountId.takeIf { Condition.ACCOUNT in keep },
                    ))
                }) { Text(stringResource(R.string.filter_ai_apply)) }
            }
        },
        dismissButton = {
            Row {
                if (proposal != null) TextButton(onClick = { draft = null }) { Text(stringResource(R.string.filter_ai_edit)) }
                TextButton(enabled = !busy, onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
            }
        },
    )
}

private enum class Condition { TEXT, STATUS, DATES, AMOUNT, CATEGORY, ACCOUNT }

@Composable
private fun NameList(title: String, names: List<String>) {
    if (names.isEmpty()) return
    Text(title, style = MaterialTheme.typography.titleSmall)
    Text(names.joinToString(", "), style = MaterialTheme.typography.bodySmall, modifier = Modifier.heightIn(max = 120.dp))
}

@Composable
private fun ConditionRow(
    condition: Condition,
    present: Boolean,
    keep: Set<Condition>,
    onKeepChange: (Set<Condition>) -> Unit,
    content: @Composable () -> Unit,
) {
    if (!present) return
    val checked = condition in keep
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
            value = checked, role = Role.Checkbox,
            onValueChange = { onKeepChange(if (it) keep + condition else keep - condition) },
        ),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Column(Modifier.weight(1f)) { content() }
    }
}

/** A resolved name shows as text; an unresolved one offers its closest rows, or every row when none were close. */
@Composable
private fun MatchPicker(
    label: Int,
    match: TransactionFilterSearch.NameMatch,
    all: List<PickerChoice>,
    selectedId: String?,
    picked: String?,
    onPick: (String?) -> Unit,
) {
    val selected = selectedId?.let { id -> all.firstOrNull { it.id == id } }
    if (match.resolvedId != null && picked == null) {
        Text(stringResource(label, selected?.label ?: match.spoken))
        return
    }
    var open by remember { mutableStateOf(false) }
    val options = match.options.ifEmpty { all }
    Text(stringResource(label, selected?.label ?: match.spoken))
    Box {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.padding(top = Spacing.xs)) {
            Text(stringResource(R.string.filter_ai_choose, match.spoken))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { option ->
                DropdownMenuItem(text = { Text(option.label) }, onClick = { onPick(option.id); open = false })
            }
        }
    }
}

@Composable
private fun statusLabel(status: TransactionStatusFilter): String = stringResource(when (status) {
    TransactionStatusFilter.ALL -> R.string.transactions_filter_all
    TransactionStatusFilter.UNCATEGORIZED -> R.string.transactions_filter_uncategorized
    TransactionStatusFilter.UNCLEARED -> R.string.transactions_filter_uncleared
    TransactionStatusFilter.CLEARED -> R.string.transactions_filter_cleared
    TransactionStatusFilter.RECONCILED -> R.string.transactions_filter_reconciled
})
