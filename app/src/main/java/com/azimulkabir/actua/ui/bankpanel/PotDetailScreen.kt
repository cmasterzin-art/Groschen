package com.azimulkabir.actua.ui.bankpanel

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.azimulkabir.actua.ui.components.BalanceVisibility
import com.azimulkabir.actua.R
import com.azimulkabir.actua.ui.components.SheetAction
import com.azimulkabir.actua.data.bank.institution.PotAmount
import com.azimulkabir.actua.data.bank.institution.PotAssignments
import com.azimulkabir.actua.data.bank.institution.PotSettings
import com.azimulkabir.actua.data.bank.institution.PotSource
import com.azimulkabir.actua.data.bank.institution.PotView
import com.azimulkabir.actua.ui.components.ActuaScreenHeader
import com.azimulkabir.actua.ui.navigation.floatingBarClearance
import com.azimulkabir.actua.ui.components.formatDate
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.theme.AmountTypography
import com.azimulkabir.actua.ui.theme.Spacing
import com.azimulkabir.actua.ui.theme.success
import java.time.LocalDate

const val POT_DETAIL_TAG = "pot_detail"

/** Movements shown at first and added by each "show more". */
private const val PAGE = 30

/** One cofrinho: what the bank says, what the statement adds, its goal and how it changed. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PotDetailScreen(
    pot: PotView,
    /** Cofrinhos of the same account that left the bank's list, for "it continues another". */
    gone: List<PotView>,
    today: LocalDate,
    hideDecimals: Boolean,
    actions: BankPanelActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    var editing by rememberSaveable { mutableStateOf(false) }
    var joining by rememberSaveable { mutableStateOf(false) }
    var shown by rememberSaveable { mutableIntStateOf(PAGE) }
    val name = pot.name.ifBlank { stringResource(pot.fallbackLabel()) }
    Column(modifier.fillMaxSize().testTag(POT_DETAIL_TAG)) {
        ActuaScreenHeader(title = name, onBack = onBack)
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = Spacing.screenHorizontal, end = Spacing.screenHorizontal, top = Spacing.sm, bottom = floatingBarClearance() + Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            item("balance") {
                PanelCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                        PotIcon(pot.settings)
                        Column(Modifier.weight(1f)) {
                            if (pot.amount == PotAmount.KNOWN) Text(formatMoneyCents(pot.balanceCents, hideDecimals), style = AmountTypography.mediumHeroAmount)
                            else Text(stringResource(pot.amount.label()), style = MaterialTheme.typography.titleMedium)
                            if (pot.institutionName.isNotBlank()) PanelNote(pot.institutionName)
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) { PotTags(pot) }
                    GoalLines(pot, hideDecimals)
                    pot.updatedAt?.let { PotDate(pot, it) }
                    pot.record?.missingSince?.let { PanelNote(stringResource(R.string.pot_missing, formatDate(it)), MaterialTheme.colorScheme.error) }
                    SheetAction(onClick = { editing = true }) { Text(stringResource(R.string.panel_pot_edit)) }
                }
            }
            item("figures") {
                PanelCard {
                    if (pot.source == PotSource.LOCAL && pot.settings.openingCents != 0L) MoneyLine(stringResource(R.string.panel_pot_opening), pot.settings.openingCents, hideDecimals)
                    MoneyLine(stringResource(R.string.cofrinhos_saved), pot.depositedCents, hideDecimals)
                    MoneyLine(stringResource(R.string.cofrinhos_withdrawn), pot.withdrawnCents, hideDecimals)
                    if (pot.source != PotSource.LOCAL) {
                        val label = stringResource(R.string.panel_kind_yield) + " · "
                        if (pot.source == PotSource.INVESTMENT) MoneyLine(label + stringResource(R.string.panel_yield_confirmed).lowercase(), pot.yield.confirmedCents, hideDecimals, color = MaterialTheme.colorScheme.success)
                        MoneyLine(label + stringResource(R.string.panel_yield_estimated).lowercase(), pot.yield.estimatedCents + pot.yieldFromBalance, hideDecimals)
                    }
                    if (pot.unexplainedCents != 0L) {
                        MoneyLine(stringResource(R.string.pot_unexplained), pot.unexplainedCents, hideDecimals, signed = true)
                        PanelNote(stringResource(R.string.pot_unexplained_note))
                    }
                    RateLine(pot)
                    pot.bankName?.takeIf { it != name }?.let { TextLine(stringResource(R.string.pot_bank_name), it) }
                    pot.record?.let { record ->
                        PanelNote(stringResource(R.string.pot_first_seen, formatDate(record.firstDay)))
                        val former = record.formerName
                        val changed = record.renamedOn
                        if (former != null && changed != null) PanelNote(stringResource(R.string.pot_renamed, former, formatDate(changed)))
                    }
                }
            }
            item("evolution") { EvolutionCard(hideDecimals) { pot.evolution(it, today) } }
            if (pot.counts && pot.balanceCents > 0) item("projection") {
                ProjectionCard(pot.balanceCents, hideDecimals, actions, pot.rate?.takeIf { it.indexer == "CDI" }?.indexerPercent)
            }
            item("movements") {
                PanelCard {
                    PanelTitle(stringResource(R.string.pot_movements))
                    if (pot.movements.isEmpty()) PanelNote(stringResource(R.string.pot_no_movements))
                    pot.movements.take(shown).forEach { row ->
                        // Out of the account is into the cofrinho.
                        MoneyLine(formatDate(row.date) + " · " + stringResource(if (row.amountCents < 0) R.string.panel_kind_application else R.string.panel_kind_redemption),
                            -row.amountCents, hideDecimals, signed = true)
                        if (pot.source != PotSource.INVESTMENT) SheetAction(onClick = { actions.onAssignRow(row.transactionId, PotAssignments.NOT_A_POT, row.text, false) }) {
                            Text(stringResource(R.string.panel_assign_not_pot))
                        }
                    }
                    if (pot.movements.size > shown) SheetAction(onClick = { shown += PAGE }) { Text(stringResource(R.string.panel_show_more)) }
                }
            }
            if (pot.source == PotSource.RESERVED) item("identity") {
                PanelCard {
                    if (pot.settings.continues != null) {
                        SheetAction(onClick = { actions.onSavePot(pot.settings.copy(continues = null)) }) { Text(stringResource(R.string.pot_continue_undo)) }
                    } else if (gone.isNotEmpty()) {
                        SheetAction(onClick = { joining = true }) { Text(stringResource(R.string.pot_continue)) }
                        PanelNote(stringResource(R.string.pot_continue_note))
                    }
                    SheetAction(onClick = { onBack(); actions.onSavePot(pot.settings.copy(notPot = true)) }) { Text(stringResource(R.string.pot_not_pot)) }
                    PanelNote(stringResource(R.string.pot_other_reserves_note))
                }
            }
        }
    }
    if (editing) PotDialog(pot.settings, name, onDismiss = { editing = false }, onSave = { editing = false; actions.onSavePot(it) },
        onDelete = if (pot.source == PotSource.LOCAL) ({ editing = false; onBack(); actions.onDeletePot(pot.key) }) else null)
    if (joining) AlertDialog(
        onDismissRequest = { joining = false },
        title = { Text(stringResource(R.string.pot_continue)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                gone.forEach { old ->
                    SheetAction(onClick = {
                        joining = false
                        actions.onSavePot(pot.settings.continuing(old))
                    }) { Text(old.name.ifBlank { stringResource(old.fallbackLabel()) } + " · " +
                        if (old.amount == PotAmount.KNOWN) formatMoneyCents(old.balanceCents, hideDecimals) else stringResource(old.amount.label())) }
                }
            }
        },
        confirmButton = { TextButton(onClick = { joining = false }) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** This cofrinho as the continuation of [old]: what the user had set there comes along unless set here too. */
internal fun PotSettings.continuing(old: PotView): PotSettings = copy(
    continues = old.key, name = name ?: old.settings.name, icon = icon ?: old.settings.icon, color = if (color != 0) color else old.settings.color,
    goalCents = goalCents ?: old.settings.goalCents, remembered = (remembered + old.settings.remembered).distinct(), order = order ?: old.settings.order,
)

@Composable
internal fun PotTags(pot: PotView) {
    Tag(stringResource(pot.source.label()), warn = pot.source == PotSource.LOCAL)
    pot.rateText()?.let { Tag(it) }
    if (pot.missing) Tag(stringResource(R.string.pot_missing_title), warn = true)
}

@Composable
internal fun GoalLines(pot: PotView, hideDecimals: Boolean, remaining: Boolean = true) {
    val goal = pot.goalCents ?: return
    if (!pot.counts || goal <= 0) {
        MoneyLine(stringResource(R.string.panel_pot_goal), goal.takeIf { it > 0 }, hideDecimals)
        if (remaining) MoneyLine(stringResource(R.string.panel_goal_remaining), null, hideDecimals)
        return
    }
    if (BalanceVisibility.hidden) {
        // A percentage, including TalkBack's progress range, can give away a balance even with masked amounts.
        MoneyLine(stringResource(R.string.panel_pot_goal), goal, hideDecimals)
        if (remaining) MoneyLine(stringResource(R.string.panel_goal_remaining), pot.remainingCents, hideDecimals)
        return
    }
    val percent = pot.goalPercent ?: return
    val text = stringResource(R.string.panel_goal_progress, percent, formatMoneyCents(goal, hideDecimals))
    LinearProgressIndicator(progress = { percent / 100f }, modifier = Modifier.fillMaxWidth().semantics { contentDescription = text })
    PanelNote(text)
    if (remaining) MoneyLine(stringResource(R.string.panel_goal_remaining), pot.remainingCents, hideDecimals)
}

@Composable
private fun PotDate(pot: PotView, at: Long) = PanelNote(
    if (pot.source == PotSource.LOCAL) stringResource(R.string.panel_pot_last_movement, formatDate(java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneOffset.UTC).toLocalDate()))
    else stringResource(R.string.panel_bank_updated, formatMoment(at)),
)

/** What the bank pays on this cofrinho, e.g. "105% CDI"; null when it does not say. */
internal fun PotView.rateText(): String? = rate?.let { rate ->
    val indexed = rate.indexerPercent?.takeIf { it > 0 }?.let { percent -> rate.indexer?.let { "${plainPercent(percent)}% $it" } }
    val fixed = rate.fixedPercent?.takeIf { it > 0 }?.let { "${plainPercent(it)}%" }
    listOfNotNull(indexed, fixed).joinToString(" + ").ifEmpty { null }
}

@Composable
private fun RateLine(pot: PotView) {
    TextLine(stringResource(R.string.panel_pot_rate), pot.rateText() ?: return)
}

internal fun PotAmount.label(): Int = if (this == PotAmount.OTHER_CURRENCY) R.string.pot_amount_currency else R.string.pot_amount_missing
