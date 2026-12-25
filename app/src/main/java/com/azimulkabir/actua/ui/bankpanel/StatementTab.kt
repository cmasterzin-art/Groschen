package com.azimulkabir.actua.ui.bankpanel

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.azimulkabir.actua.R
import com.azimulkabir.actua.ui.components.SheetAction
import com.azimulkabir.actua.data.bank.institution.BankPanel
import com.azimulkabir.actua.data.bank.institution.Evidence
import com.azimulkabir.actua.data.bank.institution.OperationAnswers
import com.azimulkabir.actua.data.bank.institution.OperationKind
import com.azimulkabir.actua.data.bank.institution.PanelRow
import com.azimulkabir.actua.data.bank.institution.RefundReview
import com.azimulkabir.actua.ui.components.formatDate
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.theme.Spacing

/** Kinds a person looks for together. */
internal enum class StatementFilter(val label: Int, val kinds: Set<OperationKind>?) {
    ALL(R.string.panel_filter_all, null),
    PIX(R.string.panel_filter_pix, setOf(OperationKind.PIX_IN, OperationKind.PIX_OUT, OperationKind.PIX_QR)),
    PIX_OUT(R.string.panel_kind_pix_out, setOf(OperationKind.PIX_OUT, OperationKind.PIX_QR)),
    PIX_IN(R.string.panel_kind_pix_in, setOf(OperationKind.PIX_IN)),
    TRANSFERS(R.string.panel_filter_transfers, setOf(OperationKind.OWN_TRANSFER, OperationKind.TRANSFER_IN, OperationKind.TRANSFER_OUT, OperationKind.CARD_PAYMENT)),
    PURCHASES(R.string.panel_filter_purchases, setOf(OperationKind.DEBIT_PURCHASE, OperationKind.CREDIT_PURCHASE, OperationKind.BOLETO, OperationKind.SUBSCRIPTION)),
    POTS(R.string.panel_tab_pots, setOf(OperationKind.APPLICATION, OperationKind.REDEMPTION)),
    YIELDS(R.string.panel_tab_yields, setOf(OperationKind.YIELD)),
    REFUNDS(R.string.panel_filter_refunds, setOf(OperationKind.REFUND, OperationKind.CASHBACK)),
    FEES(R.string.panel_filter_fees, setOf(OperationKind.FEE, OperationKind.LOAN)),
    ECOSYSTEM(R.string.panel_filter_ecosystem, null),
    OTHERS(R.string.panel_filter_others, setOf(OperationKind.OTHER, OperationKind.SALARY, OperationKind.CASH));

    fun matches(row: PanelRow): Boolean = when (this) {
        ALL -> true
        ECOSYSTEM -> row.reading.ecosystem != null
        else -> row.reading.kind in kinds.orEmpty()
    }
}

/** Rows shown at first and added by each "show more": a long history stays light. */
private const val PAGE = 60

internal fun LazyListScope.statement(panel: BankPanel, hideDecimals: Boolean, actions: BankPanelActions, onOpenRow: (String) -> Unit, onOpenPix: () -> Unit) {
    val review = panel.refunds.filter { it.purchase == null && !it.confirmedByUser && it.candidates.isNotEmpty() }
    if (review.isNotEmpty()) item("refund-review") { RefundReviewCard(review, hideDecimals, actions) }
    if (panel.pix.contacts.isNotEmpty()) item("pix-contacts") {
        PanelCard(onClick = onOpenPix) { PanelTitle(stringResource(R.string.pix_title)); PanelNote(panel.pix.contacts.take(3).joinToString(", ") { it.name }) }
    }
    item("statement") { StatementList(panel, hideDecimals, onOpenRow) }
}

@Composable
private fun StatementList(panel: BankPanel, hideDecimals: Boolean, onOpenRow: (String) -> Unit) {
    var filterName by rememberSaveable { mutableStateOf(StatementFilter.ALL.name) }
    var shown by rememberSaveable { mutableIntStateOf(PAGE) }
    val filter = StatementFilter.valueOf(filterName)
    // A chip only for what the statement has.
    val available = StatementFilter.entries.filter { it == StatementFilter.ALL || panel.rows.any(it::matches) }
    val rows = panel.rows.filter(filter::matches)
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            available.forEach {
                FilterChip(selected = it == filter, onClick = { filterName = it.name; shown = PAGE }, label = { Text(stringResource(it.label)) })
            }
        }
        PanelCard {
            if (rows.isEmpty()) PanelNote(stringResource(R.string.panel_state_empty))
            else MoneyLine(stringResource(R.string.panel_statement_sum, rows.size), rows.sumOf { it.amountCents }, hideDecimals, signed = true)
            rows.take(shown).forEach { row -> StatementLine(row, hideDecimals) { onOpenRow(row.id) } }
            if (rows.size > shown) SheetAction(onClick = { shown += PAGE }) { Text(stringResource(R.string.panel_show_more)) }
        }
    }
}

