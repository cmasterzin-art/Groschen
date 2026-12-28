package com.azimulkabir.actua.ui.bankpanel

import com.azimulkabir.actua.data.bank.institution.BankAccountSnapshot
import com.azimulkabir.actua.data.bank.institution.SnapshotKind
import com.azimulkabir.actua.data.forecast.CommitmentSource
import com.azimulkabir.actua.data.forecast.CommitmentStatus
import com.azimulkabir.actua.data.forecast.DailyForecast
import com.azimulkabir.actua.data.forecast.ForecastCalculator
import com.azimulkabir.actua.data.forecast.ForecastCommitment
import com.azimulkabir.actua.data.forecast.StatementRow
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BankReviewEntryTest {
    private val now = Instant.parse("2026-10-12T10:00:00Z")
    private val day = LocalDate.parse("2026-10-12")
    private val snapshot = BankAccountSnapshot(SnapshotKind.BANK, now.toEpochMilli(),
        bankUpdatedAt = now.minusSeconds(600).toEpochMilli(), itemStatus = "UPDATED", executionStatus = "SUCCESS", productScope = "scope-A")
    private val row = StatementRow("posted", "account-A", day, -2400, "Synthetic")
    private fun commitment(key: String, account: String, rows: List<StatementRow>, source: CommitmentSource = CommitmentSource.SCHEDULE) =
        ForecastCommitment(key, source, "Synthetic", account, -2400, day, day,
            status = CommitmentStatus.NEEDS_REVIEW, candidates = rows, singleExactSuggestion = true)
    private fun forecast(rows: List<StatementRow>, vararg com: ForecastCommitment) =
        DailyForecast(day, 0, 0, com.toList(), emptyList(), emptyList(),
            ForecastCalculator.calculate(day, 0, 0, emptyList()), null, rows)
    private fun review(forecast: DailyForecast?, ids: Set<String> = setOf(row.id), account: String = row.accountId) =
        nextBankReview(account, BankReviewEvidence.DATED, ids, forecast)

    @Test fun onlyDatedScopedStatementCanBeCompared() {
        assertEquals(BankReviewEvidence.DATED, bankReviewEvidence(snapshot, now))
        // Fetching/correcting a balance today does not refresh yesterday's statement.
        assertEquals(BankReviewEvidence.OLD, bankReviewEvidence(snapshot.copy(bankUpdatedAt = now.minusSeconds(48 * 3600L).toEpochMilli(),
            balanceReadAt = now.toEpochMilli()), now))
        assertEquals(BankReviewEvidence.PARTIAL, bankReviewEvidence(snapshot.copy(executionStatus = "PARTIAL_SUCCESS"), now))
        assertEquals(BankReviewEvidence.PARTIAL, bankReviewEvidence(snapshot.copy(staleProducts = listOf("transactions")), now))
        for (invalid in listOf(null, snapshot.copy(productScope = null), snapshot.copy(bankUpdatedAt = null),
                snapshot.copy(bankUpdatedAt = now.plusSeconds(2).toEpochMilli()), snapshot.copy(itemStatus = "LOGIN_ERROR"),
                snapshot.copy(executionStatus = "USER_AUTHORIZATION_REVOKED"), snapshot.copy(consentExpiresAt = now.toEpochMilli()))) {
            assertEquals(BankReviewEvidence.UNKNOWN, bankReviewEvidence(invalid, now))
        }
    }

    @Test fun targetRequiresSameLocalAccountAndVisibleCurrentPosting() {
        val entry = commitment("rent", row.accountId, listOf(row))
        val f = forecast(listOf(row), entry)
        assertEquals(entry.key, review(f))
        assertNull(review(f, ids = emptySet()))
        assertNull(review(f, account = "same-bank-second-profile"))
        assertNull(review(forecast(emptyList(), entry)))
        assertNull(review(null))
        for (evidence in BankReviewEvidence.entries - BankReviewEvidence.DATED) {
            assertNull(nextBankReview(row.accountId, evidence, setOf(row.id), f))
        }
    }

    @Test fun mixedSourceCandidatesNeverBecomeSingleAccountRecommendation() {
        val outside = row.copy(id = "other", accountId = "second-profile", transferAccountId = row.accountId)
        val bill = commitment("bill", row.accountId, listOf(row, outside), CommitmentSource.CARD_BILL)
        assertNull(review(forecast(listOf(row, outside), bill), ids = setOf(row.id, outside.id)))
        assertNull(review(forecast(listOf(row.copy(pending = true)), bill)))
    }

    @Test fun neverRecommendsAnIncomingDepositAsAPayment() {
        val incoming = row.copy(cents = 2400)
        val entry = commitment("income", row.accountId, listOf(incoming)).copy(cents = 2400)
        assertNull(review(forecast(listOf(incoming), entry)))
    }

    @Test fun choosesVisibleCandidateNotPaidDismissedOrPostponed() {
        val entry = commitment("rent", row.accountId, listOf(row))
        val f = forecast(listOf(row), entry)
        assertNull(review(f.copy(commitments = emptyList(), postponed = listOf(entry))))
        assertNull(review(f.copy(commitments = listOf(entry.copy(dismissed = true)))))
        assertNull(review(f.copy(commitments = listOf(entry.copy(status = CommitmentStatus.PAID, matched = row)))))
    }
}
