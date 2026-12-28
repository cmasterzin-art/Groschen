package com.azimulkabir.actua.ui.forecast

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.forecast.CommitmentSource
import com.azimulkabir.actua.data.forecast.CommitmentStatus
import com.azimulkabir.actua.data.forecast.DailyForecast
import com.azimulkabir.actua.data.forecast.ForecastCommitment
import com.azimulkabir.actua.data.forecast.ReconciliationCandidate
import com.azimulkabir.actua.data.forecast.ReconciliationReview
import com.azimulkabir.actua.data.forecast.StatementRow
import com.azimulkabir.actua.ui.components.BalanceVisibility
import com.azimulkabir.actua.ui.components.Text
import com.azimulkabir.actua.ui.components.formatDate
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.theme.Spacing

/** A row tap only opens a preview. Neither suggestions nor UI state write to the ledger. */
@Composable
internal fun ReconciliationReviewPanel(
    forecast: DailyForecast,
    item: ForecastCommitment,
    hideDecimals: Boolean,
    pickingRow: Boolean,
    onDismissPicker: () -> Unit,
    actions: ForecastActions,
) {
    // No blind association: obscuring two similar rows can make them indistinguishable. Returning
    // before remembering a preview also discards its selection if privacy is enabled mid-review.
    if (BalanceVisibility.hidden) {
        if (item.source != CommitmentSource.TRANSACTION) {
            Text(stringResource(R.string.g090_reconcile_unhide), Modifier.testTag("forecastReviewHidden"),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    val candidates = remember(forecast, item) { ReconciliationReview.forCommitment(forecast, item) }
    // Deliberately not saved: a selection must not carry into another budget, a reload or a restored screen.
    var preview by remember(forecast, item) { mutableStateOf<StatementRow?>(null) }
    if (candidates.isNotEmpty()) {
        val ambiguous = candidates.size > 1 || candidates.any { it.ambiguous }
        Text(stringResource(if (ambiguous) R.string.g090_reconcile_ambiguous else R.string.g090_reconcile_suggestion),
            modifier = Modifier.testTag(if (ambiguous) "forecastAmbiguous" else "forecastSuggestion"),
            style = MaterialTheme.typography.titleSmall)
        if (item.singleExactSuggestion && item.isOutflow) Text(stringResource(R.string.g080_forecast_match_hint),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        candidates.take(INLINE_LIMIT).forEachIndexed { index, candidate ->
            ReviewRow(candidate.row, hideDecimals, "forecastCandidate_$index") { preview = candidate.row }
        }
        if (candidates.size > INLINE_LIMIT) Text(stringResource(R.string.g090_reconcile_more),
            style = MaterialTheme.typography.bodySmall)
    } else if (item.status == CommitmentStatus.NEEDS_REVIEW) {
        Text(stringResource(R.string.g090_reconcile_no_evidence), style = MaterialTheme.typography.bodySmall)
    }
    if (item.status == CommitmentStatus.NEEDS_REVIEW) {
        TextButton(onClick = { actions.onReviewedLink(item, null) }) { Text(stringResource(R.string.forecast_link_none)) }
    }

    // Only build the wider manual list when the user explicitly asks to see it.
    if (pickingRow) {
        val rows = remember(forecast, item, candidates) {
            (candidates.map { it.row } + ReconciliationReview.forManualSelection(forecast, item)).distinctBy { it.id }
        }
        AlertDialog(onDismissRequest = onDismissPicker, title = { Text(stringResource(R.string.forecast_link_title)) },
            text = {
                LazyColumn(Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    if (rows.isEmpty()) item { Text(stringResource(R.string.forecast_link_empty)) }
                    itemsIndexed(rows, key = { _, row -> row.id }) { index, row ->
                        ReviewRow(row, hideDecimals, "forecastManualRow_$index") { onDismissPicker(); preview = row }
                    }
                }
            },
            confirmButton = { TextButton(onClick = onDismissPicker) { Text(stringResource(R.string.common_cancel)) } })
    }
    preview?.let { selected ->
        ReviewConfirmation(item, selected, candidates.firstOrNull { it.row.id == selected.id },
            onDismiss = { preview = null },
            onConfirm = { if (!BalanceVisibility.hidden && preview?.id == selected.id) { preview = null; actions.onReviewedLink(item, selected) } })
    }
}

private const val INLINE_LIMIT = 3

@Composable
private fun StatementRow.reviewLine(hideDecimals: Boolean): String = stringResource(
    R.string.forecast_paid_by,
    // Notes and imported titles can themselves include a monetary value. Never expose free text in a masked preview.
    if (BalanceVisibility.hidden) stringResource(R.string.g090_reconcile_entry) else title.ifBlank { stringResource(R.string.forecast_unnamed) },
    formatDate(date), formatMoneyCents(cents, hideDecimals),
)

@Composable
private fun ReviewRow(row: StatementRow, hideDecimals: Boolean, tag: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth().testTag(tag)) { Text(row.reviewLine(hideDecimals)) }
}

@Composable
private fun ReviewConfirmation(
    item: ForecastCommitment, row: StatementRow, candidate: ReconciliationCandidate?,
    onDismiss: () -> Unit, onConfirm: () -> Unit,
) {
    AlertDialog(onDismissRequest = onDismiss, title = { Text(stringResource(R.string.g090_reconcile_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(stringResource(R.string.g090_reconcile_expected), style = MaterialTheme.typography.labelLarge)
                val itemName = if (BalanceVisibility.hidden) stringResource(item.source.label()) else item.title()
                Text(stringResource(R.string.forecast_paid_by, itemName,
                    if (item.dateKnown) formatDate(item.dueDate) else stringResource(R.string.forecast_no_date),
                    if (item.amountKnown) formatMoneyCents(item.cents, hideDecimalPlaces = false) else stringResource(R.string.forecast_no_amount)))
                Text(stringResource(R.string.g090_reconcile_entry), style = MaterialTheme.typography.labelLarge)
                Text(row.reviewLine(hideDecimals = false))
                if (!BalanceVisibility.hidden) row.accountName?.takeIf { it.isNotBlank() }?.let { name ->
                    Text(stringResource(R.string.filter_ai_account, name), style = MaterialTheme.typography.bodySmall)
                }
                if (candidate != null) {
                    if (candidate.exactAmount) Text(stringResource(R.string.g090_reconcile_amount))
                    if (candidate.daysFromDue == 0L) Text(stringResource(R.string.g090_reconcile_day))
                    if (candidate.sameAccount) Text(stringResource(R.string.g090_reconcile_account))
                    if (candidate.linkedDestination) Text(stringResource(R.string.g090_reconcile_destination))
                    if (candidate.ambiguous) Text(stringResource(R.string.g090_reconcile_ambiguous),
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else if (item.accountId != null && item.accountId == row.accountId) {
                    Text(stringResource(R.string.g090_reconcile_account))
                }
                Text(stringResource(R.string.g090_reconcile_effect), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag("forecastConfirmLink")) { Text(stringResource(R.string.g090_reconcile_confirm)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}
