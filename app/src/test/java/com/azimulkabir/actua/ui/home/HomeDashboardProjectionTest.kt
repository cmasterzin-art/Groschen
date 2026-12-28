package com.azimulkabir.actua.ui.home

import com.azimulkabir.actua.data.home.MonthStartRule
import com.azimulkabir.actua.data.home.HomeSection
import com.azimulkabir.actua.data.home.HomeSummaryPeriod
import com.azimulkabir.actua.model.Account
import com.azimulkabir.actua.model.BudgetCategory
import com.azimulkabir.actua.model.BudgetGroup
import com.azimulkabir.actua.model.BudgetOverview
import com.azimulkabir.actua.model.CreditCardConfig
import com.azimulkabir.actua.model.CreditCardStatus
import com.azimulkabir.actua.model.ReportDashboardPage
import com.azimulkabir.actua.model.Transaction
import com.azimulkabir.actua.model.Type
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HomeDashboardProjectionTest {
    @Test fun keeps_authoritative_models_and_filters_only_local_favorites() {
        val favourite = BudgetCategory("Groceries", 0, 0, id = "groceries")
        val hidden = BudgetCategory("Hidden", 0, 0, id = "hidden", hidden = true)
        val checking = Account("Checking", 0, "checking", id = "checking")
        val closed = Account("Old", 0, "checking", id = "old", closed = true)
        // Repository transaction dates use Actual's undashed yyyyMMdd encoding.
        val september = Transaction("sep", "20260920", "Shop", "Groceries", "Checking", -20, false)
        val august = september.copy(id = "aug", date = "20260831")
        val overview = BudgetOverview(500, 200, 100, 400)

        val favoriteReport = ReportDashboardPage("net-worth", "Net Worth", emptyList())
        val otherReport = ReportDashboardPage("spending", "Spending", emptyList())

        val projection = HomeDashboardProjection.from(
            budgetOverview = overview,
            budgetGroups = listOf(BudgetGroup("Everyday", listOf(favourite, hidden))),
            accounts = listOf(checking, closed),
            reportDashboards = listOf(favoriteReport, otherReport),
            schedules = emptyList(),
            transactions = listOf(september, august),
            favoriteCategoryIds = setOf("groceries", "hidden"),
            favoriteAccountIds = setOf("checking", "old"),
            favoriteReportIds = setOf("net-worth"),
            month = "2026-09",
        )

        assertEquals(overview, projection.budgetOverview)
        assertEquals(listOf(favourite), projection.favoriteCategories)
        assertEquals(listOf(checking), projection.favoriteAccounts)
        assertEquals(listOf(favoriteReport), projection.favoriteReports)
        assertEquals(listOf(september), projection.monthTransactions)
        assertEquals(listOf(september, august), projection.recentTransactions)
    }

    @Test fun favorite_categories_respect_budget_visibility_settings() {
        val hidden = BudgetCategory("Hidden group favorite", 100, 0, id = "hidden")
        val spent = BudgetCategory("Spent favorite", 100, 100, id = "spent")
        val income = BudgetCategory("Income favorite", 100, 0, id = "income")
        val projection = HomeDashboardProjection.from(
            budgetOverview = BudgetOverview(null, 0, 0, 0),
            budgetGroups = listOf(
                BudgetGroup("Hidden", listOf(hidden), hidden = true),
                BudgetGroup("Everyday", listOf(spent)),
                BudgetGroup("Income", listOf(income), isIncome = true),
            ),
            accounts = emptyList(),
            reportDashboards = emptyList(),
            schedules = emptyList(),
            transactions = emptyList(),
            favoriteCategoryIds = setOf("hidden", "spent", "income"),
            favoriteAccountIds = emptySet(),
            favoriteReportIds = emptySet(),
            month = "2026-09",
            showHiddenCategories = true,
            hideFullySpentCategories = true,
            hideIncomeGroup = true,
        )

        assertEquals(listOf(hidden.copy(hidden = true)), projection.favoriteCategories)
    }

    @Test fun bounds_recent_activity_to_ten_transactions() {
        val transactions = (1..12).map { day ->
            Transaction("id-$day", "2026-09-${day.toString().padStart(2, '0')}", "Payee", "", "Checking", -1, false)
        }

        val projection = HomeDashboardProjection.from(
            budgetOverview = BudgetOverview(null, 0, 0, 0),
            budgetGroups = emptyList(),
            accounts = emptyList(),
            reportDashboards = emptyList(),
            schedules = emptyList(),
            transactions = transactions,
            favoriteCategoryIds = emptySet(),
            favoriteAccountIds = emptySet(),
            favoriteReportIds = emptySet(),
            month = "2026-09",
        )

        assertEquals(transactions.take(10), projection.recentTransactions)
    }

    @Test fun custom_summary_period_selects_transactions_by_day_range_and_sums_in_cents() {
        fun tx(id: String, date: String, cents: Long) = transaction(id, cents, cents > 0).copy(date = date)
        val transactions = listOf(
            tx("before", "20260926", -999),
            tx("start", "20260927", 100_000),
            tx("middle", "20261003", -12_345),
            tx("end", "20261026", -1),
            tx("after", "20261027", -777),
        )

        val projection = HomeDashboardProjection.from(
            budgetOverview = BudgetOverview(null, 0, 0, 0),
            budgetGroups = emptyList(),
            accounts = emptyList(),
            reportDashboards = emptyList(),
            schedules = emptyList(),
            transactions = transactions,
            favoriteCategoryIds = emptySet(),
            favoriteAccountIds = emptySet(),
            favoriteReportIds = emptySet(),
            month = "2026-08",
            monthStart = MonthStartRule(27),
            today = java.time.LocalDate.of(2026, 10, 5),
        )

        assertEquals(java.time.YearMonth.of(2026, 8), projection.budgetMonth)
        assertEquals(true, projection.isOffCurrentMonth)
        assertEquals(listOf("start", "middle", "end"), projection.monthTransactions.map { it.id })
        assertEquals(
            HomeSummaryPeriod(java.time.LocalDate.of(2026, 9, 27), java.time.LocalDate.of(2026, 10, 26)),
            projection.summaryPeriod,
        )
        val summary = homeMonthActivity(projection.monthTransactions)
        assertEquals(100_000, summary.incomeCents)
        assertEquals(12_346, summary.expenseCents)
        assertEquals(87_654, summary.netCents)
    }

    @Test fun default_start_day_keeps_the_budget_calendar_month_and_shows_no_range() {
        val transactions = listOf(
            Transaction("sep", "20260920", "Shop", "", "Checking", -20, false),
            Transaction("aug", "20260831", "Shop", "", "Checking", -20, false),
        )
        val projection = HomeDashboardProjection.from(
            budgetOverview = BudgetOverview(null, 0, 0, 0),
            budgetGroups = emptyList(),
            accounts = emptyList(),
            reportDashboards = emptyList(),
            schedules = emptyList(),
            transactions = transactions,
            favoriteCategoryIds = emptySet(),
            favoriteAccountIds = emptySet(),
            favoriteReportIds = emptySet(),
            month = "2026-09",
            today = java.time.LocalDate.of(2026, 9, 22),
        )

        assertEquals(java.time.YearMonth.of(2026, 9), projection.budgetMonth)
        assertEquals(false, projection.isOffCurrentMonth)
        assertEquals(listOf("sep"), projection.monthTransactions.map { it.id })
        assertEquals(null, projection.summaryPeriod)
    }

    @Test fun this_month_activity_uses_category_cash_flow_and_excludes_transfers() {
        val summary = homeMonthActivity(listOf(
            transaction("income", 50_000, true),
            transaction("expense", -12_000, false),
            transaction("transfer-out", -8_000, null, Type.TRANSFER),
            transaction("transfer-in", 8_000, null, Type.TRANSFER),
            transaction("uncategorized", 90_000, null),
        ))

        assertEquals(50_000, summary.incomeCents)
        assertEquals(12_000, summary.expenseCents)
        assertEquals(38_000, summary.netCents)
    }

    // Section order is user-customizable via HomeLayout; the enum's declaration order is only the
    // default a fresh install (or a restored layout) starts from.
    @Test fun keeps_the_agreed_default_home_section_order() {
        assertEquals(
            listOf(
                "Ready to Budget", "Greeting", "Favorite Categories", "Favorite Accounts", "Upcoming", "This Month", "Top Spending", "Spending Pace", "Reports", "Recent Activity",
                // Groschen's tracking-mode sections come after Actua's, so the envelope order is unchanged.
                "What can I spend today?", "Action center", "Overall balance", "Month's income and expenses", "Accounts", "Cards", "Spending limits",
                "Net worth", "My pots", "Upcoming commitments",
            ),
            HomeSection.entries.map { it.title },
        )
        assertTrue(HomeSection.entries.map { it.name }.toSet().size == HomeSection.entries.size)
    }

    @Test fun top_spending_ranks_expense_categories_and_sums_every_spend() {
        fun category(id: String, spentCents: Long, hidden: Boolean = false, income: Boolean = false) =
            BudgetCategory(id, 0, 0, id = id, spentCents = spentCents, hidden = hidden, isIncome = income)
        val groups = listOf(
            BudgetGroup("Everyday", listOf(category("food", 30_000), category("fuel", 12_000), category("refund", -500),
                category("unused", 0), category("secret", 50_000, hidden = true))),
            BudgetGroup("Bills", (1..5).map { category("bill$it", it * 1_000L) }),
            BudgetGroup("Income", listOf(category("salary", 400_000, income = true)), isIncome = true),
        )

        val top = HomeDashboardProjection.topSpending(groups, showHidden = false)

        assertEquals(listOf("food", "fuel", "bill5", "bill4", "bill3"), top.categories.map { it.id })
        assertEquals(30_000L + 12_000 + 15_000, top.totalCents)
        assertEquals("secret", HomeDashboardProjection.topSpending(groups, showHidden = true).categories.first().id)
    }

    @Test fun spending_pace_accumulates_daily_spending_through_today_and_last_month() {
        val transactions = listOf(
            transaction("a", -1_000, false).copy(date = "20260901"),
            transaction("b", -2_500, false).copy(date = "20260903"),
            transaction("c", 9_000, true).copy(date = "20260903"),
            transaction("d", -4_000, false).copy(date = "20260920"),
            transaction("e", -700, false).copy(date = "20260905", isUpcoming = true),
            transaction("f", -3_000, false).copy(date = "20260802"),
            transaction("g", -1_000, false).copy(date = "20260831"),
        )

        val (september, august) = HomeDashboardProjection.calendarPeriods(java.time.YearMonth.of(2026, 9))
        val pace = HomeDashboardProjection.spendingPace(transactions, september, august, LocalDate.of(2026, 9, 4))

        assertEquals(30, pace.daysInPeriod)
        assertEquals(listOf(1_000L, 1_000, 3_500, 3_500), pace.current)
        assertEquals(31, pace.previous.size)
        assertEquals(3_500L, pace.soFarCents)
        assertEquals(3_000L, pace.previousByNowCents)
        assertEquals(4_000L, pace.previous.last())
    }

    @Test fun spending_pace_shows_an_ended_period_in_full_and_a_future_one_empty() {
        val (september, august) = HomeDashboardProjection.calendarPeriods(java.time.YearMonth.of(2026, 9))
        assertEquals(30, HomeDashboardProjection.spendingPace(emptyList(), september, august, LocalDate.of(2026, 11, 2)).current.size)
        assertEquals(0, HomeDashboardProjection.spendingPace(emptyList(), september, august, LocalDate.of(2026, 8, 2)).current.size)
    }

    @Test fun spending_pace_follows_a_custom_pay_period() {
        val transactions = listOf(
            transaction("a", -1_000, false).copy(date = "20261124"),
            transaction("b", -2_000, false).copy(date = "20261125"),
            transaction("c", -500, false).copy(date = "20261201"),
            transaction("d", -700, false).copy(date = "20261030"),
        )
        val projection = HomeDashboardProjection.from(
            budgetOverview = BudgetOverview(null, 0, 0, 0), budgetGroups = emptyList(), accounts = emptyList(),
            reportDashboards = emptyList(), schedules = emptyList(), transactions = transactions,
            favoriteCategoryIds = emptySet(), favoriteAccountIds = emptySet(), favoriteReportIds = emptySet(),
            month = "2026-12", monthStart = MonthStartRule(25), today = LocalDate.of(2026, 12, 6),
        )

        val pace = requireNotNull(projection.spendingPace)
        // 25 Nov to 6 Dec is twelve days; the period before runs 25 Oct to 24 Nov.
        assertEquals(12, pace.current.size)
        assertEquals(2_500L, pace.soFarCents)
        assertEquals(700L, pace.previousByNowCents)
        assertEquals(1_700L, pace.previous.last())
    }

    private fun transaction(id: String, amountCents: Long, categoryIsIncome: Boolean?,
        type: Type = if (amountCents >= 0) Type.INCOME else Type.EXPENSE) = Transaction(
        id = id, date = "20260913", payee = "", category = "", account = "Checking",
        amount = 0, cleared = true, amountCents = amountCents, type = type,
        categoryIsIncome = categoryIsIncome,
    )

    @Test fun carries_groschen_figures_for_the_current_month() {
        val checking = Account(name = "Checking", balance = 0, type = "checking", balanceCents = 80_000, id = "checking")
        val card = Account(name = "Card", balance = 0, type = "credit", balanceCents = -12_000, id = "card")
        val status = CreditCardStatus(
            accountId = "card", accountName = "Card", balanceCents = -12_000, config = CreditCardConfig(statementDay = 5),
            cycleSpendCents = 0, availableCreditCents = null, closed = false,
        )
        val salary = Transaction(id = "s", date = "2026-09-05", payee = "", category = "Salary", account = "Checking", amount = 0,
            cleared = true, amountCents = 300_000, categoryIsIncome = true, accountId = "checking")
        val groceries = Transaction(id = "g", date = "2026-09-07", payee = "", category = "Food", account = "Card", amount = 0,
            cleared = true, amountCents = -4_500, categoryIsIncome = false, accountId = "card")
        val projection = HomeDashboardProjection.from(
            budgetOverview = BudgetOverview(null, 0, 0, 0),
            budgetGroups = emptyList(),
            accounts = listOf(checking, card),
            reportDashboards = emptyList(),
            schedules = emptyList(),
            transactions = listOf(salary, groceries),
            favoriteCategoryIds = emptySet(),
            favoriteAccountIds = emptySet(),
            favoriteReportIds = emptySet(),
            month = "2026-09",
            today = LocalDate.of(2026, 9, 20),
            creditCards = listOf(status),
        )
        val figures = projection.groschen!!
        assertEquals(80_000L, figures.overallBalanceCents)
        assertEquals(listOf("checking"), figures.accounts.map { it.id })
        assertEquals(300_000L, figures.monthIncomeCents)
        assertEquals(4_500L, figures.monthExpenseCents)
        assertEquals(listOf("card"), figures.cards.map { it.accountId })
    }

    @Test fun trackingFiguresFollowTheSelectedMonthAcrossYearBoundaries() {
        val deposit = Transaction("s", "20251231", "Salary", "Income", "Bank", 0, true,
            amountCents = 1099L, categoryIsIncome = true)
        val purchase = deposit.copy(id = "p", date = "2025-12-10", amountCents = -123L, categoryIsIncome = false)
        val projection = HomeDashboardProjection.from(
            budgetOverview = BudgetOverview(null, 0, 0, 0),
            budgetGroups = emptyList(), accounts = emptyList(), reportDashboards = emptyList(), schedules = emptyList(),
            transactions = listOf(deposit, purchase, deposit.copy(id = "jan", date = "20260101")),
            favoriteCategoryIds = emptySet(), favoriteAccountIds = emptySet(), favoriteReportIds = emptySet(),
            month = "2025-12", today = LocalDate.of(2026, 1, 1),
        )
        assertTrue(projection.isOffCurrentMonth)
        val result = requireNotNull(projection.groschen)
        assertEquals(1099L, result.monthIncomeCents)
        assertEquals(123L, result.monthExpenseCents)
    }
}
