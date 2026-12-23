package com.azimulkabir.actua.data.reports

import com.azimulkabir.actua.data.budget.model.ActualAccount
import com.azimulkabir.actua.data.budget.model.ActualBudgetMonth
import com.azimulkabir.actua.data.home.HomeSummaryPeriod
import com.azimulkabir.actua.data.home.MonthStartRule
import com.azimulkabir.actua.data.budget.model.ActualCategoryBudget
import com.azimulkabir.actua.data.budget.model.ActualCategoryGroup
import com.azimulkabir.actua.data.budget.model.ActualTransaction
import com.azimulkabir.actua.data.rules.Rule
import com.azimulkabir.actua.data.rules.RuleContext
import com.azimulkabir.actua.data.rules.RulesEngine
import com.azimulkabir.actua.data.schedules.ActualScheduleSummary
import com.azimulkabir.actua.data.schedules.DayDate
import com.azimulkabir.actua.data.schedules.ScheduleDateCondition
import com.azimulkabir.actua.data.schedules.ScheduleRecurrence
import com.azimulkabir.actua.data.schedules.ScheduleStatusCalculator
import com.azimulkabir.actua.model.DrillDownDirection
import com.azimulkabir.actua.model.DrillDownQuery
import com.azimulkabir.actua.model.ForecastBreakdown
import com.azimulkabir.actua.model.ForecastContributor
import com.azimulkabir.actua.model.ReportCategory
import com.azimulkabir.actua.model.ReportDashboardPage
import com.azimulkabir.actua.model.ReportLine
import com.azimulkabir.actua.model.ReportPoint
import com.azimulkabir.actua.model.ReportRange
import com.azimulkabir.actua.model.ReportWidget
import com.azimulkabir.actua.model.ReportWidgetKind
import com.azimulkabir.actua.model.SpendingCategoryChange
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.roundToLong
import kotlin.math.sqrt

/** Core Actual dashboard widgets, ported from Actuali's report engines. */
object CoreReportEngine {
    /** Placeholder account id for a Balance Forecast schedule with no linked account, mirroring
     * upstream's `FORECAST_UNASSIGNED_ACCOUNT_ID` - never a real account, only used to satisfy
     * [ActualTransaction.accountId]'s non-null type for the synthetic occurrence. */
    private const val UNASSIGNED_SCHEDULE_ACCOUNT_ID = "__unassigned_schedule__"
    fun dashboards(
        pages: List<DashboardPageRow>,
        widgets: (String?) -> List<DashboardWidgetRow>,
        transactions: List<ActualTransaction>,
        accounts: List<ActualAccount>,
        groups: List<ActualCategoryGroup>,
        savedReports: List<SavedReportRow> = emptyList(),
        schedules: List<ActualScheduleSummary> = emptyList(),
        budgetedByCategory: (YearMonth) -> Map<String, Long> = { emptyMap() },
        budgetMonth: (YearMonth) -> ActualBudgetMonth? = { null },
        today: LocalDate = LocalDate.now(),
        transferAccountByPayee: Map<String, String> = emptyMap(),
        payees: List<com.azimulkabir.actua.data.budget.model.ActualPayee> = emptyList(),
        firstDayOfWeek: Int = 0,
        monthStart: MonthStartRule = MonthStartRule.CALENDAR_MONTH,
        tags: List<com.azimulkabir.actua.data.budget.model.ActualTag> = emptyList(),
        /** With [range], only widgets passing this filter are computed, over the viewer's range. */
        widgetFilter: (DashboardWidgetRow) -> Boolean = { true },
        range: ReportRange? = null,
        /**
         * Viewer-side period navigation: live, date-based widgets are computed as if this were today
         * (so "This month" shows that month and "Year to date" runs through it). Static ranges, All
         * time and forward-looking cards keep the real [today]. Nothing is written back.
         */
        periodEnd: LocalDate? = null,
        pageFilter: (DashboardPageRow) -> Boolean = { true },
    ): List<ReportDashboardPage> {
        val resolvedPages = resolvedPages(pages).filter(pageFilter)
        val context = RuleContext(
            offBudgetAccountIds = accounts.filter { it.offBudget }.mapTo(mutableSetOf()) { it.id },
            accountNames = accounts.associate { it.id to it.name },
            categoryNames = groups.flatMap { it.categories }.associate { it.id to it.name },
            categoryGroupIds = groups.flatMap { it.categories }.associate { it.id to it.groupId },
            categoryGroupNames = groups.associate { it.id to it.name },
            payeeNames = transactions.mapNotNull { tx -> tx.payeeId?.let { it to tx.payeeName.orEmpty() } }.toMap(),
            hiddenCategoryIds = groups.flatMap { it.categories }.filter { it.hidden }.mapTo(mutableSetOf()) { it.id },
        )
        val incomeCategories = groups.flatMap { it.categories }.filter { it.isIncome }.mapTo(mutableSetOf()) { it.id }
        val savedReportsById = savedReports.associateBy { it.id }
        val earliestMonth = transactions.asSequence().filterNot { it.tombstone }.minOfOrNull { it.date }
            ?.let { YearMonth.of(it / 10000, it / 100 % 100) }
        // A shifted period looks back, so later transactions must not leak in (e.g. an All time-style "full" range).
        val asOfCache = mutableMapOf<LocalDate, List<ActualTransaction>>()
        fun transactionsAsOf(day: LocalDate): List<ActualTransaction> = asOfCache.getOrPut(day) {
            val limit = day.year * 10000 + day.monthValue * 100 + day.dayOfMonth
            transactions.filter { it.date <= limit }
        }
        val savedShared = if (savedReports.isEmpty()) null else
            SavedReportEngine.Shared(transactions, accounts, groups, payees, firstDayOfWeek, monthStart, tags)
        return resolvedPages.map { page ->
            ReportDashboardPage(
                page.id,
                page.name.ifBlank { "Untitled" },
                widgets(page.id.ifBlank { null }).filter(widgetFilter).map { sourceRow ->
                    val row = if (range == null) sourceRow else sourceRow.copy(
                        metaJson = overrideTimeFrame(
                            sourceRow.metaJson, range, today, earliestMonth,
                            rollingMonths = sourceRow.type == "sankey-card" && !monthStart.isCalendarMonth,
                        ),
                    )
                    val savedReport = if (row.type == "custom-report") {
                        row.metaJson?.let { runCatching { JSONObject(it) }.getOrNull() }
                            ?.optString("id")?.takeIf(String::isNotBlank)?.let(savedReportsById::get)
                    } else null
                    val rowToday = if (periodEnd != null && isPeriodLive(row, savedReport)) periodEnd else today
                    if (savedReport != null && savedShared != null) {
                        SavedReportEngine.compute(savedReport, transactions, accounts, groups, rowToday,
                            view = range?.let { com.azimulkabir.actua.model.ReportViewFilter(datePreset = it.preset) }
                                ?: com.azimulkabir.actua.model.ReportViewFilter(),
                            shared = savedShared, budgetMonth = budgetMonth)
                            .copy(id = row.id, customReportId = savedReport.id)
                    } else {
                        compute(
                            row, if (rowToday == today) transactions else transactionsAsOf(rowToday),
                            context, incomeCategories, budgetedByCategory, rowToday,
                            accounts.associate { it.id to it.balanceCents }, schedules, budgetMonth,
                            transferAccountByPayee, firstDayOfWeek, monthStart, viewerRange = range,
                        )
                    }
                },
            )
        }
    }

    /** Widget types that look forward from today, so period navigation leaves them alone. */
    private val forwardLookingTypes = setOf("balance-forecast-card", "monte-carlo-card", "crossover-card")

    /** Time frame modes that move with today; `static` and `full` (All time) never do. */
    private val liveTimeFrameModes = setOf(
        "sliding-window", "lastMonth", "lastYear", "yearToDate", "priorYearToDate", "currentQuarter", "previousQuarter",
    )

    /** Whether period navigation shifts [row]: a live, date-based widget or saved report. */
    internal fun isPeriodLive(row: DashboardWidgetRow, savedReport: SavedReportRow?): Boolean {
        if (row.type in forwardLookingTypes) return false
        if (row.type == "custom-report") {
            return savedReport != null && !savedReport.dateStatic && savedReport.dateRange != "All time"
        }
        val mode = row.metaJson?.let { runCatching { JSONObject(it) }.getOrNull() }
            ?.optJSONObject("timeFrame")?.optString("mode")?.takeIf(String::isNotBlank)
        return mode == null || mode in liveTimeFrameModes
    }

    /**
     * Groschen: widgets of income and spending leave out money that only changed place. Net worth, forecasts and
     * a summary with no conditions (a plain sum of the accounts) need every movement.
     */
    private fun countsIncomeOrSpending(row: DashboardWidgetRow): Boolean = when (row.type) {
        "cash-flow-card", "spending-card", "sankey-card", "calendar-card", "crossover-card", "markdown-card", "formula-card" -> true
        "summary-card" -> row.metaJson?.let { runCatching { JSONObject(it) }.getOrNull() }?.optJSONArray("conditions")?.let { it.length() > 0 } == true
        else -> false
    }

    /** The pages widgets are read for: a budget from before dashboard pages has one unnamed page. */
    internal fun resolvedPages(pages: List<DashboardPageRow>): List<DashboardPageRow> =
        if (pages.isEmpty()) listOf(DashboardPageRow("", "Dashboard")) else pages

    /** The name a card is shown under: the one saved in Actual, or its kind when it has none. */
    internal fun cardName(row: DashboardWidgetRow): String =
        row.metaJson?.let { runCatching { JSONObject(it) }.getOrNull() }
            ?.optString("name")?.takeIf(String::isNotBlank) ?: label(row.type)

    /**
     * Returns [metaJson] with its `timeFrame` replaced by [range], for a viewer-side recomputation.
     * The stored widget row is never modified. "All time" starts at [earliestMonth] (or the current
     * month when there are no transactions) so a `full` range doesn't reach back to 1970.
     */
    internal fun overrideTimeFrame(
        metaJson: String?, range: ReportRange, today: LocalDate,
        earliestMonth: YearMonth?, rollingMonths: Boolean = false,
    ): String {
        val meta = metaJson?.let { runCatching { JSONObject(it) }.getOrNull() } ?: JSONObject()
        val current = YearMonth.from(today)
        val frame = JSONObject()
        when {
            range.months != null -> frame.put("mode",
                if (rollingMonths && meta.optString("mode") != "budgeted") "sliding-window" else "static")
                .put("start", current.minusMonths(range.months.toLong() - 1).toString()).put("end", current.toString())
            range == ReportRange.YEAR_TO_DATE -> frame.put("mode", "yearToDate")
            range == ReportRange.LAST_MONTH -> frame.put("mode", "lastMonth")
            range == ReportRange.LAST_YEAR -> frame.put("mode", "lastYear")
            range == ReportRange.PRIOR_YEAR_TO_DATE -> frame.put("mode", "priorYearToDate")
            else -> frame.put("mode", "full").put("start", (earliestMonth ?: current).toString()).put("end", current.toString())
        }
        return meta.put("timeFrame", frame).toString()
    }

