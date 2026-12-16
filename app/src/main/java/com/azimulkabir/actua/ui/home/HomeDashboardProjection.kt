package com.azimulkabir.actua.ui.home

import com.azimulkabir.actua.data.home.HomeSection
import com.azimulkabir.actua.data.home.HomeSummaryPeriod
import com.azimulkabir.actua.data.home.MonthStartRule
import com.azimulkabir.actua.data.schedules.DayDate
import com.azimulkabir.actua.data.schedules.ScheduleListItem
import com.azimulkabir.actua.data.schedules.ScheduleStatus
import com.azimulkabir.actua.model.Account
import com.azimulkabir.actua.model.BudgetCategory
import com.azimulkabir.actua.model.BudgetGroup
import com.azimulkabir.actua.model.BudgetOverview
import com.azimulkabir.actua.model.CreditCardStatus
import com.azimulkabir.actua.model.ReportDashboardPage
import com.azimulkabir.actua.model.Transaction
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/**
 * Read-only inputs for Home. Keeping this boundary deliberately shallow means each Home section
 * can observe only the authoritative data it needs, instead of rebuilding Budget, Accounts or
 * Reports calculations inside one large dashboard composable.
 */
data class HomeDashboardProjection(
    val budgetOverview: BudgetOverview,
    val favoriteCategories: List<BudgetCategory>,
    val favoriteAccounts: List<Account>,
    val favoriteReports: List<ReportDashboardPage>,
    val upcomingSchedules: List<ScheduleListItem>,
    val monthTransactions: List<Transaction>,
    val recentTransactions: List<Transaction>,
    /** The custom summary period behind [monthTransactions], or null for the budget's calendar month. */
    val summaryPeriod: HomeSummaryPeriod? = null,
    val budgetMonth: YearMonth? = null,
    val isOffCurrentMonth: Boolean = false,
    /** The budget month's biggest spending categories, largest first; see [topSpending]. */
    val topSpending: TopSpending = TopSpending(emptyList(), 0L),
    /** Cumulative spending through the summary period against the one before; see [spendingPace]. */
    val spendingPace: SpendingPace? = null,
    /** Groschen's overall balance, month totals, accounts, cards and limits; null only in [empty]. */
    val groschen: GroschenHomeFigures? = null,
) {
    companion object {
        fun empty(): HomeDashboardProjection = HomeDashboardProjection(
            budgetOverview = BudgetOverview(null, 0, 0, 0),
            favoriteCategories = emptyList(),
            favoriteAccounts = emptyList(),
            favoriteReports = emptyList(),
            upcomingSchedules = emptyList(),
            monthTransactions = emptyList(),
            recentTransactions = emptyList(),
        )

        fun from(
            budgetOverview: BudgetOverview,
            budgetGroups: List<BudgetGroup>,
            accounts: List<Account>,
            reportDashboards: List<ReportDashboardPage>,
            schedules: List<ScheduleListItem>,
            transactions: List<Transaction>,
            favoriteCategoryIds: Set<String>,
            favoriteAccountIds: Set<String>,
            favoriteReportIds: Set<String>,
            month: String,
            monthStart: MonthStartRule = MonthStartRule.CALENDAR_MONTH,
            today: LocalDate = LocalDate.now(),
            showHiddenCategories: Boolean = false,
            hideFullySpentCategories: Boolean = false,
            hideIncomeGroup: Boolean = false,
            creditCards: List<CreditCardStatus> = emptyList(),
        ): HomeDashboardProjection {
            val budgetMonth = YearMonth.parse(month)
            val monthDigits = month.replace("-", "")
            val period = monthStart.takeUnless { it.isCalendarMonth }?.let { HomeSummaryPeriod.containing(today, it) }
            val visibleGroups = budgetGroups.filter { showHiddenCategories || !it.hidden }
            return HomeDashboardProjection(
                budgetOverview = budgetOverview,
                favoriteCategories = budgetGroups
                    .asSequence()
                    .filter { (showHiddenCategories || !it.hidden) && (!it.isIncome || !hideIncomeGroup && !hideFullySpentCategories) }
                    .flatMap { group ->
                        group.categories.asSequence().map { category ->
                            if (group.hidden && !category.hidden) category.copy(hidden = true) else category
                        }
                    }
                    .filter {
                        it.id in favoriteCategoryIds && (showHiddenCategories || !it.hidden) &&
                            (!hideFullySpentCategories || it.available != 0)
                    }
                    .toList(),
                favoriteAccounts = accounts.filter { !it.closed && it.id in favoriteAccountIds },
                favoriteReports = reportDashboards.filter { it.id in favoriteReportIds },
                upcomingSchedules = schedules,
                monthTransactions = transactions.filter {
                    val digits = it.date.filter(Char::isDigit)
                    if (period == null) digits.startsWith(monthDigits)
                    else digits.length == 8 && digits.toInt() in period
                },
                recentTransactions = transactions.take(10),
                summaryPeriod = period,
                budgetMonth = budgetMonth,
                isOffCurrentMonth = budgetMonth != YearMonth.from(today),
                topSpending = topSpending(visibleGroups, showHiddenCategories),
                spendingPace = (period?.let { it to it.shiftedByMonths(monthStart, -1) } ?: calendarPeriods(budgetMonth))
                    .let { (current, previous) -> spendingPace(transactions, current, previous, today) },
                groschen = GroschenHomeFigures.from(accounts, transactions, creditCards, budgetGroups, today, budgetMonth),
            )
        }

        /**
         * The [limit] categories with the most spending this budget month, from the Budget tab's own spent
         * figures. Income categories and categories with no spending (or a net refund) are left out.
         */
        internal fun topSpending(groups: List<BudgetGroup>, showHidden: Boolean, limit: Int = 5): TopSpending {
            val spending = groups.asSequence()
                .filterNot { it.isIncome }
                .flatMap { it.categories.asSequence() }
                .filter { !it.isIncome && (showHidden || !it.hidden) && it.spentCents > 0 }
                .sortedByDescending { it.spentCents }
                .toList()
            return TopSpending(spending.take(limit), spending.sumOf { it.spentCents })
        }

        /**
         * Day-by-day cumulative spending for [current] and the [previous] period, using the same transfer-aware
         * classification as This Month. The current series stops at [today] while the period is under way, is
         * empty for a period that hasn't started and covers every day of one that has ended.
         */
        internal fun spendingPace(transactions: List<Transaction>, current: HomeSummaryPeriod, previous: HomeSummaryPeriod,
            today: LocalDate): SpendingPace {
            val elapsed = when {
                today.isBefore(current.start) -> 0
                today.isAfter(current.endInclusive) -> current.days
                else -> (ChronoUnit.DAYS.between(current.start, today) + 1).toInt()
            }
            return SpendingPace(
                daysInPeriod = current.days,
                current = cumulativeSpending(transactions, current).take(elapsed),
                previous = cumulativeSpending(transactions, previous),
            )
        }

        /** The calendar month [month] and the one before it, as periods. */
        internal fun calendarPeriods(month: YearMonth): Pair<HomeSummaryPeriod, HomeSummaryPeriod> {
            val previous = month.minusMonths(1)
            return HomeSummaryPeriod(month.atDay(1), month.atEndOfMonth()) to
                HomeSummaryPeriod(previous.atDay(1), previous.atEndOfMonth())
        }

        private val HomeSummaryPeriod.days: Int get() = (ChronoUnit.DAYS.between(start, endInclusive) + 1).toInt()

        private fun cumulativeSpending(transactions: List<Transaction>, period: HomeSummaryPeriod): List<Long> {
            val byDay = transactions.asSequence()
                .filter { !it.isUpcoming }
                .mapNotNull { transaction ->
                    val digits = transaction.date.filter(Char::isDigit)
                    if (digits.length != 8 || digits.toInt() !in period) return@mapNotNull null
                    val date = LocalDate.of(digits.substring(0, 4).toInt(), digits.substring(4, 6).toInt(), digits.substring(6).toInt())
                    ChronoUnit.DAYS.between(period.start, date).toInt() to transaction
                }
                .groupBy({ it.first }, { it.second })
            var total = 0L
            return (0 until period.days).map { day ->
                total += byDay[day]?.let { homeMonthActivity(it).expenseCents } ?: 0L
                total
            }
        }
    }
}

