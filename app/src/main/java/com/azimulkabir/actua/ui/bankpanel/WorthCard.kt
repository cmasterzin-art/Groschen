package com.azimulkabir.actua.ui.bankpanel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.R
import com.azimulkabir.actua.ui.components.AttentionSheet
import com.azimulkabir.actua.ui.components.SheetAction
import com.azimulkabir.actua.data.bank.institution.BankPanel
import com.azimulkabir.actua.data.bank.institution.NetWorth
import com.azimulkabir.actua.data.bank.institution.ReservedRelation
import com.azimulkabir.actua.data.bank.institution.WorthDoubt
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.theme.Spacing

/** The account and its cofrinhos side by side, and their total only when nothing is in doubt. */
@Composable
internal fun WorthCard(panel: BankPanel, hideDecimals: Boolean, actions: BankPanelActions) {
    val main = panel.main ?: return
    val worth = panel.worth
    var checking by rememberSaveable { mutableStateOf(false) }
    val total = worth.confirmedCents
    var open by rememberSaveable { mutableStateOf(false) }
    if (total == null) AttentionSheet(stringResource(R.string.worth_title), stringResource(R.string.worth_question)) { if (worth.reservedCents != 0L) checking = true else open = !open }
    if (total != null || open) PanelCard {
        if (open) WorthLines(panel, worth, hideDecimals) else MoneyLine(stringResource(R.string.worth_total), total, hideDecimals, bold = true)
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xl)) {
            SheetAction(onClick = { open = !open }) { Text(stringResource(if (open) R.string.loan_details_hide else R.string.loan_details)) }
            if (worth.reservedCents != 0L) SheetAction(onClick = { checking = true }) { Text(stringResource(R.string.worth_title)) }
        }
    }
    if (checking) WorthDialog(panel, worth, hideDecimals, { checking = false }) { checking = false; actions.onReservedChoice(main.id, it) }
}

@Composable
private fun WorthLines(panel: BankPanel, worth: NetWorth, hideDecimals: Boolean) {
    MoneyLine(stringResource(R.string.worth_balance), worth.accountCents, hideDecimals)
    worth.investedCents?.let { MoneyLine(stringResource(R.string.panel_earning), it, hideDecimals) }
    if (worth.reservedCents != 0L || worth.unknownPots > 0) MoneyLine(stringResource(R.string.worth_reserved), worth.reservedCents, hideDecimals)
    if (worth.unknownPots > 0) PanelNote(stringResource(R.string.worth_missing, worth.unknownPots))
    if (worth.absentCents != 0L) {
        MoneyLine(stringResource(R.string.worth_absent), worth.absentCents, hideDecimals)
        PanelNote(stringResource(R.string.worth_doubt_absent))
    }
    if (worth.investmentCents != 0L) MoneyLine(stringResource(R.string.worth_invested), worth.investmentCents, hideDecimals)
    MoneyLine(stringResource(R.string.panel_groschen_balance), panel.main?.balanceCents, hideDecimals)
    val total = worth.confirmedCents
    if (total != null) MoneyLine(stringResource(R.string.worth_total), total, hideDecimals, bold = true)
    else TextLine(stringResource(R.string.worth_total), stringResource(R.string.worth_pending), bold = true)
    if (worth.relation != null) PanelNote(stringResource(R.string.panel_origin_user) + ": " + stringResource(worth.relation.label()))
    if (WorthDoubt.CONTRADICTION in worth.doubts) PanelNote(stringResource(R.string.worth_contradiction), MaterialTheme.colorScheme.error)
    if (worth.investmentOverlapPossible) PanelNote(stringResource(R.string.bank_panel_investment_overlap))
    else if (WorthDoubt.INVESTED_RELATION in worth.doubts) PanelNote(stringResource(R.string.panel_invested_question))
    panel.main?.snapshot?.bankUpdatedAt?.let { PanelNote(stringResource(R.string.panel_bank_updated, formatMoment(it))) }
}

private fun ReservedRelation.label(): Int = if (this == ReservedRelation.INCLUDED) R.string.worth_included else R.string.worth_additional

/** Each answer names the total it gives: that is what the user can check in the bank's app. */
@Composable
private fun WorthDialog(panel: BankPanel, worth: NetWorth, hideDecimals: Boolean, onDismiss: () -> Unit, onSave: (ReservedRelation?) -> Unit) {
    var choice by rememberSaveable { mutableStateOf(worth.relation?.name) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.worth_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                PanelNote(stringResource(R.string.worth_note))
                MoneyLine(stringResource(R.string.worth_balance), worth.accountCents, hideDecimals)
                MoneyLine(stringResource(R.string.worth_reserved), worth.reservedCents, hideDecimals)
                panel.main?.snapshot?.bankUpdatedAt?.let { PanelNote(stringResource(R.string.panel_bank_updated, formatMoment(it))) }
                Text(stringResource(R.string.worth_question), style = MaterialTheme.typography.titleSmall)
                Column(Modifier.selectableGroup()) {
                    ReservedRelation.entries.forEach { relation ->
                        val reading = worth.readings.firstOrNull { it.relation == relation }
                        Choice(stringResource(relation.label()), choice == relation.name, enabled = reading != null,
                            note = if (reading == null) stringResource(R.string.worth_contradiction) else stringResource(R.string.worth_would_be, formatMoneyCents(reading.totalCents, hideDecimals))) { choice = relation.name }
                    }
                    Choice(stringResource(R.string.worth_unknown), choice == null, enabled = true, note = null) { choice = null }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(ReservedRelation.entries.firstOrNull { it.name == choice }) }) { Text(stringResource(R.string.bank_categories_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun Choice(text: String, selected: Boolean, enabled: Boolean, note: String?, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected, onClick = null, enabled = enabled)
        Column(Modifier.padding(start = Spacing.sm, top = Spacing.xs, bottom = Spacing.xs)) {
            Text(text, style = MaterialTheme.typography.bodyMedium)
            note?.let { PanelNote(it) }
        }
    }
}
