package com.azimulkabir.actua.data.bank

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BankCategoryScreenDataTest {
    @Test fun rowsAreCountedAndSortedByUse() {
        val raws = listOf(
            """{"categoryId":"a","category":"Food"}""", """{"categoryId":"b","category":"Taxi"}""",
            """{"categoryId":"b","category":"Taxi"}""", null,
        )
        val rows = BankCategoryScreenData.rows(raws, emptyMap(), listOf("c3" to "Transporte"))
        assertEquals(listOf("b" to 2, "a" to 1), rows.map { it.category.id to it.count })
        assertEquals("c3", rows[0].suggestedCategoryId)
        assertNull(rows[0].savedCategoryId)
    }

    @Test fun savedEntryHidesSuggestion() {
        val rows = BankCategoryScreenData.rows(
            listOf("""{"categoryId":"b","category":"Taxi"}"""), mapOf("b" to "c9"), listOf("c3" to "Transporte", "c9" to "Outros"),
        )
        assertEquals("c9", rows.single().savedCategoryId)
        assertNull(rows.single().suggestedCategoryId)
    }

    @Test fun applyCandidatesMatchCount() {
        fun row(id: String, cat: String? = null, off: Boolean = false, transfer: String? = null) =
            ApplyRow(id, "pluggyai", off, cat, transfer, false, null, """{"categoryId":"a"}""")
        val changes = BankCategoryScreenData.applyCandidates(
            listOf(row("1"), row("2", cat = "x"), row("3", off = true), row("4", transfer = "t")), mapOf("a" to "c1"), setOf("c1"),
        )
        assertEquals(mapOf("1" to "c1"), changes)
    }
}
