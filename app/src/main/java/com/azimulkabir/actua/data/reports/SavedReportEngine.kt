package com.azimulkabir.actua.data.reports

import com.azimulkabir.actua.data.budget.model.ActualAccount
import com.azimulkabir.actua.data.budget.model.ActualBudgetMonth
import com.azimulkabir.actua.data.budget.model.ActualCategoryBudget
import com.azimulkabir.actua.data.budget.model.ActualCategoryGroup
import com.azimulkabir.actua.data.budget.model.ActualPayee
import com.azimulkabir.actua.data.budget.model.ActualTransaction
import com.azimulkabir.actua.data.home.HomeSummaryPeriod
import com.azimulkabir.actua.data.home.MonthStartRule
import com.azimulkabir.actua.data.rules.Rule
import com.azimulkabir.actua.data.rules.RuleContext
import com.azimulkabir.actua.data.rules.RuleDateMatcher
import com.azimulkabir.actua.data.rules.RuleValue
import com.azimulkabir.actua.data.rules.RulesEngine
import com.azimulkabir.actua.model.ReportCategory
import com.azimulkabir.actua.model.ReportPoint
import com.azimulkabir.actua.model.ReportSummary
import com.azimulkabir.actua.model.ReportSummaryKind
import com.azimulkabir.actua.model.ReportViewFilter
import com.azimulkabir.actua.model.ReportWidget
import com.azimulkabir.actua.model.ReportWidgetKind
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth

/** Read-only evaluation of Actual's saved custom reports using the shared [ReportAggregator]. */
object SavedReportEngine {
    /** Lookups that are identical for every saved report; build once per evaluation pass. */
    class Shared(
        transactions: List<ActualTransaction>,
        val accounts: List<ActualAccount>,
        val groups: List<ActualCategoryGroup>,
        payees: List<ActualPayee> = emptyList(),
        /** Synced `firstDayOfWeekIdx` preference, 0 = Sunday. */
        val firstDayOfWeek: Int = 0,
        /**
         * Device-local day (1–31) the month-based presets start on; 1 is upstream's calendar month.
         * Never written to the synced report, so Actual shows calendar months regardless.
         */
        val monthStart: MonthStartRule = MonthStartRule.CALENDAR_MONTH,
        /** The budget's tags, for reports grouped by tag. */
        val tags: List<com.azimulkabir.actua.data.budget.model.ActualTag> = emptyList(),
    ) {
        val aggregator = ReportAggregator(accounts, groups)
        /** Upstream's `get-earliest-transaction`/`get-latest-transaction` dates, for live ranges. */
        val earliest: LocalDate? = transactions.asSequence().filterNot { it.tombstone }.minOfOrNull { it.date }?.let(::ymdDate)
        val latest: LocalDate? = transactions.asSequence().filterNot { it.tombstone }.maxOfOrNull { it.date }?.let(::ymdDate)
        /** Upstream's `usePayees` list (transfer payees named after their account), for `show_empty`. */
        val payeeNames: List<String> = payees.mapNotNull { payee ->
            payee.transferAccountId?.let { id -> accounts.firstOrNull { it.id == id }?.name } ?: payee.name.takeIf(String::isNotBlank)
        }.ifEmpty { transactions.mapNotNull { it.payeeName?.takeIf(String::isNotBlank) }.distinct().sorted() }
        val context = RuleContext(
            offBudgetAccountIds = accounts.filter { it.offBudget }.mapTo(mutableSetOf()) { it.id },
            accountNames = accounts.associate { it.id to it.name },
            categoryNames = groups.flatMap { it.categories }.associate { it.id to it.name },
            categoryGroupIds = groups.flatMap { it.categories }.associate { it.id to it.groupId },
            categoryGroupNames = groups.associate { it.id to it.name },
            payeeNames = transactions.mapNotNull { tx -> tx.payeeId?.let { it to tx.payeeName.orEmpty() } }.toMap(),
        )
    }

    fun computeAll(
        rows: List<SavedReportRow>, transactions: List<ActualTransaction>, accounts: List<ActualAccount>,
        groups: List<ActualCategoryGroup>, view: ReportViewFilter = ReportViewFilter(),
        budgetMonth: (YearMonth) -> ActualBudgetMonth? = { null },
        payees: List<ActualPayee> = emptyList(),
        firstDayOfWeek: Int = 0,
        monthStart: MonthStartRule = MonthStartRule.CALENDAR_MONTH,
        tags: List<com.azimulkabir.actua.data.budget.model.ActualTag> = emptyList(),
    ): List<ReportWidget> {
        val shared = Shared(transactions, accounts, groups, payees, firstDayOfWeek, monthStart, tags)
        return listOf(incomeExpense(transactions, view, shared = shared)) +
            rows.map { compute(it, transactions, accounts, groups, view = view, shared = shared, budgetMonth = budgetMonth) }
    }