    fun compute(
        row: DashboardWidgetRow,
        transactions: List<ActualTransaction>,
        context: RuleContext = RuleContext(),
        incomeCategoryIds: Set<String> = emptySet(),
        budgetedByCategory: (YearMonth) -> Map<String, Long> = { emptyMap() },
        today: LocalDate = LocalDate.now(),
        accountBalances: Map<String, Long> = emptyMap(),
        schedules: List<ActualScheduleSummary> = emptyList(),
        budgetMonth: (YearMonth) -> ActualBudgetMonth? = { null },
        transferAccountByPayee: Map<String, String> = emptyMap(),
        firstDayOfWeek: Int = 0,
        monthStart: MonthStartRule = MonthStartRule.CALENDAR_MONTH,
        viewerRange: ReportRange? = null,
    ): ReportWidget {
        val moved = transactions.any { it.onlyMoved }
        if (moved && countsIncomeOrSpending(row)) return compute(
            row, transactions.filterNot { it.onlyMoved }, context, incomeCategoryIds, budgetedByCategory, today, accountBalances,
            schedules, budgetMonth, transferAccountByPayee, firstDayOfWeek, monthStart, viewerRange,
        )
        val meta = row.metaJson?.let { runCatching { JSONObject(it) }.getOrNull() }
        val savedName = meta?.optString("name")?.takeIf(String::isNotBlank)
        if (row.type == "markdown-card" && meta?.optString("content")?.contains(IncomeBreakdown.MARKER) == true) {
            return IncomeBreakdown.compute(
                row.id, savedName ?: IncomeBreakdown.TITLE, transactions, context, incomeCategoryIds, today, monthStart, viewerRange,
            )
        }
        val name = savedName ?: label(row.type)
        val conditions = parseConditions(meta)
        val latestTransaction = transactions.asSequence().filterNot { it.tombstone }.maxOfOrNull { it.date }
            ?.let { LocalDate.of(it / 10000, it / 100 % 100, it % 100) }
        // Every upstream card spreadsheet widens its range to whole months (`firstDayOfMonth(start)`,
        // `lastDayOfMonth(end)`); Summary, Cash Flow and Age of Money then cap the end at today.
        val (start, end) = timeFrame(
            meta?.optJSONObject("timeFrame"), today, defaultTimeFrame(row.type, today), latestTransaction,
        ).let { (from, to) -> from.withDayOfMonth(1) to to.withDayOfMonth(to.lengthOfMonth()) }
        // Device-local pay periods for Summary and Cash Flow: their default range (no stored timeFrame
        // mode) and month-shaped saved ranges (last month, an N-month sliding window) become pay
        // periods; every other saved range keeps its meaning, so a range set in Actual is never
        // reinterpreted.
        val cardPeriods = if (!monthStart.isCalendarMonth && row.type in setOf("summary-card", "cash-flow-card")) {
            payPeriods(meta?.optJSONObject("timeFrame"), today, monthStart, defaultCount = 1)
        } else null
        // Budgeted Sankey reads Actual's calendar-month cells; spent Sankey can use pay-period dates.
        if (row.type == "sankey-card" && meta?.optString("mode") == "budgeted") {
            return budgetedSankey(row.id, name, context, conditions, budgetMonth, YearMonth.from(start), YearMonth.from(end), SankeyOptions.from(meta))
        }
        val sankeyPayRange = if (!monthStart.isCalendarMonth && row.type == "sankey-card") {
            sankeyPayRange(meta?.optJSONObject("timeFrame"), today, monthStart)
        } else null
        val (rangeStart, rangeEnd) = sankeyPayRange ?: (start to end)
        val filtered = transactions.asSequence()
            .filterNot { it.tombstone }
            .filter { it.date in rangeStart.toYmd()..rangeEnd.toYmd() }
            .filter { RulesEngine.matches(it, conditions.first, conditions.second, context) }
            .toList()
        return when (row.type) {
            "summary-card" -> summary(row.id, name, meta, transactions, conditions, context, start, end, today, cardPeriods)
            "net-worth-card" -> netWorth(row.id, name, meta, transactions.filterNot { it.tombstone }
                .filter { RulesEngine.matches(it, conditions.first, conditions.second, context) }, start, end, firstDayOfWeek)
            "cash-flow-card" -> cashFlow(row.id, name, (if (cardPeriods == null) filtered else
                transactions.filter { !it.tombstone && it.date in cardPeriods.first().start.toYmd()..cardPeriods.last().endInclusive.toYmd() &&
                    RulesEngine.matches(it, conditions.first, conditions.second, context) }).filter { it.transferAccountId == null &&
                it.accountId !in context.offBudgetAccountIds &&
                it.date <= minOf(cardPeriods?.last()?.endInclusive ?: end, today).toYmd() },
                start, end, today, cardPeriods, monthStart)
            "spending-card" -> spending(row.id, name, meta, transactions, context, incomeCategoryIds,
                budgetedByCategory, today)
            "markdown-card" -> ReportWidget(row.id, ReportWidgetKind.MARKDOWN, name,
                markdown = meta?.optString("content").orEmpty(),
                textAlign = meta?.optString("text_align")?.takeIf(String::isNotBlank))
            "age-of-money-card" -> ageOfMoney(
                row.id, name,
                transactions.filterNot { it.tombstone }
                    .filter { RulesEngine.matches(it, conditions.first, conditions.second, context) },
                context, conditions, start, minOf(end, today),
                meta?.optString("granularity")?.takeIf(String::isNotBlank) ?: "monthly", end,
            )
            "formula-card" -> formula(row.id, name, meta, transactions, context, incomeCategoryIds, budgetMonth, today)
            // [dashboards] renders a live saved report itself; reaching here means it is missing,
            // which upstream's `CustomReportListCards` shows as a deleted-report placeholder.
            "custom-report" -> ReportWidget(row.id, ReportWidgetKind.MISSING_REPORT, name,
                markdown = "This custom report has been deleted.")
            "calendar-card" -> {
                val monthStart = start.withDayOfMonth(1)
                val monthEnd = end.withDayOfMonth(end.lengthOfMonth())
                val calendarFiltered = transactions.asSequence()
                    .filterNot { it.tombstone }
                    .filter { it.date in monthStart.toYmd()..monthEnd.toYmd() }
                    .filter { RulesEngine.matches(it, conditions.first, conditions.second, context) }
                    .toList()
                calendar(row.id, name, calendarFiltered, context.categoryNames).copy(weekStart = firstDayOfWeek)
            }
            "crossover-card" -> crossover(row.id, name, meta, transactions, context, incomeCategoryIds,
                accountBalances, today)
            "budget-analysis-card" -> budgetAnalysis(row.id, name, meta, context, budgetMonth, start, end)
            "sankey-card" -> sankey(row.id, name, filtered, context, incomeCategoryIds, rangeStart, rangeEnd,
                exactDates = sankeyPayRange != null, options = SankeyOptions.from(meta))
            // Upstream's card only uses the tracking-budget source in a tracking budget file.
            // Actual 26.11's `yAxisBase`: `Zero-Based` pins the chart axis to zero, anything else is automatic.
            "balance-forecast-card" -> (if (meta?.optString("source") == "tracking-budget" &&
                budgetMonth(YearMonth.from(start))?.isTracking == true
            ) {
                trackingBudgetForecast(row.id, name, accountBalances, context, budgetMonth, start, end)
            } else {
                scheduleForecasts(row.id, name, meta, transactions, accountBalances, today, schedules, context,
                    transferAccountByPayee, start, end)
            }).copy(zeroBasedAxis = meta?.optString("yAxisBase") == "Zero-Based")
            "monte-carlo-card" -> monteCarlo(row.id, name, meta, accountBalances, today)
            else -> ReportWidget(row.id, ReportWidgetKind.UNSUPPORTED, name, sourceType = row.type)
        }
    }

    /**
     * FIFO port of Actuali's AgeOfMoneyEngine. Values in [ReportPoint] are days, not cents.
     *
     * Mirrors the PWA's `buildTransferInclusionFilter` (age-of-money-spreadsheet.ts): by default
     * (no `account` condition on the widget), a transfer is excluded from the pool unless its
     * counterpart account is off-budget. When the widget's conditions include an `account` filter,
     * a transfer whose counterpart account falls outside that filtered set is also treated as real
     * money entering/leaving the pool, even if the counterpart is itself on-budget (e.g. a filtered
     * checking account paying off an on-budget credit card).
     */
    private fun ageOfMoney(
        id: String, name: String, scoped: List<ActualTransaction>, context: RuleContext,
        conditions: Pair<List<Rule.Condition>, Rule.ConditionsOp>, start: LocalDate, end: LocalDate,
        granularity: String, rangeEnd: LocalDate,
    ): ReportWidget {
        data class Bucket(val date: LocalDate, var remaining: Long)
        val accountConditions = conditions.first.filter { it.field == "account" }
        val endYmd = end.toYmd()
        // Mirrors upstream's income/expense queries, both capped at `end` (already minOf(rawEnd,
        // today)): a transaction dated after the window must never enter the FIFO pool at all, not
        // just be excluded from the *displayed* ages afterward - otherwise a post-dated transaction
        // can still consume/produce buckets and skew every age computed from it.
        val pool = scoped.filter { it.date <= endYmd && it.accountId !in context.offBudgetAccountIds }
            .filter { transaction ->
                val transferAccountId = transaction.transferAccountId
                transferAccountId == null || transferAccountId in context.offBudgetAccountIds ||
                    (accountConditions.isNotEmpty() && !RulesEngine.matches(
                        transaction.copy(accountId = transferAccountId), accountConditions, conditions.second, context,
                    ))
            }
            .sortedWith(compareBy<ActualTransaction> { it.date }.thenBy { it.id })
        val buckets = pool.filter { it.amountCents > 0 }.map { Bucket(it.localDate(), it.amountCents) }
        var bucketIndex = 0
        val ages = mutableListOf<Pair<LocalDate, Int>>()
        pool.filter { it.amountCents < 0 }.forEach { expense ->
            var remaining = -expense.amountCents
            var lastDate: LocalDate? = null
            while (remaining > 0 && bucketIndex < buckets.size) {
                val bucket = buckets[bucketIndex]
                val used = minOf(bucket.remaining, remaining)
                bucket.remaining -= used; remaining -= used
                if (used > 0) lastDate = bucket.date
                if (bucket.remaining <= 0) bucketIndex++
            }
            lastDate?.let {
                ages += expense.localDate() to
                    ChronoUnit.DAYS.between(it, expense.localDate()).toInt().coerceAtLeast(0)
            }
        }
        val displayed = ages.filter { it.first >= YearMonth.from(start).atDay(1) && !it.first.isAfter(end) }
        // Upstream's `calculateGraphData`: one point per daily/weekly (Monday-start)/monthly period,
        // each the rolling average of the last 10 ages so far; periods before the first age are omitted.
        fun period(date: LocalDate): String = when (granularity) {
            "daily" -> date.toString()
            "weekly" -> SavedReportEngine.startOfWeek(date, 1).toString()
            else -> YearMonth.from(date).toString()
        }
        val periods = when (granularity) {
            "daily" -> generateSequence(YearMonth.from(start).atDay(1)) { it.plusDays(1) }.takeWhile { !it.isAfter(end) }
            "weekly" -> generateSequence(SavedReportEngine.startOfWeek(YearMonth.from(start).atDay(1), 1)) { it.plusWeeks(1) }
                .takeWhile { !it.isAfter(end) }
            // Monthly periods run through the range's own end month; daily/weekly stop at today.
            else -> generateSequence(YearMonth.from(start).atDay(1)) { it.plusMonths(1) }.takeWhile { !it.isAfter(rangeEnd) }
        }.map(::period).toList()
        val agesByPeriod = displayed.groupBy({ period(it.first) }, { it.second })
        val soFar = mutableListOf<Int>()
        val points = periods.mapNotNull { key ->
            agesByPeriod[key]?.let(soFar::addAll)
            if (soFar.isEmpty()) null else ReportPoint(key, soFar.takeLast(10).average().roundToLong())
        }
        val current = displayed.takeLast(10).map { it.second }.average().takeUnless { it.isNaN() }?.roundToLong()
        return ReportWidget(id, ReportWidgetKind.AGE_OF_MONEY, name, valueCents = current, points = points)
    }

    private fun formula(
        id: String, name: String, meta: JSONObject?, all: List<ActualTransaction>,
        context: RuleContext, incomeCategoryIds: Set<String>,
        budgetMonth: (YearMonth) -> ActualBudgetMonth?, today: LocalDate,
    ): ReportWidget {
        val expression = meta?.optString("formula").orEmpty().removePrefix("=")
        val queries = meta?.optJSONObject("queries")
        val current = YearMonth.from(today)

        fun transactionQuery(queryName: String, count: Boolean): Double {
            val query = queries?.optJSONObject(queryName) ?: return 0.0
            val frame = query.optJSONObject("timeFrame")?.takeIf { it.has("mode") }
            val dates = frame?.let { timeFrame(it, today, monthSliding = true) }
                ?.let { (start, end) -> start.toYmd()..end.toYmd() }
            val (conditions, op) = parseConditions(query)
            val rows = all.asSequence().filter {
                !it.tombstone && (dates == null || it.date in dates) && RulesEngine.matches(it, conditions, op, context)
            }
            return if (count) rows.count().toDouble() else rows.sumOf { it.amountCents } / 100.0
        }

        fun categories(queryName: String): List<String> {
            val query = queries?.optJSONObject(queryName) ?: return emptyList()
            val (conditions, op) = parseConditions(query)
            val categoryConditions = conditions.filter { it.field == "category" || it.field == "category_group" }
            return context.categoryNames.keys.filter {
                if (categoryConditions.isEmpty()) it !in incomeCategoryIds && it !in context.hiddenCategoryIds
                else categoryMatches(it, categoryConditions, op, context)
            }
        }

        fun queryMonth(queryName: String, start: Boolean): String {
            val frame = queries?.optJSONObject(queryName)?.optJSONObject("timeFrame") ?: return current.toString()
            val range = timeFrame(frame, today, monthSliding = true)
            return YearMonth.from(if (start) range.first else range.second).toString()
        }

        val value = ArithmeticParser(
            expression, ::transactionQuery, ::categories, ::queryMonth,
            { dimension, ids, start, end -> budgetQuery(dimension, ids, start, end, budgetMonth) / 100.0 },
        ).parse()?.times(100)?.takeIf(Double::isFinite)?.roundToLong()
        return ReportWidget(id, ReportWidgetKind.FORMULA, name, valueCents = value,
            markdown = if (value == null) "This formula uses functions Groschen cannot evaluate." else null)
    }

    private fun budgetQuery(
        dimension: String, ids: List<String>, start: YearMonth, end: YearMonth,
        budgetMonth: (YearMonth) -> ActualBudgetMonth?,
    ): Long {
        require(dimension in setOf("budgeted", "spent", "goal", "balance_start", "balance_end"))
        if (ids.isEmpty()) return 0

        fun carryover(month: YearMonth): Long {
            val budget = budgetMonth(month) ?: return 0
            val rows = (budget.categories + budget.hiddenCategories).associateBy { it.categoryId }
            return ids.sumOf { rows[it]?.let { row ->
                if (row.carryoverEnabled) row.availableCents else row.availableCents.coerceAtLeast(0)
            } ?: 0L }
        }
        fun sum(month: YearMonth, field: String): Long {
            val budget = budgetMonth(month) ?: return 0
            val expenses = (budget.categories + budget.hiddenCategories).associateBy { it.categoryId }
            val income = (budget.incomeCategories + budget.hiddenIncomeCategories).associateBy { it.categoryId }
            return ids.sumOf { id ->
                when (field) {
                    "budgeted" -> expenses[id]?.budgetedCents ?: 0L
                    "spent" -> expenses[id]?.spentCents ?: income[id]?.receivedCents ?: 0L
                    "goal" -> expenses[id]?.goalCents ?: 0L
                    else -> error("Invalid budget dimension")
                }
            }
        }

        return when (dimension) {
            "balance_start" -> carryover(start.minusMonths(1))
            "balance_end" -> carryover(end.minusMonths(1)) + sum(end, "budgeted") + sum(end, "spent")
            "budgeted", "spent", "goal" -> generateSequence(start) { if (it == end) null else it.plusMonths(1) }
                .sumOf { sum(it, dimension) }
            else -> error("Invalid budget dimension")
        }
    }

