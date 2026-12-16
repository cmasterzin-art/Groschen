package com.azimulkabir.actua.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** #1377: converting a foreign-currency purchase with a manual rate. */
class ForeignAmountTest {
    private fun cents(amount: String, rate: String, currency: String = "EUR") =
        ForeignAmount.parse(currency, amount, rate)?.budgetCents()

    @Test fun `converts at the entered rate`() {
        assertEquals(4_860L, cents("45.00", "1.08"))
        assertEquals(15_000L, cents("100", "1.5"))
    }

    @Test fun `uses exact decimal arithmetic with no floating point drift`() {
        // 0.1 × 3 is 0.30000000000000004 in floating point; the stored amount must be exactly 30 cents.
        assertEquals(30L, cents("0.1", "3"))
        // 1.005 × 1 rounds up to 1.01 exactly; Double arithmetic would give 1.00.
        assertEquals(101L, cents("1.005", "1"))
    }

    @Test fun `rounds once, half up, to whole cents`() {
        assertEquals(1L, cents("0.005", "1"))
        assertEquals(2L, cents("0.015", "1"))
        assertEquals(3L, cents("0.025", "1"))
        // Rounding to zero leaves nothing to enter.
        assertNull(cents("0.004", "1"))
        assertEquals(3_333L, cents("100", "0.33333"))
        // The rounding happens on the exact product, not on intermediate results.
        assertEquals(1L, cents("0.0049", "1.03")) // 0.005047 → 0.01
    }

    @Test fun `keeps cents for a budget currency shown without decimals`() {
        // 5,000 JPY at 0.0067 is 33.50 in the budget currency, stored with its cents whatever is displayed.
        assertEquals(3_350L, cents("5000", "0.0067", currency = "JPY"))
    }

    @Test fun `accepts a comma as the decimal separator`() {
        assertEquals(4_860L, cents("45,00", "1,08"))
    }

    @Test fun `rejects invalid input`() {
        assertNull(ForeignAmount.parse("EU", "45", "1.08"))
        assertNull(ForeignAmount.parse("EURO", "45", "1.08"))
        assertNull(ForeignAmount.parse("E1R", "45", "1.08"))
        assertNull(ForeignAmount.parse("EUR", "", "1.08"))
        assertNull(ForeignAmount.parse("EUR", "45", ""))
        assertNull(ForeignAmount.parse("EUR", "0", "1.08"))
        assertNull(ForeignAmount.parse("EUR", "45", "0"))
        assertNull(ForeignAmount.parse("EUR", "-45", "1.08"))
        assertNull(ForeignAmount.parse("EUR", "1e3", "1.08"))
        assertNull(ForeignAmount.parse("EUR", "1,000.50", "1.08"))
        assertNull(ForeignAmount.parse("EUR", ".", "1.08"))
    }

    @Test fun `normalizes the currency code`() {
        assertEquals("EUR", ForeignAmount.parse(" eur ", "45", "1.08")?.currency)
    }

    @Test fun `rejects amounts beyond the keypad limit`() {
        assertEquals(99_999_999_999L, cents("999999999.99", "1"))
        assertNull(cents("1000000000", "1"))
        assertNull(cents("999999999999999999", "999999999999999999"))
    }

    @Test fun `the note suffix keeps the numbers as typed`() {
        assertEquals("EUR 45.00 @ 1.08", ForeignAmount.parse("eur", "45.00", "1.08")?.noteSuffix())
        assertEquals("JPY 5000 @ 0.0067", ForeignAmount.parse("JPY", "5000", "0,0067")?.noteSuffix())
    }

    @Test fun `appends the suffix to the notes`() {
        assertEquals("EUR 45.00 @ 1.08", ForeignAmount.appendToNotes("", "EUR 45.00 @ 1.08"))
        assertEquals("Dinner EUR 45.00 @ 1.08", ForeignAmount.appendToNotes("Dinner  ", "EUR 45.00 @ 1.08"))
    }

    @Test fun `a second conversion replaces the first record instead of repeating it`() {
        val first = ForeignAmount.appendToNotes("Dinner", "EUR 45.00 @ 1.08")
        assertEquals("Dinner EUR 50 @ 1.08", ForeignAmount.appendToNotes(first, "EUR 50 @ 1.08", "EUR 45.00 @ 1.08"))
    }

    @Test fun `an edited record is kept and the new one is appended`() {
        val edited = "Dinner EUR 45.00 @ 1.08 with Sam"
        assertEquals(
            "Dinner EUR 45.00 @ 1.08 with Sam EUR 50 @ 1.08",
            ForeignAmount.appendToNotes(edited, "EUR 50 @ 1.08", "EUR 45.00 @ 1.08"),
        )
    }

    @Test fun `a keypad entry converts its typed cents`() {
        val entry = ForeignAmount.fromKeypad("EUR", 4_500, java.math.BigDecimal("1.08"))
        assertEquals(4_860L, entry.budgetCents())
        assertEquals("EUR 45.00 @ 1.08", entry.noteSuffix())
        assertNull(ForeignAmount.fromKeypad("EUR", 0, java.math.BigDecimal("1.08")).budgetCents())
    }

    @Test fun `turning foreign entry off removes its record`() {
        assertEquals("Dinner", ForeignAmount.removeFromNotes("Dinner EUR 45.00 @ 1.08", "EUR 45.00 @ 1.08"))
        assertEquals("", ForeignAmount.removeFromNotes("EUR 45.00 @ 1.08", "EUR 45.00 @ 1.08"))
        assertEquals("Edited note", ForeignAmount.removeFromNotes("Edited note", "EUR 45.00 @ 1.08"))
        assertEquals("Dinner", ForeignAmount.removeFromNotes("Dinner", null))
    }
}
