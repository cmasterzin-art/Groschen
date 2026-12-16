package com.azimulkabir.actua.data.loans

import com.azimulkabir.actua.data.schedules.DayDate
import com.azimulkabir.actua.model.LoanConfig
import com.azimulkabir.actua.model.LoanPaymentFrequency
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LoanPlannerTest {
    private val start = DayDate(2022, 12, 1)

    /** The $22,000 / 6% APR loan from YNAB's simulator, with the $365 minimum. */
    private val loan = LoanConfig(2_200_000, 6.0, 36_500)
    private val balance = -2_200_000L

    @Test
    fun planAtTheMinimumSavesNothing() {
        val plan = LoanPlanner.plan(loan, balance, 36_500, 0, start)
        assertTrue(plan.isAtMinimum)
        assertNull(plan.savings)
        assertEquals(plan.minimum, plan.chosen)
        assertEquals(72, plan.chosen!!.paymentCount)
        assertEquals(2_200_000L, plan.owedCents)
        assertEquals(2_200_000L + plan.chosen!!.totalInterest, plan.totalRemainingCents)
        assertEquals(plan.chosen!!.totalInterest, plan.interestRemainingCents)
    }

    @Test
    fun higherPaymentShortensTheLoanAndReportsSavings() {
        val plan = LoanPlanner.plan(loan, balance, 50_000, 0, start)
        assertFalse(plan.isAtMinimum)
        val savings = plan.savings!!
        assertTrue(savings.months > 0 && savings.interestCents > 0)
        assertEquals(plan.minimum!!.paymentCount - plan.chosen!!.paymentCount, savings.months)
        assertEquals(plan.minimum!!.totalInterest - plan.chosen!!.totalInterest, savings.interestCents)
    }

    @Test
    fun oneOffExtraLandsInTheFirstMonthAndCountsAsASavingsPlan() {
        val plan = LoanPlanner.plan(loan, balance, 36_500, 500_000, start)
        assertFalse(plan.isAtMinimum)
        assertEquals(36_500L + 500_000, plan.chosen!!.entries.first().payment)
        assertEquals(36_500L, plan.chosen!!.entries[1].payment)
        assertNotNull(plan.savings)
    }

    @Test
    fun slowerThanMinimumReportsNoSavings() {
        val plan = LoanPlanner.plan(loan, balance, 20_000, 0, start)
        assertNull(plan.savings)
        assertTrue(plan.chosen!!.paymentCount > plan.minimum!!.paymentCount)
    }

    @Test
    fun paymentBelowInterestNeverClears() {
        val plan = LoanPlanner.plan(loan, balance, 10_000, 0, start)
        assertNull(plan.chosen)
        assertNull(plan.savings)
        assertNull(plan.totalRemainingCents)
        assertNotNull(plan.minimum)
    }

    @Test
    fun paymentForMonthsIsTheSmallestThatMeetsTheTerm() {
        val payment = LoanPlanner.paymentForMonths(loan, balance, 48, start)!!
        assertTrue(LoanPlanner.plan(loan, balance, payment, 0, start).chosen!!.paymentCount <= 48)
        assertTrue(LoanPlanner.plan(loan, balance, payment - 1, 0, start).chosen!!.paymentCount > 48)
        assertNull(LoanPlanner.paymentForMonths(loan, balance, 0, start))
        assertNull(LoanPlanner.paymentForMonths(loan, balance, 601, start))
    }

    @Test
    fun paymentForMonthsAccountsForEscrow() {
        val withEscrow = loan.copy(escrowOrFeesCents = 10_000)
        val without = LoanPlanner.paymentForMonths(loan, balance, 48, start)!!
        assertEquals(without + 10_000, LoanPlanner.paymentForMonths(withEscrow, balance, 48, start))
    }

    @Test
    fun clearedLoanHasAnEmptyPlan() {
        val plan = LoanPlanner.plan(loan, 5_000, 36_500, 0, start)
        assertEquals(0L, plan.owedCents)
        assertTrue(plan.chosen!!.entries.isEmpty())
        assertEquals(0L, plan.totalRemainingCents)
    }

    @Test
    fun balancePointsStartAtTheOpeningBalanceAndEndAtZero() {
        val schedule = LoanPlanner.plan(loan, balance, 36_500, 0, start).chosen!!
        val points = LoanPlanner.balancePoints(schedule, 2_200_000)
        assertEquals(schedule.paymentCount + 1, points.size)
        assertEquals(2_200_000L, points.first())
        assertEquals(0L, points.last())
        assertEquals(points.sortedDescending(), points)
    }

    @Test
    fun periodsStartTheMonthBeforeTheFirstPayment() {
        assertEquals(listOf("2022-11-01", "2022-12-01", "2023-01-01"), LoanPlanner.periods(start, 3))
    }

    @Test
    fun periodsSupportsSemiMonthlyAndWeekly() {
        val semi = LoanPlanner.periods(DayDate(2026, 10, 1), 4, LoanPaymentFrequency.SEMI_MONTHLY, paymentDay = 1, secondPaymentDay = 15)
        assertEquals(listOf("2026-09-15", "2026-10-01", "2026-10-15", "2026-11-01"), semi)

        val weekly = LoanPlanner.periods(DayDate(2026, 10, 8), 3, LoanPaymentFrequency.WEEKLY)
        assertEquals(listOf("2026-10-01", "2026-10-08", "2026-10-15"), weekly)
    }

    @Test
    fun monthsSplitIntoYearsAndRemainder() {
        assertEquals(1 to 3, LoanPlanner.years(15))
        assertEquals(6 to 0, LoanPlanner.years(72))
        assertEquals(0 to 7, LoanPlanner.years(7))
    }

    @Test
    fun whatIfWithAllAdjustmentsAtZeroEqualsTheBaseline() {
        val plan = LoanPlanner.plan(
            loan, balance, 36_500, 0, start, extraMonthlyCents = 0, lumpSumMonth = 7, alternativeRatePercent = 6.0,
        )
        assertTrue(plan.isAtMinimum)
        assertNull(plan.alternativeRatePercent)
        assertEquals(plan.minimum, plan.chosen)
        assertNull(plan.savings)
        assertEquals(424_573L, plan.chosen!!.totalInterest)
    }

    @Test
    fun extraMonthlyPaymentAddsToEveryPayment() {
        val plan = LoanPlanner.plan(loan, balance, 36_500, 0, start, extraMonthlyCents = 10_000)
        val direct = LoanAmortization.schedule(2_200_000, 6.0, 46_500, start)
        assertEquals(direct, plan.chosen)
        assertEquals(424_573L, plan.minimum!!.totalInterest)
        assertTrue(plan.savings!!.interestCents > 0 && plan.savings!!.months > 0)
    }

    @Test
    fun lumpSumLandsOnTheChosenMonthOnly() {
        val plan = LoanPlanner.plan(loan, balance, 36_500, 500_000, start, lumpSumMonth = 13)
        val chosen = plan.chosen!!
        assertEquals(36_500L, chosen.entries[11].payment)
        assertEquals(536_500L, chosen.entries[12].payment)
        assertEquals(36_500L, chosen.entries[13].payment)
        // Same result as the date-keyed extra for 2023-12.
        val byDate = LoanAmortization.schedule(2_200_000, 6.0, 36_500, start, 0, mapOf(DayDate(2023, 12, 1) to 500_000L))
        assertEquals(byDate, chosen)
        // Before month 13 nothing differs from the baseline.
        assertEquals(plan.minimum!!.entries.take(12), chosen.entries.take(12))
        assertTrue(plan.savings!!.interestCents > 0)
    }

    @Test
    fun lumpSumPeriodScalesWithPaymentFrequency() {
        assertEquals(0, LoanPlanner.lumpSumPeriod(1, LoanPaymentFrequency.MONTHLY))
        assertEquals(5, LoanPlanner.lumpSumPeriod(6, LoanPaymentFrequency.MONTHLY))
        assertEquals(0, LoanPlanner.lumpSumPeriod(0, LoanPaymentFrequency.MONTHLY))
        assertEquals(26, LoanPlanner.lumpSumPeriod(13, LoanPaymentFrequency.BIWEEKLY))
        assertEquals(24, LoanPlanner.lumpSumPeriod(13, LoanPaymentFrequency.SEMI_MONTHLY))
    }

    @Test
    fun alternativeRateChangesOnlyTheChosenSchedule() {
        val plan = LoanPlanner.plan(loan, balance, 36_500, 0, start, alternativeRatePercent = 4.0)
        assertFalse(plan.isAtMinimum)
        assertEquals(4.0, plan.alternativeRatePercent!!, 0.0)
        assertEquals(LoanAmortization.schedule(2_200_000, 6.0, 36_500, start), plan.minimum)
        assertEquals(LoanAmortization.schedule(2_200_000, 4.0, 36_500, start), plan.chosen)
        // 22,000.00 x 4% / 12 = 73.33 -> 7,333 cents, rounded HALF_UP once per period.
        assertEquals(7_333L, plan.chosen!!.entries.first().interest)
        assertTrue(plan.savings!!.interestCents > 0)
    }

    @Test
    fun aHigherAlternativeRateNeverReportsNegativeSavings() {
        val plan = LoanPlanner.plan(loan, balance, 36_500, 0, start, alternativeRatePercent = 9.0)
        assertTrue(plan.chosen!!.totalInterest > plan.minimum!!.totalInterest)
        assertNull(plan.savings)
    }
}
