package com.azimulkabir.actua.ui.bankpanel

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.ui.components.BalanceVisibility
import com.azimulkabir.actua.R
import com.azimulkabir.actua.ui.components.SheetAction
import com.azimulkabir.actua.data.bank.institution.BankPanel
import com.azimulkabir.actua.data.bank.institution.CdiRate
import com.azimulkabir.actua.data.bank.institution.ProjectionInput
import com.azimulkabir.actua.data.bank.institution.YieldAmount
import com.azimulkabir.actua.data.bank.institution.YieldProjection
import com.azimulkabir.actua.ui.components.formatDate
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.theme.Spacing
import com.azimulkabir.actua.ui.theme.success
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.YearMonth

internal data class MonthBar(val month: YearMonth, val solidCents: Long, val lightCents: Long)

/**
 * One bar per month, from the same zero. The first and last months and the highest value are written
 * out, and every bar reads its month and value to a screen reader.
 */
@Composable
internal fun MonthBars(bars: List<MonthBar>, hideDecimals: Boolean) {
    if (bars.isEmpty() || BalanceVisibility.hidden) return
    val top = bars.maxOf { it.solidCents + it.lightCents }.coerceAtLeast(1)
    val solid = MaterialTheme.colorScheme.primary
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        PanelNote(formatMoneyCents(top, hideDecimals))
        Row(Modifier.fillMaxWidth().height(96.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
            bars.forEach { bar ->
                val text = formatMonth(bar.month) + ": " + formatMoneyCents(bar.solidCents + bar.lightCents, hideDecimals)
                Column(Modifier.weight(1f).fillMaxHeight().semantics { contentDescription = text }, verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.CenterHorizontally) {
                    val shape = RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)
                    if (bar.lightCents > 0) Box(Modifier.fillMaxWidth(0.7f).height((96f * bar.lightCents / top).coerceAtLeast(1f).dp).clip(shape).background(solid.copy(alpha = 0.35f)))
                    if (bar.solidCents > 0) Box(Modifier.fillMaxWidth(0.7f).height((96f * bar.solidCents / top).coerceAtLeast(1f).dp).clip(if (bar.lightCents > 0) RoundedCornerShape(0.dp) else shape).background(solid))
                }
            }
        }
        Row(Modifier.fillMaxWidth()) {
            PanelNote(formatMonth(bars.first().month))
            Box(Modifier.weight(1f))
            if (bars.size > 1) PanelNote(formatMonth(bars.last().month))
        }
    }
}

@Composable
private fun LegendItem(text: String, light: Boolean) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
    Box(Modifier.size(10.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = if (light) 0.35f else 1f)))
    PanelNote(text)
}

internal fun LazyListScope.yields(panel: BankPanel, hideDecimals: Boolean, actions: BankPanelActions) {
    val yields = panel.yields
    item("yield-periods") {
        PanelCard {
            PanelTitle(stringResource(R.string.panel_yield_title))
            if (yields.byAccount.isEmpty()) {
                PanelNote(stringResource(R.string.g080_bankpanel_no_yield))
                return@PanelCard
            }
            YieldPeriod(stringResource(R.string.panel_yield_today), yields.today, hideDecimals)
            YieldPeriod(stringResource(R.string.panel_yield_week), yields.lastSevenDays, hideDecimals)
            YieldPeriod(stringResource(R.string.panel_yield_month), yields.month, hideDecimals)
            YieldPeriod(stringResource(R.string.panel_yield_previous), yields.previousMonth, hideDecimals)
            YieldPeriod(stringResource(R.string.panel_yield_year), yields.year, hideDecimals)
            YieldPeriod(stringResource(R.string.panel_yield_all), yields.all, hideDecimals, bold = true)
            PanelNote(stringResource(R.string.panel_yield_note))
        }
    }
    if (yields.all.totalCents > 0) {
        item("yield-origin") {
            PanelCard {
                MoneyLine(stringResource(R.string.panel_yield_confirmed), yields.all.confirmedCents, hideDecimals, color = MaterialTheme.colorScheme.success)
                MoneyLine(stringResource(R.string.panel_yield_estimated), yields.all.estimatedCents, hideDecimals)
                PanelNote(stringResource(R.string.panel_yield_estimated_note))
                MonthBars(yields.byMonth.map { (month, amount) -> MonthBar(month, amount.confirmedCents, amount.estimatedCents) }, hideDecimals)
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    LegendItem(stringResource(R.string.panel_yield_confirmed), light = false)
                    LegendItem(stringResource(R.string.panel_yield_estimated), light = true)
                }
            }
        }
        item("yield-accounts") {
            PanelCard {
                PanelTitle(stringResource(R.string.panel_yield_by_account))
                val names = panel.accounts.associate { it.id to it.name } + panel.pots.filter { it.source == com.azimulkabir.actua.data.bank.institution.PotSource.INVESTMENT }.associate { it.accountId.orEmpty() to it.name }
                yields.byAccount.forEach { (id, amount) -> MoneyLine(names[id].orEmpty(), amount.totalCents, hideDecimals) }
            }
        }
    }
    panel.confirmedEarningCents?.takeIf { it > 0L }?.let { cents -> item("projection") { ProjectionCard(cents, hideDecimals, actions) } }
}

