package com.azimulkabir.actua.ui.forecast

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.forecast.DailyForecast
import com.azimulkabir.actua.data.forecast.PlanBlock
import com.azimulkabir.actua.data.forecast.PlanHorizon
import com.azimulkabir.actua.data.forecast.PurchaseState
import com.azimulkabir.actua.data.forecast.WeeklyPlan
import com.azimulkabir.actua.ui.components.ActuaSectionCard
import com.azimulkabir.actua.ui.components.BalanceVisibility
import com.azimulkabir.actua.ui.components.CurrencyDisplay
import com.azimulkabir.actua.ui.components.DateDisplay
import com.azimulkabir.actua.ui.components.Text
import com.azimulkabir.actua.ui.components.formatDate
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.components.parseInputCents
import com.azimulkabir.actua.ui.theme.AmountTypography
import com.azimulkabir.actua.ui.theme.Spacing
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** This state is screen-local. A preview is never a transaction or persisted preference. */
internal class WeeklyPlanDraft {
    var expanded by mutableStateOf(false)
    var horizon by mutableStateOf(PlanHorizon.WEEK)
    var input by mutableStateOf("")
    var date by mutableStateOf<LocalDate?>(null)

    fun clearPurchase() {
        input = ""
        date = null
    }
}

/** An ungrouped monetary value, not keypad digits or a floating-point approximation. */
internal fun weeklyInputCents(raw: String, decimalPlaces: Int): Long? {
    val value = raw.trim()
    if (value.isEmpty() || value.length > 22) return null
    val canonical = buildString {
        for (c in value) when {
            c.isDigit() -> append(c.digitToInt())
            c == '.' || c == ',' || c == '٫' -> append('.')
            else -> return null
        }
    }
    val parts = canonical.split('.')
    if (parts.size > 2 || parts.all { it.isEmpty() }) return null
    if (parts.size == 2 && (parts[1].isEmpty() || parts[1].length > decimalPlaces.coerceIn(0, 2))) return null
    return parseInputCents(canonical)?.takeIf { it > 0 }
}

