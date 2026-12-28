package com.azimulkabir.actua.data.schedules

import com.azimulkabir.actua.model.CreditCardConfig
import com.azimulkabir.actua.model.CreditCardCycle
import com.azimulkabir.actua.model.CreditCardStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BillsCalendarEngineTest {
    private val today = DayDate(2026, 9, 10)

    @Test fun zeroMidpointIsAnUnknownBillUnlessBothEndsAreActuallyZero() {
        val original = schedule(today, ScheduleDateCondition.Fixed(today), ScheduleStatus.DUE)
        fun calendar(amount: ScheduledAmount): BillCalendarItem {
            val item = original.copy(schedule = original.schedule.copy(amount = amount, amountOp = ScheduleAmountOp.BETWEEN))
            return BillsCalendarEngine.itemsForSchedules(listOf(item), emptyMap(), emptyMap(), 2026, 9, today).single()
        }
        for (range in listOf(ScheduledAmount.Range(-5_000, 5_000), ScheduledAmount.Range(0, -1))) {
            val ambiguous = calendar(range)
            assertNull(ambiguous.amountCents)
            assertEquals(listOf(ambiguous), BillsCalendarEngine.filter(listOf(ambiguous), BillFilter.TO_CHECK, today))
        }
        val zero = calendar(ScheduledAmount.Range(0, 0))
        assertEquals(0L, zero.amountCents)
        assertTrue(BillsCalendarEngine.filter(listOf(zero), BillFilter.TO_CHECK, today).isEmpty())
    }

    @Test fun calendarUsesMondayFirstAndIncludesEveryDay() {
        assertEquals(1, BillsCalendarEngine.leadingEmptyDays(2026, 9))
        assertEquals(DayDate(2026, 9, 1), BillsCalendarEngine.daysInMonth(2026, 9).first())
        assertEquals(DayDate(2026, 9, 30), BillsCalendarEngine.daysInMonth(2026, 9).last())
    }

    @Test fun recurringSchedulesProjectAllMonthlyOccurrencesAndPayments() {
        val schedule = schedule(
            nextDate = DayDate(2026, 9, 5),
            condition = ScheduleDateCondition.Recurring(
                RecurConfig(
                    RecurConfig.Frequency.MONTHLY,
                    1,
                    DayDate(2026, 9, 5),
                    patterns = listOf(RecurConfig.Pattern("day", 5), RecurConfig.Pattern("day", 20)),
                ),
            ),
            status = ScheduleStatus.PAID,
        )

        val items = BillsCalendarEngine.itemsForSchedules(
            listOf(schedule),
            mapOf("schedule" to setOf(DayDate(2026, 9, 4))),
            mapOf("category" to "Subscriptions"),
            2026,
            9,
            today,
        )

        assertEquals(listOf(5, 20), items.map { it.date.day })
        assertEquals(listOf(ScheduleStatus.PAID, ScheduleStatus.UPCOMING), items.map(BillCalendarItem::status))
        assertTrue(items.all(BillCalendarItem::isRecurring))
        assertEquals("Subscriptions", items.first().categoryName)
    }

    @Test fun earlyTodayPostMarksOccurrencePaidAfterScheduleAdvances() {
        val schedule = schedule(
            nextDate = DayDate(2026, 10, 5),
            condition = ScheduleDateCondition.Recurring(
                RecurConfig(RecurConfig.Frequency.MONTHLY, 1, DayDate(2026, 1, 5)),
            ),
            status = ScheduleStatus.UPCOMING,
            postsTransaction = true,
        )

        val items = BillsCalendarEngine.itemsForSchedules(
            listOf(schedule),
            mapOf("schedule" to setOf(DayDate(2026, 9, 1))),
            emptyMap(),
            2026,
            9,
            today,
        )

        assertEquals(listOf(DayDate(2026, 9, 5)), items.map(BillCalendarItem::date))
        assertEquals(listOf(ScheduleStatus.PAID), items.map(BillCalendarItem::status))
        assertTrue(items.none(BillCalendarItem::isCurrentOccurrence))
    }

    @Test fun oldPaymentDoesNotMarkAdvancedOccurrencePaid() {
        val schedule = schedule(
            nextDate = DayDate(2026, 10, 5),
            condition = ScheduleDateCondition.Recurring(
                RecurConfig(RecurConfig.Frequency.MONTHLY, 1, DayDate(2026, 1, 5)),
            ),
            status = ScheduleStatus.UPCOMING,
            postsTransaction = true,
        )

        val items = BillsCalendarEngine.itemsForSchedules(
            listOf(schedule),
            mapOf("schedule" to setOf(DayDate(2026, 8, 5))),
            emptyMap(),
            2026,
            9,
            today,
        )

        assertEquals(listOf(ScheduleStatus.MISSED), items.map(BillCalendarItem::status))
    }

    @Test fun earlyPostCannotPayTwoMonthlyBillsAndIndependentPaymentsStillCount() {
        val s = schedule(DayDate(2026, 10, 5), ScheduleDateCondition.Recurring(
            RecurConfig(RecurConfig.Frequency.MONTHLY, 1, DayDate(2026, 1, 5))),
            ScheduleStatus.UPCOMING, postsTransaction = true)
        fun statuses(vararg days: DayDate) = listOf(8, 9).map { month ->
            BillsCalendarEngine.itemsForSchedules(listOf(s), mapOf("schedule" to days.toSet()), emptyMap(),
                2026, month, DayDate(2026, 9, 20)).single().status
        }
        assertEquals(listOf(ScheduleStatus.MISSED, ScheduleStatus.PAID), statuses(DayDate(2026, 9, 1)))
        assertEquals(listOf(ScheduleStatus.PAID, ScheduleStatus.PAID),
            statuses(DayDate(2026, 8, 5), DayDate(2026, 9, 1)))
        // A late August payment closer to the August due date cannot pay September instead.
        assertEquals(listOf(ScheduleStatus.PAID, ScheduleStatus.MISSED), statuses(DayDate(2026, 8, 7)))
        // If September has its own on-time record, August may use the earlier one.
        assertEquals(listOf(ScheduleStatus.PAID, ScheduleStatus.PAID),
            statuses(DayDate(2026, 9, 1), DayDate(2026, 9, 5)))
    }

    @Test fun broadStatusOfCurrentScheduleDoesNotStealAnotherMonthsPayment() {
        val s = schedule(DayDate(2026, 9, 5), ScheduleDateCondition.Recurring(
            RecurConfig(RecurConfig.Frequency.MONTHLY, 1, DayDate(2026, 1, 5))),
            ScheduleStatus.PAID, postsTransaction = true)
        val linked = mapOf("schedule" to setOf(DayDate(2026, 10, 5)))
        fun status(month: Int) = BillsCalendarEngine.itemsForSchedules(listOf(s), linked, emptyMap(),
            2026, month, DayDate(2026, 10, 10)).single().status
        assertEquals(ScheduleStatus.MISSED, status(9))
        assertEquals(ScheduleStatus.PAID, status(10))
    }

    @Test fun summaryAndFiltersSeparateUpcomingOverdueAndPaid() {
        val items = listOf(
            item("future", 20, -1_000, ScheduleStatus.UPCOMING),
            item("late", 2, -2_000, ScheduleStatus.MISSED),
            item("paid", 5, -3_000, ScheduleStatus.PAID),
        )

        val summary = BillsCalendarEngine.summarize(items)

        assertEquals(1_000, summary.upcomingCents)
        assertEquals(2_000, summary.overdueCents)
        assertEquals(3_000, summary.paidCents)
        assertEquals(1, summary.clearedCount)
        assertEquals(listOf("late"), BillsCalendarEngine.filter(items, BillFilter.OVERDUE, null).map { it.id })
        assertEquals(listOf("future"),
            BillsCalendarEngine.filter(items, BillFilter.ALL, DayDate(2026, 9, 20)).map { it.id })
    }

    @Test fun aWeekendSkippingBillIsDrawnOnTheDayTheWeekendDaysGive() {
        // The 25th skips weekends "before"; Apr 25 2026 is a Saturday, so Actual stores Friday the 24th.
        val salary = schedule(
            nextDate = DayDate(2026, 4, 24),
            condition = ScheduleDateCondition.Recurring(
                RecurConfig(RecurConfig.Frequency.MONTHLY, 1, DayDate(2026, 1, 25), skipWeekend = true, weekendSolveMode = "before"),
            ),
            status = ScheduleStatus.UPCOMING,
        )
        fun days(weekend: Set<java.time.DayOfWeek>) = BillsCalendarEngine.itemsForSchedules(
            listOf(salary), emptyMap(), emptyMap(), 2026, 4, DayDate(2026, 4, 20), com.azimulkabir.actua.data.home.NonWorkingDays(weekend),
        ).map { it.date.day }

        assertEquals(listOf(24), days(com.azimulkabir.actua.data.home.MonthStartRule.DEFAULT_WEEKEND_DAYS))
        assertEquals(listOf(23), days(setOf(java.time.DayOfWeek.FRIDAY, java.time.DayOfWeek.SATURDAY)))
    }

    private fun schedule(
        nextDate: DayDate,
        condition: ScheduleDateCondition,
        status: ScheduleStatus,
        postsTransaction: Boolean = false,
    ) = ScheduleListItem(
        ActualScheduleSummary(
            "schedule", "Rent", null, nextDate, null, null, "account", null,
            ScheduledAmount.Fixed(-125_000), ScheduleAmountOp.APPROXIMATE, "isapprox", condition,
            postsTransaction, false, null, null, false, null, null, "category",
        ),
        status,
        "Checking",
        null,
    )

    private fun item(id: String, day: Int, amount: Long, status: ScheduleStatus) = BillCalendarItem(
        id,
        DayDate(2026, 9, day),
        id,
        amount,
        null,
        null,
        status,
    )

    private fun cardBill(
        dues: List<CreditCardCycle.StatementDue>?, today: DayDate, balance: Long = -5_000,
    ): BillCalendarItem {
        val card = CreditCardStatus("card1", "Visa", balance, CreditCardConfig(statementDay = 15, dueOffsetDays = 25),
            0, null, false, dues)
        return BillsCalendarEngine.itemsForCreditCards(listOf(card), 2026, 4, today).single()
    }

    private fun statement(remaining: Long, balance: Long = 25_000L) =
        CreditCardCycle.StatementDue(balance, balance - remaining, remaining, DayDate(2026, 4, 9))

    @Test fun creditCardBillUsesTheStatementDueInsteadOfTheLiveBalance() {
        val paid = cardBill(listOf(statement(remaining = 0)), DayDate(2026, 4, 5))
        assertEquals(DayDate(2026, 4, 9), paid.date)
        assertEquals(ScheduleStatus.PAID, paid.status)
        assertEquals(-25_000L, paid.amountCents)

        val zero = cardBill(listOf(statement(remaining = 0, balance = 0)), DayDate(2026, 4, 5))
        assertNull(zero.status)
        assertEquals(0L, zero.amountCents)
        assertTrue(BillsCalendarEngine.filter(listOf(zero), BillFilter.PAID, null).isEmpty())
        assertTrue(BillsCalendarEngine.filter(listOf(zero), BillFilter.TO_CHECK, null).isEmpty())

        val upcoming = cardBill(listOf(statement(remaining = 10_000)), DayDate(2026, 4, 5))
        assertEquals(ScheduleStatus.UPCOMING, upcoming.status)
        assertEquals(-10_000L, upcoming.amountCents)

        assertEquals(ScheduleStatus.MISSED, cardBill(listOf(statement(remaining = 10_000)), DayDate(2026, 4, 10)).status)
    }

    @Test fun unavailableStatementIsNotLiveDebtNotPaidAndNotOverdue() {
        for (liveBalance in listOf(-5_000L, 0L, 12_000L)) {
            for (dues in listOf(null, emptyList(), listOf(statement(8_000).copy(dueDate = DayDate(2026, 3, 9))))) {
                val bill = cardBill(dues, DayDate(2026, 4, 10), balance = liveBalance)
                assertNull(bill.amountCents)
                assertNull(bill.status)
                assertEquals(BillsMonthSummary(0, 0, 0, 0, 1), BillsCalendarEngine.summarize(listOf(bill)))
                assertEquals(listOf(bill), BillsCalendarEngine.filter(listOf(bill), BillFilter.TO_CHECK, null))
                for (filter in listOf(BillFilter.PAID, BillFilter.OVERDUE, BillFilter.UPCOMING)) {
                    assertTrue(BillsCalendarEngine.filter(listOf(bill), filter, null).isEmpty())
                }
            }
        }
    }

    @Test fun twoClosedStatementsCanComeDueInTheSameMonth() {
        // With a 29-day offset, January 31 and February 28 both produce March due dates.
        val card = CreditCardStatus("c", "Card", -999_999, CreditCardConfig(31, 29), 0, null, false,
            listOf(statement(2_000).copy(dueDate = DayDate(2026, 3, 1)),
                   statement(4_000).copy(dueDate = DayDate(2026, 3, 29))))
        val items = BillsCalendarEngine.itemsForCreditCards(listOf(card), 2026, 3, DayDate(2026, 3, 10))
        assertEquals(listOf(1, 29), items.map { it.date.day })
        assertEquals(listOf(-2_000L, -4_000L), items.map { it.amountCents })
        assertEquals(listOf(ScheduleStatus.MISSED, ScheduleStatus.UPCOMING), items.map { it.status })
        assertEquals(2, items.map { it.id }.distinct().size)
        assertTrue(BillsCalendarEngine.itemsForCreditCards(listOf(card), 2026, 2, today).isEmpty())
    }

    @Test fun anOctoberPaymentCannotSettleTheLastSeptemberOccurrence() {
        val s = schedule(DayDate(2026, 10, 5), ScheduleDateCondition.Recurring(
            RecurConfig(RecurConfig.Frequency.MONTHLY, 1, DayDate(2026, 1, 5))), ScheduleStatus.PAID)
        val linked = mapOf("schedule" to setOf(DayDate(2026, 10, 4)))
        val september = BillsCalendarEngine.itemsForSchedules(listOf(s), linked, emptyMap(), 2026, 9, today)
        val october = BillsCalendarEngine.itemsForSchedules(listOf(s), linked, emptyMap(), 2026, 10, today)
        assertEquals(ScheduleStatus.MISSED, september.single().status)
        assertEquals(ScheduleStatus.PAID, october.single().status)
    }

    @Test fun completedScheduleOnlyCountsAsPaidWithALinkedPayment() {
        val date = DayDate(2026, 9, 5)
        val s = schedule(date, ScheduleDateCondition.Fixed(date), ScheduleStatus.COMPLETED)
        val completed = s.copy(schedule = s.schedule.copy(completed = true))
        fun project(payments: Set<DayDate>) = BillsCalendarEngine.itemsForSchedules(
            listOf(completed), mapOf("schedule" to payments), emptyMap(), 2026, 9, today)
        assertEquals(ScheduleStatus.COMPLETED, project(emptySet()).single().status)
        assertEquals(0, BillsCalendarEngine.summarize(project(emptySet())).clearedCount)
        assertEquals(ScheduleStatus.PAID, project(setOf(date)).single().status)
        assertEquals(1, BillsCalendarEngine.summarize(project(setOf(date))).clearedCount)
    }

    @Test fun scheduleWithoutAmountDoesNotBecomeAZeroValueBill() {
        val date = DayDate(2026, 9, 5)
        val s = schedule(date, ScheduleDateCondition.Fixed(date), ScheduleStatus.MISSED)
        val unknown = s.copy(schedule = s.schedule.copy(amount = null))
        val items = BillsCalendarEngine.itemsForSchedules(listOf(unknown), emptyMap(), emptyMap(), 2026, 9, today)
        assertNull(items.single().amountCents)
        assertEquals(items, BillsCalendarEngine.filter(items, BillFilter.TO_CHECK, null))
        assertEquals(items, BillsCalendarEngine.filter(items, BillFilter.OVERDUE, null))
    }
}
