package com.azimulkabir.actua.data.bank.institution

import java.time.LocalDate

/** How the cofrinhos are listed. Synced preference [PREFERENCE_ID]. */
enum class PotSort {
    NAME, BALANCE_HIGH, BALANCE_LOW, GOAL, LAST_MOVEMENT, CUSTOM;

    fun sorted(pots: List<PotView>): List<PotView> = when (this) {
        NAME -> pots.sortedBy { StatementReader.words(it.name) }
        BALANCE_HIGH -> pots.sortedByDescending { it.balanceCents }
        BALANCE_LOW -> pots.sortedBy { it.balanceCents }
        GOAL -> pots.sortedByDescending { it.goalPercent ?: -1 }
        LAST_MOVEMENT -> pots.sortedByDescending { it.lastChange ?: LocalDate.MIN }
        CUSTOM -> pots.sortedBy { it.settings.order ?: Int.MAX_VALUE }
    }

    companion object { const val PREFERENCE_ID = "groschen-cofrinho-sort" }
}

/** Every cofrinho of every bank, with sums that leave out what is not known. */
data class PotsOverview(val panels: List<BankPanel>, val today: LocalDate) {
    val pots: List<PotView> = panels.flatMap { it.pots }.filterNot { it.missing }
    val gone: List<PotView> = panels.flatMap { it.pots }.filter { it.missing }

    /** What the banks report. Cofrinhos kept from the statement are never added to it. */
    val listedCents: Long get() = pots.filter { it.source != PotSource.LOCAL && it.counts }.sumOf { it.balanceCents }
    val statementCents: Long get() = pots.filter { it.source == PotSource.LOCAL }.sumOf { it.balanceCents }
    val unknown: Int get() = pots.count { !it.counts }

    private fun inMonth(date: LocalDate) = date.year == today.year && date.month == today.month
    private val moves = pots.flatMap { it.movements }.filter { inMonth(it.date) }
    val monthInCents: Long get() = -moves.filter { it.amountCents < 0 }.sumOf { it.amountCents }
    val monthOutCents: Long get() = moves.filter { it.amountCents > 0 }.sumOf { it.amountCents }

    /** Yield the bank confirmed, and growth that looks like it, for the cofrinhos themselves this month. */
    val monthYield: YieldAmount get() = YieldAmount(
        pots.flatMap { it.yields }.filter { inMonth(it.date) && it.source == YieldSource.CONFIRMED }.sumOf { it.cents },
        pots.flatMap { it.yields }.filter { inMonth(it.date) && it.source == YieldSource.ESTIMATED }.sumOf { it.cents } +
            pots.flatMap { it.gaps }.filter { it.yieldLike && inMonth(it.day) }.sumOf { it.cents },
    )

    /** Saved toward goals and the goals' sum, for the cofrinhos that have one. */
    val goals: Pair<Long, Long>? get() = pots.filter { it.goalCents != null && it.counts }.takeIf { it.isNotEmpty() }
        ?.let { list -> list.sumOf { minOf(it.balanceCents, it.goalCents!!) } to list.sumOf { it.goalCents!! } }

    /** Tenths of a percent of the listed total, or null when it is not part of it. */
    fun share(pot: PotView): Int? = listedCents.takeIf { it > 0 && pot.counts && pot.source != PotSource.LOCAL }?.let { (pot.balanceCents * 1000 / it).toInt() }

    fun evolution(range: EvolutionRange): List<EvolutionPoint> =
        PotEvolution.total(pots.filter { it.counts }.associate { it.key to it.history }, { key -> pots.first { it.key == key }.accountId.orEmpty() }, range, today)
}

/** What keeps Home from showing a net worth. */
enum class HomeDoubt { RESERVED_RELATION, UNKNOWN_AMOUNT, LOANS, DEBT_TWICE }

/** The banks' part of Home: net worth, cofrinhos and what is due. */
data class HomeBank(
    /** Groschen's own open accounts, cards and cofrinho accounts left out. */
    val accountsCents: Long,
    val potsCents: Long,
    /** Some cofrinhos are already inside the accounts' figure and are not added again. */
    val potsInsideCents: Long,
    /** Card balances and the debt of active contracts, positive. */
    val debtsCents: Long,
    val doubts: Set<HomeDoubt>,
    val pots: List<PotView>,
    val yieldMonth: YieldAmount,
    val dues: List<Pair<LoanContract, LoanDue>>,
    /** Contracts with overdue installments. */
    val pastDue: Int,
    val updatedAt: Long?,
    val stale: Boolean,
) {
    /** Null while something about it is in doubt. */
    val totalCents: Long? get() = if (doubts.isEmpty()) accountsCents + potsCents - potsInsideCents - debtsCents else null

    data class Ledger(val id: String, val balanceCents: Long, val card: Boolean, val debt: Boolean)

    companion object {
        fun of(panels: List<BankPanel>, ledger: List<Ledger>, today: LocalDate): HomeBank? {
            val overview = PotsOverview(panels, today)
            val listed = overview.pots.filter { it.source != PotSource.LOCAL }
            val loans = LoansSummary.of(panels.flatMap { it.loans }, today)
            if (listed.isEmpty() && loans.all.isEmpty()) return null
            val investments = panels.flatMap { it.accounts }.filter { it.kind == SnapshotKind.INVESTMENT }.mapTo(HashSet()) { it.id }
            val worths = panels.flatMap { it.worths.values }
            val cards = ledger.filter { it.card }
            val accounts = ledger.filter { !it.card && it.id !in investments }
            val doubts = buildSet {
                if (worths.any { WorthDoubt.RESERVED_RELATION in it.doubts || WorthDoubt.CONTRADICTION in it.doubts }) add(HomeDoubt.RESERVED_RELATION)
                if (worths.any { it.unknownPots > 0 }) add(HomeDoubt.UNKNOWN_AMOUNT)
                if (loans.withoutOutstanding > 0 || loans.unknown.isNotEmpty() || panels.any { it.loansState == DataState.ERROR }) add(HomeDoubt.LOANS)
                // The user may already keep the same debt as an account.
                if (loans.outstandingCents > 0 && accounts.any { it.debt && it.balanceCents < 0 }) add(HomeDoubt.DEBT_TWICE)
            }
            val snapshots = panels.flatMap { it.accounts }.mapNotNull { it.snapshot }
            return HomeBank(
                accountsCents = accounts.sumOf { it.balanceCents },
                potsCents = ledger.filter { it.id in investments }.sumOf { it.balanceCents } + worths.sumOf { it.reservedCents },
                potsInsideCents = worths.filter { it.relation == ReservedRelation.INCLUDED }.sumOf { it.reservedCents },
                debtsCents = -cards.sumOf { it.balanceCents } + loans.outstandingCents,
                doubts = doubts, pots = PotSort.BALANCE_HIGH.sorted(listed), yieldMonth = panels.fold(YieldAmount()) { sum, panel ->
                    YieldAmount(sum.confirmedCents + panel.yields.month.confirmedCents, sum.estimatedCents + panel.yields.month.estimatedCents) },
                dues = loans.active.flatMap { loan -> loan.upcoming(today, 1).map { loan to it } }.sortedBy { it.second.date }, pastDue = loans.pastDue,
                updatedAt = snapshots.mapNotNull { it.bankUpdatedAt }.minOrNull(), stale = panels.any { it.state == DataState.STALE || it.state == DataState.CONSENT_EXPIRED },
            )
        }
    }
}
