package com.azimulkabir.actua.ui.components

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LucideIconsTest {
    @Test fun bundledSetMatchesTheCuratedList() {
        // Unit tests run from the app module, so the curated list is one level up.
        val curated = File("../docs/tools/lucide-icons/icons.txt").readLines()
            .map { it.substringBefore('#').trim() }
            .filter { it.isNotEmpty() }
        assertEquals(curated, lucideIcons.map { it.name })
        assertTrue(lucideIcons.size in 150..250)
    }

    @Test fun lookupResolvesOnlyKnownLucideTokens() {
        assertEquals("utensils", lucideIconFor("lucide:utensils")?.name)
        assertEquals(null, lucideIconFor("lucide:not-an-icon"))
        assertEquals(null, lucideIconFor("🍕"))
    }

    @Test fun searchMatchesNamesAndKeywordsWithEveryWord() {
        val icons = listOf("piggy-bank" to "money savings", "credit-card" to "bank payment", "pizza" to "food")
        fun search(query: String) = filterLucideIcons(icons, query) { it }.map { it.first }
        assertEquals(icons.map { it.first }, search("  "))
        assertEquals(listOf("piggy-bank", "credit-card"), search("BANK"))
        assertEquals(listOf("piggy-bank"), search("piggy bank"))
        assertEquals(listOf("piggy-bank"), search("piggy-bank"))
        assertEquals(listOf("credit-card"), search("bank payment"))
        assertEquals(emptyList<String>(), search("rent"))
    }
}
