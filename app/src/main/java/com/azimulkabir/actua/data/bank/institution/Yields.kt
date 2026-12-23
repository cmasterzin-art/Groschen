package com.azimulkabir.actua.data.bank.institution

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth

/** Where a yield figure comes from. A projection is never one of these: it is not money yet. */
enum class YieldSource {
    /** The bank listed the yield itself. */
    CONFIRMED,

    /** Groschen inferred it from a balance that grew with no movement. */
    ESTIMATED,
}

data class YieldRow(val accountId: String, val date: LocalDate, val cents: Long, val source: YieldSource)

data class YieldAmount(val confirmedCents: Long = 0, val estimatedCents: Long = 0) {
    val totalCents: Long get() = confirmedCents + estimatedCents
    operator fun plus(row: YieldRow) = if (row.source == YieldSource.CONFIRMED) copy(confirmedCents = confirmedCents + row.cents)
        else copy(estimatedCents = estimatedCents + row.cents)
}

data class YieldSummary(
    val today: YieldAmount,
    val lastSevenDays: YieldAmount,
    val month: YieldAmount,
    val previousMonth: YieldAmount,
    val year: YieldAmount,
    val all: YieldAmount,
    /** Oldest first, one entry per month up to the current one, at most twelve. */
    val byMonth: List<Pair<YearMonth, YieldAmount>>,
    /** Account id → everything it earned, largest first. */
    val byAccount: List<Pair<String, YieldAmount>>,
)

object Yields {
    fun summarize(rows: List<YieldRow>, today: LocalDate): YieldSummary {
        val past = rows.filter { it.date <= today }
        fun sum(filter: (YieldRow) -> Boolean) = past.filter(filter).fold(YieldAmount(), YieldAmount::plus)
        val month = YearMonth.from(today)
        val first = past.minOfOrNull { YearMonth.from(it.date) }
        val months = if (first == null) emptyList() else generateSequence(maxOf(first, month.minusMonths(11))) { it.plusMonths(1) }
            .takeWhile { it <= month }.toList()
        return YieldSummary(
            today = sum { it.date == today },
            lastSevenDays = sum { it.date > today.minusDays(7) },
            month = sum { YearMonth.from(it.date) == month },
            previousMonth = sum { YearMonth.from(it.date) == month.minusMonths(1) },
            year = sum { it.date.year == today.year },
            all = sum { true },
            byMonth = months.map { m -> m to sum { YearMonth.from(it.date) == m } },
            byAccount = past.groupBy { it.accountId }.map { (id, list) -> id to list.fold(YieldAmount(), YieldAmount::plus) }
                .sortedByDescending { it.second.totalCents },
        )
    }

    /**
     * Estimated rows a new confirmed yield replaces: those of the days it covers, after the previous
     * confirmed yield and up to its own date. What the bank confirmed takes their place, so the same
     * money is not booked twice. Dates are `YYYYMMDD`.
     */
    fun replacedEstimates(estimatedDays: Map<String, Int>, confirmedDay: Int, previousConfirmedDay: Int?): Set<String> =
        estimatedDays.filterValues { it <= confirmedDay && (previousConfirmedDay == null || it > previousConfirmedDay) }.keys
}

/** What a projection assumes; every value is shown next to the result. */
data class ProjectionInput(
    val principalCents: Long,
    /** Percent of the CDI, e.g. 100. Never assumed: the bank reports it or the user types it. */
    val cdiPercent: BigDecimal,
    /** CDI per business day in percent, as Banco Central publishes it (SGS series 12). */
    val cdiDailyPercent: BigDecimal,
    val businessDays: Int,
)

data class ProjectionResult(
    val grossCents: Long,
    /** Income tax for the holding time; IOF (first 29 days) is not included. */
    val taxCents: Long,
    val taxPercent: BigDecimal,
) {
    val netCents: Long get() = grossCents - taxCents
}

object YieldProjection {
    /** Compound daily growth over business days, with fixed-income tax by holding time (Lei 11.033/2004). */
    fun project(input: ProjectionInput): ProjectionResult {
        require(input.principalCents >= 0 && input.businessDays >= 0)
        require(input.cdiPercent.signum() >= 0 && input.cdiDailyPercent.signum() >= 0)
        val hundred = BigDecimal(100)
        val daily = input.cdiDailyPercent.divide(hundred, MC).multiply(input.cdiPercent, MC).divide(hundred, MC)
        val factor = BigDecimal.ONE.add(daily, MC).pow(input.businessDays, MC)
        val gross = BigDecimal(input.principalCents).multiply(factor.subtract(BigDecimal.ONE), MC).setScale(0, RoundingMode.HALF_UP).longValueExact()
        // Business days to calendar days, 252 to 365.
        val calendarDays = input.businessDays * 365L / 252L
        val rate = when {
            calendarDays <= 180 -> BigDecimal("22.5")
            calendarDays <= 360 -> BigDecimal("20")
            calendarDays <= 720 -> BigDecimal("17.5")
            else -> BigDecimal("15")
        }
        val tax = BigDecimal(gross).multiply(rate).divide(hundred).setScale(0, RoundingMode.HALF_UP).longValueExact()
        return ProjectionResult(gross, tax, rate)
    }

    /** The CDI per year over 252 business days, in percent, from its daily rate. */
    fun annualPercent(dailyPercent: BigDecimal): BigDecimal =
        BigDecimal.ONE.add(dailyPercent.divide(BigDecimal(100), MC), MC).pow(252, MC).subtract(BigDecimal.ONE)
            .multiply(BigDecimal(100)).setScale(2, RoundingMode.HALF_UP)

    private val MC = MathContext.DECIMAL64
}
