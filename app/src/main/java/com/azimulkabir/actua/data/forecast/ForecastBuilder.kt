package com.azimulkabir.actua.data.forecast

import com.azimulkabir.actua.data.bank.institution.BankPanel
import com.azimulkabir.actua.data.bank.institution.BankPanels
import com.azimulkabir.actua.data.bank.institution.BillStatus
import com.azimulkabir.actua.data.bank.institution.CardPanel
import com.azimulkabir.actua.data.bank.institution.DataState
import com.azimulkabir.actua.data.bank.institution.Institutions
import com.azimulkabir.actua.data.bank.institution.LoanContract
import com.azimulkabir.actua.data.bank.institution.LoanStatus as ContractStatus
import com.azimulkabir.actua.data.bank.institution.ReservedRelation
import com.azimulkabir.actua.data.bank.institution.SnapshotKind
import com.azimulkabir.actua.data.bank.institution.WorthDoubt
import com.azimulkabir.actua.data.bank.institution.day
import com.azimulkabir.actua.data.budget.model.ActualAccount
import com.azimulkabir.actua.data.budget.model.ActualAccountType
import com.azimulkabir.actua.data.home.NonWorkingDays
import com.azimulkabir.actua.data.schedules.BillsCalendarEngine
import com.azimulkabir.actua.data.schedules.DayDate
import com.azimulkabir.actua.data.schedules.ScheduleAmountOp
import com.azimulkabir.actua.data.schedules.ScheduleDateCondition
import com.azimulkabir.actua.data.schedules.ScheduleDiscovery
import com.azimulkabir.actua.data.schedules.ScheduleListItem
import com.azimulkabir.actua.data.schedules.ScheduleRecurrence
import com.azimulkabir.actua.data.schedules.ScheduledAmount
import com.azimulkabir.actua.model.CreditCardCycle
import com.azimulkabir.actua.model.LoanPaymentFrequency
import com.azimulkabir.actua.model.LoanStatus
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/** A schedule and, when its payee is another account of the budget, that account. */
data class ForecastSchedule(val item: ScheduleListItem, val transferAccountId: String? = null)

/** An open card. [dues] are its statements, oldest first and the open one last; null when the user set no cycle for it. */
data class ForecastCard(val accountId: String, val name: String, val balanceCents: Long, val dues: List<CreditCardCycle.StatementDue>?)

/** What [ForecastBuilder.build] reads, as plain data so it runs without a database. */
data class ForecastSource(
    val today: LocalDate,
    val now: Instant,
    val accounts: List<ActualAccount>,
    val panels: List<BankPanel>,
    val schedules: List<ForecastSchedule>,
    val cards: List<ForecastCard>,
    /** Debts the user keeps as accounts with their own terms. */
    val loans: List<LoanStatus>,
    /** Live top-level rows since the start of the previous month, those with a date to come included. */
    val rows: List<StatementRow>,
    val marginCents: Long = 0,
    val links: Map<String, String> = emptyMap(),
    val overrides: Map<String, ForecastOverride> = emptyMap(),
    val nonWorkingDays: NonWorkingDays = NonWorkingDays(),
)

/** Turns the budget and the banks' last answers into a [DailyForecast]. Reads only. */
object ForecastBuilder {
    /** Money that can be spent today. Savings, investments and debts are left out. */
    private val SPENDABLE = setOf(ActualAccountType.CHECKING, ActualAccountType.OTHER)

    /** Null without an open account to spend from. */
    fun build(source: ForecastSource): DailyForecast? = Build(source).forecast()

    private class Build(private val source: ForecastSource) {
        private val today = source.today
        private val month = YearMonth.from(today)
        private val start = month.atDay(1)
        private val end = month.atEndOfMonth()
        private val panelAccounts = source.panels.flatMap { it.accounts }.associateBy { it.id }
        private val cardIds = source.cards.mapTo(HashSet()) { it.accountId }
        private val loanIds = source.loans.mapTo(HashSet()) { it.accountId }
        private val spendable = source.accounts.filter {
            !it.closed && !it.offBudget && it.type in SPENDABLE && it.id !in cardIds && it.id !in loanIds && (panelAccounts[it.id]?.kind ?: SnapshotKind.BANK) == SnapshotKind.BANK
        }
        private val spendableIds = spendable.mapTo(HashSet()) { it.id }

        /** What entered or left the spendable accounts; moving money between two of them changes nothing. */
        private val rows = source.rows.filter { it.accountId in spendableIds && it.transferAccountId !in spendableIds &&
            !(it.pending && it.cents > 0) }
        private val past = rows.filter { it.date <= today }
        private val future = rows.filter { it.date > today }

