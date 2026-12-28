package com.azimulkabir.actua.ui.categories

import com.azimulkabir.actua.data.bank.AssistantCategory
import org.junit.Assert.assertEquals
import org.junit.Test

class ReviewCategoryOptionsTest {
    private val options = listOf(
        AssistantCategory("in", "Saúde", true),
        AssistantCategory("g", "Mercado", false),
        AssistantCategory("out", "Saúde", false),
    )

    @Test fun searchIgnoresCaseAndAccentsAndRetainsSeparateIds() {
        assertEquals(listOf("out", "in"), reviewCategoryOptions(options, incoming = false, query = "  SAuDE ").map { it.id })
        assertEquals(listOf("in", "out"), reviewCategoryOptions(options, incoming = true, query = "Saúde").map { it.id })
        assertEquals(emptyList<AssistantCategory>(), reviewCategoryOptions(options, incoming = true, query = "missing"))
    }

    @Test fun selectingADirectionPrioritizesItWithoutDroppingOtherChoicesOrChangingTheirOrder() {
        assertEquals(listOf("g", "out", "in"), reviewCategoryOptions(options, incoming = false, query = " ").map { it.id })
    }
}
