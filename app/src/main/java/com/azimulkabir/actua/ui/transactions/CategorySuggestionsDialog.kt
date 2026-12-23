package com.azimulkabir.actua.ui.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import com.azimulkabir.actua.data.ActuaRepository
import com.azimulkabir.actua.data.ai.CategorySuggestions
import com.azimulkabir.actua.data.receipts.ReceiptAiConfig
import com.azimulkabir.actua.data.receipts.ReceiptAiProvider
import com.azimulkabir.actua.data.security.CredentialStore
import com.azimulkabir.actua.ui.components.BalanceVisibility
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.components.formatStoredDate
import com.azimulkabir.actua.ui.settings.rememberLocalNetworkGate
import com.azimulkabir.actua.ui.theme.Spacing
import com.azimulkabir.actua.util.suspendRunCatching
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun rememberCategorySuggestionAction(
    repository: ActuaRepository,
    hideDecimalPlaces: Boolean,
    onApplied: () -> Unit,
): ((List<String>, () -> Unit) -> Unit)? {
    val context = LocalContext.current
    val credentials = remember(context) { CredentialStore(context) }
    if (!repository.isUsingActualBudget || !credentials.receiptAiEnabled) return null
    var selected by remember(repository) { mutableStateOf<Pair<List<String>, () -> Unit>?>(null) }
    selected?.let { (ids, clearSelection) ->
        key(repository, ids) {
            CategorySuggestionsDialog(
                load = { repository.withBackgroundOperation { repository.categorySuggestionRequest(ids) } },
                apply = { budgetId, approved ->
                    repository.withBackgroundOperation { repository.applyCategorySuggestions(budgetId, approved) }
                        .also {
                            if (it > 0) {
                                clearSelection()
                                onApplied()
                            }
                        }
                },
                hideDecimalPlaces = hideDecimalPlaces,
                limitExceeded = ids.size > CategorySuggestions.MAX_TRANSACTIONS,
                onDismiss = { selected = null },
            )
        }
    }
    return { ids, clearSelection -> selected = ids to clearSelection }
}

