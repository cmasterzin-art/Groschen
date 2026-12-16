package com.azimulkabir.actua.data.bank.pluggy

import org.junit.Assert.assertEquals
import org.junit.Test

class PluggyItemIdsTest {
    @Test
    fun `splits on commas spaces and newlines without empties or duplicates`() {
        assertEquals(listOf("a", "b", "c"), PluggyItemIds.parse(" a, b,,a\nc "))
    }

    @Test
    fun `blank input gives no ids`() {
        assertEquals(emptyList<String>(), PluggyItemIds.parse("  \n , "))
    }
}
