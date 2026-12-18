package com.azimulkabir.actua.ui.cofrinhos

import org.junit.Assert.assertEquals
import org.junit.Test

class CofrinhoKeywordsTextTest {
    @Test
    fun splitsTrimsAndDropsBlanksAndDuplicates() {
        assertEquals(listOf("cofrinho", "caixinha"), keywordsFromText(" cofrinho, caixinha ,, Cofrinho "))
    }

    @Test
    fun blankTextTurnsRecognitionOff() {
        assertEquals(emptyList<String>(), keywordsFromText("  ,  "))
    }

    @Test
    fun joinsForEditing() {
        assertEquals("cofrinho, caixinha", keywordsToText(listOf("cofrinho", "caixinha")))
    }
}
