package com.azimulkabir.actua.data.transactions

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionAmountFilterTest {
    @Test fun inactiveFilterMatchesEverything() {
        assertFalse(TransactionAmountFilter().isActive)
        assertTrue(TransactionAmountFilter().matches(-123L))
    }

    @Test fun boundsAreInclusiveAndIgnoreDirection() {
        val filter = TransactionAmountFilter(minCents = 5000, maxCents = 10000)
        assertTrue(filter.matches(-5000L))
        assertTrue(filter.matches(10000L))
        assertFalse(filter.matches(-4999L))
        assertFalse(filter.matches(10001L))
    }

    @Test fun openEndedBoundsApplyOneSide() {
        assertTrue(TransactionAmountFilter(minCents = 5000).matches(-99_999_999L))
        assertFalse(TransactionAmountFilter(minCents = 5000).matches(100L))
        assertTrue(TransactionAmountFilter(maxCents = 1000).matches(0L))
        assertFalse(TransactionAmountFilter(maxCents = 1000).matches(-1001L))
    }
}
