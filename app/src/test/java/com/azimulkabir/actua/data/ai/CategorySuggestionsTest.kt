package com.azimulkabir.actua.data.ai

import com.azimulkabir.actua.data.receipts.ReceiptAiConfig
import com.azimulkabir.actua.data.receipts.ReceiptAiProvider
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class CategorySuggestionsTest {
    private val market = CategorySuggestions.Entry("transaction-1", "Fresh Market", 20261209, -1400)
    private val cafe = CategorySuggestions.Entry("transaction-2", "Cafe", 20261208, -700)
    private val groceries = CategorySuggestions.Category("category-1", "Groceries", "Essentials", false)
    private val dining = CategorySuggestions.Category("category-2", "Dining", "Lifestyle", false)
    private val request = CategorySuggestions.Request("private-budget", listOf(market, cafe), listOf(groceries, dining))

    @Test fun acceptsOnlyUniqueNumericReferencesFromTheRequest() {
        val response = """[
            {"transaction":1,"category":1},
            {"transaction":1,"category":2},
            {"transaction":2,"category":2},
            {"transaction":3,"category":1},
            {"transaction":"2","category":1}
        ]"""
        assertEquals(listOf(CategorySuggestions.Suggestion(cafe, dining)), CategorySuggestions.parse(response, request))
        assertEquals(emptyList<CategorySuggestions.Suggestion>(), CategorySuggestions.parse(
            """[{"transaction":1,"category":99},{"transaction":2,"category":null}]""", request,
        ))
        assertNull(CategorySuggestions.parse("[] trailing", request))
    }

    @Test fun sendsOnlyPayeesDirectionsAndCategoryOptions() = runBlocking {
        MockWebServer().use { server ->
            val config = ReceiptAiConfig(ReceiptAiProvider.CUSTOM, server.url("/v1").toString(), "test-model", "", true)
            server.enqueue(MockResponse().setBody(
                """{"choices":[{"message":{"content":"[{\"transaction\":1,\"category\":1}]"}}]}""",
            ))
            assertEquals(listOf(CategorySuggestions.Suggestion(market, groceries)), CategorySuggestions.suggest(config, request))

            val wire = requireNotNull(server.takeRequest(5, TimeUnit.SECONDS)).body.readUtf8()
            val prompt = JSONObject(wire).getJSONArray("messages").getJSONObject(0)
                .getJSONArray("content").getJSONObject(0).getString("text")
            val payload = JSONObject(prompt.substringAfterLast("\n\n"))
            val transaction = payload.getJSONArray("transactions").getJSONObject(0)
            val category = payload.getJSONArray("categories").getJSONObject(0)
            assertEquals(setOf("transactions", "categories"), payload.keys().asSequence().toSet())
            assertEquals(setOf("reference", "payee", "direction"), transaction.keys().asSequence().toSet())
            assertEquals("Fresh Market", transaction.getString("payee"))
            assertEquals("outflow", transaction.getString("direction"))
            assertEquals(setOf("reference", "name", "group", "type"), category.keys().asSequence().toSet())
            listOf("private-budget", "transaction-1", "category-1", "20261209", "-1400").forEach {
                assertFalse(prompt.contains(it))
            }
            server.enqueue(MockResponse().setResponseCode(503))
            assertNull(CategorySuggestions.suggest(config, request))
        }
    }
}
