package com.azimulkabir.actua.data.schedules

import com.azimulkabir.actua.data.home.NonWorkingDays
import com.azimulkabir.actua.model.CreditCardStatus
import kotlin.math.abs

enum class BillFilter { ALL, UPCOMING, OVERDUE, PAID, TO_CHECK }
enum class BillsTabMode { RECURRING, CARD_BILLS }

data class BillCalendarItem(
    val id: String,
    val date: DayDate,
    val title: String,
    /** Null means no amount is available, never a zero-value obligation. */
    val amountCents: Long?,
    val categoryName: String?,
    val accountName: String?,
    /** Null for a card with no statement for the date or with nothing billed. */
    val status: ScheduleStatus?,
    val scheduleId: String? = null,
    val isCurrentOccurrence: Boolean = false,
    val isRecurring: Boolean = false,
    val isCreditCard: Boolean = false,
)

data class BillsMonthSummary(
    val upcomingCents: Long,
    val overdueCents: Long,
    val paidCents: Long,
    val clearedCount: Int,
    val totalCount: Int,
)

object BillsCalendarEngine {
    fun leadingEmptyDays(year: Int, month: Int) = (DayDate(year, month, 1).weekday + 5) % 7

    fun daysInMonth(year: Int, month: Int) =
        (1..DayDate.lastDay(year, month)).map { DayDate(year, month, it) }

    /** The month's occurrences on Actual's own dates, before the user's weekend moves where they are drawn. */
    internal fun occurrenceDates(schedule: ActualScheduleSummary, year: Int, month: Int): List<DayDate> {
        val start = DayDate(year, month, 1)
        val end = DayDate(year, month, DayDate.lastDay(year, month))
        return when (val condition = schedule.dateCondition) {
            is ScheduleDateCondition.Recurring -> buildSet {
                schedule.nextDate?.takeIf { it.year == year && it.month == month }?.let(::add)
                addAll(ScheduleRecurrence.upcomingDates(condition.config, 40, start)
                    .filter { it in start..end })
            }.sorted()
            is ScheduleDateCondition.Fixed -> listOf(condition.day).filter { it.year == year && it.month == month }
            else -> listOfNotNull(schedule.nextDate).filter { it.year == year && it.month == month }
        }
    }

    fun itemsForSchedules(
        schedules: List<ScheduleListItem>,
        paymentDates: Map<String, Set<DayDate>>,
        categoryNames: Map<String, String>,
        year: Int,
        month: Int,
        today: DayDate = DayDate.today(),
        nonWorkingDays: NonWorkingDays = NonWorkingDays(),
    ): List<BillCalendarItem> {
        return buildList {
            schedules.forEach { listItem ->
                val schedule = listItem.schedule
                val payments = paymentDates[schedule.id].orEmpty()
                if (schedule.completed) {
                    schedule.nextDate?.takeIf { it.year == year && it.month == month }?.let { date ->
                        val linked = occurrencePaid(schedule, date, null, payments)
                        // Finishing or archiving a schedule does not by itself record a payment.
                        add(item(listItem, date, if (linked) ScheduleStatus.PAID else ScheduleStatus.COMPLETED,
                            categoryNames, false))
                    }
                    return@forEach
                }
                val dates = occurrenceDates(schedule, year, month)
                dates.forEachIndexed { index, date ->
                    val status = when {
                        occurrencePaid(schedule, date, dates.getOrNull(index + 1), payments) -> ScheduleStatus.PAID
                        // List status uses an open-ended latest-payment check; do not count a
                        // later occurrence's transaction as proof of this occurrence too.
                        date == schedule.nextDate && listItem.status != ScheduleStatus.PAID -> listItem.status
                        date < today -> ScheduleStatus.MISSED
                        date == today -> ScheduleStatus.DUE
                        else -> ScheduleStatus.UPCOMING
                    }
                    // Status and payment matching above use Actual's own date; only where the bill is
                    // drawn follows the user's weekend, and never into another month's grid.
                    val recurrence = (schedule.dateCondition as? ScheduleDateCondition.Recurring)?.config
                    val shown = recurrence?.let { ScheduleRecurrence.displayDate(it, date, nonWorkingDays) }
                        ?.takeIf { it.year == year && it.month == month } ?: date
                    add(item(listItem, shown, status, categoryNames, date == schedule.nextDate))
                }
            }
        }.sortedWith(compareBy(BillCalendarItem::date, BillCalendarItem::title))
    }

    fun itemsForCreditCards(
        cards: List<CreditCardStatus>,
        year: Int,
        month: Int,
        today: DayDate = DayDate.today(),
    ) = cards.filterNot(CreditCardStatus::closed).flatMap { card ->
        val monthStart = DayDate(year, month, 1)
        // Some long offsets produce two actual due dates in one month (and none in another).
        val dueDates = buildSet {
            for (offset in -3..0) {
                val m = monthStart.addingMonths(offset)
                val close = DayDate(m.year, m.month, minOf(card.cycle.statementDay, DayDate.lastDay(m.year, m.month)))
                add(card.cycle.dueDate(close))
            }
            card.statementDues?.forEach { add(it.dueDate) }
        }.filter { it.year == year && it.month == month }
        dueDates.map { due ->
            // The cycle gives us a calendar date, not a payable amount or proof of payment.
            // This month's statement must not borrow the card's live balance or another month's bill.
            val statementDue = card.statementDues?.firstOrNull { it.dueDate == due }
            val owed = when {
                statementDue == null -> null
                statementDue.isPaid -> statementDue.statementBalance
                else -> statementDue.remainingDue
            }
            BillCalendarItem(
                id = "cc_${card.accountId}_${due.yyyymmdd}",
                date = due,
                title = card.accountName,
                amountCents = owed?.let { -it },
                categoryName = null,
                accountName = card.accountName,
                status = when {
                    statementDue == null -> null
                    statementDue.isPaid -> ScheduleStatus.PAID
                    owed == 0L -> null
                    due < today -> ScheduleStatus.MISSED
                    due == today -> ScheduleStatus.DUE
                    else -> ScheduleStatus.UPCOMING
                },
                isCreditCard = true,
            )
        }
    }.sortedBy(BillCalendarItem::date)

