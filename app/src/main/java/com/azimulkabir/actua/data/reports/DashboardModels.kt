package com.azimulkabir.actua.data.reports

data class DashboardPageRow(val id: String, val name: String)
data class DashboardWidgetRow(
    val id: String,
    val type: String,
    val metaJson: String?,
    val width: Int = 12,
    val height: Int = 2,
    val x: Int = 0,
    val y: Int = 0,
)

/** Row of Actual's `custom_reports` table (a saved report); read-only in Actua. */
data class SavedReportRow(
    val id: String,
    val name: String,
    val startDate: String?,
    val endDate: String?,
    val dateStatic: Boolean,
    val dateRange: String?,
    val groupBy: String,
    val balanceType: String,
    val showOffBudget: Boolean,
    val showHidden: Boolean,
    val showUncategorized: Boolean,
    val selectedCategories: String?,
    val graphType: String,
    val conditions: String?,
    val conditionsOp: String?,
    val interval: String,
    /** `total` (one bar per group) or `time` (one bar per interval). */
    val mode: String = "total",
    /** `include_current`: live "Last N" ranges also cover the current week/month. */
    val includeCurrent: Boolean = false,
    /** `sort_by`: `asc`, `desc` (upstream's default), `name` or `budget`. */
    val sortBy: String = "desc",
    /** `show_empty`: list every group, including ones with no value. */
    val showEmpty: Boolean = false,
    /** `trim_intervals`: drop leading and trailing intervals with no value. */
    val trimIntervals: Boolean = false,
    /** Synced `metadata` JSON, which carries `tagScope` for a report grouped by tag. Never rewritten by Actua. */
    val metadata: String? = null,
    /** `show_trend_lines`: draw a least-squares trend line over a line chart. */
    val showTrendLines: Boolean = false,
)
