package com.azimulkabir.actua.ui.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class SearchableNameTest {
    @Test fun matchingIgnoresAccentsCaseAndOuterWhitespaceWithoutChangingStoredNames() {
        assertTrue(searchableName("Loja São João").contains(searchableName("  SAO JOAO ")))
        assertEquals(searchableName("Itaú"), searchableName("Itau\u0301"))
        assertTrue(searchableName("ガ") != searchableName("カ"))
        assertEquals("mercado 2", searchableName("Mercado 2"))
        assertEquals("", searchableName("   "))
    }
    @Test fun combiningMarkRunsAreFoldedOnlyAfterLatinBases() {
        assertEquals("cao", searchableName("C\u0327a\u0303o\u0308\u0301"))
        assertEquals("\u0301a", searchableName("\u0301A"))
        assertEquals("a ガ", searchableName("Á カ\u3099"))
        assertEquals("قَلْب", searchableName("قَلْب"))
        assertTrue(searchableName("ά") != searchableName("α"))
    }

    @Test fun supplementaryCharactersAndMarksAreNotSplit() {
        val deseretCapital = String(Character.toChars(0x10400))
        val deseretSmall = String(Character.toChars(0x10428))
        val mark = String(Character.toChars(0x1D165))
        val emoji = String(Character.toChars(0x1F600))
        assertEquals(deseretSmall + mark + emoji + "a", searchableName(deseretCapital + mark + emoji + "Á"))
    }

    @Test fun foldingIsIndependentOfTheDeviceLocale() {
        val original = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"))
            assertEquals("itau i", searchableName("ITAÚ İ"))
        } finally {
            Locale.setDefault(original)
        }
    }

}
