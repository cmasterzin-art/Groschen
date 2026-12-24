package com.azimulkabir.actua.ui.budget

import com.azimulkabir.actua.model.BudgetCategory
import com.azimulkabir.actua.model.BudgetGroup
import com.azimulkabir.actua.model.SplitLine
import com.azimulkabir.actua.model.Transaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class TrackingMonthTest {
    private fun category(id: String, limit: Long, spent: Long, income: Boolean = false, hidden: Boolean = false) =
        BudgetCategory(name = id, assigned = 0, spent = 0, id = id, spentCents = spent, actualAssignedCents = limit, isIncome = income, hidden = hidden)

    private val groups = listOf(
        BudgetGroup("Despesas", listOf(category("mercado", 100_000, 50_000), category("lazer", 10_000, 15_000), category("compras", 0, 80_000), category("saude", 0, 0), category("velha", 0, 900, hidden = true))),
        BudgetGroup("Receitas", listOf(category("salario", 0, -300_000, income = true)), isIncome = true),
    )

    private fun tx(id: String, date: String, cents: Long, category: String, income: Boolean = false) =
        Transaction(id, date, "", category, "Conta", 0, true, amountCents = cents, categoryIsIncome = income, categoryId = category)

    @Test fun limitsAreOptionalAndBrokenOnesComeFirst() {
        val month = TrackingMonth.of(groups, emptyList(), YearMonth.of(2026, 12), LocalDate.of(2026, 12, 22))
        assertEquals(listOf("lazer", "compras", "mercado"), month.categories.map { it.category.id })
        assertEquals(listOf(150, null, 50), month.categories.map { it.percent })
        assertEquals(listOf(-5_000L, null, 50_000L), month.categories.map { it.remainingCents })
        assertEquals(listOf("lazer"), month.exceeded.map { it.category.id })
        assertEquals(110_000L to 65_000L, month.limitCents to month.spentInLimitsCents)
        assertEquals(listOf("saude"), month.quiet.map { it.category.id })
    }

    @Test fun aMonthUnderWayIsComparedThroughTheSameDay() {
        val rows = listOf(
            tx("a", "20261110", -4_000, "mercado"), tx("b", "2026-11-28", -9_000, "mercado"), tx("s", "20261101", 100_000, "salario", income = true),
            tx("p", "20261105", -5_000, "").copy(categoryId = null, splits = listOf(SplitLine("lazer", 6_000, categoryId = "lazer", categoryIsIncome = false), SplitLine("mercado", 1_000, isOpposite = true, categoryId = "mercado", categoryIsIncome = false))),
        )
        val now = TrackingMonth.of(groups, rows, YearMonth.of(2026, 12), LocalDate.of(2026, 12, 22))
        assertEquals(LocalDate.of(2026, 11, 22), now.comparedThrough)
        assertEquals(mapOf("lazer" to 6_000L, "compras" to 0L, "mercado" to 3_000L), now.categories.associate { it.category.id to it.previousCents })
        assertEquals(100_000L, now.income.single().previousCents)
        assertEquals(9_000L, now.previous.expenseCents)
        val past = TrackingMonth.of(groups, rows, YearMonth.of(2026, 12), LocalDate.of(2027, 1, 3))
        assertNull(past.comparedThrough)
        assertEquals(18_000L, past.previous.expenseCents)
        assertEquals(LocalDate.of(2026, 2, 28), TrackingMonth.of(groups, rows, YearMonth.of(2026, 3), LocalDate.of(2026, 3, 31)).comparedThrough)
    }

    @Test fun changeNeedsSomethingToCompareWith() {
        assertNull(change(100, 0))
        assertEquals(-50, change(50, 100))
        assertEquals(999, change(1_000_000, 1))
    }

    @Test fun previousCategoryTotalsExcludeStartingBalanceAndOffBudget() {
        val rows = listOf(
            tx("a", "20261110", -4_000, "mercado"),
            tx("open", "20261101", 50_000, "salario", income = true).copy(startingBalance = true),
            tx("off", "20261112", -9_000, "mercado").copy(accountOffBudget = true),
        )
        val month = TrackingMonth.of(groups, rows, YearMonth.of(2026, 12), LocalDate.of(2026, 12, 22))
        assertEquals(4_000L, month.categories.first { it.category.id == "mercado" }.previousCents)
        assertEquals(0L, month.income.single().previousCents)
    }
}
