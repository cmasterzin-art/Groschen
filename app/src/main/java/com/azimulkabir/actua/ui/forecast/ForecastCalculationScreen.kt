package com.azimulkabir.actua.ui.forecast

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.forecast.DailyForecast
import com.azimulkabir.actua.data.forecast.ForecastDay
import com.azimulkabir.actua.ui.bankpanel.formatMoment
import com.azimulkabir.actua.ui.components.ActuaCardDivider
import com.azimulkabir.actua.ui.components.ActuaGroupLabel
import com.azimulkabir.actua.ui.components.ActuaScreenHeader
import com.azimulkabir.actua.ui.components.ActuaSectionCard
import com.azimulkabir.actua.ui.components.BalanceVisibility
import com.azimulkabir.actua.ui.components.CalculatorAmountSheet
import com.azimulkabir.actua.ui.components.Text
import com.azimulkabir.actua.ui.components.formatDate
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.navigation.floatingBarClearance
import com.azimulkabir.actua.ui.theme.AmountTypography
import com.azimulkabir.actua.ui.theme.Spacing

/** "Ver cálculo": every step from the balance to the amount per day, and the balance it leaves each day. */
@Composable
fun ForecastCalculationScreen(
    /** Null while there is no account to spend from. */
    forecast: DailyForecast?,
    hideDecimals: Boolean,
    actions: ForecastActions,
    onOpenCalendar: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    conventionalAmountEntry: Boolean = false,
) {
    var editingMargin by rememberSaveable { mutableStateOf(false) }
    Column(modifier.fillMaxSize()) {
        ActuaScreenHeader(title = stringResource(R.string.forecast_calculation_title), onBack = onBack)
        if (forecast == null) {
            ForecastNoAccount()
            return@Column
        }
        // Keep the temporary simulator while the row is scrolled off-screen, not in the saved budget.
        val weeklyDraft = remember(forecast, BalanceVisibility.hidden) { WeeklyPlanDraft() }
        LazyColumn(
            Modifier.fillMaxSize().testTag("forecastCalculation"),
            contentPadding = PaddingValues(bottom = floatingBarClearance() + Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            if (forecast.suspended) item(key = "doubts") { DoubtsCard(forecast, actions) }
            item(key = "steps") { Steps(forecast, hideDecimals) { editingMargin = true } }
            item(key = "calendar") {
                TextButton(onClick = onOpenCalendar, modifier = Modifier.padding(horizontal = Spacing.sm)) { Text(stringResource(R.string.forecast_open_calendar)) }
            }
            item(key = "weeklyPlan") { WeeklyPlanCard(forecast, hideDecimals, weeklyDraft) }
            item(key = "included") { Label(R.string.forecast_included) }
            if (forecast.openOutflows.isEmpty()) item(key = "none") { Note(stringResource(R.string.forecast_included_none)) }
            items(forecast.openOutflows, key = { it.key }) { CommitmentCard(it, forecast, hideDecimals, actions) }
            if (forecast.postponed.isNotEmpty()) {
                item(key = "postponed") { Label(R.string.forecast_postponed) }
                items(forecast.postponed, key = { it.key }) { CommitmentCard(it, forecast, hideDecimals, actions) }
            }
            if (forecast.dismissed.isNotEmpty()) {
                item(key = "dismissed") { Label(R.string.forecast_dismissed) }
                items(forecast.dismissed, key = { it.key }) { CommitmentCard(it, forecast, hideDecimals, actions) }
            }
            item(key = "table") {
                Column {
                    Label(R.string.forecast_table)
                    if (forecast.suspended) {
                        Note(stringResource(R.string.g080_forecast_wait))
                    } else {
                        Note(stringResource(if (forecast.calculation.dailyAllowanceCents > 0) R.string.forecast_table_note else R.string.forecast_table_note_still))
                        DailyTable(forecast, hideDecimals)
                    }
                }
            }
        }
    }
    if (editingMargin && forecast != null) MarginSheet(forecast.calculation.marginCents, conventionalAmountEntry, onDismiss = { editingMargin = false }, onSave = actions.onMargin)
}

/** Only the checkmark accepts a change. Back and taps outside discard the draft. */
@Composable
private fun MarginSheet(cents: Long, conventionalAmountEntry: Boolean, onDismiss: () -> Unit, onSave: (Long) -> Unit) {
    var typed by rememberSaveable { mutableLongStateOf(cents) }
    CalculatorAmountSheet(
        title = stringResource(R.string.forecast_step_margin), initialCents = typed, conventionalAmountEntry = conventionalAmountEntry,
        showDisplay = !BalanceVisibility.hidden, onDismiss = onDismiss, onApply = { typed = it },
        onDone = { if (typed != cents) onSave(maxOf(0, typed)) },
    )
}

@Composable
private fun Label(text: Int) = ActuaGroupLabel(stringResource(text), Modifier.padding(horizontal = Spacing.screenHorizontal))

@Composable
private fun Note(text: String) = Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.xs))

@Composable
internal fun DoubtsCard(forecast: DailyForecast, actions: ForecastActions) = Surface(
    Modifier.fillMaxWidth().padding(horizontal = Spacing.screenHorizontal).testTag("forecastDoubts"), shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.tertiaryContainer, contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
) {
    Column(Modifier.padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(stringResource(R.string.forecast_suspended), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.forecast_suspended_note), style = MaterialTheme.typography.bodySmall)
        forecast.doubts.forEach { doubt ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(doubt.text(), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = { actions.onResolve(doubt) }) { Text(stringResource(R.string.forecast_resolve), color = MaterialTheme.colorScheme.onTertiaryContainer) }
            }
        }
        forecast.updatedAt?.let { Text(stringResource(R.string.panel_bank_updated, formatMoment(it)), style = MaterialTheme.typography.bodySmall) }
    }
}

