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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import com.azimulkabir.actua.data.bank.institution.BankPanel
import com.azimulkabir.actua.data.bank.institution.PanelAccount
import com.azimulkabir.actua.data.bank.institution.PotAssignments
import com.azimulkabir.actua.data.bank.institution.PotMovement
import com.azimulkabir.actua.data.bank.institution.PotRules
import com.azimulkabir.actua.data.bank.institution.PotSettings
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
import java.time.LocalDate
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
private fun PotIcon(settings: PotSettings) {
    val color = POT_COLORS[settings.color]
    Box(Modifier.size(40.dp).clip(CircleShape).background(color.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
        Icon((POT_ICONS[settings.icon] ?: POT_ICONS.getValue("savings")).first, contentDescription = null, tint = color)
    }
}

internal fun LazyListScope.pots(panel: BankPanel, rules: PanelPotRules, hideDecimals: Boolean, today: LocalDate, actions: BankPanelActions) {
    val banks = panel.accounts.filter { it.kind == SnapshotKind.BANK }
    item("pots-total") {
        PanelCard {
            val listed = panel.pots.any { it.source != PotSource.LOCAL }
            if (listed) MoneyLine(stringResource(R.string.panel_pots_bank_total), panel.listedPotsCents, hideDecimals, bold = true)
            else PanelNote(stringResource(R.string.panel_pots_not_listed))
            if (panel.pots.any { it.source == PotSource.LOCAL }) {
                MoneyLine(stringResource(R.string.panel_pots_statement_total), panel.statementPotsCents, hideDecimals)
                PanelNote(stringResource(R.string.panel_pots_statement_note))
            }
        }
    }
    panel.pots.forEach { pot -> item("pot-" + pot.key) { PotCard(pot, hideDecimals, today, actions) } }
    if (panel.unassigned.isNotEmpty()) item("unassigned") { UnassignedCard(panel, hideDecimals, actions) }
    if (banks.isNotEmpty()) item("pots-actions") { PotsActions(panel, banks, rules, hideDecimals, actions) }
}

@Composable
private fun PotCard(pot: PotView, hideDecimals: Boolean, today: LocalDate, actions: BankPanelActions) {
    var expanded by rememberSaveable(pot.key) { mutableStateOf(false) }
    var editing by rememberSaveable(pot.key + "edit") { mutableStateOf(false) }
    val name = pot.name.ifBlank { stringResource(R.string.panel_pot_unnamed) }
    PanelCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            PotIcon(pot.settings)
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium)
                Tag(stringResource(pot.source.label()), warn = pot.source == PotSource.LOCAL)
            }
            Text(formatMoneyCents(pot.balanceCents, hideDecimals), style = AmountTypography.headlineAmount)
        }
        pot.goalCents?.let { goal ->
            val percent = pot.goalPercent ?: 0
            val text = stringResource(R.string.panel_goal_progress, percent, formatMoneyCents(goal, hideDecimals))
            LinearProgressIndicator(progress = { percent / 100f }, modifier = Modifier.fillMaxWidth().semantics { contentDescription = text })
            PanelNote(text)
            MoneyLine(stringResource(R.string.panel_goal_remaining), pot.remainingCents, hideDecimals)
        }
        // The lines add up to the balance, so the opening figure has to be among them.
        if (pot.source == PotSource.LOCAL && pot.settings.openingCents != 0L) MoneyLine(stringResource(R.string.panel_pot_opening), pot.settings.openingCents, hideDecimals)
        if (pot.source != PotSource.RESERVED) {
            MoneyLine(stringResource(R.string.cofrinhos_saved), pot.depositedCents, hideDecimals)
            MoneyLine(stringResource(R.string.cofrinhos_withdrawn), pot.withdrawnCents, hideDecimals)
        }
        if (pot.source == PotSource.INVESTMENT) {
            val label = stringResource(R.string.panel_kind_yield) + " · "
            MoneyLine(label + stringResource(R.string.panel_yield_confirmed).lowercase(), pot.yield.confirmedCents, hideDecimals, color = MaterialTheme.colorScheme.success)
            MoneyLine(label + stringResource(R.string.panel_yield_estimated).lowercase(), pot.yield.estimatedCents, hideDecimals)
        }
        pot.rate?.let { rate ->
            val value = when {
                rate.indexerPercent != null && rate.indexer != null -> "%s%% %s".format(plainPercent(rate.indexerPercent), rate.indexer)
                rate.fixedPercent != null -> "%s%%".format(plainPercent(rate.fixedPercent))
                else -> null
            }
            if (value != null) TextLine(stringResource(R.string.panel_pot_rate), value)
        }
        pot.updatedAt?.let { PanelNote(stringResource(if (pot.source == PotSource.LOCAL) R.string.panel_pot_last_movement else R.string.panel_bank_updated,
            if (pot.source == PotSource.LOCAL) formatDate(java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneOffset.UTC).toLocalDate()) else formatMoment(it))) }
        if (pot.source == PotSource.RESERVED) PanelNote(stringResource(R.string.panel_pot_reserved_note))
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            TextButton(onClick = { editing = true }) { Text(stringResource(R.string.panel_pot_edit)) }
            if (pot.movements.isNotEmpty() || pot.yields.isNotEmpty()) TextButton(onClick = { expanded = !expanded }) {
                Text(stringResource(if (expanded) R.string.panel_pot_hide_history else R.string.panel_pot_history))
            }
        }
        if (expanded) {
            val months = pot.monthlyBalances(today)
            if (months.size > 1) {
                PanelNote(stringResource(R.string.panel_pot_evolution))
                MonthBars(months.map { (month, cents) -> MonthBar(month, maxOf(0, cents), 0) }, hideDecimals)
            }
            pot.movements.take(50).forEach { row ->
                // Out of the account is into the cofrinho.
                MoneyLine(formatDate(row.date) + " · " + stringResource(if (row.amountCents < 0) R.string.panel_kind_application else R.string.panel_kind_redemption),
                    -row.amountCents, hideDecimals, signed = true)
                if (pot.source == PotSource.LOCAL) TextButton(onClick = { actions.onAssignRow(row.transactionId, PotAssignments.NOT_A_POT, row.text, false) }) {
                    Text(stringResource(R.string.panel_assign_not_pot))
                }
            }
        }
    }
    if (editing) PotDialog(pot.settings, name, onDismiss = { editing = false }, onSave = { editing = false; actions.onSavePot(it) },
        onDelete = if (pot.source == PotSource.LOCAL) ({ editing = false; actions.onDeletePot(pot.key) }) else null)
}

