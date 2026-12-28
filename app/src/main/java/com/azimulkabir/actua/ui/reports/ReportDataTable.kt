package com.azimulkabir.actua.ui.reports

import com.azimulkabir.actua.model.ReportCategory
import com.azimulkabir.actua.model.ReportPoint
import com.azimulkabir.actua.model.ReportWidget
import com.azimulkabir.actua.model.ReportWidgetKind
import java.util.Locale

/** One row of a widget's data table; [drill] opens its transactions when it has any. */
data class ReportTableRow(val cells: List<String>, val drill: ReportCategory? = null) {
    val canDrill: Boolean get() = drill != null && (drill.drillDownQuery != null || drill.transactionIds.isNotEmpty())
}

/** Exact figures behind a chart: the accessible way to read it, with one row per period or category. */
data class ReportDataTable(val headers: List<String>, val rows: List<ReportTableRow>)

/**
 * The table for [widget], or null when it has no figures worth tabulating (notes, missing widgets).
 * [money] formats cents the way the rest of the screen does. With [csv] the table is for export:
 * numbers are locale-neutral and unit-free (the unit moves into the header), and the rows are
 * otherwise identical to the ones shown, so an export matches the report.
 */
fun reportDataTable(widget: ReportWidget, money: (Long) -> String, csv: Boolean = false): ReportDataTable? {
    fun number(pattern: String, value: Double) =
        if (csv) String.format(Locale.ROOT, pattern, value) else pattern.format(value)
    fun pointDrill(point: ReportPoint, name: String, spent: Long) = ReportCategory(
        name, spent, point.transactionIds, drillDownQuery = point.drillDownQuery,
    )
    fun periodRows(build: (ReportPoint) -> ReportTableRow) = widget.points.map(build)

    return when (widget.kind) {
        ReportWidgetKind.BALANCE_FORECAST -> if (widget.lines.isNotEmpty()) {
            // Compared lines: one column per line, aligned by period.
            val periods = widget.lines.flatMap { line -> line.points.map { it.period } }.distinct().sorted()
            ReportDataTable(
                listOf("Period") + widget.lines.mapIndexed { index, line -> line.name.ifBlank { "Line ${index + 1}" } },
                periods.map { period ->
                    ReportTableRow(listOf(period.take(10)) + widget.lines.map { line ->
                        line.points.firstOrNull { it.period == period }?.let { money(it.primaryCents) }.orEmpty()
                    })
                },
            )
        } else ReportDataTable(
            listOf("Period", "Value"),
            periodRows { p -> ReportTableRow(listOf(p.period.take(10), money(p.primaryCents)), pointDrill(p, p.period.take(10), p.primaryCents)) },
        )
        ReportWidgetKind.NET_WORTH -> ReportDataTable(
            listOf("Period", "Value"),
            periodRows { p -> ReportTableRow(listOf(p.period.take(10), money(p.primaryCents)), pointDrill(p, p.period.take(10), p.primaryCents)) },
        )
        ReportWidgetKind.AGE_OF_MONEY -> ReportDataTable(
            listOf("Period", if (csv) "Age (days)" else "Age"),
            periodRows { p -> ReportTableRow(listOf(p.period.take(10), if (csv) "${p.primaryCents}" else "${p.primaryCents} days")) },
        )
        ReportWidgetKind.CASH_FLOW, ReportWidgetKind.INCOME_EXPENSE -> ReportDataTable(
            listOf("Period", "Income", "Expense", "Net"),
            periodRows { p ->
                val net = p.primaryCents - p.secondaryCents
                ReportTableRow(
                    listOf(p.period.take(7), money(p.primaryCents), money(p.secondaryCents), money(net)),
                    ReportCategory(
                        p.period.take(7), net, p.transactionIds, incomeCents = p.primaryCents,
                        expenseCents = p.secondaryCents, drillDownQuery = p.drillDownQuery,
                    ),
                )
            },
        )
        ReportWidgetKind.BUDGET_ANALYSIS -> ReportDataTable(
            listOf("Period", "Budgeted", "Spent", "Overspending", "Balance"),
            periodRows { p ->
                ReportTableRow(
                    listOf(p.period.take(7), money(p.primaryCents), money(p.secondaryCents), money(p.overspendingCents), money(p.tertiaryCents)),
                    ReportCategory("${p.period.take(7)} · Spent", p.secondaryCents, p.transactionIds,
                        expenseCents = p.secondaryCents, drillDownQuery = p.drillDownQuery),
                )
            },
        )
        ReportWidgetKind.CROSSOVER -> ReportDataTable(
            listOf("Period", "Investment income", "Monthly expenses"),
            periodRows { p -> ReportTableRow(listOf(p.period.take(7), money(p.primaryCents), money(p.secondaryCents))) },
        )
        ReportWidgetKind.MONTE_CARLO -> ReportDataTable(
            listOf("Period", "10th", "25th", "Median", "75th", "90th"),
            periodRows { p ->
                val bands = if (p.percentileCents.size == 5) p.percentileCents.map(money) else List(5) { if (csv) "" else "—" }
                ReportTableRow(listOf(p.period.take(7)) + bands)
            },
        )
        ReportWidgetKind.CALENDAR -> ReportDataTable(
            listOf("Date", "In", "Out", "Net"),
            periodRows { p ->
                val net = p.primaryCents - p.secondaryCents
                ReportTableRow(
                    listOf(p.period, money(p.primaryCents), money(p.secondaryCents), money(net)),
                    ReportCategory(p.period, net, p.transactionIds, incomeCents = p.primaryCents,
                        expenseCents = p.secondaryCents, drillDownQuery = p.drillDownQuery),
                )
            },
        )
        ReportWidgetKind.SANKEY -> ReportDataTable(
            listOf("Layer", "Name", "Amount"),
            widget.sankey?.nodes.orEmpty().filter { it.valueCents > 0 }.sortedBy { it.layer }.map { node ->
                ReportTableRow(
                    listOf(node.layer.title, node.name, money(node.valueCents)),
                    ReportCategory(node.name, node.valueCents, drillDownQuery = node.drillDownQuery),
                )
            },
        )
        ReportWidgetKind.SPENDING -> ReportDataTable(
            listOf("Period", "Amount"),
            listOfNotNull(
                widget.valueCents?.let {
                    ReportTableRow(listOf("This month", money(it)),
                        ReportCategory("This month", it, widget.valueTransactionIds, drillDownQuery = widget.valueDrillDownQuery))
                },
                widget.comparisonCents?.let {
                    ReportTableRow(listOf("Comparison", money(it)),
                        ReportCategory("Comparison", it, widget.comparisonTransactionIds, drillDownQuery = widget.comparisonDrillDownQuery))
                },
            ),
        )
        ReportWidgetKind.CUSTOM_REPORT -> {
            val categories = widget.categories.filter { it.spentCents != 0L }
            val total = categories.sumOf { kotlin.math.abs(it.spentCents) }.coerceAtLeast(1)
            if (categories.isNotEmpty()) ReportDataTable(
                listOf("Name", "Amount", if (csv) "Share (%)" else "Share"),
                categories.map { c ->
                    val share = number("%.1f", kotlin.math.abs(c.spentCents) * 100.0 / total)
                    ReportTableRow(listOf(c.name, money(c.spentCents), if (csv) share else "$share%"), c)
                },
            ) else ReportDataTable(
                listOf("Period", "Amount"),
                periodRows { p -> ReportTableRow(listOf(p.period.take(10), money(p.primaryCents)), pointDrill(p, p.period.take(10), p.primaryCents)) },
            )
        }
        ReportWidgetKind.SUMMARY, ReportWidgetKind.FORMULA -> ReportDataTable(
            listOf("Value"),
            listOfNotNull((widget.percentage?.let { "${number("%.2f", it)}%" } ?: widget.valueCents?.let(money))?.let {
                ReportTableRow(listOf(it))
            }),
        )
        ReportWidgetKind.MARKDOWN, ReportWidgetKind.MISSING_REPORT, ReportWidgetKind.UNSUPPORTED -> null
    }
}

/** Widget kinds whose data spans a time range the viewer can change in the full-screen view. */
fun isRangeable(kind: ReportWidgetKind): Boolean = when (kind) {
    ReportWidgetKind.NET_WORTH, ReportWidgetKind.CASH_FLOW, ReportWidgetKind.INCOME_EXPENSE,
    ReportWidgetKind.AGE_OF_MONEY, ReportWidgetKind.BUDGET_ANALYSIS, ReportWidgetKind.CALENDAR,
    ReportWidgetKind.SANKEY, ReportWidgetKind.CUSTOM_REPORT -> true
    else -> false
}

/** Widget kinds that offer the full-screen view. */
fun canExpand(kind: ReportWidgetKind): Boolean = when (kind) {
    ReportWidgetKind.MARKDOWN, ReportWidgetKind.MISSING_REPORT, ReportWidgetKind.UNSUPPORTED -> false
    else -> true
}
