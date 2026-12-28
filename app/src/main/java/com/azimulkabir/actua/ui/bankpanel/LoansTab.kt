package com.azimulkabir.actua.ui.bankpanel

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.azimulkabir.actua.R
import com.azimulkabir.actua.ui.components.SheetAction
import com.azimulkabir.actua.data.bank.institution.BankPanel
import com.azimulkabir.actua.data.bank.institution.DataState
import com.azimulkabir.actua.data.bank.institution.LoanContract
import com.azimulkabir.actua.data.bank.institution.LoanDue
import com.azimulkabir.actua.data.bank.institution.LoanPaymentMatch
import com.azimulkabir.actua.data.bank.institution.LoanStatus
import com.azimulkabir.actua.data.bank.institution.LoansSummary
import com.azimulkabir.actua.data.bank.institution.StatementReader
import com.azimulkabir.actua.ui.components.formatDate
import java.time.LocalDate

/** The contracts the connection sent. Every figure is the bank's, or says it is an estimate. */
internal fun LazyListScope.loans(panel: BankPanel, hideDecimals: Boolean, today: LocalDate, actions: BankPanelActions) {
    val summary = LoansSummary.of(panel.loans, today)
    item("loans-total") {
        PanelCard {
            PanelTitle(stringResource(R.string.loan_title))
            if (summary.all.isEmpty()) {
                PanelNote(stringResource(if (panel.loansState == DataState.ERROR) R.string.loan_error else R.string.loan_empty))
                return@PanelCard
            }
            if (panel.loansState == DataState.ERROR) PanelNote(stringResource(R.string.loan_error), MaterialTheme.colorScheme.error)
            if (summary.active.isNotEmpty()) {
                MoneyLine(stringResource(R.string.loan_outstanding), summary.outstandingCents.takeIf { summary.withoutOutstanding == 0 && summary.unknown.isEmpty() }, hideDecimals, bold = true)
                if (summary.withoutOutstanding > 0) PanelNote(stringResource(R.string.loan_without_debt, summary.withoutOutstanding))
                MoneyLine(stringResource(R.string.loan_monthly), summary.monthlyCents.takeIf { summary.withoutMonthly == 0 && summary.unknown.isEmpty() }, hideDecimals)
                summary.next?.let { (_, due) -> DueLine(stringResource(R.string.loan_next), due, hideDecimals) }
                if (summary.pastDue > 0) PanelNote(stringResource(R.string.loan_past_due, summary.pastDue), MaterialTheme.colorScheme.error)
            }
            TextLine(stringResource(R.string.loan_active), summary.active.size.toString())
            if (summary.unknown.isNotEmpty()) TextLine(stringResource(R.string.loan_unknown), summary.unknown.size.toString())
            TextLine(stringResource(R.string.loan_settled), summary.settled.size.toString())
        }
    }
    summary.all.forEach { loan -> item("loan-" + loan.id) { LoanCard(loan, panel, hideDecimals, today, actions) } }
}

@Composable
internal fun DueLine(label: String, due: LoanDue, hideDecimals: Boolean) {
    val date = formatDate(due.date) + if (due.projected) " (" + stringResource(R.string.loan_projected) + ")" else ""
    MoneyLine("$label · $date", due.cents, hideDecimals)
}

@Composable
internal fun LoanContract.title(): String = product ?: type?.replace('_', ' ')?.lowercase()?.replaceFirstChar { it.titlecase() } ?: stringResource(R.string.loan_unnamed)

@Composable
private fun LoanCard(loan: LoanContract, panel: BankPanel, hideDecimals: Boolean, today: LocalDate, actions: BankPanelActions) {
    var open by rememberSaveable(loan.id) { mutableStateOf(false) }
    val status = loan.status(today)
    PanelCard {
        PanelTitle(loan.title())
        Row {
            Tag(stringResource(when (status) { LoanStatus.ACTIVE -> R.string.loan_status_active; LoanStatus.SETTLED -> R.string.loan_status_settled; LoanStatus.UNKNOWN -> R.string.loan_unknown }), warn = status == LoanStatus.UNKNOWN)
        }
        // Named only when the contract itself says so: the connection may bring other lenders' products.
        if (" mercado credito " in " " + StatementReader.words(loan.product.orEmpty()) + " ") PanelNote("Mercado Crédito")
        if (status != LoanStatus.SETTLED) MoneyLine(stringResource(R.string.loan_outstanding), loan.outstandingCents, hideDecimals, bold = true)
        val upcoming = loan.upcoming(today)
        upcoming.firstOrNull()?.let { DueLine(stringResource(R.string.loan_next), it, hideDecimals) }
        loan.pastDue?.takeIf { it > 0 }?.let { PanelNote(stringResource(R.string.loan_past_due, it), MaterialTheme.colorScheme.error) }
        loan.settlementDay?.takeIf { status == LoanStatus.SETTLED }?.let { TextLine(stringResource(R.string.loan_settled_on), formatDay(it)) }
        if (open) LoanDetails(loan, upcoming, panel, hideDecimals, actions)
        SheetAction(onClick = { open = !open }) { Text(stringResource(if (open) R.string.loan_details_hide else R.string.loan_details)) }
    }
}

