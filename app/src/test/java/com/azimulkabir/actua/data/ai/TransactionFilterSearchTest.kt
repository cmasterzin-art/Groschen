package com.azimulkabir.actua.data.ai

import com.azimulkabir.actua.data.receipts.ReceiptAiConfig
import com.azimulkabir.actua.data.receipts.ReceiptAiProvider
import com.azimulkabir.actua.data.transactions.TransactionAmountFilter
import com.azimulkabir.actua.data.transactions.TransactionDateRange
import com.azimulkabir.actua.model.PickerChoice
import com.azimulkabir.actua.model.TransactionStatusFilter
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionFilterSearchTest {
    private val dining = PickerChoice("category-1", "Dining Out", "Dining Out", "Food")
    private val groceries = PickerChoice("category-2", "Groceries", "Groceries", "Food")
    private val hidden = PickerChoice("category-3", "Old", "Old", "Food", offered = false)
    private val checking = PickerChoice("account-1", "Checking", "Checking")
    private val cardA = PickerChoice("account-2", "Card", "Card (1)")
    private val cardB = PickerChoice("account-3", "Card", "Card (2)")
    private val request = TransactionFilterSearch.Request(
        "restaurants over \$50 last quarter", LocalDate.of(2026, 12, 9),
        listOf(dining, groceries, hidden), listOf(checking, cardA, cardB),
    )

    @Test fun parsesConditionsIntoCentsAndResolvesNamesLocally() {
        val draft = requireNotNull(TransactionFilterSearch.parse(
            """{"category":"dining out","account":"Checking","min_cents":5000,"start":"2026-07-01","end":"2026-09-30","status":"Cleared","search":" cafe "}""",
            request,
        ))
        assertEquals("category-1", draft.category?.resolvedId)
        assertEquals("account-1", draft.account?.resolvedId)
        assertEquals(TransactionAmountFilter(minCents = 5000), draft.amount)
        assertEquals(TransactionDateRange(LocalDate.of(2026, 7, 1), LocalDate.of(2026, 9, 30)), draft.dateRange)
        assertEquals(TransactionStatusFilter.CLEARED, draft.status)
        assertEquals("cafe", draft.search)
    }

    @Test fun ambiguousAndUnknownNamesAreLeftForManualSelection() {
        val draft = requireNotNull(TransactionFilterSearch.parse("""{"category":"Dining","account":"Card"}""", request))
        assertNull(draft.category?.resolvedId)
        assertEquals(listOf(dining), draft.category?.options)
        assertNull(draft.account?.resolvedId)
        assertEquals(listOf(cardA, cardB), draft.account?.options)
        val noAccounts = request.copy(accounts = emptyList())
        assertNull(requireNotNull(TransactionFilterSearch.parse("""{"account":"Card"}""", noAccounts)).account)
        assertTrue(requireNotNull(TransactionFilterSearch.parse("""{"account":"Card"}""", noAccounts)).isEmpty)
        val unknown = requireNotNull(TransactionFilterSearch.parse("""{"category":"Travel","account":"Old"}""", request))
        assertNull(unknown.category?.resolvedId)
        assertTrue(unknown.category!!.options.isEmpty())
        assertTrue(TransactionFilterSearch.match("Old", listOf(hidden))!!.options.isEmpty())
    }

    @Test fun invalidOrContradictoryConditionsAreDropped() {
        val draft = requireNotNull(TransactionFilterSearch.parse(
            """{"min_cents":50.5,"max_cents":"700","start":"2026-12-31","end":"2026-01-01","status":"all","category":7,"extra":1}""",
            request,
        ))
        assertTrue(draft.isEmpty)
        val crossed = requireNotNull(TransactionFilterSearch.parse("""{"min_cents":9000,"max_cents":100}""", request))
        assertFalse(crossed.amount.isActive)
        assertEquals(TransactionAmountFilter(maxCents = 100), TransactionFilterSearch.parse("""{"max_cents":100,"min_cents":-1}""", request)?.amount)
        assertEquals(TransactionDateRange(), TransactionFilterSearch.parse("""{"start":"last quarter"}""", request)?.dateRange)
    }

    @Test fun rejectsAnythingButOneJsonObject() {
        assertNull(TransactionFilterSearch.parse("[]", request))
        assertNull(TransactionFilterSearch.parse("{} trailing", request))
        assertNull(TransactionFilterSearch.parse("not json", request))
        assertNotNull(TransactionFilterSearch.parse("```json\n{}\n```", request))
    }

    @Test fun sendsOnlyTheRequestDateAndVisibleNames() = runBlocking {
        MockWebServer().use { server ->
            val config = ReceiptAiConfig(ReceiptAiProvider.CUSTOM, server.url("/v1").toString(), "test-model", "", true)
            server.enqueue(MockResponse().setBody(
                """{"choices":[{"message":{"content":"{\"category\":\"Dining Out\",\"min_cents\":5000}"}}]}""",
            ))
            val draft = requireNotNull(TransactionFilterSearch.interpret(config, request))
            assertEquals("category-1", draft.category?.resolvedId)
            assertEquals(5000L, draft.amount.minCents)

            val wire = requireNotNull(server.takeRequest(5, TimeUnit.SECONDS)).body.readUtf8()
            val prompt = JSONObject(wire).getJSONArray("messages").getJSONObject(0)
                .getJSONArray("content").getJSONObject(0).getString("text")
            val payload = JSONObject(prompt.substringAfterLast("\n\n"))
            assertEquals(setOf("request", "today", "categories", "accounts"), payload.keys().asSequence().toSet())
            assertEquals("2026-12-09", payload.getString("today"))
            assertEquals(listOf("Dining Out", "Groceries"), payload.getJSONArray("categories").let { a -> List(a.length(), a::getString) })
            assertEquals(listOf("Checking", "Card"), payload.getJSONArray("accounts").let { a -> List(a.length(), a::getString) })
            listOf("category-1", "account-1", "Old", "Food", "Card (1)").forEach { assertFalse(prompt.contains(it)) }
            server.enqueue(MockResponse().setResponseCode(503))
            assertNull(TransactionFilterSearch.interpret(config, request))
        }
    }
}