    fun compute(
        row: SavedReportRow,
        transactions: List<ActualTransaction>,
        accounts: List<ActualAccount>,
        groups: List<ActualCategoryGroup>,
        today: LocalDate = LocalDate.now(),
        view: ReportViewFilter = ReportViewFilter(),
        shared: Shared = Shared(transactions, accounts, groups),
        budgetMonth: (YearMonth) -> ActualBudgetMonth? = { null },
    ): ReportWidget {
        val aggregator = shared.aggregator
        val weekStart = shared.firstDayOfWeek
        val (start, end) = dateRange(
            view.datePreset?.let { row.copy(dateStatic = false, dateRange = it, includeCurrent = false) } ?: row, today, weekStart,
            shared.earliest, shared.latest, shared.monthStart,
        )
        val selected = row.selectedCategories?.let { runCatching { JSONArray(it) }.getOrNull() }?.let { array ->
            (0 until array.length()).mapNotNull { array.optJSONObject(it)?.optString("id")?.takeIf(String::isNotBlank) }
        }.orEmpty().toSet()
        val balType = balanceType(row.balanceType)
        val summaryStart = if (start == ALL_TIME_START) today else start
        if (balType == ReportBalanceType.BUDGETED) {
            return computeBudgeted(row, groups, start, end, selected, view, budgetMonth, shared).let {
                it.copy(summary = summary(row, it.valueCents ?: 0, 0, 0, summaryStart, end, weekStart))
            }
        }
        val filter = ReportFilter(
            startDate = start.toYmd(), endDate = end.toYmd(),
            accountIds = view.accountIds.takeIf { it.isNotEmpty() },
            categoryGroupIds = view.categoryGroupIds.takeIf { it.isNotEmpty() },
            categoryIds = selected.takeIf { it.isNotEmpty() },
            showOffBudget = row.showOffBudget || view.includeOffBudget, showHiddenCategories = row.showHidden,
            showUncategorized = row.showUncategorized,
            balanceType = balType,
        )
        val conditions = parseConditions(row)
        val context = shared.context
        val matching = if (conditions.first.isEmpty()) transactions.filterNot { it.onlyMoved } else transactions.filter { !it.onlyMoved &&
            RulesEngine.matches(it, conditions.first, conditions.second, context)
        }
        // Upstream sums a Payee report over its payee list, so rows without a payee drop out of the
        // groups and the totals alike.
        val scoped = if (row.groupBy == "Payee") matching.filter { it.payeeId != null } else matching
        val included = aggregator.select(scoped, filter)
        val grouping = when (row.groupBy) {
            "Group", CATEGORY_GROUP_BY -> ReportGrouping.CATEGORY_GROUP
            "Payee" -> ReportGrouping.PAYEE
            "Account" -> ReportGrouping.ACCOUNT
            "Tag" -> ReportGrouping.TAG
            else -> ReportGrouping.CATEGORY
        }
        val tagBuckets = if (grouping == ReportGrouping.TAG) TagBucketing(shared.tags, row.metadata) else null
        val itemOrder = itemOrder(grouping, shared, tagBuckets)
        val segments = when {
            row.groupBy == "Interval" -> emptyList()
            twoRingDonut(row) -> categoryGroupRings(
                aggregator.groupTotals(scoped, filter, ReportGrouping.CATEGORY).map {
                    it.id to ReportCategory(it.name, it.totalCents, it.transactionIds)
                },
                row, balType, shared,
            )
            else -> arrange(
                aggregator.groupTotals(scoped, filter, grouping, tagBuckets).map { ReportCategory(it.name, it.totalCents, it.transactionIds) },
                row, balType, itemOrder, emptyRowNames(grouping, row, shared),
            )
        }
        val timeMode = row.mode == "time" || row.groupBy == "Interval"
        val stacked = timeMode && row.groupBy != "Interval" && row.graphType == "StackedBarGraph"
        val allPoints = if (stacked) {
            intervalSegments(included, grouping, aggregator, filter, segments.map { it.name }, row.interval, start, end, today, weekStart, tagBuckets, shared.monthStart)
        } else {
            intervalPoints(included, row.interval, start, end, today, balType, weekStart, shared.monthStart)
        }
        val points = if (!row.trimIntervals) allPoints else {
            val byBucket = included.groupBy { bucketLabel(row.interval, bucketStart(row.interval, it.localDate(), shared.firstDayOfWeek, shared.monthStart), shared.monthStart) }
            trimIntervals(allPoints) { point ->
                aggregator.groupTotals(byBucket[point.period].orEmpty(), filter, grouping, tagBuckets).any { it.totalCents != 0L }
            }
        }
        val total = reportTotal(included, row.interval, balType, weekStart, shared.monthStart)
        return ReportWidget(
            id = "saved:${row.id}", kind = ReportWidgetKind.CUSTOM_REPORT, name = row.name.ifBlank { "Untitled report" },
            valueCents = total, categories = segments, points = points, timeMode = timeMode,
            graphType = row.graphType, subtitle = "$start – $end · ${row.groupBy}",
            summary = summary(
                row, total, included.filter { it.amountCents < 0 }.sumOf { it.amountCents },
                included.filter { it.amountCents > 0 }.sumOf { it.amountCents }, summaryStart, end, weekStart, shared.monthStart,
                filteredIntervalCount(row, conditions, summaryStart, end, weekStart, shared.monthStart),
            ),
            customReportId = row.id, showTrendLines = row.showTrendLines,
        )
    }

    /**
     * Upstream `ReportSummary`: the report total plus `Math.round(total / intervalsCount)`, where
     * the intervals span the whole date range (`rangeInclusive` and friends), not just intervals
     * with activity. Net Deposit/Net Payment keep their own label; a `Net` report is labelled a
     * payment when its debits outweigh its credits.
     */
    internal fun summary(
        row: SavedReportRow, totalCents: Long, debitCents: Long, creditCents: Long, start: LocalDate, end: LocalDate,
        weekStart: Int = 0, monthStart: MonthStartRule = MonthStartRule.CALENDAR_MONTH,
        filteredIntervals: Int? = null,
    ): ReportSummary {
        val kind = when (balanceType(row.balanceType)) {
            ReportBalanceType.DEBTS -> ReportSummaryKind.SPENDING
            ReportBalanceType.ASSETS -> ReportSummaryKind.DEPOSITS
            ReportBalanceType.BUDGETED -> ReportSummaryKind.BUDGETED
            ReportBalanceType.NET_DEBTS -> ReportSummaryKind.NET_PAYMENT
            ReportBalanceType.NET_ASSETS -> ReportSummaryKind.NET_DEPOSIT
            ReportBalanceType.NET ->
                if (kotlin.math.abs(debitCents) > kotlin.math.abs(creditCents)) ReportSummaryKind.NET_PAYMENT
                else ReportSummaryKind.NET_DEPOSIT
        }
        val count = filteredIntervals ?: intervalCount(row.interval, start, end, weekStart, monthStart)
        return ReportSummary(kind, totalCents, roundedAverage(totalCents, count), count, row.interval)
    }

