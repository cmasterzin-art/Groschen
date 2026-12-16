package com.azimulkabir.actua.data.budget

import com.azimulkabir.actua.data.budget.model.ActualAccount
import com.azimulkabir.actua.data.budget.model.ActualAccountType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class AccountSortTest {
    private fun account(id: String, name: String, order: Double, balance: Long = 0, offBudget: Boolean = false) =
        ActualAccount(id, name, ActualAccountType.CHECKING, offBudget = offBudget, closed = false, sortOrder = order, balanceCents = balance)

    private fun applied(rows: List<ActualAccount>, plan: Map<String, Double>) =
        rows.map { it.copy(sortOrder = plan[it.id] ?: it.sortOrder) }.sortedWith(compareBy({ it.sortOrder }, { it.id })).map { it.id }

    @Test fun sortsByNameIgnoringCase() {
        val rows = listOf(account("1", "savings", 1.0), account("2", "Cash", 2.0), account("3", "brokerage", 3.0))
        assertEquals(listOf("3", "2", "1"), AccountSort.sorted(rows, AccountSort.Key.NAME, Locale.ENGLISH).map { it.id })
    }

    @Test fun sortsByBalanceHighestFirstThenByName() {
        val rows = listOf(
            account("1", "Loan", 1.0, balance = -50_000),
            account("2", "Savings", 2.0, balance = 120_000),
            account("3", "Wallet", 3.0, balance = 120_000),
            account("4", "Brokerage", 4.0, balance = 120_000),
        )
        assertEquals(listOf("4", "2", "3", "1"), AccountSort.sorted(rows, AccountSort.Key.BALANCE, Locale.ENGLISH).map { it.id })
    }

    @Test fun sortedAccountsTakeTheSlotsTheyHeldAndOthersStayPut() {
        // On budget accounts c and a are interleaved with an off budget account in the global order.
        val rows = listOf(
            account("c", "Charlie", 16_384.0),
            account("x", "Off budget", 32_768.0, offBudget = true),
            account("a", "Alpha", 49_152.0),
            account("b", "Bravo", 65_536.0),
        )
        val plan = AccountSort.plan(rows, listOf("a", "b", "c"))
        assertEquals(listOf("a", "x", "b", "c"), applied(rows, plan))
        assertTrue("the off budget account keeps its sort order", "x" !in plan)
    }

    @Test fun alreadyOrderedWritesNothing() {
        val rows = listOf(account("a", "Alpha", 16_384.0), account("b", "Bravo", 32_768.0), account("c", "Charlie", 49_152.0))
        assertEquals(emptyMap<String, Double>(), AccountSort.plan(rows, listOf("a", "b", "c")))
    }

    @Test fun onlyAccountsThatMoveAreWritten() {
        val rows = listOf(account("a", "Alpha", 16_384.0), account("c", "Charlie", 32_768.0), account("b", "Bravo", 49_152.0))
        val plan = AccountSort.plan(rows, listOf("a", "b", "c"))
        assertEquals(1, plan.size)
        assertEquals(listOf("a", "b", "c"), applied(rows, plan))
    }

    @Test fun crampedSortOrdersAreShoved() {
        val rows = listOf(account("b", "Bravo", 1.0), account("a", "Alpha", 2.0), account("c", "Charlie", 3.0), account("d", "Delta", 4.0))
        val plan = AccountSort.plan(rows, listOf("d", "c", "b", "a"))
        assertEquals(listOf("d", "c", "b", "a"), applied(rows, plan))
    }

    @Test fun undoRestoresThePreviousOrder() {
        val rows = listOf(
            account("c", "Charlie", 16_384.0),
            account("x", "Other", 32_768.0),
            account("a", "Alpha", 49_152.0),
            account("b", "Bravo", 65_536.0),
        )
        val sorted = rows.map { it.copy(sortOrder = AccountSort.plan(rows, listOf("a", "b", "c"))[it.id] ?: it.sortOrder) }
        val undo = AccountSort.plan(sorted, listOf("c", "a", "b"))
        assertEquals(listOf("c", "x", "a", "b"), applied(sorted, undo))
    }

    @Test fun unknownAndSingleIdsAreIgnored() {
        val rows = listOf(account("a", "Alpha", 16_384.0), account("b", "Bravo", 32_768.0))
        assertEquals(emptyMap<String, Double>(), AccountSort.plan(rows, listOf("b", "missing")))
    }
}
