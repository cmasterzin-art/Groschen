package com.azimulkabir.actua.data.reports

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class DashboardTemplateTest {
    @Test
    fun remapsReferencesAcrossBudgetsAndKeepsWidgetOrderAndCustomReports() {
        val category = listOf("category", "Food", "Groceries")
        val conditions = """[{"field":"category","op":"is","value":"source-category"}]"""
        val summary = DashboardWidgetRow("summary", "summary-card",
            JSONObject().put("conditions", JSONArray(conditions)).toString(), width = 6, y = 2)
        val custom = DashboardWidgetRow("custom", "custom-report", """{"id":"report"}""", x = 6, y = 2)
        val report = SavedReportRow(
            "report", "Food", null, null, false, "Last 3 months", "Category", "Expense",
            false, false, false, """["source-category"]""", "BarGraph", conditions, "and", "Monthly",
        )
        val exported = DashboardTemplateJson.encode(
            DashboardTemplate("Overview", listOf(summary, custom), listOf(report)),
            mapOf("source-category" to category, "unused-entity" to listOf("payee", "Unused payee")),
        )
        assertFalse(exported.contains("Unused payee"))

        val imported = DashboardTemplateJson.read(exported.byteInputStream(), mapOf("target-category" to category))
        assertEquals("Overview", imported.name)
        assertEquals(0, imported.unmatchedReferences)
        assertEquals(listOf("summary-card", "custom-report"), imported.widgets.map { it.type })
        assertEquals(listOf(0, 6), imported.widgets.map { it.x })
        assertEquals("target-category", JSONObject(imported.widgets.first().metaJson!!)
            .getJSONArray("conditions").getJSONObject(0).getString("value"))
        assertEquals("report", JSONObject(imported.widgets.last().metaJson!!).getString("id"))
        assertEquals("""["target-category"]""", imported.reports.single().selectedCategories)
    }

    @Test
    fun leavesAmbiguousFiltersInPlaceAndRejectsBrokenCustomReportLinks() {
        val account = listOf("account", "Checking")
        val card = DashboardWidgetRow("card", "net-worth-card", """{"accounts":["source"]}""")
        val exported = DashboardTemplateJson.encode(DashboardTemplate("Main", listOf(card), emptyList()), mapOf("source" to account))
        val imported = DashboardTemplateJson.read(exported.byteInputStream(), mapOf("one" to account, "two" to account))
        assertEquals(1, imported.unmatchedReferences)
        assertEquals("source", JSONObject(imported.widgets.single().metaJson!!).getJSONArray("accounts").getString(0))

        val broken = card.copy(type = "custom-report", metaJson = """{"id":"missing"}""")
        val brokenFile = DashboardTemplateJson.encode(DashboardTemplate("Main", listOf(broken), emptyList()), emptyMap())
        assertThrows(IllegalArgumentException::class.java) {
            DashboardTemplateJson.read(brokenFile.byteInputStream(), emptyMap())
        }
    }
}
