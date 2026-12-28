package com.azimulkabir.actua.data.bank.institution

import com.azimulkabir.actua.data.bank.InvestmentSync
import com.azimulkabir.actua.data.budget.model.ActualTransaction
import com.azimulkabir.actua.util.PrivacyText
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
    val title: String get() = PrivacyText.title(reading.counterparty ?: transaction.payeeName ?: reading.original, reading.original)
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
    /** The account and its cofrinhos, with a total only when nothing is in doubt. */
    val worth: NetWorth = NetWorth.of(null, emptyList(), 0, null),
    /** The same for every checking account of the institution, by id. */
    val worths: Map<String, NetWorth> = emptyMap(),
    /** Money the bank reserves that the user said is no cofrinho. */
    val otherReserves: List<PotView> = emptyList(),
    /** Row id → the cofrinho it seems to belong to. Waiting for the user. */
    val suggestions: Map<String, PotSuggestion> = emptyMap(),
    val loans: List<LoanContract> = emptyList(),
    val loansState: DataState = DataState.NOT_REPORTED,
    val loanPayments: List<LoanPaymentMatch> = emptyList(),
    val pix: PixBook = PixBook(emptyList(), emptyList()),
    /** A display slot, never a connection identifier. Null for links with unknown or server origin. */
    val profileNumber: Int? = null,
) {
    /** What the bank itself lists as cofrinhos. */
    val listedPotsCents: Long get() = pots.filter { it.source != PotSource.LOCAL && it.counts }.sumOf { it.balanceCents }

    /** What the statement alone adds up to in cofrinhos kept in Groschen. Never added to the bank's figure. */
    val statementPotsCents: Long get() = pots.filter { it.source == PotSource.LOCAL }.sumOf { it.balanceCents }

    /** Money known to be earning. Reserved cofrinhos join it only once they are known to be apart from the balance. */
    val earningCents: Long get() = (worth.investedCents ?: 0) + worth.investmentCents + if (worth.relation == ReservedRelation.ADDITIONAL) worth.reservedCents else 0

    /** Don't project a guessed principal: partial or overlapping product values are shown separately. */
    val confirmedEarningCents: Long? get() = earningCents.takeIf { !worth.investmentOverlapPossible &&
        WorthDoubt.UNKNOWN_AMOUNT !in worth.doubts && pots.none { it.source == PotSource.INVESTMENT && !it.counts } }

    /** Why there is no card, as far as the connection says. An empty list never proves there is none. */
    val cardAbsence: CardAbsence? get() = when {
        cards.isNotEmpty() -> null
        state == DataState.CONSENT_EXPIRED || main?.snapshot == null -> CardAbsence.UNKNOWN
        main.snapshot.unspecifiedPartialRefresh || "creditCards" in main.snapshot.staleProducts -> CardAbsence.TEMPORARY
        main.snapshot.cardsAuthorized == false -> CardAbsence.NOT_AUTHORIZED
        else -> CardAbsence.NOT_PROVIDED
    }
}

enum class CardAbsence { NOT_PROVIDED, NOT_AUTHORIZED, TEMPORARY, UNKNOWN }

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
    /** Account id → how its cofrinhos relate to its balance. */
    val reservedChoices: Map<String, ReservedRelation> = emptyMap(),
    val potRecords: Map<String, PotRecord> = emptyMap(),
    val potHistory: Map<String, List<PotObservation>> = emptyMap(),
    /** Row id → the kind the user gave it. */
    val operationAnswers: Map<String, String> = emptyMap(),
    val loanAnswers: Map<String, String> = emptyMap(),
)

object BankPanels {
    /** Meu Pluggy refreshes daily; two missed days mean the figures are old. */
    private const val STALE_HOURS = 48L
    private val BALANCE_PRODUCTS = setOf("accounts", "transactions")

    private val MOVES = setOf(OperationKind.OWN_TRANSFER, OperationKind.CARD_PAYMENT, OperationKind.APPLICATION, OperationKind.REDEMPTION)

    fun isStale(snapshot: BankAccountSnapshot, now: Instant): Boolean = snapshot.itemStatus == "OUTDATED" || snapshot.unspecifiedPartialRefresh || snapshot.staleProducts.isNotEmpty() ||
        isOld(snapshot, now)

