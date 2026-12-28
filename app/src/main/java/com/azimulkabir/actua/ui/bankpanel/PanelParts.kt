package com.azimulkabir.actua.ui.bankpanel

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.bank.institution.BalanceConfidence
import com.azimulkabir.actua.data.bank.institution.BillStatus
import com.azimulkabir.actua.data.bank.institution.DataState
import com.azimulkabir.actua.data.bank.institution.DivergenceCause
import com.azimulkabir.actua.data.bank.institution.Ecosystem
import com.azimulkabir.actua.data.bank.institution.OperationKind
import com.azimulkabir.actua.data.bank.institution.PanelRow
import com.azimulkabir.actua.data.bank.institution.PotSource
import com.azimulkabir.actua.ui.components.BalanceVisibility
import com.azimulkabir.actua.ui.components.formatDate
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.theme.AmountTypography
import com.azimulkabir.actua.ui.theme.Spacing
import com.azimulkabir.actua.ui.theme.success
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@StringRes
internal fun DataState.label(): Int = when (this) {
    DataState.AVAILABLE -> R.string.panel_state_available
    DataState.UNAVAILABLE -> R.string.panel_state_unavailable
    DataState.NOT_REPORTED -> R.string.panel_state_not_reported
    DataState.EMPTY -> R.string.panel_state_empty
    DataState.ERROR -> R.string.panel_state_error
    DataState.CONSENT_EXPIRED -> R.string.panel_state_consent_expired
    DataState.STALE -> R.string.panel_state_stale
    DataState.AWAITING_VALIDATION -> R.string.panel_state_awaiting_validation
}

@StringRes
fun OperationKind.label(): Int = when (this) {
    OperationKind.PIX_IN -> R.string.panel_kind_pix_in
    OperationKind.PIX_OUT -> R.string.panel_kind_pix_out
    OperationKind.PIX_QR -> R.string.panel_kind_pix_qr
    OperationKind.OWN_TRANSFER -> R.string.panel_kind_own_transfer
    OperationKind.TRANSFER_IN -> R.string.panel_kind_transfer_in
    OperationKind.TRANSFER_OUT -> R.string.panel_kind_transfer_out
    OperationKind.DEBIT_PURCHASE -> R.string.panel_kind_debit
    OperationKind.CREDIT_PURCHASE -> R.string.panel_kind_credit
    OperationKind.BOLETO -> R.string.panel_kind_boleto
    OperationKind.SUBSCRIPTION -> R.string.panel_kind_subscription
    OperationKind.APPLICATION -> R.string.panel_kind_application
    OperationKind.REDEMPTION -> R.string.panel_kind_redemption
    OperationKind.YIELD -> R.string.panel_kind_yield
    OperationKind.REFUND -> R.string.panel_kind_refund
    OperationKind.CASHBACK -> R.string.panel_kind_cashback
    OperationKind.FEE -> R.string.panel_kind_fee
    OperationKind.CARD_PAYMENT -> R.string.panel_kind_card_payment
    OperationKind.LOAN -> R.string.panel_kind_loan
    OperationKind.SALARY -> R.string.panel_kind_salary
    OperationKind.CASH -> R.string.panel_kind_cash
    OperationKind.OTHER -> R.string.panel_kind_other
}

@StringRes
internal fun DivergenceCause.label(): Int = when (this) {
    DivergenceCause.INVESTED_COUNTED_TWICE -> R.string.panel_cause_invested_twice
    DivergenceCause.INVESTED_RELATION_UNKNOWN -> R.string.panel_cause_invested_unknown
    DivergenceCause.CARD_USED_LIMIT -> R.string.panel_cause_card_limit
    DivergenceCause.VANISHED_ROWS -> R.string.panel_cause_vanished
    DivergenceCause.PENDING_ROWS -> R.string.panel_cause_pending
    DivergenceCause.BLOCKED_MONEY -> R.string.panel_cause_blocked
    DivergenceCause.STALE_DATA -> R.string.panel_cause_stale
    DivergenceCause.MISSING_MOVEMENT -> R.string.panel_cause_missing
}

@StringRes
internal fun BalanceConfidence.label(): Int = when (this) {
    BalanceConfidence.CONFIRMED -> R.string.panel_origin_bank
    BalanceConfidence.USER_CONFIRMED -> R.string.panel_origin_user
    BalanceConfidence.ESTIMATED -> R.string.panel_origin_estimated
}

@StringRes
internal fun PotSource.label(): Int = when (this) {
    PotSource.INVESTMENT -> R.string.panel_pot_source_investment
    PotSource.RESERVED -> R.string.panel_pot_source_reserved
    PotSource.LOCAL -> R.string.panel_pot_source_local
}

