package com.azimulkabir.actua.ui.cofrinhos

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.ui.res.stringResource
import com.azimulkabir.actua.R
import com.azimulkabir.actua.ui.components.SheetAction
import com.azimulkabir.actua.ui.components.HeroSlab
import com.azimulkabir.actua.ui.components.HeroFigure
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.foundation.layout.Box
import com.azimulkabir.actua.data.bank.institution.PotSettings
import com.azimulkabir.actua.data.bank.institution.PotSort
import com.azimulkabir.actua.data.bank.institution.PotSource
import com.azimulkabir.actua.data.bank.institution.PotsOverview
import com.azimulkabir.actua.ui.bankpanel.EvolutionCard
import com.azimulkabir.actua.ui.bankpanel.MoneyLine
import com.azimulkabir.actua.ui.bankpanel.PanelCard
import com.azimulkabir.actua.ui.bankpanel.PanelNote
import com.azimulkabir.actua.ui.bankpanel.PanelTitle
import com.azimulkabir.actua.ui.bankpanel.PotCard
import com.azimulkabir.actua.ui.bankpanel.localPercent
import com.azimulkabir.actua.ui.components.BalanceVisibility
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.theme.success

private fun PotSort.label(): Int = when (this) {
    PotSort.NAME -> R.string.pot_sort_name
    PotSort.BALANCE_HIGH -> R.string.pot_sort_high
    PotSort.BALANCE_LOW -> R.string.pot_sort_low
    PotSort.GOAL -> R.string.pot_sort_goal
    PotSort.LAST_MOVEMENT -> R.string.pot_sort_last
    PotSort.CUSTOM -> R.string.pot_sort_custom
}

/** The cofrinhos of every bank: the totals, how they changed, and each one a tap away. */
internal fun LazyListScope.potsOverview(
    overview: PotsOverview, sort: PotSort, hideDecimals: Boolean, onSort: (PotSort) -> Unit, onReorder: (List<PotSettings>) -> Unit, onOpenPot: (String) -> Unit,
) {
    val pots = overviewPotOrder(sort, overview.pots)
    val totalState = reportedPotState(pots)
    val statementOnly = pots.isNotEmpty() && pots.all { it.source == PotSource.LOCAL && it.counts }
    item("pots-summary") {
        HeroSlab {
            if (statementOnly) {
                HeroFigure(stringResource(R.string.panel_pots_statement_total), formatMoneyCents(overview.statementCents, hideDecimals))
                Text(stringResource(R.string.panel_pots_statement_note), style = MaterialTheme.typography.bodyMedium)
            } else {
                HeroFigure(
                    stringResource(if (totalState == ReportedPotState.PARTIAL) R.string.g080_ac_partial_total else R.string.g080_ac_bank_total),
                    if (totalState == ReportedPotState.NOT_REPORTED) stringResource(R.string.panel_state_not_reported)
                    else formatMoneyCents(overview.listedCents, hideDecimals),
                )
            }
            Text(stringResource(R.string.pot_count, overview.pots.size), style = MaterialTheme.typography.bodyMedium)
            if (overview.unknown > 0) Text(stringResource(R.string.worth_missing, overview.unknown), style = MaterialTheme.typography.bodyMedium)
            overview.goals?.let { (saved, wanted) -> Text(stringResource(R.string.g080_ac_goals_known, formatMoneyCents(saved, hideDecimals), formatMoneyCents(wanted, hideDecimals)), style = MaterialTheme.typography.bodyMedium) }
        }
    }
    if (pots.size > 1) item("pots-sort") { SortMenu(sort, onSort) }
    pots.forEachIndexed { index, pot ->
        item("overview-" + pot.key) {
            val hidden = BalanceVisibility.hidden
            PotCard(pot, hideDecimals, note = if (hidden) null else overview.share(pot)?.takeIf { it > 0 }?.let { stringResource(R.string.pot_share, localPercent(java.math.BigDecimal.valueOf(it.toLong(), 1))) }, extra = {
                if (sort == PotSort.CUSTOM) Row {
                    fun swap(other: Int) = onReorder(pots.toMutableList().apply { add(other, removeAt(index)) }.mapIndexed { place, one -> one.settings.copy(order = place) })
                    IconButton(onClick = { swap(index - 1) }, enabled = index > 0) { Icon(Icons.Outlined.ArrowUpward, stringResource(R.string.pot_move_up, com.azimulkabir.actua.util.PrivacyText.mask(pot.name))) }
                    IconButton(onClick = { swap(index + 1) }, enabled = index < pots.lastIndex) { Icon(Icons.Outlined.ArrowDownward, stringResource(R.string.pot_move_down, com.azimulkabir.actua.util.PrivacyText.mask(pot.name))) }
                }
            }) { onOpenPot(pot.key) }
        }
    }
    if (pots.isNotEmpty()) item("pots-month") {
        PanelCard {
            PanelTitle(stringResource(R.string.panel_this_month))
            val earned = overview.monthYield
            if (overview.monthInCents == 0L && overview.monthOutCents == 0L && earned.confirmedCents == 0L && earned.estimatedCents == 0L) {
                PanelNote(stringResource(R.string.g080_ac_no_month_activity))
            } else {
                MoneyLine(stringResource(R.string.pot_month_in), overview.monthInCents, hideDecimals)
                MoneyLine(stringResource(R.string.pot_month_out), overview.monthOutCents, hideDecimals)
                if (earned.confirmedCents != 0L) MoneyLine(stringResource(R.string.panel_yield_month) + " · " + stringResource(R.string.panel_yield_confirmed).lowercase(), earned.confirmedCents, hideDecimals, color = MaterialTheme.colorScheme.success)
                if (earned.estimatedCents != 0L) MoneyLine(stringResource(R.string.panel_yield_month) + " · " + stringResource(R.string.panel_yield_estimated).lowercase(), earned.estimatedCents, hideDecimals)
            }
            if (!statementOnly && overview.pots.any { it.source == PotSource.LOCAL }) {
                MoneyLine(stringResource(R.string.panel_pots_statement_total), overview.statementCents, hideDecimals)
                PanelNote(stringResource(R.string.panel_pots_statement_note))
            }
        }
    }
    if (overview.pots.any { it.history.isNotEmpty() }) item("pots-evolution") { EvolutionCard(hideDecimals) { overview.evolution(it) } }
    if (overview.gone.isNotEmpty()) {
        item("overview-gone") { PanelTitle(stringResource(R.string.pot_missing_title)) }
        overview.gone.forEach { pot -> item("gone-" + pot.key) { PotCard(pot, hideDecimals) { onOpenPot(pot.key) } } }
    }
}

/** The order in force, and the others behind it: six chips in a row hid half of themselves. */
@Composable
private fun SortMenu(sort: PotSort, onSort: (PotSort) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        SheetAction(onClick = { open = true }) {
            Text(stringResource(R.string.pot_sorted_by, stringResource(sort.label())))
            Icon(Icons.Outlined.ExpandMore, contentDescription = null)
        }
        DropdownMenu(open, onDismissRequest = { open = false }) {
            PotSort.entries.forEach { DropdownMenuItem(text = { Text(stringResource(it.label())) }, onClick = { open = false; onSort(it) }) }
        }
    }
}