    /**
     * Upstream's `countFilteredIntervals` (#9541): with a date condition on the report, the average
     * divides by the intervals that still hold a day the date conditions allow, not by every
     * interval in the range. Each interval is cut to the days the report queries (a whole month, quarter
     * or year for those intervals). A condition on another field, or a date operator it cannot
     * read, allows any day, as upstream treats them. Null when there is no date condition, the report
     * is budgeted, or no interval would count, so the plain interval count applies.
     */
    internal fun filteredIntervalCount(
        row: SavedReportRow, conditions: Pair<List<Rule.Condition>, Rule.ConditionsOp>,
        start: LocalDate, end: LocalDate, weekStart: Int = 0, monthStart: MonthStartRule = MonthStartRule.CALENDAR_MONTH,
    ): Int? {
        val (list, op) = conditions
        if (balanceType(row.balanceType) == ReportBalanceType.BUDGETED || list.none { it.field == "date" } || end.isBefore(start)) return null
        fun allows(day: LocalDate): Boolean {
            val ymd = day.year * 10000 + day.monthValue * 100 + day.dayOfMonth
            fun hit(c: Rule.Condition): Boolean? {
                if (c.field != "date") return true
                return when (val v = c.value) {
                    is RuleValue.Text -> RuleDateMatcher.matches(ymd, c.op, v.value)
                    is RuleValue.ObjectValue -> if (c.op == "isbetween") RuleDateMatcher.matchesBetween(ymd, v) else null
                    else -> null
                }
            }
            return if (op == Rule.ConditionsOp.AND) list.all { hit(it) != false } else list.any { hit(it) == true }
        }
        val queryFirst = if (row.interval in setOf("Monthly", "Quarterly", "Yearly")) bucketStart(row.interval, start, weekStart, monthStart) else start
        val queryLast = if (row.interval in setOf("Monthly", "Quarterly", "Yearly"))
            nextBucket(row.interval, bucketStart(row.interval, end, weekStart, monthStart), monthStart).minusDays(1) else end
        var count = 0
        var bucket = bucketStart(row.interval, start, weekStart, monthStart)
        while (!bucket.isAfter(end)) {
            val next = nextBucket(row.interval, bucket, monthStart)
            var day = maxOf(bucket, queryFirst)
            val last = minOf(next.minusDays(1), queryLast)
            while (!day.isAfter(last)) {
                if (allows(day)) { count++; break }
                day = day.plusDays(1)
            }
            bucket = next
        }
        return count.takeIf { it > 0 }
    }

    /** Intervals from [start] through [end] inclusive; never less than one. */
    internal fun intervalCount(
        interval: String, start: LocalDate, end: LocalDate, weekStart: Int = 0,
        monthStart: MonthStartRule = MonthStartRule.CALENDAR_MONTH,
    ): Int {
        if (end.isBefore(start)) return 1
        val first = bucketStart(interval, start, weekStart, monthStart)
        val last = bucketStart(interval, end, weekStart, monthStart)
        val count = when (interval) {
            "Daily" -> java.time.temporal.ChronoUnit.DAYS.between(first, last)
            "Weekly" -> java.time.temporal.ChronoUnit.WEEKS.between(first, last)
            "Yearly" -> java.time.temporal.ChronoUnit.YEARS.between(first, last)
            "Quarterly" -> java.time.temporal.ChronoUnit.MONTHS.between(quarterOf(first, monthStart), quarterOf(last, monthStart)) / 3
            // By anchor month: a working-day adjustment can shorten a pay period below a calendar month.
            else -> java.time.temporal.ChronoUnit.MONTHS.between(
                YearMonth.parse(bucketLabel(interval, first, monthStart)), YearMonth.parse(bucketLabel(interval, last, monthStart)),
            )
        } + 1
        return count.coerceIn(1, Int.MAX_VALUE.toLong()).toInt()
    }

    /** JavaScript's `Math.round(total / count)` (halves round towards positive infinity) in exact integer cents. */
    internal fun roundedAverage(totalCents: Long, count: Int): Long =
        Math.floorDiv(2 * totalCents + count, 2L * count)

    private val ALL_TIME_START: LocalDate = LocalDate.of(1900, 1, 1)

