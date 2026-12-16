package com.azimulkabir.actua.data.reports

import com.azimulkabir.actua.data.budget.model.ActualAccount
import com.azimulkabir.actua.data.budget.model.ActualAccountType
import com.azimulkabir.actua.data.budget.model.ActualTransaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

/** Report dashboard period navigation: live widgets follow the chosen period, nothing else moves. */
class DashboardPeriodTest {
    private val today = LocalDate.of(2026, 11, 20)

    @Test fun `the current month and year are live`() {
        assertTrue(DashboardPeriod.current(today).isCurrent(today))
        assertNull(DashboardPeriod.current(today).periodEnd(today))
        assertNull(DashboardPeriod.current(today, yearly = true).periodEnd(today))
    }

    @Test fun `an earlier month ends on its last day and an earlier year on December 31`() {
        assertEquals(LocalDate.of(2026, 2, 28), DashboardPeriod(YearMonth.of(2026, 2)).periodEnd(today))
        assertEquals(LocalDate.of(2025, 12, 31), DashboardPeriod(YearMonth.of(2025, 6), yearly = true).periodEnd(today))
    }

    @Test fun `stepping moves by month or year and never passes the current period`() {
        val november = DashboardPeriod.current(today)
        assertEquals(YearMonth.of(2026, 10), november.shifted(-1, today).month)
        assertEquals(november, november.shifted(1, today))
        assertEquals(YearMonth.of(2025, 12), DashboardPeriod(YearMonth.of(2026, 1)).shifted(-1, today).month)
        val year = DashboardPeriod(YearMonth.of(2026, 11), yearly = true)
        assertEquals(2025, year.shifted(-1, today).month.year)
        assertEquals(year, year.shifted(1, today))
    }

    @Test fun `labels name the month and year or just the year`() {
        assertEquals("Nov 2026", DashboardPeriod(YearMonth.of(2026, 11)).label(Locale.ENGLISH))
        assertEquals("2025", DashboardPeriod(YearMonth.of(2025, 3), yearly = true).label(Locale.ENGLISH))
    }

    private fun widget(type: String, meta: String?) = DashboardWidgetRow("w", type, meta)
    private fun report(static: Boolean, range: String?) = SavedReportRow(
        "r", "R", null, null, static, range, "Category", "Payment", false, false, false, null, "BarGraph", null, null, "Monthly",
    )

    @Test fun `only live date-based widgets move`() {
        assertTrue(CoreReportEngine.isPeriodLive(widget("summary-card", null), null))
        assertTrue(CoreReportEngine.isPeriodLive(widget("summary-card", """{"timeFrame":{"mode":"yearToDate"}}"""), null))
        assertTrue(CoreReportEngine.isPeriodLive(widget("cash-flow-card", """{"timeFrame":{"mode":"sliding-window"}}"""), null))
        assertFalse(CoreReportEngine.isPeriodLive(widget("summary-card", """{"timeFrame":{"mode":"static"}}"""), null))
        assertFalse(CoreReportEngine.isPeriodLive(widget("summary-card", """{"timeFrame":{"mode":"full"}}"""), null))
        assertFalse(CoreReportEngine.isPeriodLive(widget("balance-forecast-card", null), null))
        assertTrue(CoreReportEngine.isPeriodLive(widget("custom-report", null), report(false, "This month")))
        assertFalse(CoreReportEngine.isPeriodLive(widget("custom-report", null), report(true, null)))
        assertFalse(CoreReportEngine.isPeriodLive(widget("custom-report", null), report(false, "All time")))
    }

    private val accounts = listOf(
        ActualAccount("chk", "Checking", ActualAccountType.CHECKING, offBudget = false, closed = false, sortOrder = 1.0, balanceCents = 0),
    )

    private fun tx(id: String, date: Int, amount: Long) = ActualTransaction(
        id = id, accountId = "chk", date = date, amountCents = amount, payeeId = null, payeeName = null,
        categoryId = null, categoryName = null, notes = null, cleared = true, reconciled = false,
        transferId = null, isParent = false, parentId = null, tombstone = false, sortOrder = 0.0,
        importedPayee = null, scheduleId = null, transferAccountId = null,
    )

    @Test fun `a live summary shows the chosen month while a static one keeps its range`() {
        val rows = listOf(tx("a", 20260915, -1_000), tx("b", 20261105, -2_000))
        val widgets = listOf(
            widget("summary-card", null).copy(id = "live"),
            widget("summary-card", """{"timeFrame":{"mode":"static","start":"2026-11","end":"2026-11"}}""").copy(id = "static"),
        )
        fun value(periodEnd: LocalDate?, id: String) = CoreReportEngine.dashboards(
            listOf(DashboardPageRow("p", "Page")), widgets = { widgets }, transactions = rows,
            accounts = accounts, groups = emptyList(), today = today, periodEnd = periodEnd,
        ).single().widgets.first { it.id == id }.valueCents
        assertEquals(-2_000L, value(null, "live"))
        assertEquals(-1_000L, value(LocalDate.of(2026, 9, 30), "live"))
        assertEquals(-2_000L, value(LocalDate.of(2026, 9, 30), "static"))
    }
}