internal fun plainPercent(value: Double): String = localPercent(java.math.BigDecimal(value).setScale(2, java.math.RoundingMode.HALF_UP).stripTrailingZeros())

/** A percentage with the decimal separator of the app's language. */
internal fun localPercent(value: java.math.BigDecimal): String =
    value.toPlainString().replace('.', java.text.DecimalFormatSymbols.getInstance().decimalSeparator)

/** Blank is no amount; text that is not one is null inside a failure the dialog shows. */
internal fun amountOrNull(text: String): Result<Long?> =
    if (text.isBlank()) Result.success(null) else PastedAmount.parseCents(text, 2)?.let { Result.success(it) } ?: Result.failure(NumberFormatException())

@Composable
private fun PotDialog(settings: PotSettings, name: String, onDismiss: () -> Unit, onSave: (PotSettings) -> Unit, onDelete: (() -> Unit)? = null) {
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
                onDelete?.let { TextButton(onClick = it) { Text(stringResource(R.string.panel_pot_delete), color = MaterialTheme.colorScheme.error) } }
            }
        },
        confirmButton = {
            TextButton(enabled = newName.isNotBlank() && goalCents.isSuccess && openingCents.isSuccess, onClick = {
                onSave(settings.copy(name = newName.trim(), icon = icon, color = color, goalCents = goalCents.getOrNull()?.takeIf { it > 0 }, openingCents = openingCents.getOrNull() ?: 0))
            }) { Text(stringResource(R.string.bank_categories_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

private fun plainAmount(cents: Long): String = java.math.BigDecimal.valueOf(cents, 2).toPlainString().replace('.', ',')

@Composable
private fun UnassignedCard(panel: BankPanel, hideDecimals: Boolean, actions: BankPanelActions) {
    var choosing by rememberSaveable { mutableStateOf<String?>(null) }
    var all by rememberSaveable { mutableStateOf(false) }
    PanelCard {
        PanelTitle(stringResource(R.string.panel_unassigned_title))
        PanelNote(stringResource(R.string.panel_unassigned_note))
        panel.unassigned.take(if (all) Int.MAX_VALUE else 5).forEach { row -> PotMovementLine(row, hideDecimals) { choosing = row.transactionId } }
        if (!all && panel.unassigned.size > 5) TextButton(onClick = { all = true }) { Text(stringResource(R.string.panel_show_more)) }
    }
    panel.unassigned.firstOrNull { it.transactionId == choosing }?.let { row ->
        var remember by rememberSaveable(row.transactionId) { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { choosing = null },
            title = { Text(stringResource(R.string.panel_assign_title)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(row.text, style = MaterialTheme.typography.bodyMedium)
                    val pots = panel.pots.filter { it.source == PotSource.LOCAL && it.accountId == row.accountId }
                    if (pots.isEmpty()) PanelNote(stringResource(R.string.panel_assign_create_first))
                    pots.forEach { pot ->
                        TextButton(onClick = { choosing = null; actions.onAssignRow(row.transactionId, pot.key, row.text, remember) }) { Text(pot.name) }
                    }
                    if (pots.isNotEmpty()) Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(remember, role = Role.Checkbox) { remember = it },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(remember, onCheckedChange = null)
                        Text(stringResource(R.string.panel_assign_remember), Modifier.padding(start = Spacing.sm), style = MaterialTheme.typography.bodyMedium)
                    }
                    TextButton(onClick = { choosing = null; actions.onAssignRow(row.transactionId, PotAssignments.NOT_A_POT, row.text, false) }) {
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
            TextButton(onClick = { creating = account.id }) { Text(stringResource(R.string.panel_pot_new)) }
            TextButton(onClick = { editingRules = account.id }) { Text(stringResource(R.string.panel_rules_title)) }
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
                if (hasOwn) TextButton(onClick = { onSave(null) }) { Text(stringResource(R.string.panel_rules_reset)) }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(rules) }) { Text(stringResource(R.string.bank_categories_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
