package com.azimulkabir.actua.ui.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchableNameTest {
    @Test fun matchingIgnoresAccentsCaseAndOuterWhitespaceWithoutChangingStoredNames() {
        assertTrue(searchableName("Loja São João").contains(searchableName("  SAO JOAO ")))
        assertEquals(searchableName("Itaú"), searchableName("Itau\u0301"))
        assertTrue(searchableName("ガ") != searchableName("カ"))
        assertEquals("mercado 2", searchableName("Mercado 2"))
        assertEquals("", searchableName("   "))
    }
}
