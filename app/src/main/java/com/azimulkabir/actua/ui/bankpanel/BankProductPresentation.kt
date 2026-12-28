package com.azimulkabir.actua.ui.bankpanel

import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.bank.institution.Institution
import com.azimulkabir.actua.data.bank.institution.Institutions
import com.azimulkabir.actua.data.bank.institution.PotSource
import com.azimulkabir.actua.data.bank.institution.PotView

internal fun Institution.fundsTabLabel(): Int =
    if (id == Institutions.MERCADO_PAGO.id) R.string.panel_tab_pots else R.string.panel_tab_reserves

/** Never add unlike products together; some banks report the same reserve as an investment.
 * Keep explicit zero, but not unpriced, missing, or foreign-currency values, as a reported total. */
internal data class FundGroup(val source: PotSource, val positions: List<PotView>) {
    val label: Int get() = if (source == PotSource.INVESTMENT) R.string.diag_investments else R.string.diag_reserved
    val total: Long? get() = if (positions.isNotEmpty() && positions.all { it.counts }) positions.sumOf { it.balanceCents } else null
}

internal fun listedFundGroups(pots: List<PotView>): List<FundGroup> =
    pots.filter { it.source != PotSource.LOCAL && !(it.missing && it.settings.closed) }
        .groupBy { it.source }.map { (source, positions) -> FundGroup(source, positions) }

internal fun PotView.fallbackLabel(): Int = when (source) {
    PotSource.INVESTMENT -> R.string.home_account_investment
    PotSource.RESERVED -> R.string.panel_unnamed_reserve
    PotSource.LOCAL -> R.string.panel_pot_unnamed
}
