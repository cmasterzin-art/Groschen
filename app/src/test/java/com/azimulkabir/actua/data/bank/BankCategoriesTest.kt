package com.azimulkabir.actua.data.bank

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Synthetic Pluggy raw rows only. */
class BankCategoriesTest {
    @Test fun readsIdAndLabel() = assertEquals(BankCategory("05070000", "Transfer - PIX"),
        BankCategories.fromRaw("""{"categoryId":"05070000","category":"Transfer - PIX"}"""))

    @Test fun blankLabelFallsBackToId() = assertEquals(BankCategory("11000000", "11000000"),
        BankCategories.fromRaw("""{"categoryId":"11000000","category":""}"""))

    @Test fun missingOrBrokenRawHasNoCategory() {
        assertNull(BankCategories.fromRaw(null))
        assertNull(BankCategories.fromRaw("{not json"))
        assertNull(BankCategories.fromRaw("""{"category":"Food"}"""))
        assertNull(BankCategories.fromRaw("""{"categoryId":null,"category":"Food"}"""))
    }

    @Test fun mapRoundTrips() =
        assertEquals(mapOf("a" to "c1"), BankCategoryMap.parse(BankCategoryMap.serialize(mapOf("a" to "c1"))))

    @Test fun brokenMapIsEmpty() {
        assertEquals(emptyMap<String, String>(), BankCategoryMap.parse("[1"))
        assertEquals(emptyMap<String, String>(), BankCategoryMap.parse(null))
    }

    @Test fun mappedCategoryIsReturned() =
        assertEquals("c1", BankCategoryMap.categoryFor("""{"categoryId":"a"}""", mapOf("a" to "c1"), setOf("c1")))

    @Test fun deadCategoryIsIgnored() =
        assertNull(BankCategoryMap.categoryFor("""{"categoryId":"a"}""", mapOf("a" to "gone"), setOf("c1")))

    @Test fun unmappedIsNull() =
        assertNull(BankCategoryMap.categoryFor("""{"categoryId":"b"}""", mapOf("a" to "c1"), setOf("c1")))

    @Test fun eligibleRow() = assertTrue(BankCategoryMap.shouldApply("pluggyai", false, null, null, false, null))

    @Test fun offBudgetNeverMapped() = assertFalse(BankCategoryMap.shouldApply("pluggyai", true, null, null, false, null))

    @Test fun otherProvidersNotMapped() = assertFalse(BankCategoryMap.shouldApply("simpleFin", false, null, null, false, null))

    /** A rule that set a transfer payee makes the row a transfer on insert: no mapped category. */
    @Test fun ruledTransferPayeeNotMapped() =
        assertFalse(BankCategoryMap.shouldApply("pluggyai", false, null, null, false, null, transferPayee = true))

    /** A checking row the map categorized and that then pairs with a cofrinho row loses that category. */
    @Test fun pairedMappedRowsAreCleared() {
        val pairs = listOf("inv1" to "chk1", "inv2" to "chk2")
        assertEquals(setOf("chk1"), BankCategoryMap.mappedToClear(pairs, mappedIds = setOf("chk1", "chk9")))
    }

    @Test fun ruleCategoryWins() = assertFalse(BankCategoryMap.shouldApply("pluggyai", false, "rule-cat", null, false, null))

    @Test fun transferAndSplitSkipped() {
        assertFalse(BankCategoryMap.shouldApply("pluggyai", false, null, "t2", false, null))
        assertFalse(BankCategoryMap.shouldApply("pluggyai", false, null, null, true, null))
        assertFalse(BankCategoryMap.shouldApply("pluggyai", false, null, null, false, "p1"))
    }
}
