package com.azimulkabir.actua.data.budget

import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Modifier

/** Reads that writers and sync rely on keep the database lock. */
class DatabaseLockingTest {
    private fun synchronized(name: String) = ActualBudgetDatabase::class.java.declaredMethods
        .filter { it.name == name }.also { assertTrue("$name not found", it.isNotEmpty()) }
        .all { Modifier.isSynchronized(it.modifiers) }

    @Test fun fetchCategoryGroupsIsSynchronized() = assertTrue(synchronized("fetchCategoryGroups"))
    @Test fun fetchTransactionRowIsSynchronized() = assertTrue(synchronized("fetchTransactionRow"))
    @Test fun groschenReadsAreSynchronized() {
        assertTrue(synchronized("fetchLiveCategoryIds"))
        assertTrue(synchronized("fetchPluggyRawRows"))
    }
}
