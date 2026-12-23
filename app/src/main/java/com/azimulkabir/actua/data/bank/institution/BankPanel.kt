package com.azimulkabir.actua.data.bank.institution

import com.azimulkabir.actua.data.bank.InvestmentSync
import com.azimulkabir.actua.data.budget.model.ActualTransaction
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** One linked account of the institution, as the panel needs it. */
data class PanelAccount(
    val id: String,
    val name: String,
    val kind: SnapshotKind,
    /** Every row Groschen holds, and only the cleared ones. */
    val balanceCents: Long,
    val clearedCents: Long,
    /** The bank's balance saved on the last sync (`balance_current`). */
    val bankCents: Long?,
    val snapshot: BankAccountSnapshot?,
    val lastSync: Long? = null,
)

/** A statement row with what Groschen understood of it. */
data class PanelRow(
    val transaction: ActualTransaction,
    val card: Boolean,
    val reading: StatementReading,
) {
    val id: String get() = transaction.id
    val date: LocalDate get() = day(transaction.date)
    val amountCents: Long get() = transaction.amountCents
    /** The name to show: the bank's counterparty, the payee in Groschen or the bank's own text. */
    val title: String get() = reading.counterparty ?: transaction.payeeName ?: reading.original
}

/** Why the bank's balance and Groschen's may differ. The first ones explain the exact difference. */
enum class DivergenceCause {
    /** Up to 0.3.0 the invested money was added on top of the balance; this is that same amount. */
    INVESTED_COUNTED_TWICE,

    /** The bank sent a balance and an invested amount without saying how they relate. */
    INVESTED_RELATION_UNKNOWN,

    /** The card's figure is the used limit, installments to come included. */
    CARD_USED_LIMIT,

    /** Rows the bank listed before and no longer lists. */
    VANISHED_ROWS,

    /** Rows Groschen holds that the bank has not posted. */
    PENDING_ROWS,

    /** The bank reports blocked money. */
    BLOCKED_MONEY,

    /** The bank's last update is old, or did not refresh everything. */
    STALE_DATA,

    /** The balance moved and no movement explains it yet. */
    MISSING_MOVEMENT,
}

data class BalanceDivergence(
    val bankCents: Long,
    val groschenCents: Long,
    val causes: List<DivergenceCause>,
    val updatedAt: Long?,
) {
    val differenceCents: Long get() = bankCents - groschenCents
}

object Divergences {
    /** Compares like Actual's reconcile: the bank's balance against the cleared rows. Null when they agree. */
    fun of(account: PanelAccount, pendingCents: Long, projectedInstallmentsCents: Long, now: Instant): BalanceDivergence? {
        val bank = account.bankCents ?: return null
        val difference = bank - account.clearedCents
        if (difference == 0L) return null
        val snapshot = account.snapshot
        val balance = snapshot?.balance
        val causes = buildList {
            if (balance?.investedCents != null && balance.confidence != BalanceConfidence.USER_CONFIRMED) {
                val doubled = balance.availableCents + balance.investedCents - balance.totalCents
                if (doubled > 0 && difference == -doubled) add(DivergenceCause.INVESTED_COUNTED_TWICE)
                if (balance.confidence == BalanceConfidence.ESTIMATED) add(DivergenceCause.INVESTED_RELATION_UNKNOWN)
            }
            if (account.kind == SnapshotKind.CARD && (projectedInstallmentsCents > 0 || snapshot?.card != null)) add(DivergenceCause.CARD_USED_LIMIT)
            if (snapshot?.vanished?.isNotEmpty() == true) add(DivergenceCause.VANISHED_ROWS)
            if (pendingCents != 0L) add(DivergenceCause.PENDING_ROWS)
            if ((snapshot?.blockedCents ?: 0) > 0) add(DivergenceCause.BLOCKED_MONEY)
            if (snapshot != null && BankPanels.isStale(snapshot, now)) add(DivergenceCause.STALE_DATA)
            add(DivergenceCause.MISSING_MOVEMENT)
        }
        return BalanceDivergence(bank, account.clearedCents, causes, snapshot?.balanceReadAt ?: snapshot?.bankUpdatedAt)
    }
}

