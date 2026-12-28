package com.azimulkabir.actua.ui.bankpanel

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.azimulkabir.actua.ui.components.BalanceVisibility
import com.azimulkabir.actua.R
import com.azimulkabir.actua.ui.components.SheetAction
import com.azimulkabir.actua.data.bank.institution.BankPanel
import com.azimulkabir.actua.data.bank.institution.BillStatus
import com.azimulkabir.actua.data.bank.institution.BillView
import com.azimulkabir.actua.data.bank.institution.DataState
import com.azimulkabir.actua.data.bank.institution.CardAbsence
import com.azimulkabir.actua.data.bank.institution.CardPanel
import com.azimulkabir.actua.data.bank.institution.InstallmentPlan
import com.azimulkabir.actua.ui.components.formatDate
import java.time.LocalDate

internal fun LazyListScope.cards(panel: BankPanel, hideDecimals: Boolean, today: LocalDate, actions: BankPanelActions, onOpenRow: (String) -> Unit, selectedId: String?) {
    panel.cardAbsence?.let { why ->
        item("no-card") {
            PanelCard {
                PanelTitle(stringResource(R.string.card_none_title))
                PanelNote(stringResource(when (why) {
                    CardAbsence.NOT_PROVIDED -> R.string.card_not_provided
                    CardAbsence.NOT_AUTHORIZED -> R.string.card_not_authorized
                    CardAbsence.TEMPORARY -> R.string.card_temporary
                    CardAbsence.UNKNOWN -> R.string.card_unknown
                }))
            }
        }
    }
    panel.cards.filter { it.account.id == selectedId }.forEach { card ->
        val id = card.account.id
        item("limit-$id") { LimitCard(card, hideDecimals, actions) }
        item("open-$id") {
            PanelCard {
                PanelTitle(stringResource(R.string.panel_card_open_bill))
                MoneyLine(stringResource(R.string.panel_card_open_sum), card.openBillCents, hideDecimals, bold = true)
                PanelNote(stringResource(if (panel.institution.pendingBillEstimate && card.openBillCents != null) R.string.panel_card_open_note else R.string.panel_card_open_not_shared))
                card.figures?.dueDay?.let { TextLine(stringResource(R.string.panel_card_due), formatDay(it)) }
                card.figures?.closeDay?.let { TextLine(stringResource(R.string.panel_card_close), formatDay(it)) }
            }
        }
        item("bills-$id") {
            PanelCard {
                PanelTitle(stringResource(R.string.panel_card_bills))
                if (card.bills.isEmpty()) PanelNote(stringResource(card.billsState.label()))
                else if (card.billsState == DataState.ERROR) PanelNote(stringResource(DataState.STALE.label()))
                card.bills.forEach { BillLine(it, hideDecimals, today) }
                if (card.bills.isNotEmpty()) PanelNote(stringResource(R.string.panel_card_bills_note))
            }
        }
        if (card.plans.isNotEmpty()) {
            item("plans-title-$id") {
                PanelCard {
                    PanelTitle(stringResource(R.string.panel_installments))
                    MoneyLine(stringResource(R.string.panel_installments_remaining), card.plans.sumOf { it.remainingCents }, hideDecimals, bold = true)
                    card.futureInstallments.take(12).forEach { (month, cents) -> MoneyLine(formatMonth(month), cents, hideDecimals) }
                    PanelNote(stringResource(R.string.panel_installments_note))
                }
            }
            card.plans.forEachIndexed { index, plan -> item("plan-$id-$index-${plan.imported.first().id}") { PlanCard(plan, hideDecimals) } }
        }
        if (card.payments.isNotEmpty()) item("payments-$id") {
            PanelCard {
                PanelTitle(stringResource(R.string.panel_card_payments))
                card.payments.take(12).forEach { row -> StatementLine(row, hideDecimals) { onOpenRow(row.id) } }
                PanelNote(stringResource(R.string.panel_card_payments_note))
            }
        }
    }
}

@Composable
private fun LimitCard(card: CardPanel, hideDecimals: Boolean, actions: BankPanelActions) {
    val figures = card.figures
    PanelCard {
        PanelTitle(card.account.name)
        listOfNotNull(figures?.brand, figures?.level).joinToString(" ").takeIf(String::isNotBlank)?.let { PanelNote(it) }
        MoneyLine(stringResource(R.string.panel_card_limit), figures?.limitCents, hideDecimals)
        MoneyLine(stringResource(R.string.panel_card_used), figures?.usedCents, hideDecimals)
        MoneyLine(stringResource(R.string.panel_card_available), figures?.availableCents, hideDecimals, bold = true)
        val limit = figures?.limitCents
        val used = figures?.usedCents
        if (!BalanceVisibility.hidden && limit != null && limit > 0 && used != null) {
            val percent = (used * 100 / limit).coerceIn(0, 100)
            val text = stringResource(R.string.panel_card_used_percent, percent.toInt())
            LinearProgressIndicator(progress = { percent / 100f }, modifier = Modifier.fillMaxWidth().semantics { contentDescription = text })
        }
        PanelNote(stringResource(R.string.panel_card_used_note))
        val dated = card.bills.firstOrNull { it.bill.closeDay != null }?.bill
        if (dated != null) SheetAction(onClick = {
            actions.onUseCardData(card.account.id, requireNotNull(dated.closeDay) % 100, dated.dueDay % 100, limit)
        }) { Text(stringResource(R.string.panel_card_use_dates)) }
        SheetAction(onClick = { actions.onOpenRegister(card.account.id) }) { Text(stringResource(R.string.panel_open_register)) }
    }
}

@Composable
private fun BillLine(view: BillView, hideDecimals: Boolean, today: LocalDate) {
    val bill = view.bill
    // The newest bill's payment is only known once the next one closes.
    val status = stringResource(view.status.label())
    MoneyLine(stringResource(R.string.panel_card_due_on, formatDay(bill.dueDay)) + " · " + status, bill.totalCents, hideDecimals)
    if (view.status == BillStatus.PARTIAL) MoneyLine(stringResource(R.string.panel_bill_paid_amount), view.paidCents, hideDecimals)
    if (bill.minimumCents != null && com.azimulkabir.actua.data.bank.institution.day(bill.dueDay) >= today)
        MoneyLine(stringResource(R.string.panel_bill_minimum), bill.minimumCents, hideDecimals)
}

@Composable
private fun PlanCard(plan: InstallmentPlan, hideDecimals: Boolean) {
    var expanded by rememberSaveable(plan.imported.first().id) { mutableStateOf(false) }
    PanelCard(onClick = { expanded = !expanded }) {
        Text(plan.merchant, style = MaterialTheme.typography.titleSmall)
        MoneyLine(stringResource(R.string.panel_plan_current, plan.current, plan.total), plan.installmentCents, hideDecimals)
        MoneyLine(stringResource(if (plan.purchaseIsEstimate) R.string.panel_plan_total_calculated else R.string.panel_plan_total), plan.purchaseCents, hideDecimals)
        MoneyLine(stringResource(R.string.panel_plan_remaining), plan.remainingCents, hideDecimals, bold = true)
        if (plan.ambiguous) PanelNote(stringResource(R.string.panel_plan_ambiguous))
        if (expanded) {
            plan.imported.forEach { MoneyLine("${it.info.number}/${plan.total} · ${formatDate(it.date)} · " + stringResource(R.string.panel_plan_imported), -it.amountCents, hideDecimals) }
            plan.projected.forEach { MoneyLine("${it.number}/${plan.total} · ${formatMonth(it.month)} · " + stringResource(R.string.panel_plan_projected), it.cents, hideDecimals) }
        }
    }
}