@StringRes
internal fun BillStatus.label(): Int = when (this) {
    BillStatus.PAID -> R.string.panel_bill_paid
    BillStatus.PARTIAL -> R.string.panel_bill_partial
    BillStatus.UNPAID -> R.string.panel_bill_unpaid
    BillStatus.UNKNOWN -> R.string.panel_bill_unknown
}

/** Service names, the same in every language. */
internal fun Ecosystem.label(): String = when (this) {
    Ecosystem.MERCADO_LIVRE -> "Mercado Livre"
    Ecosystem.MELI_PLUS -> "Meli+"
    Ecosystem.MERCADO_CREDITO -> "Mercado Crédito"
}

internal fun formatMoment(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).let { formatDate(it.toLocalDate()) + " " + it.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)) }

internal fun formatDay(yyyymmdd: Int): String = formatDate(LocalDate.of(yyyymmdd / 10000, yyyymmdd / 100 % 100, yyyymmdd % 100))

internal fun formatMonth(month: YearMonth): String = month.format(DateTimeFormatter.ofPattern("MMM yyyy")).replaceFirstChar { it.titlecase() }

@Composable
internal fun PanelCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier.fillMaxWidth().let { if (onClick != null) it.clickable(role = Role.Button, onClick = onClick) else it },
    ) {
        Column(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) { content() }
    }
}

@Composable
internal fun PanelTitle(text: String) =
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })

@Composable
internal fun PanelNote(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) =
    Text(text, style = MaterialTheme.typography.bodySmall, color = color)

/** A label with its amount in aligned digits. [cents] null reads "not reported", never zero. */
@Composable
internal fun MoneyLine(label: String, cents: Long?, hideDecimals: Boolean, bold: Boolean = false, color: Color = Color.Unspecified, signed: Boolean = false) =
    TextLine(
        label, if (cents == null) stringResource(R.string.panel_state_not_reported) else formatMoneyCents(cents, hideDecimals, showPositiveSign = signed && cents != 0L),
        bold && cents != null, if (cents == null || BalanceVisibility.hidden) MaterialTheme.colorScheme.onSurfaceVariant else if (cents == 0L) Color.Unspecified else color,
    )

@Composable
internal fun TextLine(label: String, value: String, bold: Boolean = false, color: Color = Color.Unspecified) {
    val labelStyle = MaterialTheme.typography.bodyMedium
    val valueStyle = AmountTypography.rowAmount.copy(fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium)
    if (LocalDensity.current.fontScale >= 1.25f) {
        // With enlarged text the label must not be squeezed away by a long amount on a narrow phone.
        Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
            Text(label, style = labelStyle, fontWeight = if (bold) FontWeight.SemiBold else null)
            Text(value, style = valueStyle, color = color)
        }
    } else {
        Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = labelStyle, fontWeight = if (bold) FontWeight.SemiBold else null, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(Spacing.md))
            Text(value, style = valueStyle, color = color)
        }
    }
}

/** Where a figure comes from, or a connection's state. Text, not color alone. */
@Composable
internal fun Tag(text: String, warn: Boolean = false) {
    val color = if (warn) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
    Surface(shape = RoundedCornerShape(50), color = Color.Transparent, border = BorderStroke(1.dp, color.copy(alpha = 0.6f))) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = color, modifier = Modifier.padding(horizontal = Spacing.sm, vertical = 2.dp))
    }
}

@Composable
internal fun StatementLine(row: PanelRow, hideDecimals: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick).padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(row.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val kind = stringResource(row.reading.kind.label())
            val installment = row.reading.installment?.let { " " + it.number + "/" + it.total }.orEmpty()
            PanelNote(listOfNotNull(kind + installment, row.reading.ecosystem?.label(), formatDate(row.date)).joinToString(" · "))
        }
        Spacer(Modifier.width(Spacing.sm))
        Text(
            formatMoneyCents(row.amountCents, hideDecimals, showPositiveSign = true), style = AmountTypography.rowAmount,
            color = statementAmountColor(MaterialTheme.colorScheme, row.amountCents, BalanceVisibility.hidden, MaterialTheme.colorScheme.success),
        )
    }
}

/** A hidden amount must not retain the sign through its color. */
internal fun statementAmountColor(scheme: ColorScheme, cents: Long, hidden: Boolean, positiveColor: Color): Color = when {
    hidden -> scheme.onSurfaceVariant
    cents > 0L -> positiveColor
    else -> scheme.onSurface
}