    /**
     * "Budgeted" balance type: reads budget-engine cells (via [budgetMonth], the same
     * `fetchBudgetMonth` source `CoreReportEngine.budgetAnalysis` uses) instead of aggregating
     * transactions, matching the PWA's `fetchBudgetData` (excludes income categories, one row per
     * category/month) and Actuali's `budgetRows()`. Budget cells only exist at monthly
     * granularity, so unlike the transaction path this buckets by month (rolled up into quarters for a
     * Quarterly report) and ignores the other [SavedReportRow.interval] values; grouping only distinguishes Category from Group; a Payee/Account
     * `groupBy` (meaningless for budget cells, since they carry no payee/account) falls back to
     * Category, mirroring the transaction path's own `else -> CATEGORY` default.
     */
    private fun computeBudgeted(
        row: SavedReportRow, groups: List<ActualCategoryGroup>, start: LocalDate, end: LocalDate,
        selectedCategories: Set<String>, view: ReportViewFilter, budgetMonth: (YearMonth) -> ActualBudgetMonth?,
        shared: Shared,
    ): ReportWidget {
        val groupNames = groups.associate { it.id to it.name }
        val incomeCategoryIds = groups.flatMap { it.categories }.filter { it.isIncome }.mapTo(mutableSetOf()) { it.id }
        val groupFilter = view.categoryGroupIds.takeIf { it.isNotEmpty() }
        val byGroup = row.groupBy == "Group" || row.groupBy == CATEGORY_GROUP_BY

        fun monthCategories(month: YearMonth): List<ActualCategoryBudget> {
            val budget = budgetMonth(month) ?: return emptyList()
            val pool = if (row.showHidden) budget.categories + budget.hiddenCategories else budget.categories
            return pool.filter { category ->
                category.categoryId !in incomeCategoryIds &&
                    (selectedCategories.isEmpty() || category.categoryId in selectedCategories) &&
                    (groupFilter == null || category.groupId in groupFilter)
            }
        }

        fun totals(rows: List<ActualCategoryBudget>): List<ReportCategory> = rows
            .groupBy { if (byGroup) it.groupId else it.categoryId }
            .map { (key, matching) ->
                val name = (if (byGroup) groupNames[key] else matching.first().categoryName).orEmpty()
                ReportCategory(name.ifBlank { "Uncategorized" }, matching.sumOf { it.budgetedCents })
            }

        val months = generateSequence(YearMonth.from(start)) { it.plusMonths(1) }
            .takeWhile { !it.isAfter(YearMonth.from(end)) }.toList()
        val byMonth = months.associateWith(::monthCategories)
        val all = byMonth.values.flatten()
        val itemOrder = itemOrder(if (byGroup) ReportGrouping.CATEGORY_GROUP else ReportGrouping.CATEGORY, shared)
        val segments = when {
            row.groupBy == "Interval" -> emptyList()
            twoRingDonut(row) -> categoryGroupRings(
                all.groupBy { it.categoryId }.map { (id, matching) ->
                    id to ReportCategory(matching.first().categoryName.orEmpty().ifBlank { "Uncategorized" }, matching.sumOf { it.budgetedCents })
                },
                row, ReportBalanceType.BUDGETED, shared,
            )
            else -> arrange(totals(all), row, ReportBalanceType.BUDGETED, itemOrder,
                emptyRowNames(if (byGroup) ReportGrouping.CATEGORY_GROUP else ReportGrouping.CATEGORY, row, shared))
        }
        val timeMode = row.mode == "time" || row.groupBy == "Interval"
        val stacked = timeMode && row.groupBy != "Interval" && row.graphType == "StackedBarGraph"
        val canonicalOrder = segments.map { it.name }
        // Budget cells are monthly, so a Quarterly report rolls its months up into calendar quarters, as
        // upstream does; every other interval keeps one bucket per month.
        val quarterly = row.interval == "Quarterly"
        val buckets: Map<String, List<YearMonth>> = months.groupBy { month ->
            if (quarterly) quarterLabel(YearMonth.of(month.year, (month.monthValue - 1) / 3 * 3 + 1)) else month.toString()
        }
        val allPoints = buckets.map { (label, bucketMonths) ->
            val rows = bucketMonths.flatMap { byMonth.getValue(it) }
            if (stacked) {
                val byName = totals(rows).associateBy { it.name }
                val filled = canonicalOrder.map { name -> byName[name] ?: ReportCategory(name, 0) }
                ReportPoint(label, filled.sumOf { it.spentCents }, segments = filled)
            } else {
                ReportPoint(label, rows.sumOf { it.budgetedCents })
            }
        }
        val points = if (!row.trimIntervals) allPoints else {
            trimIntervals(allPoints) { point ->
                buckets.getValue(point.period).any { month -> byMonth[month].orEmpty().any { it.budgetedCents != 0L } }
            }
        }
        return ReportWidget(
            id = "saved:${row.id}", kind = ReportWidgetKind.CUSTOM_REPORT, name = row.name.ifBlank { "Untitled report" },
            valueCents = all.sumOf { it.budgetedCents }, categories = segments, points = points, timeMode = timeMode,
            graphType = row.graphType, subtitle = "$start – $end · ${row.groupBy}",
            customReportId = row.id, showTrendLines = row.showTrendLines,
        )
    }

    /** Upstream's `Category+Group` group-by key, which a donut draws as two rings. */
    private const val CATEGORY_GROUP_BY = "CategoryGroup"
    private const val UNCATEGORIZED_GROUP_NAME = "Uncategorized & Off budget"

    /** True when [row] is a donut grouped by `CategoryGroup`: an inner ring of groups, an outer ring of categories. */
    internal fun twoRingDonut(row: SavedReportRow): Boolean =
        row.groupBy == CATEGORY_GROUP_BY && row.graphType == "DonutGraph"

    /**
     * Upstream's `createGroupedSpreadsheet` for the two-ring donut: every category group with its
     * categories nested in [ReportCategory.children]. [categories] pairs a category id (null or a
     * synthetic bucket for uncategorized, transfer and off-budget rows) with its total. A group's
     * total is the sum of its own categories, groups left at zero drop out (as upstream's donut
     * filters them even with show empty on), and groups and categories each sort by `sort_by`.
     */
    internal fun categoryGroupRings(
        categories: List<Pair<String?, ReportCategory>>, row: SavedReportRow, balanceType: ReportBalanceType, shared: Shared,
    ): List<ReportCategory> {
        val groupOf = shared.groups.flatMap { group -> group.categories.map { it.id to group.id } }.toMap()
        val byGroup = categories.groupBy { (id, _) -> id?.let(groupOf::get) }
        val groupIds: List<String?> = shared.groups.map { it.id } + listOf<String?>(null)
        val rings = groupIds.map { groupId ->
            val group = shared.groups.firstOrNull { it.id == groupId }
            val order = group?.categories?.sortedBy { it.sortOrder }?.map { it.name } ?: listOf("Uncategorized", "Off budget", "Transfers")
            val children = arrange(byGroup[groupId].orEmpty().map { it.second }, row, balanceType, order,
                emptyRowNames(ReportGrouping.CATEGORY, row, shared))
            ReportCategory(
                name = group?.name ?: UNCATEGORIZED_GROUP_NAME,
                spentCents = children.sumOf { it.spentCents },
                transactionIds = children.flatMap { it.transactionIds },
                children = children,
            )
        }
        return arrange(rings, row, balanceType, itemOrder(ReportGrouping.CATEGORY_GROUP, shared)).filter { it.spentCents != 0L }
    }

    /**
     * Upstream's `groupBySelections` item order (categories by income flag, group and category sort
     * order, then the synthetic items; groups; payees; accounts), which `show_empty` lists and the
     * `budget` sort keeps.
     */
    private fun itemOrder(grouping: ReportGrouping, shared: Shared, tagBuckets: TagBucketing? = null): List<String> = when (grouping) {
        ReportGrouping.CATEGORY -> shared.groups.sortedWith(compareBy({ it.isIncome }, { it.sortOrder }))
            .flatMap { group -> group.categories.sortedBy { it.sortOrder } }.map { it.name } +
            listOf("Uncategorized", "Off budget", "Transfers")
        ReportGrouping.CATEGORY_GROUP -> shared.groups.map { it.name } + "Uncategorized & Off budget"
        ReportGrouping.PAYEE -> shared.payeeNames
        ReportGrouping.ACCOUNT -> shared.accounts.sortedBy { it.sortOrder }.map { it.name }
        ReportGrouping.TAG -> tagBuckets?.emptyBucketNames.orEmpty()
    }

