package com.azimulkabir.actua.data.importing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImportReviewChecksTest {
    private val row = ImportCandidate(2, 20260501, "Café local", "", -500L)

    @Test fun stableIdsOutrankSimilarAmountsAndNamesAndAreScopedByAccount() {
        val first = row.copy(financialId = "a")
        val second = row.copy(financialId = "b")
        assertEquals(setOf(2), repeatedReviewIndexes(listOf(
            first to "Nu", second to "Nu", first.copy(payee = "Outro") to "Nu", first to "Itaú",
        )))
    }

    @Test fun onlyLaterEquivalentRowsInTheSameScopeAreFlagged() {
        val equivalent = row.copy(payee = "  CAFÉ   LOCAL  ")
        assertEquals(setOf(2), repeatedReviewIndexes(listOf(
            row to "app:1", null to "app:1", equivalent to "app:1", equivalent to "app:2",
        )))
    }

    @Test fun matchedIndexesStayAttachedToTheirAccountsAndOriginalRows() {
        val match = ImportMatch("ledger-a", 20260501, "Coffee", false)
        val accountCalls = mutableListOf<String>()
        val result = checkedReviewMatches(listOf(
            Triple(4, row, "one"), Triple(8, row, null), Triple(9, row, "two"), Triple(11, row, "one"),
        )) { id, _ ->
            accountCalls += id
            if (id == "one") listOf(null, match) else listOf(null)
        }
        assertEquals(listOf("one", "two"), accountCalls)
        assertEquals(mapOf(11 to match), result)
    }

    @Test fun partialOrFailedLookupCannotBeMistakenForNoMatches() {
        val rows = listOf(Triple(0, row, "account"))
        assertTrue(runCatching { checkedReviewMatches(rows) { _, _ -> emptyList() } }.isFailure)
        assertTrue(runCatching { checkedReviewMatches(rows) { _, _ -> error("unavailable") } }.isFailure)
        assertTrue(checkedReviewMatches(rows) { _, _ -> listOf(null) }.isEmpty())
    }

    @Test fun rapidRepeatAndLateCallbacksCannotWriteOrCompleteTwice() {
        val gate = ReviewSubmission()
        val busy = mutableListOf<Boolean>()
        val results = mutableListOf<Boolean>()
        val writers = mutableListOf<(Boolean) -> Unit>()
        fun tap() = gate.submit({ busy += it }, { results += it }) { writers += it }
        tap(); tap()
        assertEquals(1, writers.size)
        writers[0](false) // failed batch can be retried without resetting the screen
        tap()
        writers[0](true) // delayed duplicate from old attempt must not unlock the new one
        tap()
        assertEquals(2, writers.size)
        writers[1](true); writers[1](true)
        assertEquals(listOf(true, false, true, false), busy)
        assertEquals(listOf(false, true), results)
    }

    @Test fun synchronousFailureReleasesTheSubmissionGate() {
        val gate = ReviewSubmission()
        val results = mutableListOf<Boolean>()
        gate.submit({}, { results += it }) { error("cannot start") }
        gate.submit({}, { results += it }) { it(true) }
        assertEquals(listOf(false, true), results)
    }
}
