package com.azimulkabir.actua.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.azimulkabir.actua.R
import com.azimulkabir.actua.model.Account
import com.azimulkabir.actua.model.Transaction
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.theme.Spacing
import java.time.YearMonth

/** What the cofrinhos hold and, in one month, how much went in, came out and was earned. */
data class CofrinhosSummary(val totalCents: Long, val inCents: Long, val outCents: Long, val yieldCents: Long)

/**
 * Null without an open cofrinho. Yield rows (see [Transaction.isYield]) count as yield; other rows
 * count as money in when positive and money out when negative. The opening balance is neither.
 */
fun cofrinhosSummary(accounts: List<Account>, transactions: List<Transaction>, month: YearMonth): CofrinhosSummary? {
    val cofrinhos = accounts.filter { it.isCofrinho && !it.closed }
    if (cofrinhos.isEmpty()) return null
    val ids = cofrinhos.mapTo(HashSet()) { it.id }
    val prefix = "%04d%02d".format(month.year, month.monthValue)
    var moneyIn = 0L
    var moneyOut = 0L
    var earned = 0L
    transactions.asSequence()
        .filter { it.accountId in ids && !it.isUpcoming && !it.startingBalance && it.date.filter(Char::isDigit).startsWith(prefix) }
        .forEach {
            when {
                it.isYield -> earned += it.amountCents
                it.amountCents >= 0 -> moneyIn += it.amountCents
                else -> moneyOut -= it.amountCents
            }
        }
    return CofrinhosSummary(cofrinhos.sumOf { it.balanceCents }, moneyIn, moneyOut, earned)
}

/** Home's cofrinhos block: total saved, then this month's in, out and yield. A tap opens Accounts. */
@Composable
fun CofrinhosSection(summary: CofrinhosSummary, hideDecimals: Boolean, onAccountsClick: () -> Unit) {
    Column(Modifier.testTag(COFRINHOS_SECTION_TAG)) {
        DashboardSectionHeader(stringResource(R.string.cofrinhos_title))
        DashboardSurface {
            CofrinhoLine(stringResource(R.string.cofrinhos_total), summary.totalCents, hideDecimals, bold = true, onAccountsClick)
            DashboardDivider()
            CofrinhoLine(stringResource(R.string.cofrinhos_in), summary.inCents, hideDecimals, bold = false, onAccountsClick)
            CofrinhoLine(stringResource(R.string.cofrinhos_out), summary.outCents, hideDecimals, bold = false, onAccountsClick)
            CofrinhoLine(stringResource(R.string.cofrinhos_yield), summary.yieldCents, hideDecimals, bold = false, onAccountsClick)
        }
    }
}

@Composable
private fun CofrinhoLine(label: String, cents: Long, hideDecimals: Boolean, bold: Boolean, onClick: () -> Unit) {
    DashboardRow(onClick) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(Spacing.sm))
        Text(
            formatMoneyCents(cents, hideDecimals),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
        )
    }
}

internal const val COFRINHOS_SECTION_TAG = "home-cofrinhos"
