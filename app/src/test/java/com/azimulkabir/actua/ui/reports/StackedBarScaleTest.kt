package com.azimulkabir.actua.ui.reports

import com.azimulkabir.actua.model.ReportCategory
import com.azimulkabir.actua.model.ReportPoint
import org.junit.Assert.assertEquals
import org.junit.Test

class StackedBarScaleTest {
    private fun point(vararg cents: Long) = ReportPoint(
        "2026-01", cents.sum(),
        segments = cents.mapIndexed { i, c -> ReportCategory("c$i", c, emptyList()) },
    )

    @Test
    fun mixedSignStacksFitWithinTheChart() {
        val points = listOf(point(100_000, -20_000, -30_000), point(80_000, -60_000))
        val scale = StackedBarScale.of(points)
        assertEquals(100_000L, scale.positiveMax)
        assertEquals(60_000L, scale.negativeMax)
        val tallest = points.maxOf { p ->
            p.segments.filter { it.spentCents >= 0 }.sumOf { scale.fraction(it.spentCents).toDouble() } +
                p.segments.filter { it.spentCents < 0 }.sumOf { scale.fraction(it.spentCents).toDouble() }
        }
        assertEquals(true, tallest <= 1.0 + 1e-6)
        assertEquals(100_000f / 160_000f, scale.zeroFraction, 1e-6f)
    }

    @Test
    fun allPositiveSitsOnTheBottomEdge() {
        val scale = StackedBarScale.of(listOf(point(5_000, 5_000)))
        assertEquals(1f, scale.zeroFraction, 0f)
        assertEquals(0.5f, scale.fraction(5_000), 1e-6f)
    }

    @Test
    fun allNegativeStacksGrowUpFromTheBottomEdge() {
        val scale = StackedBarScale.of(listOf(point(-1_000, -3_000)))
        assertEquals(1f, scale.zeroFraction, 0f)
        assertEquals(true, scale.growsUp(-1_000))
        assertEquals(0.25f, scale.fraction(-1_000), 1e-6f)
    }

    @Test
    fun emptyDataDoesNotDivideByZero() {
        val scale = StackedBarScale.of(listOf(point(0)))
        assertEquals(0f, scale.fraction(0), 0f)
    }
}