@Composable
private fun RefundReviewCard(reviews: List<RefundReview>, hideDecimals: Boolean, actions: BankPanelActions) {
    var choosing by rememberSaveable { mutableStateOf<String?>(null) }
    PanelCard {
        PanelTitle(stringResource(R.string.panel_refund_review))
        PanelNote(stringResource(R.string.panel_refund_review_note))
        reviews.forEach { StatementLine(it.refund, hideDecimals) { choosing = it.refund.id } }
    }
    reviews.firstOrNull { it.refund.id == choosing }?.let { review ->
        AlertDialog(
            onDismissRequest = { choosing = null },
            title = { Text(stringResource(R.string.panel_refund_which)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    review.candidates.forEach { purchase ->
                        StatementLine(purchase, hideDecimals) { choosing = null; actions.onAnswerRefund(review.refund.id, purchase.id) }
                    }
                    SheetAction(onClick = { choosing = null; actions.onAnswerRefund(review.refund.id, "") }) { Text(stringResource(R.string.panel_refund_none)) }
                }
            },
            confirmButton = { TextButton(onClick = { choosing = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

/** Everything known about one row, with the bank's own text untouched. */
@Composable
internal fun MovementDialog(row: PanelRow, panel: BankPanel, hideDecimals: Boolean, actions: BankPanelActions, onDismiss: () -> Unit) {
    val reading = row.reading
    var changing by rememberSaveable(row.id) { mutableStateOf(false) }
    if (changing) {
        KindDialog(row, actions, onDismiss)
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(row.title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                MoneyLine(stringResource(reading.kind.label()), row.amountCents, hideDecimals, bold = true, signed = true)
                TextLine(stringResource(R.string.panel_detail_date), formatDate(row.date))
                PanelNote(stringResource(when (reading.evidence) {
                    Evidence.USER -> R.string.detail_kind_user
                    Evidence.STRUCTURED -> R.string.panel_evidence_structured
                    Evidence.TEXT -> R.string.panel_evidence_text
                    Evidence.NONE -> R.string.panel_evidence_none
                }))
                TextLine(stringResource(R.string.panel_detail_status), stringResource(if (reading.pending) R.string.panel_detail_pending else R.string.panel_detail_posted))
                reading.ecosystem?.let { TextLine(stringResource(R.string.panel_detail_service), it.label()) }
                reading.maskedDocument?.let { TextLine(stringResource(R.string.panel_detail_document), it) }
                reading.installment?.let { TextLine(stringResource(R.string.panel_detail_installment), "${it.number}/${it.total}") }
                TextLine(stringResource(R.string.panel_detail_category), row.transaction.categoryName ?: stringResource(R.string.bank_categories_none))
                SheetAction(onClick = { changing = true }) { Text(stringResource(R.string.detail_change_kind)) }
                if (reading.original.isNotBlank()) {
                    PanelNote(stringResource(R.string.panel_detail_original))
                    Text(reading.original, style = MaterialTheme.typography.bodyMedium)
                }
                reading.reason?.let { PanelNote(stringResource(R.string.panel_detail_reason)); Text(it, style = MaterialTheme.typography.bodyMedium) }
                panel.refunds.firstOrNull { it.refund.id == row.id }?.let { refund ->
                    refund.purchase?.let { purchase ->
                        PanelNote(stringResource(R.string.panel_refund_of))
                        Text(purchase.title + " · " + formatDate(purchase.date) + " · " + formatMoneyCents(purchase.amountCents, hideDecimals), style = MaterialTheme.typography.bodyMedium)
                    }
                    if (refund.confirmedByUser) SheetAction(onClick = { onDismiss(); actions.onAnswerRefund(row.id, null) }) { Text(stringResource(R.string.panel_refund_undo)) }
                }
                panel.refunds.filter { it.purchase?.id == row.id }.forEach {
                    MoneyLine(stringResource(R.string.panel_refunded_on, formatDate(it.refund.date)), it.refund.amountCents, hideDecimals, signed = true)
                }
            }
        },
        confirmButton = { TextButton(onClick = { onDismiss(); actions.onEditTransaction(row.id) }) { Text(stringResource(R.string.panel_detail_edit)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.panel_close)) } },
    )
}

/** The user's own type for a row. The bank's text and fields stay, so it can always go back. */
@Composable
private fun KindDialog(row: PanelRow, actions: BankPanelActions, onDismiss: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.detail_change_kind)) },
    text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            if (row.reading.evidence == Evidence.USER) SheetAction(onClick = { onDismiss(); actions.onOperationKind(row.id, null) }) { Text(stringResource(R.string.detail_kind_undo)) }
            OperationAnswers.CHOICES.filter { it != row.reading.kind }.forEach { kind ->
                SheetAction(onClick = { onDismiss(); actions.onOperationKind(row.id, kind) }) { Text(stringResource(kind.label())) }
            }
        }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
)
