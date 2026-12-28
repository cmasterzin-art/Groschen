package com.azimulkabir.actua.ui.bankpanel

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.FlightTakeoff
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalHospital
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.R
import com.azimulkabir.actua.ui.components.SheetAction
import com.azimulkabir.actua.data.bank.institution.PotAmount
import com.azimulkabir.actua.data.bank.institution.BankPanel
import com.azimulkabir.actua.data.bank.institution.PanelAccount
import com.azimulkabir.actua.data.bank.institution.PotAssignments
import com.azimulkabir.actua.data.bank.institution.PotMovement
import com.azimulkabir.actua.data.bank.institution.PotRules
import com.azimulkabir.actua.data.bank.institution.PotSettings
import com.azimulkabir.actua.data.bank.institution.DataState
import com.azimulkabir.actua.data.bank.institution.PotSource
import com.azimulkabir.actua.data.bank.institution.PotView
import com.azimulkabir.actua.data.bank.institution.SnapshotKind
import com.azimulkabir.actua.ui.cofrinhos.keywordsFromText
import com.azimulkabir.actua.ui.cofrinhos.keywordsToText
import com.azimulkabir.actua.ui.components.PastedAmount
import com.azimulkabir.actua.ui.components.formatDate
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.theme.AmountTypography
import com.azimulkabir.actua.ui.theme.Spacing
import com.azimulkabir.actua.ui.theme.success
import java.util.UUID

private val POT_ICONS: Map<String, Pair<ImageVector, Int>> = mapOf(
    "savings" to (Icons.Outlined.Savings to R.string.panel_icon_savings), "travel" to (Icons.Outlined.FlightTakeoff to R.string.panel_icon_travel),
    "home" to (Icons.Outlined.Home to R.string.panel_icon_home), "car" to (Icons.Outlined.DirectionsCar to R.string.panel_icon_car),
    "health" to (Icons.Outlined.LocalHospital to R.string.panel_icon_health), "school" to (Icons.Outlined.School to R.string.panel_icon_school),
    "gift" to (Icons.Outlined.CardGiftcard to R.string.panel_icon_gift), "emergency" to (Icons.Outlined.Shield to R.string.panel_icon_emergency),
)

/** Middle tones that stay readable on the light and the dark surface. */
private val POT_COLORS = listOf(0xFF3A8A68, 0xFFBD7A45, 0xFF5588BD, 0xFF966FC2, 0xFFCB645D, 0xFF8F8D3A).map { Color(it) }

