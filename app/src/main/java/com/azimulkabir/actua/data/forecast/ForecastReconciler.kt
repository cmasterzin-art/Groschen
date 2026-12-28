package com.azimulkabir.actua.data.forecast

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** A commitment before the statement was read. */
internal data class Occurrence(
    val key: String,
    val source: CommitmentSource,
    val name: String,
    val accountId: String?,
    val cents: Long,
    val originalDate: LocalDate,
    val dueDate: LocalDate,
    /** Amounts a row may have to be this one; the exact amount alone unless the schedule is approximate. */
    val amounts: LongRange = cents..cents,
    val scheduleId: String? = null,
    val transferAccountId: String? = null,
    /** Known to be paid by the card or the loan itself. */
    val paid: Boolean = false,
    /** Rows Actual links to this occurrence of its schedule. */
    val linkedRows: Set<String> = emptySet(),
    /** Rows known to be something else. */
    val excludedRows: Set<String> = emptySet(),
    val amountKnown: Boolean = true,
    val dateKnown: Boolean = true,
    val moved: Boolean = false,
    val originalDateKnown: Boolean = dateKnown,
)

/**
 * Finds the statement row that pays each commitment. Nothing is written: the answers are the user's, Actual's
 * own schedule link, or the balance explicitly settled at the source. Date and amount only suggest candidates;
 * they never prove what a transaction paid. A row pays one commitment at most.
 */
internal object ForecastReconciler {
    private const val MAX_DAYS = 3L

    fun resolve(occurrences: List<Occurrence>, rows: List<StatementRow>, links: Map<String, String>): List<ForecastCommitment> {
        val byId = rows.associateBy { it.id }
        val claimed = HashSet<String>()
        val matched = HashMap<String, StatementRow>()
        // Explicit answers take precedence, including those for occurrences outside this month.
        // Resolve conflicting answers from offline devices in the same order on every device.
        val reserved = links.values.mapNotNullTo(HashSet(), ForecastPreferences::transactionId)
        occurrences.sortedBy { it.key }.forEach { one ->
            val row = ForecastPreferences.transactionId(links[one.key])?.let(byId::get) ?: return@forEach
            if (one.accepts(row) && claimed.add(row.id)) matched[one.key] = row
        }
        val options = occurrences.filter { it.key !in matched && links[it.key] != ForecastPreferences.NONE && !it.paid && (it.reliable() || it.linkedRows.isNotEmpty()) }
            .associate { one ->
                val linked = one.linkedRows.mapNotNull(byId::get).filter { it.id !in reserved && one.accepts(it) }
                one.key to when {
                    linked.isNotEmpty() -> linked
                    // An actual future ledger entry is distinct from any earlier row of the same size.
                    one.source == CommitmentSource.TRANSACTION || !one.reliable() -> emptyList()
                    else -> rows.filter { it.id !in reserved && fits(one, it) }
                }
            }
        val wanted = options.values.flatten().groupingBy { it.id }.eachCount()
        return occurrences.map { one ->
            val candidates = options[one.key].orEmpty()
            val unique = candidates.singleOrNull()?.takeIf { wanted[it.id] == 1 }
            val row = matched[one.key] ?: unique?.takeIf { it.id in one.linkedRows }
            // A real posting or a user-confirmed debit supplies evidence for this occurrence only.
            // Never turn a neighbouring recurrence with an undefined amount into a known one.
            val settledAmount = row?.cents?.takeIf { one.source == CommitmentSource.SCHEDULE && !one.amountKnown }
            ForecastCommitment(
                key = one.key, source = one.source, name = one.name, accountId = one.accountId, cents = settledAmount ?: one.cents, originalDate = one.originalDate, dueDate = one.dueDate,
                status = when {
                    row != null || (one.paid && links[one.key] != ForecastPreferences.NONE) -> CommitmentStatus.PAID
                    candidates.isNotEmpty() -> CommitmentStatus.NEEDS_REVIEW
                    else -> CommitmentStatus.PLANNED
                },
                matched = row, candidates = if (row == null) candidates else emptyList(), amountKnown = settledAmount != null || one.amountKnown, dateKnown = one.dateKnown,
                unlinked = links[one.key] == ForecastPreferences.NONE, moved = one.moved,
                singleExactSuggestion = row == null && unique != null && unique.cents == one.cents,
                originalDateKnown = one.originalDateKnown,
            )
        }
    }

    private fun Occurrence.reliable() = amountKnown && dateKnown

    private fun Occurrence.accepts(row: StatementRow) = !row.startingBalance && row.cents != 0L && !(row.pending && row.cents > 0) &&
        (if (source == CommitmentSource.SCHEDULE && !amountKnown) !row.pending && (row.cents < 0 || row.id in linkedRows)
         else (row.cents < 0) == (cents < 0 || !amountKnown)) &&
        (source != CommitmentSource.SCHEDULE || accountId == null || accountId == row.accountId)

    private fun fits(one: Occurrence, row: StatementRow): Boolean = one.accepts(row) && row.cents in one.amounts && (!row.onlyMoved || one.transferAccountId != null) &&
        kotlin.math.abs(ChronoUnit.DAYS.between(one.dueDate, row.date)) <= MAX_DAYS &&
        row.scheduleId == null &&
        (row.transferAccountId == null || row.transferAccountId == one.transferAccountId) && row.id !in one.excludedRows
}
