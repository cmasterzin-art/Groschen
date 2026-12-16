package com.azimulkabir.actua.ui.budget

import com.azimulkabir.actua.model.BudgetProgressState
import org.junit.Assert.assertEquals
import org.junit.Test

class BalancePillToneTest {
    @Test
    fun `nonzero balances are tinted and negative balances always use overspent`() {
        BudgetProgressState.entries.forEach { status ->
            assertEquals(BalancePillTone.ALERT, balancePillTone(18_475L, status))
            assertEquals(BalancePillTone.ALERT, balancePillTone(-3_000L, status))
            assertEquals(BudgetProgressState.OVERSPENT, balancePillStatus(-3_000L, status))
        }
    }

    @Test
    fun `nonnegative balances retain the category status`() {
        BudgetProgressState.entries.forEach { status ->
            assertEquals(status, balancePillStatus(18_475L, status))
            assertEquals(status, balancePillStatus(0L, status))
        }
    }

    @Test
    fun `ordinary zero balances are neutral and an unfunded goal stays visible`() {
        assertEquals(BalancePillTone.NEUTRAL, balancePillTone(0L, BudgetProgressState.SPENT))
        assertEquals(BalancePillTone.NEUTRAL, balancePillTone(0L, BudgetProgressState.FUNDED))
        assertEquals(BalancePillTone.EMPTY, balancePillTone(0L, BudgetProgressState.UNASSIGNED))
        assertEquals(BalancePillTone.ALERT, balancePillTone(0L, BudgetProgressState.GOAL_IN_PROGRESS))
    }
}
