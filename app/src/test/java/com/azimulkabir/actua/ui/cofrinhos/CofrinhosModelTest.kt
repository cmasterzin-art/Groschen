package com.azimulkabir.actua.ui.cofrinhos

import com.azimulkabir.actua.model.Account
import com.azimulkabir.actua.model.Transaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

/** Synthetic accounts: "cofre" is a listed cofrinho, "mp" a Pluggy checking account. */
class CofrinhosModelTest {
    private val december = YearMonth.of(2026, 12)
    private val cofre = Account(name = "Cofrinho Viagem", balance = 0, type = "Savings", id = "cofre", balanceCents = 115_120, isCofrinho = true)
    private val mp = Account(name = "Mercado Pago", balance = 0, type = "Checking", id = "mp", balanceCents = 50_000, bankSyncSource = "pluggyai")

    private fun tx(id: String, account: String, date: String, cents: Long, isYield: Boolean = false, start: Boolean = false, statement: Boolean = false) =
        Transaction(
            id = id, date = date, payee = "", category = "", account = account, amount = 0, cleared = true, amountCents = cents,
            accountId = account, isYield = isYield, startingBalance = start, isCofrinhoStatement = statement,
        )

    private val month = listOf(
        tx("s", "cofre", "20261201", 100_000, start = true),
        tx("a", "cofre", "20261202", 20_000),
        tx("b", "cofre", "20261205", -5_000),
        tx("c", "cofre", "20261210", 120, isYield = true),
        tx("m1", "mp", "20261203", -30_000, statement = true),
        tx("m2", "mp", "20261204", -10_000, statement = true),
        tx("m3", "mp", "20261206", 5_000, statement = true),
        tx("x", "mp", "20261207", -9_999),
    )
    private val statementRows = month.filter { it.isCofrinhoStatement }.sortedByDescending { it.date } +
        tx("old", "mp", "20261002", -100_000, statement = true)

    @Test fun listedCardSplitsInOutAndYield() {
        val listed = cofrinhosScreenModel(listOf(cofre, mp), month, statementRows, december).listed.single()
        assertEquals(ListedCofrinho(cofre, inCents = 20_000, outCents = 5_000, yieldCents = 120), listed)
    }

    @Test fun statementCardSumsSavedAndWithdrawn() {
        val card = cofrinhosScreenModel(listOf(cofre, mp), month, statementRows, december).statement.single()
        assertEquals("mp", card.accountId)
        assertEquals("Mercado Pago", card.accountName)
        assertEquals(40_000L, card.savedCents)
        assertEquals(5_000L, card.withdrawnCents)
    }

    @Test fun netSinceCoversAllImportedRows() {
        val card = cofrinhosScreenModel(listOf(cofre, mp), month, statementRows, december).statement.single()
        assertEquals(135_000L, card.netSinceCents)
        assertEquals("20261002", card.sinceDate)
        assertEquals(listOf("m3", "m2", "m1", "old"), card.rows.map { it.id })
    }

    @Test fun noCofrinhosIsEmptyModel() {
        val model = cofrinhosScreenModel(listOf(mp), listOf(tx("x", "mp", "20261207", -9_999)), emptyList(), december)
        assertTrue(model.listed.isEmpty() && model.statement.isEmpty())
    }
}