/** A card with everything the bank and the statement say about it. */
data class CardPanel(
    val account: PanelAccount,
    val figures: CardFigures?,
    val bills: List<BillView>,
    val billsState: DataState,
    /** Purchases, minus refunds, the bank still has on the open bill (pending rows). Positive cents. */
    val openBillCents: Long?,
    val plans: List<InstallmentPlan>,
    val payments: List<PanelRow>,
) {
    /** The next bill to pay: closed, not known to be paid and not past due by more than a month. */
    fun nextBill(today: LocalDate): BillView? = bills.filter { it.status != BillStatus.PAID && day(it.bill.dueDay) >= today }.minByOrNull { it.bill.dueDay }

    /** Month → installments still to come, projected. */
    val futureInstallments: List<Pair<YearMonth, Long>> get() = plans.flatMap { plan -> plan.projected.filter { it.number > plan.current } }
        .groupBy { it.month }.map { (month, list) -> month to list.sumOf { it.cents } }.sortedBy { it.first }
}

/** A refund row with its purchase, or the purchases to choose from. */
data class RefundReview(val refund: PanelRow, val purchase: PanelRow?, val candidates: List<PanelRow>, val confirmedByUser: Boolean)

/** Money in and out of the month, leaving out what only changed place. Both positive. */
data class MonthFlow(val inCents: Long, val outCents: Long)

/** Everything the institution's panel shows, read from the budget and the last snapshots. */
data class BankPanel(
    val institution: Institution,
    val accounts: List<PanelAccount>,
    /** The checking account the panel opened on, or the institution's first one. */
    val main: PanelAccount?,
    val rows: List<PanelRow>,
    val month: MonthFlow,
    val pots: List<PotView>,
    /** Recognized cofrinho rows that belong to no cofrinho yet. */
    val unassigned: List<PotMovement>,
    val yields: YieldSummary,
    val cards: List<CardPanel>,
    val refunds: List<RefundReview>,
    val divergences: Map<String, BalanceDivergence>,
    val state: DataState,
    val history: List<SyncRun>,
    val investedChoice: InvestedRelation?,
) {
    /** What the bank itself lists as cofrinhos. */
    val listedPotsCents: Long get() = pots.filter { it.source != PotSource.LOCAL }.sumOf { it.balanceCents }

    /** What the statement alone adds up to in cofrinhos kept in Groschen. Never added to the bank's figure. */
    val statementPotsCents: Long get() = pots.filter { it.source == PotSource.LOCAL }.sumOf { it.balanceCents }

    /**
     * Account plus the cofrinhos the bank lists as investments. Reserved balances stay out: nobody
     * documents whether the account's balance already holds them. Null without a bank balance.
     */
    val consolidatedCents: Long? get() = main?.let { it.snapshot?.balance?.totalCents ?: it.bankCents }
        ?.plus(pots.filter { it.source == PotSource.INVESTMENT }.sumOf { it.balanceCents })
}

/** What [BankPanels.build] reads. Kept as plain data so it runs without a database. */
data class PanelInput(
    val institution: Institution,
    val accounts: List<PanelAccount>,
    val openedAccountId: String,
    val transactions: List<ActualTransaction>,
    val potSettings: List<PotSettings>,
    /** Account id → its rules; an account without them follows [defaultWords]. */
    val potRules: Map<String, PotRules>,
    val defaultWords: List<String>,
    val potAnswers: Map<String, String>,
    val refundAnswers: Map<String, String>,
    val history: List<SyncRun>,
    val investedChoice: InvestedRelation?,
    val now: Instant,
    val today: LocalDate,
)

object BankPanels {
    /** Meu Pluggy refreshes daily; two missed days mean the figures are old. */
    private const val STALE_HOURS = 48L

    private val MOVES = setOf(OperationKind.OWN_TRANSFER, OperationKind.CARD_PAYMENT, OperationKind.APPLICATION, OperationKind.REDEMPTION)

    fun isStale(snapshot: BankAccountSnapshot, now: Instant): Boolean = snapshot.itemStatus == "OUTDATED" || snapshot.staleProducts.isNotEmpty() ||
        snapshot.bankUpdatedAt?.let { ChronoUnit.HOURS.between(Instant.ofEpochMilli(maxOf(it, snapshot.balanceReadAt ?: 0)), now) >= STALE_HOURS } == true

