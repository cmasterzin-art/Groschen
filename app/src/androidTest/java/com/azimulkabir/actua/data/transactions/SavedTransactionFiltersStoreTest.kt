package com.azimulkabir.actua.data.transactions

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.azimulkabir.actua.data.search.SavedGlobalSearch
import com.azimulkabir.actua.data.search.SavedGlobalSearches
import com.azimulkabir.actua.model.TransactionStatusFilter
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SavedTransactionFiltersStoreTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val filters = SavedTransactionFilters(context)
    private val searches = SavedGlobalSearches(context)

    @After fun cleanUp() {
        listOf("budget-a", "budget-b").forEach { filters.save(it, emptyList()); searches.save(it, emptyList()) }
    }

    @Test fun filters_saved_for_one_budget_never_appear_in_another() {
        val tax = SavedTransactionFilter("1", "Tax", "#tax2026", TransactionStatusFilter.CLEARED, refs = TransactionRefFilter("cat-1", "acc-1"))
        filters.save("budget-a", listOf(tax))
        assertEquals(listOf(tax), filters.list("budget-a"))
        assertTrue(filters.list("budget-b").isEmpty())
        filters.save("budget-a", emptyList())
        assertTrue(filters.list("budget-a").isEmpty())
    }

    @Test fun saved_searches_are_isolated_per_budget() {
        val search = SavedGlobalSearch("1", "Coffee", "coffee", "TRANSACTIONS")
        searches.save("budget-a", listOf(search))
        assertEquals(listOf(search), searches.list("budget-a"))
        assertTrue(searches.list("budget-b").isEmpty())
    }
}
