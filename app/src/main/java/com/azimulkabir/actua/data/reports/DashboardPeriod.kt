package com.azimulkabir.actua.data.reports

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The period a report dashboard is being viewed in, chosen with its arrows and picker. It only moves
 * what live widgets are computed against; it is never written to the synced dashboard or reports.
 * [month] is the selected month (its year in [yearly] mode), and the period never goes past today's.
 */
data class DashboardPeriod(val month: YearMonth, val yearly: Boolean = false) {
    /** True when the period holds [today], so the dashboard is shown live. */
    fun isCurrent(today: LocalDate): Boolean =
        if (yearly) month.year >= today.year else !month.isBefore(YearMonth.from(today))

    /** The day live widgets treat as today, or null for the current period. */
    fun periodEnd(today: LocalDate): LocalDate? = when {
        isCurrent(today) -> null
        yearly -> LocalDate.of(month.year, 12, 31)
        else -> month.atEndOfMonth()
    }

    /** One period back ([delta] -1) or forward (+1); never later than the current period. */
    fun shifted(delta: Int, today: LocalDate): DashboardPeriod {
        val moved = if (yearly) month.plusYears(delta.toLong()) else month.plusMonths(delta.toLong())
        val latest = YearMonth.from(today)
        return copy(month = if (moved.isAfter(latest)) latest else moved)
    }

    fun label(locale: Locale = Locale.getDefault()): String =
        if (yearly) month.year.toString()
        else month.format(DateTimeFormatter.ofPattern("MMM yyyy", locale))

    companion object {
        fun current(today: LocalDate, yearly: Boolean = false) = DashboardPeriod(YearMonth.from(today), yearly)
    }
}