    /** The connection's state, from the last snapshot. A consent that ended wins over everything else. */
    fun state(snapshot: BankAccountSnapshot?, now: Instant): DataState = when {
        snapshot == null -> DataState.NOT_REPORTED
        snapshot.consentExpiresAt?.let { it <= now.toEpochMilli() } == true -> DataState.CONSENT_EXPIRED
        isStale(snapshot, now) -> DataState.STALE
        else -> DataState.AVAILABLE
    }

    fun build(input: PanelInput): BankPanel {
        val byId = input.accounts.associateBy { it.id }
        val live = input.transactions.filter { !it.tombstone && it.parentId == null }
        val rows = live.mapNotNull { row ->
            val account = byId[row.accountId] ?: return@mapNotNull null
            if (account.kind == SnapshotKind.INVESTMENT) return@mapNotNull null
            val card = account.kind == SnapshotKind.CARD
            PanelRow(row, card, read(row, card, input.institution))
        }.sortedWith(compareByDescending<PanelRow> { it.transaction.date }.thenByDescending { it.transaction.sortOrder ?: 0.0 })
        val main = byId[input.openedAccountId]?.takeIf { it.kind == SnapshotKind.BANK }
            ?: input.accounts.firstOrNull { it.kind == SnapshotKind.BANK }

        val yieldRows = yieldRows(live, rows, byId)
        val movements = rows.filter { isPotMovement(it, input, byId) }.map { PotMovement(it.id, it.transaction.accountId, it.date, it.amountCents, potText(it)) }
        val assigned = PotAssignments.resolve(movements, input.potSettings, input.potAnswers)
        val month = YearMonth.from(input.today)
        val flow = rows.filter { YearMonth.from(it.date) == month && it.transaction.transferId == null && !it.transaction.startingBalance &&
            // A bill paid from here is spending only when its card, with the purchases, is not linked.
            (it.reading.kind !in MOVES || (it.reading.kind == OperationKind.CARD_PAYMENT && !it.card && input.accounts.none { account -> account.kind == SnapshotKind.CARD })) }
        val cards = input.accounts.filter { it.kind == SnapshotKind.CARD }.map { card(it, rows.filter { row -> row.transaction.accountId == it.id }) }
        val refunds = refunds(rows, input.refundAnswers)
        val pots = pots(input, live, movements, assigned, yieldRows)
        return BankPanel(
            institution = input.institution, accounts = input.accounts, main = main, rows = rows,
            month = MonthFlow(flow.filter { it.amountCents > 0 }.sumOf { it.amountCents }, -flow.filter { it.amountCents < 0 }.sumOf { it.amountCents }),
            pots = pots,
            unassigned = movements.filter { it.transactionId !in assigned && it.transactionId !in input.potAnswers },
            yields = Yields.summarize(yieldRows, input.today),
            cards = cards, refunds = refunds,
            divergences = input.accounts.mapNotNull { account ->
                val pending = account.balanceCents - account.clearedCents
                val projected = cards.firstOrNull { it.account.id == account.id }?.plans?.sumOf { it.remainingCents } ?: 0
                Divergences.of(account, pending, projected, input.now)?.let { account.id to it }
            }.toMap(),
            state = state((main ?: input.accounts.firstOrNull())?.snapshot, input.now),
            history = input.history, investedChoice = input.investedChoice,
        )
    }

    fun read(row: ActualTransaction, card: Boolean, institution: Institution?): StatementReading =
        StatementReader.read(row.rawSyncedData, row.amountCents, card, institution, listOfNotNull(row.importedPayee ?: row.payeeName, row.notes).joinToString(" "))
            // Up to 0.3.0 a row kept the "pending" copy after it posted; its cleared mark was always current.
            .let { if (it.pending && row.cleared) it.copy(pending = false) else it }

    private fun potText(row: PanelRow): String = row.reading.original.ifBlank { row.title }

