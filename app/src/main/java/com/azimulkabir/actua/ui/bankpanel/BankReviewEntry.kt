package com.azimulkabir.actua.ui.bankpanel

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.bank.institution.BankAccountSnapshot
import com.azimulkabir.actua.data.forecast.CommitmentStatus
import com.azimulkabir.actua.data.forecast.DailyForecast
import com.azimulkabir.actua.data.forecast.ReconciliationReview
import com.azimulkabir.actua.ui.components.SheetAction
import com.azimulkabir.actua.ui.components.Text
import java.time.Duration
import java.time.Instant

/** This is a navigation hint, never a write, settlement or a change to Actual's bank importer. */
internal enum class BankReviewEvidence { DATED, OLD, PARTIAL, UNKNOWN }

internal fun bankReviewEvidence(snapshot: BankAccountSnapshot?, now: Instant): BankReviewEvidence {
    if (snapshot == null || snapshot.productScope.isNullOrBlank() ||
        snapshot.consentExpiresAt?.let { it <= now.toEpochMilli() } == true) return BankReviewEvidence.UNKNOWN
    if (snapshot.itemStatus == "OUTDATED") return BankReviewEvidence.OLD
    if (snapshot.itemStatus != "UPDATED") return BankReviewEvidence.UNKNOWN
    if (snapshot.executionStatus == "PARTIAL_SUCCESS" || snapshot.staleProducts.isNotEmpty()) return BankReviewEvidence.PARTIAL
    if (snapshot.executionStatus != null && snapshot.executionStatus != "SUCCESS") return BankReviewEvidence.UNKNOWN
    // A recent download or balance-only refresh says nothing about when the bank updated the statement.
    val asOf = snapshot.bankUpdatedAt?.takeIf { it > 0 }?.let(Instant::ofEpochMilli) ?: return BankReviewEvidence.UNKNOWN
    val age = Duration.between(asOf, now)
    return when {
        age.isNegative -> BankReviewEvidence.UNKNOWN
        age >= Duration.ofHours(48) -> BankReviewEvidence.OLD
        else -> BankReviewEvidence.DATED
    }
}

/** Open only a commitment visible in the calendar, already supported by the canonical review.
 * Local account IDs (not the bank name/provider ID) bind both sides to the selected ledger account.
 * Do not turn a mixed set of alternatives into a deceptively unambiguous single-account choice. */
internal fun nextBankReview(
    selectedAccount: String, evidence: BankReviewEvidence, accountRowIds: Set<String>, forecast: DailyForecast?,
): String? {
    if (evidence != BankReviewEvidence.DATED || selectedAccount.isBlank() || accountRowIds.isEmpty() || forecast == null) return null
    return forecast.commitments.asSequence().filter {
        it.accountId == selectedAccount && it.isOutflow && it.status == CommitmentStatus.NEEDS_REVIEW && it.reliable
    }.sortedWith(compareBy({ it.dueDate }, { it.key })).firstOrNull { commitment ->
        val candidates = ReconciliationReview.forCommitment(forecast, commitment)
        candidates.isNotEmpty() && candidates.all { it.sameAccount && it.row.accountId == selectedAccount &&
            it.row.id in accountRowIds && it.row.transferAccountId == null }
    }?.key
}

@Composable
internal fun BankReviewCard(
    evidence: BankReviewEvidence, requested: Boolean, loading: Boolean, next: String?,
    onCheck: () -> Unit, onOpen: (String?) -> Unit,
) {
    PanelCard {
        PanelTitle(stringResource(R.string.g090_bank_review_title))
        PanelNote(stringResource(R.string.g090_bank_review_source))
        val note = when (evidence) {
            BankReviewEvidence.OLD -> R.string.g090_bank_review_old
            BankReviewEvidence.PARTIAL -> R.string.g090_bank_review_partial
            BankReviewEvidence.UNKNOWN -> R.string.g090_bank_review_unknown
            BankReviewEvidence.DATED -> when {
                loading -> R.string.fs_loading
                requested && next == null -> R.string.g090_bank_review_none
                else -> null
            }
        }
        note?.let { PanelNote(stringResource(it)) }
        if (evidence == BankReviewEvidence.DATED && !requested) {
            SheetAction(onClick = onCheck) { Text(stringResource(R.string.g090_bank_review_check)) }
        } else if (!loading && next != null && evidence == BankReviewEvidence.DATED) {
            SheetAction(onClick = { onOpen(next) }) { Text(stringResource(R.string.g090_bank_review_next)) }
        }
        SheetAction(onClick = { onOpen(null) }) { Text(stringResource(R.string.g090_bank_review_calendar)) }
    }
}
