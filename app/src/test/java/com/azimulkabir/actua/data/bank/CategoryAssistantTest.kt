package com.azimulkabir.actua.data.bank

import com.azimulkabir.actua.data.bank.institution.OperationKind
import com.azimulkabir.actua.data.budget.BrazilianCategories
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CategoryAssistantTest {
    private val categories = BrazilianCategories.EXPENSES.map { AssistantCategory(it, it, false) } + BrazilianCategories.INCOME.map { AssistantCategory(it, it, true) }
    private var next = 0
    private fun row(cents: Long, party: String = "Loja", key: String? = party, bank: String? = null, kind: OperationKind? = null, rule: String? = null) =
        AssistantRow("r${next++}", 20261210, cents, party, key, bank?.let { BankCategory(BankCategories.nameKey(it), it) }, kind, rule)

    private fun propose(row: AssistantRow, map: Map<String, String> = emptyMap(), learned: List<LearnedRow> = emptyList()) =
        CategoryAssistant.propose(listOf(row), categories, map, learned).single().let { it.categoryId to it.source }

    @Test fun rulesThenTheMapThenHabitsThenGuesses() {
        val map = mapOf(BankCategories.nameKey("Groceries") to "Compras")
        val habit = List(3) { LearnedRow("Loja", "Lazer", incoming = false) }
        assertEquals("Moradia" to ProposalSource.RULE, propose(row(-100, bank = "Groceries", rule = "Moradia"), map, habit))
        assertEquals("Compras" to ProposalSource.BANK_MAP, propose(row(-100, bank = "Groceries"), map, habit))
        assertEquals("Lazer" to ProposalSource.HISTORY, propose(row(-100, bank = "Groceries"), learned = habit))
        assertEquals("Mercado" to ProposalSource.HEURISTIC, propose(row(-100, bank = "Groceries")))
        assertEquals(null to null, propose(row(-100, bank = "Transfers")))
    }

    @Test fun habitsNeedRepetitionAgreementAndTheSameDirection() {
        assertNull(propose(row(-100), learned = listOf(LearnedRow("Loja", "Lazer", false))).first)
        assertNull(propose(row(-100), learned = listOf("Lazer", "Lazer", "Compras", "Compras").map { LearnedRow("Loja", it, false) }).first)
        assertNull(propose(row(100), learned = List(3) { LearnedRow("Loja", "Lazer", false) }).first)
        // A category that no longer exists teaches nothing.
        assertNull(propose(row(-100), learned = List(3) { LearnedRow("Loja", "apagada", false) }).first)
    }

    @Test fun guessesRespectTheDirection() {
        assertEquals("Rendimentos", propose(row(3, kind = OperationKind.YIELD)).first)
        assertEquals("Salário", propose(row(500_000, kind = OperationKind.SALARY)).first)
        assertEquals("Dívidas", propose(row(-100, kind = OperationKind.LOAN)).first)
        assertNull(propose(row(100, kind = OperationKind.LOAN)).first)
        assertNull(propose(row(100, bank = "Groceries")).first)
        assertEquals("Mercado", propose(row(100, bank = "Groceries", kind = OperationKind.REFUND)).first)
        assertEquals("Transporte", propose(row(-100, bank = "Taxi and ride-hailing")).first)
        assertEquals("Alimentação", propose(row(-100, bank = "Eating out")).first)
        assertEquals("Assinaturas", propose(row(-100, bank = "Video streaming")).first)
    }

    @Test fun rowsOfOnePartyAreReviewedTogether() {
        val rows = listOf(row(-100), row(-200), row(300), row(-50, party = "Outra"))
        val groups = CategoryAssistant.propose(rows, categories, emptyMap(), emptyList())
        assertEquals(listOf(-300L, 300L, -50L), groups.map { it.totalCents })
        assertEquals(rows.size, groups.flatMap { it.rows }.distinctBy { it.id }.size)
    }
}
