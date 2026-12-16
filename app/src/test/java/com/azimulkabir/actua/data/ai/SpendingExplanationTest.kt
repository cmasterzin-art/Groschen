package com.azimulkabir.actua.data.ai

import com.azimulkabir.actua.data.receipts.ReceiptAiConfig
import com.azimulkabir.actua.data.receipts.ReceiptAiProvider
import com.azimulkabir.actua.model.ReportCategory
import com.azimulkabir.actua.model.ReportWidget
import com.azimulkabir.actua.model.ReportWidgetKind
import com.azimulkabir.actua.model.SpendingCategoryChange
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class SpendingExplanationTest {
    private val food = SpendingCategoryChange(
        "Private groceries", ReportCategory("Private groceries", 4500, listOf("txn-private")),
        ReportCategory("Private groceries", 2500),
    )
    private val travel = SpendingCategoryChange("Private travel", ReportCategory("Private travel", 0),
        ReportCategory("Private travel", 500, listOf("previous-private")))
    private val widget = ReportWidget("budget-private", ReportWidgetKind.SPENDING, "Private report",
        valueCents = 4500, comparisonCents = 3000, spendingChanges = listOf(food, travel))

    @Test fun selectionCanOnlyReferenceTheSuppliedRows() {
        val rows = widget.spendingChanges
        assertEquals(listOf(travel, food), SpendingExplanation.parseSelection("[2,1]", rows))
        listOf("[]", "[3]", "[0]", "[1,1]", "[1.1]", "[\"1\"]", "[1] trailing").forEach { invalid ->
            assertNull(invalid, SpendingExplanation.parseSelection(invalid, rows))
        }
    }

    @Test fun sendsOnlyAggregateFiguresAndRestoresTheLocalDrillDown() = runBlocking {
        MockWebServer().use { server ->
            val config = ReceiptAiConfig(ReceiptAiProvider.CUSTOM, server.url("/v1").toString(), "test-model", "", true)
            server.enqueue(MockResponse().setBody("""{"choices":[{"message":{"content":"[1,2]"}}]}"""))
            assertEquals(listOf(food, travel), SpendingExplanation.explain(config, widget, "USD"))
            val request = requireNotNull(server.takeRequest(5, TimeUnit.SECONDS)).body.readUtf8()
            val content = JSONObject(request).getJSONArray("messages").getJSONObject(0).getJSONArray("content")
            assertEquals(1, content.length())
            val prompt = content.getJSONObject(0).getString("text")
            assertFalse(prompt.contains("private", ignoreCase = true))
            val data = JSONObject(prompt.substringAfterLast("\n\n"))
            assertEquals(4500L, data.getLong("period_total_minor"))
            assertEquals(3000L, data.getLong("comparison_total_minor"))
            assertEquals(-500L, data.getJSONArray("category_changes").getJSONObject(1).getLong("change_minor"))
            server.enqueue(MockResponse().setResponseCode(503))
            assertNull(SpendingExplanation.explain(config, widget, "USD"))
        }
    }
}
