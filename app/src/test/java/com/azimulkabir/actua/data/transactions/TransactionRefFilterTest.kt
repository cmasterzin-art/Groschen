package com.azimulkabir.actua.data.transactions

import com.azimulkabir.actua.model.SplitLine
import com.azimulkabir.actua.model.Transaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionRefFilterTest {
    private fun tx(id: String, accountId: String?, categoryId: String?, splits: List<SplitLine> = emptyList()) =
        Transaction(id, "2026-01-01", "Shop", "Food", "Everyday", -5, true, accountId = accountId, categoryId = categoryId, splits = splits)

    private val groceries = tx("1", "acc-1", "cat-1")
    private val rent = tx("2", "acc-2", "cat-2")
    private val split = tx("3", "acc-1", null, listOf(SplitLine(categoryId = "cat-1"), SplitLine(categoryId = "cat-3")))
    private val all = listOf(groceries, rent, split)

    @Test fun an_inactive_filter_matches_everything() {
        assertFalse(TransactionRefFilter().isActive)
        assertEquals(all, all.filter(TransactionRefFilter()::matches))
    }

    @Test fun category_filter_matches_by_id_including_split_lines() {
        assertEquals(listOf(groceries, split), all.filter(TransactionRefFilter(categoryId = "cat-1")::matches))
        assertEquals(listOf(split), all.filter(TransactionRefFilter(categoryId = "cat-3")::matches))
    }

    @Test fun account_filter_matches_by_id() {
        assertEquals(listOf(groceries, split), all.filter(TransactionRefFilter(accountId = "acc-1")::matches))
    }

    @Test fun both_filters_must_match() {
        assertEquals(listOf(rent), all.filter(TransactionRefFilter("cat-2", "acc-2")::matches))
        assertTrue(all.none(TransactionRefFilter("cat-2", "acc-1")::matches))
    }

    @Test fun deleted_rows_are_reported_missing() {
        val filter = TransactionRefFilter("cat-9", "acc-1")
        val missing = filter.missing(hasCategory = { it == "cat-1" }, hasAccount = { it == "acc-1" })
        assertEquals(MissingRefs(category = true, account = false), missing)
        assertTrue(missing.any)
        assertFalse(TransactionRefFilter().missing({ false }, { false }).any)
    }
}
