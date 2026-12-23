package com.azimulkabir.actua.ui.bankpanel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.bank.institution.BalanceConfidence
import com.azimulkabir.actua.data.bank.institution.BalanceDivergence
import com.azimulkabir.actua.data.bank.institution.BankPanel
import com.azimulkabir.actua.data.bank.institution.DataState
import com.azimulkabir.actua.data.bank.institution.InvestedRelation
import com.azimulkabir.actua.data.bank.institution.PanelAccount
import com.azimulkabir.actua.data.bank.institution.SnapshotKind
import com.azimulkabir.actua.data.bank.institution.SyncRun
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.theme.AmountTypography
import com.azimulkabir.actua.ui.theme.Spacing
import com.azimulkabir.actua.ui.theme.success
import java.time.LocalDate

internal fun LazyListScope.overview(
    panel: BankPanel, hideDecimals: Boolean, today: LocalDate, actions: BankPanelActions, onOpenRow: (String) -> Unit, onTab: (PanelTab) -> Unit,
) {
    panel.main?.let { main -> item("balance") { BalanceCard(panel, main, hideDecimals, actions) } }
    panel.divergences.forEach { (accountId, divergence) ->
        val account = panel.accounts.first { it.id == accountId }
        item("divergence-$accountId") { DivergenceCard(account, divergence, hideDecimals, actions) }
    }
    item("month") {
        PanelCard {
            PanelTitle(stringResource(R.string.panel_this_month))
            MoneyLine(stringResource(R.string.panel_in), panel.month.inCents, hideDecimals, color = MaterialTheme.colorScheme.success)
            MoneyLine(stringResource(R.string.panel_out), panel.month.outCents, hideDecimals, color = MaterialTheme.colorScheme.error)
            MoneyLine(stringResource(R.string.panel_yield_month), panel.yields.month.totalCents, hideDecimals, color = MaterialTheme.colorScheme.success)
            PanelNote(stringResource(R.string.panel_month_note))
        }
    }
    if (panel.worth.reservedCents != 0L || panel.worth.unknownPots > 0 || panel.worth.investmentCents != 0L) item("worth") { WorthCard(panel, hideDecimals, actions) }
    if (panel.pots.isNotEmpty()) item("pots") {
        PanelCard(onClick = { onTab(PanelTab.POTS) }) {
            PanelTitle(stringResource(R.string.panel_tab_pots))
            if (panel.pots.any { it.source != com.azimulkabir.actua.data.bank.institution.PotSource.LOCAL })
                MoneyLine(stringResource(R.string.panel_pots_bank_total), panel.listedPotsCents, hideDecimals, bold = true)
            if (panel.pots.any { it.source == com.azimulkabir.actua.data.bank.institution.PotSource.LOCAL }) {
                MoneyLine(stringResource(R.string.panel_pots_statement_total), panel.statementPotsCents, hideDecimals)
                PanelNote(stringResource(R.string.panel_pots_statement_note))
            }
        }
    }
    if (panel.loans.isNotEmpty()) item("loans") {
        val summary = com.azimulkabir.actua.data.bank.institution.LoansSummary.of(panel.loans, today)
        PanelCard(onClick = { onTab(PanelTab.LOANS) }) {
            PanelTitle(stringResource(R.string.loan_title))
            MoneyLine(stringResource(R.string.loan_outstanding), summary.outstandingCents.takeIf { summary.withoutOutstanding < summary.active.size || summary.active.isEmpty() }, hideDecimals, bold = true)
            if (summary.withoutOutstanding > 0) PanelNote(stringResource(R.string.loan_without_debt, summary.withoutOutstanding))
            summary.next?.let { (_, due) -> DueLine(stringResource(R.string.loan_next), due, hideDecimals) }
        }
    }
    panel.cards.forEach { card ->
        item("card-${card.account.id}") {
            PanelCard(onClick = { onTab(PanelTab.CARD) }) {
                PanelTitle(card.account.name)
                card.openBillCents?.let { MoneyLine(stringResource(R.string.panel_card_open_bill), it, hideDecimals, bold = true) }
                card.nextBill(today)?.let { next ->
                    MoneyLine(stringResource(R.string.panel_card_due_on, formatDay(next.bill.dueDay)), next.bill.totalCents, hideDecimals)
                }
                MoneyLine(stringResource(R.string.panel_card_available), card.figures?.availableCents, hideDecimals)
            }
        }
    }
    item("latest") {
        PanelCard {
            PanelTitle(stringResource(R.string.panel_latest))
            if (panel.rows.isEmpty()) PanelNote(stringResource(R.string.panel_state_empty))
            panel.rows.take(5).forEach { row -> StatementLine(row, hideDecimals) { onOpenRow(row.id) } }
            if (panel.rows.size > 5) TextButton(onClick = { onTab(PanelTab.STATEMENT) }) { Text(stringResource(R.string.panel_see_statement)) }
        }
    }
    item("sync") { SyncCard(panel) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BalanceCard(panel: BankPanel, main: PanelAccount, hideDecimals: Boolean, actions: BankPanelActions) {
    val balance = main.snapshot?.balance
    var choosing by rememberSaveable { mutableStateOf(false) }
    PanelCard {
        Text(main.name, style = MaterialTheme.typography.titleMedium)
        val shown = balance?.totalCents ?: main.bankCents
        Text(
            if (shown == null) stringResource(R.string.panel_state_not_reported) else formatMoneyCents(shown, hideDecimals),
            style = AmountTypography.mediumHeroAmount,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Tag(stringResource(balance?.confidence?.label() ?: R.string.panel_origin_bank), warn = balance?.confidence == BalanceConfidence.ESTIMATED)
            if (panel.state != DataState.AVAILABLE) Tag(stringResource(panel.state.label()), warn = true)
        }
        MoneyLine(stringResource(R.string.panel_available), balance?.availableCents, hideDecimals)
        MoneyLine(stringResource(R.string.panel_earning), balance?.investedCents, hideDecimals)
        main.snapshot?.blockedCents?.let { MoneyLine(stringResource(R.string.panel_blocked), it, hideDecimals) }
        MoneyLine(stringResource(R.string.panel_groschen_balance), main.balanceCents, hideDecimals)
        val pending = main.balanceCents - main.clearedCents
        if (pending != 0L) MoneyLine(stringResource(R.string.panel_pending), pending, hideDecimals, signed = true)
        if (balance?.confidence == BalanceConfidence.ESTIMATED) PanelNote(stringResource(R.string.panel_invested_question))
        // Offered while the two figures leave a doubt, and afterwards to change the answer.
        if (balance?.confidence == BalanceConfidence.ESTIMATED || panel.investedChoice != null) {
            TextButton(onClick = { choosing = true }) { Text(stringResource(R.string.panel_invested_choose)) }
        }
        TextButton(onClick = { actions.onOpenRegister(main.id) }) { Text(stringResource(R.string.panel_open_register)) }
    }
    if (choosing && balance?.investedCents != null) {
        val available = balance.availableCents
        val invested = balance.investedCents
        AlertDialog(
            onDismissRequest = { choosing = false },
            title = { Text(stringResource(R.string.panel_invested_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.panel_invested_help), style = MaterialTheme.typography.bodyMedium)
                    // Named by the total each reading gives: that is what the user can check in the bank's app.
                    listOf(
                        InvestedRelation.INCLUDED_IN_BALANCE to available,
                        InvestedRelation.CONTAINS_BALANCE to invested,
                        InvestedRelation.SEPARATE to available + invested,
                    ).distinctBy { it.second }.forEach { (relation, total) ->
                        TextButton(onClick = { choosing = false; actions.onInvestedChoice(main.id, relation) }) {
                            Text(formatMoneyCents(total, hideDecimalPlaces = false), style = AmountTypography.headlineAmount)
                        }
                    }
                    if (panel.investedChoice != null) TextButton(onClick = { choosing = false; actions.onInvestedChoice(main.id, null) }) {
                        Text(stringResource(R.string.panel_invested_forget))
                    }
                }
            },
            confirmButton = { TextButton(onClick = { choosing = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
internal fun DivergenceCard(account: PanelAccount, divergence: BalanceDivergence, hideDecimals: Boolean, actions: BankPanelActions) {
    var expanded by rememberSaveable(account.id) { mutableStateOf(false) }
    var confirming by rememberSaveable(account.id + "confirm") { mutableStateOf(false) }
    val card = account.kind == SnapshotKind.CARD
    PanelCard {
        PanelTitle(stringResource(R.string.panel_divergence_title, account.name))
        MoneyLine(stringResource(R.string.panel_divergence_bank), divergence.bankCents, hideDecimals)
        MoneyLine(stringResource(R.string.panel_divergence_groschen), divergence.groschenCents, hideDecimals)
        MoneyLine(stringResource(R.string.panel_divergence_difference), divergence.differenceCents, hideDecimals, bold = true, signed = true)
        PanelNote(divergence.updatedAt?.let { stringResource(R.string.panel_bank_updated, formatMoment(it)) } ?: stringResource(R.string.panel_bank_updated_unknown))
        TextButton(onClick = { expanded = !expanded }) {
            Text(stringResource(if (expanded) R.string.panel_divergence_hide else R.string.panel_divergence_why))
        }
        if (expanded) {
            divergence.causes.forEach { Text("• " + stringResource(it.label()), style = MaterialTheme.typography.bodyMedium) }
            TextButton(onClick = { actions.onOpenRegister(account.id) }) { Text(stringResource(R.string.panel_divergence_review)) }
            TextButton(onClick = { confirming = true }) { Text(stringResource(R.string.panel_divergence_adjust)) }
        }
    }
    if (confirming) AlertDialog(
        onDismissRequest = { confirming = false },
        title = { Text(stringResource(R.string.panel_divergence_adjust)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(stringResource(R.string.bank_balance_match_confirm,
                    formatMoneyCents(divergence.differenceCents, false, showPositiveSign = true, respectBalanceVisibility = false)))
                if (card) Text(stringResource(R.string.panel_card_adjust_warning), color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = { confirming = false; actions.onAdjust(account.id, divergence.differenceCents) }) { Text(stringResource(R.string.panel_divergence_adjust)) }
        },
        dismissButton = { TextButton(onClick = { confirming = false }) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun SyncCard(panel: BankPanel) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val snapshot = (panel.main ?: panel.accounts.firstOrNull())?.snapshot
    PanelCard {
        PanelTitle(stringResource(R.string.panel_sync_title))
        TextLine(stringResource(R.string.panel_sync_state), stringResource(panel.state.label()))
        PanelNote(snapshot?.bankUpdatedAt?.let { stringResource(R.string.panel_bank_updated, formatMoment(it)) } ?: stringResource(R.string.panel_bank_updated_unknown))
        snapshot?.balanceReadAt?.let { PanelNote(stringResource(R.string.panel_balance_read, formatMoment(it))) }
        snapshot?.fetchedAt?.let { PanelNote(stringResource(R.string.panel_read_at, formatMoment(it))) }
        if (snapshot != null) PanelNote(snapshot.consentExpiresAt?.let { stringResource(R.string.panel_consent_until, formatMoment(it)) } ?: stringResource(R.string.panel_consent_unknown))
        PanelNote(stringResource(R.string.panel_sync_cache_note))
        if (panel.history.isNotEmpty()) TextButton(onClick = { expanded = !expanded }) {
            Text(stringResource(if (expanded) R.string.panel_history_hide else R.string.panel_history_show))
        }
        if (expanded) SyncHistory(panel.history, panel.accounts.associate { it.id to it.name })
    }
}

@Composable
internal fun SyncHistory(history: List<SyncRun>, names: Map<String, String>) {
    history.forEach { run ->
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(formatMoment(run.at), style = MaterialTheme.typography.bodyMedium)
            PanelNote(stringResource(R.string.panel_history_counts, run.imported, run.updated, run.matched))
            run.accounts.filter { it.problem != null }.forEach { account ->
                PanelNote(listOfNotNull(names[account.accountId], account.problem).joinToString(": "), MaterialTheme.colorScheme.error)
                if (!account.downloaded) PanelNote(stringResource(R.string.panel_history_kept))
            }
        }
    }
}
