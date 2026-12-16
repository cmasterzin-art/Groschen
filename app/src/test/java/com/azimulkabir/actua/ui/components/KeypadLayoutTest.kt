package com.azimulkabir.actua.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class KeypadLayoutTest {
    @Test fun calculatorLayoutPutsSevenEightNineOnTop() {
        val rows = calculatorPadRows(KeypadLayout.Calculator, withPaste = false)
        assertEquals(
            listOf(
                listOf("7", "8", "9", "×", "÷"),
                listOf("4", "5", "6", "+", "−"),
                listOf("1", "2", "3", "⌫", "="),
                listOf(".", "0", "±", "✓"),
            ),
            rows,
        )
    }

    @Test fun phoneLayoutPutsOneTwoThreeOnTopAndKeepsOperatorsInPlace() {
        val rows = calculatorPadRows(KeypadLayout.Phone, withPaste = true)
        assertEquals(
            listOf(
                listOf("1", "2", "3", "×", "÷"),
                listOf("4", "5", "6", "+", "−"),
                listOf("7", "8", "9", "⌫", "="),
                listOf(".", "0", "±", PASTE_KEY, "✓"),
            ),
            rows,
        )
    }

    @Test fun unknownStoredValueFallsBackToCalculator() {
        assertEquals(KeypadLayout.Calculator, KeypadLayout.fromStored(null))
        assertEquals(KeypadLayout.Calculator, KeypadLayout.fromStored("other"))
        assertEquals(KeypadLayout.Phone, KeypadLayout.fromStored("phone"))
    }
}
