package com.azimulkabir.actua.data.budget

import android.database.sqlite.SQLiteDatabase
import androidx.test.platform.app.InstrumentationRegistry
import com.azimulkabir.actua.data.reports.DashboardTemplate
import com.azimulkabir.actua.data.reports.DashboardWidgetRow
import com.azimulkabir.actua.data.reports.SavedReportRow
import com.azimulkabir.actua.data.sync.CrdtValue
import com.azimulkabir.actua.data.sync.HlcTimestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.json.JSONObject
import org.junit.Test
import java.io.File
import java.util.UUID

class CustomReportAndDashboardWriterTest {

    private fun testReport(
        id: String = "",
        name: String = "My Report",
        startDate: String? = "2026-01-01",
        endDate: String? = "2026-02-28",
        dateStatic: Boolean = true,
        dateRange: String? = null,
        groupBy: String = "Category",
        balanceType: String = "Payment",
        graphType: String = "DonutGraph",
    ) = SavedReportRow(
        id = id,
        name = name,
        startDate = startDate,
        endDate = endDate,
        dateStatic = dateStatic,
        dateRange = dateRange,
        groupBy = groupBy,
        balanceType = balanceType,
        showOffBudget = false,
        showHidden = false,
        showUncategorized = false,
        selectedCategories = null,
        graphType = graphType,
        conditions = null,
        conditionsOp = "and",
        interval = "Monthly",
        sortBy = "desc",
    )

    @Test
    fun saveAndFetchCustomReportCreatesCrdtMessages() = withDatabase { database, _ ->
        val writer = ActualEntityWriter(database, nodeId = "node111111111111")
        val report = testReport(name = "My Spending", graphType = "DonutGraph", balanceType = "Payment")

        val id = writer.saveCustomReport(report)
        assertTrue(id.isNotBlank())

        val fetched = database.fetchSavedReport(id)
        assertNotNull(fetched)
        assertEquals("My Spending", fetched!!.name)
        assertEquals("DonutGraph", fetched.graphType)
        assertEquals("Payment", fetched.balanceType)

        // Check CRDT messages logged
        val messages = database.getMessagesSince(HlcTimestamp.ZERO.toString())
            .filter { it.dataset == "custom_reports" && it.row == id }
        assertTrue(messages.isNotEmpty())
        assertTrue(messages.any { it.column == "name" })
        assertTrue(messages.any { it.column == "graph_type" })
    }

    @Test
    fun updateCustomReportModifiesExistingRow() = withDatabase { database, _ ->
        val writer = ActualEntityWriter(database, nodeId = "node222222222222")
        val initial = testReport(id = "rep-1", name = "Initial Report", graphType = "BarGraph")
        writer.saveCustomReport(initial)

        val updated = initial.copy(name = "Updated Report", graphType = "LineGraph")
        val returnedId = writer.saveCustomReport(updated)
        assertEquals("rep-1", returnedId)

        val fetched = database.fetchSavedReport("rep-1")
        assertNotNull(fetched)
        assertEquals("Updated Report", fetched!!.name)
        assertEquals("LineGraph", fetched.graphType)
    }

    @Test
    fun deleteCustomReportTombstonesReportAndReferencingDashboardWidgets() = withDatabase { database, _ ->
        val writer = ActualEntityWriter(database, nodeId = "node333333333333")
        val report = testReport(id = "rep-to-del", name = "To Delete")
        writer.saveCustomReport(report)

        // Add a dashboard widget referencing this custom report
        val widgetId = writer.addDashboardWidget(
            pageId = null,
            type = "custom",
            metaJson = """{"customReportId":"rep-to-del"}""",
            width = 6,
            height = 2,
        )

        writer.deleteCustomReport("rep-to-del")

        // Report should not be returned by fetchSavedReport or fetchSavedReports
        assertNull(database.fetchSavedReport("rep-to-del"))
        assertTrue(database.fetchSavedReports().none { it.id == "rep-to-del" })

        // Check tombstone message
        val reportMessages = database.getMessagesSince(HlcTimestamp.ZERO.toString())
            .filter { it.dataset == "custom_reports" && it.row == "rep-to-del" && it.column == "tombstone" && CrdtValue.deserialize(it.value) == CrdtValue.Integer(1) }
        assertEquals(1, reportMessages.size)

        // Referencing dashboard widget should also be tombstoned
        val widgetMessages = database.getMessagesSince(HlcTimestamp.ZERO.toString())
            .filter { it.dataset == "dashboard" && it.row == widgetId && it.column == "tombstone" && CrdtValue.deserialize(it.value) == CrdtValue.Integer(1) }
        assertEquals(1, widgetMessages.size)
    }

