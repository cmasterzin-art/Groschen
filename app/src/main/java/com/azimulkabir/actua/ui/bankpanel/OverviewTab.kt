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
import com.azimulkabir.actua.ui.components.BalanceVisibility
import com.azimulkabir.actua.R
import com.azimulkabir.actua.ui.components.formatDate
import com.azimulkabir.actua.ui.components.HeroSlab
import com.azimulkabir.actua.ui.components.HeroFigure
import com.azimulkabir.actua.ui.components.ActuaCardDivider
import com.azimulkabir.actua.data.bank.institution.PotSource
import com.azimulkabir.actua.data.bank.institution.LoansSummary
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Alignment
import androidx.compose.material3.Surface
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Icon
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.RequestQuote
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import com.azimulkabir.actua.ui.components.SheetAction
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

/**
 * One answer first: how much is there. Then what waits for the user, where the money is, and the month.
 * Every figure appears once; the parts of each are one tap away.
 */
internal fun LazyListScope.overview(
    panel: BankPanel, hideDecimals: Boolean, today: LocalDate, actions: BankPanelActions, onOpenRow: (String) -> Unit, onStatement: () -> Unit, onSection: (PanelSection, String?) -> Unit,
) {
    panel.main?.let { main -> item("balance") { BalanceSlab(panel, main, hideDecimals, actions) } }
    val showSyncFirst = panel.main == null || panel.state in setOf(DataState.CONSENT_EXPIRED, DataState.ERROR, DataState.STALE)
    if (showSyncFirst) item("sync") { SyncCard(panel) }
    panel.divergences.forEach { (accountId, divergence) ->
        val account = panel.accounts.first { it.id == accountId }
        item("divergence-$accountId") { DivergenceCard(account, divergence, hideDecimals, actions) }
    }
    actions.paymentReview?.let { review -> item("payment-review") { review() } }
    if (panel.worth.reservedCents != 0L || panel.worth.unknownPots > 0 || panel.worth.investmentCents != 0L) item("worth") { WorthCard(panel, hideDecimals, actions) }
    item("places") { PlacesSheet(panel, hideDecimals, today, onSection) }
    if (panel.rows.isNotEmpty() || panel.yields.month.totalCents != 0L) item("month") {
        PanelCard {
            PanelTitle(stringResource(R.string.panel_this_month))
            if (panel.rows.isNotEmpty()) {
                PanelNote(stringResource(R.string.g080_bankpanel_ledger))
                MoneyLine(stringResource(R.string.panel_in), panel.month.inCents, hideDecimals, color = MaterialTheme.colorScheme.success)
                MoneyLine(stringResource(R.string.panel_out), panel.month.outCents, hideDecimals)
            }
            if (panel.yields.month.totalCents != 0L) MoneyLine(stringResource(R.string.panel_yield_month), panel.yields.month.totalCents, hideDecimals, color = MaterialTheme.colorScheme.success)
        }
    }
    item("latest") {
        PanelCard {
            PanelTitle(stringResource(R.string.panel_latest))
            if (panel.rows.isEmpty()) PanelNote(stringResource(R.string.g080_bankpanel_no_rows))
            panel.rows.take(4).forEach { row -> StatementLine(row, hideDecimals) { onOpenRow(row.id) } }
            if (panel.rows.isNotEmpty()) SheetAction(onClick = onStatement) { Text(stringResource(R.string.panel_see_statement)) }
        }
    }
    if (!showSyncFirst) item("sync") { SyncCard(panel) }
}

