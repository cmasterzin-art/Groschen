package com.azimulkabir.actua.ui.home

import com.azimulkabir.actua.model.Account
import com.azimulkabir.actua.model.Transaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.YearMonth

class CofrinhosSummaryTest {
    private val december = YearMonth.of(2026, 12)

    private fun account(id: String, cents: Long, cofrinho: Boolean = true, closed: Boolean = false) = Account(
        name = id, balance = 0, type = "checking", balanceCents = cents, id = id, closed = closed, isCofrinho = cofrinho,
    )

    private fun tx(id: String, accountId: String, date: String, cents: Long, isYield: Boolean = false, statement: Boolean = false) = Transaction(
        id = id, date = date, payee = "", category = "", account = accountId, amount = 0, cleared = true,
        amountCents = cents, accountId = accountId, isYield = isYield, isCofrinhoStatement = statement,
    )

    /** Only statement-recognized movements: the block shows what was saved, without a total. */
    @Test fun statementOnlyShowsSummaryWithoutTotal() {
        val summary = cofrinhosSummary(
            listOf(account("mp", 50_000, cofrinho = false)),
            listOf(tx("m1", "mp", "20261203", -30_000, statement = true), tx("m2", "mp", "20261206", 5_000, statement = true)),
            december,
        )
        assertEquals(CofrinhosSummary(totalCents = null, inCents = 30_000, outCents = 5_000, yieldCents = 0), summary)
    }

    /** When the bank lists cofrinhos, their own rows count; an unpaired statement row is not counted again. */
    @Test fun statementRowsIgnoredWhenBankListsCofrinhos() {
        val summary = cofrinhosSummary(
            listOf(account("cofre", 50_000), account("mp", 9_999, cofrinho = false)),
            listOf(tx("a", "cofre", "20261203", 30_000), tx("m", "mp", "20261203", -30_000, statement = true)),
            december,
        )
        assertEquals(CofrinhosSummary(totalCents = 50_000, inCents = 30_000, outCents = 0, yieldCents = 0), summary)
    }

    @Test fun noCofrinhoIsNull() = assertNull(cofrinhosSummary(listOf(account("conta", 500, cofrinho = false)), emptyList(), december))

    @Test fun splitsInOutAndYield() {
        val summary = cofrinhosSummary(
            listOf(account("cofre", 150_000), account("cofre2", 50_000), account("conta", 9_999, cofrinho = false)),
            listOf(
                tx("a", "cofre", "20261202", 20_000),
                tx("b", "cofre", "20261210", -5_000),
                tx("c", "cofre2", "20261215", 120, isYield = true),
                tx("d", "conta", "20261205", -20_000),
            ),
            december,
        )
        assertEquals(CofrinhosSummary(totalCents = 200_000, inCents = 20_000, outCents = 5_000, yieldCents = 120), summary)
    }

    @Test fun otherMonthsIgnored() {
        val summary = cofrinhosSummary(listOf(account("cofre", 1_000)), listOf(tx("a", "cofre", "20261130", 700)), december)
        assertEquals(CofrinhosSummary(1_000, 0, 0, 0), summary)
    }

    @Test fun closedCofrinhoLeftOut() = assertNull(cofrinhosSummary(listOf(account("cofre", 1_000, closed = true)), emptyList(), december))

    @Test fun dashedDatesCount() {
        val summary = cofrinhosSummary(listOf(account("cofre", 0)), listOf(tx("a", "cofre", "2026-12-01", 300)), december)
        assertEquals(300L, summary?.inCents)
    }

    @Test fun startingBalanceIsNotMoneyIn() {
        val opening = tx("o", "cofre", "20261201", 90_000).copy(startingBalance = true)
        assertEquals(CofrinhosSummary(90_000, 0, 0, 0), cofrinhosSummary(listOf(account("cofre", 90_000)), listOf(opening), december))
    }
}