/** The budget month's top spending categories, with every category's spending summed in [totalCents]. */
data class TopSpending(val categories: List<BudgetCategory>, val totalCents: Long)

/**
 * Cumulative spending in integer cents: [current] has one entry per elapsed day of the period (index 0 is its
 * first day), [previous] one per day of the period before.
 */
data class SpendingPace(
    val daysInPeriod: Int,
    val current: List<Long>,
    val previous: List<Long>,
) {
    val soFarCents: Long get() = current.lastOrNull() ?: 0L

    /** Last month's spending through the same day of the month, or its whole total when it was shorter. */
    val previousByNowCents: Long get() =
        if (current.isEmpty()) 0L else previous.getOrNull(minOf(current.size, previous.size) - 1) ?: 0L

    val hasData: Boolean get() = current.any { it != 0L } || previous.any { it != 0L }
}

/** One figure of the supporter greeting. Counts only: never an amount. */
sealed interface GreetingFigure {
    data class CategoriesOnBudget(val onTrack: Int, val budgeted: Int) : GreetingFigure
    data class Uncategorized(val count: Int) : GreetingFigure
    data class BillsDueThisWeek(val count: Int) : GreetingFigure
    data class AddedThisWeek(val count: Int) : GreetingFigure
}

/** Builds the greeting's figures from the open budget; see [figures]. */
object GreetingProjection {
    /** The week the "this week" figures look at: today and the six days around it. */
    const val WEEK_DAYS = 7

