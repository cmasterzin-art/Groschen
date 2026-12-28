package com.azimulkabir.actua.ui.bankpanel

import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.bank.institution.Institutions
import com.azimulkabir.actua.data.bank.institution.PotAmount
import com.azimulkabir.actua.data.bank.institution.PotSettings
import com.azimulkabir.actua.data.bank.institution.PotSource
import com.azimulkabir.actua.data.bank.institution.PotView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BankProductPresentationTest {
    private fun position(key: String, source: PotSource, cents: Long, amount: PotAmount = PotAmount.KNOWN) =
        PotView(key, source, key, cents, PotSettings(key), "fixture", amount = amount)

    @Test fun bankReportedZeroIsNotAMissingValue() {
        val priced = position("reported", PotSource.INVESTMENT, 0L)
        assertEquals(0L, listedFundGroups(listOf(priced)).single().total)
        for (unpriced in listOf(PotAmount.MISSING, PotAmount.OTHER_CURRENCY)) {
            assertNull(listedFundGroups(listOf(priced.copy(amount = unpriced))).single().total)
            assertNull(listedFundGroups(listOf(priced.copy(balanceCents = 3200L), priced.copy(key = "other", amount = unpriced))).single().total)
        }
    }

    @Test fun aReserveAndAnInvestmentNeverBecomeOneCombinedConfirmedBalance() {
        val positions = listOf(position("reserve", PotSource.RESERVED, 500L),
            position("investment", PotSource.INVESTMENT, 500L), position("budget-only", PotSource.LOCAL, 500L))
        val groups = listedFundGroups(positions)
        assertEquals(mapOf(PotSource.RESERVED to 500L, PotSource.INVESTMENT to 500L), groups.associate { it.source to it.total })
    }

    @Test fun onlyMercadoPagoUsesItsOriginalProductTab() {
        assertEquals(R.string.panel_tab_pots, Institutions.MERCADO_PAGO.fundsTabLabel())
        for (bank in listOf(Institutions.NUBANK, Institutions.ITAU)) {
            assertEquals(R.string.panel_tab_reserves, bank.fundsTabLabel())
        }
    }
}