    private fun isOld(snapshot: BankAccountSnapshot, now: Instant): Boolean =
        snapshot.bankUpdatedAt?.let { ChronoUnit.HOURS.between(Instant.ofEpochMilli(maxOf(it, snapshot.balanceReadAt ?: 0)), now) >= STALE_HOURS } == true

    /** Like [isStale], but only for what moves a balance: an investment or loan product left behind does not count. */
    fun isBalanceStale(snapshot: BankAccountSnapshot, now: Instant): Boolean = snapshot.itemStatus == "OUTDATED" || snapshot.unspecifiedPartialRefresh || isOld(snapshot, now) ||
        (snapshot.bankUpdatedAt == null && ChronoUnit.HOURS.between(Instant.ofEpochMilli(snapshot.balanceReadAt ?: snapshot.fetchedAt), now) >= STALE_HOURS) ||
        (snapshot.kind == SnapshotKind.CARD && snapshot.billsState == DataState.ERROR) ||
        snapshot.staleProducts.any { it in BALANCE_PRODUCTS || (snapshot.kind == SnapshotKind.CARD && it == "creditCards") } ||
        state(snapshot, now) == DataState.CONSENT_EXPIRED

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
            val reading = read(row, card, input.institution)
            PanelRow(row, card, OperationAnswers.of(input.operationAnswers[row.id])?.let { reading.copy(kind = it, evidence = Evidence.USER) } ?: reading)
        }.sortedWith(compareByDescending<PanelRow> { it.transaction.date }.thenByDescending { it.transaction.sortOrder ?: 0.0 })
        val main = byId[input.openedAccountId]?.takeIf { it.kind == SnapshotKind.BANK }
            ?: input.accounts.firstOrNull { it.kind == SnapshotKind.BANK }

        val yieldRows = yieldRows(live, rows, byId)
        val movements = rows.mapNotNull { potMovement(it, input, byId) }
        val reserved = reservedPots(input)
        val aliases = input.potSettings.mapNotNull { pot -> pot.continues?.let { it to pot.key } }.toMap()
        val assigned = PotAssignments.resolve(movements, input.potSettings, input.potAnswers.mapValues { aliases[it.value] ?: it.value },
            reserved.filterNot { it.settings.notPot }.associate { it.key to it.accountId!! })
        val open = movements.filter { it.transactionId !in assigned && it.transactionId !in input.potAnswers }
        val month = YearMonth.from(input.today)
        // These Open Finance panels summarize observed outgoings and receipts, not future/pending
        // transactions or credits to a card limit. Card refunds remain visible in the statement.
        val openFinancePanel = input.institution in setOf(Institutions.NUBANK, Institutions.ITAU)
        val flow = rows.filter { (!openFinancePanel || (!it.reading.pending && it.date <= input.today && (!it.card || it.amountCents < 0))) &&
            YearMonth.from(it.date) == month && it.transaction.transferId == null && !it.transaction.startingBalance &&
            // A bill paid from here is spending only when its card, with the purchases, is not linked.
            (it.reading.kind !in MOVES || (it.reading.kind == OperationKind.CARD_PAYMENT && !it.card && input.accounts.none { account -> account.kind == SnapshotKind.CARD })) }
        val cards = input.accounts.filter { it.kind == SnapshotKind.CARD }.map { card(it, rows.filter { row -> row.transaction.accountId == it.id }, input.institution.pendingBillEstimate) }
        val refunds = refunds(rows, input.refundAnswers)
        val withMoves = reserved.map { pot ->
            val moves = movements.filter { assigned[it.transactionId] == pot.key }.sortedByDescending { it.date }
            pot.copy(movements = moves, depositedCents = -moves.filter { it.amountCents < 0 }.sumOf { it.amountCents },
                withdrawnCents = moves.filter { it.amountCents > 0 }.sumOf { it.amountCents },
                gaps = PotSuggestions.gaps(pot.history, moves, open.filter { it.accountId == pot.accountId }))
        }
        val (others, listed) = withMoves.partition { it.settings.notPot }
        val pots = pots(input, live, movements, assigned, yieldRows, listed)
        val investments = pots.filter { it.source == PotSource.INVESTMENT }
        // Investments belong to the connection, not whichever account happened to open the panel.
        val holder = if (openFinancePanel) input.accounts.filter { it.kind == SnapshotKind.BANK }.minByOrNull { it.id }?.id else main?.id
        val itauAutoInvestment = input.institution == Institutions.ITAU &&
            input.accounts.any { it.kind == SnapshotKind.BANK && (it.snapshot?.balance?.investedCents ?: 0L) > 0L }
        val worths = input.accounts.filter { it.kind == SnapshotKind.BANK }.associate { account ->
            val balance = account.snapshot?.balance ?: account.bankCents?.let { BankBalance(it, null, it, BalanceConfidence.CONFIRMED) }
            val mine = listed.filter { it.accountId == account.id && (!it.missing || it.absent) }
            // A figure from an earlier listing is not today's: it is kept apart, and holds the total back.
            val (present, before) = mine.partition { !it.missing && (it.current(account) || it.history.isEmpty()) }
            account.id to NetWorth.of(balance, present.map {
                ReservedPot(it.key, it.name, it.balanceCents, amount = if (it.current(account)) it.amount else PotAmount.MISSING)
            }, if (account.id == holder) investments.filter { it.counts }.sumOf { it.balanceCents } else 0, input.reservedChoices[account.id],
                absentCents = before.sumOf { it.balanceCents }, unpricedInvestments = if (account.id == holder) investments.count { !it.counts } else 0,
                // Itaú includes the automatic investment in the account. /investments does not link
                // those funds to a position: neither equal amounts nor a product name prove overlap.
                investmentOverlapPossible = account.id == holder && itauAutoInvestment && investments.any { it.counts && it.balanceCents > 0 })
        }
        val loans = input.accounts.flatMap { it.snapshot?.loans.orEmpty() }.distinctBy { it.id }
        return BankPanel(
            institution = input.institution, accounts = input.accounts, main = main, rows = rows,
            month = MonthFlow(flow.filter { it.amountCents > 0 }.sumOf { it.amountCents }, -flow.filter { it.amountCents < 0 }.sumOf { it.amountCents }),
            pots = pots,
            unassigned = open,
            worth = main?.let { worths[it.id] } ?: NetWorth.of(null, emptyList(), 0, null),
            worths = worths,
            otherReserves = others,
            suggestions = input.accounts.flatMap { account ->
                PotSuggestions.of(open.filter { it.accountId == account.id }, listed.filter { it.accountId == account.id && !it.missing }.map {
                    PotSuggestions.Candidate(it.key, listOfNotNull(it.bankName, it.settings.name).distinct(), it.history)
                }).entries
            }.associate { it.key to it.value },
            loans = loans,
            loansState = input.accounts.mapNotNull { it.snapshot?.loansState }.let { states ->
                listOf(DataState.ERROR, DataState.AVAILABLE, DataState.EMPTY).firstOrNull { it in states } ?: DataState.NOT_REPORTED
            },
            loanPayments = LoanPayments.match(loans, rows.filter { !it.card }.map {
                LoanPayments.Row(it.id, it.date, it.amountCents, it.reading.kind == OperationKind.LOAN || it.reading.ecosystem == Ecosystem.MERCADO_CREDITO)
            }, input.loanAnswers.filterValues { id -> id.isEmpty() || rows.any { it.id == id } }),
            pix = PixContacts.of(rows),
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

    /**
     * The row as a cofrinho movement, or null. The user's answer wins, then the account's excluded words,
     * then the bank's own type, then the account's words.
     */
    private fun potMovement(row: PanelRow, input: PanelInput, accounts: Map<String, PanelAccount>): PotMovement? {
        val transaction = row.transaction
        if (row.card || transaction.isParent || transaction.startingBalance) return null
        // Already the other side of a listed cofrinho, which counts it: a local one would count it again.
        if (accounts[transaction.transferAccountId]?.kind == SnapshotKind.INVESTMENT) return null
        fun movement(byWords: Boolean) = PotMovement(row.id, transaction.accountId, row.date, row.amountCents, potText(row), byWords)
        input.potAnswers[row.id]?.let { return if (it != PotAssignments.NOT_A_POT) movement(true) else null }
        // A recognized yield is money earned, not money moved.
        if (row.reading.kind == OperationKind.YIELD) return null
        val texts = listOf(row.reading.original, transaction.payeeName, transaction.importedPayee, transaction.notes)
        val rules = input.potRules[transaction.accountId] ?: PotRules(input.defaultWords)
        if (rules.matches(texts)) return movement(true)
        val byType = row.reading.evidence in setOf(Evidence.STRUCTURED, Evidence.USER) && row.reading.kind in setOf(OperationKind.APPLICATION, OperationKind.REDEMPTION)
        return if (byType && !PotRules(rules.exclude).matches(texts)) movement(false) else null
    }

    /**
     * The bank's reserved balances: today's, and the ones known before that this listing left out. A
     * cofrinho that continues another takes its history, and the old one is no longer shown apart.
     */
    private fun reservedPots(input: PanelInput): List<PotView> = input.accounts.filter { it.kind == SnapshotKind.BANK }.flatMap { account ->
        val settings = input.potSettings.associateBy { it.key }
        val snapshot = account.snapshot
        val investments = input.accounts.filter { it.kind == SnapshotKind.INVESTMENT }
            .mapNotNull { it.snapshot?.pots?.firstOrNull() }.map { (it.name ?: "") to it.cents }
        val all = snapshot?.pots.orEmpty()
        val now = Pots.withoutListed(all, investments).associateBy { PotTracker.key(account.id, it) }
        val duplicates = all.map { PotTracker.key(account.id, it) } - now.keys
        val earlier = input.potRecords.keys.filter { it.startsWith("reserved:${account.id}:") && it !in now && it !in duplicates }
        val continued = now.keys.mapNotNull { settings[it]?.continues }.toSet()
        (now.keys + (earlier - continued)).map { key ->
            val pot = now[key]
            val own = settings[key] ?: PotSettings(key)
            val history = (own.continues?.let { input.potHistory[it] }.orEmpty() + input.potHistory[key].orEmpty()).sortedBy { it.observedAt }
            val record = input.potRecords[key]
            val last = history.lastOrNull()
            PotView(
                key = key, source = PotSource.RESERVED, name = own.name ?: pot?.name ?: record?.bankName.orEmpty(),
                balanceCents = pot?.cents ?: last?.cents ?: 0, settings = own, accountId = account.id, rate = pot?.rate,
                updatedAt = if (pot != null) snapshot?.bankUpdatedAt ?: snapshot?.fetchedAt else last?.let { it.bankAt ?: it.observedAt },
                bankName = pot?.name ?: record?.bankName, institutionName = input.institution.displayName, currency = pot?.currency ?: last?.currency,
                amount = pot?.amount ?: if (last == null) PotAmount.MISSING else PotAmount.KNOWN, provisional = pot?.provisional ?: false,
                record = record, history = history,
            )
        }
    }

    /** The figure is from the account's last download, not from an earlier one. */
    private fun PotView.current(account: PanelAccount?): Boolean = account?.snapshot?.pots.orEmpty().any { PotTracker.key(account!!.id, it) == key }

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
        reserved: List<PotView>,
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
                .copy(institutionName = input.institution.displayName, bankName = listed?.name, currency = listed?.currency,
                    amount = listed?.amount ?: if (account.bankCents != null) PotAmount.KNOWN else PotAmount.MISSING)
        }
        val local = input.potSettings.filter { it.isLocal && input.accounts.any { account -> account.id == it.accountId } }.map { pot ->
            val moves = movements.filter { assigned[it.transactionId] == pot.key }
            view(pot.key, PotSource.LOCAL, pot.name.orEmpty(), Pots.localBalance(pot.openingCents, moves), pot, pot.accountId, null, moves,
                emptyList(), moves.maxOfOrNull { it.date }?.atStartOfDay(java.time.ZoneOffset.UTC)?.toInstant()?.toEpochMilli())
                .copy(institutionName = input.institution.displayName)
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

    private fun card(account: PanelAccount, rows: List<PanelRow>, pendingBillEstimate: Boolean): CardPanel {
        val pending = rows.filter { it.reading.pending && it.reading.kind != OperationKind.CARD_PAYMENT }
        return CardPanel(
            account = account, figures = account.snapshot?.card, bills = account.snapshot?.billViews().orEmpty(),
            billsState = account.snapshot?.billsState ?: DataState.NOT_REPORTED,
            openBillCents = pending.takeIf { pendingBillEstimate && it.isNotEmpty() }?.let { list -> -list.sumOf { it.amountCents } },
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
