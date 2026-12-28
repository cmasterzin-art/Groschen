package com.azimulkabir.actua.data.forecast

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** All IDs, account labels, dates and amounts are synthetic. No connection to a bank is needed. */
class ReconciliationReviewTest {
    private val date = LocalDate.of(2026, 12, 18)
    private val row = StatementRow("local-a", "profile-a-account", date, -2_499, "Mercado")
    private val item = ForecastCommitment("sched:profile-a-account:basket:20261218", CommitmentSource.SCHEDULE,
        "Cesta", row.accountId, -2_499, date, date, CommitmentStatus.NEEDS_REVIEW,
        candidates = listOf(row), singleExactSuggestion = true)

    private fun forecast(commitment: ForecastCommitment = item, statement: List<StatementRow> = commitment.candidates,
        others: List<ForecastCommitment> = emptyList()) = DailyForecast(
        date.plusDays(2), 80_000, 0, listOf(commitment) + others, emptyList(), emptyList(),
        ForecastCalculator.calculate(date.plusDays(2), 80_000, 0, emptyList()), null, statement)

    @Test fun sameAccountExactDateAndIntegerCentsStillOnlySuggest() {
        val f = forecast()
        val result = ReconciliationReview.forCommitment(f, item).single()
        assertEquals(row.id, result.row.id)
        assertTrue(result.sameAccount)
        assertTrue(result.exactAmount)
        assertFalse(result.linkedDestination)
        assertFalse(result.ambiguous)
        assertEquals(0L, result.daysFromDue)
        assertTrue(f.commitments.single().isOpen)
        assertEquals(null, item.matched)
    }

    @Test fun candidateExplainsDifferenceAndOrderWithoutUsingName() {
        val near = row.copy(id = "different-merchant", date = date.minusDays(2))
        val approximate = row.copy(id = "one-cent-apart", cents = -2_500)
        val c = item.copy(candidates = listOf(approximate, near), singleExactSuggestion = false)
        val review = ReconciliationReview.forCommitment(forecast(c), c)
        assertEquals(listOf(near, approximate), review.map { it.row })
        assertEquals(listOf(-2L, 0L), review.map { it.daysFromDue })
        assertEquals(listOf(true, false), review.map { it.exactAmount })
        assertTrue(review.all { it.ambiguous })
    }

    @Test fun oneRowContestedByTwoCommitmentsIsNotUnique() {
        val other = item.copy(key = "other")
        val f = forecast(others = listOf(other))
        assertTrue(ReconciliationReview.forCommitment(f, item).single().ambiguous)
        assertTrue(ReconciliationReview.forCommitment(f, other).single().ambiguous)
    }

    @Test fun equalNamesAmountsAndDatesDoNotJoinDifferentPluggyProfileAccounts() {
        val foreign = row.copy(id = "profile-b-ledger-id", accountId = "profile-b-account")
        val c = item.copy(candidates = listOf(foreign, row), singleExactSuggestion = false)
        val f = forecast(c)
        assertEquals(listOf(row), ReconciliationReview.forCommitment(f, c).map { it.row })
        assertEquals(listOf(row), ReconciliationReview.forManualSelection(f, c))
        for (account in listOf(null, "")) {
            val unknown = c.copy(accountId = account)
            assertTrue(ReconciliationReview.forCommitment(forecast(unknown), unknown).isEmpty())
            assertTrue(ReconciliationReview.forManualSelection(forecast(unknown), unknown).isEmpty())
        }
    }

    @Test fun displayNamesFollowTheCurrentAccountButNeverDefineIdentity() {
        val latest = row.copy(title = "Comerciante renomeado", accountName = "Nubank pessoal")
        val mistaken = row.copy(id = "foreign", accountId = "other-profile", accountName = latest.accountName)
        val f = forecast(statement = listOf(latest, mistaken))
        assertEquals(latest, ReconciliationReview.forCommitment(f, item).single().row)
        assertEquals(listOf(latest), ReconciliationReview.forManualSelection(f, item))
    }

    @Test fun conflictingLedgerIdIsNotResolvedByTakingTheLastRow() {
        val conflict = row.copy(accountId = "another-profile")
        for (rows in listOf(listOf(row, conflict), listOf(conflict, row))) {
            val f = forecast(statement = rows)
            assertTrue(ReconciliationReview.forCommitment(f, item).isEmpty())
            assertTrue(ReconciliationReview.forManualSelection(f, item).isEmpty())
        }
        assertEquals(listOf(row), ReconciliationReview.forManualSelection(forecast(statement = listOf(row, row)), item))
    }

