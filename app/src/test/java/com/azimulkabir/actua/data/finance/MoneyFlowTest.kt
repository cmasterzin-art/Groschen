package com.azimulkabir.actua.data.finance

import com.azimulkabir.actua.data.bank.institution.OperationKind
import com.azimulkabir.actua.model.Account
import com.azimulkabir.actua.model.SplitLine
import com.azimulkabir.actua.model.Transaction
import com.azimulkabir.actua.model.Type
import com.azimulkabir.actua.ui.accounts.AccountMonthlySummaryCalculator
import com.azimulkabir.actua.ui.budget.TrackingMonth
import com.azimulkabir.actua.ui.home.GroschenHomeFigures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** An invented month with the mix a real Mercado Pago connection showed: mostly uncategorized, full of cofrinho moves. */
class MoneyFlowTest {
    private var next = 0
    private fun row(cents: Long, kind: OperationKind? = null, income: Boolean? = null, date: String = "20261210", change: Transaction.() -> Transaction = { this }) =
        Transaction("t${next++}", date, "Pessoa", if (income == null) "Uncategorized" else "Categoria", "Conta", 0, true, amountCents = cents,
            categoryIsIncome = income, bankKind = kind, accountId = "conta").change()

    private val month = listOf(
        row(300_000, OperationKind.PIX_IN, income = true), row(-45_000, OperationKind.PIX_OUT, income = false), row(5_000, OperationKind.REFUND, income = false),
        row(20_000, OperationKind.PIX_IN), row(-70_000, OperationKind.PIX_OUT), row(-3_000, OperationKind.DEBIT_PURCHASE),
        row(-100_000, OperationKind.APPLICATION), row(60_000, OperationKind.REDEMPTION), row(-4_000) { copy(isCofrinhoStatement = true) },
        row(3, OperationKind.YIELD), row(25_000, OperationKind.OWN_TRANSFER), row(-25_000, OperationKind.OWN_TRANSFER),
        row(-8_000) { copy(type = Type.TRANSFER, transferAccountId = "cartao") },
        row(-500, OperationKind.FEE), row(1_000, OperationKind.REFUND), row(90_000, OperationKind.LOAN), row(-10_000, OperationKind.LOAN),
        row(500_000, income = true) { copy(startingBalance = true) }, row(-1_000) { copy(accountOffBudget = true) }, row(-9_999) { copy(isUpcoming = true) },
    )

    @Test fun everyMovementHasOneNatureAndThePartsAddUp() {
        val money = MoneySummary.of(month)
        assertEquals(300_003L, money.incomeCents)
        assertEquals(45_000L - 5_000 + 500 - 1_000, money.expenseCents)
        assertEquals(MoneyFlow(20_000, 73_000, 3), money.pending)
        assertEquals(44_000L, money.savedCents)
        assertEquals(80_000L, money.loansCents)
        assertEquals(-8_000L, money.transfersCents)
        val counted = month.filterNot { it.startingBalance || it.accountOffBudget || it.isUpcoming }
        assertEquals(counted.sumOf { it.amountCents }, money.cashFlowCents)
        assertEquals(money.cashFlowCents, money.resultCents + money.pending.netCents + money.loansCents + money.transfersCents - money.savedCents)
        assertEquals(month.size - 1, money.flows.values.sumOf { it.count })
    }

    @Test fun homeAccountsAndBudgetTellTheSameMonth() {
        val today = LocalDate.of(2026, 12, 22)
        val home = GroschenHomeFigures.from(listOf(Account("Conta", 0, "checking", id = "conta")), month, emptyList(), emptyList(), today)
        val accounts = AccountMonthlySummaryCalculator.calculate(month)
        val budget = TrackingMonth.of(emptyList(), month, YearMonth.of(2026, 12), today)
        assertEquals(home.money, budget.money)
        assertEquals(home.monthIncomeCents to home.monthExpenseCents, accounts.incomeCents to accounts.expenseCents)
        assertEquals(home.money.pending, accounts.pending)
    }

    @Test fun theUsersCategoryWinsOverTheBank() {
        assertEquals(MoneyNature.EXPENSE, row(-100, OperationKind.APPLICATION, income = false).moneyNature)
        assertEquals(MoneyNature.INCOME, row(100, OperationKind.OWN_TRANSFER, income = true).moneyNature)
        assertEquals(MoneyNature.PENDING, row(-100, OperationKind.CARD_PAYMENT).moneyNature)
        assertEquals(MoneyNature.PENDING, row(100).moneyNature)
    }

    @Test fun splitLinesAreCountedAndTheParentIsNot() {
        val split = row(-10_000) { copy(splits = listOf(SplitLine("Mercado", 7_000, categoryIsIncome = false), SplitLine(amountCents = 4_000), SplitLine("Outras", 1_000, isOpposite = true, categoryIsIncome = true))) }
        val money = MoneySummary.of(listOf(split))
        assertEquals(listOf(1_000L, 7_000L, -4_000L), listOf(money.incomeCents, money.expenseCents, money.pending.netCents))
        assertEquals(-10_000L, money.cashFlowCents)
    }

    @Test fun reportsLeaveOutOnlyUncategorizedMoves() {
        assertTrue(MoneyClassifier.onlyMoved(null, OperationKind.REDEMPTION))
        assertFalse(MoneyClassifier.onlyMoved("reservas", OperationKind.REDEMPTION))
        assertFalse(MoneyClassifier.onlyMoved(null, OperationKind.YIELD))
        assertFalse(MoneyClassifier.onlyMoved(null, null))
    }
}