/** What the bank holds and owes besides the balance, one line each. A line opens its tab. */
@Composable
private fun PlacesSheet(panel: BankPanel, hideDecimals: Boolean, today: LocalDate, onSection: (PanelSection, String?) -> Unit) {
    val listed = listedFundGroups(panel.pots)
    val local = panel.pots.any { it.source == PotSource.LOCAL }
    val loans = LoansSummary.of(panel.loans, today)
    if (panel.pots.isEmpty() && loans.all.isEmpty() && panel.cards.isEmpty()) return
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column {
            var first = true
            @Composable fun place(icon: ImageVector, title: String, note: String?, cents: Long?, section: PanelSection, card: String? = null) {
                if (!first) ActuaCardDivider(inset = 56.dp)
                first = false
                PlaceRow(icon, title, note, cents, hideDecimals) { onSection(section, card) }
            }
            listed.forEach { group ->
                place(Icons.Outlined.Savings, stringResource(group.label),
                    group.positions.take(3).joinToString(", ") { it.name }.ifBlank { null }, group.total, PanelSection.POSITIONS)
            }
            if (local) place(Icons.Outlined.Savings, stringResource(R.string.panel_pots_statement_total), null, panel.statementPotsCents, PanelSection.POSITIONS)
            if (loans.all.isNotEmpty()) place(Icons.Outlined.RequestQuote, stringResource(R.string.loan_outstanding),
                loans.next?.second?.let { stringResource(R.string.loan_next) + " · " + formatDate(it.date) + if (it.projected) " (" + stringResource(R.string.loan_projected) + ")" else "" },
                loans.outstandingCents.takeIf { loans.withoutOutstanding == 0 && loans.unknown.isEmpty() }, PanelSection.LOANS)
            panel.cards.forEach { card ->
                val billLabel = if (card.openBillCents != null && panel.institution.pendingBillEstimate)
                    stringResource(R.string.panel_card_open_bill) + " · " + stringResource(R.string.panel_origin_estimated)
                else stringResource(R.string.panel_card_open_bill)
                place(Icons.Outlined.CreditCard, card.account.name, billLabel, card.openBillCents, PanelSection.CARDS, card.account.id)
            }
        }
    }
}