    /** The user's answer for the row, then the account's own rules, then the bank's structured reading or the budget-wide words. */
    private fun isPotMovement(row: PanelRow, input: PanelInput, accounts: Map<String, PanelAccount>): Boolean {
        val transaction = row.transaction
        if (row.card || transaction.isParent || transaction.startingBalance) return false
        // Already the other side of a listed cofrinho, which counts it: a local one would count it again.
        if (accounts[transaction.transferAccountId]?.kind == SnapshotKind.INVESTMENT) return false
        input.potAnswers[row.id]?.let { return it != PotAssignments.NOT_A_POT }
        // A recognized yield is money earned, not money moved.
        if (row.reading.kind == OperationKind.YIELD) return false
        val texts = listOf(row.reading.original, transaction.payeeName, transaction.importedPayee, transaction.notes)
        val rules = input.potRules[transaction.accountId] ?: PotRules(input.defaultWords)
        return rules.matches(texts)
    }

    private fun yieldRows(live: List<ActualTransaction>, rows: List<PanelRow>, accounts: Map<String, PanelAccount>): List<YieldRow> =
        live.filter { accounts[it.accountId]?.kind == SnapshotKind.INVESTMENT }.mapNotNull { row ->
            when {
                InvestmentSync.isConfirmedYield(row.rawSyncedData, row.amountCents) -> YieldRow(row.accountId, day(row.date), row.amountCents, YieldSource.CONFIRMED)
                row.financialId?.startsWith(InvestmentSync.YIELD_ID_PREFIX) == true -> YieldRow(row.accountId, day(row.date), row.amountCents, YieldSource.ESTIMATED)
                else -> null
            }
        } + rows.filter { !it.card && it.reading.kind == OperationKind.YIELD && it.amountCents > 0 }
            .map { YieldRow(it.transaction.accountId, it.date, it.amountCents, YieldSource.CONFIRMED) }

    private fun pots(
        input: PanelInput, live: List<ActualTransaction>, movements: List<PotMovement>, assigned: Map<String, String>, yields: List<YieldRow>,
    ): List<PotView> {
        val settings = input.potSettings.associateBy { it.key }
        val investments = input.accounts.filter { it.kind == SnapshotKind.INVESTMENT }.map { account ->
            val key = "investment:${account.id}"
            val listed = account.snapshot?.pots?.firstOrNull()
            val earned = yields.filter { it.accountId == account.id }
            val moves = live.filter { row ->
                row.accountId == account.id && !row.startingBalance && row.financialId?.startsWith(InvestmentSync.YIELD_ID_PREFIX) != true &&
                    !InvestmentSync.isConfirmedYield(row.rawSyncedData, row.amountCents)
            }.map { PotMovement(it.id, account.id, day(it.date), -it.amountCents, it.payeeName ?: it.importedPayee.orEmpty()) }
            view(key, PotSource.INVESTMENT, account.name, listed?.cents ?: account.bankCents ?: account.balanceCents,
                settings[key], account.id, listed?.rate, moves, earned, account.snapshot?.bankUpdatedAt)
        }
        val reserved = input.accounts.filter { it.kind == SnapshotKind.BANK }.flatMap { account ->
            val snapshot = account.snapshot ?: return@flatMap emptyList()
            val listed = input.accounts.filter { it.kind == SnapshotKind.INVESTMENT }
                .mapNotNull { it.snapshot?.pots?.firstOrNull() }.map { (it.name ?: "") to it.cents }
            Pots.withoutListed(snapshot.pots, listed).map { pot ->
                val key = "reserved:${account.id}:${pot.id}"
                view(key, PotSource.RESERVED, pot.name ?: "", pot.cents, settings[key], account.id, pot.rate, emptyList(), emptyList(), snapshot.bankUpdatedAt)
            }
        }
        val local = input.potSettings.filter { it.isLocal && input.accounts.any { account -> account.id == it.accountId } }.map { pot ->
            val moves = movements.filter { assigned[it.transactionId] == pot.key }
            view(pot.key, PotSource.LOCAL, pot.name.orEmpty(), Pots.localBalance(pot.openingCents, moves), pot, pot.accountId, null, moves,
                emptyList(), moves.maxOfOrNull { it.date }?.atStartOfDay(java.time.ZoneOffset.UTC)?.toInstant()?.toEpochMilli())
        }
        return investments + reserved + local
    }