        fun forecast(): DailyForecast? {
            if (spendable.isEmpty()) return null
            val scheduled = schedules()
            val occurrences = (scheduled + cards(scheduled) + contracts() + trackedLoans(scheduled) + upcomingRows()).distinctBy { it.key }
            val (dismissed, live) = occurrences.partition { source.overrides[it.key]?.dismissed == true }
            val resolved = ForecastReconciler.resolve(live, past, source.links)
            val order = compareBy<ForecastCommitment>({ it.dueDate }, { it.cents }, { it.key })
            // What is still open from before this month is owed now; what was paid then is history.
            val commitments = resolved.filter { it.dueDate <= end && (it.dueDate >= start || it.isOpen) }.sortedWith(order)

            // Pending debits still reduce the ledger's cash; an unposted credit cannot increase it.
            // Future pending credits are removed once, not once for each of the two reasons.
            val accountsCents = spendable.sumOf { it.balanceCents } - source.rows.filter {
                it.accountId in spendableIds && (it.date > today || (it.pending && it.cents > 0))
            }.sumOf { it.cents }
            val worths = source.panels.flatMap { it.worths.entries }.filter { it.key in spendableIds }.associate { it.key to it.value }
            val reserved = worths.values.filter { it.relation == ReservedRelation.INCLUDED }.sumOf { it.reservedCents }
            val doubts = bankDoubts() + commitments.filter { it.isOpen }.mapNotNull(::doubt)
            val calculation = ForecastCalculator.calculate(today, accountsCents - reserved, source.marginCents,
                commitments.filter { it.isOpen && (it.isOutflow || it.status == CommitmentStatus.PLANNED) }.map { ForecastMovement(it.dueDate, it.cents) }, suggest = doubts.isEmpty())
            val used = resolved.mapNotNullTo(HashSet()) { it.matched?.id }
            return DailyForecast(
                today = today, accountsCents = accountsCents, reservedCents = reserved, commitments = commitments,
                dismissed = ForecastReconciler.resolve(dismissed.filter { it.dueDate <= end || it.moved }, emptyList(), emptyMap()).map { it.copy(dismissed = true) }.sortedWith(order),
                postponed = resolved.filter { it.moved && it.dueDate > end && it.originalDate <= end }.sortedWith(order),
                doubts = doubts, calculation = calculation,
                updatedAt = snapshots().mapNotNull { (_, snapshot) ->
                    listOfNotNull(snapshot.balanceReadAt, snapshot.bankUpdatedAt).maxOrNull()
                }.minOrNull(),
                statement = past.filter { it.id !in used && !it.startingBalance && ForecastPreferences.transaction(it.id) !in source.links.values },
            )
        }

        private fun snapshots() = panelAccounts.values.filter { it.id in spendableIds || it.id in cardIds }.mapNotNull { account -> account.snapshot?.let { account to it } }

        private fun bankDoubts(): List<ForecastDoubt> {
            val names = source.accounts.associate { it.id to it.name }
            val worth = source.panels.flatMap { it.worths.entries }.filter { it.key in spendableIds }.flatMap { (id, worth) ->
                worth.doubts.map { ForecastDoubt(when (it) {
                    WorthDoubt.NO_BALANCE -> ForecastDoubtKind.BALANCE
                    WorthDoubt.INVESTED_RELATION -> ForecastDoubtKind.INVESTED_RELATION
                    WorthDoubt.RESERVED_RELATION -> ForecastDoubtKind.RESERVED_RELATION
                    WorthDoubt.ABSENT_POT -> ForecastDoubtKind.ABSENT_POT
                    WorthDoubt.UNKNOWN_AMOUNT -> ForecastDoubtKind.UNKNOWN_POT
                    WorthDoubt.CONTRADICTION -> ForecastDoubtKind.CONTRADICTION
                }, names[id].orEmpty(), id) }
            }
            val stale = snapshots().filter { (_, snapshot) -> BankPanels.isBalanceStale(snapshot, source.now) }.map { (account, _) -> ForecastDoubt(ForecastDoubtKind.STALE, account.name, account.id) }
            val loans = source.panels.filter { panel ->
                panel.loansState == DataState.ERROR || panel.accounts.any { account ->
                    account.snapshot?.let { it.loansState == DataState.ERROR || "loans" in it.staleProducts } == true
                }
            }.map { ForecastDoubt(ForecastDoubtKind.LOANS_ERROR, it.institution.displayName, it.main?.id) }
            return worth + stale + loans
        }

