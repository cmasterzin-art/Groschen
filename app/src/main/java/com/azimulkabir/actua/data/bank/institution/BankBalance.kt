package com.azimulkabir.actua.data.bank.institution

/** How far a balance can be trusted. */
enum class BalanceConfidence {
    /** The bank's own figure, with nothing to interpret. */
    CONFIRMED,

    /** The bank sent two figures and the user said how they relate. */
    USER_CONFIRMED,

    /** The bank sent two figures whose relation is not documented: the total is a safe lower bound. */
    ESTIMATED,
}

/** A bank account's figures, kept apart so the screen can say where each comes from. All in cents. */
data class BankBalance(
    /** What the bank says can be spent now. */
    val availableCents: Long,
    /** What the bank says it invested automatically; null when it sends none. */
    val investedCents: Long?,
    /** The account's money as Groschen compares it with its own balance. */
    val totalCents: Long,
    val confidence: BalanceConfidence,
) {
    companion object {
        /**
         * Never counts the same money twice. Pluggy documents `balance` as the available amount, and
         * Open Finance Brasil defines `automaticallyInvestedAmount` as the available amount *plus* the
         * automatic investment, yet some banks send the same value in both and others send only the
         * invested part. So, unless the bank's rule is documented or the user confirmed one
         * ([userChoice]), the total is the larger of the two figures, never their sum.
         */
        fun resolve(availableCents: Long, investedCents: Long?, institution: Institution?, userChoice: InvestedRelation?): BankBalance {
            if (investedCents == null || investedCents == 0L) {
                return BankBalance(availableCents, investedCents, availableCents, BalanceConfidence.CONFIRMED)
            }
            val documented = institution?.investedRelation
            val relation = userChoice ?: documented
            if (relation != null) {
                val total = when (relation) {
                    InvestedRelation.INCLUDED_IN_BALANCE -> availableCents
                    InvestedRelation.CONTAINS_BALANCE -> investedCents
                    InvestedRelation.SEPARATE -> Math.addExact(availableCents, investedCents)
                }
                return BankBalance(
                    availableCents, investedCents, total,
                    if (userChoice != null) BalanceConfidence.USER_CONFIRMED else BalanceConfidence.CONFIRMED,
                )
            }
            // With nothing available, or the same value twice, every plausible reading gives the same total.
            val unambiguous = availableCents == 0L || availableCents == investedCents
            return BankBalance(
                availableCents, investedCents, maxOf(availableCents, investedCents),
                if (unambiguous) BalanceConfidence.CONFIRMED else BalanceConfidence.ESTIMATED,
            )
        }

        /** Synced preference holding the user's [InvestedRelation] for one Groschen account. */
        fun relationPreference(accountId: String) = "groschen-invested-relation-$accountId"
    }
}
