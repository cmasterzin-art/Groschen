package com.azimulkabir.actua.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.bank.institution.HomeBank
import com.azimulkabir.actua.data.bank.institution.HomeDoubt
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
fun NetWorthSection(bank: HomeBank, hideDecimals: Boolean, onClick: () -> Unit) {
    Column(Modifier.testTag(HomeSection.NET_WORTH.blockTag)) {
        DashboardSectionHeader(stringResource(HomeSection.NET_WORTH.titleRes))
        CollapsibleBody {
            DashboardSurface {
                bank.totalCents?.let { Line(stringResource(R.string.home_net_worth), it, hideDecimals, onClick, bold = true); DashboardDivider() }
                Line(stringResource(R.string.home_worth_accounts), bank.accountsCents, hideDecimals, onClick)
                if (bank.potsCents != 0L) Line(stringResource(R.string.cofrinhos_title), bank.potsCents, hideDecimals, onClick)
                if (bank.potsInsideCents != 0L) Line(stringResource(R.string.home_worth_inside), bank.potsInsideCents, hideDecimals, onClick)
                if (bank.debtsCents != 0L) Line(stringResource(R.string.home_worth_debts), -bank.debtsCents, hideDecimals, onClick)
                bank.doubts.forEach { Note(stringResource(when (it) {
                    HomeDoubt.RESERVED_RELATION -> R.string.home_doubt_reserved
                    HomeDoubt.UNKNOWN_AMOUNT -> R.string.home_doubt_amount
                    HomeDoubt.LOANS -> R.string.home_doubt_loans
                    HomeDoubt.DEBT_TWICE -> R.string.home_doubt_debt
                })) }
                Updated(bank)
            }
        }
    }
}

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
                    Line(stringResource(R.string.home_other_pots) + " (" + rest.size + ")", rest.filter { it.counts }.sumOf { it.balanceCents }, hideDecimals, onClick)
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
                if (bank.pastDue > 0) Note(stringResource(R.string.loan_past_due, bank.pastDue), MaterialTheme.colorScheme.error)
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
            }
        }
    }
}

@Composable
private fun Updated(bank: HomeBank) {
    bank.updatedAt?.let { Note(stringResource(R.string.panel_bank_updated, formatMoment(it)) + if (bank.stale) " · " + stringResource(com.azimulkabir.actua.data.bank.institution.DataState.STALE.label()) else "") }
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