@Composable
private fun PlaceRow(icon: ImageVector, title: String, note: String?, cents: Long?, hideDecimals: Boolean, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 64.dp).padding(horizontal = Spacing.lg, vertical = Spacing.md),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md),
) {
    val stack = LocalDensity.current.fontScale >= 1.25f
    val amount = if (cents == null) stringResource(R.string.panel_state_not_reported) else formatMoneyCents(cents, hideDecimals)
    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
    Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        if (stack) Text(amount, style = AmountTypography.rowAmount)
    }
    if (!stack) Text(amount, style = AmountTypography.rowAmount)
    Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BalanceSlab(panel: BankPanel, main: PanelAccount, hideDecimals: Boolean, actions: BankPanelActions) {
    val balance = main.snapshot?.balance
    var choosing by rememberSaveable { mutableStateOf(false) }
    HeroSlab {
        val ink = LocalContentColor.current
        val shown = balance?.totalCents ?: main.bankCents
        HeroFigure(main.name, if (shown == null) stringResource(R.string.panel_state_not_reported) else formatMoneyCents(shown, hideDecimals))
        val provenance = listOfNotNull(
            if (shown != null) stringResource(balance?.confidence?.label() ?: R.string.panel_origin_bank) else null,
            if (panel.state != DataState.AVAILABLE) stringResource(panel.state.label()) else null,
        )
        if (provenance.isNotEmpty()) Text(provenance.joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
        main.snapshot?.bankUpdatedAt?.let { Text(stringResource(R.string.panel_bank_updated, formatMoment(it)), style = MaterialTheme.typography.bodySmall) }
        // A part is worth a line only when it differs from the figure above.
        balance?.availableCents?.takeIf { it != shown }?.let { MoneyLine(stringResource(R.string.panel_available), it, hideDecimals) }
        balance?.investedCents?.takeIf { it != 0L }?.let { invested ->
            if (invested == shown) Text(stringResource(R.string.panel_all_earning), style = MaterialTheme.typography.bodyMedium)
            else MoneyLine(stringResource(R.string.panel_earning), invested, hideDecimals)
        }
        main.snapshot?.blockedCents?.let { MoneyLine(stringResource(R.string.panel_blocked), it, hideDecimals) }
        if (main.balanceCents != shown && main.id !in panel.divergences) MoneyLine(stringResource(R.string.panel_groschen_balance), main.balanceCents, hideDecimals)
        val pending = main.balanceCents - main.clearedCents
        if (pending != 0L) MoneyLine(stringResource(R.string.panel_pending), pending, hideDecimals, signed = true)
        if (balance?.confidence == BalanceConfidence.ESTIMATED) Text(stringResource(R.string.panel_invested_question), style = MaterialTheme.typography.bodySmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xl)) {
            SheetAction(onClick = { actions.onOpenRegister(main.id) }) { Text(stringResource(R.string.panel_open_register), color = ink) }
            // Offered while the two figures leave a doubt, and afterwards to change the answer.
            if (balance?.confidence == BalanceConfidence.ESTIMATED || panel.investedChoice != null) SheetAction(onClick = { choosing = true }) {
                Text(stringResource(R.string.panel_invested_choose), color = ink)
            }
        }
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
                        SheetAction(onClick = { choosing = false; actions.onInvestedChoice(main.id, relation) }) {
                            Text(formatMoneyCents(total, hideDecimalPlaces = false), style = AmountTypography.headlineAmount)
                        }
                    }
                    if (panel.investedChoice != null) SheetAction(onClick = { choosing = false; actions.onInvestedChoice(main.id, null) }) {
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
        SheetAction(onClick = { expanded = !expanded }) {
            Text(stringResource(if (expanded) R.string.panel_divergence_hide else R.string.panel_divergence_why))
        }
        if (expanded) {
            divergence.causes.forEach { Text("• " + stringResource(it.label()), style = MaterialTheme.typography.bodyMedium) }
            SheetAction(onClick = { actions.onOpenRegister(account.id) }) { Text(stringResource(R.string.panel_divergence_review)) }
            if (BalanceVisibility.hidden) PanelNote(stringResource(R.string.g080_bankpanel_unhide))
            else SheetAction(onClick = { confirming = true }) { Text(stringResource(R.string.panel_divergence_adjust)) }
        }
    }
    if (confirming && !BalanceVisibility.hidden) AlertDialog(
        onDismissRequest = { confirming = false },
        title = { Text(stringResource(R.string.panel_divergence_adjust)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(stringResource(R.string.bank_balance_match_confirm,
                    formatMoneyCents(divergence.differenceCents, false, showPositiveSign = true)))
                if (card) Text(stringResource(R.string.panel_card_adjust_warning), color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            SheetAction(onClick = { confirming = false; actions.onAdjust(account.id, divergence.differenceCents) }) { Text(stringResource(R.string.panel_divergence_adjust)) }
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
        if (panel.state != DataState.AVAILABLE) Tag(stringResource(panel.state.label()), warn = true)
        PanelNote(snapshot?.bankUpdatedAt?.let { stringResource(R.string.panel_bank_updated, formatMoment(it)) } ?: stringResource(R.string.panel_bank_updated_unknown))
        SheetAction(onClick = { expanded = !expanded }) { Text(stringResource(if (expanded) R.string.loan_details_hide else R.string.loan_details)) }
        if (expanded) {
            if (panel.state == DataState.AVAILABLE) TextLine(stringResource(R.string.panel_sync_state), stringResource(panel.state.label()))
            snapshot?.balanceReadAt?.let { PanelNote(stringResource(R.string.panel_balance_read, formatMoment(it))) }
            snapshot?.fetchedAt?.let { PanelNote(stringResource(R.string.panel_read_at, formatMoment(it))) }
            if (snapshot != null) PanelNote(snapshot.consentExpiresAt?.let { stringResource(R.string.panel_consent_until, formatMoment(it)) } ?: stringResource(R.string.panel_consent_unknown))
            PanelNote(stringResource(R.string.panel_sync_cache_note))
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
