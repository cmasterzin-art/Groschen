package com.azimulkabir.actua.data.reports

import com.azimulkabir.actua.data.budget.model.ActualCategory
import com.azimulkabir.actua.data.budget.model.ActualCategoryGroup
import com.azimulkabir.actua.data.budget.model.ActualTransaction
import com.azimulkabir.actua.data.home.MonthStartRule
import com.azimulkabir.actua.data.home.StartDayAdjustment
import com.azimulkabir.actua.model.ReportRange
import com.azimulkabir.actua.model.ReportWidgetKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class IncomeBreakdownTest {
    private val marker = """{"name":"Household flows","content":"placeholder — extension will render here"}"""
    private val groups = listOf(
        ActualCategoryGroup("income", "Income", true, false, 0.0, listOf(
            ActualCategory("salary", "Salary", "income", true, false, 0.0),
        )),
        ActualCategoryGroup("living", "Living", false, false, 1.0, listOf(
            ActualCategory("rent", "Rent", "living", false, false, 0.0),
            ActualCategory("refunds", "Refunds", "living", false, true, 1.0),
        )),
    )

    private fun tx(id: String, date: Int, cents: Long, category: String?, payee: String? = "employer") =
        ActualTransaction(
            id = id, date = date, amountCents = cents, categoryId = category, accountId = "checking",
            payeeId = payee, payeeName = payee?.let { "Employer" }, categoryName = null, notes = null,
            cleared = true, reconciled = false, transferId = null, isParent = false, parentId = null,
            tombstone = false, sortOrder = null, importedPayee = null, scheduleId = null, transferAccountId = null,
        )

    private fun dashboard(
        rows: List<ActualTransaction> = emptyList(),
        monthStart: MonthStartRule = MonthStartRule.CALENDAR_MONTH,
        range: ReportRange? = null,
        meta: String = marker,
    ) = CoreReportEngine.dashboards(
        listOf(DashboardPageRow("page", "Dashboard")),
        widgets = { listOf(DashboardWidgetRow("widget", "markdown-card", meta)) },
        transactions = rows, accounts = emptyList(), groups = groups,
        today = LocalDate.of(2026, 5, 20), monthStart = monthStart, range = range,
    ).single().widgets.single()

    @Test fun `recognizes the saved marker regardless of title and preserves ordinary Text cards`() {
        val report = dashboard()
        assertEquals(ReportWidgetKind.SANKEY, report.kind)
        assertEquals("Household flows", report.name)
        assertEquals("2026-05-01 - 2026-05-31", report.subtitle)
        assertTrue(report.sankey!!.isEmpty)

        val ordinary = dashboard(meta = """{"name":"Income Breakdown","content":"Meeting notes"}""")
        assertEquals(ReportWidgetKind.MARKDOWN, ordinary.kind)
        assertEquals("Meeting notes", ordinary.markdown)
    }

    @Test fun `nets split lines refunds and payee adjustments within the adjusted pay period`() {
        val rows = listOf(
            tx("before", 20260423, 90_000, "salary"),
            tx("salary", 20260424, 90_000, "salary"),
            tx("adjustment", 20260501, -10_000, "salary"),
            tx("no payee", 20260501, 10_000, "salary", payee = null),
            tx("negative payee", 20260501, -2_000, "salary", payee = "other"),
            tx("split parent", 20260524, -50_000, "rent").copy(isParent = true),
            tx("rent", 20260524, -40_000, "rent").copy(parentId = "split parent"),
            tx("refund", 20260524, 2_000, "refunds").copy(parentId = "split parent"),
            tx("deleted", 20260524, -1_000, "rent").copy(tombstone = true),
            tx("uncategorized", 20260524, -1_000, null),
            tx("after", 20260525, -10_000, "rent"),
        )
        val report = dashboard(rows, MonthStartRule(25, StartDayAdjustment.PREVIOUS_WORKING_DAY))
        assertEquals("2026-04-24 - 2026-05-24", report.subtitle)
        assertEquals(82_000L, report.valueCents)
        assertEquals(40_000L, report.comparisonCents)
        val diagram = requireNotNull(report.sankey)
        val flows = diagram.links.associate { (from, to, cents) ->
            (diagram.nodes[from].key to diagram.nodes[to].key) to cents
        }
        assertEquals(mapOf(
            ("payee-employer" to "income") to 80_000L,
            ("category-refunds" to "income") to 2_000L,
            ("income" to "group-living") to 40_000L,
            ("group-living" to "category-rent") to 40_000L,
            ("income" to "net-gain") to 42_000L,
        ), flows)
        val query = requireNotNull(diagram.nodes.single { it.key == "payee-employer" }.drillDownQuery)
        assertEquals("employer", query.payeeId)
        assertEquals(setOf("salary"), query.categoryIds)
        assertEquals(20260424, query.startDate)
        assertEquals(20260524, query.endDate)
        assertNull(diagram.nodes.single { it.key == "net-gain" }.drillDownQuery)
    }

    @Test fun `expanded date presets use the same period rule and balance net losses`() {
        val dates = MonthStartRule(25)
        val rows = listOf(tx("prior rent", 20260325, -20_000, "rent"), tx("rent", 20260501, -50_000, "rent"))
        val prior = dashboard(rows, dates, ReportRange.LAST_MONTH)
        assertEquals("2026-03-25 - 2026-04-24", prior.subtitle)
        assertEquals(0L, prior.valueCents)
        assertEquals(20_000L, prior.comparisonCents)
        assertEquals(20_000L, prior.sankey!!.nodes.single { it.key == "net-loss" }.valueCents)
        val rolling = dashboard(rows, dates, ReportRange.THREE_MONTHS)
        assertEquals("2026-02-25 - 2026-05-24", rolling.subtitle)
        assertEquals(70_000L, rolling.comparisonCents)
        assertEquals("2026-01-01 - 2026-05-31", dashboard(rows, dates, ReportRange.YEAR_TO_DATE).subtitle)
    }
}
