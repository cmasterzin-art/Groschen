package com.azimulkabir.actua.ui.search

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.azimulkabir.actua.model.Transaction
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class GlobalSearchScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun databaseResultsAppearWithoutLoadedTransactionsAndQueryChangesDiscardOldResults() {
        val requests = mutableListOf<String>()
        compose.setContent {
            MaterialTheme {
                GlobalSearchScreen(
                    transactions = emptyList(), accounts = emptyList(), payees = emptyList(), categories = emptyList(),
                    searchTransactions = { query, _, _ ->
                        requests += query
                        listOf(Transaction(query, "20260908", "Parent for $query", "Split", "Checking", -10, false))
                    },
                    hideDecimalPlaces = false, onBack = {}, onTransactionEdit = {},
                    onTransactionDelete = {}, onTransactionClearedChange = { _, _ -> }, onTransactionUnlock = {},
                    onAccountClick = {}, onCategoryClick = {}, onPayeeClick = {},
                )
            }
        }
        compose.onNode(hasSetTextAction()).performTextInput("child-only")
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Parent for child-only").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Parent for child-only").assertIsDisplayed()
        compose.onNode(hasSetTextAction()).performTextReplacement("different")
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Parent for different").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Parent for child-only").assertDoesNotExist()
        compose.onNodeWithText("Parent for different").assertIsDisplayed()
        assertEquals(listOf("child-only", "different"), requests)
    }
    @Test fun retryPreservesTheQueryAndFetchesTheSamePage() {
        val offsets = mutableListOf<Int>()
        compose.setContent {
            MaterialTheme {
                GlobalSearchScreen(emptyList(), { query, _, offset ->
                    offsets += offset
                    if (offsets.size == 1) error("synthetic read failure")
                    listOf(Transaction("result", "20260908", "Found $query", "Split", "Checking", -10, false))
                }, emptyList(), emptyList(), emptyList(), false, {}, {}, {}, { _, _ -> }, {}, {}, {}, {})
            }
        }
        compose.onNode(hasSetTextAction()).performTextInput("office")
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Try again").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Try again").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Found office").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(listOf(0, 0), offsets)
    }

    @Test fun anEmptyEntityScopeCanSearchAllTypesWithoutReenteringTheQuery() {
        var queried = 0
        var opened = ""
        compose.setContent {
            MaterialTheme {
                GlobalSearchScreen(emptyList(), { _, _, _ -> queried++; emptyList() }, emptyList(),
                    listOf("São João"), emptyList(), false, {}, {}, {}, { _, _ -> }, {}, {}, {}, { opened = it })
            }
        }
        compose.onNodeWithText("Accounts").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("Joao")
        compose.onNodeWithText("Search all types").assertIsDisplayed()
        assertEquals(0, queried)
        compose.onNodeWithText("Search all types").performClick()
        compose.onNodeWithText("São João").performClick()
        assertEquals("São João", opened)
        compose.onNodeWithContentDescription("Clear search").performClick()
        compose.onNodeWithText("São João").assertDoesNotExist()
    }

}