    /**
     * Upstream's `reportCategoryLists` (#9402): the rows "Show empty rows" may add. Eligibility does
     * not depend on activity: a hidden category (or one in a hidden group) needs "Show hidden
     * categories", a category the report's category conditions rule out never returns, and the
     * Uncategorized, Transfers and Off budget rows follow their own toggles. Unsupported category
     * operators do not narrow the list, and with `or` a condition on another field can match any
     * category, so category conditions alone then rule nothing out. Null when the grouping is not
     * by category or group, where every item stays listed.
     */
    internal fun emptyRowNames(grouping: ReportGrouping, row: SavedReportRow, shared: Shared): Set<String>? {
        if (grouping != ReportGrouping.CATEGORY && grouping != ReportGrouping.CATEGORY_GROUP) return null
        val (all, op) = parseConditions(row)
        val orWithOtherField = op == Rule.ConditionsOp.OR && all.any { it.field != "category" && it.field != "category_group" }
        val conditions = if (orWithOtherField) emptyList() else
            all.filter { it.field == "category" || it.field == "category_group" }
        val supported = conditions.all { it.op in CATEGORY_CONDITION_OPS }
        val groupNames = shared.groups.associate { it.id to it.name }
        fun matches(categoryId: String?, name: String, groupId: String?): Boolean {
            if (conditions.isEmpty() || !supported) return true
            fun hit(c: Rule.Condition): Boolean {
                val byGroup = c.field == "category_group"
                val key = if (byGroup) groupId else categoryId
                val text = if (byGroup) groupId?.let { groupNames[it] ?: it } else categoryId?.let { name }
                val values = c.value.list?.map { it.text }
                return when (c.op) {
                    "is" -> key == c.value.text
                    "isNot" -> key != c.value.text
                    "oneOf" -> values?.contains(key) == true
                    "notOneOf" -> values?.contains(key) != true
                    "contains" -> c.value.text?.let { text?.contains(it, true) == true } == true
                    "doesNotContain" -> c.value.text?.let { text?.contains(it, true) != true } == true
                    else -> c.value.text?.takeIf { it.length <= 256 }?.let {
                        runCatching { Regex(it, RegexOption.IGNORE_CASE).containsMatchIn(text.orEmpty()) }.getOrDefault(false)
                    } == true
                }
            }
            return if (op == Rule.ConditionsOp.AND) conditions.all(::hit) else conditions.any(::hit)
        }
        val eligible = shared.groups.flatMap { group ->
            group.categories.filter { row.showHidden || (!it.hidden && !group.hidden) }
                .filter { matches(it.id, it.name, group.id) }.map { group.name to it.name }
        }
        val allowsUncategorized = matches(null, "", null)
        val uncategorized = buildSet {
            if (row.showUncategorized && allowsUncategorized) { add("Uncategorized"); add("Transfers") }
            if (row.showOffBudget && (eligible.isNotEmpty() || allowsUncategorized)) add("Off budget")
        }
        return if (grouping == ReportGrouping.CATEGORY) eligible.mapTo(mutableSetOf()) { it.second } + uncategorized
        else eligible.mapTo(mutableSetOf()) { it.first } + (if (uncategorized.isNotEmpty()) setOf(UNCATEGORIZED_GROUP_NAME) else emptySet())
    }

    private val CATEGORY_CONDITION_OPS = setOf("is", "isNot", "oneOf", "notOneOf", "contains", "doesNotContain", "matches")

    /**
     * Upstream's `filterEmptyRows` and `sortData`: with `show_empty` every item is listed (empty ones
     * at zero), then rows sort by `sort_by` - `asc`/`desc` by value (flipped for Payment and Net
     * Payment, whose values are negative), `name`, or `budget` (item order). Ties keep item order,
     * as JavaScript's stable sort does over `groupByList`.
     */
    internal fun arrange(
        segments: List<ReportCategory>, row: SavedReportRow, balanceType: ReportBalanceType, itemOrder: List<String>,
        eligible: Set<String>? = null,
    ): List<ReportCategory> {
        val nonEmpty = segments.filter { it.spentCents != 0L || !balanceType.clampsNet && balanceType != ReportBalanceType.BUDGETED }
        val listed = if (!row.showEmpty) nonEmpty else
            segments + itemOrder.filter { name -> (eligible == null || name in eligible) && segments.none { it.name == name } }.distinct().map { ReportCategory(it, 0) }
        val position = itemOrder.withIndex().associate { (index, name) -> name to index }
        val byItem = listed.sortedBy { position[it.name] ?: Int.MAX_VALUE }
        val reversed = balanceType == ReportBalanceType.DEBTS || balanceType == ReportBalanceType.NET_DEBTS
        val collator = java.text.Collator.getInstance()
        return when (row.sortBy) {
            "name" -> byItem.sortedWith { a, b -> collator.compare(a.name, b.name) }
            "budget" -> byItem
            "asc" -> if (reversed) byItem.sortedByDescending { it.spentCents } else byItem.sortedBy { it.spentCents }
            else -> if (reversed) byItem.sortedBy { it.spentCents } else byItem.sortedByDescending { it.spentCents }
        }
    }

    /** Upstream's `trimIntervals`: drop leading and trailing intervals where no group has a value. */
    private fun trimIntervals(points: List<ReportPoint>, hasValue: (ReportPoint) -> Boolean): List<ReportPoint> {
        val first = points.indexOfFirst(hasValue)
        if (first < 0) return emptyList()
        return points.subList(first, points.indexOfLast(hasValue) + 1)
    }