@Composable
private fun YieldPeriod(label: String, amount: YieldAmount, hideDecimals: Boolean, bold: Boolean = false) {
    // The origin is said beside every figure that is not fully confirmed.
    val origin = when {
        amount.estimatedCents == 0L -> ""
        amount.confirmedCents == 0L -> " · " + stringResource(R.string.panel_yield_estimated)
        else -> " · " + stringResource(R.string.panel_yield_part_estimated)
    }
    MoneyLine(label + origin, amount.totalCents, hideDecimals, bold = bold, color = MaterialTheme.colorScheme.success)
}

/** A simulation from the CDI. It never reaches the budget. */
@Composable
internal fun ProjectionCard(principal: Long, hideDecimals: Boolean, actions: BankPanelActions, bankPercent: Double? = null) {
    val scope = rememberCoroutineScope()
    var cdi by remember { mutableStateOf<CdiRate?>(null) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var percent by rememberSaveable { mutableStateOf(bankPercent?.let(::plainPercent).orEmpty()) }
    var days by rememberSaveable { mutableStateOf("21") }
    PanelCard {
        PanelTitle(stringResource(R.string.panel_projection_title))
        Tag(stringResource(R.string.panel_projection_tag), warn = true)
        PanelNote(stringResource(R.string.panel_projection_note))
        MoneyLine(stringResource(R.string.panel_projection_principal), principal, hideDecimals)
        OutlinedTextField(percent, { percent = it }, label = { Text(stringResource(R.string.panel_projection_percent)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(days, { days = it }, label = { Text(stringResource(R.string.panel_projection_days)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        val rate = cdi
        if (rate == null) SheetAction(enabled = !loading, onClick = {
            loading = true; failed = false
            scope.launch { cdi = actions.fetchCdi(); failed = cdi == null; loading = false }
        }) { Text(stringResource(if (loading) R.string.panel_projection_loading else R.string.panel_projection_fetch)) }
        if (failed) PanelNote(stringResource(R.string.panel_projection_failed), MaterialTheme.colorScheme.error)
        val share = percent.trim().replace(',', '.').toBigDecimalOrNull()?.takeIf { it.signum() > 0 && it <= BigDecimal(1000) }
        val businessDays = days.trim().toIntOrNull()?.takeIf { it in 1..2520 }
        if (rate != null) {
            PanelNote(stringResource(R.string.panel_projection_rate, formatDate(rate.day), localPercent(rate.dailyPercent),
                localPercent(YieldProjection.annualPercent(rate.dailyPercent))))
            if (share == null || businessDays == null) PanelNote(stringResource(R.string.panel_projection_fill)) else {
                val result = YieldProjection.project(ProjectionInput(principal, share, rate.dailyPercent, businessDays))
                MoneyLine(stringResource(R.string.panel_projection_gross), result.grossCents, hideDecimals)
                MoneyLine(stringResource(R.string.panel_projection_tax, localPercent(result.taxPercent)), result.taxCents, hideDecimals)
                MoneyLine(stringResource(R.string.panel_projection_net), result.netCents, hideDecimals, bold = true)
                PanelNote(stringResource(R.string.panel_projection_premises))
            }
        }
    }
}
