package com.azimulkabir.actua.ui.transactions

import com.azimulkabir.actua.model.SplitLine
import com.azimulkabir.actua.model.Transaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RegisterSummaryTest {
    private val split = Transaction("s", "20261228", "Market", "", "Cash", 0, true,
        amountCents = -1305L, splits = listOf(
            SplitLine("Food", 1_001L, categoryId = "grocery"),
            SplitLine("Food", 405L, categoryId = "dining"),
            SplitLine("Food", 101L, isOpposite = true, categoryId = "grocery"),
        ))
    private val other = split.copy(id = "p", category = "Food", categoryId = "grocery",
        amountCents = 25, splits = emptyList())

    @Test fun filterByIdNetsOnlyMatchingPartsIncludingOppositeRefunds() {
        assertEquals(RegisterSummary(2, -875L), registerSummary(listOf(split, other), null, "grocery"))
        assertEquals(RegisterSummary(1, -405L), registerSummary(listOf(split), null, "dining"))
        assertNull(postedContributionCents(split, "Food", "unknown"))
    }

    @Test fun noCategoryFilterUsesWholeSignedAmountsExcludingProjections() {
        val future = other.copy(id = "scheduled", amountCents = 900_000, isUpcoming = true)
        assertEquals(RegisterSummary(2, -1_280L), registerSummary(listOf(split, other, future), null, null))
        assertEquals(RegisterSummary(0, 0L), registerSummary(listOf(future), null, null))
    }

    @Test fun nameRouteAndIdFilterSupportOppositeDirectionCreditAndExactCents() {
        val credit = split.copy(amountCents = 1_305L)
        assertEquals(1_305L, postedContributionCents(credit, "Food", null))
        assertEquals(900L, postedContributionCents(credit, null, "grocery"))
        assertNull(postedContributionCents(other, "Gas", null))
        assertEquals(0L, registerSummary(listOf(credit, split), null, null).netCents)
    }
}