        private fun doubt(one: ForecastCommitment): ForecastDoubt? = when {
            one.source == CommitmentSource.SCHEDULE && !one.amountKnown -> ForecastDoubt(ForecastDoubtKind.SCHEDULE_AMOUNT_UNKNOWN, one.name, one.accountId, one.key)
            !one.reliable -> ForecastDoubt(if (one.source == CommitmentSource.CARD_BILL) ForecastDoubtKind.CARD_UNRELIABLE else ForecastDoubtKind.LOAN_UNRELIABLE, one.name, one.accountId, one.key)
            // An income in doubt is never counted, so it cannot raise the suggestion.
            one.status == CommitmentStatus.NEEDS_REVIEW && one.isOutflow && !one.singleExactSuggestion -> ForecastDoubt(ForecastDoubtKind.AMBIGUOUS_MATCH, one.name, one.accountId, one.key)
            else -> null
        }

        private fun occurrence(
            key: String, kind: CommitmentSource, name: String, accountId: String?, cents: Long?, date: LocalDate?, shown: LocalDate? = date,
        ): Occurrence {
            val moved = source.overrides[key]?.dueDate
            return Occurrence(key, kind, name, accountId, cents ?: 0, date ?: end, moved ?: shown ?: end,
                amountKnown = cents != null, dateKnown = date != null || moved != null, moved = moved != null, originalDateKnown = date != null)
        }

        private fun schedules(): List<Occurrence> {
            val linked = rows.filter { it.scheduleId != null }.groupBy { it.scheduleId }
            return source.schedules.flatMap { (item, transfer) ->
                val schedule = item.schedule
                if ((schedule.accountId != null && schedule.accountId !in spendableIds) || transfer in spendableIds) return@flatMap emptyList()
                val amount = schedule.amount
                // Actual's posting default is zero for an undefined amount. A signed range can
                // also round to zero without being free. Only a genuine zero has no cash effect.
                val onlyZero = when (amount) {
                    is ScheduledAmount.Fixed -> amount.cents == 0L
                    is ScheduledAmount.Range -> amount.first == 0L && amount.second == 0L
                    null -> false
                }
                if (onlyZero) return@flatMap emptyList()
                val expectedCents = amount?.postAmount?.takeUnless { it == 0L }
                // A corrected date can bring a neighbouring month's occurrence into this one.
                val months = listOf(month.minusMonths(1), month, month.plusMonths(1))
                val prefix = "sched:${schedule.accountId ?: "any"}:${schedule.id}:"
                val corrected = source.overrides.mapNotNull { (key, change) ->
                    if (!key.startsWith(prefix) || change.dueDate == null) return@mapNotNull null
                    val original = key.removePrefix(prefix).toIntOrNull()?.let(DayDate::fromYyyymmdd) ?: return@mapNotNull null
                    original.takeIf { it in BillsCalendarEngine.occurrenceDates(schedule, it.year, it.month) }
                }
                val dates = (months.flatMap { BillsCalendarEngine.occurrenceDates(schedule, it.year, it.monthValue) } +
                    listOfNotNull(schedule.nextDate?.takeIf { it.localDate < start }) + corrected).distinct().sorted()
                // A daily recurrence can have several dates within three days of a posting. Assign it
                // once, preferring the exact date and then Actual's own occurrence window.
                val assigned = linked[schedule.id].orEmpty().filter { row ->
                    !row.startingBalance && row.cents != 0L && (schedule.accountId == null || row.accountId == schedule.accountId) &&
                        when {
                            expectedCents != null -> (row.cents < 0) == (expectedCents < 0)
                            row.pending -> false
                            amount is ScheduledAmount.Range -> if (row.cents < 0) minOf(amount.first, amount.second) < 0 else maxOf(amount.first, amount.second) > 0
                            else -> true // Actual itself assigned this nonzero row to the schedule.
                        }
                }.groupBy { row ->
                    val paidOn = DayDate.from(row.date)
                    if (schedule.dateCondition is ScheduleDateCondition.Fixed) return@groupBy dates.singleOrNull()
                    dates.minByOrNull { abs(it.daysUntil(paidOn)) }?.takeIf { near(row.date, it.localDate) }
                        ?: dates.indices.firstOrNull { i ->
                            BillsCalendarEngine.occurrencePaid(schedule, dates[i], dates.getOrNull(i + 1), setOf(paidOn))
                        }?.let(dates::get)
                }
                dates.mapNotNull { stored ->
                    val date = stored.localDate
                    if (transfer != null && expectedCents != null && expectedCents < 0 && cardBills[transfer].orEmpty().any {
                            it.amountKnown && it.dateKnown && sameCardCycle(it.originalDate, date)
                        }) return@mapNotNull null
                    val key = prefix + stored.yyyymmdd
                    val mine = assigned[stored].orEmpty()
                    // Already in the ledger with a date to come: that row is the commitment.
                    if (mine.isNotEmpty() && mine.all { it.date > today } &&
                        (expectedCents != null || mine.all { it.date <= end })) return@mapNotNull null
                    val link = source.links[key]
                    val known = mine.isNotEmpty() || link == ForecastPreferences.NONE || ForecastPreferences.transactionId(link)?.let { id -> past.any { it.id == id } } == true
                    // Actual moves on only from an occurrence that was paid or skipped.
                    val settled = schedule.completed || schedule.nextDate?.let { stored < it } == true
                    if (settled && !known) return@mapNotNull null
                    if (date < start && stored != schedule.nextDate && link != ForecastPreferences.NONE && source.overrides[key]?.dueDate == null) return@mapNotNull null
                    val shown = (schedule.dateCondition as? ScheduleDateCondition.Recurring)
                        ?.let { ScheduleRecurrence.displayDate(it.config, stored, source.nonWorkingDays).localDate } ?: date
                    occurrence(key, CommitmentSource.SCHEDULE, item.title, schedule.accountId, expectedCents, date, shown).copy(
                        amounts = expectedCents?.let { amounts(amount, schedule.amountOp, it) } ?: LongRange.EMPTY,
                        scheduleId = schedule.id, transferAccountId = transfer,
                        linkedRows = mine.filter { it.date <= today }.mapTo(LinkedHashSet()) { it.id },
                    )
                }
            }
        }