    @Test
    fun dashboardWidgetAddDeleteAndReorder() = withDatabase { database, file ->
        val writer = ActualEntityWriter(database, nodeId = "node444444444444")
        val w1 = writer.addDashboardWidget(pageId = null, type = "net-worth", metaJson = null)
        val w2 = writer.addDashboardWidget(pageId = null, type = "cash-flow", metaJson = null)
        val w3 = writer.addDashboardWidget(pageId = null, type = "spending", metaJson = null)

        // Reorder widgets: w3, w1, w2
        writer.reorderDashboardWidgets(pageId = null, listOf(w3, w1, w2))

        // Verify y coordinates
        var y1: Int? = null
        var y2: Int? = null
        var y3: Int? = null
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            db.rawQuery("SELECT id, y FROM dashboard WHERE id IN ('$w1', '$w2', '$w3')", null).use { c ->
                while (c.moveToNext()) {
                    when (c.getString(0)) {
                        w1 -> y1 = c.getInt(1)
                        w2 -> y2 = c.getInt(1)
                        w3 -> y3 = c.getInt(1)
                    }
                }
            }
        }
        assertEquals(0, y3)
        assertEquals(2, y1)
        assertEquals(4, y2)

        // Delete w2
        writer.deleteDashboardWidget(w2)

        val tombstoneMsg = database.getMessagesSince(HlcTimestamp.ZERO.toString())
            .filter { it.dataset == "dashboard" && it.row == w2 && it.column == "tombstone" && CrdtValue.deserialize(it.value) == CrdtValue.Integer(1) }
        assertEquals(1, tombstoneMsg.size)
    }

    @Test
    fun dashboardPagesLifecycle() = withDatabase { database, _ ->
        val writer = ActualEntityWriter(database, nodeId = "node555555555555")
        val pageId = writer.createDashboardPage("Investments")
        assertTrue(pageId.isNotBlank())

        val pages = database.fetchDashboardPages()
        val page = pages.firstOrNull { it.id == pageId }
        assertNotNull(page)
        assertEquals("Investments", page!!.name)

        // Rename
        writer.renameDashboardPage(pageId, "Portfolio")
        assertEquals("Portfolio", database.fetchDashboardPages().first { it.id == pageId }.name)

        // Add widget to page
        val widgetId = writer.addDashboardWidget(pageId, "net-worth", null)

        // Delete page
        writer.deleteDashboardPage(pageId)
        assertTrue(database.fetchDashboardPages().none { it.id == pageId })

        // Check that page widget was also tombstoned
        val widgetTombstone = database.getMessagesSince(HlcTimestamp.ZERO.toString())
            .filter { it.dataset == "dashboard" && it.row == widgetId && it.column == "tombstone" && CrdtValue.deserialize(it.value) == CrdtValue.Integer(1) }
        assertEquals(1, widgetTombstone.size)
    }

    @Test
    fun importingDashboardCopiesLinkedReportsAndLeavesExistingPagesIntact() = withDatabase { database, _ ->
        val existing = database.fetchDashboardPages()
        var writes = 0
        val writer = ActualEntityWriter(database, nodeId = "node666666666666", onWrite = { writes++ })
        val template = DashboardTemplate("Sample", listOf(
            DashboardWidgetRow("original-card", "custom-report", """{"id":"original-report"}""", width = 6),
            DashboardWidgetRow("original-second-card", "custom-report", """{"id":"original-report"}""", x = 6, width = 6),
        ), listOf(testReport(id = "original-report")))

        val pageId = writer.importDashboardTemplate(template)

        assertEquals(1, writes)
        assertEquals(existing.map { it.id } + pageId, database.fetchDashboardPages().map { it.id })
        val widgets = database.fetchDashboardWidgets(pageId)
        assertEquals(listOf(0, 6), widgets.map { it.x })
        assertTrue(widgets.none { it.id.startsWith("original-") })
        val ids = widgets.map { JSONObject(it.metaJson!!).getString("id") }.distinct()
        val report = database.fetchSavedReport(ids.single())!!
        assertEquals("My Report", report.name)
        assertNull(database.fetchSavedReport("original-report"))
        val datasets = database.getMessagesSince(HlcTimestamp.ZERO.toString()).map { it.dataset }.toSet()
        assertTrue(datasets.containsAll(setOf("dashboard", "dashboard_pages", "custom_reports")))
    }

    private fun withDatabase(block: (ActualBudgetDatabase, File) -> Unit) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File(context.cacheDir, "custom-reports-test-${UUID.randomUUID()}.sqlite").also(BlankBudgetFactory::create)
        try {
            ActualBudgetDatabase.open(file).use { block(it, file) }
        } finally {
            file.delete()
        }
    }
}
