package com.azimulkabir.actua.ui.settings

import com.azimulkabir.actua.data.bank.BankCategory
import com.azimulkabir.actua.data.bank.BankCategoryRow
import org.junit.Assert.assertEquals
import org.junit.Test

class BankCategoriesDraftTest {
    @Test fun initialDraftUsesSavedThenSuggestion() {
        val rows = listOf(
            BankCategoryRow(BankCategory("a", "Food"), 3, savedCategoryId = "c9", suggestedCategoryId = null),
            BankCategoryRow(BankCategory("b", "Taxi"), 2, savedCategoryId = null, suggestedCategoryId = "c3"),
            BankCategoryRow(BankCategory("c", "Gambling"), 1, savedCategoryId = null, suggestedCategoryId = null),
        )
        assertEquals(mapOf("a" to "c9", "b" to "c3", "c" to null), initialDraft(rows))
    }

    @Test fun draftToMapDropsNone() = assertEquals(mapOf("a" to "c9"), draftToMap(mapOf("a" to "c9", "c" to null)))
}