    private fun view(
        key: String, source: PotSource, bankName: String, balance: Long, settings: PotSettings?, accountId: String?, rate: PotRate?,
        moves: List<PotMovement>, earned: List<YieldRow>, updatedAt: Long?,
    ) = PotView(
        key = key, source = source, name = settings?.name ?: bankName, balanceCents = balance, settings = settings ?: PotSettings(key),
        accountId = accountId, rate = rate,
        depositedCents = -moves.filter { it.amountCents < 0 }.sumOf { it.amountCents },
        withdrawnCents = moves.filter { it.amountCents > 0 }.sumOf { it.amountCents },
        yield = earned.fold(YieldAmount(), YieldAmount::plus), updatedAt = updatedAt,
        movements = moves.sortedByDescending { it.date },
        yields = earned,
    )

    private fun card(account: PanelAccount, rows: List<PanelRow>): CardPanel {
        val pending = rows.filter { it.reading.pending && it.reading.kind != OperationKind.CARD_PAYMENT }
        return CardPanel(
            account = account, figures = account.snapshot?.card, bills = CardBills.views(account.snapshot?.bills.orEmpty()),
            billsState = account.snapshot?.billsState ?: DataState.NOT_REPORTED,
            openBillCents = pending.takeIf { it.isNotEmpty() }?.let { list -> -list.sumOf { it.amountCents } },
            plans = InstallmentPlans.build(rows.filter { it.amountCents < 0 }.mapNotNull { row ->
                row.reading.installment?.let { InstallmentRow(row.id, row.date, row.amountCents, row.reading.counterparty ?: row.reading.original, it) }
            }),
            payments = rows.filter { it.reading.kind == OperationKind.CARD_PAYMENT },
        )
    }

    private fun refunds(rows: List<PanelRow>, answers: Map<String, String>): List<RefundReview> {
        fun PanelRow.asRefund() = RefundRow(id, transaction.accountId, date, amountCents, reading.counterparty ?: reading.original)
        val byId = rows.associateBy { it.id }
        val refunds = rows.filter { it.amountCents > 0 && it.reading.kind == OperationKind.REFUND }
        val purchases = rows.filter { it.amountCents < 0 && it.reading.kind !in MOVES }
        // An answer whose purchase no longer exists counts as unanswered.
        val valid = answers.filterValues { it.isEmpty() || it in byId }
        return RefundMatcher.match(refunds.map { it.asRefund() }, purchases.map { it.asRefund() }, valid.filterKeys { id -> refunds.any { it.id == id } }).map { match ->
            RefundReview(byId.getValue(match.refundId), match.purchaseId?.let(byId::get), match.candidates.mapNotNull(byId::get), match.confirmedByUser)
        }
    }
}

/** `YYYYMMDD` as a date. */
internal fun day(yyyymmdd: Int): LocalDate = LocalDate.of(yyyymmdd / 10000, yyyymmdd / 100 % 100, yyyymmdd % 100)

/** A checking or card row that could be one side of a transfer between the user's own accounts. */
data class OwnMove(val id: String, val accountId: String, val date: LocalDate, val amountCents: Long, val cardAccount: Boolean, val kind: OperationKind)

/**
 * Rows of two linked accounts that are the same move: a card bill paid from checking, or money sent
 * between accounts of the same holder. Both sides must say so (or the card side is a payment and the
 * other names a bill payment), the values must be opposite and at most three days apart, and each
 * must be the other's only option. Anything less is left for the user.
 */
object OwnMoves {
    private const val MAX_DAYS = 3L

    /** Pairs with at least one side in [newIds]. The outgoing row comes first. */
    fun pairs(rows: List<OwnMove>, newIds: Set<String>): List<Pair<String, String>> {
        val out = rows.filter { it.amountCents < 0 }
        val into = rows.filter { it.amountCents > 0 }
        fun fits(from: OwnMove, to: OwnMove) = from.amountCents == -to.amountCents && from.accountId != to.accountId &&
            kotlin.math.abs(ChronoUnit.DAYS.between(from.date, to.date)) <= MAX_DAYS && !from.cardAccount &&
            if (to.cardAccount) from.kind == OperationKind.CARD_PAYMENT && to.kind == OperationKind.CARD_PAYMENT
            else from.kind == OperationKind.OWN_TRANSFER && to.kind == OperationKind.OWN_TRANSFER
        return out.mapNotNull { from ->
            val to = into.filter { fits(from, it) }.singleOrNull() ?: return@mapNotNull null
            if (out.count { fits(it, to) } != 1 || (from.id !in newIds && to.id !in newIds)) null else from.id to to.id
        }
    }
}
