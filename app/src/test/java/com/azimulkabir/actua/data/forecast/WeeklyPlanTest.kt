package com.azimulkabir.actua.data.forecast

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WeeklyPlanTest {
    private fun d(s: String): LocalDate = LocalDate.parse(s)
    private val today = d("2026-04-16")
    private fun row(key: String, date: String, cents: Long): ForecastCommitment {
        val due = d(date)
        return ForecastCommitment(key, CommitmentSource.SCHEDULE, key, "synthetic", cents, due, due)
    }
    private fun forecast(
        date: LocalDate = today, cash: Long = 30_000, pot: Long = 0, margin: Long = 0,
        commitments: List<ForecastCommitment> = emptyList(), doubts: List<ForecastDoubt> = emptyList(),
    ): DailyForecast {
        val moves = commitments.filter { !it.dismissed && it.isOpen && (it.isOutflow || it.status == CommitmentStatus.PLANNED) }
            .map { ForecastMovement(it.dueDate, it.cents) }
        val calc = ForecastCalculator.calculate(date, cash - pot, margin, moves, suggest = doubts.isEmpty())
        return DailyForecast(date, cash, pot, commitments, emptyList(), doubts, calc, null, emptyList())
    }

    @Test fun protectsEvenMonthEndBillsAndOnlyOffersSevenDailyShares() {
        val bill = row("rent", "2026-04-30", -30_000)
        val f = forecast(cash = 120_000, pot = 10_000, margin = 20_000, commitments = listOf(bill))
        val week = WeeklyPlan.build(f)
        assertEquals(today, week.start)
        assertEquals(d("2026-04-22"), week.endInclusive)
        assertEquals(4_000L, week.dailyAllowanceCents)
        assertEquals(28_000L, week.safeToSpendCents)
        assertEquals(110_000L, week.days.last().balanceCents)
        assertEquals(0L, week.monthlyShortfallCents)
    }

    @Test fun nextIncomeDateCanExtendBeyondWeekButNotIncreaseMoneyAvailable() {
        val income = row("pay", "2026-04-27", 999_999)
        val invalid = listOf(
            row("late", "2026-04-15", 2), row("already", "2026-04-16", 3).copy(status = CommitmentStatus.PAID),
            row("maybe", "2026-04-18", 4).copy(status = CommitmentStatus.NEEDS_REVIEW),
            row("ignored", "2026-04-17", 5).copy(dismissed = true), row("next month", "2026-05-01", 6),
        )
        val f = forecast(commitments = invalid + income)
        val plan = WeeklyPlan.build(f, PlanHorizon.NEXT_INCOME)
        assertEquals(income, plan.nextIncome)
        assertEquals(income.dueDate, plan.endInclusive)
        assertEquals(24_000L, plan.safeToSpendCents)
        assertTrue(plan.days.all { it.balanceCents == 30_000L })
        assertEquals(0L, WeeklyPlan.build(forecast(cash = 0L, commitments = invalid + income))
            .safeToSpendCents)
    }

    @Test fun expectedTodayIsOnlyAOneDayHorizonNeverFreeCash() {
        val f = forecast(cash = 0, commitments = listOf(row("pay", "2026-04-16", 10_000)))
        val plan = WeeklyPlan.build(f, PlanHorizon.NEXT_INCOME)
        assertEquals(today, plan.endInclusive)
        assertEquals(0L, plan.safeToSpendCents)
        assertEquals(0L, plan.days.single().balanceCents)
        val s = plan.simulatePurchase(today, 100)
        assertEquals(PurchaseState.MONTHLY_SHORTFALL, s.state)
        assertEquals(100L, s.monthlyShortfallCents)
    }

    @Test fun missingIncomeFallsBackToWeekBoundedByEndOfKnownMonth() {
        val f = forecast(date = d("2028-02-28"), cash = 999, commitments = listOf(row("next month", "2028-03-01", 80_000)))
        val plan = WeeklyPlan.build(f, PlanHorizon.NEXT_INCOME)
        assertNull(plan.nextIncome)
        assertEquals(d("2028-02-29"), plan.endInclusive)
        assertEquals(998L, plan.safeToSpendCents)
        assertEquals(2, plan.days.size)
        assertEquals(PurchaseState.OUTSIDE_PERIOD, plan.simulatePurchase(d("2028-03-01"), 1).state)
    }

    @Test fun expensesAreCountedOnceOnTheirEffectiveDayAndScenarioIsPure() {
        val f = forecast(commitments = listOf(
            row("overdue", "2026-04-02", -5_000),
            row("today", "2026-04-16", -1_000),
            row("next", "2026-04-19", -2_000),
            row("paid", "2026-04-18", -9_000).copy(status = CommitmentStatus.PAID),
        ))
        val plan = WeeklyPlan.build(f)
        val selected = d("2026-04-18")
        val scenario = plan.simulatePurchase(selected, 3_000)
        assertEquals(PurchaseState.FITS, scenario.state)
        assertEquals(24_000L, scenario.days[0].balanceCents)
        assertEquals(24_000L, scenario.days[1].balanceCents)
        assertEquals(21_000L, scenario.days[2].balanceCents)
        assertEquals(19_000L, scenario.days[3].balanceCents)
        assertEquals(22_000L, plan.days.last().balanceCents)
        assertEquals(22_000L, f.calculation.freeCents)
        assertEquals(scenario, plan.simulatePurchase(selected, 3_000))
    }

    @Test fun distinguishesOverspendingThisPeriodFromAnActualMonthlyShortfall() {
        val plan = WeeklyPlan.build(forecast())
        assertEquals(14_000L, plan.safeToSpendCents)
        val exact = plan.simulatePurchase(today, 14_000)
        assertEquals(PurchaseState.FITS, exact.state)
        assertEquals(0L, exact.periodRemainingCents)
        val overWeek = plan.simulatePurchase(today, 14_001)
        assertEquals(PurchaseState.OVER_PERIOD_ALLOWANCE, overWeek.state)
        assertEquals(-1L, overWeek.periodRemainingCents)
        assertEquals(0L, overWeek.monthlyShortfallCents)
        val overMonth = plan.simulatePurchase(today, 30_001)
        assertEquals(PurchaseState.MONTHLY_SHORTFALL, overMonth.state)
        assertEquals(1L, overMonth.monthlyShortfallCents)
    }

    @Test fun negativeBalanceIsAShortfallNotAnUnknownOrAnAllowance() {
        val p = WeeklyPlan.build(forecast(cash = -100, margin = 50))
        assertNull(p.blockedReason)
        assertEquals(0L, p.dailyAllowanceCents)
        assertEquals(150L, p.monthlyShortfallCents)
        assertEquals(175L, p.simulatePurchase(today, 25).monthlyShortfallCents)
        assertEquals(0L, WeeklyPlan.build(forecast(cash = 10, margin = 10)).monthlyShortfallCents)
    }

    @Test fun unresolvedAmountsDatesAndBankDoubtsNeverProduceAnAmountOrScenario() {
        val debit = row("rent", "2026-04-19", -30)
        val fixtures = listOf(
            forecast(doubts = listOf(ForecastDoubt(ForecastDoubtKind.STALE, "fixture"))),
            forecast(commitments = listOf(debit.copy(dateKnown = false))),
            forecast(commitments = listOf(debit.copy(cents = 0, amountKnown = false))),
            forecast(commitments = listOf(debit.copy(status = CommitmentStatus.NEEDS_REVIEW))),
        )
        for (f in fixtures) {
            val p = WeeklyPlan.build(f)
            assertEquals(PlanBlock.UNRESOLVED, p.blockedReason)
            assertNull(p.safeToSpendCents)
            assertNull(p.monthlyShortfallCents)
            assertTrue(p.days.isEmpty())
            assertEquals(PurchaseState.UNAVAILABLE, p.simulatePurchase(today, 1).state)
        }
        // A single exact suggestion is still a reserved outflow, not a payment.
        val p = WeeklyPlan.build(forecast(commitments = listOf(debit.copy(status = CommitmentStatus.NEEDS_REVIEW, singleExactSuggestion = true))))
        assertNull(p.blockedReason)
        assertEquals(29_970L, p.days.last().balanceCents)
    }

    @Test fun missingOrInvalidPurchaseCannotUseNumericalZeroAsAnAnswer() {
        val p = WeeklyPlan.build(forecast())
        for (amount in listOf(0L, -1L, Long.MIN_VALUE)) {
            val result = p.simulatePurchase(today, amount)
            assertEquals(PurchaseState.INVALID_AMOUNT, result.state)
            assertNull(result.periodRemainingCents)
            assertTrue(result.days.isEmpty())
        }
        assertEquals(PurchaseState.OUTSIDE_PERIOD, p.simulatePurchase(today.minusDays(1), 1).state)
        assertEquals(PurchaseState.OUTSIDE_PERIOD, p.simulatePurchase(today.plusDays(7), 1).state)
    }

    @Test fun integerBoundaryCannotWrapIntoAnAllowance() {
        val baseline = forecast(cash = 0)
        val costs = listOf(row("a", "2026-04-30", -Long.MAX_VALUE), row("b", "2026-04-30", -1L))
        val examples = listOf(
            baseline.copy(accountsCents = Long.MIN_VALUE, reservedCents = 1),
            baseline.copy(commitments = costs),
            baseline.copy(commitments = listOf(row("min", "2026-04-30", Long.MIN_VALUE))),
        )
        for (f in examples) {
            val p = WeeklyPlan.build(f)
            assertEquals(PlanBlock.UNREPRESENTABLE, p.blockedReason)
            assertNull(p.safeToSpendCents)
        }
        val last = d("2026-04-30")
        val large = WeeklyPlan.build(forecast(date = last, cash = Long.MAX_VALUE))
        assertEquals(Long.MAX_VALUE, large.safeToSpendCents)
        assertEquals(0L, large.simulatePurchase(last, Long.MAX_VALUE).periodRemainingCents)
        assertEquals(PurchaseState.UNAVAILABLE, WeeklyPlan.build(forecast(cash = -2)).simulatePurchase(today, Long.MAX_VALUE).state)
    }
}
