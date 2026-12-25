package com.azimulkabir.actua.ui.bankpanel

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.R
import com.azimulkabir.actua.ui.components.SheetAction
import com.azimulkabir.actua.data.bank.institution.BankPanel
import com.azimulkabir.actua.data.bank.institution.PotMovement
import com.azimulkabir.actua.data.bank.institution.SuggestionReason
import com.azimulkabir.actua.ui.components.formatDate
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.theme.AmountTypography
import com.azimulkabir.actua.ui.theme.Spacing

/**
 * Links Groschen worked out and nobody confirmed, one group per cofrinho. The user picks groups or single rows,
 * sees what would change and can take the last batch back. Nothing changes until then.
 */
@Composable
internal fun SuggestionsCard(panel: BankPanel, hideDecimals: Boolean, actions: BankPanelActions) {
    val rows = panel.unassigned.filter { it.transactionId in panel.suggestions }
    val names = panel.pots.associate { it.key to it.name }
    // What was unticked, so a new suggestion starts ticked.
    var left by rememberSaveable { mutableStateOf(listOf<String>()) }
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    var previewing by rememberSaveable { mutableStateOf(false) }
    var last by rememberSaveable { mutableStateOf(listOf<String>()) }
    val chosen = rows.filter { it.transactionId !in left }
    fun potOf(row: PotMovement) = panel.suggestions.getValue(row.transactionId).potKey
    if (rows.isNotEmpty()) PanelCard {
        PanelTitle(stringResource(R.string.pot_suggest_title))
        rows.groupBy(::potOf).forEach { (key, list) ->
            val ids = list.map { it.transactionId }
            val ticked = ids.count { it !in left }
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                TriStateCheckbox(
                    state = when (ticked) { 0 -> ToggleableState.Off; ids.size -> ToggleableState.On; else -> ToggleableState.Indeterminate },
                    onClick = { left = if (ticked == ids.size) (left + ids).distinct() else left - ids.toSet() },
                )
                Column(Modifier.weight(1f).clickable(role = Role.Button) { open = if (open == key) null else key }) {
                    Text(names[key].orEmpty().ifBlank { stringResource(R.string.panel_pot_unnamed) }, style = MaterialTheme.typography.bodyLarge)
                    PanelNote(stringResource(R.string.pot_batch_count, ticked, ids.size))
                }
                Text(formatMoneyCents(list.sumOf { it.amountCents }, hideDecimals, showPositiveSign = true), style = AmountTypography.rowAmount)
            }
            if (open == key) list.forEach { row ->
                val on = row.transactionId !in left
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = Spacing.lg)
                        .toggleable(on, role = Role.Checkbox) { left = if (it) left - row.transactionId else left + row.transactionId },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(on, onCheckedChange = null)
                    Column(Modifier.weight(1f).padding(horizontal = Spacing.sm)) {
                        Text(row.text, style = MaterialTheme.typography.bodyMedium)
                        val byName = panel.suggestions.getValue(row.transactionId).reason == SuggestionReason.NAME
                        PanelNote(formatDate(row.date) + " · " + stringResource(if (byName) R.string.pot_suggest_name else R.string.pot_suggest_balance, names[key].orEmpty()))
                    }
                    Text(formatMoneyCents(row.amountCents, hideDecimals, showPositiveSign = true), style = AmountTypography.rowAmount)
                }
            }
        }
        FilledTonalButton(onClick = { previewing = true }, enabled = chosen.isNotEmpty(), modifier = Modifier.testTag("reviewSuggestions")) {
            Text(stringResource(R.string.pot_batch_review, chosen.size))
        }
    }
    if (last.isNotEmpty()) PanelCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.pot_batch_done, last.size), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            SheetAction(onClick = { actions.onAssignRows(last.associateWith { null }); last = emptyList() }) { Text(stringResource(R.string.batch_undo)) }
        }
    }
    if (previewing) AlertDialog(
        onDismissRequest = { previewing = false },
        title = { Text(stringResource(R.string.pot_batch_review, chosen.size)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                PanelNote(stringResource(R.string.pot_batch_note))
                chosen.groupBy(::potOf).forEach { (key, list) ->
                    Text(names[key].orEmpty() + " (" + list.size + ")", style = MaterialTheme.typography.titleSmall)
                    MoneyLine(stringResource(R.string.pot_batch_in), list.filter { it.amountCents < 0 }.sumOf { -it.amountCents }, hideDecimals)
                    MoneyLine(stringResource(R.string.pot_batch_out), list.filter { it.amountCents > 0 }.sumOf { it.amountCents }, hideDecimals)
                }
            }
        },
        confirmButton = {
            SheetAction(modifier = Modifier.testTag("acceptSuggestions"), onClick = {
                previewing = false
                last = chosen.map { it.transactionId }
                actions.onAssignRows(chosen.associate { it.transactionId to potOf(it) })
            }) { Text(stringResource(R.string.pot_accept)) }
        },
        dismissButton = { TextButton(onClick = { previewing = false }) { Text(stringResource(R.string.action_cancel)) } },
    )
}
