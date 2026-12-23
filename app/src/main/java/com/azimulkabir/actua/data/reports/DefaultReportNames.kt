package com.azimulkabir.actua.data.reports

import androidx.annotation.StringRes
import com.azimulkabir.actua.R

/** Names Actual gives its default dashboard and cards. Shown in the app's language while the user has not renamed them. */
object DefaultReportNames {
    @StringRes
    fun of(name: String): Int? = when (name) {
        "Main" -> R.string.report_main
        "Dashboard" -> R.string.report_dashboard
        "Total Income (YTD)" -> R.string.report_income_ytd
        "Total Expenses (YTD)" -> R.string.report_expenses_ytd
        "Avg Per Month" -> R.string.report_avg_month
        "Avg Per Transaction" -> R.string.report_avg_transaction
        "This Month" -> R.string.report_this_month
        "Budget Overview" -> R.string.report_budget_overview
        "3-Month Average" -> R.string.report_average_3
        "Transaction Calendar" -> R.string.report_calendar
        "Recent Net Worth Change" -> R.string.report_worth_change
        "Income vs expenses" -> R.string.report_income_expenses
        "Net Worth" -> R.string.report_net_worth
        "Cash Flow" -> R.string.report_cash_flow
        "Spending" -> R.string.report_spending
        "Summary" -> R.string.report_summary
        "Notes" -> R.string.report_notes
        "Calendar" -> R.string.report_calendar_card
        "Budget Analysis" -> R.string.report_budget_analysis
        "Balance Forecast" -> R.string.report_forecast
        "Age of Money" -> R.string.report_age
        "Custom Report" -> R.string.report_custom
        else -> null
    }
}