    fun summarize(items: List<BillCalendarItem>): BillsMonthSummary {
        var upcoming = 0L
        var overdue = 0L
        var paid = 0L
        var cleared = 0
        items.forEach { item ->
            when (item.status) {
                ScheduleStatus.PAID -> { paid += item.amountCents?.let(::abs) ?: 0L; cleared++ }
                ScheduleStatus.COMPLETED, null -> Unit
                ScheduleStatus.MISSED -> overdue += item.amountCents?.let(::abs) ?: 0L
                else -> upcoming += item.amountCents?.let(::abs) ?: 0L
            }
        }
        return BillsMonthSummary(upcoming, overdue, paid, cleared, items.size)
    }

    fun filter(items: List<BillCalendarItem>, filter: BillFilter, selectedDate: DayDate?) =
        items.filter { item ->
            (selectedDate == null || item.date == selectedDate) && when (filter) {
                BillFilter.ALL -> true
                BillFilter.UPCOMING -> item.status in setOf(ScheduleStatus.SCHEDULED, ScheduleStatus.UPCOMING, ScheduleStatus.DUE)
                BillFilter.OVERDUE -> item.status == ScheduleStatus.MISSED
                BillFilter.PAID -> item.status == ScheduleStatus.PAID
                BillFilter.TO_CHECK -> item.amountCents == null
            }
        }

    private fun item(
        listItem: ScheduleListItem,
        date: DayDate,
        status: ScheduleStatus,
        categoryNames: Map<String, String>,
        current: Boolean,
    ) = BillCalendarItem(
        id = "${listItem.schedule.id}_${date.yyyymmdd}",
        date = date,
        title = listItem.title,
        // A range can straddle zero or round to zero at the cent boundary. Only 0..0
        // is genuinely known to have no cash effect; the others belong under "To check".
        amountCents = listItem.schedule.amount?.let { amount ->
            amount.postAmount.takeUnless { it == 0L && amount is ScheduledAmount.Range && (amount.first != 0L || amount.second != 0L) }
        },
        categoryName = listItem.schedule.categoryId?.let(categoryNames::get),
        accountName = listItem.accountName,
        status = status,
        scheduleId = listItem.schedule.id,
        isCurrentOccurrence = current,
        isRecurring = listItem.schedule.isRecurring,
    )

    internal fun occurrencePaid(
        schedule: ActualScheduleSummary,
        date: DayDate,
        nextDate: DayDate?,
        payments: Set<DayDate>,
    ): Boolean {
        val start = ScheduleStatusCalculator.occurrenceMatchStartDate(
            date, schedule.dateOp, schedule.postsTransaction,
        )
        if (payments.isEmpty()) return false
        // The last visible row can still have a successor in another month. Without an upper
        // bound, a later month's payment would silently settle this month's occurrence too.
        val recurring = schedule.dateCondition as? ScheduleDateCondition.Recurring
        val following = nextDate ?: recurring?.let { ScheduleRecurrence.nextOccurrenceAfter(it.config, date) }
        val nextStart = following?.let {
            ScheduleStatusCalculator.occurrenceMatchStartDate(it, schedule.dateOp, schedule.postsTransaction)
        }
        // Early "post today" is identifiable only for the occurrence immediately preceding
        // persisted next_date. Give it at most one date, independently of which calendar month
        // is open. It may not borrow an on-time payment from its predecessor, and a nearer
        // previous due date wins over an ambiguous early match.
        fun earlyFor(target: DayDate, successor: DayDate?, previous: () -> DayDate?): DayDate? {
            if (recurring == null || successor == null || successor != schedule.nextDate) return null
            val targetStart = ScheduleStatusCalculator.occurrenceMatchStartDate(target, schedule.dateOp, schedule.postsTransaction)
            val successorStart = ScheduleStatusCalculator.occurrenceMatchStartDate(successor, schedule.dateOp, schedule.postsTransaction)
            if (payments.any { it >= targetStart && it < successorStart }) return null
            val candidate = payments.filter { it < targetStart }.maxOrNull() ?: return null
            val prior = previous() ?: return candidate
            return candidate.takeIf { it > prior && it.daysUntil(target) < prior.daysUntil(it) }
        }
        if (recurring != null && earlyFor(date, following) { ScheduleRecurrence.previousOccurrence(recurring.config, date) } != null) return true
        val claimedByNext = if (recurring != null && following != null && schedule.nextDate?.let { following < it } == true) {
            earlyFor(following, ScheduleRecurrence.nextOccurrenceAfter(recurring.config, following)) { date }
        } else null
        return payments.any { it != claimedByNext && it >= start && (nextStart == null || it < nextStart) }
    }
}
