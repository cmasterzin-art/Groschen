package com.azimulkabir.actua.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every document here is a well-known invalid or test number. */
class PrivacyTextTest {
    @Test fun aNameDropsTheDocumentAndABareOneIsMasked() {
        assertEquals("Mercado Pago", PrivacyText.mask("Mercado Pago - 123.456.789-09"))
        assertEquals("De Mercado Pago · Conta", PrivacyText.mask("De Mercado Pago - 123.456.789-09 · Conta"))
        assertEquals("***.456.789-**", PrivacyText.mask("123.456.789-09"))
        assertEquals("***.456.789-**", PrivacyText.mask("12345678909"))
        assertEquals("**.222.333/****-**", PrivacyText.mask("11.222.333/0001-81"))
        assertEquals("**.222.333/****-**", PrivacyText.mask("11222333000181"))
        assertEquals("**.ABC.345/****-**", PrivacyText.mask("12.ABC.345/01DE-35"))
        assertEquals("Pix para ***.456.789-** hoje", PrivacyText.mask("Pix para 123.456.789-09 hoje"))
    }

    @Test fun otherNumbersStay() {
        for (text in listOf("R$ 1.234,56", "21/12/2026 17:20", "Pedido 12345678901", "(11) 98765-4321", "Conta 0001-2", "", "2026-12-21 10:00:00.000"))
            assertEquals(text, PrivacyText.mask(text))
        assertFalse(PrivacyText.isDocument("11111111111"))
        assertTrue(PrivacyText.isDocument(" 123.456.789-09 "))
    }

    @Test fun aBareDocumentGivesWayToTheDescription() {
        assertEquals("Pix recebido", PrivacyText.title("123.456.789-09", "Pix recebido"))
        assertEquals("***.456.789-**", PrivacyText.title("123.456.789-09", " "))
        assertEquals("Maria", PrivacyText.title("Maria", "Pix recebido"))
    }
}
