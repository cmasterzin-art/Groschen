package com.azimulkabir.actua.ui.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.ai.TRANSACTION_DESCRIPTION_LIMIT
import com.azimulkabir.actua.data.ai.TransactionTextDraft
import com.azimulkabir.actua.data.ai.TransactionTextDraftClient
import com.azimulkabir.actua.data.receipts.ReceiptAiConfig
import com.azimulkabir.actua.data.receipts.ReceiptAiProvider
import com.azimulkabir.actua.data.security.CredentialStore
import com.azimulkabir.actua.ui.settings.rememberLocalNetworkGate
import com.azimulkabir.actua.ui.theme.Spacing
import com.azimulkabir.actua.util.suspendRunCatching
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun TransactionTextDraftDialog(
    credentials: CredentialStore,
    text: String,
    onTextChange: (String) -> Unit,
    currencyCode: String,
    onDraft: suspend (TransactionTextDraft) -> Boolean,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val localNetwork = rememberLocalNetworkGate()
    val currentOnDraft by rememberUpdatedState(onDraft)
    val today = remember { LocalDate.now() }
    var loading by remember { mutableStateOf(true) }
    var config by remember { mutableStateOf<ReceiptAiConfig?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(credentials) {
        config = withContext(Dispatchers.IO) {
            if (credentials.receiptAiEnabled) credentials.receiptAiConfig() else null
        }
        loading = false
    }

    val provider = config
    val endpoint = remember(provider) { provider?.let { runCatching { it.endpoint() }.getOrNull() } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.transaction_ai_draft_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                if (endpoint != null) {
                    Text(stringResource(R.string.transaction_ai_draft_disclosure, endpoint.toString(), today.toString()))
                } else if (!loading) {
                    Text(stringResource(R.string.transaction_ai_draft_config_unavailable))
                }

                OutlinedTextField(
                    value = text,
                    onValueChange = { value ->
                        onTextChange(value.take(TRANSACTION_DESCRIPTION_LIMIT))
                        error = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    label = { Text(stringResource(R.string.transaction_ai_draft_description)) },
                    placeholder = { Text(stringResource(R.string.transaction_ai_draft_example)) },
                    minLines = 3,
                    maxLines = 5,
                )
                if (busy) {
                    Text(
                        stringResource(R.string.transaction_ai_draft_waiting),
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                error?.let {
                    Text(
                        stringResource(it),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy && provider != null && endpoint != null && text.isNotBlank(),
                onClick = {
                    if (provider == null || endpoint == null || busy) return@TextButton
                    busy = true
                    error = null
                    val input = text
                    fun request() {
                        scope.launch {
                            val draft = withContext(Dispatchers.IO) {
                                if (credentials.receiptAiEnabled) {
                                    TransactionTextDraftClient.generate(provider, input, today, currencyCode)
                                } else null
                            }
                            val applied = draft != null && suspendRunCatching { currentOnDraft(draft) }.getOrDefault(false)
                            busy = false
                            if (!applied) error = R.string.transaction_ai_draft_failure
                        }
                    }
                    if (provider.provider == ReceiptAiProvider.CUSTOM) {
                        localNetwork.check(endpoint.toString(), ::request) {
                            busy = false
                            error = R.string.receipt_ai_local_permission
                        }
                    } else request()
                },
            ) { Text(stringResource(R.string.transaction_ai_draft_send)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.transaction_ai_draft_manual)) }
        },
    )
}
