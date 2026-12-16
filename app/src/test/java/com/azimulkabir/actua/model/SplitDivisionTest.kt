package com.azimulkabir.actua.model

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** #1376: dividing a split's total across its lines, always to the exact cent. */
class SplitDivisionTest {
    private fun pct(vararg values: String) = values.map(::BigDecimal)

    @Test fun `even division with no remainder`() {
        assertEquals(listOf(5_000L, 5_000L), SplitDivision.evenly(10_000, 2))
        assertEquals(listOf(2_500L, 2_500L, 2_500L, 2_500L), SplitDivision.evenly(10_000, 4))
    }

    @Test fun `leftover cents go one each to the first lines`() {
        assertEquals(listOf(334L, 333L, 333L), SplitDivision.evenly(1_000, 3))
        assertEquals(listOf(1_429L, 1_429L, 1_429L, 1_429L, 1_428L, 1_428L, 1_428L), SplitDivision.evenly(10_000, 7))
        assertEquals(listOf(1L, 1L, 0L), SplitDivision.evenly(2, 3))
    }

    @Test fun `even division always adds up to the total`() {
        for (total in listOf(0L, 1L, 99L, 1_000L, 12_345L, 99_999_999_999L)) {
            for (lines in 1..12) {
                val shares = SplitDivision.evenly(total, lines)
                assertEquals("$total in $lines", total, shares.sum())
                assertEquals(lines, shares.size)
                assert(shares.max() - shares.min() <= 1)
            }
        }
    }

    @Test fun `divides by whole percentages`() {
        assertEquals(listOf(5_000L, 2_500L, 2_500L), SplitDivision.byPercentages(10_000, pct("50", "25", "25")))
        assertEquals(listOf(7_000L, 3_000L), SplitDivision.byPercentages(10_000, pct("70", "30")))
    }

    @Test fun `percentage leftovers go to the largest rounding loss, then the earlier line`() {
        // 0.10 at 33.33/33.33/33.34: exact shares 3.333, 3.333, 3.334 cents; the last lost the most.
        assertEquals(listOf(3L, 3L, 4L), SplitDivision.byPercentages(10, pct("33.33", "33.33", "33.34")))
        // 1.00 at 50/50 of 1 cent: equal losses, so the earlier line gets the cent.
        assertEquals(listOf(1L, 0L), SplitDivision.byPercentages(1, pct("50", "50")))
        // 10.01 at 1/3 each (as 33.33, 33.33, 33.34).
        assertEquals(listOf(334L, 333L, 334L), SplitDivision.byPercentages(1_001, pct("33.33", "33.33", "33.34")))
    }

    @Test fun `percentage division always adds up to the total`() {
        val splits = listOf(pct("33.33", "33.33", "33.34"), pct("12.5", "37.5", "50"), pct("1", "99"), pct("100"))
        for (total in listOf(1L, 7L, 999L, 12_345L, 99_999_999_999L)) {
            for (percents in splits) {
                assertEquals("$total by $percents", total, SplitDivision.byPercentages(total, percents)!!.sum())
            }
        }
    }

    @Test fun `percentages must be positive and add up to 100`() {
        assertNull(SplitDivision.byPercentages(10_000, pct("50", "40")))
        assertNull(SplitDivision.byPercentages(10_000, pct("60", "50")))
        assertNull(SplitDivision.byPercentages(10_000, pct("100", "0")))
        assertNull(SplitDivision.byPercentages(10_000, pct("110", "-10")))
        assertNull(SplitDivision.byPercentages(10_000, emptyList()))
    }

    @Test fun `even percentages add up to 100`() {
        assertEquals(pct("50.00", "50.00"), SplitDivision.evenPercentages(2))
        assertEquals(pct("33.34", "33.33", "33.33"), SplitDivision.evenPercentages(3))
        for (lines in 1..12) {
            assertEquals(0, SplitDivision.evenPercentages(lines).fold(BigDecimal.ZERO, BigDecimal::add).compareTo(BigDecimal(100)))
        }
    }

    @Test fun `reads typed percentages`() {
        assertEquals(BigDecimal("12.5"), SplitDivision.parsePercent("12,5"))
        assertEquals(BigDecimal("50"), SplitDivision.parsePercent(" 50 "))
        assertNull(SplitDivision.parsePercent(""))
        assertNull(SplitDivision.parsePercent("-5"))
        assertNull(SplitDivision.parsePercent("1e2"))
    }

    @Test fun `budgeted amounts replace each line with its category budget`() {
        val budgets = mapOf("Interest" to 12_000L, "Taxes" to 1_200L, "Principal" to 23_320L)
        assertEquals(
            listOf(23_320L, 12_000L, 1_200L),
            SplitDivision.budgeted(listOf("Principal", "Interest", "Taxes"), listOf(1L, 2L, 3L), budgets),
        )
    }

    @Test fun `budgeted amounts keep lines without a positive budget`() {
        val budgets = mapOf("Interest" to 12_000L, "Zero" to 0L)
        assertEquals(
            listOf(12_000L, 500L, 700L, 900L),
            SplitDivision.budgeted(listOf("Interest", "Zero", "Unknown", ""), listOf(1L, 500L, 700L, 900L), budgets),
        )
    }

    @Test fun `budgeted amounts are null when no line has a budget`() {
        assertNull(SplitDivision.budgeted(listOf("A", ""), listOf(1L, 2L), mapOf("B" to 5L)))
    }
}