        private fun near(one: LocalDate, other: LocalDate, days: Long = 3) = abs(ChronoUnit.DAYS.between(one, other)) <= days

        private fun amounts(amount: ScheduledAmount?, op: ScheduleAmountOp, cents: Long): LongRange = when {
            amount is ScheduledAmount.Range -> minOf(amount.first, amount.second)..maxOf(amount.first, amount.second)
            op == ScheduleAmountOp.APPROXIMATE -> {
                val tolerance = ScheduleDiscovery.approxThreshold(cents)
                maxOf(cents, Long.MIN_VALUE + tolerance) - tolerance..minOf(cents, Long.MAX_VALUE - tolerance) + tolerance
            }
            else -> cents..cents
        }

        /** Cards whose own bill is known, so a schedule that pays them would count the same money again. */
        private val cardBills = source.cards.associate { it.accountId to bills(it) }
        private fun sameCardCycle(a: LocalDate, b: LocalDate) = YearMonth.from(a) == YearMonth.from(b) || near(a, b)

        private fun cards(scheduled: List<Occurrence>) = cardBills.flatMap { (id, bills) ->
            // A dated schedule may stand in for an undated local estimate. It is not evidence
            // of the total of an unreported issuer bill: keep that uncertainty visible.
            val hasPayment = scheduled.any { it.transferAccountId == id && it.dueDate <= end && it.cents < 0 }
            afterTransfers(id, bills.filterNot { hasPayment && it.amountKnown && !it.dateKnown })
        }

        // Future transfers already appear as dated outflows. Allocate them once, oldest debt first,
        // without treating a transfer after month end as money paid today.
        private fun afterTransfers(id: String, payments: List<Occurrence>): List<Occurrence> {
            var covered = future.filter { it.transferAccountId == id && it.date <= end && it.cents < 0 }.sumOf { -it.cents }
            return payments.sortedBy { it.dueDate }.mapNotNull { payment ->
                if (covered == 0L || !payment.amountKnown || payment.paid || payment.dueDate > end) return@mapNotNull payment
                val applied = minOf(covered, -payment.cents)
                covered -= applied
                val remaining = payment.cents + applied
                if (remaining == 0L) null else payment.copy(cents = remaining, amounts = remaining..remaining)
            }
        }

