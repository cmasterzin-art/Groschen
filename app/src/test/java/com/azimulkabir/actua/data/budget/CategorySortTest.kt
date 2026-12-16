package com.azimulkabir.actua.data.budget

import com.azimulkabir.actua.data.budget.model.ActualCategory
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class CategorySortTest {
    private fun category(id: String, name: String, order: Double) =
        ActualCategory(id, name, "g", isIncome = false, hidden = false, sortOrder = order)

    private fun applied(rows: List<ActualCategory>, plan: Map<String, Double>) =
        rows.map { it.copy(sortOrder = plan[it.id] ?: it.sortOrder) }.sortedWith(compareBy({ it.sortOrder }, { it.id })).map { it.name }

    @Test fun replaysUpstreamMoveSequenceOnAFixture() {
        val rows = listOf(category("c", "Charlie", 16_384.0), category("a", "Alpha", 32_768.0), category("b", "Bravo", 49_152.0))
        // Upstream moves Charlie to the end (65536), Bravo before Charlie (49152, unchanged), Alpha before Bravo (24576).
        val plan = CategorySort.plan(rows, locale = Locale.ENGLISH)
        assertEquals(mapOf("c" to 65_536.0, "a" to 24_576.0), plan)
        assertEquals(listOf("Alpha", "Bravo", "Charlie"), applied(rows, plan))
    }

    @Test fun descendingReversesTheOrder() {
        val rows = listOf(category("a", "Alpha", 16_384.0), category("b", "Bravo", 32_768.0), category("c", "Charlie", 49_152.0))
        assertEquals(listOf("Charlie", "Bravo", "Alpha"), applied(rows, CategorySort.plan(rows, descending = true, locale = Locale.ENGLISH)))
    }

    @Test fun comparisonIgnoresCaseLikeLocaleCompare() {
        val rows = listOf(category("1", "banana", 16_384.0), category("2", "Apple", 32_768.0), category("3", "cherry", 49_152.0))
        assertEquals(listOf("Apple", "banana", "cherry"), applied(rows, CategorySort.plan(rows, locale = Locale.ENGLISH)))
    }

    @Test fun alreadySortedGroupWritesNothing() {
        val rows = listOf(category("a", "Alpha", 16_384.0), category("b", "Bravo", 32_768.0))
        assertEquals(emptyMap<String, Double>(), CategorySort.plan(rows, locale = Locale.ENGLISH))
    }

    @Test fun crampedSortOrdersAreShoved() {
        val rows = listOf(category("b", "Bravo", 1.0), category("a", "Alpha", 2.0), category("c", "Charlie", 3.0))
        assertEquals(listOf("Alpha", "Bravo", "Charlie"), applied(rows, CategorySort.plan(rows, locale = Locale.ENGLISH)))
    }
}
