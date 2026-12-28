package com.azimulkabir.actua.ui.forecast

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.forecast.CommitmentSource
import com.azimulkabir.actua.data.forecast.CommitmentStatus
import com.azimulkabir.actua.data.forecast.DailyForecast
import com.azimulkabir.actua.data.forecast.ForecastCommitment
import com.azimulkabir.actua.data.forecast.ForecastDoubt
import com.azimulkabir.actua.data.forecast.ForecastDoubtKind
import com.azimulkabir.actua.data.forecast.ForecastOverride
import com.azimulkabir.actua.data.forecast.StatementRow
import com.azimulkabir.actua.ui.components.ActuaSectionCard
import com.azimulkabir.actua.ui.components.Text
import com.azimulkabir.actua.ui.components.formatDate
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.theme.AmountTypography
import com.azimulkabir.actua.ui.theme.Spacing
import com.azimulkabir.actua.ui.theme.actuaPillShape
import com.azimulkabir.actua.ui.theme.success
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** What the user can correct. Each one is a preference of the budget; no transaction or schedule changes. */
data class ForecastActions(
    val onMargin: (Long) -> Unit = {},
    /** The transaction that pays a commitment, or null for none. */
    val onLink: (key: String, transactionId: String?) -> Unit = { _, _ -> },
    /** Searches the statement again after an undone link. */
    val onForgetLink: (key: String) -> Unit = {},
    val onOverride: (key: String, override: ForecastOverride) -> Unit = { _, _ -> },
    val onResolve: (ForecastDoubt) -> Unit = {},
)

/** Day and month in the locale's order: 20/04. */
@Composable
internal fun shortDate(date: LocalDate): String {
    val locale = LocalConfiguration.current.locales[0]
    return date.format(DateTimeFormatter.ofPattern(android.text.format.DateFormat.getBestDateTimePattern(locale, "ddMM"), locale))
}

/** "16 a 30 de abril", from today to the end of the month. */
@Composable
internal fun forecastPeriod(forecast: DailyForecast): String {
    val locale = LocalConfiguration.current.locales[0]
    val month = forecast.end.format(DateTimeFormatter.ofPattern("LLLL", locale))
    return if (forecast.today == forecast.end) stringResource(R.string.forecast_period_day, forecast.end.dayOfMonth, month)
    else stringResource(R.string.forecast_period, forecast.today.dayOfMonth, forecast.end.dayOfMonth, month)
}

/** The suggestion with hidden decimals drops the cents instead of rounding them up. */
internal fun formatAllowance(cents: Long, hideDecimals: Boolean): String = formatMoneyCents(if (hideDecimals) cents - cents % 100 else cents, hideDecimals)

@Composable
internal fun freeCaption(forecast: DailyForecast, hideDecimals: Boolean): String {
    val free = formatMoneyCents(maxOf(0, forecast.calculation.freeCents), hideDecimals)
    val days = forecast.calculation.daysRemaining
    return if (days == 1) stringResource(R.string.forecast_free_today, free) else stringResource(R.string.forecast_free_days, free, days)
}

@Composable
internal fun ForecastCommitment.title(): String = name.ifBlank { stringResource(if (source == CommitmentSource.LOAN) R.string.forecast_loan else R.string.forecast_unnamed) }

@Composable
internal fun ForecastDoubt.text(): String = stringResource(when (kind) {
    ForecastDoubtKind.BALANCE -> R.string.forecast_doubt_balance
    ForecastDoubtKind.INVESTED_RELATION -> R.string.forecast_doubt_invested
    ForecastDoubtKind.RESERVED_RELATION -> R.string.forecast_doubt_reserved
    ForecastDoubtKind.ABSENT_POT -> R.string.forecast_doubt_absent
    ForecastDoubtKind.UNKNOWN_POT -> R.string.forecast_doubt_unknown_pot
    ForecastDoubtKind.CONTRADICTION -> R.string.forecast_doubt_contradiction
    ForecastDoubtKind.STALE -> R.string.forecast_doubt_stale
    ForecastDoubtKind.SCHEDULE_AMOUNT_UNKNOWN -> R.string.g080_forecast_schedule_amount_unknown
    ForecastDoubtKind.AMBIGUOUS_MATCH -> R.string.forecast_doubt_ambiguous
    ForecastDoubtKind.CARD_UNRELIABLE -> R.string.g080_forecast_card_incomplete
    ForecastDoubtKind.LOAN_UNRELIABLE -> R.string.forecast_doubt_loan
    ForecastDoubtKind.LOANS_ERROR -> R.string.forecast_doubt_loans_error
}, name.ifBlank { stringResource(R.string.forecast_loan) })

@StringRes
private fun CommitmentSource.label(): Int = when (this) {
    CommitmentSource.SCHEDULE -> R.string.forecast_source_schedule
    CommitmentSource.CARD_BILL -> R.string.forecast_source_card
    CommitmentSource.LOAN -> R.string.forecast_source_loan
    CommitmentSource.TRANSACTION -> R.string.forecast_source_transaction
}

