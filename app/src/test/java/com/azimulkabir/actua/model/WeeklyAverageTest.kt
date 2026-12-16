package com.azimulkabir.actua.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** #1800 (upstream #9405): the "Average of previous weeks" automation, with synthetic daily history. */
class WeeklyAverageTest {
    private val farFuture = LocalDate.of(2030, 1, 1)

    private fun history(first: LocalDate?, vararg days: Pair<LocalDate, Long>) =
        WeeklySpendingHistory(days.toMap(), first)

    @Test fun averagesTheCompleteWeeksJustBeforeTheMonth() {
        // Two weeks before 2016-11 are 2016-10-18..2016-10-31; the days either side are outside it.
        val history = history(
            LocalDate.of(2016, 10, 17),
            LocalDate.of(2016, 10, 17) to -100_000, LocalDate.of(2016, 10, 18) to -30_000,
            LocalDate.of(2016, 10, 31) to -10_100, LocalDate.of(2016, 11, 1) to -100_000,
        )

        assertEquals(-20_050.0, WeeklyAverage.averageCents(history, YearMonth.of(2016, 11), 2, farFuture), 0.0)
    }

    @Test fun aMonthThatHasNotStartedAveragesUpToYesterday() {
        val window = WeeklyAverage.window(YearMonth.of(2030, 6), 2, LocalDate.of(2030, 5, 15))

        assertEquals(LocalDate.of(2030, 5, 1), window.start)
        assertEquals(LocalDate.of(2030, 5, 14), window.end)
    }

    @Test fun weeksBeforeTheFirstTransactionAreLeftOut() {
        // 12 weeks asked, but the category's first transaction is 12 days before the window ends: 2 weeks.
        val first = LocalDate.of(2023, 12, 20)
        val history = history(first, first to -14_000)

        assertEquals(-7_000.0, WeeklyAverage.averageCents(history, YearMonth.of(2024, 1), 12, farFuture), 0.0)
        assertNull(WeeklyAverage.trim(WeeklyAverage.window(YearMonth.of(2024, 1), 12, farFuture), LocalDate.of(2024, 1, 5)))
        assertEquals(0.0, WeeklyAverage.averageCents(history(null), YearMonth.of(2024, 1), 12, farFuture), 0.0)
    }

    @Test fun budgetsTheWeeklyAverageForEveryWeekdayInTheMonth() {
        // January 2024 has five Mondays but only four Fridays.
        val category = category(history(LocalDate.of(2023, 1, 1), LocalDate.of(2023, 12, 10) to -100_000))
        fun budget(weekday: String) = target(weekday = weekday).suggestedBudget(category, "2024-01", today = farFuture)

        assertEquals(125_000L, budget("monday"))
        assertEquals(100_000L, budget("friday"))
        assertEquals(5, WeeklyAverage.countWeekday(YearMonth.of(2024, 1), DayOfWeek.MONDAY))
    }

    @Test fun adjustmentsApplyPerWeek() {
        val category = category(history(LocalDate.of(2023, 1, 1), LocalDate.of(2023, 12, 10) to -100_000))
        val percent = target(
            weekday = "friday", adjustmentType = BudgetTarget.AdjustmentType.PERCENT, adjustmentPercent = 10.0,
        ).suggestedBudget(category, "2024-01", today = farFuture)
        val fixed = target(
            weekday = "friday", adjustmentType = BudgetTarget.AdjustmentType.FIXED, adjustmentAmountCents = 1_000,
        ).suggestedBudget(category, "2024-01", today = farFuture)

        assertEquals(110_000L, percent)
        assertEquals(104_000L, fixed)
    }

    @Test fun plannerProposesTheWeeklyAverage() {
        val category = category(history(LocalDate.of(2023, 1, 1), LocalDate.of(2023, 12, 10) to -100_000))
        val preview = BudgetTemplatePlanner.preview(listOf(BudgetGroup("Food", listOf(category))), "2024-01")

        assertEquals(125_000L, preview.changes.single().proposedCents)
    }

    @Test fun roundTripsThroughGoalDefWithoutLoss() {
        val original = target(
            weekday = "friday", weeks = 8,
            adjustmentType = BudgetTarget.AdjustmentType.PERCENT, adjustmentPercent = -5.0,
        )
        val json = JSONObject(org.json.JSONArray(original.toGoalDef()).getJSONObject(0).toString())

        assertEquals("weeklyAverage", json.getString("type"))
        assertEquals(8, json.getInt("numWeeks"))
        assertEquals("friday", json.getString("weekday"))
        assertEquals(original, BudgetTarget.fromGoalDef(original.toGoalDef(), "ui"))
        val document = BudgetAutomationDocument.decode(BudgetAutomationDocument.encode(listOf(original)), "ui")
        assertEquals(listOf(original), document.supported)
        assertEquals(false, document.hasUnsupported)
    }

    @Test fun anUnreadableWeeklyAverageStaysUnsupportedInsteadOfBecomingZero() {
        val raw = """[{"directive":"template","type":"weeklyAverage","priority":1,"numWeeks":4,"weekday":"someday"}]"""
        val document = BudgetAutomationDocument.decode(raw, "ui")

        assertTrue(document.supported.isEmpty())
        assertEquals(listOf("weeklyAverage"), document.unsupportedTypes)
    }

    @Test fun parsesTheNoteDirective() {
        val parsed = BudgetNoteAutomationParser.parse("#template-2 average 12 weeks on Friday")

        assertTrue(parsed.valid)
        assertEquals(listOf(target(weekday = "friday", weeks = 12, priority = 2)), parsed.targets)
    }

    private fun target(
        weekday: String = "monday", weeks: Int = 4, priority: Int = 1,
        adjustmentType: BudgetTarget.AdjustmentType? = null,
        adjustmentPercent: Double? = null, adjustmentAmountCents: Long? = null,
    ) = BudgetTarget(
        BudgetTarget.Type.HISTORICAL, priority = priority,
        historicalMode = BudgetTarget.HistoricalMode.WEEKLY_AVERAGE, historicalWeeks = weeks, weekday = weekday,
        adjustmentType = adjustmentType, adjustmentPercent = adjustmentPercent, adjustmentAmountCents = adjustmentAmountCents,
    )

    private fun category(history: WeeklySpendingHistory) = BudgetCategory(
        name = "Food", assigned = 0, spent = 0, id = "food", weeklyHistory = history,
        automations = listOf(target()),
    )
}
