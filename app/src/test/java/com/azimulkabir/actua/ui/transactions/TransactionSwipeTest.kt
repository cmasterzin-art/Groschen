package com.azimulkabir.actua.ui.transactions

import com.azimulkabir.actua.R
import com.azimulkabir.actua.model.SplitLine
import com.azimulkabir.actua.model.Transaction
import com.azimulkabir.actua.model.Type
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionSwipeTest {
    @Test
    fun `stored keys round trip through every action`() {
        TransactionSwipeAction.entries.forEach {
            assertEquals(it, TransactionSwipeAction.fromKey(it.key, TransactionSwipeAction.NONE))
        }
    }

    @Test
    fun `an unknown or missing key falls back to the default`() {
        assertEquals(DefaultSwipeLeftAction, TransactionSwipeAction.fromKey("archive", DefaultSwipeLeftAction))
        assertEquals(DefaultSwipeRightAction, TransactionSwipeAction.fromKey(null, DefaultSwipeRightAction))
    }

    @Test
    fun `defaults follow the issue`() {
        assertEquals(TransactionSwipeAction.EDIT, DefaultSwipeRightAction)
        assertEquals(TransactionSwipeAction.DELETE, DefaultSwipeLeftAction)
    }

    @Test
    fun `upcoming rows and selection mode do not swipe`() {
        assertTrue(isSwipeable(transaction(), selectionMode = false))
        assertFalse(isSwipeable(transaction(), selectionMode = true))
        assertFalse(isSwipeable(transaction(upcoming = true), selectionMode = false))
    }

    @Test
    fun `the cleared toggle names the state it moves to`() {
        assertEquals(
            R.string.transactions_mark_cleared,
            swipeActionLabelRes(TransactionSwipeAction.TOGGLE_CLEARED, transaction(cleared = false)),
        )
        assertEquals(
            R.string.transactions_mark_uncleared,
            swipeActionLabelRes(TransactionSwipeAction.TOGGLE_CLEARED, transaction(cleared = true)),
        )
        assertEquals(R.string.action_delete, swipeActionLabelRes(TransactionSwipeAction.DELETE, transaction()))
    }

    @Test
    fun `categorize picks a category directly only where one category applies`() {
        assertTrue(swipeCategorizesDirectly(transaction()))
        assertFalse(swipeCategorizesDirectly(transaction().copy(splits = listOf(SplitLine("Food", -500), SplitLine("Home", -500)))))
        assertFalse(swipeCategorizesDirectly(transaction().copy(type = Type.TRANSFER, transferAccount = "Savings")))
        assertFalse(swipeCategorizesDirectly(transaction().copy(accountOffBudget = true)))
        assertEquals(R.string.transactions_categorize, swipeActionLabelRes(TransactionSwipeAction.CATEGORIZE, transaction()))
    }

    private fun transaction(cleared: Boolean = false, upcoming: Boolean = false) = Transaction(
        id = "transaction-id",
        date = "20260831",
        payee = "Store",
        category = "Groceries",
        account = "Checking",
        amount = -10,
        cleared = cleared,
        isUpcoming = upcoming,
    )
}
