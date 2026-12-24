package com.azimulkabir.actua.data.forecast

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** Money expected to move on a day: negative when it leaves. Integer cents. */
data class ForecastMovement(val date: LocalDate, val cents: Long)

/** The balance at the end of [date], with the suggested spending already taken out. */
data class ForecastDay(
    val date: LocalDate,
    /** Counts only the money already there. */
    val conservativeCents: Long,
    /** Also counts each expected income from its own date on. */
    val projectedCents: Long,
)

data class ForecastCalculation(
    val availableCents: Long,
    val marginCents: Long,
    /** What is still to be paid until the end of the month, positive. */
    val openOutflowCents: Long,
    val expectedInflowCents: Long,
    /** Available minus what is to be paid minus the margin; negative when money is short. */
    val freeCents: Long,
    /** Today included. */
    val daysRemaining: Int,
    val dailyAllowanceCents: Long,
    /** The first day the balance falls below the margin, spending nothing at all. */
    val firstRiskDate: LocalDate?,
    /** What is missing to cover every commitment and the margin. */
    val shortfallCents: Long,
    val days: List<ForecastDay>,
)

/**
 * How much can be spent each day until the end of the month. Pure and in integer cents. An income that has
 * not arrived never raises the suggestion: it only shows in [ForecastDay.projectedCents]. Without `suggest`
 * (something is in doubt) the days are simulated with no spending at all.
 */
object ForecastCalculator {
    fun calculate(today: LocalDate, availableCents: Long, marginCents: Long, movements: List<ForecastMovement>, suggest: Boolean = true): ForecastCalculation {
        val end = YearMonth.from(today).atEndOfMonth()
        val daysRemaining = (ChronoUnit.DAYS.between(today, end) + 1).toInt()
        val dates = (0L until daysRemaining).map(today::plusDays)
        // What was due before today and is still open has to leave now.
        val outflows = movements.filter { it.cents < 0 && it.date <= end }.groupBy { maxOf(it.date, today) }.mapValues { (_, list) -> -list.sumOf { it.cents } }
        val inflows = movements.filter { it.cents > 0 && it.date in today..end }.groupBy { it.date }.mapValues { (_, list) -> list.sumOf { it.cents } }

        fun simulate(daily: Long): List<ForecastDay> {
            var conservative = availableCents
            var expected = 0L
            return dates.map { date ->
                conservative -= (outflows[date] ?: 0) + daily
                expected += inflows[date] ?: 0
                ForecastDay(date, conservative, conservative + expected)
            }
        }

        val still = simulate(0)
        val openOutflow = outflows.values.sum()
        val free = availableCents - openOutflow - marginCents
        val risk = still.firstOrNull { it.conservativeCents < marginCents }
        val allowance = if (!suggest || risk != null || free <= 0) 0 else free / daysRemaining
        val days = if (allowance == 0L) still else simulate(allowance)
        check(risk != null || days.all { it.conservativeCents >= marginCents }) { "The suggestion would break the margin" }
        return ForecastCalculation(
            availableCents = availableCents, marginCents = marginCents, openOutflowCents = openOutflow, expectedInflowCents = inflows.values.sum(),
            freeCents = free, daysRemaining = daysRemaining, dailyAllowanceCents = allowance, firstRiskDate = risk?.date,
            shortfallCents = maxOf(0, marginCents - still.minOf { it.conservativeCents }), days = days,
        )
    }
}
