package com.azimulkabir.actua.data.forecast

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ForecastCalculatorTest {
    private fun date(text: String) = LocalDate.parse(text)

    private fun run(today: String, available: Long, margin: Long = 0, vararg movements: Pair<String, Long>) =
        ForecastCalculator.calculate(date(today), available, margin, movements.map { ForecastMovement(date(it.first), it.second) })

    private fun ForecastCalculation.on(day: String) = days.single { it.date == date(day) }.let { it.conservativeCents to it.projectedCents }

    @Test fun workedExampleOfApril() {
        val result = run("2026-04-16", 120_000, 20_000, "2026-04-20" to -70_000L, "2026-04-21" to 100_000L)
        assertEquals(30_000L, result.freeCents)
        assertEquals(15, result.daysRemaining)
        assertEquals(2_000L, result.dailyAllowanceCents)
        assertEquals(70_000L, result.openOutflowCents)
        assertEquals(100_000L, result.expectedInflowCents)
        assertEquals(112_000L to 112_000L, result.on("2026-04-19"))
        assertEquals(40_000L to 40_000L, result.on("2026-04-20"))
        assertEquals(38_000L to 138_000L, result.on("2026-04-21"))
        assertEquals(20_000L to 120_000L, result.on("2026-04-30"))
        assertEquals(15, result.days.size)
        assertTrue(result.days.all { it.conservativeCents >= 20_000 })
        assertNull(result.firstRiskDate)
        assertEquals(0L, result.shortfallCents)
    }

    @Test fun afterTheIncomeArrives() {
        val result = run("2026-04-21", 140_000, 20_000)
        assertEquals(120_000L, result.freeCents)
        assertEquals(10, result.daysRemaining)
        assertEquals(12_000L, result.dailyAllowanceCents)
    }

    @Test fun centsAlwaysRoundDown() {
        val result = run("2026-04-28", 10_000)
        assertEquals(3, result.daysRemaining)
        assertEquals(3_333L, result.dailyAllowanceCents)
        assertEquals(1L, result.days.last().conservativeCents)
    }

    @Test fun lastDayAndFebruary() {
        assertEquals(1, run("2026-04-30", 500).daysRemaining)
        assertEquals(500L, run("2026-04-30", 500).dailyAllowanceCents)
        assertEquals(28, run("2026-02-01", 0).daysRemaining)
        assertEquals(29, run("2028-02-01", 0).daysRemaining)
        assertEquals(date("2028-02-29"), run("2028-02-10", 0).days.last().date)
    }

    @Test fun shortMoneyNamesTheFirstDateAndTheGap() {
        val result = run("2026-04-16", 60_000, 20_000, "2026-04-18" to -30_000L, "2026-04-20" to -20_000L, "2026-04-20" to -5_000L, "2026-04-21" to 500_000L)
        assertEquals(0L, result.dailyAllowanceCents)
        assertEquals(date("2026-04-20"), result.firstRiskDate)
        assertEquals(15_000L, result.shortfallCents)
        assertEquals(5_000L to 5_000L, result.on("2026-04-20"))
        assertEquals(5_000L to 505_000L, result.on("2026-04-21"))
    }

    @Test fun negativeBalanceIsAtRiskToday() {
        val result = run("2026-04-16", -1_000)
        assertEquals(0L, result.dailyAllowanceCents)
        assertEquals(date("2026-04-16"), result.firstRiskDate)
        assertEquals(1_000L, result.shortfallCents)
    }

    @Test fun nothingLeftOverIsNotARisk() {
        val result = run("2026-04-16", 20_000, 20_000)
        assertEquals(0L, result.freeCents)
        assertEquals(0L, result.dailyAllowanceCents)
        assertNull(result.firstRiskDate)
        assertEquals(0L, result.shortfallCents)
    }

    @Test fun overdueCountsTodayAndTheNextMonthDoesNot() {
        val result = run("2026-04-16", 10_000, 0, "2026-04-02" to -4_000L, "2026-05-01" to -9_000L, "2026-04-02" to 7_000L)
        assertEquals(6_000L, result.freeCents)
        assertEquals(0L, result.expectedInflowCents)
        // An income that did not come on its date is not counted on any later one.
        assertEquals(5_600L to 5_600L, result.on("2026-04-16"))
    }
}
