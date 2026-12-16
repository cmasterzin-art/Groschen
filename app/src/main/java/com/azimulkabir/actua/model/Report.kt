package com.azimulkabir.actua.model

data class ReportMonth(
    val month: String,
    val incomeCents: Long,
    val expenseCents: Long,
) { val netCents: Long get() = incomeCents - expenseCents }

data class ReportCategory(
    val name: String,
    val spentCents: Long,
    /** Ids of the transactions that make up [spentCents], for read-only drill-down. */
    val transactionIds: List<String> = emptyList(),
    /** Optional income total for widgets (like Calendar and Cash Flow) that break down ins and outs. */
    val incomeCents: Long? = null,
    /** Optional expense total for widgets (like Calendar and Cash Flow) that break down ins and outs. */
    val expenseCents: Long? = null,
    /** Query definition to resolve contributing transactions on demand. */
    val drillDownQuery: DrillDownQuery? = null,
    /** For a category group in a two-ring donut: the categories that make up [spentCents]. */
    val children: List<ReportCategory> = emptyList(),
)

data class ReportPoint(
    val period: String,
    val primaryCents: Long,
    val secondaryCents: Long = 0,
    /** Ids of the transactions behind this point, for read-only drill-down. */
    val transactionIds: List<String> = emptyList(),
    /** Per-category breakdown of this point, for a `StackedBarGraph` saved report. */
    val segments: List<ReportCategory> = emptyList(),
    /** Running rolled-over balance for this point, e.g. Budget Analysis's carried-over leftover. */
    val tertiaryCents: Long = 0,
    /** Query definition to resolve contributing transactions for this point. */
    val drillDownQuery: DrillDownQuery? = null,
    /**
     * Budget Analysis overspending carried into this month: last month's negative category
     * balances for categories without rollover (upstream's `overspendingAdjustment`, as a positive amount).
     */
    val overspendingCents: Long = 0,
    /** Monte Carlo ending balances at the 10th, 25th, 50th, 75th and 90th percentile; empty for other widgets. */
    val percentileCents: List<Long> = emptyList(),
    /** True when this point is projected rather than posted, e.g. a Balance Forecast month after today. */
    val isForecast: Boolean = false,
)

data class ReportDashboardPage(
    val id: String,
    val name: String,
    val widgets: List<ReportWidget>,
)

enum class ReportWidgetKind {
    SUMMARY, NET_WORTH, CASH_FLOW, INCOME_EXPENSE, SPENDING, MARKDOWN,
    AGE_OF_MONEY, FORMULA, CUSTOM_REPORT, CALENDAR, CROSSOVER,
    BUDGET_ANALYSIS, SANKEY, BALANCE_FORECAST, MONTE_CARLO, MISSING_REPORT, UNSUPPORTED,
}

data class ReportWidget(
    val id: String,
    val kind: ReportWidgetKind,
    val name: String,
    val valueCents: Long? = null,
    val percentage: Double? = null,
    val comparisonCents: Long? = null,
    val points: List<ReportPoint> = emptyList(),
    val categories: List<ReportCategory> = emptyList(),
    val markdown: String? = null,
    val sourceType: String? = null,
    /** Saved-report presentation hint (`DonutGraph`, `BarGraph`, ...). */
    val graphType: String? = null,
    val subtitle: String? = null,
    /** Saved report charts value per interval rather than per group. */
    val timeMode: Boolean = false,
    /** Ids of the transactions behind [valueCents], for widgets with no per-point breakdown (e.g. Spending). */
    val valueTransactionIds: List<String> = emptyList(),
    /** Ids of the transactions behind [comparisonCents]. */
    val comparisonTransactionIds: List<String> = emptyList(),
    /** Query definition behind [valueCents]. */
    val valueDrillDownQuery: DrillDownQuery? = null,
    /** Query definition behind [comparisonCents]. */
    val comparisonDrillDownQuery: DrillDownQuery? = null,
    /** Rolled-over balance for the widget's final point, e.g. Budget Analysis's carried-over leftover. */
    val balanceCents: Long? = null,
    /** Total and per-interval average for a saved custom report; null for every other widget kind. */
    val summary: ReportSummary? = null,
    /** First column of the Calendar widget's week, the synced `firstDayOfWeekIdx` (0 = Sunday). */
    val weekStart: Int = 0,
    /** Markdown widget's `text_align`: `left`, `center` or `right`. */
    val textAlign: String? = null,
    /** Id of the underlying saved custom report, if this widget represents one. */
    val customReportId: String? = null,
    /** Balance Forecast's `yAxisBase = Zero-Based`: the chart's value axis always includes zero. */
    val zeroBasedAxis: Boolean = false,
    /** The layered chart behind a Sankey widget; null for every other widget kind. */
    val sankey: SankeyDiagram? = null,
    /** Saved report's `show_trend_lines`: overlay a trend line on its line chart. */
    val showTrendLines: Boolean = false,
    /**
     * Balance Forecast's compared lines (`series`, upstream #9209): one forecast per named line, each
     * with its own accounts and conditions. Empty for a single-line forecast, which uses [points].
     */
    val lines: List<ReportLine> = emptyList(),
    /** Balance Forecast's largest scheduled inflows and outflows (upstream #9208); null for other widgets. */
    val forecastBreakdown: ForecastBreakdown? = null,
    /** Largest category changes for a Spending card that compares two actual periods. */
    val spendingChanges: List<SpendingCategoryChange> = emptyList(),
)

