package com.azimulkabir.actua.data.bank

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CofrinhoStatementTest {
    @Test fun defaultsWhenAbsent() = assertEquals(
        listOf("cofrinho", "reserva", "reservado", "caixinha", "dinheiro guardado"), CofrinhoStatement.keywords(null),
    )

    @Test fun brokenJsonFallsBackToDefaults() = assertEquals(CofrinhoStatement.DEFAULT_KEYWORDS, CofrinhoStatement.keywords("{x"))

    @Test fun emptyListTurnsOff() {
        assertEquals(emptyList<String>(), CofrinhoStatement.keywords("[]"))
        assertFalse(CofrinhoStatement.matches(listOf("Cofrinho"), emptyList()))
    }

    @Test fun capsAndAccentsMatch() {
        val k = CofrinhoStatement.DEFAULT_KEYWORDS
        assertTrue(CofrinhoStatement.matches(listOf(null, "DINHEIRO RESERVADO"), k))
        assertTrue(CofrinhoStatement.matches(listOf("Caixinha Viagem"), k))
        assertTrue(CofrinhoStatement.matches(listOf("Dinheiro guardádo"), k))
    }

    @Test fun ordinaryPurchaseDoesNotMatch() =
        assertFalse(CofrinhoStatement.matches(listOf("Padaria", "Compra no débito"), CofrinhoStatement.DEFAULT_KEYWORDS))

    @Test fun keywordsRoundTripTrimmedAndDeduplicated() =
        assertEquals(listOf("pote"), CofrinhoStatement.keywords(CofrinhoStatement.serialize(listOf(" pote ", "Pote", ""))))
}
