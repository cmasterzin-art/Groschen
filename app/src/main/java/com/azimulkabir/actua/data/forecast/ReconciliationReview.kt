package com.azimulkabir.actua.data.forecast

import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/** Evidence to show *before* the user decides. Even a unique, exact candidate is not a payment. */
data class ReconciliationCandidate(
    val row: StatementRow,
    /** Negative before, positive after the commitment's due date. */
    val daysFromDue: Long,
    val exactAmount: Boolean,
    val sameAccount: Boolean,
    /** Actual already identifies the commitment's debt account as the destination of this row. */
    val linkedDestination: Boolean,
    /** Other rows or commitments compete for this association. No candidate is preselected. */
    val ambiguous: Boolean,
)

/**
 * Read-only explanation for the active budget, not an import matcher. The budget-scoped Actual row and
 * account IDs are authoritative, including when rows originated in different Pluggy applications.
 * A matching counterparty name, connector, raw provider ID or amount is not an account identity.
 *
 * The canonical reconciler already excludes source-specific evidence (e.g. refunds and previous debt
 * payments). Narrow its candidates here; never manufacture an issuer-bill match from a card balance.
 * Confirmation uses the existing forecast preference and Undo unlinks it. Neither edits a bank row.
 */
object ReconciliationReview {
    fun forCommitment(forecast: DailyForecast, commitment: ForecastCommitment): List<ReconciliationCandidate> {
        if (!commitment.reliable || commitment.unlinked || commitment.status != CommitmentStatus.NEEDS_REVIEW) return emptyList()
        val scope = scoped(forecast, commitment) ?: return emptyList()
        val choices = scope.rows.filter { row ->
            row.id in scope.canonical && abs(daysFromDue(commitment, row)) <= NEAR_DAYS
        }
        return choices.map { row ->
            ReconciliationCandidate(
                row = row, daysFromDue = daysFromDue(commitment, row), exactAmount = row.cents == commitment.cents,
                sameAccount = row.accountId == commitment.accountId, linkedDestination = row.transferAccountId == commitment.accountId,
                ambiguous = choices.size > 1 || row.id in scope.contested ||
                    (row.cents == commitment.cents && !commitment.singleExactSuggestion && commitment.candidates.size == 1),
            )
        }.sortedWith(compareBy<ReconciliationCandidate> { !it.exactAmount }.thenBy { abs(it.daysFromDue) }.thenBy { it.row.id })
    }

    /**
     * Deliberate manual selection is distinct from a suggestion. An explicitly chosen, posted debit
     * from a known account can supply an unknown schedule amount. Incomplete bank products cannot
     * be settled here. No transfers are proposed or created between unrelated accounts.
     */
    fun forManualSelection(forecast: DailyForecast, commitment: ForecastCommitment): List<StatementRow> {
        val scope = scoped(forecast, commitment) ?: return emptyList()
        return scope.rows.asSequence().filter { row ->
            // Do not reintroduce bill/loan rows the source explicitly excluded (refunds, prior payments).
            commitment.source == CommitmentSource.SCHEDULE || row.id in scope.canonical
        }.sortedWith(compareBy<StatementRow> { it.id !in scope.canonical }.thenBy { it.cents != commitment.cents }
            .thenBy { abs(daysFromDue(commitment, it)) }.thenBy { it.id }).take(MAX_MANUAL).toList()
    }

    private data class Scope(val rows: List<StatementRow>, val canonical: Set<String>, val contested: Set<String>)

    private fun scoped(forecast: DailyForecast, commitment: ForecastCommitment): Scope? {
        val account = commitment.accountId?.takeIf { it.isNotBlank() } ?: return null
        if (commitment.key.isBlank() || !commitment.isOpen || commitment.matched != null || commitment.dismissed ||
            commitment.source == CommitmentSource.TRANSACTION) return null
        if (commitment.source != CommitmentSource.SCHEDULE && !commitment.reliable) return null
        val visible = forecast.commitments + forecast.postponed
        // Reject a stale selection after refresh, and don't import a commitment from another forecast.
        if (visible.singleOrNull { it.key == commitment.key } != commitment) return null
        val claimed = visible.mapNotNullTo(HashSet()) { it.matched?.id }
        val contested = visible.asSequence().filter { it.key != commitment.key && it.isOpen && !it.dismissed }
            .flatMap { it.candidates.asSequence() }.mapTo(HashSet()) { it.id }
        val known = HashMap<String, StatementRow>()
        val conflictingIds = HashSet<String>()
        for (row in forecast.statement) {
            val before = known.put(row.id, row)
            if (before != null && !before.samePosting(row)) conflictingIds.add(row.id)
        }
        val canonical = HashSet<String>()
        for (suggested in commitment.candidates) {
            val current = known[suggested.id] ?: continue
            if (current.samePosting(suggested)) canonical.add(current.id) else conflictingIds.add(current.id)
        }
        val rows = known.values.filter { row ->
            when {
                row.id.isBlank() || row.accountId.isBlank() || row.id in claimed || row.id in conflictingIds -> false
                row.date > forecast.today || row.cents == 0L || row.pending || row.onlyMoved || row.startingBalance -> false
                (row.cents < 0) != commitment.isOutflow -> false
                // An already scheduled posting cannot be used to settle an unrelated occurrence.
                row.scheduleId != null && (commitment.source != CommitmentSource.SCHEDULE ||
                    commitment.key != "sched:$account:${row.scheduleId}:${commitment.originalDate.format(DateTimeFormatter.BASIC_ISO_DATE)}" ||
                    row.id !in canonical) -> false
                commitment.source == CommitmentSource.SCHEDULE -> row.accountId == account && row.transferAccountId == null
                // For a bill/loan the source account often is the debt, not the bank that paid.
                // Only an already identified destination or the same ledger account is attributable.
                else -> row.cents == commitment.cents &&
                    ((row.accountId == account && row.transferAccountId == null) || row.transferAccountId == account)
            }
        }
        return Scope(rows, canonical, contested)
    }

    // A renamed bank account/merchant is display text, not a transaction identifier.
    private fun StatementRow.samePosting(other: StatementRow): Boolean =
        id == other.id && accountId == other.accountId && date == other.date && cents == other.cents &&
            scheduleId == other.scheduleId && transferAccountId == other.transferAccountId &&
            startingBalance == other.startingBalance && onlyMoved == other.onlyMoved && pending == other.pending

    private fun daysFromDue(commitment: ForecastCommitment, row: StatementRow): Long =
        ChronoUnit.DAYS.between(commitment.dueDate, row.date)

    private const val NEAR_DAYS = 3L
    private const val MAX_MANUAL = 30
}