    /**
     * Upstream's weekly custom-report edit (#9368): a static range on a Weekly interval is saved as
     * whole weeks, from the first day of the start's week through the last day of the end's week,
     * so the final week is never left partial. Other intervals and non-day dates are unchanged.
     */
    fun widenWeeklyStaticRange(row: SavedReportRow, firstDayOfWeek: Int): SavedReportRow {
        if (!row.dateStatic || row.interval != "Weekly") return row
        fun parse(v: String?) = v?.takeIf { it.length == 10 }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val start = parse(row.startDate)
        val end = parse(row.endDate)
        return row.copy(
            startDate = start?.let { startOfWeek(it, firstDayOfWeek).toString() } ?: row.startDate,
            endDate = end?.let { startOfWeek(it, firstDayOfWeek).plusDays(6).toString() } ?: row.endDate,
        )
    }

    /** Upstream's `weekFromDate(date, firstDayOfWeekIdx)`: the start of [d]'s week, 0 = Sunday. */
    internal fun startOfWeek(d: LocalDate, firstDayOfWeek: Int): LocalDate =
        d.minusDays(((d.dayOfWeek.value % 7 - firstDayOfWeek) % 7 + 7) % 7L)

    /**
     * The pay period holding [d] when Monthly buckets follow a device-local month start day, so they
     * match the pay-period range [dateRange] picks; null for other intervals and calendar months.
     */
    private fun payPeriod(interval: String, d: LocalDate, monthStart: MonthStartRule): HomeSummaryPeriod? =
        if (interval == "Daily" || interval == "Weekly" || interval == "Yearly" || monthStart.isCalendarMonth) null
        else HomeSummaryPeriod.containing(d, monthStart)

    private fun bucketStart(
        interval: String, d: LocalDate, weekStart: Int, monthStart: MonthStartRule = MonthStartRule.CALENDAR_MONTH,
    ): LocalDate = when (interval) {
        "Daily" -> d
        "Weekly" -> startOfWeek(d, weekStart)
        "Yearly" -> d.withDayOfYear(1)
        // Calendar quarters (Q1 = Jan-Mar); with a month start day, the first pay period of the quarter.
        "Quarterly" -> monthStart.startFor(quarterOf(d, monthStart))
        else -> payPeriod(interval, d, monthStart)?.start ?: d.withDayOfMonth(1)
    }

    /**
     * The first month of the calendar quarter holding [d] (upstream `quarterFromDate`, keyed by that
     * month, e.g. Q3 2026 is 2026-07). A pay period belongs to the quarter of the month it is anchored to.
     */
    internal fun quarterOf(d: LocalDate, monthStart: MonthStartRule = MonthStartRule.CALENDAR_MONTH): YearMonth {
        val month = payPeriod("Monthly", d, monthStart)?.anchorMonth(monthStart) ?: YearMonth.from(d)
        return YearMonth.of(month.year, (month.monthValue - 1) / 3 * 3 + 1)
    }

    /** Upstream's quarter label, `Q3 '26`. */
    internal fun quarterLabel(quarter: YearMonth): String =
        "Q${(quarter.monthValue - 1) / 3 + 1} '${(quarter.year % 100).toString().padStart(2, '0')}"

    private fun nextBucket(interval: String, d: LocalDate, monthStart: MonthStartRule): LocalDate = when (interval) {
        "Daily" -> d.plusDays(1)
        "Weekly" -> d.plusWeeks(1)
        "Yearly" -> d.plusYears(1)
        "Quarterly" -> monthStart.startFor(quarterOf(d, monthStart).plusMonths(3))
        else -> payPeriod(interval, d, monthStart)?.shiftedByMonths(monthStart, 1)?.start ?: d.plusMonths(1)
    }

    /** A Monthly pay period is labelled by the month it is anchored to, as the Cash Flow card does. */
    private fun bucketLabel(interval: String, d: LocalDate, monthStart: MonthStartRule = MonthStartRule.CALENDAR_MONTH): String =
        when (interval) {
            "Yearly" -> d.year.toString()
            "Quarterly" -> quarterLabel(quarterOf(d, monthStart))
            "Daily", "Weekly" -> d.toString()
            else -> (payPeriod(interval, d, monthStart)?.anchorMonth(monthStart) ?: YearMonth.from(d)).toString()
        }

    private fun ActualTransaction.localDate(): LocalDate = ymdDate(date)

    private fun ymdDate(ymd: Int): LocalDate = LocalDate.of(ymd / 10000, ymd / 100 % 100, ymd % 100)

    /** The interval-bucket keys shared by [intervalPoints] and [intervalSegments], zero-filled when small enough to chart. */
    private fun bucketKeys(
        rows: List<ActualTransaction>, interval: String, start: LocalDate, end: LocalDate, weekStart: Int,
        monthStart: MonthStartRule,
    ): List<LocalDate> {
        val seen = rows.map { bucketStart(interval, it.localDate(), weekStart, monthStart) }
        // Upstream charts every interval from the range start through its end, future ones included.
        val keys = generateSequence(bucketStart(interval, maxOf(start, LocalDate.of(1900, 1, 1)), weekStart, monthStart)) {
            nextBucket(interval, it, monthStart)
        }
            .takeWhile { !it.isAfter(end) }.take(401).toList()
        return if (keys.size <= 400) keys else seen.distinct().sorted()
    }

    /**
     * Sums per interval bucket, clamped by [ReportBalanceType.clampNet] like upstream's per-interval
     * `netAssets`/`netDebts`; gaps are zero-filled when the range is small enough to chart.
     */
    internal fun intervalPoints(
        rows: List<ActualTransaction>, interval: String, start: LocalDate, end: LocalDate, today: LocalDate,
        balanceType: ReportBalanceType = ReportBalanceType.NET, weekStart: Int = 0,
        monthStart: MonthStartRule = MonthStartRule.CALENDAR_MONTH,
    ): List<ReportPoint> {
        val sums = rows.groupBy { bucketStart(interval, it.localDate(), weekStart, monthStart) }
            .mapValues { (_, v) -> balanceType.clampNet(v.sumOf { it.amountCents }) }
        return bucketKeys(rows, interval, start, end, weekStart, monthStart)
            .map { ReportPoint(bucketLabel(interval, it, monthStart), sums[it] ?: 0L) }
    }

