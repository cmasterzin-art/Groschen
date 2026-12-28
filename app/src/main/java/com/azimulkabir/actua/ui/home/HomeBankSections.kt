package com.azimulkabir.actua.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.bank.institution.HomeBank
import com.azimulkabir.actua.data.bank.institution.HomeDoubt
import com.azimulkabir.actua.data.bank.institution.PotView
import com.azimulkabir.actua.data.bank.institution.HomeQuestion
import com.azimulkabir.actua.data.bank.institution.ReservedRelation
import com.azimulkabir.actua.data.home.HomeSection
import com.azimulkabir.actua.ui.bankpanel.formatMoment
import com.azimulkabir.actua.ui.bankpanel.label
import com.azimulkabir.actua.ui.bankpanel.title
import com.azimulkabir.actua.ui.components.formatDate
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.theme.AmountTypography
import com.azimulkabir.actua.ui.theme.Spacing
import com.azimulkabir.actua.ui.theme.success

private const val SHOWN_POTS = 3
private const val SHOWN_DUES = 3

/** Accounts, cofrinhos and debts, with a total only when each part is certain. */
@Composable
fun NetWorthSection(
    bank: HomeBank, hideDecimals: Boolean, onReservedRelation: ((accountId: String, relation: ReservedRelation) -> Unit)? = null,
    onClick: () -> Unit,
) {
    var asking by rememberSaveable { mutableStateOf<String?>(null) }
    bank.questions.firstOrNull { it.accountId == asking }?.let { question ->
        ReservedQuestionDialog(question, hideDecimals, onDismiss = { asking = null }) { asking = null; onReservedRelation?.invoke(question.accountId, it) }
    }
    Column(Modifier.testTag(HomeSection.NET_WORTH.blockTag)) {
        DashboardSectionHeader(stringResource(HomeSection.NET_WORTH.titleRes))
        CollapsibleBody {
            DashboardSurface {
                val total = bank.totalCents
                if (total == null) {
                    TextRow(stringResource(R.string.worth_total), stringResource(R.string.worth_pending), onClick, bold = true)
                } else {
                    Line(stringResource(R.string.worth_total), total, hideDecimals, onClick, bold = true)
                }
                DashboardDivider()
                Line(stringResource(R.string.home_worth_accounts), bank.accountsCents, hideDecimals, onClick)
                if (bank.potsCents != 0L) Line(stringResource(R.string.cofrinhos_title), bank.potsCents, hideDecimals, onClick)
                if (bank.absentCents != 0L) Line(stringResource(R.string.worth_absent), bank.absentCents, hideDecimals, onClick)
                if (bank.potsInsideCents != 0L) Line(stringResource(R.string.home_worth_inside), bank.potsInsideCents, hideDecimals, onClick)
                if (bank.debtsCents != 0L) Line(stringResource(R.string.home_worth_debts), -bank.debtsCents, hideDecimals, onClick)
                bank.doubts.forEach { Note(stringResource(when (it) {
                    HomeDoubt.BALANCE -> R.string.worth_doubt_balance
                    HomeDoubt.ABSENT_POT -> R.string.worth_doubt_absent
                    HomeDoubt.RESERVED_RELATION -> R.string.home_doubt_reserved
                    HomeDoubt.UNKNOWN_AMOUNT -> R.string.home_doubt_amount
                    HomeDoubt.LOANS -> R.string.home_doubt_loans
                    HomeDoubt.DEBT_TWICE -> R.string.home_doubt_debt
                })) }
                if (onReservedRelation != null) bank.questions.forEach { question ->
                    FilledTonalButton(onClick = { asking = question.accountId }, modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm).testTag("confirmWorth")) {
                        Text(stringResource(R.string.worth_confirm_button))
                    }
                }
                Updated(bank)
            }
        }
    }
}

/** Each answer names the total it gives, which the user can check in the bank's app. */
@Composable
private fun ReservedQuestionDialog(question: HomeQuestion, hideDecimals: Boolean, onDismiss: () -> Unit, onAnswer: (ReservedRelation) -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.worth_question)) },
    text = {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text(question.accountName, style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.worth_note), style = MaterialTheme.typography.bodyMedium)
            question.readings.forEach { reading ->
                OutlinedButton(onClick = { onAnswer(reading.relation) }, modifier = Modifier.fillMaxWidth()) {
                    Column {
                        Text(stringResource(if (reading.relation == ReservedRelation.INCLUDED) R.string.worth_included else R.string.worth_additional))
                        Text(stringResource(R.string.worth_would_be, formatMoneyCents(reading.totalCents, hideDecimals)), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.worth_unknown)) } },
)