@Composable
private fun Steps(forecast: DailyForecast, hideDecimals: Boolean, onEditMargin: () -> Unit) {
    val calculation = forecast.calculation
    fun money(cents: Long) = formatMoneyCents(cents, hideDecimals)
    ActuaSectionCard {
        val allowance = forecast.dailyAllowanceCents
        if (allowance != null) {
            Surface(modifier = Modifier.fillMaxWidth().padding(Spacing.md), shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer) {
                Column(Modifier.fillMaxWidth().padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(stringResource(R.string.forecast_section), style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(R.string.forecast_per_day, formatAllowance(allowance, hideDecimals)),
                        style = AmountTypography.mediumHeroAmount)
                    Text(forecastPeriod(forecast) + " · " + stringResource(R.string.forecast_step_days, calculation.daysRemaining),
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        } else {
            Text(forecastPeriod(forecast), Modifier.padding(start = Spacing.lg, end = Spacing.lg, top = Spacing.lg), style = MaterialTheme.typography.titleSmall)
        }
        if (forecast.reservedCents != 0L) {
            Step(stringResource(R.string.forecast_step_accounts), money(forecast.accountsCents))
            Step(stringResource(R.string.forecast_step_reserved), money(-forecast.reservedCents))
        }
        Step(stringResource(R.string.forecast_step_available), money(forecast.availableCents))
        val outflows = forecast.openOutflows
        val partial = outflows.any { !it.amountKnown }
        Step(stringResource(if (partial) R.string.g080_forecast_known_costs else R.string.forecast_step_commitments),
            if (partial && outflows.none { it.amountKnown }) stringResource(R.string.forecast_no_amount) else money(-calculation.openOutflowCents))
        Row(Modifier.fillMaxWidth().clickable(onClickLabel = stringResource(R.string.forecast_margin_edit), onClick = onEditMargin)
            .padding(horizontal = Spacing.lg, vertical = Spacing.md).testTag("forecastMargin"), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.forecast_step_margin), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.forecast_margin_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(Spacing.sm))
            Text(money(-calculation.marginCents), style = AmountTypography.rowAmount)
        }
        ActuaCardDivider(inset = Spacing.lg)
        Step(stringResource(R.string.forecast_step_free),
            if (forecast.suspended) stringResource(R.string.g080_forecast_on_hold) else "= " + money(maxOf(0L, calculation.freeCents)),
            if (!forecast.suspended && calculation.freeCents < 0 && !BalanceVisibility.hidden) MaterialTheme.colorScheme.error else Color.Unspecified)
        calculation.firstRiskDate?.takeIf { !forecast.suspended && !BalanceVisibility.hidden }?.let { risk ->
            Text(stringResource(R.string.forecast_risk, formatDate(risk)) + "\n" + stringResource(R.string.forecast_shortfall, money(calculation.shortfallCents)),
                Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
        Text(stringResource(R.string.forecast_only_available), Modifier.padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.lg),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Step(label: String, value: String, color: Color = Color.Unspecified) =
    Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.md), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.width(Spacing.sm))
        Text(value, style = AmountTypography.rowAmount, color = color)
    }

/** One balance column, and a second one only when an income is expected. */
@Composable
private fun DailyTable(forecast: DailyForecast, hideDecimals: Boolean) = ActuaSectionCard {
    val calculation = forecast.calculation
    val income = calculation.expectedInflowCents > 0
    TableRow(stringResource(R.string.forecast_table_day), stringResource(if (income) R.string.forecast_table_without else R.string.forecast_table_balance),
        if (income) stringResource(R.string.forecast_table_with) else null, header = true)
    calculation.days.forEach { day -> DayRow(day, calculation.marginCents, income, hideDecimals) }
}

@Composable
private fun DayRow(day: ForecastDay, marginCents: Long, income: Boolean, hideDecimals: Boolean) {
    // The colour would tell a hidden balance apart.
    val risk = day.conservativeCents < marginCents && !BalanceVisibility.hidden
    TableRow(shortDate(day.date) + if (risk) " · " + stringResource(R.string.forecast_table_risk) else "", formatMoneyCents(day.conservativeCents, hideDecimals),
        if (income) formatMoneyCents(day.projectedCents, hideDecimals) else null, risk = risk)
}

@Composable
private fun TableRow(day: String, first: String, second: String?, header: Boolean = false, risk: Boolean = false) = Row(
    Modifier.fillMaxWidth().background(if (risk) MaterialTheme.colorScheme.errorContainer else Color.Transparent).padding(horizontal = Spacing.lg, vertical = Spacing.sm),
    verticalAlignment = Alignment.CenterVertically,
) {
    val style = if (header) MaterialTheme.typography.labelMedium else AmountTypography.rowAmount
    val color = if (risk) MaterialTheme.colorScheme.onErrorContainer else Color.Unspecified
    Text(day, Modifier.weight(1f), style = if (header) style else MaterialTheme.typography.bodyMedium, color = color)
    Text(first, Modifier.weight(1f), style = style, color = color, textAlign = TextAlign.End)
    second?.let { Text(it, Modifier.weight(1f), style = style, color = color, textAlign = TextAlign.End) }
}