    /**
     * Upstream's report-level `data[balanceTypeOp]`: for `netAssets`/`netDebts` each interval's
     * net across every group is clamped and the intervals summed (`netAssets += perIntervalNetAssets`),
     * so a refund-heavy month can't cancel spending in another; other types are the plain signed sum.
     */
    internal fun reportTotal(
        rows: List<ActualTransaction>, interval: String, balanceType: ReportBalanceType, weekStart: Int = 0,
        monthStart: MonthStartRule = MonthStartRule.CALENDAR_MONTH,
    ): Long =
        if (!balanceType.clampsNet) rows.sumOf { it.amountCents } else rows
            .groupBy { bucketStart(interval, it.localDate(), weekStart, monthStart) }.values
            .sumOf { bucket -> balanceType.clampNet(bucket.sumOf { it.amountCents }) }

    /**
     * Per-category breakdown for each interval bucket, for a `StackedBarGraph` saved report.
     * Every point carries the same [canonicalOrder] of category names (zero-filled when a
     * category has no activity that period) so a category keeps the same stack position and
     * color across bars.
     */
    internal fun intervalSegments(
        rows: List<ActualTransaction>, grouping: ReportGrouping, aggregator: ReportAggregator, filter: ReportFilter,
        canonicalOrder: List<String>, interval: String, start: LocalDate, end: LocalDate, today: LocalDate,
        weekStart: Int = 0, tagBuckets: TagBucketing? = null, monthStart: MonthStartRule = MonthStartRule.CALENDAR_MONTH,
    ): List<ReportPoint> {
        val byBucket = rows.groupBy { bucketStart(interval, it.localDate(), weekStart, monthStart) }
        return bucketKeys(rows, interval, start, end, weekStart, monthStart).map { key ->
            val totals = aggregator.groupTotals(byBucket[key].orEmpty(), filter, grouping, tagBuckets).associateBy { it.name }
            val segments = canonicalOrder.map { name ->
                totals[name]?.let { ReportCategory(it.name, it.totalCents, it.transactionIds) } ?: ReportCategory(name, 0, emptyList())
            }
            ReportPoint(bucketLabel(interval, key, monthStart), segments.sumOf { it.spentCents }, segments = segments)
        }
    }

    /**
     * Income vs expenses as Actual's cash flow report defines it: classified by category
     * (income categories vs everything else), transfers and off-budget excluded, refunds net
     * against their side. Points are (income, expenses as a positive amount).
     */
    fun incomeExpense(
        transactions: List<ActualTransaction>,
        view: ReportViewFilter,
        today: LocalDate = LocalDate.now(),
        shared: Shared,
    ): ReportWidget {
        val preset = view.datePreset ?: "Last 12 months"
        val (start, end) = dateRange(
            SavedReportRow("", "", null, null, false, preset, "Category", "Net", false, false, true, null,
                "BarGraph", null, "and", "Monthly"), today, shared.firstDayOfWeek, shared.earliest, shared.latest, shared.monthStart,
        )
        val filter = ReportFilter(
            startDate = start.toYmd(), endDate = end.toYmd(),
            accountIds = view.accountIds.takeIf { it.isNotEmpty() },
            categoryGroupIds = view.categoryGroupIds.takeIf { it.isNotEmpty() },
            showOffBudget = view.includeOffBudget, showHiddenCategories = true, balanceType = ReportBalanceType.NET,
        )
        val included = cashFlowRows(transactions, filter, shared.aggregator)
        val (income, expenses) = splitIncomeAndExpenses(included, shared.aggregator)
        val incomeCents = income.sumOf { it.amountCents }
        val expenseCents = -expenses.sumOf { it.amountCents }
        fun monthly(rows: List<ActualTransaction>) =
            intervalPoints(rows, "Monthly", start, end, today, monthStart = shared.monthStart)
        val periods = monthly(included).map { it.period }
        val incomeByPeriod = monthly(income).associate { it.period to it.primaryCents }
        val expenseByPeriod = monthly(expenses).associate { it.period to -it.primaryCents }
        return ReportWidget(
            id = "income-expense", kind = ReportWidgetKind.INCOME_EXPENSE, name = "Income vs expenses",
            valueCents = incomeCents - expenseCents,
            categories = listOf(
                ReportCategory("Income", incomeCents, income.map { it.id }),
                ReportCategory("Expenses", expenseCents, expenses.map { it.id }),
            ),
            points = periods.map { ReportPoint(it, incomeByPeriod[it] ?: 0L, expenseByPeriod[it] ?: 0L) },
            subtitle = "$start – $end",
        )
    }

    /**
     * The rows Income vs expenses counts for [filter]: live, in range, off-budget accounts out unless the
     * filter asks for them, and budget-internal transfers out. Shared with the Income and spending
     * home-screen widget, so the two always agree.
     */
    fun cashFlowRows(
        transactions: List<ActualTransaction>, filter: ReportFilter, aggregator: ReportAggregator,
    ): List<ActualTransaction> = aggregator.select(transactions, filter).filterNot { it.onlyMoved || aggregator.isBudgetTransfer(it) }

    /** [rows] split into income (income categories) and expenses (everything else), as Income vs expenses does. */
    fun splitIncomeAndExpenses(
        rows: List<ActualTransaction>, aggregator: ReportAggregator,
    ): Pair<List<ActualTransaction>, List<ActualTransaction>> = rows.partition { aggregator.categoryIsIncome(it.categoryId) }

    /**
     * Income and expenses (as a positive amount) for [month], in integer cents, counted exactly as the
     * Income vs expenses report counts a month. Pay periods go through [cashFlowBetween].
     */
    fun monthlyCashFlow(
        transactions: List<ActualTransaction>, month: YearMonth, aggregator: ReportAggregator,
    ): Pair<Long, Long> = cashFlowBetween(transactions, month.atDay(1), month.atEndOfMonth(), aggregator)

