package com.azimulkabir.actua.model

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Divides a split transaction's total across its lines (issue #1376). Amounts are sizes in integer cents,
 * as split lines store them; the parent's expense or income sign is applied separately, so the same
 * division works for both. The lines always add up to exactly [totalCents].
 */
object SplitDivision {

    /**
     * [totalCents] in [lines] equal shares. When it does not divide evenly, the leftover cents go one each
     * to the first lines, so 10.00 in three is 3.34, 3.33, 3.33.
     */
    fun evenly(totalCents: Long, lines: Int): List<Long> {
        require(lines > 0) { "lines must be positive" }
        require(totalCents >= 0) { "totalCents must not be negative" }
        val share = totalCents / lines
        val leftover = (totalCents % lines).toInt()
        return List(lines) { index -> share + if (index < leftover) 1 else 0 }
    }

    /**
     * [totalCents] by [percents], which must each be positive and add up to exactly 100, or null otherwise.
     *
     * Each line first gets its exact share rounded down to a cent. The cents left over go one each to the
     * lines whose share lost the most in that rounding; equal losses go to the earlier line. So 10.00 at
     * 50/25/25 is 5.00, 2.50, 2.50, and 0.10 at 33.33/33.33/33.34 is 0.03, 0.03, 0.04.
     */
    fun byPercentages(totalCents: Long, percents: List<BigDecimal>): List<Long>? {
        if (percents.isEmpty() || totalCents < 0) return null
        if (percents.any { it.signum() <= 0 }) return null
        if (percents.fold(BigDecimal.ZERO, BigDecimal::add).compareTo(HUNDRED) != 0) return null
        val exact = percents.map { BigDecimal.valueOf(totalCents).multiply(it) }
        val floors = exact.map { it.divide(HUNDRED, 0, RoundingMode.FLOOR).longValueExact() }
        val remainders = exact.zip(floors) { value, floor -> value.subtract(BigDecimal.valueOf(floor).multiply(HUNDRED)) }
        val leftover = (totalCents - floors.sum()).toInt()
        val bonus = remainders.indices
            .sortedWith(compareByDescending<Int> { remainders[it] }.thenBy { it })
            .take(leftover)
            .toSet()
        return floors.mapIndexed { index, floor -> floor + if (index in bonus) 1 else 0 }
    }

    /**
     * The amounts for split lines after "Use budgeted amounts": each line takes its category's budgeted
     * amount from [budgetedByCategory] (keyed by the line's category), and a line with no category or no
     * positive budget keeps its current amount from [currentCents]. Null when no line has a budget to apply.
     */
    fun budgeted(categories: List<String>, currentCents: List<Long>, budgetedByCategory: Map<String, Long>): List<Long>? {
        require(categories.size == currentCents.size) { "one current amount per line" }
        var applied = false
        val amounts = categories.mapIndexed { index, category ->
            val budgeted = budgetedByCategory[category]?.takeIf { category.isNotBlank() && it > 0 }
            if (budgeted != null) applied = true
            budgeted ?: currentCents[index]
        }
        return amounts.takeIf { applied }
    }

    /** Equal percentages for [lines] lines, to two decimals and adding up to exactly 100, e.g. 33.34, 33.33, 33.33. */
    fun evenPercentages(lines: Int): List<BigDecimal> =
        evenly(10_000, lines).map { BigDecimal.valueOf(it, 2) }

    /** A percentage typed with `.` or `,` as the decimal separator, e.g. `33.3` or `12,5`, or null. */
    fun parsePercent(input: String): BigDecimal? {
        val text = input.trim().replace(',', '.')
        return if (DECIMAL.matches(text)) BigDecimal(text) else null
    }

    private val HUNDRED = BigDecimal(100)
    private val DECIMAL = Regex("""\d+(\.\d*)?|\.\d+""")
}