@Composable
internal fun CategorySuggestionsDialog(
    load: suspend () -> CategorySuggestions.Request?,
    apply: suspend (String, List<CategorySuggestions.Suggestion>) -> Int,
    hideDecimalPlaces: Boolean = false,
    limitExceeded: Boolean = false,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val credentials = remember(context) { CredentialStore(context) }
    val localNetwork = rememberLocalNetworkGate()
    val scope = rememberCoroutineScope()
    var request by remember { mutableStateOf<CategorySuggestions.Request?>(null) }
    var config by remember { mutableStateOf<ReceiptAiConfig?>(null) }
    var progress by remember { mutableStateOf<Int?>(R.string.fs_loading) }
    var error by remember { mutableStateOf<Int?>(null) }
    var suggestions by remember { mutableStateOf<List<CategorySuggestions.Suggestion>?>(null) }
    var approvedIds by remember { mutableStateOf(emptySet<String>()) }
    var applied by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    LaunchedEffect(Unit) {
        config = withContext(Dispatchers.IO) {
            if (credentials.receiptAiEnabled) credentials.receiptAiConfig() else null
        }
        request = suspendRunCatching { load() }.getOrNull()
        progress = null
    }
    val preview = request
    val provider = config
    val endpoint = remember(provider) { provider?.let { runCatching { it.endpoint() }.getOrNull() } }
    val results = suggestions
    val outcome = applied
    val approved = results.orEmpty().filter { it.entry.id in approvedIds }
    val busy = progress != null

    AlertDialog(
        onDismissRequest = { if (progress != R.string.category_ai_applying) onDismiss() },
        title = { Text(stringResource(R.string.category_ai_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                when {
                    outcome != null -> Text(stringResource(R.string.category_ai_outcome, outcome.first, outcome.second))
                    preview != null && results != null -> {
                        if (results.isEmpty()) {
                            Text(stringResource(R.string.category_ai_no_matches))
                        } else {
                            Text(stringResource(R.string.category_ai_review))
                            val allSelected = approved.size == results.size
                            TextButton(enabled = !busy, onClick = {
                                approvedIds = if (allSelected) emptySet() else results.mapTo(mutableSetOf()) { it.entry.id }
                            }) { Text(stringResource(if (allSelected) R.string.category_ai_clear else R.string.category_ai_select_all)) }
                            val categoriesByEntry = remember(results) { results.associate { it.entry.id to it.category } }
                            LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 360.dp)) {
                                items(preview.entries, key = { it.id }) { entry ->
                                    SuggestionRow(entry, categoriesByEntry[entry.id], entry.id in approvedIds, !busy, hideDecimalPlaces) { checked ->
                                        approvedIds = if (checked) approvedIds + entry.id else approvedIds - entry.id
                                    }
                                }
                            }
                        }
                    }
                    preview != null && endpoint != null -> {
                        Text(stringResource(R.string.category_ai_disclosure, endpoint.toString()))
                        LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 320.dp),
                            verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            items(preview.entries) { entry ->
                                Text(stringResource(R.string.category_ai_pair, entry.payee,
                                    stringResource(if (entry.inflow) R.string.category_ai_inflow else R.string.category_ai_outflow)))
                            }
                            item {
                                Text(stringResource(R.string.category_ai_options), style = MaterialTheme.typography.titleSmall)
                            }
                            items(preview.categories) { category ->
                                Text(stringResource(R.string.category_ai_pair, categoryLabel(category),
                                    stringResource(if (category.income) R.string.transaction_type_income else R.string.transaction_type_expense)))
                            }
                        }
                    }
                    !busy -> Text(when {
                        limitExceeded -> stringResource(R.string.category_ai_limit, CategorySuggestions.MAX_TRANSACTIONS)
                        endpoint == null -> stringResource(R.string.transaction_ai_draft_config_unavailable)
                        else -> stringResource(R.string.category_ai_unavailable)
                    })
                }
                val statusModifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                progress?.let { Text(stringResource(it), modifier = statusModifier) }
                error?.let { Text(stringResource(it), modifier = statusModifier, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            if (results == null && preview != null && provider != null && endpoint != null) {
                TextButton(enabled = !busy, onClick = {
                    if (progress != null) return@TextButton
                    progress = R.string.category_ai_waiting
                    error = null
                    fun send() {
                        scope.launch {
                            val fresh = suspendRunCatching { load() }
                            if (fresh.isSuccess && fresh.getOrNull() != preview) {
                                request = fresh.getOrNull()
                                error = R.string.category_ai_changed
                            } else {
                                val result = if (fresh.isSuccess) suspendRunCatching {
                                    withContext(Dispatchers.IO) {
                                        val current = credentials.receiptAiConfig()
                                        if (credentials.receiptAiEnabled && current != null &&
                                            current.provider == provider.provider && current.baseUrl == provider.baseUrl &&
                                            current.model == provider.model && current.apiKey == provider.apiKey
                                        ) CategorySuggestions.suggest(provider, preview) else null
                                    }
                                }.getOrNull() else null
                                if (result == null) error = R.string.category_ai_failure else suggestions = result
                            }
                            progress = null
                        }
                    }
                    if (provider.provider == ReceiptAiProvider.CUSTOM) {
                        localNetwork.check(endpoint.toString(), ::send) {
                            progress = null
                            error = R.string.receipt_ai_local_permission
                        }
                    } else send()
                }) { Text(stringResource(R.string.receipt_ai_send)) }
            } else if (outcome == null && approved.isNotEmpty() && preview != null) {
                TextButton(enabled = !busy, onClick = {
                    if (progress != null) return@TextButton
                    progress = R.string.category_ai_applying
                    error = null
                    scope.launch {
                        suspendRunCatching { apply(preview.budgetId, approved) }
                            .onSuccess { count -> applied = count to (approved.size - count) }
                            .onFailure { error = R.string.category_ai_apply_failed }
                        progress = null
                    }
                }) { Text(stringResource(R.string.category_ai_apply)) }
            }
        },
        dismissButton = {
            TextButton(enabled = progress != R.string.category_ai_applying, onClick = onDismiss) {
                Text(stringResource(R.string.settings_close))
            }
        },
    )
}

@Composable
private fun categoryLabel(category: CategorySuggestions.Category): String =
    stringResource(R.string.category_ai_pair, category.group, category.name)

@Composable
private fun SuggestionRow(
    entry: CategorySuggestions.Entry,
    category: CategorySuggestions.Category?,
    checked: Boolean,
    enabled: Boolean,
    hideDecimalPlaces: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val date = formatStoredDate(entry.date.toString())
    val details = if (BalanceVisibility.hidden) date else stringResource(
        R.string.category_ai_pair, date, formatMoneyCents(entry.amountCents, hideDecimalPlaces),
    )
    Row(
        modifier = Modifier.fillMaxWidth()
            .then(if (category == null) Modifier else Modifier.toggleable(
                value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = onCheckedChange,
            ))
            .heightIn(min = 48.dp).padding(vertical = Spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (category != null) Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
        Column {
            Text(entry.payee, style = MaterialTheme.typography.titleSmall)
            Text(details, style = MaterialTheme.typography.bodySmall)
            Text(if (category == null) stringResource(R.string.category_ai_uncertain) else categoryLabel(category))
        }
    }
}
