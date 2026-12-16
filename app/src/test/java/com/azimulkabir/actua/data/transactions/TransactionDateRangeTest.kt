package com.azimulkabir.actua.data.transactions

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionDateRangeTest {
    private val range = TransactionDateRange(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31))

    @Test fun both_ends_are_inclusive() {
        assertTrue(range.containsStored("20260301"))
        assertTrue(range.containsStored("2026-03-31"))
        assertTrue(range.containsStored("20260315"))
        assertFalse(range.containsStored("20260228"))
        assertFalse(range.containsStored("20260401"))
    }

    @Test fun open_ended_ranges_match_one_side_only() {
        val from = TransactionDateRange(start = LocalDate.of(2026, 3, 1))
        val until = TransactionDateRange(end = LocalDate.of(2026, 3, 1))
        assertTrue(from.containsStored("20301231"))
        assertFalse(from.containsStored("20260228"))
        assertTrue(until.containsStored("20000101"))
        assertFalse(until.containsStored("20260302"))
    }

    @Test fun a_single_day_range_matches_that_day() {
        val day = TransactionDateRange(LocalDate.of(2026, 3, 5), LocalDate.of(2026, 3, 5))
        assertTrue(day.containsStored("20260305"))
        assertFalse(day.containsStored("20260304"))
        assertFalse(day.containsStored("20260306"))
    }

    @Test fun inactive_range_matches_everything_and_active_range_rejects_unreadable_dates() {
        assertFalse(TransactionDateRange().isActive)
        assertTrue(TransactionDateRange().containsStored("not a date"))
        assertTrue(range.isActive)
        assertFalse(range.containsStored("not a date"))
    }

    @Test fun contains_accepts_dates_across_a_year_boundary() {
        val wrap = TransactionDateRange(LocalDate.of(2025, 12, 25), LocalDate.of(2026, 1, 5))
        assertTrue(wrap.contains(LocalDate.of(2025, 12, 31)))
        assertTrue(wrap.contains(LocalDate.of(2026, 1, 1)))
        assertFalse(wrap.contains(LocalDate.of(2026, 1, 6)))
        assertEquals(true, wrap.isActive)
    }
}