    /** Income and expenses (as a positive amount) from [start] through [end], counted as [monthlyCashFlow] counts a month. */
    fun cashFlowBetween(
        transactions: List<ActualTransaction>, start: LocalDate, end: LocalDate, aggregator: ReportAggregator,
    ): Pair<Long, Long> {
        val filter = ReportFilter(
            startDate = start.toYmd(), endDate = end.toYmd(),
            showOffBudget = false, showHiddenCategories = true, balanceType = ReportBalanceType.NET,
        )
        val (income, expenses) = splitIncomeAndExpenses(cashFlowRows(transactions, filter, aggregator), aggregator)
        return income.sumOf { it.amountCents } to -expenses.sumOf { it.amountCents }
    }

    /**
     * `custom_reports.balance_type` stores upstream's `balanceTypeOptions` key (`ReportOptions.ts`);
     * the matching `format` literals are accepted too. Unknown values fall back to upstream's
     * default, Payment.
     */
    internal fun balanceType(value: String): ReportBalanceType = when (value) {
        "Deposit", "Income", "totalAssets" -> ReportBalanceType.ASSETS
        "Net", "totalTotals" -> ReportBalanceType.NET
        "Net Deposit", "netAssets" -> ReportBalanceType.NET_ASSETS
        "Net Payment", "netDebts" -> ReportBalanceType.NET_DEBTS
        "Budgeted", "totalBudgeted" -> ReportBalanceType.BUDGETED
        else -> ReportBalanceType.DEBTS
    }

    /**
     * Upstream's `getLiveRange`: "All time" spans the earliest through the latest transaction, and
     * the quarter, 30-day and year presets move their start up to the earliest transaction
     * (`validateRange`); "Last N"/"This" week and month ranges are never clamped.
     */
    internal fun dateRange(
        row: SavedReportRow, today: LocalDate, weekStart: Int = 0,
        earliest: LocalDate? = null, latest: LocalDate? = null,
        monthStart: MonthStartRule = MonthStartRule.CALENDAR_MONTH,
    ): Pair<LocalDate, LocalDate> {
        fun parse(v: String?, end: Boolean): LocalDate? = when (v?.length) {
            7 -> runCatching { YearMonth.parse(v) }.getOrNull()?.let { if (end) it.atEndOfMonth() else it.atDay(1) }
            10 -> runCatching { LocalDate.parse(v) }.getOrNull()
            else -> null
        }
        val month = YearMonth.from(today)
        // Mirrors upstream's `getLiveRange`/`getSpecificRange`: a "Last N" range starts N intervals
        // back and spans N - 1 more, or N more (through the current one) with `include_current`.
        // With a custom start day the months are pay periods: the one containing today is "this".
        val period = HomeSummaryPeriod.containing(today, monthStart)
        val custom = !monthStart.isCalendarMonth
        fun periodStart(offset: Long) = period.shiftedByMonths(monthStart, offset).start
        fun lastMonths(n: Int): Pair<LocalDate, LocalDate> =
            if (custom) periodStart(-n.toLong()) to
                period.shiftedByMonths(monthStart, -(if (row.includeCurrent) 0L else 1L)).endInclusive
            else month.minusMonths(n.toLong()).let { start ->
                start.atDay(1) to start.plusMonths((n - if (row.includeCurrent) 0 else 1).toLong()).atEndOfMonth()
            }
        fun lastWeeks(n: Int) = startOfWeek(today, weekStart).minusWeeks(n.toLong()).let { start ->
            start to start.plusWeeks((n - if (row.includeCurrent) 0 else 1).toLong()).plusDays(6)
        }
        val quarter = month.withMonth((month.monthValue - 1) / 3 * 3 + 1)
        fun validated(range: Pair<LocalDate, LocalDate>) =
            if (earliest != null && range.first.isBefore(earliest)) earliest to range.second else range
        if (!row.dateStatic) when (row.dateRange) {
            "This week" -> return lastWeeks(0).first.let { it to it.plusDays(6) }
            "Last week" -> return lastWeeks(1)
            "This month" -> return if (custom) period.start to period.endInclusive else month.atDay(1) to month.atEndOfMonth()
            "Last month" -> return lastMonths(1)
            "Current quarter" -> return validated(quarter.atDay(1) to quarter.plusMonths(2).atEndOfMonth())
            "Previous quarter" -> return validated(quarter.minusMonths(3).let { it.atDay(1) to it.plusMonths(2).atEndOfMonth() })
            "Last 30 days" -> return validated(today.minusDays(29) to today)
            "Last 3 months" -> return lastMonths(3)
            "Last 6 months" -> return lastMonths(6)
            "Last 12 months" -> return lastMonths(12)
            "Year to date" -> return validated(today.withDayOfYear(1) to today)
            "Last year" -> return validated(LocalDate.of(today.year - 1, 1, 1) to LocalDate.of(today.year - 1, 12, 31))
            "Prior year to date" -> return validated(today.minusYears(1).withDayOfYear(1) to today.minusYears(1))
            "All time" -> return (earliest ?: ALL_TIME_START) to (latest ?: today)
        }
        return (parse(row.startDate, false) ?: month.atDay(1)) to (parse(row.endDate, true) ?: month.atEndOfMonth())
    }

    internal fun parseConditions(row: SavedReportRow): Pair<List<Rule.Condition>, Rule.ConditionsOp> {
        val raw = row.conditions?.takeIf(String::isNotBlank) ?: return emptyList<Rule.Condition>() to Rule.ConditionsOp.AND
        return runCatching {
            val array = JSONArray(raw)
            val kept = JSONArray()
            for (i in 0 until array.length()) array.optJSONObject(i)?.takeIf { it.optString("customName").isBlank() }
                ?.let(kept::put)
            val rule = Rule.parse("report", null, row.conditionsOp, kept.toString(), "[]")
            rule.conditions to rule.conditionsOp
        }.getOrDefault(emptyList<Rule.Condition>() to Rule.ConditionsOp.AND)
    }

    private fun LocalDate.toYmd() = year * 10000 + monthValue * 100 + dayOfMonth
}