data class SpendingCategoryChange(
    val categoryName: String?,
    val current: ReportCategory,
    val comparison: ReportCategory,
) {
    val changeCents: Long get() = current.spentCents - comparison.spentCents
}

/** One schedule's net scheduled change in a Balance Forecast, summed over [count] occurrences. */
data class ForecastContributor(
    val scheduleId: String,
    val scheduleName: String,
    val amountCents: Long,
    val count: Int,
    val isTransfer: Boolean,
    val isAccountless: Boolean,
)

/** What drives a Balance Forecast: the opening balance, recorded and scheduled changes, and the largest schedules. */
data class ForecastBreakdown(
    val openingCents: Long,
    val recordedNetCents: Long,
    val scheduledNetCents: Long,
    val endingCents: Long,
    val inflows: List<ForecastContributor>,
    val outflows: List<ForecastContributor>,
    val internalTransferCount: Int,
)

/** One named line of a Balance Forecast comparison. [endingCents] is its final balance, [lowCents] its lowest. */
data class ReportLine(
    val name: String,
    val points: List<ReportPoint>,
    val endingCents: Long,
    val lowCents: Long,
)

/** What a custom report's Summary totals, mirroring the labels in upstream `ReportSummary.tsx`. */
enum class ReportSummaryKind { SPENDING, DEPOSITS, BUDGETED, NET_PAYMENT, NET_DEPOSIT }

/**
 * Actual's custom-report Summary panel: the total for the report's range and its average per
 * interval (`Math.round(total / intervalsCount)`), both in integer cents.
 */
data class ReportSummary(
    val kind: ReportSummaryKind,
    val totalCents: Long,
    val averageCents: Long,
    /** Intervals in the report's date range, counted inclusively like upstream's `rangeInclusive`. */
    val intervalCount: Int,
    /** The saved report's interval: `Daily`, `Weekly`, `Monthly`, `Quarterly` or `Yearly`. */
    val interval: String,
)

/** Viewer-side override applied on top of a saved report's own settings; never written back. */
data class ReportViewFilter(
    val datePreset: String? = null,
    val accountIds: Set<String> = emptySet(),
    val categoryGroupIds: Set<String> = emptySet(),
    /** Adds off-budget accounts on top of what the report itself includes. */
    val includeOffBudget: Boolean = false,
) {
    val isDefault: Boolean get() =
        datePreset == null && accountIds.isEmpty() && categoryGroupIds.isEmpty() && !includeOffBudget

    companion object {
        val datePresets = listOf(
            "This month", "Last month", "Last 3 months", "Last 6 months", "Last 12 months",
            "Year to date", "Last year", "All time",
        )
    }
}

/**
 * Viewer-side time range for a widget's full-screen view. It only changes what is computed for that
 * view; it is never written back to the synced Actual widget settings.
 */
enum class ReportRange(val label: String, val preset: String, val months: Int? = null) {
    THREE_MONTHS("3 months", "Last 3 months", 3),
    SIX_MONTHS("6 months", "Last 6 months", 6),
    TWELVE_MONTHS("12 months", "Last 12 months", 12),
    YEAR_TO_DATE("Year to date", "Year to date"),
    ALL_TIME("All time", "All time"),
    LAST_MONTH("Last month", "Last month"),
    LAST_YEAR("Last year", "Last year"),
    PRIOR_YEAR_TO_DATE("Prior YTD", "Prior YTD"),
    ;

    companion object {
        val dashboardOptions = listOf(THREE_MONTHS, SIX_MONTHS, TWELVE_MONTHS, YEAR_TO_DATE, ALL_TIME)
        val incomeBreakdownOptions = listOf(
            LAST_MONTH, THREE_MONTHS, SIX_MONTHS, TWELVE_MONTHS, YEAR_TO_DATE, LAST_YEAR, PRIOR_YEAR_TO_DATE, ALL_TIME,
        )
    }
}

data class ReportAccountOption(val id: String, val name: String)

data class ReportSnapshot(
    val months: List<ReportMonth>,
    val categories: List<ReportCategory>,
    val netWorthCents: Long,
    val dashboards: List<ReportDashboardPage> = emptyList(),
    val accountOptions: List<ReportAccountOption> = emptyList(),
    val groupOptions: List<ReportAccountOption> = emptyList(),
) {
    val current: ReportMonth? get() = months.lastOrNull()
}