@Composable
internal fun PotIcon(settings: PotSettings) {
    val color = POT_COLORS[settings.color]
    Box(Modifier.size(40.dp).clip(CircleShape).background(color.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
        Icon((POT_ICONS[settings.icon] ?: POT_ICONS.getValue("savings")).first, contentDescription = null, tint = color)
    }
}

internal fun LazyListScope.pots(panel: BankPanel, rules: PanelPotRules, hideDecimals: Boolean, actions: BankPanelActions, onOpenPot: (String) -> Unit) {
    val banks = panel.accounts.filter { it.kind == SnapshotKind.BANK }
    item("pots-total") {
        PanelCard {
            if (panel.state == DataState.CONSENT_EXPIRED || panel.state == DataState.STALE || panel.state == DataState.ERROR) {
                PanelNote(stringResource(panel.state.label()))
            }
            val listed = listedFundGroups(panel.pots)
            if (listed.isEmpty()) {
                PanelNote(stringResource(if (panel.institution.fundsTabLabel() == R.string.panel_tab_pots)
                    R.string.panel_pots_not_listed else R.string.panel_products_not_returned))
            }
            listed.forEach { group -> MoneyLine(stringResource(group.label), group.total, hideDecimals, bold = true) }
            if (panel.pots.any { it.source == PotSource.LOCAL }) {
                MoneyLine(stringResource(R.string.panel_pots_statement_total), panel.statementPotsCents, hideDecimals)
                PanelNote(stringResource(R.string.panel_pots_statement_note))
            }
        }
    }
    item("suggestions") { SuggestionsCard(panel, hideDecimals, actions) }
    panel.pots.filterNot { it.missing }.forEach { pot -> item("pot-" + pot.key) { PotCard(pot, hideDecimals) { onOpenPot(pot.key) } } }
    // A suggested row is already above, waiting for its answer.
    panel.unassigned.filter { it.transactionId !in panel.suggestions }.takeIf { it.isNotEmpty() }?.let { rows -> item("unassigned") { UnassignedCard(panel, rows, hideDecimals, actions) } }
    panel.pots.filter { it.missing }.takeIf { it.isNotEmpty() }?.let { gone ->
        item("gone-title") { PanelTitle(stringResource(R.string.pot_missing_title)) }
        gone.forEach { pot -> item("pot-" + pot.key) {
            PotCard(pot, hideDecimals, extra = {
                PanelNote(stringResource(if (pot.absent) R.string.worth_doubt_absent else R.string.pot_closed_note))
                SheetAction(onClick = { actions.onSavePot(pot.settings.copy(closed = pot.absent)) }) {
                    Text(stringResource(if (pot.absent) R.string.pot_close_confirm else R.string.pot_restore))
                }
            }) { onOpenPot(pot.key) }
        } }
    }
    if (panel.otherReserves.isNotEmpty()) item("other-reserves") {
        PanelCard {
            PanelTitle(stringResource(R.string.pot_other_reserves))
            PanelNote(stringResource(R.string.pot_other_reserves_note))
            panel.otherReserves.forEach { pot ->
                MoneyLine(pot.name.ifBlank { stringResource(pot.fallbackLabel()) }, pot.balanceCents.takeIf { pot.counts }, hideDecimals)
                SheetAction(onClick = { actions.onSavePot(pot.settings.copy(notPot = false)) }) { Text(stringResource(R.string.pot_restore)) }
            }
        }
    }
    if (banks.isNotEmpty()) item("pots-actions") { PotsActions(panel, banks, rules, hideDecimals, actions) }
}

/** A cofrinho in a list: name, where the figure comes from, balance and goal. The rest is one tap away. */
@Composable
internal fun PotCard(pot: PotView, hideDecimals: Boolean, extra: @Composable () -> Unit = {}, note: String? = null, onClick: () -> Unit) {
    PanelCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            PotIcon(pot.settings)
            Column(Modifier.weight(1f)) {
                Text(pot.name.ifBlank { stringResource(pot.fallbackLabel()) }, style = MaterialTheme.typography.titleMedium)
                // Being reserved at the bank is the normal case and goes without saying; the exceptions are named.
                val origin = if (pot.source == PotSource.RESERVED) null else stringResource(pot.source.label())
                listOfNotNull(origin, pot.rateText(), note, if (pot.amount != PotAmount.KNOWN) stringResource(pot.amount.label()) else null)
                    .takeIf { it.isNotEmpty() }?.let { PanelNote(it.joinToString(" · ")) }
            }
            if (pot.amount == PotAmount.KNOWN) Text(formatMoneyCents(pot.balanceCents, hideDecimals), style = AmountTypography.headlineAmount)
        }
        if (pot.goalCents != null) GoalLines(pot, hideDecimals, remaining = false)
        extra()
    }
}

internal fun plainPercent(value: Double): String = localPercent(java.math.BigDecimal(value).setScale(2, java.math.RoundingMode.HALF_UP).stripTrailingZeros())

/** A percentage with the decimal separator of the app's language. */
internal fun localPercent(value: java.math.BigDecimal): String =
    value.toPlainString().replace('.', java.text.DecimalFormatSymbols.getInstance().decimalSeparator)

/** Blank is no amount; text that is not one is null inside a failure the dialog shows. */
internal fun amountOrNull(text: String): Result<Long?> =
    if (text.isBlank()) Result.success(null) else PastedAmount.parseCents(text, 2)?.let { Result.success(it) } ?: Result.failure(NumberFormatException())