    private fun calendar(
        id: String, name: String, transactions: List<ActualTransaction>,
        categoryNames: Map<String, String> = emptyMap(),
    ): ReportWidget {
        val points = transactions.groupBy { it.localDate() }.toSortedMap().map { (date, rows) ->
            val query = DrillDownQuery(startDate = date.toYmd(), endDate = date.toYmd())
            // Per-category split of the day for the long-press breakdown; totals are unchanged.
            val segments = rows.groupBy { it.categoryId?.let(categoryNames::get)?.ifBlank { null } ?: "Uncategorized" }
                .map { (category, group) ->
                    val income = group.filter { it.amountCents > 0 }.sumOf { it.amountCents }
                    val expense = -group.filter { it.amountCents < 0 }.sumOf { it.amountCents }
                    ReportCategory(category, income - expense, group.map { it.id }, incomeCents = income, expenseCents = expense)
                }
                .sortedByDescending { it.incomeCents.orZero() + it.expenseCents.orZero() }
            ReportPoint(date.toString(), rows.filter { it.amountCents > 0 }.sumOf { it.amountCents },
                -rows.filter { it.amountCents < 0 }.sumOf { it.amountCents }, rows.map { it.id },
                segments = segments, drillDownQuery = query)
        }
        return ReportWidget(id, ReportWidgetKind.CALENDAR, name,
            valueCents = points.sumOf { it.primaryCents }, comparisonCents = points.sumOf { it.secondaryCents }, points = points)
    }

    private fun Long?.orZero() = this ?: 0L

    /**
     * Ported from Actual's `crossover-spreadsheet.ts` (`recalculate`): the historical window builds
     * per-selected-account monthly balances (starting balance = running total through the end of the
     * first month, then walked forward by each month's posted deltas) to derive the default annual
     * return as the CAGR between the first and last historical balance, and to chart real
     * income-vs-expenses per historical month. The projection seeds from the *last historical
     * balance* (not the account's live balance), grows monthly by the explicit `estimatedReturn` (if
     * set) or that CAGR, and projects expenses with the widget's `projectionType`
     * (`hampel`/`median`/`mean`) over the zero-filled monthly expense series, not a plain average.
     */
    private fun crossover(
        id: String, name: String, meta: JSONObject?, all: List<ActualTransaction>, context: RuleContext,
        incomeCategoryIds: Set<String>, accountBalances: Map<String, Long>, today: LocalDate,
    ): ReportWidget {
        val live = all.filterNot { it.tombstone }
        val selectedAccounts = meta?.optJSONArray("incomeAccountIds")?.strings()?.toSet().orEmpty()
            .ifEmpty { accountBalances.keys }
        // Mirrors upstream's `expenseCategoryIds` memo: an explicit (even empty) list is honored,
        // but when the widget hasn't set one, the default is every non-income category - not
        // "match everything". Hidden categories are dropped from either set unless
        // `showHiddenCategories` is on, even when the explicit list names them.
        val explicitExpenseCategories = meta?.optJSONArray("expenseCategoryIds")?.strings()?.toSet()
        val showHiddenCategories = meta?.optBoolean("showHiddenCategories", false) ?: false

        val previousMonth = YearMonth.from(today).minusMonths(1)
        val earliestMonth = live.minOfOrNull { YearMonth.from(it.localDate()) } ?: previousMonth
        val timeFrameMeta = meta?.optJSONObject("timeFrame")
        fun storedMonth(key: String) = timeFrameMeta?.optString(key)?.let(::month)
        val start: YearMonth
        val end: YearMonth
        when (timeFrameMeta?.optString("mode") ?: "full") {
            "sliding-window" -> {
                val storedStart = storedMonth("start"); val storedEnd = storedMonth("end")
                if (storedStart != null && storedEnd != null) {
                    // Mirrors upstream's `calculateTimeRange`/`getLatestRange` plus Crossover.tsx's
                    // own -1-month shift: preserve the stored window's WIDTH but re-anchor it live to
                    // end at "previous month" every time the widget is computed, instead of statically
                    // shifting the stored start/end - otherwise the window (and the CAGR/expense base
                    // it drives) silently goes stale the longer it's been since the widget was saved.
                    val widthMonths = ChronoUnit.MONTHS.between(storedStart, storedEnd)
                    end = previousMonth.coerceIn(earliestMonth, previousMonth)
                    start = previousMonth.minusMonths(widthMonths).coerceIn(earliestMonth, previousMonth)
                } else {
                    start = earliestMonth; end = previousMonth
                }
            }
            "full" -> { start = earliestMonth; end = previousMonth }
            else -> {
                start = (storedMonth("start") ?: earliestMonth).coerceIn(earliestMonth, previousMonth)
                end = (storedMonth("end") ?: previousMonth).coerceIn(earliestMonth, previousMonth)
            }
        }
        val rangeEnd = if (end.isBefore(start)) start else end
        val months = generateSequence(start) { it.plusMonths(1) }.takeWhile { !it.isAfter(rangeEnd) }.toList()
        val startYmd = start.atDay(1).toYmd()
        val startEndYmd = start.atEndOfMonth().toYmd()
        val rangeEndYmd = rangeEnd.atEndOfMonth().toYmd()

        // Total balance across selected accounts per historical month, seeded from the running
        // balance through the end of the start month and walked forward by later months' deltas.
        val historicalBalances = LongArray(months.size)
        selectedAccounts.forEach { accountId ->
            val accountTx = live.filter { it.accountId == accountId }
            var running = accountTx.filter { it.date <= startEndYmd }.sumOf { it.amountCents }
            val deltasByMonth = accountTx.filter { it.date in startYmd..rangeEndYmd }
                .filter { YearMonth.from(it.localDate()) != start }
                .groupBy { YearMonth.from(it.localDate()) }
                .mapValues { (_, rows) -> rows.sumOf { it.amountCents } }
            months.forEachIndexed { i, m ->
                running += deltasByMonth[m] ?: 0L
                historicalBalances[i] += running
            }
        }

        // Mirrors upstream's expense AQL query exactly: transactions are matched purely by category
        // membership and date range (no amount-sign, transfer, or off-budget filtering), and the
        // whole category's monthly sum is negated - a refund/reimbursement posted to an expense
        // category nets against that month's spend instead of being dropped, which would otherwise
        // inflate the projected expense (and understate years-to-retire parity with the PWA).
        val expenseByMonth = live.asSequence()
            .filter { it.date in startYmd..rangeEndYmd &&
                it.categoryId != null &&
                (explicitExpenseCategories?.contains(it.categoryId) ?: (it.categoryId !in incomeCategoryIds)) &&
                (showHiddenCategories || it.categoryId !in context.hiddenCategoryIds) }
            .groupBy { YearMonth.from(it.localDate()) }
            .mapValues { (_, rows) -> -rows.sumOf { it.amountCents } }

        val swr = meta?.optDouble("safeWithdrawalRate", 0.04)?.takeIf { it > 0 } ?: 0.04
        val monthlySwr = swr / 12.0

        val points = mutableListOf<ReportPoint>()
        months.forEachIndexed { i, m ->
            points += ReportPoint(m.toString(), (historicalBalances[i] * monthlySwr).roundToLong(), expenseByMonth[m] ?: 0L)
        }

        // Default (historical) monthly return: CAGR between the first and last non-zero historical balance.
        var defaultMonthlyReturn: Double? = null
        if (historicalBalances.size >= 2) {
            var startingBalance = historicalBalances[0].toDouble()
            val finalBalance = historicalBalances.last().toDouble()
            val n = historicalBalances.size - 1
            if (startingBalance == 0.0) {
                for (i in 1 until historicalBalances.size) {
                    if (historicalBalances[i] != 0L) { startingBalance = historicalBalances[i].toDouble(); break }
                }
            }
            defaultMonthlyReturn = if (startingBalance > 0 && finalBalance > 0 && n > 0) {
                Math.pow(finalBalance / startingBalance, 1.0 / n).minus(1).takeIf { it.isFinite() } ?: 0.0
            } else 0.0
        }
        val explicitAnnualReturn = meta?.optDouble("estimatedReturn", Double.NaN)?.takeIf { it.isFinite() }
        val monthlyReturn = explicitAnnualReturn?.let { Math.pow(1 + it, 1.0 / 12) - 1 } ?: defaultMonthlyReturn
        val contribution = meta?.optDouble("expectedContribution", 0.0)?.roundToLong() ?: 0L
        val adjustmentFactor = meta?.optDouble("expenseAdjustmentFactor", 1.0)?.takeIf { it.isFinite() } ?: 1.0

        val expenseSeries = months.map { (expenseByMonth[it] ?: 0L).toDouble() }
        val flatExpense = when (meta?.optString("projectionType", "hampel") ?: "hampel") {
            "median" -> median(expenseSeries)
            "mean" -> mean(expenseSeries)
            else -> hampelFilteredMedian(expenseSeries)
        }
        val adjustedExpenses = (maxOf(0.0, flatExpense) * adjustmentFactor).roundToLong()

        // Unrounded like upstream; only the income/expense comparison and plotted values round.
        var projectedBalance = (historicalBalances.lastOrNull() ?: 0L).toDouble()
        var monthCursor = rangeEnd
        var crossoverIteration: Int? = null
        var crossoverMonth: YearMonth? = null
        for (i in 1..600) {
            monthCursor = monthCursor.plusMonths(1)
            projectedBalance += contribution
            monthlyReturn?.let { projectedBalance *= 1 + it }
            val projectedIncome = (projectedBalance * monthlySwr).roundToLong()
            val reached = projectedIncome >= adjustedExpenses
            if (i % 12 == 0 || (crossoverIteration == null && reached)) {
                points += ReportPoint(monthCursor.toString(), projectedIncome, adjustedExpenses)
            }
            if (crossoverIteration == null && reached) { crossoverIteration = i; crossoverMonth = monthCursor }
            if (crossoverIteration != null && i > crossoverIteration + 12) break
        }
        // Upstream's `differenceInMonths(crossoverDate, now)`: whole months from today to the first
        // of the crossover month.
        val monthsToRetire = crossoverMonth?.let { ChronoUnit.MONTHS.between(today, it.atDay(1)) }?.coerceAtLeast(0)
        return ReportWidget(id, ReportWidgetKind.CROSSOVER, name, valueCents = monthsToRetire,
            comparisonCents = adjustedExpenses, points = points)
    }

