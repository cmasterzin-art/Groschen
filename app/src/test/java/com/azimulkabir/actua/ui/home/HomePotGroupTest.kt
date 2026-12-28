package com.azimulkabir.actua.ui.home

import com.azimulkabir.actua.data.bank.institution.PotAmount
import com.azimulkabir.actua.data.bank.institution.PotSettings
import com.azimulkabir.actua.data.bank.institution.PotSource
import com.azimulkabir.actua.data.bank.institution.PotView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomePotGroupTest {
    private fun pot(key: String, cents: Long, amount: PotAmount = PotAmount.KNOWN) =
        PotView(key, PotSource.RESERVED, key, cents, PotSettings(key), "synthetic", amount = amount)

    @Test fun aKnownZeroIsDifferentFromNoObservations() {
        assertNull(emptyList<PotView>().confirmedPotTotal())
        assertEquals(0L, listOf(pot("zero", 0)).confirmedPotTotal()!!)
    }

    @Test fun aGroupOnlyHasAFigureIfAllItsAmountsCanBeCountedTogether() {
        val known = pot("known", 12345)
        assertEquals(12546L, listOf(known, pot("another", 201)).confirmedPotTotal()!!)
        assertNull(listOf(known, pot("missing", 0, PotAmount.MISSING)).confirmedPotTotal())
        assertNull(listOf(known, pot("other currency", 800, PotAmount.OTHER_CURRENCY)).confirmedPotTotal())
    }
}