@Composable
internal fun PotDialog(settings: PotSettings, name: String, onDismiss: () -> Unit, onSave: (PotSettings) -> Unit, onDelete: (() -> Unit)? = null) {
    var newName by rememberSaveable { mutableStateOf(settings.name ?: name) }
    var goal by rememberSaveable { mutableStateOf(settings.goalCents?.let(::plainAmount).orEmpty()) }
    var opening by rememberSaveable { mutableStateOf(settings.openingCents.takeIf { it != 0L }?.let(::plainAmount).orEmpty()) }
    var icon by rememberSaveable { mutableStateOf(settings.icon ?: PotSettings.ICONS.first()) }
    var color by rememberSaveable { mutableIntStateOf(settings.color) }
    val goalCents = amountOrNull(goal)
    val openingCents = amountOrNull(opening)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (onDelete == null && settings.name == null && settings.isLocal) R.string.panel_pot_new else R.string.panel_pot_edit)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                OutlinedTextField(newName, { newName = it }, label = { Text(stringResource(R.string.panel_pot_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(goal, { goal = it }, label = { Text(stringResource(R.string.panel_pot_goal)) }, isError = goalCents.isFailure, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (settings.isLocal) {
                    OutlinedTextField(opening, { opening = it }, label = { Text(stringResource(R.string.panel_pot_opening)) }, isError = openingCents.isFailure, singleLine = true, modifier = Modifier.fillMaxWidth())
                    PanelNote(stringResource(R.string.panel_pot_opening_help))
                }
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    PotSettings.ICONS.forEach { key ->
                        val (image, label) = POT_ICONS.getValue(key)
                        val text = stringResource(label)
                        Box(
                            Modifier.size(48.dp).selectable(icon == key, role = Role.RadioButton) { icon = key }
                                .let { if (icon == key) it.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape) else it },
                            contentAlignment = Alignment.Center,
                        ) { Icon(image, contentDescription = text, tint = POT_COLORS[color]) }
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    POT_COLORS.forEachIndexed { index, value ->
                        val text = stringResource(R.string.panel_pot_color, index + 1)
                        Box(Modifier.size(48.dp).selectable(color == index, role = Role.RadioButton) { color = index }.semantics { contentDescription = text }, contentAlignment = Alignment.Center) {
                            Box(Modifier.size(if (color == index) 32.dp else 22.dp).clip(CircleShape).background(value))
                        }
                    }
                }
                onDelete?.let { SheetAction(onClick = it) { Text(stringResource(R.string.panel_pot_delete), color = MaterialTheme.colorScheme.error) } }
            }
        },
        confirmButton = {
            SheetAction(enabled = newName.isNotBlank() && goalCents.isSuccess && openingCents.isSuccess, onClick = {
                onSave(settings.copy(name = newName.trim(), icon = icon, color = color, goalCents = goalCents.getOrNull()?.takeIf { it > 0 }, openingCents = openingCents.getOrNull() ?: 0))
            }) { Text(stringResource(R.string.bank_categories_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

private fun plainAmount(cents: Long): String = java.math.BigDecimal.valueOf(cents, 2).toPlainString().replace('.', ',')

@Composable
private fun UnassignedCard(panel: BankPanel, rows: List<PotMovement>, hideDecimals: Boolean, actions: BankPanelActions) {
    var choosing by rememberSaveable { mutableStateOf<String?>(null) }
    var all by rememberSaveable { mutableStateOf(false) }
    PanelCard {
        PanelTitle(stringResource(R.string.panel_unassigned_title))
        PanelNote(stringResource(R.string.panel_unassigned_note))
        rows.take(if (all) Int.MAX_VALUE else 5).forEach { row -> PotMovementLine(row, hideDecimals) { choosing = row.transactionId } }
        if (!all && rows.size > 5) SheetAction(onClick = { all = true }) { Text(stringResource(R.string.panel_show_more)) }
    }
    rows.firstOrNull { it.transactionId == choosing }?.let { row ->
        // Banks describe every cofrinho withdrawal alike: remembering one would send them all to the same place.
        var remember by rememberSaveable(row.transactionId) { mutableStateOf(panel.pots.none { it.source == PotSource.RESERVED }) }
        AlertDialog(
            onDismissRequest = { choosing = null },
            title = { Text(stringResource(R.string.panel_assign_title)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(row.text, style = MaterialTheme.typography.bodyMedium)
                    val pots = panel.pots.filter { it.source != PotSource.INVESTMENT && !it.missing && it.accountId == row.accountId }
                    if (pots.isEmpty()) PanelNote(stringResource(R.string.panel_assign_create_first))
                    pots.forEach { pot ->
                        SheetAction(onClick = { choosing = null; actions.onAssignRow(row.transactionId, pot.key, row.text, remember) }) { Text(pot.name.ifBlank { stringResource(pot.fallbackLabel()) }) }
                    }
                    if (pots.isNotEmpty()) Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(remember, role = Role.Checkbox) { remember = it },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(remember, onCheckedChange = null)
                        Text(stringResource(R.string.panel_assign_remember), Modifier.padding(start = Spacing.sm), style = MaterialTheme.typography.bodyMedium)
                    }
                    SheetAction(onClick = { choosing = null; actions.onAssignRow(row.transactionId, PotAssignments.NOT_A_POT, row.text, false) }) {
                        Text(stringResource(R.string.panel_assign_not_pot))
                    }
                }
            },
            confirmButton = { TextButton(onClick = { choosing = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
private fun PotMovementLine(row: PotMovement, hideDecimals: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(false, role = Role.Button, onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(row.text, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
            PanelNote(formatDate(row.date))
        }
        Text(formatMoneyCents(row.amountCents, hideDecimals, showPositiveSign = true), style = AmountTypography.rowAmount)
    }
}

@Composable
private fun PotsActions(panel: BankPanel, banks: List<PanelAccount>, rules: PanelPotRules, hideDecimals: Boolean, actions: BankPanelActions) {
    var creating by rememberSaveable { mutableStateOf<String?>(null) }
    var editingRules by rememberSaveable { mutableStateOf<String?>(null) }
    banks.forEach { account ->
        PanelCard {
            if (banks.size > 1) PanelTitle(account.name)
            PanelNote(stringResource(R.string.panel_pots_local_help))
            SheetAction(onClick = { creating = account.id }) { Text(stringResource(R.string.panel_pot_new)) }
            SheetAction(onClick = { editingRules = account.id }) { Text(stringResource(R.string.panel_rules_title)) }
        }
        if (creating == account.id) PotDialog(PotSettings(PotSettings.LOCAL_PREFIX + UUID.randomUUID(), accountId = account.id), "",
            onDismiss = { creating = null }, onSave = { creating = null; actions.onSavePot(it) })
        if (editingRules == account.id) RulesDialog(
            rules.byAccount[account.id] ?: PotRules(rules.defaultWords), hasOwn = account.id in rules.byAccount, panel, account.id, hideDecimals,
            onDismiss = { editingRules = null }, onSave = { editingRules = null; actions.onSaveRules(account.id, it) },
        )
    }
}

@Composable
private fun RulesDialog(
    initial: PotRules, hasOwn: Boolean, panel: BankPanel, accountId: String, hideDecimals: Boolean, onDismiss: () -> Unit, onSave: (PotRules?) -> Unit,
) {
    var include by rememberSaveable { mutableStateOf(keywordsToText(initial.include)) }
    var exclude by rememberSaveable { mutableStateOf(keywordsToText(initial.exclude)) }
    val rules = PotRules(keywordsFromText(include), keywordsFromText(exclude))
    val matches = panel.rows.filter { row ->
        row.transaction.accountId == accountId && rules.matches(listOf(row.reading.original, row.transaction.payeeName, row.transaction.importedPayee, row.transaction.notes))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.panel_rules_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                PanelNote(stringResource(R.string.panel_rules_help))
                OutlinedTextField(include, { include = it }, label = { Text(stringResource(R.string.panel_rules_include)) }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(exclude, { exclude = it }, label = { Text(stringResource(R.string.panel_rules_exclude)) }, modifier = Modifier.fillMaxWidth())
                Text(stringResource(R.string.panel_rules_preview, matches.size), style = MaterialTheme.typography.titleSmall)
                matches.take(8).forEach { MoneyLine(formatDate(it.date) + " · " + it.reading.original, it.amountCents, hideDecimals, signed = true) }
                if (hasOwn) SheetAction(onClick = { onSave(null) }) { Text(stringResource(R.string.panel_rules_reset)) }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(rules) }) { Text(stringResource(R.string.bank_categories_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