    /**
     * The figures worth saying, in display order: categories on budget, transactions to categorize, bills due
     * this week, transactions added this week. A figure with nothing to say (zero, or no budgeted category) is
     * left out, so the list can be empty even for a budget with transactions.
     */
    fun figures(
        uncategorized: Int,
        addedThisWeek: Int,
        billsDueThisWeek: Int,
        budgetGroups: List<BudgetGroup>,
    ): List<GreetingFigure> = listOfNotNull(
        categoriesOnBudget(budgetGroups),
        uncategorized.takeIf { it > 0 }?.let(GreetingFigure::Uncategorized),
        billsDueThisWeek.takeIf { it > 0 }?.let(GreetingFigure::BillsDueThisWeek),
        addedThisWeek.takeIf { it > 0 }?.let(GreetingFigure::AddedThisWeek),
    )

    /** Schedules still to be paid with their next date from [today] through the next [WEEK_DAYS] - 1 days. */
    fun billsDueThisWeek(schedules: List<ScheduleListItem>, today: LocalDate = LocalDate.now()): Int {
        val first = DayDate(today.year, today.monthValue, today.dayOfMonth)
        val last = first.addingDays(WEEK_DAYS - 1)
        return schedules.count { item ->
            item.status != ScheduleStatus.COMPLETED && item.status != ScheduleStatus.PAID &&
                item.dueDate?.let { it >= first && it <= last } == true
        }
    }

    private fun categoriesOnBudget(groups: List<BudgetGroup>): GreetingFigure.CategoriesOnBudget? {
        val budgeted = groups.asSequence()
            .filterNot { it.hidden || it.isIncome }
            .flatMap { it.categories.asSequence() }
            .filterNot { it.hidden || it.isIncome }
            .filter { it.assignedCents != 0L }
            .toList()
        if (budgeted.isEmpty()) return null
        return GreetingFigure.CategoriesOnBudget(budgeted.count { it.balanceCents >= 0 }, budgeted.size)
    }
}
