package com.azimulkabir.actua.model

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class ScheduleTemplateFundingTest {
    private val quarterly = BudgetScheduleFunding(
        id = "insurance", name = "Insurance", amountCents = 30_000,
        occurrencesInMonth = 0, monthsUntilNextOccurrence = 2,
        frequency = "monthly", interval = 3, nextDate = LocalDate.of(2026, 10, 20),
    )

    @Test fun quarterlyScheduleIsASinkingFund() {
        // Regression for #857: Actual spreads a schedule due in 3 months over the months until it.
        assertEquals(10_000L, request(quarterly, carryover = 0))
    }

    @Test fun sinkingFundDeductsLastMonthsBalance() {
        assertEquals(3_333L, request(quarterly, carryover = 20_000))
    }

    @Test fun coveredBalanceOnlyAddsTheMonthlyBaseContribution() {
        assertEquals(10_000L, request(quarterly, carryover = 40_000))
    }

    @Test fun frequentWeeklyScheduleIsPaidInItsMonth() {
        val weekly = BudgetScheduleFunding(
            id = "lessons", name = "Lessons", amountCents = 2_500,
            occurrencesInMonth = 3, monthsUntilNextOccurrence = 0,
            frequency = "weekly", interval = 2, nextDate = LocalDate.of(2026, 8, 5),
            occurrencesInDueMonth = 3,
        )
        assertEquals(7_500L, request(weekly, carryover = 0))
    }

    @Test fun everyThreeHundredSixtyDaysSinksTowardItsDeadline() {
        // Regression for #1412 (upstream actualbudget/actual#6644). Every 360 days is daily in shape but
        // yearly in effect: $500 due 2026-05-15 is $100 a month from February. Counting it as sub-monthly
        // took the steady-accrual shortcut and used a 12-month divisor ($41.67), ignoring both the
        // deadline and the $100 already saved.
        val everyYearish = BudgetScheduleFunding(
            id = "renewal", name = "Renewal", amountCents = 50_000,
            occurrencesInMonth = 0, monthsUntilNextOccurrence = 3,
            frequency = "daily", interval = 360, nextDate = LocalDate.of(2026, 5, 15),
        )
        assertEquals(10_000L, request(everyYearish, carryover = 10_000, month = "2026-02", previousMonthGoal = 10_000))
    }

    @Test fun plannerUsesTheSinkingFundRequest() {
        val category = BudgetCategory(
            id = "insurance", name = "Insurance", assigned = 0, spent = 0, actualAvailable = 0,
            actualAssignedCents = 0, availableCents = 0,
            automations = listOf(BudgetTarget(BudgetTarget.Type.SCHEDULE, priority = 1, scheduleId = "insurance")),
        )
        val preview = BudgetTemplatePlanner.preview(
            listOf(BudgetGroup("Bills", listOf(category))),
            "2026-08",
            schedules = listOf(quarterly),
        )
        assertEquals(listOf(10_000L), preview.changes.map { it.proposedCents })
    }

    // #1799 (upstream #9613): a schedule whose rule has no amount budgets 0 and takes no adjustment.
    @Test fun scheduleWithNoAmountBudgetsZeroEvenWithAFixedAdjustment() {
        val noAmount = BudgetScheduleFunding(
            id = "bill", name = "Bill", amountCents = 0, occurrencesInMonth = 1, monthsUntilNextOccurrence = 0,
            frequency = "monthly", interval = 1, nextDate = LocalDate.of(2026, 8, 12), hasAmount = false,
        )
        val adjusted = BudgetTarget(
            BudgetTarget.Type.SCHEDULE, scheduleId = "bill",
            adjustmentType = BudgetTarget.AdjustmentType.FIXED, adjustmentAmountCents = 5_000,
        )
        val category = BudgetCategory(
            name = "Bills", assigned = 0, spent = 0, actualAvailable = 0, actualAssignedCents = 0, availableCents = 0,
        )

        fun request(funding: BudgetScheduleFunding) = ScheduleTemplateFunding.request(
            listOf(adjusted), listOf(funding), category, "2026-08",
            balance = 0, lastMonthBalance = 0, previousMonthGoal = 0,
        )

        assertEquals(0L, request(noAmount))
        assertEquals(5_000L, request(noAmount.copy(hasAmount = true)))
    }

    private fun request(
        funding: BudgetScheduleFunding, carryover: Long, month: String = "2026-08", previousMonthGoal: Long = 0L,
    ): Long {
        val category = BudgetCategory(
            name = "Bills", assigned = 0, spent = 0, actualAvailable = carryover.toInt(),
            actualAssignedCents = 0, availableCents = carryover,
        )
        return ScheduleTemplateFunding.request(
            targets = listOf(BudgetTarget(BudgetTarget.Type.SCHEDULE, scheduleId = funding.id)),
            schedules = listOf(funding),
            category = category,
            month = month,
            balance = carryover,
            lastMonthBalance = carryover,
            previousMonthGoal = previousMonthGoal,
        )
    }
}
