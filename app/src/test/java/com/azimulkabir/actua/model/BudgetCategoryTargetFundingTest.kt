package com.azimulkabir.actua.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BudgetCategoryTargetFundingTest {
    @Test fun balanceRingUsesAssignmentForMonthlyGoalsAndBalanceForLongGoals() {
        val category = BudgetCategory(
            name = "Savings", assigned = 10, spent = 0, availableCents = 2_500, goalCents = 10_000,
        )
        assertEquals(BalanceGoalProgress(BudgetProgressState.GOAL_IN_PROGRESS, 0.1f), category.balanceGoalProgress())
        assertEquals(BalanceGoalProgress(BudgetProgressState.GOAL_IN_PROGRESS, 0.25f),
            category.copy(longGoal = true).balanceGoalProgress())
        assertEquals(BalanceGoalProgress(BudgetProgressState.GOAL_IN_PROGRESS, 0f),
            category.copy(assigned = -1).balanceGoalProgress())
        assertEquals(BalanceGoalProgress(BudgetProgressState.GOAL_REACHED),
            category.copy(assigned = 100).balanceGoalProgress())
        assertEquals(BalanceGoalProgress(BudgetProgressState.GOAL_OVERFUNDED),
            category.copy(assigned = 101).balanceGoalProgress())
        assertEquals(null, category.copy(availableCents = -1).balanceGoalProgress())
        assertEquals(null, category.copy(isIncome = true).balanceGoalProgress())
        assertEquals(null, category.copy(goalCents = null).balanceGoalProgress())
    }

    private fun category(balanceCents: Long, target: BudgetTarget?, goalCents: Long? = null) = BudgetCategory(
        name = "Holiday", assigned = 0, spent = 0,
        actualAssignedCents = 0, spentCents = 0, availableCents = balanceCents,
        target = target, goalCents = goalCents,
    )

    private val goal = BudgetTarget(BudgetTarget.Type.GOAL, amountCents = 20_000)

    @Test fun `no target shows no icon state`() {
        assertNull(category(5_000, target = null).targetFunding())
    }

    @Test fun `a goal moves from not started through partial to reached and overfunded`() {
        assertEquals(TargetFunding.NOT_STARTED, category(0, goal).targetFunding())
        assertEquals(TargetFunding.PARTIAL, category(5_000, goal).targetFunding())
        assertEquals(TargetFunding.PARTIAL, category(19_999, goal).targetFunding())
        assertEquals(TargetFunding.REACHED, category(20_000, goal).targetFunding())
        assertEquals(TargetFunding.OVERFUNDED, category(20_001, goal).targetFunding())
    }

    @Test fun `an overspent goal category keeps the plain icon`() {
        assertEquals(TargetFunding.PLAIN, category(-100, goal).targetFunding())
    }

    @Test fun `save by date icon follows this month's request while the bar follows the balance`() {
        val byDate = BudgetTarget(BudgetTarget.Type.BY_DATE, amountCents = 40_000, targetMonth = "2026-12")
        val category = BudgetCategory(
            name = "Holiday", assigned = 0, spent = 0, actualAssignedCents = 5_000, spentCents = 0,
            availableCents = 10_000, target = byDate, goalCents = 10_000,
        )
        assertEquals(TargetFunding.PARTIAL, category.targetFunding())
        assertEquals(TargetFunding.REACHED, category.copy(goalCents = 5_000).targetFunding())
        assertEquals(0.25f, category.progressFraction())
    }

    @Test fun `monthly contribution targets keep the plain icon`() {
        val fixed = BudgetTarget(BudgetTarget.Type.FIXED, amountCents = 5_000)
        assertEquals(TargetFunding.PLAIN, category(0, fixed).targetFunding())
        assertEquals(TargetFunding.PLAIN, category(5_000, fixed).targetFunding())
    }

    @Test fun `a synced monthly goal shows completion before the automation type`() {
        val fixed = BudgetTarget(BudgetTarget.Type.FIXED, amountCents = 5_000)
        val monthly = BudgetCategory("Rent", assigned = 50, spent = 25, target = fixed, goalCents = 5_000)
        assertEquals(TargetFunding.REACHED, monthly.targetFunding())
        assertEquals(TargetFunding.OVERFUNDED, monthly.copy(assigned = 60).targetFunding())
        assertEquals(TargetFunding.PLAIN, monthly.copy(assigned = 40).targetFunding())
        assertNull(monthly.copy(isIncome = true).targetFunding())
    }

    @Test fun `the icon state agrees with the progress bar state`() {
        listOf(0L, 5_000L, 20_000L, 25_000L).forEach { balance ->
            val c = category(balance, goal)
            val expected = when (c.progressBarState()) {
                BudgetProgressState.GOAL_REACHED -> TargetFunding.REACHED
                BudgetProgressState.GOAL_OVERFUNDED -> TargetFunding.OVERFUNDED
                else -> if (c.progressFraction() > 0f) TargetFunding.PARTIAL else TargetFunding.NOT_STARTED
            }
            assertEquals(expected, c.targetFunding())
        }
    }
}
