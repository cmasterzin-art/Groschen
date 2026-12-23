package com.azimulkabir.actua.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.ai.PayeeCleanup
import com.azimulkabir.actua.data.receipts.ReceiptAiConfig
import com.azimulkabir.actua.data.receipts.ReceiptAiProvider
import com.azimulkabir.actua.data.security.CredentialStore
import com.azimulkabir.actua.ui.components.KeyboardSafeDialogProperties
import com.azimulkabir.actua.ui.components.keyboardSafeDialog
import com.azimulkabir.actua.ui.theme.Spacing
import com.azimulkabir.actua.util.suspendRunCatching
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Lists the selected payee names and the provider first, asks only after Send, then shows each proposal with its
 * impact so it can be applied, edited or dismissed on its own. Applying hands a [PayeeCleanup.Plan] to the existing
 * merge and rename actions; nothing is written here and unknown or unusable replies were already dropped.
 */
@Composable
internal fun PayeeCleanupDialog(
    load: suspend () -> PayeeCleanup.Request?,
    onApply: (PayeeCleanup.Plan) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val credentials = remember(context) { CredentialStore(context) }
    val localNetwork = rememberLocalNetworkGate()
    val scope = rememberCoroutineScope()
    var request by remember { mutableStateOf<PayeeCleanup.Request?>(null) }
    var config by remember { mutableStateOf<ReceiptAiConfig?>(null) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Int?>(null) }
    var sent by remember { mutableStateOf(false) }
    val proposals = remember { mutableStateListOf<PayeeCleanup.Proposal>() }
    val names = remember { mutableStateMapOf<PayeeCleanup.Proposal, String>() }
    // Payees as they stand after proposals already applied here, so later proposals resolve against current names.
    var existing by remember { mutableStateOf<List<PayeeCleanup.Payee>>(emptyList()) }

    LaunchedEffect(Unit) {
        config = withContext(Dispatchers.IO) {
            if (credentials.receiptAiEnabled) credentials.receiptAiConfig() else null
        }
        request = suspendRunCatching { load() }.getOrNull()
        existing = request?.existing.orEmpty()
        loading = false
    }
    val preview = request
    val provider = config
    val endpoint = remember(provider) { provider?.let { runCatching { it.endpoint() }.getOrNull() } }

    AlertDialog(
        modifier = Modifier.keyboardSafeDialog(),
        properties = KeyboardSafeDialogProperties,
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(stringResource(R.string.payee_ai_title)) },
        text = {
            Column(
                Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                when {
                    sent && proposals.isEmpty() -> Text(stringResource(R.string.payee_ai_none))
                    sent -> {
                        Text(stringResource(R.string.payee_ai_review))
                        proposals.toList().forEach { proposal ->
                            val name = names[proposal] ?: proposal.name
                            val plan = PayeeCleanup.plan(proposal, name, existing)
                            HorizontalDivider()
                            Text(
                                proposal.members.joinToString { it.name },
                                style = MaterialTheme.typography.titleSmall,
                            )
                            OutlinedTextField(
                                value = name,
                                onValueChange = { names[proposal] = it },
                                label = { Text(stringResource(R.string.payee_ai_name)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (plan == null) {
                                Text(stringResource(R.string.payee_ai_no_change), style = MaterialTheme.typography.bodySmall)
                            } else {
                                Text(
                                    when {
                                        plan.merged.isEmpty() -> stringResource(R.string.payee_ai_rename_line, plan.target.name, plan.newName.orEmpty())
                                        else -> stringResource(
                                            R.string.payee_ai_merge_line,
                                            plan.merged.joinToString { it.name },
                                            plan.target.name,
                                        )
                                    },
                                )
                                plan.newName?.takeIf { plan.merged.isNotEmpty() }?.let {
                                    Text(stringResource(R.string.payee_ai_then_rename, it))
                                }
                                Text(
                                    stringResource(R.string.payee_ai_impact, plan.transactionsAffected, plan.rulesAffected),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(
                                Modifier.fillMaxWidth().padding(bottom = Spacing.xs),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TextButton(onClick = { proposals.remove(proposal); names.remove(proposal) }) {
                                    Text(stringResource(R.string.payee_ai_dismiss))
                                }
                                TextButton(enabled = plan != null, onClick = {
                                    if (plan == null) return@TextButton
                                    onApply(plan)
                                    val gone = plan.merged.map { it.id }.toSet()
                                    existing = existing.filter { it.id !in gone }.map {
                                        if (it.id == plan.target.id && plan.newName != null) it.copy(name = plan.newName) else it
                                    }
                                    proposals.remove(proposal)
                                    names.remove(proposal)
                                }) { Text(stringResource(R.string.payee_ai_apply)) }
                            }
                        }
                    }
                    preview != null && endpoint != null -> {
                        Text(stringResource(R.string.payee_ai_disclosure, endpoint.toString()))
                        Text(stringResource(R.string.payee_ai_payees), style = MaterialTheme.typography.titleSmall)
                        preview.selected.forEach { Text(it.name) }
                    }
                    !loading -> Text(
                        when {
                            endpoint == null -> stringResource(R.string.transaction_ai_draft_config_unavailable)
                            else -> stringResource(R.string.payee_ai_unavailable, PayeeCleanup.MAX_PAYEES)
                        },
                    )
                }
                val status = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }
                if (busy) Text(stringResource(R.string.payee_ai_waiting), modifier = status)
                error?.let { Text(stringResource(it), modifier = status, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            if (!sent && preview != null && provider != null && endpoint != null) {
                TextButton(enabled = !busy, onClick = {
                    if (busy) return@TextButton
                    busy = true
                    error = null
                    fun send() {
                        scope.launch {
                            val fresh = suspendRunCatching { load() }
                            if (fresh.isSuccess && fresh.getOrNull() != preview) {
                                request = fresh.getOrNull()
                                existing = request?.existing.orEmpty()
                                error = R.string.payee_ai_changed
                            } else {
                                val result = if (fresh.isSuccess) suspendRunCatching {
                                    withContext(Dispatchers.IO) {
                                        val current = credentials.receiptAiConfig()
                                        if (credentials.receiptAiEnabled && current != null &&
                                            current.provider == provider.provider && current.baseUrl == provider.baseUrl &&
                                            current.model == provider.model && current.apiKey == provider.apiKey
                                        ) PayeeCleanup.suggest(provider, preview) else null
                                    }
                                }.getOrNull() else null
                                if (result == null) error = R.string.payee_ai_failure else {
                                    proposals.clear()
                                    proposals.addAll(result)
                                    sent = true
                                }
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