/** The largest cofrinhos, the rest as one line, and the month's yield. */
@Composable
fun MyCofrinhosSection(bank: HomeBank, hideDecimals: Boolean, onClick: () -> Unit) {
    Column(Modifier.testTag(HomeSection.MY_COFRINHOS.blockTag)) {
        DashboardSectionHeader(stringResource(HomeSection.MY_COFRINHOS.titleRes))
        CollapsibleBody {
            DashboardSurface {
                bank.pots.take(SHOWN_POTS).forEach { pot ->
                    val name = pot.name.ifBlank { stringResource(R.string.panel_pot_unnamed) }
                    if (pot.counts) Line(name, pot.balanceCents, hideDecimals, onClick) else TextRow(name, stringResource(R.string.panel_state_not_reported), onClick)
                }
                bank.pots.drop(SHOWN_POTS).takeIf { it.isNotEmpty() }?.let { rest ->
                    val label = stringResource(R.string.home_other_pots) + " (" + rest.size + ")"
                    val total = rest.confirmedPotTotal()
                    if (total == null) TextRow(label, stringResource(R.string.panel_state_not_reported), onClick)
                    else Line(label, total, hideDecimals, onClick)
                }
                if (bank.yieldMonth.confirmedCents != 0L) {
                    DashboardDivider()
                    Line(stringResource(R.string.panel_yield_month) + " · " + stringResource(R.string.panel_yield_confirmed).lowercase(), bank.yieldMonth.confirmedCents, hideDecimals, onClick, color = MaterialTheme.colorScheme.success)
                }
                Updated(bank)
            }
        }
    }
}

/** The next installment of each active contract. Projected dates say so. */
@Composable
fun CommitmentsSection(bank: HomeBank, hideDecimals: Boolean, onClick: () -> Unit) {
    Column(Modifier.testTag(HomeSection.COMMITMENTS.blockTag)) {
        DashboardSectionHeader(stringResource(HomeSection.COMMITMENTS.titleRes))
        CollapsibleBody {
            DashboardSurface {
                if (bank.pastDue > 0) {
                    com.azimulkabir.actua.ui.components.AttentionRow(
                        stringResource(R.string.loan_past_due, bank.pastDue), null,
                        modifier = Modifier.testTag("homeOverdueCommitments"), onClick = onClick,
                    )
                    if (bank.dues.isNotEmpty()) DashboardDivider()
                }
                bank.dues.take(SHOWN_DUES).forEach { (loan, due) ->
                    DashboardRow(onClick) {
                        Column(Modifier.weight(1f)) {
                            Text(loan.title(), style = MaterialTheme.typography.bodyLarge)
                            Text(
                                formatDate(due.date) + if (due.projected) " (" + stringResource(R.string.loan_projected) + ")" else "",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(Spacing.sm))
                        Text(due.cents?.let { formatMoneyCents(it, hideDecimals) } ?: stringResource(R.string.panel_state_not_reported), style = AmountTypography.rowAmount)
                    }
                }
                Updated(bank)
            }
        }
    }
}

/** A grouped label names every pot in the group; a known subtotal cannot stand in for all of them. */
internal fun List<PotView>.confirmedPotTotal(): Long? =
    if (isNotEmpty() && all { it.counts }) sumOf { it.balanceCents } else null

@Composable
private fun Updated(bank: HomeBank) {
    val whenReported = bank.updatedAt?.let { stringResource(R.string.panel_bank_updated, formatMoment(it)) }
        ?: stringResource(R.string.panel_bank_updated_unknown)
    val state = if (bank.stale) stringResource(com.azimulkabir.actua.data.bank.institution.DataState.STALE.label()) else null
    Note(listOfNotNull(whenReported, state).joinToString(" · "))
}

@Composable
private fun Note(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) =
    Text(text, style = MaterialTheme.typography.bodySmall, color = color, modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm))

@Composable
private fun Line(label: String, cents: Long, hideDecimals: Boolean, onClick: () -> Unit, bold: Boolean = false, color: Color = Color.Unspecified) =
    TextRow(label, formatMoneyCents(cents, hideDecimals), onClick, bold, color)

@Composable
private fun TextRow(label: String, value: String, onClick: () -> Unit, bold: Boolean = false, color: Color = Color.Unspecified) = DashboardRow(onClick) {
    Text(label, style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
    Spacer(Modifier.width(Spacing.sm))
    Text(value, style = if (bold) AmountTypography.headlineAmount else AmountTypography.rowAmount, color = color, fontWeight = if (bold) FontWeight.Bold else null, maxLines = 1)
}
