package com.azimulkabir.actua.data.reports

/** Choices the custom report builder offers, shared with the AI report draft so both stay in step. */
internal object CustomReportOptions {
    /** Actual's named live date ranges (`date_range`), in the builder's order. */
    val DATE_RANGES = listOf(
        "This month", "Last month", "This week", "Last week",
        "Current quarter", "Previous quarter", "Last 30 days",
        "Last 3 months", "Last 6 months", "Last 12 months",
        "Year to date", "Last year", "Prior year to date", "All time",
    )
}
