package com.azimulkabir.actua.data.bank.institution

/** How the reserved money (cofrinhos) relates to the account's balance, once the user checks it in the bank's app. */
enum class ReservedRelation(val code: String) {
    INCLUDED("included"),
    ADDITIONAL("additional");

    companion object {
        /** Synced preference holding the answer for one Groschen account. Absent means "not known yet". */
        fun preference(accountId: String) = "groschen-reserved-relation-$accountId"

        fun of(code: String?): ReservedRelation? = entries.firstOrNull { it.code == code }
    }
}

/** What keeps a total from being confirmed. */
enum class WorthDoubt {
    /** The bank sent no balance. */
    NO_BALANCE,

    /** Balance and invested money differ and nobody said how they relate. */
    INVESTED_RELATION,

    /** Nobody said whether the cofrinhos are in the balance. */
    RESERVED_RELATION,

    /** A cofrinho known before is not in the bank's last listing: its last figure is kept, but it is not today's. */
    ABSENT_POT,

    /** A cofrinho came without an amount, or in another currency. */
    UNKNOWN_AMOUNT,

    /** The user said the cofrinhos are in the balance, but they add up to more than it. */
    CONTRADICTION,
}

/** One possible reading and the total it gives. */
data class WorthReading(val relation: ReservedRelation, val totalCents: Long)

/**
 * The account and its cofrinhos, kept apart, and their total only when nothing about it is in doubt.
 *
 * Open Finance Brasil (accounts 2.5.0-beta) says the available balance leaves reserved money out, but that
 * version is a draft and no document says what Mercado Pago does. So the total waits for the user.
 */
data class NetWorth(
    val accountCents: Long?,
    val investedCents: Long?,
    /** Reserved cofrinhos with a known amount in the account's currency. */
    val reservedCents: Long,
    val unknownPots: Int,
    /** Known amounts of listed investments; overlap with the account can withhold the total. */
    val investmentCents: Long,
    val relation: ReservedRelation?,
    val doubts: Set<WorthDoubt>,
    /** Null while any doubt is left. */
    val confirmedCents: Long?,
    /** The totals to choose from; an impossible one is left out. */
    val readings: List<WorthReading>,
    /** Last known money of the cofrinhos the bank's last listing left out. In no total until they come back or the user says they closed. */
    val absentCents: Long = 0,
    /** The bank did not identify whether the automatic balance and a separately listed position overlap. */
    val investmentOverlapPossible: Boolean = false,
) {
    companion object {
        fun of(balance: BankBalance?, reserved: List<ReservedPot>, investmentCents: Long, relation: ReservedRelation?, absentCents: Long = 0,
            unpricedInvestments: Int = 0, investmentOverlapPossible: Boolean = false): NetWorth {
            val known = reserved.filter { it.amount == PotAmount.KNOWN }
            val pots = known.sumOf { it.cents }
            val total = balance?.totalCents
            val doubts = buildSet {
                if (total == null) add(WorthDoubt.NO_BALANCE)
                if (balance?.confidence == BalanceConfidence.ESTIMATED || investmentOverlapPossible) add(WorthDoubt.INVESTED_RELATION)
                if (known.size < reserved.size || unpricedInvestments > 0) add(WorthDoubt.UNKNOWN_AMOUNT)
                if (absentCents != 0L) add(WorthDoubt.ABSENT_POT)
                if (pots != 0L && relation == null) add(WorthDoubt.RESERVED_RELATION)
                if (relation == ReservedRelation.INCLUDED && total != null && pots > total) add(WorthDoubt.CONTRADICTION)
            }
            fun with(answer: ReservedRelation) = (total ?: 0) + investmentCents + if (answer == ReservedRelation.ADDITIONAL) pots else 0
            return NetWorth(
                accountCents = total, investedCents = balance?.investedCents, reservedCents = pots, unknownPots = reserved.size - known.size + unpricedInvestments,
                investmentCents = investmentCents, relation = relation, doubts = doubts,
                confirmedCents = if (doubts.isEmpty()) with(relation ?: ReservedRelation.INCLUDED) else null,
                readings = if (total == null || pots == 0L || investmentOverlapPossible || unpricedInvestments > 0) emptyList() else ReservedRelation.entries
                    .filter { it == ReservedRelation.ADDITIONAL || pots <= total }.map { WorthReading(it, with(it)) },
                absentCents = absentCents, investmentOverlapPossible = investmentOverlapPossible,
            )
        }
    }
}
