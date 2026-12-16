package com.azimulkabir.actua.ui.components

import com.azimulkabir.actua.data.budget.ActualTransactionFormService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StartingBalanceTest {
    private fun cents(input: String) = normalizeStartingBalance(input)?.let { ActualTransactionFormService.cents(it) }

    @Test fun commaIsNotDroppedOnBrazilianKeyboards() {
        assertEquals(1250L, cents("12,50"))
        assertEquals(5L, cents(",05"))
        assertEquals(-123456L, cents(" -1.234,56 "))
        assertEquals(-25L, cents("−0,25"))
    }

    @Test fun dotAndEmptyBalancesStillWork() {
        assertEquals(123456L, cents("1,234.56"))
        assertEquals(1200L, cents("12"))
        assertEquals(-1250L, cents("-12.50"))
        assertEquals(0L, cents(""))
    }

    @Test fun malformedAmbiguousOrOverflowingInputCannotBeSaved() {
        for (text in listOf("12,345", "1.234", "1.23,45", "1-2", "1e5", "1,2,3", "-", "92233720368547758,08")) {
            assertNull(text, cents(text))
        }
    }
}