/** Both entry points have the same recovery guidance. No bank credentials are needed for manual mode. */
@Composable
internal fun ForecastNoAccount() = ActuaSectionCard {
    Column(Modifier.fillMaxWidth().padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(stringResource(R.string.forecast_no_account), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.g080_forecast_add_account), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Badge(text: String, container: Color, content: Color) = Surface(shape = actuaPillShape(), color = container, contentColor = content) {
    Text(text, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = Spacing.sm, vertical = 2.dp))
}

@Composable
private fun StatusBadge(status: CommitmentStatus) = when (status) {
    CommitmentStatus.PLANNED -> Badge(stringResource(R.string.forecast_status_planned), MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
    CommitmentStatus.NEEDS_REVIEW -> Badge(stringResource(R.string.forecast_status_review), MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
    CommitmentStatus.PAID -> Badge(stringResource(R.string.forecast_status_paid), MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.success)
}

/** One commitment with what the user can do about it in its current state. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CommitmentCard(item: ForecastCommitment, forecast: DailyForecast, hideDecimals: Boolean, actions: ForecastActions, modifier: Modifier = Modifier) {
    var pickingDate by rememberSaveable(item.key) { mutableStateOf(false) }
    var pickingRow by rememberSaveable(item.key) { mutableStateOf(false) }
    ActuaSectionCard(modifier.testTag("commitment_" + item.key)) {
        Column(Modifier.fillMaxWidth().padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(item.title(), style = MaterialTheme.typography.bodyLarge)
                    Text(if (item.dateKnown) formatDate(item.dueDate) else stringResource(R.string.forecast_no_date),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.width(Spacing.sm))
                Text(if (item.amountKnown) formatMoneyCents(item.cents, hideDecimals) else stringResource(R.string.forecast_no_amount), style = AmountTypography.rowAmount)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                if (!item.dismissed) StatusBadge(item.status)
                Badge(stringResource(item.source.label()), MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurfaceVariant)
                if (!item.dismissed && item.isOpen && item.dateKnown && item.dueDate < forecast.today) Badge(stringResource(R.string.forecast_overdue), MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
            }
            when {
                item.dismissed -> TextButton(onClick = { actions.onOverride(item.key, ForecastOverride(item.dueDate.takeIf { item.moved })) }) { Text(stringResource(R.string.forecast_restore)) }
                item.status == CommitmentStatus.PAID -> Paid(item, hideDecimals, actions)
                else -> {
                    if (item.status == CommitmentStatus.NEEDS_REVIEW) {
                        if (item.singleExactSuggestion && item.isOutflow) Text(stringResource(R.string.g080_forecast_match_hint),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(stringResource(R.string.forecast_link_question), style = MaterialTheme.typography.bodyMedium)
                        item.candidates.forEach { row -> RowButton(row, hideDecimals) { actions.onLink(item.key, row.id) } }
                        TextButton(onClick = { actions.onLink(item.key, null) }) { Text(stringResource(R.string.forecast_link_none)) }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        // A transaction already in the ledger has its own editor for its date.
                        if (item.source != CommitmentSource.TRANSACTION) {
                            TextButton(onClick = { pickingDate = true }) { Text(stringResource(R.string.forecast_fix_date)) }
                            TextButton(onClick = { pickingRow = true }) { Text(stringResource(R.string.forecast_link)) }
                        }
                        TextButton(onClick = { actions.onOverride(item.key, ForecastOverride(item.dueDate.takeIf { item.moved }, dismissed = true)) }) { Text(stringResource(R.string.forecast_dismiss)) }
                        if (item.moved) TextButton(onClick = { actions.onOverride(item.key, ForecastOverride()) }) {
                            Text(if (item.originalDateKnown) stringResource(R.string.forecast_original_date, shortDate(item.originalDate))
                                else stringResource(R.string.g080_forecast_remove_date))
                        }
                        if (item.unlinked) TextButton(onClick = { actions.onForgetLink(item.key) }) { Text(stringResource(R.string.forecast_link_again)) }
                    }
                }
            }
        }
    }
    if (pickingDate) DueDateDialog(if (item.dateKnown) item.dueDate else forecast.today, onDismiss = { pickingDate = false }) { pickingDate = false; actions.onOverride(item.key, ForecastOverride(it)) }
    if (pickingRow) AlertDialog(
        onDismissRequest = { pickingRow = false },
        title = { Text(stringResource(R.string.forecast_link_title)) },
        text = {
            val rows = item.candidates + forecast.linkable(item).filter { it !in item.candidates }
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                if (rows.isEmpty()) Text(stringResource(R.string.forecast_link_empty))
                rows.forEach { row -> RowButton(row, hideDecimals) { pickingRow = false; actions.onLink(item.key, row.id) } }
            }
        },
        confirmButton = { TextButton(onClick = { pickingRow = false }) { Text(stringResource(R.string.common_cancel)) } },
    )
}

@Composable
private fun Paid(item: ForecastCommitment, hideDecimals: Boolean, actions: ForecastActions) {
    val row = item.matched ?: return Text(stringResource(R.string.forecast_paid_itself), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(row.line(hideDecimals), style = MaterialTheme.typography.bodyMedium)
    TextButton(onClick = { actions.onLink(item.key, null) }) { Text(stringResource(R.string.forecast_unlink)) }
    Text(stringResource(R.string.forecast_unlink_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun StatementRow.line(hideDecimals: Boolean): String =
    stringResource(R.string.forecast_paid_by, title.ifBlank { stringResource(R.string.forecast_unnamed) }, shortDate(date), formatMoneyCents(cents, hideDecimals))

@Composable
private fun RowButton(row: StatementRow, hideDecimals: Boolean, onClick: () -> Unit) =
    OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth().testTag("row_" + row.id)) { Text(row.line(hideDecimals)) }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DueDateDialog(date: LocalDate, onDismiss: () -> Unit, onPick: (LocalDate) -> Unit) {
    val picker = rememberDatePickerState(initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(enabled = picker.selectedDateMillis != null, onClick = {
                picker.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
            }) { Text(stringResource(R.string.fs_ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    ) { DatePicker(picker) }
}