        /** Calculated local cycles may include prior balances; imported bills use their own settlement evidence. */
        private fun bills(card: ForecastCard): List<Occurrence> {
            val credits = source.rows.filter { it.accountId == card.accountId && it.cents > 0 && it.date <= today && !it.startingBalance && !it.pending }
            // Local cycles already include card credits. Do not suggest their apparent debit legs again.
            val excluded = past.filter { row -> credits.any { it.cents == -row.cents && near(it.date, row.date) } }.mapTo(HashSet()) { it.id }
            fun bill(date: LocalDate?, cents: Long?, paid: Boolean = false, accountedRows: Set<String> = excluded) = occurrence(
                "card:${card.accountId}:" + (date?.format(DateTimeFormatter.BASIC_ISO_DATE) ?: monthKey()), CommitmentSource.CARD_BILL, card.name, card.accountId, cents?.let { -it }, date,
            ).copy(paid = paid, excludedRows = accountedRows)

            val bank = source.panels.firstOrNull { panel -> panel.cards.any { it.account.id == card.accountId } }
            val panel = bank?.cards?.firstOrNull { it.account.id == card.accountId }
            val usedLimitNotInvoice = bank?.institution?.id in setOf(Institutions.NUBANK.id, Institutions.ITAU.id)
            val reportedDates = panel?.bills.orEmpty().map { day(it.bill.dueDay) }
            // The issuer's invoice belongs to this exact local card account. A posted transfer to it
            // can be reviewed, not automatically treated as settlement. Pure movements must not
            // become evidence just because a transfer destination is allowed.
            val notEvidence = past.filter { it.onlyMoved }.mapTo(HashSet()) { it.id }
            val reported = bankBills(panel).map { (date, cents, paid) ->
                bill(date, cents, paid, accountedRows = notEvidence).copy(transferAccountId = card.accountId)
            }
            val dues = card.dues
            if (!dues.isNullOrEmpty() && dues.any { it.statementBalance > 0 }) {
                val left = dues.map { it.remainingDue }.toMutableList()
                for (index in left.size - 2 downTo 0) left[index] = minOf(left[index], left[index + 1])
                return reported + dues.mapIndexedNotNull { index, due ->
                    val date = due.dueDate.localDate
                    // A local cycle sums all later credits (including refunds). It cannot settle or
                    // replace the issuer's invoice. Tolerate due dates moved across a month boundary.
                    if (reportedDates.any { sameCardCycle(it, date) }) return@mapIndexedNotNull null
                    // Compute the increment against the previous local cycle even when that cycle
                    // was replaced. Its carried balance must not be added to the next invoice twice.
                    val added = left[index] - (if (index == 0) 0 else left[index - 1])
                    when {
                        // A configured cycle on these imported accounts can be seeded by total credit
                        // used (including future instalments), or credited by a refund. Without an issuer
                        // bill neither that balance nor the apparent local settlement proves the amount.
                        usedLimitNotInvoice && (added > 0 || (due.isPaid && date >= start)) -> bill(date, null)
                        added > 0 -> bill(date, added)
                        due.isPaid -> bill(date, due.statementBalance, paid = true)
                        else -> null
                    }
                }
            }
            val owed = maxOf(0, -card.balanceCents)
            val next = panel?.figures?.dueDay?.let(::day)
            return when {
                reported.isNotEmpty() || reportedDates.any { it in start..end } -> reported
                usedLimitNotInvoice && (owed > 0L || panel?.figures?.usedCents != 0L) -> listOf(bill(next?.takeIf { it >= start }, null))
                owed == 0L -> emptyList()
                else -> listOf(bill(next?.takeIf { it >= start }, owed))
            }
        }

        /**
         * Only the bank's bill-specific payment evidence settles an imported bill. A credit posted to the
         * card (including a refund) or its aggregate ledger balance cannot identify which invoice was paid.
         * An explicit user allocation is handled by ForecastReconciler and can be used only once.
         */
        private fun bankBills(panel: CardPanel?): List<Triple<LocalDate, Long, Boolean>> {
            val bills = panel?.bills.orEmpty().distinctBy { it.bill.id }.sortedBy { it.bill.dueDay }
            return bills.mapIndexedNotNull { index, view ->
                val total = view.bill.totalCents
                val date = day(view.bill.dueDay)
                if (total <= 0 || (date < start && view.status == BillStatus.PAID)) return@mapIndexedNotNull null
                if (view.status == BillStatus.PAID) return@mapIndexedNotNull Triple(date, total, true)
                // CardBills views attribute the next statement's payments to this one, after its charges.
                val charges = bills.getOrNull(index + 1)?.bill?.chargesCents?.coerceAtLeast(0) ?: 0
                val principalPaid = if (view.status == BillStatus.PARTIAL) {
                    ((view.paidCents ?: 0).coerceAtLeast(0) - charges).coerceIn(0, total)
                } else 0
                Triple(date, total - principalPaid, false)
            }
        }

