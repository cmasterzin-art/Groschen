package com.azimulkabir.actua.ui.theme

import com.azimulkabir.actua.ui.budget.budgetTableFlat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutStyleTest {
    @Test fun aMissingOrUnknownSavedValueIsCard() {
        assertEquals(LayoutStyle.Card, LayoutStyle.fromStored(null))
        assertEquals(LayoutStyle.Card, LayoutStyle.fromStored("rounded"))
    }

    @Test fun savedValuesRoundTrip() {
        LayoutStyle.entries.forEach { assertEquals(it, LayoutStyle.fromStored(it.stored)) }
    }

    @Test fun cardHonorsTheSavedBudgetTableChoice() {
        assertTrue(budgetTableFlat(flatTablePreference = true, layoutStyle = LayoutStyle.Card))
        assertFalse(budgetTableFlat(flatTablePreference = false, layoutStyle = LayoutStyle.Card))
    }

    @Test fun flatDrawsTheBudgetTableEdgeToEdgeWhateverTheSavedChoice() {
        assertTrue(budgetTableFlat(flatTablePreference = true, layoutStyle = LayoutStyle.Flat))
        assertTrue(budgetTableFlat(flatTablePreference = false, layoutStyle = LayoutStyle.Flat))
    }
}
