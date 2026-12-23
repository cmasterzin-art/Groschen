package com.azimulkabir.actua.ui.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.ActuaRepository
import com.azimulkabir.actua.data.ai.RuleDraft
import com.azimulkabir.actua.data.receipts.ReceiptAiConfig
import com.azimulkabir.actua.data.receipts.ReceiptAiProvider
import com.azimulkabir.actua.data.rules.Rule
import com.azimulkabir.actua.data.security.CredentialStore
import com.azimulkabir.actua.ui.settings.rememberLocalNetworkGate
import com.azimulkabir.actua.ui.theme.Spacing
import com.azimulkabir.actua.util.suspendRunCatching
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Returns the "Draft a rule with AI" action for selected transactions, or null while AI is off. */
@Composable
internal fun rememberRuleDraftAction(
    repository: ActuaRepository,
    onOpenEditor: (Rule) -> Unit,
): ((List<String>) -> Unit)? {
    val context = LocalContext.current
    val credentials = remember(context) { CredentialStore(context) }
    if (!repository.isUsingActualBudget || !credentials.receiptAiEnabled) return null
    var selected by remember(repository) { mutableStateOf<List<String>?>(null) }
    selected?.let { ids ->
        key(repository, ids) {
            RuleDraftDialog(
                load = { repository.withBackgroundOperation { repository.ruleDraftRequest(ids) } },
                onOpenEditor = { rule ->
                    selected = null
                    onOpenEditor(rule)
                },
                onDismiss = { selected = null },
            )
        }
    }
    return { ids -> selected = ids }
}

/**
 * Shows the payee and category names that would be sent, asks the configured provider only after Send, then offers
 * the proposal for review in the standard rule editor. Nothing is saved here.
 */
@Composable
internal fun RuleDraftDialog(
    load: suspend () -> RuleDraft.Request?,
    onOpenEditor: (Rule) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val credentials = remember(context) { CredentialStore(context) }
    val localNetwork = rememberLocalNetworkGate()
    val scope = rememberCoroutineScope()
    var request by remember { mutableStateOf<RuleDraft.Request?>(null) }
    var config by remember { mutableStateOf<ReceiptAiConfig?>(null) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Int?>(null) }
    var draft by remember { mutableStateOf<RuleDraft.Draft?>(null) }

    LaunchedEffect(Unit) {
        config = withContext(Dispatchers.IO) {
            if (credentials.receiptAiEnabled) credentials.receiptAiConfig() else null
        }
        request = suspendRunCatching { load() }.getOrNull()
        loading = false
    }
    val preview = request
    val provider = config
    val endpoint = remember(provider) { provider?.let { runCatching { it.endpoint() }.getOrNull() } }
    val proposal = draft

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(stringResource(R.string.rule_ai_title)) },
        text = {
            Column(
                Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                when {
                    proposal != null && proposal.isEmpty -> Text(stringResource(R.string.rule_ai_empty))
                    proposal != null -> {
                        Text(stringResource(R.string.rule_ai_review))
                        if (proposal.payees.isNotEmpty()) {
                            Text(stringResource(R.string.rule_ai_payees_line, proposal.payees.joinToString { it.name }))
                        }
                        Text(
                            proposal.category?.let { stringResource(R.string.rule_ai_category_line, it.name) }
                                ?: stringResource(R.string.rule_ai_category_unset),
                        )
                        proposal.cleared?.let {
                            Text(stringResource(if (it) R.string.rule_ai_cleared else R.string.rule_ai_uncleared))
                        }
                    }
                    preview != null && endpoint != null -> {
                        Text(stringResource(R.string.rule_ai_disclosure, endpoint.toString()))
                        Text(stringResource(R.string.rule_ai_payees), style = MaterialTheme.typography.titleSmall)
                        preview.payees.forEach { Text(it.name) }
                        Text(stringResource(R.string.rule_ai_categories), style = MaterialTheme.typography.titleSmall)
                        preview.categories.forEach { Text(stringResource(R.string.category_ai_pair, it.group, it.name)) }
                    }
                    !loading -> Text(
                        when {
                            endpoint == null -> stringResource(R.string.transaction_ai_draft_config_unavailable)
                            else -> stringResource(R.string.rule_ai_unavailable, RuleDraft.MAX_PAYEES)
                        },
                    )
                }
                val status = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }
                if (busy) Text(stringResource(R.string.rule_ai_waiting), modifier = status)
                error?.let { Text(stringResource(it), modifier = status, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            if (proposal != null) {
                if (!proposal.isEmpty) {
                    TextButton(onClick = { onOpenEditor(RuleDraft.toRule(proposal)) }) {
                        Text(stringResource(R.string.rule_ai_open_editor))
                    }
                }
            } else if (preview != null && provider != null && endpoint != null) {
                TextButton(enabled = !busy, onClick = {
                    if (busy) return@TextButton
                    busy = true
                    error = null
                    fun send() {
                        scope.launch {
                            val fresh = suspendRunCatching { load() }
                            if (fresh.isSuccess && fresh.getOrNull() != preview) {
                                request = fresh.getOrNull()
                                error = R.string.rule_ai_changed
                            } else {
                                val result = if (fresh.isSuccess) suspendRunCatching {
                                    withContext(Dispatchers.IO) {
                                        val current = credentials.receiptAiConfig()
                                        if (credentials.receiptAiEnabled && current != null &&
                                            current.provider == provider.provider && current.baseUrl == provider.baseUrl &&
                                            current.model == provider.model && current.apiKey == provider.apiKey
                                        ) RuleDraft.draft(provider, preview) else null
                                    }
                                }.getOrNull() else null
                                if (result == null) error = R.string.rule_ai_failure else draft = result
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
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) { Text(stringResource(R.string.settings_close)) }
        },
    )
}
