package com.azimulkabir.actua.ui.budget

import com.azimulkabir.actua.model.BudgetCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BudgetCategorySwipeTest {
    private val spending = BudgetCategory(name = "Food", assigned = 100, spent = 40)
    private val overspent = BudgetCategory(name = "Food", assigned = 100, spent = 140)
    private val empty = BudgetCategory(name = "Food", assigned = 100, spent = 100)
    private val income = BudgetCategory(name = "Pay", assigned = 0, spent = 0, actualAvailable = 500, isIncome = true)

    @Test
    fun `moving money needs a balance or overspending`() {
        assertTrue(budgetSwipeApplies(BudgetSwipeAction.MOVE_MONEY, spending))
        assertTrue(budgetSwipeApplies(BudgetSwipeAction.MOVE_MONEY, overspent))
        assertFalse(budgetSwipeApplies(BudgetSwipeAction.MOVE_MONEY, empty))
    }

    @Test
    fun `adding and viewing transactions work on an empty category`() {
        assertTrue(budgetSwipeApplies(BudgetSwipeAction.ADD_TRANSACTION, empty))
        assertTrue(budgetSwipeApplies(BudgetSwipeAction.VIEW_TRANSACTIONS, empty))
    }

    @Test
    fun `income categories and None never swipe`() {
        BudgetSwipeAction.entries.forEach { assertFalse(budgetSwipeApplies(it, income)) }
        assertFalse(budgetSwipeApplies(BudgetSwipeAction.NONE, spending))
    }

    @Test
    fun `stored keys round trip and unknown keys fall back`() {
        BudgetSwipeAction.entries.forEach {
            assertEquals(it, BudgetSwipeAction.fromKey(it.key, BudgetSwipeAction.NONE))
        }
        assertEquals(DefaultBudgetSwipeRight, BudgetSwipeAction.fromKey("other", DefaultBudgetSwipeRight))
        assertEquals(DefaultBudgetSwipeLeft, BudgetSwipeAction.fromKey(null, DefaultBudgetSwipeLeft))
    }
}
