package com.azimulkabir.actua.data.forecast

import java.time.LocalDate
import java.time.YearMonth

enum class CommitmentSource { SCHEDULE, CARD_BILL, LOAN, /** A row already in the ledger with a date to come. */ TRANSACTION }

enum class CommitmentStatus {
    /** Expected; its amount is reserved. */
    PLANNED,

    /** The statement has rows that could be it and the user has to say which. Still reserved. */
    NEEDS_REVIEW,

    /** Its money already left (or entered) the balance, so it is no longer reserved. */
    PAID,
}

/** A statement row as the forecast needs it. */
data class StatementRow(
    val id: String,
    val accountId: String,
    val date: LocalDate,
    val cents: Long,
    val title: String,
    val scheduleId: String? = null,
    val transferAccountId: String? = null,
    val startingBalance: Boolean = false,
    /** Went to a cofrinho or another account of the same holder, so it paid nothing. */
    val onlyMoved: Boolean = false,
    /** A bank credit that has not posted yet is not spendable or proof of payment. */
    val pending: Boolean = false,
    /** Display only: masked local ledger account name, never an identifier or proof of origin. */
    val accountName: String? = null,
)

/** One occurrence of something to pay or receive. */
data class ForecastCommitment(
    /** The same on every device and every load: source, account, schedule and original date. */
    val key: String,
    val source: CommitmentSource,
    val name: String,
    val accountId: String?,
    /** Negative when it leaves the accounts. Zero without [amountKnown]. */
    val cents: Long,
    val originalDate: LocalDate,
    /** The date in force: the user's, when they corrected it. */
    val dueDate: LocalDate,
    val status: CommitmentStatus = CommitmentStatus.PLANNED,
    val matched: StatementRow? = null,
    val candidates: List<StatementRow> = emptyList(),
    val amountKnown: Boolean = true,
    val dateKnown: Boolean = true,
    val dismissed: Boolean = false,
    /** The user undid its link, so nothing is linked by itself. */
    val unlinked: Boolean = false,
    /** The user corrected the due date. */
    val moved: Boolean = false,
    /** Sole exact ledger candidate, exclusive to this occurrence, but not proof of settlement.
     * The full outflow remains reserved and a conservative allowance is still available. */
    val singleExactSuggestion: Boolean = false,
    /** False when clearing a manual date returns this commitment to the undated group. */
    val originalDateKnown: Boolean = dateKnown,
) {
    val isOutflow: Boolean get() = cents < 0 || !amountKnown
    val isOpen: Boolean get() = status != CommitmentStatus.PAID
    val reliable: Boolean get() = amountKnown && dateKnown
}

/** Why no daily amount can be suggested. */
enum class ForecastDoubtKind {
    BALANCE, INVESTED_RELATION, RESERVED_RELATION, ABSENT_POT, UNKNOWN_POT, CONTRADICTION,

    /** The bank's figures are old, or its consent ended. */
    STALE,
    SCHEDULE_AMOUNT_UNKNOWN, AMBIGUOUS_MATCH, CARD_UNRELIABLE, LOAN_UNRELIABLE, LOANS_ERROR,
}

data class ForecastDoubt(val kind: ForecastDoubtKind, val name: String, val accountId: String? = null, val commitmentKey: String? = null)

/** Everything the daily suggestion, its explanation and the calendar show. */
data class DailyForecast(
    val today: LocalDate,
    /** Open spendable accounts, excluding future rows and unposted credits. */
    val accountsCents: Long,
    /** Cofrinhos the user said are inside that balance. */
    val reservedCents: Long,
    val commitments: List<ForecastCommitment>,
    val dismissed: List<ForecastCommitment>,
    val doubts: List<ForecastDoubt>,
    val calculation: ForecastCalculation,
    /** The oldest of the banks' last updates; null without a linked bank. */
    val updatedAt: Long?,
    /** Rows no commitment uses, for the user to choose from. */
    val statement: List<StatementRow>,
    /** Kept accessible for undo even though their new due dates fall beyond this projection. */
    val postponed: List<ForecastCommitment> = emptyList(),
) {
    val end: LocalDate get() = YearMonth.from(today).atEndOfMonth()
    val availableCents: Long get() = accountsCents - reservedCents
    val suspended: Boolean get() = doubts.isNotEmpty()

    /** Null while a doubt could change the balance. */
    val dailyAllowanceCents: Long? get() = if (suspended) null else calculation.dailyAllowanceCents
    val openOutflows: List<ForecastCommitment> get() = commitments.filter { it.isOpen && it.isOutflow }
    val nextCommitment: ForecastCommitment? get() = openOutflows.firstOrNull { it.reliable }

    /** Rows the user could link to [commitment] by hand, the closest amounts first. */
    fun linkable(commitment: ForecastCommitment): List<StatementRow> = statement.filter { row ->
        row.cents != 0L && !row.pending &&
            (row.cents < 0) == commitment.isOutflow && (commitment.source != CommitmentSource.SCHEDULE || commitment.accountId == null || commitment.accountId == row.accountId)
    }.sortedWith(compareBy<StatementRow> { kotlin.math.abs(it.cents - commitment.cents) }.thenByDescending { it.date }).take(MAX_LINKABLE)

    private companion object { const val MAX_LINKABLE = 30 }
}