@Composable
internal fun WeeklyPlanCard(forecast: DailyForecast, hideDecimals: Boolean, draft: WeeklyPlanDraft) {
    ActuaSectionCard(modifier = Modifier.testTag("weeklyPlan")) {
        Column(Modifier.fillMaxWidth().padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text(stringResource(R.string.g090_weekly_title), style = MaterialTheme.typography.titleMedium)
            if (BalanceVisibility.hidden) {
                // Do not leave an editable price, dated income, status/colour or balance in the semantics tree.
                Text(stringResource(R.string.g090_weekly_hidden), Modifier.testTag("weeklyHidden"))
                return@Column
            }
            val plan = remember(forecast, draft.horizon) { WeeklyPlan.build(forecast, draft.horizon) }
            val safe = plan.safeToSpendCents
            if (plan.blockedReason != null || safe == null) {
                Text(stringResource(if (plan.blockedReason == PlanBlock.UNRESOLVED) R.string.g090_weekly_unresolved
                    else R.string.g090_weekly_unavailable), Modifier.testTag("weeklyUnavailable"))
                return@Column
            }
            Text(stringResource(R.string.g090_weekly_limit, weeklyPlanDate(plan.start), weeklyPlanDate(plan.endInclusive)),
                style = MaterialTheme.typography.bodyMedium)
            Text(weeklyDisplayAmount(safe, hideDecimals), Modifier.testTag("weeklySafe"), style = AmountTypography.headlineAmount)
            TextButton(onClick = { draft.expanded = !draft.expanded }, modifier = Modifier.testTag("weeklyExpand")) {
                Text(stringResource(if (draft.expanded) R.string.g090_weekly_collapse else R.string.g090_weekly_expand))
            }
            if (!draft.expanded) return@Column
            val income = plan.nextIncome
            if (income != null) {
                Text(stringResource(R.string.g090_weekly_income, weeklyPlanDate(income.dueDate), formatMoneyCents(income.cents, hideDecimals)))
                TextButton(onClick = {
                    draft.horizon = if (draft.horizon == PlanHorizon.WEEK) PlanHorizon.NEXT_INCOME else PlanHorizon.WEEK
                    draft.date = null
                }, modifier = Modifier.testTag("weeklyHorizon")) {
                    Text(stringResource(if (draft.horizon == PlanHorizon.WEEK) R.string.g090_weekly_until_income else R.string.g090_weekly_week))
                }
            } else {
                Text(stringResource(R.string.g090_weekly_no_income))
            }
            Text(stringResource(R.string.g090_weekly_basis), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            PurchasePreview(plan, draft, hideDecimals)
        }
    }
}

/** Use the in-app locale for the default date style while honoring an explicitly chosen budget format. */
@Composable
private fun weeklyPlanDate(date: LocalDate): String {
    val locale = LocalConfiguration.current.locales[0]
    val format = DateDisplay.format
    return remember(date, format, locale) {
        if (format == "System default") date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
        else formatDate(date)
    }
}

@Composable
private fun PurchasePreview(plan: WeeklyPlan, draft: WeeklyPlanDraft, hideDecimals: Boolean) {
    val focus = LocalFocusManager.current
    val currency = CurrencyDisplay.code
    val amount = remember(draft.input, CurrencyDisplay.decimalPlaces) { weeklyInputCents(draft.input, CurrencyDisplay.decimalPlaces) }
    val date = draft.date?.takeIf { it in plan.start..plan.endInclusive } ?: plan.start
    val result = remember(plan, date, amount) { amount?.let { plan.simulatePurchase(date, it) } }
    val invalid = draft.input.isNotEmpty() && amount == null
    Text(stringResource(R.string.g090_weekly_what_if), style = MaterialTheme.typography.titleSmall)
    Text(stringResource(R.string.g090_weekly_preview), style = MaterialTheme.typography.bodySmall)
    OutlinedTextField(
        value = draft.input, onValueChange = { if (it.length <= 40) draft.input = it },
        label = { Text(stringResource(R.string.g090_weekly_amount, currency)) }, singleLine = true,
        isError = invalid, modifier = Modifier.fillMaxWidth().testTag("weeklyPrice"),
        keyboardOptions = KeyboardOptions(keyboardType = if (CurrencyDisplay.decimalPlaces == 0) KeyboardType.Number else KeyboardType.Decimal,
            imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
    )
    if (invalid) Text(stringResource(R.string.g090_weekly_invalid), color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("weeklyInvalid"))
    if (draft.input.isEmpty()) return
    var choosingDate by remember(plan) { mutableStateOf(false) }
    Box {
        TextButton(onClick = { focus.clearFocus(); choosingDate = true }, modifier = Modifier.testTag("weeklyDate")) {
            Text(stringResource(R.string.g090_weekly_purchase_date, weeklyPlanDate(date)))
        }
        DropdownMenu(expanded = choosingDate, onDismissRequest = { choosingDate = false }) {
            plan.days.forEach { day ->
                DropdownMenuItem(text = { Text(weeklyPlanDate(day.date)) }, onClick = { draft.date = day.date; choosingDate = false })
            }
        }
    }
    if (result != null) {
        val status = when (result.state) {
            PurchaseState.FITS -> R.string.g090_weekly_fits
            PurchaseState.OVER_PERIOD_ALLOWANCE -> R.string.g090_weekly_over
            PurchaseState.MONTHLY_SHORTFALL -> R.string.g090_weekly_short
            PurchaseState.UNAVAILABLE, PurchaseState.INVALID_AMOUNT, PurchaseState.OUTSIDE_PERIOD -> R.string.g090_weekly_unavailable
        }
        Text(stringResource(status), Modifier.testTag("weeklyStatus"), style = MaterialTheme.typography.titleSmall)
        val before = plan.safeToSpendCents
        val after = result.periodRemainingCents
        if (before != null && after != null) {
            Compare(R.string.g090_weekly_left, before, after, hideDecimals, "weeklyLeft")
            val beforeDay = plan.days.find { it.date == date }
            val afterDay = result.days.find { it.date == date }
            if (beforeDay != null && afterDay != null) Compare(R.string.g090_weekly_end_day,
                beforeDay.balanceCents, afterDay.balanceCents, hideDecimals, "weeklyDay")
            val beforeShort = plan.monthlyShortfallCents
            val afterShort = result.monthlyShortfallCents
            if (beforeShort != null && afterShort != null && (beforeShort > 0 || afterShort > 0)) {
                Compare(R.string.g090_weekly_month_gap, beforeShort, afterShort, hideDecimals, "weeklyGap")
            }
        }
    }
    TextButton(onClick = { draft.clearPurchase(); focus.clearFocus() }, modifier = Modifier.testTag("weeklyClear")) {
        Text(stringResource(R.string.g090_weekly_clear))
    }
}

@Composable
private fun Compare(label: Int, before: Long, after: Long, hideDecimals: Boolean, tag: String) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(stringResource(label), style = MaterialTheme.typography.labelLarge)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val stacked = maxWidth < 290.dp || LocalDensity.current.fontScale > 1.35f
            if (stacked) Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                ComparisonValue(R.string.g090_weekly_before, before, hideDecimals, tag + "Before")
                ComparisonValue(R.string.g090_weekly_after, after, hideDecimals, tag + "After")
            } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                ComparisonValue(R.string.g090_weekly_before, before, hideDecimals, tag + "Before", Modifier.weight(1f))
                ComparisonValue(R.string.g090_weekly_after, after, hideDecimals, tag + "After", Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ComparisonValue(label: Int, cents: Long, hideDecimals: Boolean, tag: String, modifier: Modifier = Modifier) {
    Text(stringResource(label, weeklyDisplayAmount(cents, hideDecimals)), modifier.testTag(tag), style = MaterialTheme.typography.bodyMedium)
}

// For whole-unit displays never round a spending limit up, nor turn a small deficit into zero.
// The inequality also avoids suggesting that an approximate before and after are identical.
internal fun weeklyDisplayAmount(cents: Long, hideDecimals: Boolean): String {
    if (BalanceVisibility.hidden || (!hideDecimals && CurrencyDisplay.decimalPlaces > 0) || cents % 100L == 0L) {
        return formatMoneyCents(cents, hideDecimals)
    }
    val truncated = cents - cents % 100L
    val bound = formatMoneyCents(truncated, true)
    return if (cents < 0) "< $bound" else "> $bound"
}
