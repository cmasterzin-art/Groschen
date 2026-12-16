package com.azimulkabir.actua.data.ai

import com.azimulkabir.actua.data.reports.CustomReportOptions
import com.azimulkabir.actua.data.reports.SavedReportEngine
import com.azimulkabir.actua.data.rules.RuleChoice
import com.azimulkabir.actua.data.rules.RuleValue
import java.time.LocalDate
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportDraftSearchTest {
    private val request = ReportDraftSearch.Request(
        text = "Monthly dining and groceries this year as a line chart",
        today = LocalDate.of(2026, 12, 11),
        categories = listOf(
            RuleChoice("c-dining", "Dining"),
            RuleChoice("c-groceries", "Groceries"),
            RuleChoice("c-gifts-1", "Gifts"),
            RuleChoice("c-gifts-2", "Gifts"),
        ),
        groups = listOf(RuleChoice("g-food", "Food")),
        accounts = listOf(RuleChoice("a-card", "Card"), RuleChoice("a-joint", "Joint")),
    )

    private fun built(raw: String) = (ReportDraftSearch.parse(raw, request) as ReportDraftSearch.Result.Built).draft

    @Test
    fun `payload sends only the request, date and names`() {
        val payload = ReportDraftSearch.payload(request)
        assertEquals(setOf("request", "today", "categories", "category_groups", "accounts"), payload.keys().asSequence().toSet())
        assertEquals(listOf("Dining", "Groceries", "Gifts"), payload.getJSONArray("categories").let { a -> List(a.length()) { a.getString(it) } })
        assertFalse(payload.toString().contains("c-dining"))
    }

    @Test
    fun `a full answer becomes a report the builder can open`() {
        val draft = built(
            """{"name":"Food over time","chart":"line","show":"expense","group_by":"category","interval":"monthly",
               "range":"year to date","categories":["dining","Groceries"],"exclude_accounts":["Joint"],"hidden":true}""",
        )
        val report = draft.toReport()
        assertEquals("", report.id)
        assertEquals("Food over time", report.name)
        assertEquals("LineGraph", report.graphType)
        assertEquals("Payment", report.balanceType)
        assertEquals("Category", report.groupBy)
        assertEquals("time", report.mode)
        assertEquals("Monthly", report.interval)
        assertEquals("Year to date", report.dateRange)
        assertFalse(report.dateStatic)
        assertTrue(report.showHidden)
        val (conditions, _) = SavedReportEngine.parseConditions(report)
        assertEquals(2, conditions.size)
        val category = conditions.single { it.field == "category" }
        assertEquals("oneOf", category.op)
        assertEquals(listOf("c-dining", "c-groceries"), (category.value as RuleValue.ListValue).value.map { (it as RuleValue.Text).value })
        val account = conditions.single { it.field == "account" }
        assertEquals("notOneOf", account.op)
        assertTrue(JSONArray(report.conditions).toString().contains("a-joint"))
    }

    @Test
    fun `unknown or invalid values fall back to the builder defaults`() {
        val draft = built("""{"chart":"pie","show":"profit","group_by":"tag","interval":"hourly","range":"next week","start":"2026-13-01"}""")
        assertEquals("BarGraph", draft.graphType)
        assertEquals("Payment", draft.balanceType)
        assertEquals("Category", draft.groupBy)
        assertEquals("total", draft.mode)
        assertEquals("Monthly", draft.interval)
        assertEquals("Last 3 months", draft.dateRange)
        assertNull(draft.startDate)
        assertEquals(request.text, draft.name)
        assertTrue(draft.conditions.isEmpty())
        assertTrue(draft.dateRange in CustomReportOptions.DATE_RANGES)
    }

    @Test
    fun `chart type decides the mode the builder would use`() {
        assertEquals("total", built("""{"chart":"donut","over_time":true}""").mode)
        assertEquals("time", built("""{"chart":"stacked"}""").mode)
        assertEquals("time", built("""{"chart":"bar","over_time":true}""").mode)
        assertEquals("time", built("""{"chart":"bar","group_by":"interval"}""").mode)
        assertEquals("total", built("""{"chart":"bar"}""").mode)
    }

    @Test
    fun `fixed dates are used only when both are valid and in order`() {
        val draft = built("""{"start":"2026-01-01","end":"2026-06-30"}""")
        assertTrue(draft.dateStatic)
        assertEquals("2026-01-01", draft.toReport().startDate)
        assertEquals("2026-06-30", draft.toReport().endDate)
        assertFalse(built("""{"start":"2026-06-30","end":"2026-01-01"}""").dateStatic)
        assertFalse(built("""{"start":"2026-01-01"}""").dateStatic)
    }

    @Test
    fun `names with no match or a shared name are left out and reported`() {
        val draft = built("""{"categories":["Dining","Travel","Gifts"],"category_groups":["Food"],"accounts":["Savings"]}""")
        assertEquals(listOf("c-dining"), draft.categories.include)
        assertEquals(listOf("g-food"), draft.groups.include)
        assertTrue(draft.accounts.isEmpty)
        assertEquals(listOf("Travel", "Gifts", "Savings"), draft.unmatched)
    }

    @Test
    fun `unsupported requests and malformed replies are told apart`() {
        assertEquals(ReportDraftSearch.Result.Unsupported, ReportDraftSearch.parse("""{"unsupported":true}""", request))
        assertTrue(ReportDraftSearch.parse("```json\n{}\n```", request) is ReportDraftSearch.Result.Built)
        assertNull(ReportDraftSearch.parse("[]", request))
        assertNull(ReportDraftSearch.parse("{} trailing", request))
        assertNull(ReportDraftSearch.parse("not json", request))
    }
}