        private fun monthKey() = month.format(DateTimeFormatter.ofPattern("yyyyMM", java.util.Locale.ROOT))

        private fun contracts(): List<Occurrence> {
            // Rows already known to be the payment of an earlier installment.
            val paid = source.panels.flatMap { it.loanPayments }.mapNotNullTo(HashSet()) { it.rowId }
            return source.panels.flatMap { it.loans }.distinctBy { it.id }.flatMap { contract(it) }.map { it.copy(excludedRows = paid) }
        }

        private fun contract(loan: LoanContract): List<Occurrence> {
            fun installment(date: LocalDate?, cents: Long?) = occurrence(
                "loan:${loan.id}:" + (date?.format(DateTimeFormatter.BASIC_ISO_DATE) ?: monthKey()), CommitmentSource.LOAN, loan.product.orEmpty(), null,
                cents?.takeIf { loan.currency == null || loan.currency == "BRL" }?.let { -it }, date,
            )
            val status = loan.status(today)
            if (status == ContractStatus.SETTLED) return emptyList()
            val overdue = loan.overdue(today)
            val upcoming = loan.upcoming(today)
            if (status == ContractStatus.UNKNOWN || overdue == null || (upcoming.isEmpty() && overdue.isEmpty()) ||
                upcoming.size < minOf(loan.due ?: 0, 12)) return listOf(installment(null, null))
            // A balloon and a regular installment may share a due date and therefore a calendar key.
            return (overdue + upcoming).groupBy { it.date }.map { (date, parts) ->
                val cents = if (parts.all { (it.cents ?: 0) > 0 }) parts.sumOf { requireNotNull(it.cents) } else null
                installment(date, cents)
            }
        }

        private fun trackedLoans(scheduled: List<Occurrence>): List<Occurrence> = source.loans.filter { !it.closed && !it.isPaidOff }.flatMap { loan ->
            val transfers = scheduled.filter { it.transferAccountId == loan.accountId && it.dueDate <= end && it.cents < 0 }.toMutableList()
            val credits = source.rows.filter { it.accountId == loan.accountId && it.cents > 0 && it.date <= today && !it.startingBalance && !it.pending }
            val cents = -loan.config.minimumPaymentCents
            fun payment(date: LocalDate?) = occurrence("tracked-loan:${loan.accountId}:" + (date?.format(DateTimeFormatter.BASIC_ISO_DATE) ?: monthKey()),
                CommitmentSource.LOAN, loan.accountName, loan.accountId, cents, date).copy(transferAccountId = loan.accountId)
            val dates = generateSequence(loan.config.nextPaymentDate(DayDate.from(start))) { loan.config.nextPaymentDate(it.addingDays(1)) }
                .takeWhile { it.localDate <= end }.map { it.localDate }.toList()
            if (dates.isEmpty()) return@flatMap if (transfers.isEmpty() && loan.config.nextPaymentDate(DayDate.from(start)) == null) listOf(payment(null)) else emptyList()
            val window = when (loan.config.paymentFrequency) {
                LoanPaymentFrequency.MONTHLY -> 10L
                LoanPaymentFrequency.SEMI_MONTHLY, LoanPaymentFrequency.BIWEEKLY -> 6L
                LoanPaymentFrequency.WEEKLY -> 3L
            }
            val used = HashSet<String>()
            val installments = dates.mapNotNull { date ->
                val transfer = transfers.firstOrNull { near(it.dueDate, date, window) }
                if (transfer != null) {
                    transfers.remove(transfer)
                    return@mapNotNull null
                }
                val paid = credits.filter { it.id !in used && near(it.date, date, window) }
                used.addAll(paid.map { it.id })
                val left = minOf(0L, cents + paid.sumOf { it.cents })
                if (left == 0L) payment(date).copy(paid = true) else payment(date).copy(cents = left, amounts = left..left,
                    excludedRows = past.filter { it.transferAccountId == loan.accountId }.mapTo(HashSet()) { it.id })
            }
            afterTransfers(loan.accountId, installments)
        }

        private fun upcomingRows(): List<Occurrence> = future.filter { it.date <= end && it.cents != 0L }.map {
            occurrence("tx:${it.accountId}:${it.id}:" + it.date.format(DateTimeFormatter.BASIC_ISO_DATE), CommitmentSource.TRANSACTION, it.title, it.accountId, it.cents, it.date)
        }
    }
}