    private fun median(values: List<Double>): Double {
        if (values.isEmpty()) return 0.0
        if (values.size == 1) return values[0]
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 0) (sorted[mid - 1] + sorted[mid]) / 2 else sorted[mid]
    }

    /** Percentiles a Monte Carlo point reports: 10th, 25th, 50th (median), 75th and 90th. */
    private val MONTE_CARLO_PERCENTILES = listOf(0.10, 0.25, 0.50, 0.75, 0.90)

    /** Linearly interpolated percentile of an already sorted array. */
    internal fun percentileOfSorted(sorted: DoubleArray, fraction: Double): Long {
        val position = (sorted.size - 1) * fraction
        val lower = position.toInt()
        val upper = kotlin.math.ceil(position).toInt().coerceAtMost(sorted.size - 1)
        val weight = position - lower
        return (sorted[lower] * (1 - weight) + sorted[upper] * weight).roundToLong()
    }

    private fun mean(values: List<Double>): Double = if (values.isEmpty()) 0.0 else values.sum() / values.size

    private fun hampelFilteredMedian(values: List<Double>): Double {
        if (values.isEmpty()) return 0.0
        if (values.size == 1) return values[0]
        val med = median(values)
        val mad = median(values.map { kotlin.math.abs(it - med) })
        val threshold = 3.0
        val lower = med - 1.4826 * mad * threshold
        val upper = med + 1.4826 * mad * threshold
        val filtered = values.filter { it in lower..upper }
        return median(filtered)
    }

    /**
     * Ported from Actual's `budget-analysis-spreadsheet.ts`: reads each month's budget-engine cells
     * (already computed via [ActualBudgetDatabase.fetchBudgetMonth]'s own carry-forward walk, which
     * matches upstream `summarizeMonthCategories`/`getNextRunningBalance` - positive leftover always
     * rolls over, negative leftover only when the category has rollover overspending enabled),
     * scoped to the widget's own category/category-group conditions and `showHiddenCategories` meta,
     * instead of a naive unfiltered transaction sum.
     */
    private fun budgetAnalysis(
        id: String, name: String, meta: JSONObject?, context: RuleContext,
        budgetMonth: (YearMonth) -> ActualBudgetMonth?, start: LocalDate, end: LocalDate,
    ): ReportWidget {
        val conditions = parseConditions(meta)
        val categoryConditions = conditions.first.filter { it.field == "category" || it.field == "category_group" }
        val showHidden = meta?.optBoolean("showHiddenCategories", false) ?: false
        // Upstream's `isBaseCategory` (#9470) drops a category that is hidden or sits in a hidden
        // group unless `showHiddenCategories` is on; a condition operator it doesn't handle matches
        // no category (so an `and` widget with one is empty), unlike Spending's budget fallback.
        fun selected(month: YearMonth): List<ActualCategoryBudget> {
            val budget = budgetMonth(month) ?: return emptyList()
            val pool = (budget.categories + budget.hiddenCategories).filter { showHidden || !(it.hidden || it.groupHidden) }
            return if (categoryConditions.isEmpty()) pool else pool.filter {
                categoryMatches(it.categoryId, categoryConditions, conditions.second, context)
            }
        }
        val monthsInRange = generateSequence(YearMonth.from(start)) { it.plusMonths(1) }
            .takeWhile { !it.isAfter(YearMonth.from(end)) }.toList()
        // Upstream's `summarizeMonthCategories`: a negative balance on a category without rollover
        // is zeroed at the month boundary and surfaces as the next month's overspending adjustment.
        // It starts from the month before the range (upstream #9470), not from zero.
        var overspendingFromPreviousMonth = monthsInRange.firstOrNull()?.minusMonths(1)?.let { selected(it) }
            .orEmpty().filter { it.availableCents < 0 && !it.carryoverEnabled }.sumOf { -it.availableCents }
        val points = monthsInRange.map { month ->
            val categories = selected(month)
            val point = ReportPoint(
                month.toString(),
                categories.sumOf { it.budgetedCents },
                categories.sumOf { -it.spentCents },
                tertiaryCents = categories.sumOf { it.availableCents },
                overspendingCents = overspendingFromPreviousMonth,
                // The month's spending in the selected categories, for tapping the Spent bar. No query
                // when nothing is selected: an empty category set would mean "every category".
                drillDownQuery = categories.map { it.categoryId }.toSet().takeIf { it.isNotEmpty() }?.let { ids ->
                    DrillDownQuery(
                        startDate = month.atDay(1).toYmd(), endDate = month.atEndOfMonth().toYmd(),
                        categoryIds = ids, direction = DrillDownDirection.EXPENSE, month = month.toString(),
                    )
                },
            )
            overspendingFromPreviousMonth = categories
                .filter { it.availableCents < 0 && !it.carryoverEnabled }.sumOf { -it.availableCents }
            point
        }
        return ReportWidget(id, ReportWidgetKind.BUDGET_ANALYSIS, name, points = points,
            valueCents = points.sumOf { it.primaryCents }, comparisonCents = points.sumOf { it.secondaryCents },
            balanceCents = points.lastOrNull()?.tertiaryCents)
    }

    /**
     * Upstream's `mode = budgeted` Sankey (`createBudgetSpreadsheet` and `createBudgetGraph`): the
     * range's received income and money carried in flow into "Available funds", then into
     * "Budgeted", the category groups and categories, "To budget", "For <next month>" and
     * "Overspent". Amounts add the range's calendar-month budget cells, in integer cents.
     */
    private fun budgetedSankey(
        id: String, name: String, context: RuleContext,
        conditions: Pair<List<Rule.Condition>, Rule.ConditionsOp>,
        budgetMonth: (YearMonth) -> ActualBudgetMonth?, start: YearMonth, end: YearMonth,
        options: SankeyOptions,
    ): ReportWidget {
        val months = generateSequence(start) { it.plusMonths(1) }.takeWhile { it <= end }
            .map(budgetMonth).toList()
        val categoryConditions = conditions.first.filter { it.field == "category" || it.field == "category_group" }
        fun includes(categoryId: String) = categoryConditions.isEmpty() ||
            categoryMatches(categoryId, categoryConditions, conditions.second, context)

        val budgets = months.filterNotNull()
        val entries = mutableListOf<SankeyBudgetEntry>()
        budgets.flatMap { it.incomeCategories + it.hiddenIncomeCategories }
            .filter { includes(it.categoryId) }.groupBy { it.categoryId }.values.forEach { rows ->
                val cents = rows.sumOf { it.receivedCents }
                if (cents != 0L) entries += SankeyBudgetEntry("Income", "income", rows.first().categoryName, rows.first().categoryId, true, cents)
            }
        budgets.flatMap { it.categories + it.hiddenCategories }
            .filter { includes(it.categoryId) }.groupBy { it.categoryId }.values.forEach { rows ->
                val cents = rows.sumOf { it.budgetedCents }
                val first = rows.first()
                if (cents != 0L) entries += SankeyBudgetEntry(first.groupName, first.groupId, first.categoryName, first.categoryId, false, cents)
            }

        val last = months.lastOrNull()
        val formatter = java.time.format.DateTimeFormatter.ofPattern("MMM yyyy", java.util.Locale.ENGLISH)
        val totals = SankeyBudgetTotals(
            toBudget = last?.toBudgetCents ?: 0L,
            // Actua carries the held-back amount ("For <next month>") rather than recomputing it from the next month.
            forNextMonth = if (last != null && !last.isTracking) last.bufferedCents.takeIf { it != 0L } ?: last.autoBufferedCents else 0L,
            fromPreviousMonth = months.firstOrNull()?.fromLastMonthCents ?: 0L,
            lastMonthOverspent = budgets.sumOf { it.lastMonthOverspentCents },
            previousMonthLabel = start.minusMonths(1).format(formatter),
            nextMonthLabel = end.plusMonths(1).format(formatter),
        )
        val diagram = buildSankeyDiagram(
            createBudgetGraph(entries, totals), options, sankeyBudgetOrder(context), 0, 0, budgeted = true,
        )
        return ReportWidget(
            id, ReportWidgetKind.SANKEY, name, valueCents = diagram.inflowCents, comparisonCents = diagram.outflowCents,
            subtitle = if (start == end) start.format(formatter) else "${start.format(formatter)} - ${end.format(formatter)}",
            sankey = diagram,
        )
    }

    /** The budget's category groups and their categories in order, for `categorySort = budget-order`. */
    private fun sankeyBudgetOrder(context: RuleContext) = SankeyBudgetOrder(
        context.categoryGroupNames.keys.map { groupId ->
            groupId to context.categoryGroupIds.filterValues { it == groupId }.keys.toList()
        },
    )

    /**
     * Upstream's Sankey `spent` mode (`sankey-spreadsheet.ts`, `fetchCategoryData`,
     * `fetchTransferData` and `createTransactionsGraph`): only categorized transactions count,
     * netted per category, account and payee, and each net's sign decides its side. Money flows from
     * payees through income categories and accounts to category groups and categories, with
     * transfers between accounts drawn account to account when `showTransfers` is on. Uncategorized
     * rows have no category and stay out.
     */
    private fun sankey(
        id: String, name: String, transactions: List<ActualTransaction>, context: RuleContext,
        incomeCategoryIds: Set<String>, start: LocalDate, end: LocalDate, exactDates: Boolean = false,
        options: SankeyOptions = SankeyOptions(),
    ): ReportWidget {
        val categoryOrder = context.categoryNames.keys.withIndex().associate { (i, id) -> id to i }
        val entries = transactions.filter { it.categoryId != null && it.categoryId in context.categoryNames }
            .groupBy { tx ->
                // Upstream's `aggregateCategoryData`: with `groupAccounts` a category (and payee) nets across accounts.
                Triple(tx.categoryId!!, if (options.groupAccounts) null else tx.accountId, tx.payeeId.orEmpty())
            }
            .mapNotNull { (key, rows) ->
                val (categoryId, accountId, payeeId) = key
                val net = rows.sumOf { it.amountCents }
                if (options.groupAccounts && net == 0L) return@mapNotNull null
                val groupId = context.categoryGroupIds[categoryId].orEmpty().ifBlank { "ungrouped" }
                SankeyEntry(
                    categoryGroup = context.categoryGroupNames[groupId].orEmpty().ifBlank { "Other" },
                    categoryGroupId = groupId,
                    category = context.categoryNames[categoryId].orEmpty().ifBlank { "Other" },
                    categoryId = categoryId,
                    value = kotlin.math.abs(net),
                    isIncome = categoryId in incomeCategoryIds,
                    isNegative = net < 0,
                    accountName = if (accountId == null) "Income" else context.accountNames[accountId].orEmpty().ifBlank { "(Unnamed account)" },
                    accountId = accountId ?: SankeyKeys.ALL_ACCOUNTS,
                    payeeName = context.payeeNames[payeeId].orEmpty(),
                    payeeId = payeeId,
                )
            }
            .sortedBy { categoryOrder[it.categoryId] ?: Int.MAX_VALUE }
        val transferRows = if (options.showTransfers && !options.groupAccounts) {
            transactions.filter { it.transferId != null && it.accountId !in context.offBudgetAccountIds }.map {
                SankeyTransferRow(it.id, it.amountCents, it.accountId, context.accountNames[it.accountId].orEmpty(), it.transferId!!)
            }
        } else emptyList()
        val diagram = buildSankeyDiagram(
            createTransactionsGraph(entries, aggregateTransferPairs(transferRows), options.groupAccounts),
            options, sankeyBudgetOrder(context), start.toYmd(), end.toYmd(), budgeted = false,
        )
        val formatter = java.time.format.DateTimeFormatter.ofPattern("MMM yyyy", java.util.Locale.ENGLISH)
        val subtitle = if (exactDates) "$start - $end"
            else if (YearMonth.from(start) == YearMonth.from(end)) start.format(formatter)
            else "${start.format(formatter)} - ${end.format(formatter)}"
        return ReportWidget(id, ReportWidgetKind.SANKEY, name, valueCents = diagram.inflowCents,
            comparisonCents = diagram.outflowCents, subtitle = subtitle, sankey = diagram)
    }

    /**
     * The schedule-sourced Balance Forecast card: the saved range, or a rolling one that starts today
     * when `monthsFromToday` is set (upstream #9207), as one line or, with a saved `series`, one forecast
     * per named line (upstream #9209) over the same range.
     */
    private fun scheduleForecasts(
        id: String, name: String, meta: JSONObject?, all: List<ActualTransaction>,
        balances: Map<String, Long>, today: LocalDate,
        schedules: List<ActualScheduleSummary>, context: RuleContext,
        transferAccountByPayee: Map<String, String>,
        savedStart: LocalDate, savedEnd: LocalDate,
    ): ReportWidget {
        val (rangeStart, rangeEnd) = forecastRange(meta, today, savedStart, savedEnd)
        val series = forecastSeries(meta)
        if (series.isEmpty()) {
            return balanceForecast(id, name, meta, all, balances, today, schedules, context, transferAccountByPayee, rangeStart, rangeEnd)
        }
        val lines = series.map { line ->
            // A line's own accounts and conditions replace the widget's, as upstream's per-line request does.
            val lineMeta = JSONObject(meta?.toString() ?: "{}").apply {
                remove("accounts"); remove("conditions"); remove("conditionsOp")
                line.opt("accounts")?.takeIf { it is JSONArray }?.let { put("accounts", it) }
                line.optJSONArray("conditions")?.let { put("conditions", it) }
                line.optString("conditionsOp").takeIf(String::isNotBlank)?.let { put("conditionsOp", it) }
            }
            val widget = balanceForecast(id, name, lineMeta, all, balances, today, schedules, context,
                transferAccountByPayee, rangeStart, rangeEnd)
            ReportLine(line.optString("name"), widget.points, widget.valueCents ?: 0L, widget.comparisonCents ?: 0L)
        }
        val first = lines.first()
        return ReportWidget(
            id, ReportWidgetKind.BALANCE_FORECAST, name,
            valueCents = first.endingCents, comparisonCents = first.lowCents, points = first.points,
            subtitle = "Compared lines: ${lines.joinToString(", ") { it.name.ifBlank { "Unnamed" } }}",
            lines = lines,
        )
    }

    /**
     * Upstream `resolveBalanceForecastRange`: a positive whole `monthsFromToday` runs from today through the
     * day before its anniversary, inclusive; otherwise the saved (whole-month) range applies.
     */
    internal fun forecastRange(
        meta: JSONObject?, today: LocalDate, savedStart: LocalDate, savedEnd: LocalDate,
    ): Pair<LocalDate, LocalDate> {
        val months = (meta?.opt("monthsFromToday") as? Number)?.toDouble()
            ?.takeIf { it > 0 && it % 1.0 == 0.0 && it <= 1200 }?.toLong()
        return if (months == null) savedStart to savedEnd else today to today.plusMonths(months).minusDays(1)
    }

    /** The saved `series` objects of a Balance Forecast card; empty for a single-line forecast. */
    internal fun forecastSeries(meta: JSONObject?): List<JSONObject> {
        val array = meta?.optJSONArray("series") ?: return emptyList()
        return (0 until array.length()).mapNotNull { array.optJSONObject(it) }
    }

    /**
     * Ported from Actual's `forecast/generate` (loot-core `server/forecast/forecast-projection.ts`):
     * a starting balance summed from every posted transaction before the window, walked forward
     * day by day by posted transactions plus projected schedule occurrences, sampled once per
     * month for the chart. `valueCents` is the ending balance, `comparisonCents` the lowest daily
     * combined balance across the window ("Low"), and `subtitle` the scheduled-transactions note.
     */
    private fun balanceForecast(
        id: String, name: String, meta: JSONObject?, all: List<ActualTransaction>,
        balances: Map<String, Long>, today: LocalDate,
        schedules: List<ActualScheduleSummary>, context: RuleContext,
        transferAccountByPayee: Map<String, String>,
        rangeStart: LocalDate, rangeEnd: LocalDate,
    ): ReportWidget {
        val explicitAccounts = meta?.optJSONArray("accounts")?.strings()?.toSet()
        val selected = explicitAccounts.orEmpty().ifEmpty { balances.keys }
        // Mirrors upstream's `includeAccountlessSchedules: meta?.accounts === undefined`: a schedule
        // with no linked account only counts toward the forecast when the widget has no explicit
        // account filter at all - an explicit filter (even one listing every account) excludes them.
        val includeAccountlessSchedules = explicitAccounts == null
        val conditions = parseConditions(meta)
        val firstForecastDate = if (rangeEnd.isBefore(today)) rangeStart else maxOf(rangeStart, today)
        val startYmd = rangeStart.toYmd(); val endYmd = rangeEnd.toYmd(); val firstForecastYmd = firstForecastDate.toYmd()

        val relevant = all.asSequence().filterNot { it.tombstone }
            .filter { it.accountId in selected }
            .filter { RulesEngine.matches(it, conditions.first, conditions.second, context) }
            .toList()
        val startingBalance = relevant.filter { it.date < startYmd }.sumOf { it.amountCents }
        val postedByDate = relevant.filter { it.date in startYmd..endYmd }
            .groupBy { it.date }.mapValues { (_, rows) -> rows.sumOf { it.amountCents } }
        val postedDatesByScheduleId = relevant.mapNotNull { tx -> tx.scheduleId?.let { it to tx.date } }
            .groupBy({ it.first }, { it.second })

        // Mirrors upstream's `isScheduleOccurrencePosted`: an occurrence that already has a matching
        // posted transaction (e.g. a bill paid earlier this cycle) must not also be projected as a
        // synthetic schedule delta, or the running balance double-counts it.
        fun isOccurrencePosted(schedule: ActualScheduleSummary, day: DayDate): Boolean {
            val postedDates = postedDatesByScheduleId[schedule.id] ?: return false
            val matchStartYmd = ScheduleStatusCalculator.occurrenceMatchStartDate(
                day, schedule.dateOp, schedule.postsTransaction,
            ).yyyymmdd
            return postedDates.any { it in matchStartYmd..day.yyyymmdd }
        }

        val transferPayeeByAccount = transferAccountByPayee.entries.associate { (payee, account) -> account to payee }
        fun includesAccount(accountId: String?) =
            if (accountId == null) includeAccountlessSchedules else accountId in selected

        val scheduleDeltasByDate = mutableMapOf<Int, Long>()
        val scheduleCountByDate = mutableMapOf<Int, MutableSet<String>>()
        // Net change per scheduled occurrence after the filters, so a transfer's two legs count once
        // (upstream `summarizeForecastContributors`, #9208).
        val occurrences = mutableMapOf<Pair<String, Int>, ForecastContributor>()
        schedules.forEach schedule@{ schedule ->
            if (schedule.completed) return@schedule
            val accountId = schedule.accountId
            // Mirrors upstream's `buildFutureScheduleOccurrences`: a schedule paying a transfer payee
            // also projects the receiving leg (-amount) into that payee's account, so a transfer
            // between two forecast accounts nets out instead of reading as money leaving both.
            val transferAccountId = schedule.payeeId?.let(transferAccountByPayee::get)
                ?.takeIf { accountId != null && it != accountId }
            if (!includesAccount(accountId) && (transferAccountId == null || transferAccountId !in selected)) return@schedule
            val amount = schedule.postAmount
            // Upstream clears the category on both legs when neither side crosses the budget boundary.
            val categoryId = if (transferAccountId != null &&
                (accountId in context.offBudgetAccountIds) == (transferAccountId in context.offBudgetAccountIds)
            ) null else schedule.categoryId
            val occurrenceDays = when (val condition = schedule.dateCondition) {
                is ScheduleDateCondition.Fixed -> listOf(condition.day)
                is ScheduleDateCondition.Recurring -> schedule.nextDate?.let { nextDate ->
                    ScheduleRecurrence.upcomingDates(condition.config, 400, nextDate)
                }.orEmpty()
                ScheduleDateCondition.Unsupported, null -> emptyList()
            }
            occurrenceDays.forEach { day ->
                val ymd = day.yyyymmdd
                if (ymd < firstForecastYmd || ymd > endYmd) return@forEach
                if (isOccurrencePosted(schedule, day)) return@forEach
                val legs = buildList {
                    if (includesAccount(accountId)) add(Triple(accountId ?: UNASSIGNED_SCHEDULE_ACCOUNT_ID, amount, schedule.payeeId))
                    if (transferAccountId != null && transferAccountId in selected) {
                        add(Triple(transferAccountId, -amount, accountId?.let(transferPayeeByAccount::get)))
                    }
                }
                legs.forEach { (legAccountId, legAmount, legPayeeId) ->
                    val synthetic = ActualTransaction(
                        "schedule-${schedule.id}-$ymd-$legAccountId", legAccountId, ymd, legAmount,
                        legPayeeId, null, categoryId, null, null, false, false, null, false, null,
                        false, null, null, null, null,
                    )
                    if (!RulesEngine.matches(synthetic, conditions.first, conditions.second, context)) return@forEach
                    scheduleDeltasByDate[ymd] = (scheduleDeltasByDate[ymd] ?: 0L) + legAmount
                    // Keyed by schedule like upstream's `countForecastScheduledOccurrences`, so a
                    // transfer's two legs count as one scheduled transaction.
                    scheduleCountByDate.getOrPut(ymd, ::mutableSetOf).add(schedule.id)
                    val occurrence = occurrences[schedule.id to ymd]
                    occurrences[schedule.id to ymd] = ForecastContributor(
                        schedule.id, schedule.name.orEmpty(), (occurrence?.amountCents ?: 0L) + legAmount, 1,
                        isTransfer = transferAccountId != null, isAccountless = accountId == null,
                    )
                }
            }
        }

        var runningBalance = startingBalance
        var lowestBalance = Long.MAX_VALUE
        var scheduledOccurrenceCount = 0
        val points = mutableListOf<ReportPoint>()
        var day = rangeStart
        while (!day.isAfter(rangeEnd)) {
            val ymd = day.toYmd()
            runningBalance += (postedByDate[ymd] ?: 0L) + (scheduleDeltasByDate[ymd] ?: 0L)
            scheduledOccurrenceCount += scheduleCountByDate[ymd]?.size ?: 0
            if (runningBalance < lowestBalance) lowestBalance = runningBalance
            if (day == YearMonth.from(day).atEndOfMonth() || day == rangeEnd) {
                val query = DrillDownQuery(endDate = day.toYmd(), accountIds = selected)
                points += ReportPoint(
                    YearMonth.from(day).toString(), runningBalance, drillDownQuery = query,
                    isForecast = !day.isBefore(firstForecastDate),
                )
            }
            day = day.plusDays(1)
        }
        if (points.isEmpty()) {
            val query = DrillDownQuery(endDate = rangeStart.toYmd(), accountIds = selected)
            points += ReportPoint(
                YearMonth.from(rangeStart).toString(), runningBalance, drillDownQuery = query,
                isForecast = !rangeStart.isBefore(firstForecastDate),
            )
        }
        if (lowestBalance == Long.MAX_VALUE) lowestBalance = runningBalance

        val hasFilters = conditions.first.isNotEmpty()
        val subtitle = when {
            scheduledOccurrenceCount == 0 && hasFilters -> "Filtered running total only; no scheduled occurrences in this range"
            scheduledOccurrenceCount == 0 -> "No scheduled transactions in this range"
            hasFilters -> "$scheduledOccurrenceCount scheduled transactions included (filtered running total)"
            else -> "$scheduledOccurrenceCount scheduled transactions included"
        }
        return ReportWidget(
            id, ReportWidgetKind.BALANCE_FORECAST, name,
            valueCents = points.last().primaryCents, comparisonCents = lowestBalance,
            points = points, subtitle = subtitle,
            forecastBreakdown = forecastBreakdown(
                startingBalance, postedByDate.values.sum(), runningBalance, occurrences.values,
            ),
        )
    }

    /**
     * Upstream `summarizeForecastContributors` (#9208): scheduled occurrences grouped by schedule and
     * direction, largest first. An occurrence that nets to zero (a transfer between forecast accounts)
     * is counted separately and left out of the lists.
     */
    internal fun forecastBreakdown(
        openingCents: Long, recordedNetCents: Long, endingCents: Long, occurrences: Collection<ForecastContributor>,
    ): ForecastBreakdown {
        val groups = mutableMapOf<Pair<String, Boolean>, ForecastContributor>()
        var internalTransfers = 0
        occurrences.forEach { occurrence ->
            if (occurrence.amountCents == 0L) {
                if (occurrence.isTransfer) internalTransfers++
                return@forEach
            }
            // A schedule can change direction after rules run, so both sides stay visible.
            val key = occurrence.scheduleId to (occurrence.amountCents > 0)
            groups[key] = groups[key]?.let {
                it.copy(
                    amountCents = it.amountCents + occurrence.amountCents, count = it.count + 1,
                    isTransfer = it.isTransfer || occurrence.isTransfer,
                    isAccountless = it.isAccountless || occurrence.isAccountless,
                )
            } ?: occurrence
        }
        val contributors = groups.values.sortedWith(
            compareByDescending<ForecastContributor> { abs(it.amountCents) }
                .thenBy { it.scheduleName }.thenBy { it.scheduleId },
        )
        return ForecastBreakdown(
            openingCents = openingCents, recordedNetCents = recordedNetCents,
            scheduledNetCents = contributors.sumOf { it.amountCents }, endingCents = endingCents,
            inflows = contributors.filter { it.amountCents > 0 }, outflows = contributors.filter { it.amountCents < 0 },
            internalTransferCount = internalTransfers,
        )
    }

    /**
     * Upstream's `projectTrackingBudgetForecast` (`forecast/forecast-tracking-budget.ts`): starting
     * from every on-budget account's current balance, each month of the range adds its budgeted
     * income minus its budgeted expenses (the sheet's `total-budget-income` and `total-budgeted`),
     * one point per month. Account and condition filters don't apply to this source.
     */
    private fun trackingBudgetForecast(
        id: String, name: String, balances: Map<String, Long>, context: RuleContext,
        budgetMonth: (YearMonth) -> ActualBudgetMonth?, start: LocalDate, end: LocalDate,
    ): ReportWidget {
        var running = balances.filterKeys { it !in context.offBudgetAccountIds }.values.sum()
        val startingBalance = running
        val points = generateSequence(YearMonth.from(start)) { it.plusMonths(1) }
            .takeWhile { !it.isAfter(YearMonth.from(end)) }.map { month ->
                val budget = budgetMonth(month)
                val income = budget?.let { it.incomeCategories + it.hiddenIncomeCategories }.orEmpty().sumOf { it.budgetedCents }
                val expenses = budget?.let { it.categories + it.hiddenCategories }.orEmpty().sumOf { it.budgetedCents }
                running += income - expenses
                ReportPoint(month.toString(), running, isForecast = true)
            }.toList()
        return ReportWidget(
            id, ReportWidgetKind.BALANCE_FORECAST, name,
            valueCents = points.lastOrNull()?.primaryCents ?: startingBalance,
            comparisonCents = points.minOfOrNull { it.primaryCents } ?: startingBalance,
            points = points,
            subtitle = "Forecast = starting balance + budgeted income - budgeted expenses",
        )
    }

    /**
     * Ported from Actual's `runMonteCarloSimulation` (desktop-client
     * `reports/reports/monte-carlo/monteCarloSimulation.ts`): a stochastic
     * drawdown simulation, not a deterministic compound-interest formula.
     * Simplified to the widget's common configuration - normal-distributed
     * yearly returns per pot, proportional or sequential withdrawal, optional
     * inflation and contributions - and drops upstream's dynamic withdrawal
     * rules, tax bands, fees and historical-return replay models, which
     * Actua's widget meta never configures. `percentage` is the success rate
     * (share of runs that never failed to fund a year's spending before
     * [subtitle]'s target age), and `points` are the median/10th-percentile
     * ending-balance bands per simulated year, driving the chart's
     * uncertainty cone.
     */
    private fun monteCarlo(
        id: String, name: String, meta: JSONObject?, balances: Map<String, Long>, today: LocalDate,
    ): ReportWidget {
        data class Pot(val balance: Double, val meanReturn: Double, val stdDev: Double, val accessAge: Int?)
        data class SpendingPhase(val fromAge: Int?, val annualWithdrawal: Double)
        data class Contribution(val potId: String, val fromAge: Int?, val toAge: Int?, val annualAmount: Double, val adjustsWithInflation: Boolean)
        data class LumpSum(val age: Int, val amount: Double, val adjustsWithInflation: Boolean, val sourcePotId: String?)

        val totalBalance = balances.values.sum().coerceAtLeast(0).toDouble()
        val potsMeta = meta?.optJSONArray("pots")
        val potIds = mutableListOf<String>()
        val pots = if (potsMeta != null && potsMeta.length() > 0) (0 until potsMeta.length()).mapNotNull { index ->
            val potMeta = potsMeta.optJSONObject(index) ?: return@mapNotNull null
            potIds += potMeta.optString("id", "pot-$index")
            val accountId = potMeta.optString("accountId").takeIf(String::isNotBlank)
            val starting = (accountId?.let(balances::get) ?: potMeta.optLong("startingBalance", 0)).toDouble().coerceAtLeast(0.0)
            Pot(
                starting,
                potMeta.optDouble("expectedReturnMean", 0.06),
                potMeta.optDouble("returnStdDev", 0.10).coerceAtLeast(0.0),
                potMeta.optInt("accessAge", -1).takeIf { potMeta.has("accessAge") && !potMeta.isNull("accessAge") },
            )
        } else {
            potIds += "pot-1"
            listOf(Pot(
                totalBalance,
                (meta?.optDouble("returnMean", 6.0) ?: 6.0) / 100.0,
                ((meta?.optDouble("returnStdDev", 10.0) ?: 10.0) / 100.0).coerceAtLeast(0.0),
                null,
            ))
        }

        val currentAge = meta?.optInt("currentAge", 60) ?: 60
        val targetAge = meta?.optInt("targetAge", 90) ?: 90
        val horizonYears = (targetAge - currentAge).coerceIn(1, 100)
        val simulationCount = (meta?.optInt("simulationCount", 5000) ?: 5000).coerceIn(1000, 10000)

        val phasesMeta = meta?.optJSONArray("spendingPhases")
        val phases = (if (phasesMeta != null && phasesMeta.length() > 0) (0 until phasesMeta.length()).mapNotNull { index ->
            val phaseMeta = phasesMeta.optJSONObject(index) ?: return@mapNotNull null
            SpendingPhase(
                phaseMeta.optInt("fromAge", -1).takeIf { phaseMeta.has("fromAge") && !phaseMeta.isNull("fromAge") },
                phaseMeta.optDouble("annualWithdrawal", 0.0),
            )
        } else emptyList()).ifEmpty { listOf(SpendingPhase(null, totalBalance * 0.04)) }
        fun activePhase(age: Int) = phases.filter { it.fromAge == null || it.fromAge <= age }
            .maxByOrNull { it.fromAge ?: Int.MIN_VALUE } ?: phases.first()

        val contributionsMeta = meta?.optJSONArray("contributions")
        val contributions = (0 until (contributionsMeta?.length() ?: 0)).mapNotNull { index ->
            val contributionMeta = contributionsMeta!!.optJSONObject(index) ?: return@mapNotNull null
            Contribution(
                contributionMeta.optString("potId"),
                contributionMeta.optInt("fromAge", -1).takeIf { contributionMeta.has("fromAge") && !contributionMeta.isNull("fromAge") },
                contributionMeta.optInt("toAge", -1).takeIf { contributionMeta.has("toAge") && !contributionMeta.isNull("toAge") },
                contributionMeta.optDouble("annualAmount", 0.0),
                contributionMeta.optBoolean("adjustsWithInflation", true),
            )
        }

        // One-off withdrawals (upstream #9432): a net amount taken at an age on top of that year's spending. An
        // entry with no usable age has no year to land in, so it is dropped. Upstream's per-lump-sum tax
        // settings are not applied: this simplified port has no tax model.
        val lumpSumsMeta = meta?.optJSONArray("lumpSums")
        val lumpSums = (0 until (lumpSumsMeta?.length() ?: 0)).mapNotNull { index ->
            val lumpMeta = lumpSumsMeta!!.optJSONObject(index) ?: return@mapNotNull null
            val age = (lumpMeta.opt("age") as? Number)?.toDouble()?.takeIf { it.isFinite() } ?: return@mapNotNull null
            LumpSum(
                // Rounded like upstream, so a typed fraction still lands on a year.
                Math.round(age).toInt(),
                (lumpMeta.opt("amount") as? Number)?.toDouble() ?: 1_000_000.0,
                lumpMeta.optBoolean("adjustsWithInflation", true),
                lumpMeta.optString("sourcePotId").takeIf { lumpMeta.has("sourcePotId") && !lumpMeta.isNull("sourcePotId") && it.isNotBlank() },
            )
        }

        val inflationMean = when {
            meta == null || !meta.has("inflationMean") -> 0.025
            meta.isNull("inflationMean") -> null
            else -> meta.optDouble("inflationMean")
        }
        val inflationStdDev = (meta?.optDouble("inflationStdDev", 0.02) ?: 0.02).coerceAtLeast(0.0)
        // `minimumSpending` is a floor on what the withdrawal rules may cut spending to, and never lifts a phase
        // above its plan (upstream #9414). This port has no withdrawal rules to cut spending, so every year
        // spends exactly its planned amount and the floor has nothing to hold up.
        val sequential = meta?.optString("withdrawalStrategy", "proportional") == "sequential"

        // Fixed-seed mulberry32 PRNG (ported from the same file) so the headline
        // percentage and chart are stable across recompositions instead of
        // flickering on every redraw.
        var state = 1234
        fun nextUniform(): Double {
            state += 0x6d2b79f5
            var mixed = (state xor (state ushr 15)) * (1 or state)
            mixed = (mixed + (mixed xor (mixed ushr 7)) * (61 or mixed)) xor mixed
            return ((mixed xor (mixed ushr 14)).toLong() and 0xFFFFFFFFL).toDouble() / 4294967296.0
        }
        fun nextNormal(): Double {
            val uniform1 = 1 - nextUniform()
            val uniform2 = nextUniform()
            return sqrt(-2 * ln(uniform1)) * cos(2 * Math.PI * uniform2)
        }

        val potCount = pots.size
        val potBalances = DoubleArray(potCount)
        val balancesByYear = Array(horizonYears + 1) { DoubleArray(simulationCount) }
        var survived = 0
        for (sim in 0 until simulationCount) {
            for (i in 0 until potCount) potBalances[i] = pots[i].balance
            var cumulativeInflation = 1.0
            var depleted = false
            balancesByYear[0][sim] = potBalances.sum()
            for (year in 1..horizonYears) {
                val age = currentAge + year - 1
                if (!depleted) {
                    contributions.forEach { contribution ->
                        if (contribution.fromAge != null && age < contribution.fromAge) return@forEach
                        if (contribution.toAge != null && age > contribution.toAge) return@forEach
                        val potIndex = potIds.indexOf(contribution.potId)
                        if (potIndex < 0) return@forEach
                        potBalances[potIndex] += contribution.annualAmount *
                            (if (contribution.adjustsWithInflation) cumulativeInflation else 1.0)
                    }
                    // One-off withdrawals come out first; the planned spending and its floor never see them.
                    lumpSums.filter { it.age == age }.forEach { lump ->
                        val net = lump.amount * (if (lump.adjustsWithInflation) cumulativeInflation else 1.0)
                        if (net <= 0) return@forEach
                        var remaining = net
                        fun accessible(i: Int) = pots[i].accessAge == null || age >= pots[i].accessAge!!
                        // The chosen pot first, when it can be drained this year; the rest follows the withdrawal order.
                        val sourceIndex = lump.sourcePotId?.let(potIds::indexOf) ?: -1
                        if (sourceIndex >= 0 && accessible(sourceIndex)) {
                            val take = minOf(potBalances[sourceIndex], remaining)
                            potBalances[sourceIndex] -= take
                            remaining -= take
                        }
                        if (remaining > 0) {
                            var accessibleLeft = 0.0
                            for (i in 0 until potCount) if (accessible(i)) accessibleLeft += potBalances[i]
                            val total = minOf(remaining, accessibleLeft)
                            val lastAccessible = (0 until potCount).lastOrNull(::accessible) ?: -1
                            var toTake = total
                            for (i in 0 until potCount) {
                                if (!accessible(i)) continue
                                if (sequential && toTake <= 0) continue
                                val take = when {
                                    sequential -> minOf(potBalances[i], toTake)
                                    i == lastAccessible -> toTake
                                    accessibleLeft > 0 -> total * (potBalances[i] / accessibleLeft)
                                    else -> 0.0
                                }
                                potBalances[i] -= take
                                toTake -= take
                            }
                            remaining -= total
                        }
                        // A lump sum the accessible pots cannot fund fails the year, like unfunded spending.
                        if (remaining > 0.5) depleted = true
                    }
                    val planned = activePhase(age).annualWithdrawal * cumulativeInflation
                    var accessibleTotal = 0.0
                    for (i in 0 until potCount) if (pots[i].accessAge == null || age >= pots[i].accessAge!!) accessibleTotal += potBalances[i]
                    val withdrawal = minOf(planned, accessibleTotal)
                    if (withdrawal < planned - 0.5) depleted = true
                    if (withdrawal > 0) {
                        var remaining = withdrawal
                        val lastAccessible = (0 until potCount).lastOrNull { pots[it].accessAge == null || age >= pots[it].accessAge!! } ?: -1
                        for (i in 0 until potCount) {
                            if (pots[i].accessAge != null && age < pots[i].accessAge!!) continue
                            if (sequential && remaining <= 0) continue
                            val take = when {
                                sequential -> minOf(potBalances[i], remaining)
                                i == lastAccessible -> remaining
                                accessibleTotal > 0 -> withdrawal * (potBalances[i] / accessibleTotal)
                                else -> 0.0
                            }
                            potBalances[i] -= take
                            remaining -= take
                        }
                    }
                    // Every pot experiences the same market year: upstream draws one shared normal
                    // shock and scales it by each pot's own mean/stddev, rather than an independent
                    // draw per pot, so pot returns stay correlated (systemic/sequence-of-returns risk).
                    val marketShock = nextNormal()
                    for (i in 0 until potCount) {
                        val yearReturn = pots[i].meanReturn + pots[i].stdDev * marketShock
                        potBalances[i] = (potBalances[i] * (1 + yearReturn)).coerceAtLeast(0.0)
                    }
                    // Inflation is realized after this year's withdrawal and growth, for use starting
                    // next year - mirrors upstream's ordering, so a given year's withdrawal is planned
                    // against the inflation accumulated through the *prior* year, not this one.
                    inflationMean?.let { cumulativeInflation *= (1 + it + inflationStdDev * nextNormal()) }
                    if (depleted) for (i in 0 until potCount) potBalances[i] = 0.0
                }
                balancesByYear[year][sim] = potBalances.sum()
            }
            if (!depleted) survived++
        }
        val successRate = if (simulationCount > 0) survived.toDouble() / simulationCount * 100.0 else 0.0

        val points = (0..horizonYears).map { year ->
            val sortedYear = balancesByYear[year].sortedArray()
            val bands = MONTE_CARLO_PERCENTILES.map { percentileOfSorted(sortedYear, it) }
            ReportPoint(
                YearMonth.from(today).plusYears(year.toLong()).toString(),
                bands[2],
                bands[0],
                percentileCents = bands,
            )
        }
        return ReportWidget(
            id, ReportWidgetKind.MONTE_CARLO, name,
            percentage = (successRate * 10).roundToLong() / 10.0,
            subtitle = "to age $targetAge",
            points = points,
        )
    }

    private fun summary(
        id: String, name: String, meta: JSONObject?, all: List<ActualTransaction>,
        conditions: Pair<List<Rule.Condition>, Rule.ConditionsOp>, context: RuleContext,
        start: LocalDate, end: LocalDate, today: LocalDate, payPeriods: List<HomeSummaryPeriod>? = null,
    ): ReportWidget {
        val contentValue = meta?.opt("content")
        val content = when (contentValue) {
            is JSONObject -> contentValue
            is String -> runCatching { JSONObject(contentValue) }.getOrNull()
            else -> null
        }
        val effectiveStart = payPeriods?.first()?.start ?: YearMonth.from(start).atDay(1)
        val effectiveEnd = if (payPeriods != null) minOf(payPeriods.last().endInclusive, today)
            else if (YearMonth.from(end) == YearMonth.from(today)) today else end
        val filtered = all.asSequence().filterNot { it.tombstone }
            .filter { it.date in effectiveStart.toYmd()..effectiveEnd.toYmd() }
            .filter { RulesEngine.matches(it, conditions.first, conditions.second, context) }.toList()
        val total = filtered.sumOf { it.amountCents }.toDouble()
        return when (content?.optString("type", "sum")) {
            "avgPerTransact" -> ReportWidget(id, ReportWidgetKind.SUMMARY, name,
                valueCents = if (filtered.isEmpty()) 0 else (total / filtered.size).roundToLong())
            "avgPerMonth" -> {
                val months = if (payPeriods != null) {
                    // Each pay period counts like a calendar month: the share of it elapsed, so the periods
                    // before today count whole and the current one by how far through it today is.
                    payPeriods.sumOf { period ->
                        val length = ChronoUnit.DAYS.between(period.start, period.endInclusive) + 1
                        val elapsed = (ChronoUnit.DAYS.between(period.start, minOf(period.endInclusive, today)) + 1)
                            .coerceIn(0L, length)
                        elapsed.toDouble() / length
                    }
                } else {
                    val completeMonths = ChronoUnit.MONTHS.between(YearMonth.from(effectiveStart), YearMonth.from(effectiveEnd)).toDouble()
                    completeMonths + effectiveEnd.dayOfMonth.toDouble() / effectiveEnd.lengthOfMonth()
                }
                ReportWidget(id, ReportWidgetKind.SUMMARY, name, valueCents = if (months > 0) (total / months).roundToLong() else 0)
            }
            "avgPerYear" -> {
                val years = (ChronoUnit.DAYS.between(effectiveStart, effectiveEnd) + 1) / 365.25
                ReportWidget(id, ReportWidgetKind.SUMMARY, name, valueCents = if (years > 0) (total / years).roundToLong() else 0)
            }
            "percentage" -> {
                val divisorMeta = JSONObject().apply {
                    put("conditions", content.optJSONArray("divisorConditions") ?: JSONArray())
                    put("conditionsOp", content.optString("divisorConditionsOp", "and"))
                }
                val divisorConditions = parseConditions(divisorMeta)
                val pool = all.filterNot { it.tombstone }.filter {
                    content.optBoolean("divisorAllTimeDateRange", false) ||
                        it.date in effectiveStart.toYmd()..effectiveEnd.toYmd()
                }.filter { RulesEngine.matches(it, divisorConditions.first, divisorConditions.second, context) }
                val divisor = pool.sumOf { it.amountCents }.toDouble()
                ReportWidget(id, ReportWidgetKind.SUMMARY, name,
                    percentage = if (divisor == 0.0) 0.0 else ((total / divisor * 10_000).roundToLong() / 100.0))
            }
            else -> ReportWidget(id, ReportWidgetKind.SUMMARY, name, valueCents = total.roundToLong())
        }
    }

    private fun netWorth(
        id: String, name: String, meta: JSONObject?, transactions: List<ActualTransaction>,
        start: LocalDate, end: LocalDate, firstDayOfWeek: Int,
    ): ReportWidget {
        val interval = meta?.optString("interval", "Monthly") ?: "Monthly"
        val boundaries = boundaries(start, end, interval, firstDayOfWeek)
        val points = boundaries.map { boundary ->
            val query = DrillDownQuery(endDate = boundary.toYmd())
            ReportPoint(
                boundary.toString(),
                transactions.filter { it.date <= boundary.toYmd() }.sumOf { it.amountCents },
                drillDownQuery = query,
            )
        }
        return ReportWidget(id, ReportWidgetKind.NET_WORTH, name,
            valueCents = points.lastOrNull()?.primaryCents ?: 0, points = points)
    }

    private fun cashFlow(
        id: String, name: String, transactions: List<ActualTransaction>, start: LocalDate, end: LocalDate, today: LocalDate,
        payPeriods: List<HomeSummaryPeriod>? = null, monthStart: MonthStartRule = MonthStartRule.CALENDAR_MONTH,
    ): ReportWidget {
        // A pay period is one bar, keyed by the month whose start day it begins on.
        val periods: List<Triple<YearMonth, LocalDate, LocalDate>> = if (payPeriods != null) {
            payPeriods.map { Triple(it.anchorMonth(monthStart), it.start, minOf(it.endInclusive, today)) }
        } else {
            generateSequence(YearMonth.from(start)) { it.plusMonths(1) }.takeWhile { !it.isAfter(YearMonth.from(end)) }
                .map { Triple(it, it.atDay(1), minOf(it.atEndOfMonth(), end, today)) }.toList()
        }
        val points = periods.asSequence().map { (month, startDay, endDay) ->
                val rows = if (payPeriods != null) {
                    transactions.filter { it.date in startDay.toYmd()..endDay.toYmd() }
                } else {
                    transactions.filter { YearMonth.from(it.localDate()) == month }
                }
                val query = DrillDownQuery(
                    startDate = startDay.toYmd(),
                    endDate = endDay.toYmd(),
                    onBudgetOnly = true,
                    excludeTransfers = true,
                    month = month.toString(),
                )
                ReportPoint(
                    month.toString(),
                    rows.filter { it.amountCents >= 0 }.sumOf { it.amountCents },
                    rows.filter { it.amountCents < 0 }.sumOf { -it.amountCents },
                    rows.map { it.id },
                    drillDownQuery = query,
                )
            }.toList()
        return ReportWidget(id, ReportWidgetKind.CASH_FLOW, name, points = points,
            valueCents = points.sumOf { it.primaryCents - it.secondaryCents })
    }

    /**
     * The transactions the Spending dashboard widget counts as spending: not deleted, not in an off-budget
     * account and not in an income category (PWA's hardcoded `makeQuery` filters). Shared with the Spending
     * trend home-screen widget, so the two always agree.
     */
    fun spendingTransactions(
        transactions: List<ActualTransaction>,
        offBudgetAccountIds: Set<String>,
        incomeCategoryIds: Set<String>,
    ): List<ActualTransaction> = transactions.filterNot {
        it.tombstone || it.onlyMoved || it.accountId in offBudgetAccountIds || it.categoryId in incomeCategoryIds
    }

    /**
     * What was spent in [month] over [rows], as positive cents, optionally only up to [throughDay]. Shared
     * with the Spending trend home-screen widget; money stays integer cents.
     */
    fun spentInMonth(rows: List<ActualTransaction>, month: YearMonth, throughDay: Int? = null): Long {
        val endDay = throughDay?.coerceAtMost(month.lengthOfMonth())
        return -rows.sumOf { transaction ->
            val date = transaction.localDate()
            if (YearMonth.from(date) == month && (endDay == null || date.dayOfMonth <= endDay)) transaction.amountCents else 0L
        }
    }

    /** Spending, as positive integer cents, on the days of [period] (a pay period under a custom month start). */
    fun spentInPeriod(rows: List<ActualTransaction>, period: com.azimulkabir.actua.data.home.HomeSummaryPeriod): Long =
        -rows.sumOf { if (it.date in period) it.amountCents else 0L }

    private fun spending(
        id: String, name: String, meta: JSONObject?, transactions: List<ActualTransaction>,
        context: RuleContext, incomeCategoryIds: Set<String>,
        budgetedByCategory: (YearMonth) -> Map<String, Long>, today: LocalDate,
    ): ReportWidget {
        // Mirrors PWA's hardcoded `makeQuery` filters (spending-spreadsheet.ts): exclude only the
        // transaction's own off-budget account and income-categorized rows. Transfers are not
        // excluded here — PWA doesn't exclude them either, so a transfer whose *other* leg is
        // off-budget (or between two on-budget accounts) still counts, same as PWA. Whatever the
        // widget's own `conditions` (set in the PWA) additionally exclude is applied below via
        // RulesEngine, not hardcoded here.
        val scoped = spendingTransactions(transactions, context.offBudgetAccountIds, incomeCategoryIds)
        val conditions = parseConditions(meta)
        val matching = scoped.filter { RulesEngine.matches(it, conditions.first, conditions.second, context) }
        val currentMonth = YearMonth.from(today)
        val isLive = meta?.optBoolean("isLive", true) ?: true
        val mode = meta?.optString("mode", "single-month") ?: "single-month"
        val storedCompare = month(meta?.optString("compare"))
        val storedCompareTo = month(meta?.optString("compareTo"))
        val compare = when {
            isLive && mode in setOf("budget", "average") -> storedCompare ?: currentMonth
            isLive && mode == "single-month" && storedCompare != null -> storedCompare
            isLive -> currentMonth
            else -> storedCompare ?: currentMonth
        }
        val compareTo = when {
            isLive && mode == "single-month" && storedCompare != null -> storedCompareTo ?: compare.minusMonths(1)
            isLive && mode !in setOf("budget", "average") -> minOf(storedCompareTo ?: currentMonth.minusMonths(1), currentMonth)
            else -> storedCompareTo ?: compare.minusMonths(1)
        }
        val todayDay = today.dayOfMonth
        val currentCutoff = todayDay.takeIf { compare == currentMonth }
        val comparisonCutoff = todayDay.takeIf { compare == currentMonth && todayDay < 28 }
        val currentEndDay = currentCutoff?.let { compare.atDay(it.coerceAtMost(compare.lengthOfMonth())) } ?: compare.atEndOfMonth()
        val comparisonEndDay = comparisonCutoff?.let { compareTo.atDay(it.coerceAtMost(compareTo.lengthOfMonth())) } ?: compareTo.atEndOfMonth()
        val explicitCatIds = buildSet {
            conditions.first.forEach { cond ->
                if (cond.field == "category") {
                    when (cond.op) {
                        "is" -> cond.value.text?.let { add(it) }
                        "oneOf" -> cond.value.list?.mapNotNull { it.text }?.let { addAll(it) }
                    }
                }
            }
        }.takeIf { it.isNotEmpty() }
        val explicitAccIds = buildSet {
            conditions.first.forEach { cond ->
                if (cond.field == "account") {
                    when (cond.op) {
                        "is" -> cond.value.text?.let { add(it) }
                        "oneOf" -> cond.value.list?.mapNotNull { it.text }?.let { addAll(it) }
                    }
                }
            }
        }.takeIf { it.isNotEmpty() }

        val currentQuery = DrillDownQuery(
            startDate = compare.atDay(1).toYmd(),
            endDate = currentEndDay.toYmd(),
            accountIds = explicitAccIds,
            categoryIds = explicitCatIds,
            onBudgetOnly = true,
            excludeIncomeCategories = true,
            month = compare.toString(),
        )
        var comparisonQuery: DrillDownQuery? = null

        fun spentRows(month: YearMonth, throughDay: Int? = null): List<ActualTransaction> {
            val endDay = throughDay?.coerceAtMost(month.lengthOfMonth())
            return matching.filter { transaction ->
                val date = transaction.localDate()
                YearMonth.from(date) == month && (endDay == null || date.dayOfMonth <= endDay)
            }
        }
        fun spent(month: YearMonth, throughDay: Int? = null): Long = spentInMonth(matching, month, throughDay)
        val currentRows = spentRows(compare, currentCutoff)
        val current = -currentRows.sumOf { it.amountCents }
        var comparisonRows = emptyList<ActualTransaction>()
        val comparison = when (meta?.optString("mode", "single-month")) {
            "budget" -> {
                val categoryConditions = conditions.first.filter { it.field == "category" || it.field == "category_group" }
                val supported = categoryConditions.all {
                    it.op in setOf("is", "isNot", "oneOf", "notOneOf", "contains", "doesNotContain", "matches")
                }
                val budgets = budgetedByCategory(compare)
                val selected = if (categoryConditions.isEmpty() || !supported) budgets else budgets.filterKeys { categoryId ->
                    categoryMatches(categoryId, categoryConditions, conditions.second, context)
                }
                val full = selected.values.sum()
                if (comparisonCutoff == null) full else
                    (full.toDouble() / compare.lengthOfMonth() * comparisonCutoff).roundToLong()
            }
            "average" -> {
                val range = meta.optJSONObject("averageRange")
                val months = when (range?.optString("mode")) {
                    "year-to-date" -> compare.monthValue - 1
                    "all-time" -> transactions.filterNot { it.tombstone }
                        .minOfOrNull { YearMonth.from(it.localDate()) }
                        ?.let { ChronoUnit.MONTHS.between(it, compare).toInt() } ?: 0
                    else -> range?.optInt("months", 3)?.takeIf { it in setOf(3, 6, 12) } ?: 3
                }
                if (months <= 0) 0 else (1..months).map {
                    spent(compare.minusMonths(it.toLong()), comparisonCutoff)
                }.average().roundToLong()
            }
            else -> {
                comparisonRows = spentRows(compareTo, comparisonCutoff)
                comparisonQuery = DrillDownQuery(
                    startDate = compareTo.atDay(1).toYmd(),
                    endDate = comparisonEndDay.toYmd(),
                    accountIds = explicitAccIds,
                    categoryIds = explicitCatIds,
                    onBudgetOnly = true,
                    excludeIncomeCategories = true,
                    month = compareTo.toString(),
                )
                -comparisonRows.sumOf { it.amountCents }
            }
        }
        return ReportWidget(id, ReportWidgetKind.SPENDING, name, valueCents = current, comparisonCents = comparison,
            valueTransactionIds = currentRows.map { it.id }, comparisonTransactionIds = comparisonRows.map { it.id },
            valueDrillDownQuery = currentQuery, comparisonDrillDownQuery = comparisonQuery,
            spendingChanges = if (comparisonQuery == null) emptyList()
            else spendingCategoryChanges(currentRows, comparisonRows, context.categoryNames))
    }

    private fun spendingCategoryChanges(
        currentRows: List<ActualTransaction>,
        comparisonRows: List<ActualTransaction>,
        categoryNames: Map<String, String>,
    ): List<SpendingCategoryChange> {
        val current = currentRows.groupBy { it.categoryId }
        val comparison = comparisonRows.groupBy { it.categoryId }
        return (current.keys + comparison.keys).mapNotNull { id ->
            val currentCents = -current[id].orEmpty().sumOf { it.amountCents }
            val comparisonCents = -comparison[id].orEmpty().sumOf { it.amountCents }
            if (currentCents == comparisonCents) null else Triple(id, currentCents, comparisonCents)
        }.sortedByDescending { (_, currentCents, comparisonCents) -> abs(currentCents - comparisonCents) }
            .take(8)
            .map { (id, currentCents, comparisonCents) ->
                val name = id?.let(categoryNames::get)
                SpendingCategoryChange(
                    name,
                    ReportCategory(name.orEmpty(), currentCents, current[id].orEmpty().map { it.id }),
                    ReportCategory(name.orEmpty(), comparisonCents, comparison[id].orEmpty().map { it.id }),
                )
            }
    }

    private fun parseConditions(meta: JSONObject?): Pair<List<Rule.Condition>, Rule.ConditionsOp> {
        val source = meta?.optJSONArray("conditions") ?: JSONArray()
        val filtered = JSONArray()
        for (index in 0 until source.length()) source.optJSONObject(index)?.takeIf {
            it.optString("customName").isBlank()
        }?.let { filtered.put(it) }
        return runCatching {
            val rule = Rule.parse("report", null, meta?.optString("conditionsOp"), filtered.toString(), "[]")
            rule.conditions to rule.conditionsOp
        }.getOrDefault(emptyList<Rule.Condition>() to Rule.ConditionsOp.AND)
    }

    /** The pay-period range for a month-shaped Sankey [timeFrame], or null to keep its calendar-month range. */
    internal fun sankeyPayRange(
        timeFrame: JSONObject?, today: LocalDate, monthStart: MonthStartRule,
    ): Pair<LocalDate, LocalDate>? {
        if (timeFrame?.optString("mode") == "static") {
            val start = month(timeFrame.optString("start").takeIf { it.length == 7 }) ?: return null
            val end = month(timeFrame.optString("end").takeIf { it.length == 7 }) ?: return null
            if (end < start) return null
            return monthStart.startFor(start) to monthStart.startFor(end.plusMonths(1)).minusDays(1)
        }
        return payPeriods(timeFrame, today, monthStart, defaultCount = 6)
            ?.let { it.first().start to it.last().endInclusive }
    }

    /**
     * The pay periods, oldest first and ending with the one containing [today], that a month-shaped
     * saved [timeFrame] covers: a card with no saved mode shows [defaultCount] of them, `lastMonth` the
     * previous one and an N-month `sliding-window` the last N. Null for every other saved range, which
     * keeps its calendar-month meaning.
     */
    internal fun payPeriods(
        timeFrame: JSONObject?, today: LocalDate, monthStart: MonthStartRule, defaultCount: Int,
    ): List<HomeSummaryPeriod>? {
        val current = HomeSummaryPeriod.containing(today, monthStart)
        fun last(count: Long) = (count - 1 downTo 0L).map { current.shiftedByMonths(monthStart, -it) }
        return when (timeFrame?.optString("mode").orEmpty()) {
            "" -> last(defaultCount.toLong())
            "lastMonth" -> listOf(current.shiftedByMonths(monthStart, -1))
            "sliding-window" -> {
                val start = month(timeFrame?.optString("start").orEmpty().takeIf { it.length == 7 })
                val end = month(timeFrame?.optString("end").orEmpty().takeIf { it.length == 7 })
                if (start == null || end == null || start.isAfter(end)) null
                else last(ChronoUnit.MONTHS.between(start, end) + 1)
            }
            else -> null
        }
    }

    /** A card's own fallback time frame, upstream's `defaultTimeFrame` argument to `calculateTimeRange`. */
    internal data class DefaultTimeFrame(val start: String, val end: String, val mode: String)

    /**
     * Upstream's per-card `defaultTimeFrame`s; cards not listed pass none and fall back to
     * `calculateTimeRange`'s own default, the last 6 months sliding.
     */
    internal fun defaultTimeFrame(type: String, today: LocalDate): DefaultTimeFrame? {
        val current = YearMonth.from(today)
        return when (type) {
            "summary-card", "calendar-card" -> DefaultTimeFrame(current.atDay(1).toString(), today.toString(), "full")
            "cash-flow-card" -> DefaultTimeFrame(current.toString(), current.toString(), "sliding-window")
            "balance-forecast-card" -> DefaultTimeFrame(current.toString(), current.plusMonths(11).toString(), "static")
            else -> null
        }
    }

    /**
     * Port of upstream's `calculateTimeRange` (`reportRanges.ts`). Stored bounds are `YYYY-MM`
     * months or `YYYY-MM-DD` days; a month start/end widens to its first/last day, as every
     * spreadsheet does with `firstDayOfMonth`/`lastDayOfMonth`. [latestTransaction] extends a
     * `full` range past the current month, and [monthSliding] truncates day-shaped sliding
     * windows to months like `asMonthSlidingTimeFrame` (formula sub-queries).
     */
    internal fun timeFrame(
        meta: JSONObject?,
        today: LocalDate,
        default: DefaultTimeFrame? = null,
        latestTransaction: LocalDate? = null,
        monthSliding: Boolean = false,
    ): Pair<LocalDate, LocalDate> {
        val current = YearMonth.from(today)
        fun stored(key: String) = meta?.optString(key)?.takeIf(String::isNotBlank)
        var start = stored("start") ?: default?.start ?: current.minusMonths(5).toString()
        var end = stored("end") ?: default?.end ?: current.toString()
        val mode = stored("mode") ?: default?.mode ?: "sliding-window"
        if (monthSliding && mode == "sliding-window") { start = start.take(7); end = end.take(7) }
        fun first(value: String): LocalDate = when (value.length) {
            10 -> runCatching { LocalDate.parse(value) }.getOrNull()
            else -> month(value)?.atDay(1)
        } ?: current.atDay(1)
        fun last(value: String): LocalDate = when (value.length) {
            10 -> runCatching { LocalDate.parse(value) }.getOrNull()
            else -> month(value)?.atEndOfMonth()
        } ?: current.atEndOfMonth()
        fun quarterStart(month: YearMonth) = month.withMonth((month.monthValue - 1) / 3 * 3 + 1)
        return when (mode) {
            "full" -> {
                val latestMonth = latestTransaction?.let(YearMonth::from)
                first(start) to (if (latestMonth != null && latestMonth.isAfter(current)) latestMonth else current).atEndOfMonth()
            }
            "sliding-window" -> {
                val startDay = start.takeIf { it.length == 10 }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                val endDay = end.takeIf { it.length == 10 }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                val startMonth = month(start); val endMonth = month(end)
                when {
                    // Day-shaped ranges slide by days: same width, ending today.
                    startDay != null && endDay != null ->
                        today.minusDays(ChronoUnit.DAYS.between(startDay, endDay).coerceAtLeast(0)) to today
                    startMonth == null || endMonth == null -> current.minusMonths(5).atDay(1) to current.atEndOfMonth()
                    // Upstream compares the stored strings; a reversed window stays reversed.
                    start > end -> current.atDay(1) to
                        current.minusMonths(ChronoUnit.MONTHS.between(endMonth, startMonth)).atEndOfMonth()
                    else -> current.minusMonths(ChronoUnit.MONTHS.between(startMonth, endMonth)).atDay(1) to
                        current.atEndOfMonth()
                }
            }
            "lastMonth" -> current.minusMonths(1).let { it.atDay(1) to it.atEndOfMonth() }
            "lastYear" -> LocalDate.of(today.year - 1, 1, 1) to LocalDate.of(today.year - 1, 12, 31)
            "yearToDate" -> today.withDayOfYear(1) to current.atEndOfMonth()
            "priorYearToDate" -> today.minusYears(1).withDayOfYear(1) to today.minusYears(1)
            "currentQuarter" -> quarterStart(current).let { it.atDay(1) to it.plusMonths(2).atEndOfMonth() }
            "previousQuarter" -> quarterStart(current).minusMonths(3).let { it.atDay(1) to it.plusMonths(2).atEndOfMonth() }
            else -> first(start) to last(end)
        }
    }

    private fun categoryMatches(
        categoryId: String,
        conditions: List<Rule.Condition>,
        op: Rule.ConditionsOp,
        context: RuleContext,
    ): Boolean {
        fun match(condition: Rule.Condition): Boolean {
            val actual = if (condition.field == "category") categoryId else context.categoryGroupIds[categoryId]
            val name = if (condition.field == "category") context.categoryNames[categoryId].orEmpty() else
                actual?.let(context.categoryGroupNames::get).orEmpty()
            val values = condition.value.list?.mapNotNull { it.text }
            val hit = values?.contains(actual) ?: (actual == condition.value.text)
            return when (condition.op) {
                "is", "oneOf" -> hit
                "isNot", "notOneOf" -> !hit
                "contains" -> condition.value.text?.let { name.contains(it, true) } == true
                "doesNotContain" -> condition.value.text?.let { !name.contains(it, true) } == true
                "matches" -> condition.value.text?.takeIf { it.length <= 256 }
                    ?.let { runCatching { Regex(it, RegexOption.IGNORE_CASE).containsMatchIn(name) }.getOrDefault(false) } == true
                else -> false
            }
        }
        return if (op == Rule.ConditionsOp.AND) conditions.all(::match) else conditions.any(::match)
    }

    private fun month(value: String?): YearMonth? {
        val text = value?.take(7) ?: return null
        return runCatching { YearMonth.parse(text) }.getOrNull()
    }

    private fun boundaries(start: LocalDate, end: LocalDate, interval: String, firstDayOfWeek: Int): List<LocalDate> = when (interval) {
        "Daily" -> generateSequence(start) { it.plusDays(1) }.takeWhile { !it.isAfter(end) }.toList()
        // Each week ends the day before the next `firstDayOfWeekIdx` week starts.
        "Weekly" -> generateSequence(start) { it.plusWeeks(1) }.takeWhile { !it.isAfter(end) }
            .map { minOf(SavedReportEngine.startOfWeek(it, firstDayOfWeek).plusDays(6), end) }.distinct().toList()
        "Yearly" -> (start.year..end.year).map { minOf(LocalDate.of(it, 12, 31), end) }
        else -> generateSequence(YearMonth.from(start)) { it.plusMonths(1) }.takeWhile { !it.isAfter(YearMonth.from(end)) }
            .map { minOf(it.atEndOfMonth(), end) }.toList()
    }

    private fun ActualTransaction.localDate(): LocalDate = LocalDate.of(date / 10000, date / 100 % 100, date % 100)
    private fun LocalDate.toYmd(): Int = year * 10000 + monthValue * 100 + dayOfMonth
    private fun JSONArray.strings(): List<String> = (0 until length()).mapNotNull {
        optString(it).takeIf(String::isNotBlank)
    }

    /** Arithmetic subset used by Actuali's formula cards: +, -, *, /, parentheses and unary signs. */
    private class ArithmeticParser(
        private val source: String,
        private val transactionQuery: (String, Boolean) -> Double,
        private val categories: (String) -> List<String>,
        private val queryMonth: (String, Boolean) -> String,
        private val budgetQuery: (String, List<String>, YearMonth, YearMonth) -> Double,
    ) {
        private var index = 0

        fun parse(): Double? = runCatching {
            val result = expression()
            skipSpaces()
            check(index == source.length)
            result
        }.getOrElse {
            if (it is java.util.concurrent.CancellationException) throw it
            null
        }

        private fun expression(depth: Int = 0): Double {
            var value = term(depth)
            while (true) {
                skipSpaces()
                value = when (peek()) {
                    '+' -> { index++; value + term(depth) }
                    '-' -> { index++; value - term(depth) }
                    else -> return value
                }
            }
        }

        private fun term(depth: Int): Double {
            var value = factor(depth)
            while (true) {
                skipSpaces()
                value = when (peek()) {
                    '*' -> { index++; value * factor(depth) }
                    '/' -> { index++; val divisor = factor(depth); check(divisor != 0.0); value / divisor }
                    else -> return value
                }
            }
        }

        private fun factor(depth: Int = 0): Double {
            check(depth < 128)
            skipSpaces()
            return when (peek()) {
                '+' -> { index++; factor(depth + 1) }
                '-' -> { index++; -factor(depth + 1) }
                '(' -> { index++; val value = expression(depth + 1); skipSpaces(); check(peek() == ')'); index++; value }
                else -> if (peek()?.isLetter() == true) function() else number()
            }
        }

        private fun function(): Double {
            val function = callName()
            return when (function) {
                "QUERY", "QUERY_COUNT" -> {
                    val name = string()
                    expect(')')
                    transactionQuery(name, function == "QUERY_COUNT")
                }
                "BUDGET_QUERY" -> {
                    val dimension = string().lowercase()
                    expect(',')
                    val ids = categoryIds()
                    expect(',')
                    val start = monthArg()
                    expect(',')
                    val end = monthArg()
                    expect(')')
                    check(start <= end)
                    budgetQuery(dimension, ids, start, end)
                }
                else -> error("Unsupported formula function")
            }
        }

        private fun monthArg(): YearMonth {
            skipSpaces()
            val value = if (peek() == '"' || peek() == '\'') string() else {
                val function = callName()
                check(function == "QUERY_EXTRACT_TIMEFRAME_START" || function == "QUERY_EXTRACT_TIMEFRAME_END")
                val name = string()
                expect(')')
                queryMonth(name, function == "QUERY_EXTRACT_TIMEFRAME_START")
            }
            check(value.length == 7)
            return YearMonth.parse(value)
        }

        private fun categoryIds(): List<String> {
            skipSpaces()
            val cells = when (peek()) {
                '{' -> {
                    index++
                    val values = mutableListOf<String>()
                    do {
                        skipSpaces()
                        values += if (peek() == '"' || peek() == '\'') string() else number().toString().removeSuffix(".0")
                        skipSpaces()
                        val more = peek() == ',' || peek() == ';'
                        if (more) index++
                    } while (more)
                    expect('}')
                    values
                }
                '"', '\'' -> listOf(string())
                else -> {
                    check(callName() == "QUERY_EXTRACT_CATEGORIES")
                    val name = string()
                    expect(')')
                    categories(name)
                }
            }
            return cells.flatMap { it.split(',') }.map(String::trim).filter(String::isNotEmpty)
        }

        private fun callName(): String {
            skipSpaces()
            val start = index
            while (peek()?.let { it.isLetter() || it == '_' } == true) index++
            val name = source.substring(start, index).uppercase()
            expect('(')
            return name
        }

        private fun string(): String {
            skipSpaces()
            val quote = peek()
            check(quote == '"' || quote == '\'')
            index++
            return buildString {
                while (true) {
                    val char = source.getOrNull(index++) ?: error("Unterminated string")
                    if (char == quote) {
                        if (peek() != quote) break
                        index++
                    }
                    append(char)
                }
            }
        }

        private fun expect(char: Char) {
            skipSpaces()
            check(peek() == char)
            index++
        }

        private fun number(): Double = numberLiteral().toDouble()

        private fun numberLiteral(): String {
            val start = index
            while (peek()?.let { it.isDigit() || it == '.' } == true) index++
            check(index > start)
            return source.substring(start, index)
        }

        private fun skipSpaces() { while (peek()?.isWhitespace() == true) index++ }
        private fun peek(): Char? = source.getOrNull(index)
    }

    internal fun label(type: String) = when (type) {
        "summary-card" -> "Summary"; "net-worth-card" -> "Net Worth"; "cash-flow-card" -> "Cash Flow"
        "spending-card" -> "Spending"; "markdown-card" -> "Notes"; "age-of-money-card" -> "Age of Money"
        "formula-card" -> "Formula"; "custom-report" -> "Custom Report"; "calendar-card" -> "Calendar"
        "crossover-card" -> "Crossover"; "budget-analysis-card" -> "Budget Analysis"; "sankey-card" -> "Sankey"
        "balance-forecast-card" -> "Balance Forecast"; "monte-carlo-card" -> "Monte Carlo Analysis"
        else -> type.ifBlank { "Unsupported report" }
    }
}
