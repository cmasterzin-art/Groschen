package com.azimulkabir.actua.ui.home

import com.azimulkabir.actua.data.finance.MoneyFlow
import com.azimulkabir.actua.data.schedules.DayDate
import com.azimulkabir.actua.model.Account
import com.azimulkabir.actua.model.BudgetCategory
import com.azimulkabir.actua.model.BudgetGroup
import com.azimulkabir.actua.model.CreditCardConfig
import com.azimulkabir.actua.model.CreditCardCycle
import com.azimulkabir.actua.model.CreditCardStatus
import com.azimulkabir.actua.model.SplitLine
import com.azimulkabir.actua.model.Transaction
import com.azimulkabir.actua.model.Type
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GroschenHomeFiguresTest {
    private val today = LocalDate.of(2026, 12, 16)

    private val checking = Account(name = "Corrente", balance = 0, type = "checking", balanceCents = 100_000, id = "corrente")
    private val savings = Account(name = "Poupança", balance = 0, type = "savings", offBudget = true, balanceCents = 50_000, id = "poupanca")
    private val closed = Account(name = "Antiga", balance = 0, type = "checking", closed = true, balanceCents = 999, id = "antiga")
    private val card = Account(name = "Cartão", balance = 0, type = "credit", balanceCents = -30_000, id = "cartao")
    private val accounts = listOf(checking, savings, closed, card)

    private fun cardStatus(
        balanceCents: Long = -30_000,
        dues: List<CreditCardCycle.StatementDue>? = null,
        closed: Boolean = false,
    ) = CreditCardStatus(
        accountId = "cartao", accountName = "Cartão", balanceCents = balanceCents,
        config = CreditCardConfig(statementDay = 5, dueOffsetDays = 10),
        cycleSpendCents = 0, availableCreditCents = null, closed = closed, statementDues = dues,
    )

    private fun tx(
        id: String,
        amountCents: Long,
        date: String = "2026-12-10",
        accountId: String = "corrente",
        categoryIsIncome: Boolean? = false,
        category: String = "Mercado",
        type: Type? = null,
        transferAccountId: String? = null,
        splits: List<SplitLine> = emptyList(),
        startingBalance: Boolean = false,
    ) = Transaction(
        id = id, date = date, payee = "", category = category, account = accountId, amount = 0, cleared = false,
        amountCents = amountCents,
        type = type ?: if (amountCents >= 0) Type.INCOME else Type.EXPENSE,
        transferAccount = transferAccountId, transferAccountId = transferAccountId,
        splits = splits, categoryIsIncome = categoryIsIncome, accountId = accountId,
        startingBalance = startingBalance,
    )

    private fun figures(
        transactions: List<Transaction> = emptyList(),
        cards: List<CreditCardStatus> = listOf(cardStatus()),
        groups: List<BudgetGroup> = emptyList(),
    ) = GroschenHomeFigures.from(accounts, transactions, cards, groups, today)

    @Test fun overallBalanceSumsOpenNonCardAccounts() {
        assertEquals(150_000L, figures().overallBalanceCents)
    }

    @Test fun accountsExcludeCardsAndClosed() {
        assertEquals(listOf("corrente", "poupanca"), figures().accounts.map { it.id })
    }

    @Test fun transfersNeverCount() {
        val toSavings = tx("t1", -20_000, type = Type.TRANSFER, transferAccountId = "poupanca", categoryIsIncome = null, category = "")
        val intoSavings = tx("t1b", 20_000, accountId = "poupanca", type = Type.TRANSFER, transferAccountId = "corrente", categoryIsIncome = null, category = "")
        val payCard = tx("t2", -30_000, type = Type.TRANSFER, transferAccountId = "cartao", categoryIsIncome = null, category = "")
        val cardSide = tx("t2b", 30_000, accountId = "cartao", type = Type.TRANSFER, transferAccountId = "corrente", categoryIsIncome = null, category = "")
        val result = figures(listOf(toSavings, intoSavings, payCard, cardSide))
        assertEquals(0L, result.monthIncomeCents)
        assertEquals(0L, result.monthExpenseCents)
    }

    @Test fun cardPurchaseCountsOnPurchaseDate() {
        val purchase = tx("c1", -5_000, date = "2026-12-10", accountId = "cartao")
        val lastMonth = tx("c0", -7_000, date = "2026-11-28", accountId = "cartao")
        val result = figures(listOf(purchase, lastMonth))
        assertEquals(5_000L, result.monthExpenseCents)
        assertEquals(0L, result.monthIncomeCents)
    }

    @Test fun uncategorizedWaitsApart() {
        val inflow = tx("u1", 3_000, categoryIsIncome = null, category = "")
        val outflow = tx("u2", -1_000, categoryIsIncome = null, category = "")
        val result = figures(listOf(inflow, outflow))
        assertEquals(0L, result.monthIncomeCents)
        assertEquals(0L, result.monthExpenseCents)
        assertEquals(MoneyFlow(3_000, 1_000, 2), result.money.pending)
    }

    // Split lines as ActuaRepository builds them: absolute amounts, direction in isOpposite (relative to the parent).
    @Test fun splitsUseEachLine() {
        val split = tx(
            "s1", 2_000, categoryIsIncome = null, category = "",
            splits = listOf(
                SplitLine(category = "Salário", amountCents = 10_000, categoryIsIncome = true),
                SplitLine(category = "Mercado", amountCents = 8_000, isOpposite = true, categoryIsIncome = false),
            ),
        )
        val result = figures(listOf(split))
        assertEquals(10_000L, result.monthIncomeCents)
        assertEquals(8_000L, result.monthExpenseCents)
    }

    @Test fun splitPurchaseKeepsItsUncategorizedLineApart() {
        val purchase = tx(
            "s2", -10_000, categoryIsIncome = null, category = "",
            splits = listOf(
                SplitLine(category = "Mercado", amountCents = 6_000, categoryIsIncome = false),
                SplitLine(category = "", amountCents = 4_000, categoryIsIncome = null),
            ),
        )
        val result = figures(listOf(purchase))
        assertEquals(0L, result.monthIncomeCents)
        assertEquals(6_000L, result.monthExpenseCents)
        assertEquals(MoneyFlow(0, 4_000, 1), result.money.pending)
    }

    @Test fun openingBalancesAreNeitherIncomeNorExpense() {
        val opening = tx("o1", 500_000, categoryIsIncome = true, category = "Starting Balances", startingBalance = true)
        val cardOpening = tx("o2", -80_000, categoryIsIncome = null, category = "", startingBalance = true)
        val result = figures(listOf(opening, cardOpening))
        assertEquals(0L, result.monthIncomeCents)
        assertEquals(0L, result.monthExpenseCents)
    }

    @Test fun cardsShowOpenStatementAndDue() {
        val paid = CreditCardCycle.StatementDue(statementBalance = 12_000, paymentsSince = 12_000, remainingDue = 0, dueDate = DayDate(2026, 11, 15))
        val open = CreditCardCycle.StatementDue(statementBalance = 25_000, paymentsSince = 5_000, remainingDue = 20_000, dueDate = DayDate(2026, 12, 15))
        val withDues = figures(cards = listOf(cardStatus(dues = listOf(paid, open)))).cards.single()
        assertEquals(CardSummary("cartao", "Cartão", 20_000, DayDate(2026, 12, 15)), withDues)

        val withoutDues = figures(cards = listOf(cardStatus(balanceCents = -30_000, dues = null))).cards.single()
        val expectedDue = CreditCardCycle(statementDay = 5, dueOffsetDays = 10).upcomingDueDate(DayDate.from(today))
        assertEquals(CardSummary("cartao", "Cartão", 30_000, expectedDue), withoutDues)
    }

    @Test fun closedCardsAreLeftOut() {
        assertEquals(emptyList<CardSummary>(), figures(cards = listOf(cardStatus(closed = true))).cards)
    }

    @Test fun limitsOnlyCategoriesWithLimitSortedByUsage() {
        fun category(id: String, limit: Long, spent: Long, hidden: Boolean = false, income: Boolean = false) =
            BudgetCategory(name = id, assigned = 0, spent = 0, id = id, hidden = hidden, isIncome = income, spentCents = spent, actualAssignedCents = limit)
        val groups = listOf(
            BudgetGroup(
                "Despesas",
                listOf(
                    category("mercado", limit = 100_000, spent = 50_000),
                    category("lazer", limit = 20_000, spent = 18_000),
                    category("sem-limite", limit = 0, spent = 0),
                    category("oculta", limit = 10_000, spent = 9_000, hidden = true),
                ),
            ),
            BudgetGroup("Receitas", listOf(category("salario", limit = 500_000, spent = 0, income = true)), isIncome = true),
        )
        val limits = figures(groups = groups).limits
        assertEquals(listOf("lazer", "mercado"), limits.map { it.categoryId })
        assertEquals(0.9f, limits.first().fraction, 0.0001f)
        assertEquals(LimitUsage("mercado", "mercado", 50_000, 100_000), limits[1])
    }

    @Test fun zeroLimitWithSpendingSortsFirst() {
        fun category(id: String, limit: Long, spent: Long) =
            BudgetCategory(name = id, assigned = 0, spent = 0, id = id, spentCents = spent, actualAssignedCents = limit)
        val groups = listOf(
            BudgetGroup("Despesas", listOf(category("estourada", 30_000, 45_000), category("sem-limite", 0, 1_500))),
        )
        val limits = figures(groups = groups).limits
        assertEquals(listOf("sem-limite", "estourada"), limits.map { it.categoryId })
        assertEquals(Float.POSITIVE_INFINITY, limits.first().fraction)
        assertEquals(0f, LimitUsage("x", "x", 0, 0).fraction)
    }

    @Test fun upcomingRowsAreNotIncomeOrExpense() {
        val upcoming = tx("p1", -4_000).copy(isUpcoming = true)
        assertEquals(0L, figures(listOf(upcoming)).monthExpenseCents)
        assertNull(figures(cards = emptyList()).cards.firstOrNull())
    }
}