    @Test fun pendingTransferredUnpostedDeletedOrAlreadyClaimedRowsAreNeverShown() {
        val invalid = listOf(row.copy(id = "pending", pending = true), row.copy(id = "future", date = date.plusDays(3)),
            row.copy(id = "self", onlyMoved = true), row.copy(id = "transfer", transferAccountId = "third-party-account"),
            row.copy(id = "initial", startingBalance = true), row.copy(id = "zero", cents = 0),
            row.copy(id = "refund", cents = 2_499), row.copy(id = "other-series", scheduleId = "different"),
            row.copy(id = "claimed"), row.copy(id = "not-in-statement"), row.copy(id = ""))
        val c = item.copy(candidates = invalid)
        val taken = item.copy(key = "already-paid", status = CommitmentStatus.PAID, candidates = emptyList(),
            matched = invalid.first { it.id == "claimed" })
        val f = forecast(c, invalid.filterNot { it.id == "not-in-statement" }, listOf(taken))
        assertTrue(ReconciliationReview.forCommitment(f, c).isEmpty())
        assertTrue(ReconciliationReview.forManualSelection(f, c).isEmpty())
    }

    @Test fun identicalCentsAreInsufficientIfDateIsNotCloseOrCandidateWasExcludedAtSource() {
        val far = row.copy(id = "earlier", date = date.minusDays(4))
        val c = item.copy(candidates = listOf(far))
        val f = forecast(c, listOf(row, far))
        assertTrue(ReconciliationReview.forCommitment(f, c).isEmpty())
        // Manual review is distinct, and a deliberate correction can select a different date.
        assertEquals(setOf(row, far), ReconciliationReview.forManualSelection(f, c).toSet())
    }

    @Test fun missingIssuerAmountOrDateAndPartialPaymentNeverSettleAnEntireBill() {
        val base = item.copy(source = CommitmentSource.CARD_BILL)
        val partial = row.copy(cents = -100)
        for (c in listOf(base.copy(amountKnown = false), base.copy(dateKnown = false), base.copy(candidates = listOf(partial)))) {
            val f = forecast(c)
            assertTrue(ReconciliationReview.forCommitment(f, c).isEmpty())
            assertTrue(ReconciliationReview.forManualSelection(f, c).isEmpty())
        }
    }

    @Test fun authoritativeDebtDestinationMayBeReviewedButNotItsRefundOrUnattributedCounterpart() {
        val payingAccount = row.copy(accountId = "checking", transferAccountId = "loan")
        val other = payingAccount.copy(id = "other", transferAccountId = "unrelated-loan")
        val noDestination = payingAccount.copy(id = "similar", transferAccountId = null)
        val excluded = payingAccount.copy(id = "prior-credit")
        val c = item.copy(key = "loan-key", source = CommitmentSource.LOAN, accountId = "loan",
            candidates = listOf(payingAccount, other, noDestination))
        val f = forecast(c, c.candidates + excluded)
        val suggestion = ReconciliationReview.forCommitment(f, c).single()
        assertEquals(payingAccount, suggestion.row)
        assertFalse(suggestion.sameAccount)
        assertTrue(suggestion.linkedDestination)
        assertEquals(listOf(payingAccount), ReconciliationReview.forManualSelection(f, c))
    }

    @Test fun unknownScheduleAmountRequiresManualChoiceAndSettledDebitInKnownAccount() {
        val candidate = item.copy(amountKnown = false, cents = 0)
        val f = forecast(candidate, listOf(row, row.copy(id = "pending", pending = true),
            row.copy(id = "income", cents = 1), row.copy(id = "not-my-account", accountId = "b")))
        assertTrue(ReconciliationReview.forCommitment(f, candidate).isEmpty())
        assertEquals(listOf(row), ReconciliationReview.forManualSelection(f, candidate))
    }

    @Test fun staleClosedDismissedAndUndoneChoicesCannotReappearAsSuggestions() {
        val f = forecast()
        for (c in listOf(item.copy(key = "missing-key"), item.copy(cents = -900), item.copy(status = CommitmentStatus.PAID),
            item.copy(dismissed = true), item.copy(source = CommitmentSource.TRANSACTION))) {
            assertTrue(ReconciliationReview.forCommitment(f, c).isEmpty())
            assertTrue(ReconciliationReview.forManualSelection(f, c).isEmpty())
        }
        val undone = item.copy(unlinked = true, status = CommitmentStatus.PLANNED, candidates = emptyList())
        val afterUndo = forecast(undone, listOf(row))
        assertTrue(ReconciliationReview.forCommitment(afterUndo, undone).isEmpty())
        assertEquals(listOf(row), ReconciliationReview.forManualSelection(afterUndo, undone))
    }
}
