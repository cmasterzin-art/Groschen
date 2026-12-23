package com.azimulkabir.actua.ui.reports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.ai.ReportDraftSearch
import com.azimulkabir.actua.data.receipts.ReceiptAiConfig
import com.azimulkabir.actua.data.receipts.ReceiptAiProvider
import com.azimulkabir.actua.data.reports.SavedReportRow
import com.azimulkabir.actua.data.rules.RuleEditorData
import com.azimulkabir.actua.data.security.CredentialStore
import com.azimulkabir.actua.ui.components.KeyboardSafeDialogProperties
import com.azimulkabir.actua.ui.components.keyboardSafeDialog
import com.azimulkabir.actua.ui.settings.rememberLocalNetworkGate
import com.azimulkabir.actua.ui.theme.Spacing
import com.azimulkabir.actua.util.suspendRunCatching
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Asks the configured AI provider to turn a typed description into a draft custom report. The request starts from
 * the Send button after the data to be sent is shown. The draft is never saved here: [onDraft] opens it in the report
 * builder, where the user reviews the preview and saves. Names that matched no row are listed before continuing.
 */
@Composable
internal fun ReportAiDialog(
    data: RuleEditorData,
    today: LocalDate = LocalDate.now(),
    interpret: (suspend (ReceiptAiConfig, ReportDraftSearch.Request) -> ReportDraftSearch.Result?)? = null,
    onDraft: (SavedReportRow) -> Unit,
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
    var partial by remember { mutableStateOf<ReportDraftSearch.Draft?>(null) }
    LaunchedEffect(Unit) {
        config = withContext(Dispatchers.IO) {
            if (credentials.receiptAiEnabled) credentials.receiptAiConfig() else null
        }
        loading = false
    }
    val provider = config
    val endpoint = remember(provider) { provider?.let { runCatching { it.endpoint() }.getOrNull() } }
    val request = ReportDraftSearch.Request(text, today, data.categories, data.categoryGroups, data.accounts)
    val run: suspend (ReceiptAiConfig, ReportDraftSearch.Request) -> ReportDraftSearch.Result? =
        interpret ?: { c, r -> ReportDraftSearch.interpret(c, r) }
    val waiting = partial

    AlertDialog(
        modifier = Modifier.keyboardSafeDialog(),
        properties = KeyboardSafeDialogProperties,
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(stringResource(R.string.report_ai_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                if (waiting != null) {
                    Text(stringResource(R.string.report_ai_unmatched, waiting.unmatched.joinToString(", ")))
                } else {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it.take(ReportDraftSearch.MAX_REQUEST_LENGTH); error = null },
                        enabled = !busy,
                        label = { Text(stringResource(R.string.report_ai_hint)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    when {
                        endpoint != null -> {
                            Text(stringResource(R.string.report_ai_disclosure, endpoint.toString(), today.toString()))
                            NameList(stringResource(R.string.filter_ai_categories), request.categories.map { it.name })
                            NameList(stringResource(R.string.report_ai_groups), request.groups.map { it.name })
                            NameList(stringResource(R.string.filter_ai_accounts), request.accounts.map { it.name })
                        }
                        !loading -> Text(stringResource(R.string.transaction_ai_draft_config_unavailable))
                    }
                }
                val status = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                if (busy) Text(stringResource(R.string.report_ai_waiting), modifier = status)
                error?.let { Text(stringResource(it), modifier = status, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            if (waiting != null) {
                TextButton(onClick = { onDraft(waiting.toReport()) }) { Text(stringResource(R.string.report_ai_open)) }
            } else {
                TextButton(enabled = !busy && text.isNotBlank() && provider != null && endpoint != null, onClick = {
                    if (busy || provider == null || endpoint == null) return@TextButton
                    busy = true
                    error = null
                    val sent = request.copy(text = ReportDraftSearch.clean(text))
                    fun send() {
                        scope.launch {
                            val result = suspendRunCatching {
                                withContext(Dispatchers.IO) {
                                    val current = credentials.receiptAiConfig()
                                    if (credentials.receiptAiEnabled && current != null &&
                                        current.provider == provider.provider && current.baseUrl == provider.baseUrl &&
                                        current.model == provider.model && current.apiKey == provider.apiKey
                                    ) run(provider, sent) else null
                                }
                            }.getOrNull()
                            busy = false
                            when (result) {
                                null -> error = R.string.report_ai_failure
                                ReportDraftSearch.Result.Unsupported -> error = R.string.report_ai_unsupported
                                is ReportDraftSearch.Result.Built ->
                                    if (result.draft.unmatched.isEmpty()) onDraft(result.draft.toReport())
                                    else partial = result.draft
                            }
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
            Row {
                if (waiting != null) TextButton(onClick = { partial = null }) { Text(stringResource(R.string.filter_ai_edit)) }
                TextButton(enabled = !busy, onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
            }
        },
    )
}

@Composable
private fun NameList(title: String, names: List<String>) {
    val shown = names.map(String::trim).filter(String::isNotEmpty).distinct()
    if (shown.isEmpty()) return
    Text(title, style = MaterialTheme.typography.titleSmall)
    Text(shown.joinToString(", "), style = MaterialTheme.typography.bodySmall, modifier = Modifier.heightIn(max = 120.dp))
}
