package com.azimulkabir.actua.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/**
 * A category's on-budget transactions summed per day (signed, so spending is negative as in
 * Actual's `sum-amount`), with the date of its first transaction. It is the data behind the
 * "Average of previous weeks" automation, which needs days where [BudgetHistory] has months.
 */
data class WeeklySpendingHistory(
    val dailyCents: Map<LocalDate, Long>,
    val firstActivity: LocalDate?,
)

/**
 * Upstream `getCategoryWeeklyAverage` and the weekly branch of `runAverage`
 * (`weekly-average.ts`, `category-template-context.ts`).
 */
object WeeklyAverage {
    /** First and last day of the averaging window, both inclusive. */
    data class Window(val start: LocalDate, val end: LocalDate, val numWeeks: Int)

    /**
     * The [numWeeks] complete 7-day weeks right before [month] starts. For a month that has not
     * started the window ends yesterday instead, so it never holds today or the future.
     */
    fun window(month: YearMonth, numWeeks: Int, today: LocalDate): Window {
        val monthStart = month.atDay(1)
        val endExclusive = if (monthStart.isBefore(today)) monthStart else today
        return Window(endExclusive.minusDays(numWeeks * 7L), endExclusive.minusDays(1), numWeeks)
    }

    /**
     * Drops whole weeks that end before the first transaction, keeping the week that holds it, or
     * null when the category has no activity in the window.
     */
    fun trim(window: Window, firstActivity: LocalDate?): Window? {
        if (firstActivity == null || firstActivity.isAfter(window.end)) return null
        val daysWithActivity = ChronoUnit.DAYS.between(firstActivity, window.end) + 1
        val weeks = minOf(window.numWeeks.toLong(), (daysWithActivity + 6) / 7).toInt()
        return Window(window.end.minusDays(weeks * 7L - 1), window.end, weeks)
    }

    /** The signed average per week (not rounded), 0 when there is nothing to average. */
    fun averageCents(history: WeeklySpendingHistory?, month: YearMonth, numWeeks: Int, today: LocalDate): Double {
        history ?: return 0.0
        val window = trim(window(month, numWeeks, today), history.firstActivity) ?: return 0.0
        val total = history.dailyCents.entries
            .filter { !it.key.isBefore(window.start) && !it.key.isAfter(window.end) }
            .sumOf { it.value }
        return total.toDouble() / window.numWeeks
    }

    /** How many times [weekday] falls in [month]: always 4 or 5. */
    fun countWeekday(month: YearMonth, weekday: DayOfWeek): Int =
        generateSequence(month.atDay(1)) { it.plusDays(1) }
            .takeWhile { YearMonth.from(it) == month }
            .count { it.dayOfWeek == weekday }

    /** Lower-case English name as stored in `goal_def` (`monday` … `sunday`). */
    fun weekdayOf(name: String): DayOfWeek? =
        DayOfWeek.entries.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }
}