@Composable
private fun LoanDetails(loan: LoanContract, upcoming: List<LoanDue>, panel: BankPanel, hideDecimals: Boolean, actions: BankPanelActions) {
    TextLine(stringResource(R.string.pot_institution_label), panel.institution.displayName)
    loan.contractCents?.let { MoneyLine(stringResource(R.string.loan_contracted), it, hideDecimals) }
    loan.contractDay?.let { TextLine(stringResource(R.string.loan_contract_date), formatDay(it)) }
    loan.dueDay?.let { TextLine(stringResource(R.string.loan_end), formatDay(it)) }
    loan.installments?.let { total ->
        TextLine(stringResource(R.string.loan_installments), total.toString())
        if (loan.paid != null && loan.due != null && loan.pastDue != null) {
            PanelNote(stringResource(R.string.loan_counts, loan.paid, loan.due, loan.pastDue))
        }
    }
    loan.installmentCents?.let { MoneyLine(stringResource(R.string.loan_installment_value), it, hideDecimals) }
    loan.rates.forEach { rate ->
        val percent = rate.fixedPercent?.takeIf { it > 0 } ?: return@forEach
        val text = plainPercent(percent)
        TextLine(stringResource(R.string.loan_rate), when (rate.monthly) {
            true -> stringResource(R.string.loan_per_month, text)
            false -> stringResource(R.string.loan_per_year, text)
            null -> "$text%"
        })
    }
    loan.cetPercent?.let { TextLine(stringResource(R.string.loan_cet), plainPercent(it) + "%") }
    if (upcoming.size > 1) {
        PanelTitle(stringResource(R.string.loan_upcoming))
        upcoming.forEach { due -> MoneyLine(formatDate(due.date) + if (due.projected) " (" + stringResource(R.string.loan_projected) + ")" else "", due.cents, hideDecimals) }
    }
    if (upcoming.any { it.projected }) PanelNote(stringResource(R.string.loan_projected_note))
    val payments = panel.loanPayments.filter { it.loanId == loan.id }.sortedByDescending { it.payment.day ?: 0 }
    if (payments.isNotEmpty()) {
        PanelTitle(stringResource(R.string.loan_payments))
        MoneyLine(stringResource(R.string.loan_paid_total), loan.paidCents, hideDecimals)
        payments.forEach { PaymentLine(it, panel, hideDecimals, actions) }
    }
}

@Composable
private fun PaymentLine(match: LoanPaymentMatch, panel: BankPanel, hideDecimals: Boolean, actions: BankPanelActions) {
    var choosing by rememberSaveable(match.key) { mutableStateOf(false) }
    MoneyLine(match.payment.day?.let { formatDay(it) } ?: stringResource(R.string.panel_state_not_reported), match.payment.cents, hideDecimals)
    if (match.payment.extra) PanelNote(stringResource(R.string.loan_extra))
    when {
        match.rowId != null -> PanelNote(stringResource(R.string.loan_in_statement))
        match.candidates.isNotEmpty() -> SheetAction(onClick = { choosing = true }) { Text(stringResource(R.string.loan_find)) }
    }
    if (match.confirmedByUser) SheetAction(onClick = { actions.onLoanPayment(match.key, null) }) { Text(stringResource(R.string.pot_continue_undo)) }
    if (choosing) AlertDialog(
        onDismissRequest = { choosing = false },
        title = { Text(stringResource(R.string.loan_find)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                panel.rows.filter { it.id in match.candidates }.forEach { row -> StatementLine(row, hideDecimals) { choosing = false; actions.onLoanPayment(match.key, row.id) } }
                SheetAction(onClick = { choosing = false; actions.onLoanPayment(match.key, "") }) { Text(stringResource(R.string.panel_refund_none)) }
            }
        },
        confirmButton = { TextButton(onClick = { choosing = false }) { Text(stringResource(R.string.action_cancel)) } },
    )
}
