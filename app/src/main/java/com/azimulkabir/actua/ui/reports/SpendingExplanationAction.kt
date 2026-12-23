package com.azimulkabir.actua.ui.reports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.azimulkabir.actua.data.ai.SpendingExplanation
import com.azimulkabir.actua.data.receipts.ReceiptAiConfig
import com.azimulkabir.actua.data.receipts.ReceiptAiProvider
import com.azimulkabir.actua.data.security.CredentialStore
import com.azimulkabir.actua.model.DrillDownQuery
import com.azimulkabir.actua.model.ReportCategory
import com.azimulkabir.actua.model.ReportWidget
import com.azimulkabir.actua.model.SpendingCategoryChange
import com.azimulkabir.actua.ui.components.BalanceVisibility
import com.azimulkabir.actua.ui.components.CurrencyDisplay
import com.azimulkabir.actua.ui.components.STORED_DECIMALS
import com.azimulkabir.actua.ui.components.parseStoredDate
import com.azimulkabir.actua.ui.settings.rememberLocalNetworkGate
import com.azimulkabir.actua.ui.theme.Spacing
import java.math.BigDecimal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun SpendingExplanationAction(widget: ReportWidget, onDrillDown: (ReportCategory) -> Unit) {
    if (widget.spendingChanges.isEmpty() || BalanceVisibility.hidden) return
    val context = LocalContext.current
    val credentials = remember(context) { CredentialStore(context) }
    if (!credentials.receiptAiEnabled) return
    val currency = CurrencyDisplay.code
    var open by remember(widget, currency) { mutableStateOf(false) }
    val title = stringResource(R.string.spending_ai_title)
    TextButton(onClick = { open = true }) {
        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(Spacing.sm))
        Text(title)
    }
    if (open) SpendingExplanationDialog(widget, currency, credentials, onDrillDown) { open = false }
}

@Composable
private fun SpendingExplanationDialog(
    widget: ReportWidget,
    currency: String,
    credentials: CredentialStore,
    onDrillDown: (ReportCategory) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val localNetwork = rememberLocalNetworkGate()
    var config by remember { mutableStateOf<ReceiptAiConfig?>(null) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Int?>(null) }
    var highlighted by remember { mutableStateOf<List<SpendingCategoryChange>?>(null) }
    LaunchedEffect(credentials) {
        config = withContext(Dispatchers.IO) {
            if (credentials.receiptAiEnabled) credentials.receiptAiConfig() else null
        }
        loading = false
    }
    val provider = config
    val endpoint = remember(provider) { provider?.let { runCatching { it.endpoint() }.getOrNull() } }
    val selected = highlighted
    val current = widget.valueCents ?: 0L
    val comparison = widget.comparisonCents ?: 0L
    fun amount(cents: Long) = BigDecimal.valueOf(cents, STORED_DECIMALS).toPlainString()
    val currentPeriod = periodLabel(widget.valueDrillDownQuery)
    val comparisonPeriod = periodLabel(widget.comparisonDrillDownQuery)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.spending_ai_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                if (selected == null && endpoint != null) {
                    Text(stringResource(R.string.spending_ai_disclosure, endpoint.toString()))
                } else if (selected == null && !loading) {
                    Text(stringResource(R.string.transaction_ai_draft_config_unavailable))
                }
                Text(stringResource(R.string.spending_ai_period_total, currentPeriod, amount(current), currency))
                Text(stringResource(R.string.spending_ai_period_total, comparisonPeriod, amount(comparison), currency))
                Text(stringResource(R.string.spending_ai_delta, amount(current - comparison), currency))
                if (selected != null) {
                    Text(stringResource(R.string.spending_ai_contributors), style = MaterialTheme.typography.titleSmall)
                }
                Text(stringResource(R.string.spending_ai_amounts_header, currency), style = MaterialTheme.typography.labelMedium)
                (selected ?: widget.spendingChanges).forEach { row ->
                    val name = row.categoryName ?: stringResource(R.string.transaction_uncategorized)
                    Text(stringResource(R.string.spending_ai_amounts, name, amount(row.current.spentCents),
                        amount(row.comparison.spentCents), amount(row.changeCents)))
                    if (selected != null) {
                        listOf(row.current to currentPeriod, row.comparison to comparisonPeriod).forEach { (segment, period) ->
                            if (segment.transactionIds.isNotEmpty()) {
                                TextButton(onClick = {
                                    onDismiss()
                                    onDrillDown(segment.copy(name = "$name ($period)"))
                                }) { Text(stringResource(R.string.spending_ai_drill, period)) }
                            }
                        }
                    }
                }
                if (busy) Text(
                    stringResource(R.string.spending_ai_waiting),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                error?.let { Text(
                    stringResource(it), color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                ) }
            }
        },
        confirmButton = {
            if (selected == null) TextButton(
                enabled = !busy && provider != null && endpoint != null,
                onClick = {
                    if (provider == null || endpoint == null || busy || BalanceVisibility.hidden) return@TextButton
                    busy = true
                    error = null
                    fun request() {
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                if (credentials.receiptAiEnabled && !BalanceVisibility.hidden) {
                                    SpendingExplanation.explain(provider, widget, currency)
                                } else null
                            }
                            busy = false
                            if (result == null) error = R.string.spending_ai_failure else highlighted = result
                        }
                    }
                    if (provider.provider == ReceiptAiProvider.CUSTOM) {
                        localNetwork.check(endpoint.toString(), ::request) {
                            busy = false
                            error = R.string.receipt_ai_local_permission
                        }
                    } else request()
                },
            ) { Text(stringResource(R.string.spending_ai_send)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_close)) } },
    )
}

private fun periodLabel(query: DrillDownQuery?): String {
    query ?: return ""
    val start = query.startDate?.let { parseStoredDate(it.toString()) } ?: return query.month.orEmpty()
    val end = query.endDate?.let { parseStoredDate(it.toString()) } ?: return start.toString()
    return if (start == end) start.toString() else "$start – $end"
}
