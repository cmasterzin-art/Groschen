package com.azimulkabir.actua.model

import androidx.annotation.StringRes
import com.azimulkabir.actua.R
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.math.max

/**
 * A user-facing projection of Actual's UI-managed goal templates ("Budget Automation").
 *
 * Type taxonomy matches upstream Actual Budget exactly (`displayTemplateTypes` in
 * packages/desktop-client/src/components/budget/goals/constants.ts): seven contribution
 * types ([Type.isOption] == false) shown in the "+ Add an automation" picker, plus two
 * standalone "Options" ([Type.LIMIT] balance cap, [Type.GOAL] long-term goal) that are not
 * swappable automation types - each category may have at most one of each ([Type.isSingleton]).
 */
data class BudgetTarget(
    val type: Type,
    val amountCents: Long = 0,
    val targetMonth: String? = null,
    val startingDate: String? = null,
    val priority: Int = 1,
    val note: String? = null,

    // FIXED
    val period: Period = Period.MONTH,
    val everyCount: Int = 1,
    /**
     * A FIXED row read from Actual's `simple` template (`#template 50`, `#template 50 up to 100`,
     * `#template up to 100`): [amountCents] every month (0 for "up to" only), with its optional
     * cap in the limit fields below.
     */
    val simple: Boolean = false,

    // BY_DATE ("Save by date")
    val repeats: Boolean = false,
    val repeatEvery: Int = 1,
    val repeatAnnual: Boolean = false,
    val allowEarlySpending: Boolean = false,
    val spendFromMonth: String? = null,

    // SCHEDULE ("Cover schedule")
    val scheduleId: String? = null,
    val scheduleName: String? = null,
    val scheduleFull: Boolean = false,

    // HISTORICAL ("From history")
    val historicalMode: HistoricalMode = HistoricalMode.AVERAGE,
    val historicalMonths: Int = 3,

    // PERCENTAGE ("% of income")
    val percentage: Int = 0,
    val percentageSource: String = "available funds",
    val percentagePrevious: Boolean = false,

    // Adjustment ("increase"/"decrease" modifier) - SCHEDULE and HISTORICAL(AVERAGE) only,
    // matching upstream's `modifiers` grammar rule. adjustmentPercent/adjustmentAmountCents
    // is signed: positive means increase, negative means decrease.
    val adjustmentType: AdjustmentType? = null,
    val adjustmentPercent: Double? = null,
    val adjustmentAmountCents: Long? = null,

    // REMAINDER ("Whatever is left")
    val weight: Int = 1,

    // LIMIT's own cap (amountCents/period/start/hold below), and REMAINDER's and a simple FIXED
    // row's optional inline cap (limitAmountCents/period/start/hold) - same shape, different amount
    // field so those rows can carry both their own amount or weight and an optional cap at once.
    val limitPeriod: LimitPeriod? = null,
    val limitAmountCents: Long? = null,
    val limitStartDate: String? = null,
    val limitHold: Boolean = false,

    // HISTORICAL, [HistoricalMode.WEEKLY_AVERAGE] ("Average of previous weeks"): the weeks to
    // average and the weekday it is budgeted on (once for each such weekday in the month).
    val historicalWeeks: Int = 12,
    val weekday: String = "monday",
) {
    /**
     * A target's type. [label] keeps the English default for callers that have not localized
     * yet; composables resolve [labelRes] instead. [explanation] stays English until the
     * automation editor screen localizes (it owns those longer sentences).
     */
    enum class Type(val label: String, @StringRes val labelRes: Int, val explanation: String) {
        FIXED("Fixed amount", R.string.target_fixed_label, "Add a set amount every month, week, day, or year."),
        SCHEDULE("Cover schedule", R.string.target_schedule_label, "Save up for a scheduled transaction."),
        BY_DATE("Save by date", R.string.target_by_date_label, "Spread a target amount across the months until a deadline."),
        PERCENTAGE("% of income", R.string.target_percentage_label, "A share of this month's or last month's income."),
        HISTORICAL("From history", R.string.target_history_label, "Use past months: average, a specific month, or a copy."),
        REFILL("Refill to cap", R.string.target_refill_label, "Top the category back up to the balance cap each month."),
        REMAINDER("Whatever is left", R.string.target_remainder_label, "Split any remaining To Budget across these categories."),
        LIMIT("Balance cap", R.string.target_limit_label, "Stop budgeting to this category once the balance reaches a cap."),
        GOAL(
            "Long-term goal",
            R.string.target_goal_label,
            "Set a long-term savings target. This changes the coloring of the balance on the " +
                "budget page to be based on progress towards the target rather than the current " +
                "month funding progress.",
        );

        /** Balance cap and long-term goal are standalone "Options", not automation types. */
        val isOption: Boolean get() = this == LIMIT || this == GOAL

        /** At most one of these is allowed per category, matching upstream `SINGLETON_TYPES`. */
        val isSingleton: Boolean get() = this == LIMIT || this == GOAL || this == REFILL || this == REMAINDER

        /**
         * Types that carry a real priority in `goal_def`. Excludes the two Options (no
         * priority field at all) and [REMAINDER] (`priority` is always JSON `null` upstream -
         * remainder automations are never part of the priority-ordered funding pass, they run
         * once after it in [BudgetTemplatePlanner]).
         */
        val hasPriority: Boolean get() = !isOption && this != REMAINDER
    }

    enum class Period(val jsonValue: String) {
        DAY("day"),
        WEEK("week"),
        MONTH("month"),
        YEAR("year");

        companion object {
            fun fromJson(raw: String?): Period? = entries.firstOrNull { it.jsonValue == raw?.trim()?.lowercase() }
        }
    }

    enum class HistoricalMode { AVERAGE, COPY, WEEKLY_AVERAGE }

    enum class AdjustmentType(val jsonValue: String) { PERCENT("percent"), FIXED("fixed") }

    enum class LimitPeriod(val jsonValue: String) {
        DAILY("daily"),
        WEEKLY("weekly"),
        MONTHLY("monthly");

        companion object {
            fun fromJson(raw: String?): LimitPeriod? = when (raw?.trim()?.lowercase()) {
                "daily" -> DAILY
                "weekly" -> WEEKLY
                "monthly" -> MONTHLY
                else -> null
            }
        }
    }

    fun limitForMonth(month: String): Long {
        val limit = limitAmountCents ?: return 0L
        return scaledLimitForMonth(limit, month, limitPeriod, limitStartDate)
    }

    /** The balance cap amount for [Type.LIMIT] rows, scaled by cadence for this month. */
    fun capForMonth(month: String): Long {
        if (type != Type.LIMIT) return 0L
        return scaledLimitForMonth(amountCents, month, limitPeriod ?: LimitPeriod.MONTHLY, limitStartDate)
    }

    private fun scaledLimitForMonth(
        amount: Long,
        month: String,
        period: LimitPeriod?,
        startDateRaw: String?,
    ): Long = when (period ?: LimitPeriod.MONTHLY) {
        LimitPeriod.DAILY -> {
            val days = runCatching { YearMonth.parse(month).lengthOfMonth().toLong() }.getOrDefault(0L)
            Math.multiplyExact(amount, days)
        }
        LimitPeriod.WEEKLY -> {
            val monthYear = runCatching { YearMonth.parse(month) }.getOrNull() ?: return 0L
            val monthStart = monthYear.atDay(1)
            val nextMonthStart = monthYear.plusMonths(1).atDay(1)
            var date = runCatching { LocalDate.parse(startDateRaw ?: monthStart.toString()) }.getOrNull() ?: monthStart
            while (date.isBefore(monthStart)) date = date.plusWeeks(1)
            var weeks = 0L
            while (date.isBefore(nextMonthStart)) {
                weeks += 1L
                date = date.plusWeeks(1)
            }
            Math.multiplyExact(amount, weeks)
        }
        LimitPeriod.MONTHLY -> amount
    }

    /**
     * This month's contribution for the types the local preview can evaluate exactly.
     * [Type.REFILL] (needs the sibling [Type.LIMIT] amount), [Type.PERCENTAGE]
     * and [Type.REMAINDER] are computed by [BudgetTemplatePlanner] instead, since they need
     * category/document-wide context this single row doesn't have. [Type.SCHEDULE] needs the
     * linked [BudgetScheduleFunding] passed in via [schedules]; it returns 0 without it.
     */
    fun suggestedBudget(
        category: BudgetCategory, month: String, schedules: List<BudgetScheduleFunding> = emptyList(),
        today: LocalDate = LocalDate.now(),
    ): Long = when (type) {
        // upstream `runSimple`: the monthly amount, or (for "up to" only) the cap less last month's balance.
        Type.FIXED -> if (!simple) fixedSuggestedBudget(month)
            else if (amountCents > 0L) amountCents
            else max(0L, limitForMonth(month) - category.carryoverCents)
        Type.BY_DATE -> byDateSuggestedBudget(category, month)
        Type.HISTORICAL -> when (historicalMode) {
            HistoricalMode.AVERAGE -> max(0L, applyAdjustment(averageSpending(category, month)))
            HistoricalMode.WEEKLY_AVERAGE -> weeklyAverageBudget(category, month, today)
            HistoricalMode.COPY -> {
                val selected = runCatching { YearMonth.parse(month) }.getOrNull() ?: return 0L
                val previous = selected.minusMonths(historicalMonths.coerceAtLeast(1).toLong()).toString()
                category.history.firstOrNull { it.month == previous }?.assignedCents ?: 0L
            }
        }
        Type.SCHEDULE -> max(0L, ScheduleTemplateFunding.request(
            targets = listOf(this),
            schedules = schedules,
            category = category,
            month = month,
            balance = category.carryoverCents,
            lastMonthBalance = category.carryoverCents,
            previousMonthGoal = 0L,
        ))
        Type.GOAL, Type.REMAINDER, Type.PERCENTAGE, Type.LIMIT, Type.REFILL -> 0L
    }

    /**
     * "Repeat every N days/weeks/months/years". Days/weeks count qualifying occurrences within
     * the month (matching upstream: "the entire month will be budgeted based on the number of
     * weeks/days in that month"); months/years fire only on cadence-aligned months.
     */
    private fun fixedSuggestedBudget(month: String): Long {
        val selected = runCatching { YearMonth.parse(month) }.getOrNull() ?: return 0L
        val every = everyCount.coerceAtLeast(1)
        return when (period) {
            Period.MONTH -> {
                val start = runCatching { YearMonth.parse((startingDate ?: "$month-01").take(7)) }.getOrNull() ?: selected
                val diff = ChronoUnit.MONTHS.between(start, selected)
                if (diff >= 0 && diff % every == 0L) amountCents else 0L
            }
            Period.YEAR -> {
                val start = runCatching { YearMonth.parse((startingDate ?: "$month-01").take(7)) }.getOrNull() ?: selected
                val diff = ChronoUnit.MONTHS.between(start, selected)
                if (diff >= 0 && diff % (every * 12L) == 0L) amountCents else 0L
            }
            Period.WEEK -> amountCents * countQualifyingDates(selected, every) { it.plusWeeks(1) }
            Period.DAY -> amountCents * countQualifyingDates(selected, every) { it.plusDays(1) }
        }
    }

    /**
     * Upstream `getCategoryAverage` as `runAverage` uses it: the rounded mean of each month's net
     * category total (so refunds count), made positive. The window counts back from the month
     * before [month], or from the month before [currentMonth] for a month at or after it, and
     * stops before the category's first month with activity in the downloaded history.
     */
    internal fun averageSpending(
        category: BudgetCategory,
        month: String,
        currentMonth: YearMonth = YearMonth.now(),
    ): Long {
        val selected = runCatching { YearMonth.parse(month) }.getOrNull() ?: return 0L
        val previous = selected.minusMonths(1)
        val start = if (previous >= currentMonth) currentMonth.minusMonths(1) else previous
        val byMonth = category.history.associateBy { runCatching { YearMonth.parse(it.month) }.getOrNull() }
        val firstActivity = byMonth.filter { (key, value) ->
            key != null && key <= start && (value.spentCents != 0L || value.assignedCents != 0L)
        }.keys.filterNotNull().minOrNull()
        val months = (0 until historicalMonths.coerceIn(1, 24)).map { start.minusMonths(it.toLong()) }
            .takeWhile { firstActivity == null || it >= firstActivity }
            .takeWhile { it in byMonth }
        if (months.isEmpty()) return 0L
        val sum = months.sumOf { byMonth.getValue(it).spentCents }
        // JavaScript Math.round: halves round toward positive infinity.
        val average = kotlin.math.floor(sum.toDouble() / months.size + 0.5).toLong()
        return kotlin.math.abs(average)
    }

    /**
     * Upstream `runAverage` for a weekly average: the average spending per week over the
     * [historicalWeeks] complete weeks before the month, made positive, adjusted per week, then
     * budgeted once for every [weekday] in the month (so five Fridays get five weeks' worth).
     * The weekly average stays unrounded until multiplied, as upstream does.
     */
    internal fun weeklyAverageBudget(category: BudgetCategory, month: String, today: LocalDate): Long {
        val selected = runCatching { YearMonth.parse(month) }.getOrNull() ?: return 0L
        val day = WeeklyAverage.weekdayOf(weekday) ?: return 0L
        var average = WeeklyAverage.averageCents(category.weeklyHistory, selected, historicalWeeks.coerceAtLeast(1), today)
        if (average < 0) average = -average
        average = when (adjustmentType) {
            AdjustmentType.PERCENT -> (1.0 + (adjustmentPercent ?: 0.0) / 100.0) * average
            AdjustmentType.FIXED -> average + (adjustmentAmountCents ?: 0L)
            null -> average
        }
        val total = kotlin.math.floor(average * WeeklyAverage.countWeekday(selected, day) + 0.5).toLong()
        return max(0L, total)
    }

    /** Applies an "increase"/"decrease" [adjustmentType] modifier, matching upstream `runAverage`. */
    internal fun applyAdjustment(amountCents: Long): Long = when (adjustmentType) {
        AdjustmentType.PERCENT -> Math.round(amountCents * (1.0 + (adjustmentPercent ?: 0.0) / 100.0))
        AdjustmentType.FIXED -> amountCents + (adjustmentAmountCents ?: 0L)
        null -> amountCents
    }

    private fun countQualifyingDates(selected: YearMonth, every: Int, advance: (LocalDate) -> LocalDate): Long {
        val start = runCatching { LocalDate.parse(startingDate) }.getOrNull() ?: selected.atDay(1)
        var date = start
        var index = 0L
        while (date.isBefore(selected.atDay(1))) {
            date = advance(date)
            index++
        }
        var count = 0L
        while (!date.isAfter(selected.atEndOfMonth())) {
            if (index % every == 0L) count++
            date = advance(date)
            index++
        }
        return count
    }

    private fun byDateSuggestedBudget(category: BudgetCategory, month: String): Long =
        max(0L, BudgetTemplatePlanner.byDateRequest(listOf(this), category, month))

    /**
     * The repeat period in months for a repeating "Save by date" target, or null when it doesn't
     * repeat (upstream `runBy`: `annual ? (repeat || 1) * 12 : repeat`).
     */
    internal val repeatPeriodMonths: Long?
        get() = when {
            !repeats -> null
            repeatAnnual -> repeatEvery.coerceAtLeast(1) * 12L
            else -> repeatEvery.coerceAtLeast(1).toLong()
        }

    /** Months from [month] to this target, rolled forward by its repeat period while it has passed. */
    internal fun monthsUntilTarget(month: YearMonth): Long? {
        var target = runCatching { YearMonth.parse(targetMonth.orEmpty()) }.getOrNull() ?: return null
        val period = repeatPeriodMonths
        var months = ChronoUnit.MONTHS.between(month, target)
        while (months < 0 && period != null) {
            target = target.plusMonths(period)
            months = ChronoUnit.MONTHS.between(month, target)
        }
        return months
    }

    /** A non-repeating "Save by date" target whose month has passed, which Actual refuses to run. */
    internal fun hasPassedTarget(month: String): Boolean {
        if (type != Type.BY_DATE || repeats) return false
        val current = runCatching { YearMonth.parse(month) }.getOrNull() ?: return false
        return (monthsUntilTarget(current) ?: return false) < 0
    }

    /** JSON accepted by Actual's visual budget-automation editor and engine. */
    fun toGoalDef(): String {
        val row = JSONObject().put("directive", "template")
        if (type.hasPriority) row.put("priority", priority) else row.put("priority", JSONObject.NULL)
        note?.trim()?.takeIf(String::isNotEmpty)?.let { row.put("description", it) }
        when (type) {
            Type.FIXED -> if (simple && period == Period.MONTH && everyCount <= 1 && startingDate == null) {
                row.put("type", "simple").put("monthly", if (amountCents > 0L) units(amountCents) else JSONObject.NULL)
                inlineLimit()?.let { row.put("limit", it) }
            } else {
                row.put("type", "periodic").put("amount", units(amountCents))
                    .put("period", JSONObject().put("period", period.jsonValue).put("amount", everyCount.coerceAtLeast(1)))
                    .put("starting", startingDate)
            }
            Type.BY_DATE -> {
                row.put("type", if (allowEarlySpending) "spend" else "by").put("amount", units(amountCents))
                    .put("month", targetMonth)
                if (allowEarlySpending) row.put("from", spendFromMonth ?: targetMonth)
                if (repeats) row.put("annual", repeatAnnual).put("repeat", repeatEvery.coerceAtLeast(1))
            }
            Type.SCHEDULE -> {
                row.put("type", "schedule")
                scheduleId?.takeIf(String::isNotBlank)?.let { row.put("scheduleId", it) }
                scheduleName?.takeIf(String::isNotBlank)?.let { row.put("name", it) }
                if (scheduleFull) row.put("full", true)
                putAdjustment(row)
            }
            Type.PERCENTAGE -> row.put("type", "percentage").put("percent", percentage)
                .put("category", percentageSource).put("previous", percentagePrevious)
            Type.HISTORICAL -> when (historicalMode) {
                HistoricalMode.AVERAGE -> row.put("type", "average").put("numMonths", historicalMonths.coerceIn(1, 24))
                    .also { putAdjustment(row) }
                HistoricalMode.WEEKLY_AVERAGE -> row.put("type", "weeklyAverage")
                    .put("numWeeks", historicalWeeks.coerceAtLeast(1)).put("weekday", weekday.lowercase())
                    .also { putAdjustment(row) }
                HistoricalMode.COPY -> row.put("type", "copy").put("lookBack", historicalMonths.coerceIn(1, 24))
            }
            Type.REFILL -> row.put("type", "refill")
            Type.REMAINDER -> {
                row.put("type", "remainder").put("weight", weight.coerceAtLeast(1))
                val limit = limitPeriod?.let { period ->
                    val raw = JSONObject().put("amount", units(limitAmountCents ?: 0L)).put("period", period.jsonValue)
                        .put("hold", limitHold)
                    if (period == LimitPeriod.WEEKLY && !limitStartDate.isNullOrBlank()) raw.put("start", limitStartDate)
                    raw
                }
                if (limit != null) row.put("limit", limit)
            }
            Type.LIMIT -> {
                val period = limitPeriod ?: LimitPeriod.MONTHLY
                row.put("type", "limit").put("amount", units(amountCents)).put("hold", limitHold).put("period", period.jsonValue)
                if (period == LimitPeriod.WEEKLY && !limitStartDate.isNullOrBlank()) row.put("start", limitStartDate)
            }
            Type.GOAL -> return JSONArray().put(
                JSONObject().put("directive", "goal").put("type", "goal").put("amount", units(amountCents)).apply {
                    note?.trim()?.takeIf(String::isNotEmpty)?.let { put("description", it) }
                },
            ).toString()
        }
        return JSONArray().put(row).toString()
    }

    /** A simple row's `limit` object, in the shape Actual's grammar produces. */
    private fun inlineLimit(): JSONObject? {
        val period = limitPeriod ?: return null
        val amount = limitAmountCents ?: return null
        return JSONObject().put("amount", units(amount)).put("hold", limitHold).put("period", period.jsonValue)
            .put("start", if (period == LimitPeriod.WEEKLY) limitStartDate ?: JSONObject.NULL else JSONObject.NULL)
    }

    private fun putAdjustment(row: JSONObject) {
        when (adjustmentType) {
            AdjustmentType.PERCENT -> row.put("adjustmentType", "percent").put("adjustment", adjustmentPercent ?: 0.0)
            AdjustmentType.FIXED -> row.put("adjustmentType", "fixed").put("adjustment", units(adjustmentAmountCents ?: 0L))
            null -> Unit
        }
    }

    companion object {
        fun fromGoalDef(
            raw: String?,
            source: String?,
            percentageSources: Set<String> = setOf("available funds"),
        ): BudgetTarget? {
            if (raw.isNullOrBlank() || (source != "ui" && source != "notes")) return null
            val array = runCatching { JSONArray(raw) }.getOrNull() ?: return null
            val row = array.takeIf { it.length() == 1 }?.getJSONObject(0) ?: return null
            fun cents() = amountToCents(row.optDouble("amount", 0.0))
            val priority = row.optInt("priority", 1)
            val note = row.optString("description").ifBlank { null }
            return when (row.optString("type")) {
                "periodic" -> {
                    val periodObj = row.optJSONObject("period")
                    val parsedPeriod = Period.fromJson(periodObj?.optString("period")) ?: Period.MONTH
                    BudgetTarget(
                        Type.FIXED, cents(),
                        startingDate = row.optString("starting").ifBlank { null },
                        priority = priority, note = note,
                        period = parsedPeriod, everyCount = periodObj?.optInt("amount", 1)?.coerceAtLeast(1) ?: 1,
                    )
                }
                "simple" -> row.takeIf { it.optString("directive") == "template" }?.let {
                    val monthly = if (!it.has("monthly") || it.isNull("monthly")) null
                        else it.optDouble("monthly", Double.NaN).takeIf(Double::isFinite)
                    if (it.has("monthly") && !it.isNull("monthly") && monthly == null) return null
                    val limit = if (!it.has("limit") || it.isNull("limit")) null else it.optJSONObject("limit") ?: return null
                    val limitPeriod = limit?.let { l -> LimitPeriod.fromJson(l.optString("period")) ?: return null }
                    val limitCents = limit?.let { l ->
                        l.optDouble("amount", Double.NaN).takeIf(Double::isFinite)?.let(::amountToCents) ?: return null
                    }
                    val limitStart = limit?.takeUnless { l -> l.isNull("start") }?.optString("start")?.ifBlank { null }
                    if (limitPeriod == LimitPeriod.WEEKLY && limitStart?.let { d -> runCatching { LocalDate.parse(d) }.isSuccess } != true) {
                        return null
                    }
                    val monthlyCents = monthly?.let(::amountToCents) ?: 0L
                    if (monthlyCents <= 0L && limitCents == null) return null
                    BudgetTarget(
                        Type.FIXED, monthlyCents, priority = priority, note = note, simple = true,
                        limitPeriod = limitPeriod, limitAmountCents = limitCents,
                        limitStartDate = limitStart.takeIf { limitPeriod == LimitPeriod.WEEKLY },
                        limitHold = limit?.optBoolean("hold", false) == true,
                    )
                }
                "by", "spend" -> {
                    val isSpend = row.optString("type") == "spend"
                    val hasRepeat = row.has("annual") || row.has("repeat")
                    BudgetTarget(
                        Type.BY_DATE, cents(), row.optString("month").ifBlank { null },
                        priority = priority, note = note,
                        allowEarlySpending = isSpend,
                        spendFromMonth = if (isSpend) row.optString("from").ifBlank { null } else null,
                        repeats = hasRepeat,
                        repeatAnnual = row.optBoolean("annual", false),
                        repeatEvery = row.optInt("repeat", 1).coerceAtLeast(1),
                    )
                }
                "schedule" -> row.takeIf {
                    it.optString("directive") == "template" &&
                        (it.optString("scheduleId").isNotBlank() || it.optString("name").isNotBlank())
                }?.let {
                    val (adjType, adjPercent, adjCents) = parseAdjustment(it)
                    BudgetTarget(
                        Type.SCHEDULE, priority = priority, note = note,
                        scheduleId = it.optString("scheduleId").ifBlank { null },
                        scheduleName = it.optString("name").ifBlank { null },
                        scheduleFull = it.optBoolean("full", false),
                        adjustmentType = adjType, adjustmentPercent = adjPercent, adjustmentAmountCents = adjCents,
                    )
                }
                "average" -> {
                    val (adjType, adjPercent, adjCents) = parseAdjustment(row)
                    BudgetTarget(
                        Type.HISTORICAL, priority = priority, note = note,
                        historicalMode = HistoricalMode.AVERAGE, historicalMonths = row.optInt("numMonths", 3),
                        adjustmentType = adjType, adjustmentPercent = adjPercent, adjustmentAmountCents = adjCents,
                    )
                }
                "weeklyAverage" -> row.takeIf {
                    it.optString("directive") == "template" && it.optInt("numWeeks", 0) >= 1 &&
                        WeeklyAverage.weekdayOf(it.optString("weekday")) != null
                }?.let {
                    val (adjType, adjPercent, adjCents) = parseAdjustment(it)
                    BudgetTarget(
                        Type.HISTORICAL, priority = priority, note = note,
                        historicalMode = HistoricalMode.WEEKLY_AVERAGE,
                        historicalWeeks = it.getInt("numWeeks"), weekday = it.getString("weekday").trim().lowercase(),
                        adjustmentType = adjType, adjustmentPercent = adjPercent, adjustmentAmountCents = adjCents,
                    )
                }
                "copy" -> row.takeIf { it.optString("directive") == "template" }?.let {
                    BudgetTarget(
                        Type.HISTORICAL, priority = priority, note = note,
                        historicalMode = HistoricalMode.COPY, historicalMonths = it.optInt("lookBack", 1),
                    )
                }
                "percentage" -> row.takeIf {
                    it.optString("directive") == "template" &&
                        it.optString("category").isNotBlank() &&
                        it.optString("category").lowercase() in percentageSources.map(String::lowercase).toSet() &&
                        it.optInt("percent", 0) in 1..100
                }?.let {
                    BudgetTarget(
                        Type.PERCENTAGE, priority = priority, note = note,
                        percentage = it.optInt("percent"),
                        percentageSource = it.optString("category"),
                        percentagePrevious = it.optBoolean("previous", false),
                    )
                }
                "refill" -> row.takeIf { it.optString("directive") == "template" }
                    ?.let { BudgetTarget(Type.REFILL, priority = priority, note = note) }
                "remainder" -> row.takeIf {
                    it.optString("directive") == "template" && it.isNull("priority") && it.optInt("weight", 0) > 0
                }?.let {
                    val limit = it.optJSONObject("limit")
                    val parsedLimitPeriod = limit?.optString("period")?.let(LimitPeriod::fromJson)
                    val parsedLimitCents = limit?.takeIf { l -> l.has("amount") }?.let { l ->
                        val amount = l.optDouble("amount", Double.NaN)
                        amount.takeIf(Double::isFinite)?.let(::amountToCents)?.takeIf { it > 0 }
                    }
                    val validLimit = limit == null || (
                        parsedLimitPeriod != null && parsedLimitCents != null &&
                            (parsedLimitPeriod != LimitPeriod.WEEKLY ||
                                !limit.optString("start").isNullOrBlank() &&
                                runCatching { LocalDate.parse(limit.optString("start")) }.isSuccess)
                        )
                    if (!validLimit) null else BudgetTarget(
                        Type.REMAINDER, weight = it.getInt("weight"), note = note,
                        limitPeriod = parsedLimitPeriod,
                        limitAmountCents = parsedLimitCents,
                        limitStartDate = limit?.optString("start")?.ifBlank { null },
                        limitHold = limit?.optBoolean("hold", false) == true,
                    )
                }
                "limit" -> row.takeIf {
                    val period = LimitPeriod.fromJson(it.optString("period"))
                    val start = it.optString("start").ifBlank { null }
                    it.optString("directive") == "template" && it.isNull("priority") &&
                        period != null && cents() > 0L &&
                        (period != LimitPeriod.WEEKLY || start?.let { rawStart ->
                            runCatching { LocalDate.parse(rawStart) }.isSuccess
                        } == true) &&
                        (period == LimitPeriod.WEEKLY || start == null)
                }?.let {
                    val period = requireNotNull(LimitPeriod.fromJson(it.optString("period")))
                    BudgetTarget(
                        Type.LIMIT, cents(), note = note,
                        limitPeriod = period,
                        limitStartDate = it.optString("start").ifBlank { null },
                        limitHold = it.optBoolean("hold", false),
                    )
                }
                "goal" -> row.takeIf { it.optString("directive") == "goal" }
                    ?.let { BudgetTarget(Type.GOAL, cents(), note = note) }
                else -> null
            }
        }

        private fun units(cents: Long): Any = if (cents % 100L == 0L) cents / 100L else cents / 100.0

        /**
         * A `goal_def` amount in currency units (e.g. `19.99`) as integer cents, rounded like
         * loot-core's `amountToInteger` (`Math.round(amount * 100)`, halves toward positive
         * infinity). Truncating instead loses a cent on ordinary amounts: `19.99 * 100` is
         * `1998.9999999999998`.
         */
        internal fun amountToCents(amount: Double): Long = Math.round(amount * 100.0)

        /** Parses an "increase"/"decrease" [AdjustmentType] modifier, matching upstream `modifiers`. */
        private fun parseAdjustment(row: JSONObject): Triple<AdjustmentType?, Double?, Long?> {
            val type = when (row.optString("adjustmentType")) {
                "percent" -> AdjustmentType.PERCENT
                "fixed" -> AdjustmentType.FIXED
                else -> null
            }
            if (type == null || !row.has("adjustment")) return Triple(null, null, null)
            val value = row.optDouble("adjustment", Double.NaN)
            if (!value.isFinite()) return Triple(null, null, null)
            return when (type) {
                AdjustmentType.PERCENT -> Triple(type, value, null)
                AdjustmentType.FIXED -> Triple(type, null, amountToCents(value))
            }
        }
    }
}

data class BudgetTemplateChange(
    val groupName: String,
    val categoryId: String,
    val categoryName: String,
    val currentCents: Long,
    val proposedCents: Long,
)

data class BudgetGoalChange(
    val groupName: String,
    val categoryId: String,
    val categoryName: String,
    val currentCents: Long?,
    val proposedCents: Long?,
    /** Whether the goal is a `#goal` long-term goal (`long_goal` 1). */
    val longGoal: Boolean = false,
)

data class BudgetTemplatePreview(
    val month: String,
    val changes: List<BudgetTemplateChange>,
    val unchangedCount: Int,
    val unsupportedCategories: List<String>,
    val limitedCategories: List<String> = emptyList(),
    val cappedCategories: List<String> = emptyList(),
    val skippedExistingCount: Int = 0,
    val overwriteExisting: Boolean = false,
    val goalChanges: List<BudgetGoalChange> = emptyList(),
    /** Categories left out because a loan's target is skipped for this month ("Group · Category"). */
    val snoozedCategories: List<String> = emptyList(),
    /** Categories left alone because every target is a passed one-off date ("Group · Category"). */
    val passedTargetCategories: List<String> = emptyList(),
) {
    val netBudgetChangeCents: Long = changes.sumOf { it.proposedCents - it.currentCents }
}

/** Preview-first planner for the UI-managed target types Actua can evaluate exactly. */
object BudgetTemplatePlanner {
    fun preview(
        groups: List<BudgetGroup>,
        month: String,
        availableBudgetCents: Long = Long.MAX_VALUE,
        overwriteExisting: Boolean = false,
        schedules: List<BudgetScheduleFunding> = emptyList(),
        /** The budget's synced `hideFraction` preference (not the local display setting). */
        hideFraction: Boolean = false,
        /** Categories a loan snoozed for [month]: their templates are passed over, as YNAB's skip a payment. */
        snoozedCategoryIds: Set<String> = emptySet(),
    ): BudgetTemplatePreview {
        // Upstream (#9462) sets a passed one-off target aside instead of failing the run: the other
        // targets still run, and a category with nothing else is left as it is.
        val passedOnly = mutableListOf<String>()
        val live = groups.map { group ->
            group.copy(categories = group.categories.mapNotNull { category ->
                val all = category.automations.ifEmpty { category.target?.let(::listOf).orEmpty() }
                val passed = all.filter { it.hasPassedTarget(month) }
                when {
                    passed.isEmpty() -> category
                    passed.size == all.size -> {
                        if (!group.isIncome && !group.hidden && !category.isIncome && !category.hidden &&
                            category.id !in snoozedCategoryIds
                        ) passedOnly += "${group.name} · ${category.name}"
                        null
                    }
                    else -> {
                        val rest = all.filterNot { it in passed }
                        category.copy(automations = rest, target = category.target?.takeUnless { it in passed })
                    }
                }
            })
        }
        return planPreview(
            live, month, availableBudgetCents, overwriteExisting, schedules, hideFraction, snoozedCategoryIds,
        ).copy(passedTargetCategories = passedOnly.distinct())
    }

    private fun planPreview(
        groups: List<BudgetGroup>,
        month: String,
        availableBudgetCents: Long,
        overwriteExisting: Boolean,
        schedules: List<BudgetScheduleFunding>,
        hideFraction: Boolean,
        snoozedCategoryIds: Set<String>,
    ): BudgetTemplatePreview {
        val snoozed = groups.filterNot { it.isIncome || it.hidden }.flatMap { group ->
            group.categories.filter { category ->
                category.id in snoozedCategoryIds && !category.isIncome && !category.hidden &&
                    (category.automations.isNotEmpty() || category.target != null)
            }.map { "${group.name} · ${it.name}" }
        }
        val changes = mutableListOf<BudgetTemplateChange>()
        val unsupported = mutableListOf<String>()
        val limited = mutableListOf<String>()
        val capped = mutableListOf<String>()
        val goalChanges = mutableListOf<BudgetGoalChange>()
        var unchanged = 0
        var skippedExisting = 0
        val supported = groups.filterNot { it.isIncome || it.hidden }.flatMap { group ->
            group.categories.filterNot { it.isIncome || it.hidden || it.id in snoozedCategoryIds }.map { group to it }
        }
        val scheduleNames = schedules.flatMap { it.referenceNames }.toSet()
        val percentageSources = groups.filter { it.isIncome }.flatMap { it.categories }.flatMap { category ->
            listOfNotNull(category.id, category.name).map { it to category.balanceCents.coerceAtLeast(0L) }
        }.toMap() + ("all income" to groups.filter { it.isIncome }.flatMap { it.categories }
            .sumOf { it.balanceCents.coerceAtLeast(0L) })
        // Last month's income (`sum-amount`/`total-income` of the previous month's sheet).
        val previousMonth = runCatching { YearMonth.parse(month).minusMonths(1).toString() }.getOrNull()
        val previousIncome = groups.filter { it.isIncome }.flatMap { it.categories }.associateWith { category ->
            category.history.firstOrNull { it.month == previousMonth }?.spentCents ?: 0L
        }
        val previousPercentageSources = previousIncome.flatMap { (category, income) ->
            listOfNotNull(category.id, category.name).map { it to income }
        }.toMap() + ("all income" to previousIncome.values.sum())
        val eligible = supported.filter { (_, category) ->
            val targets = category.automations.ifEmpty { category.target?.let(::listOf).orEmpty() }
            val hasTargets = targets.isNotEmpty()
            val unresolvedSchedule = targets.any {
                it.type == BudgetTarget.Type.SCHEDULE &&
                    ((it.scheduleId ?: it.scheduleName).orEmpty() !in scheduleNames ||
                        schedules.none { schedule ->
                            targetReference(it) in schedule.referenceNames &&
                                (schedule.categoryId == null || schedule.categoryId == category.id)
                        })
            }
            val canRun = category.automationsEvaluable && hasTargets && !unresolvedSchedule &&
                targets.none { it.hasPassedTarget(month) }
            if (canRun && !overwriteExisting && category.assignedCents != 0L) skippedExisting++
            canRun && (overwriteExisting || category.assignedCents == 0L)
        }
        eligible.forEach { (group, category) ->
            if (remainderLimit(category) != null || capTarget(category) != null || simpleLimit(category) != null) {
                capped += "${group.name} · ${category.name}"
            }
        }
        val proposed = mutableMapOf<BudgetCategory, Long>()
        var available = if (availableBudgetCents == Long.MAX_VALUE) Long.MAX_VALUE else
            availableBudgetCents + if (overwriteExisting) eligible.sumOf { it.second.assignedCents } else 0L
        val releasedByLimit = eligible.sumOf { (_, category) ->
            val cap = effectiveCap(category, month) ?: return@sumOf 0L
            val excess = max(0L, category.carryoverCents - cap)
            if (excess > 0L && releasesExcess(category)) excess else 0L
        }
        if (available != Long.MAX_VALUE) available += releasedByLimit
        // Actual's goal cell is the category's full requested amount (`fullAmount`): what each
        // priority asked for after the cap, before the available-funds clamp. A cap already met
        // starts it at the released excess (or 0 when the cap holds); a category whose templates
        // never ran at a priority leaves it null.
        val fullRequested = mutableMapOf<BudgetCategory, Long>()
        eligible.forEach { (_, category) ->
            val cap = effectiveCap(category, month) ?: return@forEach
            val excess = max(0L, category.carryoverCents - cap)
            if (excess > 0L && releasesExcess(category)) proposed[category] = -excess
            if (category.carryoverCents >= cap) fullRequested[category] = if (releasesExcess(category)) -excess else 0L
        }
        val priorities = eligible.flatMap {
            it.second.automations.ifEmpty { listOfNotNull(it.second.target) }
        }.filterNot { it.type == BudgetTarget.Type.REMAINDER || it.type.isOption }
            .map(BudgetTarget::priority).distinct().sorted()

        for (priority in priorities) {
            val priorityAvailableStart = available
            for ((group, category) in eligible) {
                val targets = category.automations.ifEmpty { category.target?.let(::listOf).orEmpty() }
                if (targets.isEmpty()) continue
                val capLimit = effectiveCap(category, month)
                if (capLimit != null && category.carryoverCents >= capLimit) continue
                val atPriority = targets.filter { it.priority == priority && !it.type.isOption }
                if (atPriority.isEmpty()) continue
                val before = proposed[category] ?: 0L
                val requested = requestedAtPriority(
                    atPriority, category, month, priorityAvailableStart, schedules, percentageSources,
                    previousPercentageSources,
                )
                val refillCap = if (targets.any { it.type == BudgetTarget.Type.REFILL }) {
                    capTarget(category)?.capForMonth(month)
                } else null
                val cap = listOfNotNull(refillCap, capLimit).minOrNull()
                val cappedExact = cap?.let { minOf(requested, max(0L, it - category.carryoverCents - before)) } ?: requested
                // Actual rounds each priority's amount to whole units after the limit check.
                val capped = if (hideFraction) removeFraction(cappedExact) else cappedExact
                val allocated = if (available == Long.MAX_VALUE || priority <= 0) capped else
                    minOf(capped, max(0L, available))
                if (atPriority.any { it.type != BudgetTarget.Type.REMAINDER }) {
                    fullRequested[category] = (fullRequested[category] ?: 0L) + capped
                }
                if (allocated < capped) limited += "${group.name} · ${category.name}"
                proposed[category] = before + allocated
                if (available != Long.MAX_VALUE) available -= allocated
            }
        }
        distributeRemainder(eligible, proposed, available, month, hideFraction)
        for ((group, category) in supported) {
            val targets = category.automations.ifEmpty { category.target?.let(::listOf).orEmpty() }
            val unresolvedSchedule = targets.any {
                it.type == BudgetTarget.Type.SCHEDULE &&
                    schedules.none { schedule ->
                        targetReference(it) in schedule.referenceNames && schedule.active &&
                            (schedule.categoryId == null || schedule.categoryId == category.id)
                    }
            }
            // Actual refuses a passed, non-repeating target ("Target month has passed").
            if (!category.automationsEvaluable || unresolvedSchedule || targets.any { it.hasPassedTarget(month) }) {
                unsupported += "${group.name} · ${category.name}"
                continue
            }
            // Actual writes `#goal` as a long goal, otherwise the full requested amount with
            // long_goal null, and clears the goal of a category without templates
            // (goal-template.ts processTemplate/computeTemplates, category-template-context.ts runGoal).
            val goalTarget = targets.firstOrNull { it.type == BudgetTarget.Type.GOAL }
            val goal = goalTarget?.amountCents ?: fullRequested[category]
            val longGoal = goalTarget != null
            val goalChanged = goal != category.goalCents || longGoal != category.longGoal
            if (goalChanged && (targets.isEmpty() || overwriteExisting || category.assignedCents == 0L)) {
                val id = category.id
                if (id == null) unsupported += "${group.name} · ${category.name}"
                else goalChanges += BudgetGoalChange(group.name, id, category.name, category.goalCents, goal, longGoal)
            }
            if (targets.isEmpty()) continue
            if (!overwriteExisting && category.assignedCents != 0L) continue
            val hasFundingTarget = targets.any { it.type != BudgetTarget.Type.LIMIT && it.type != BudgetTarget.Type.GOAL }
            val amount = proposed[category] ?: if (!hasFundingTarget && capTarget(category) != null) {
                category.assignedCents
            } else 0L
            if (amount == category.assignedCents) {
                    unchanged++
                } else {
                    val id = category.id
                    if (id == null) unsupported += "${group.name} · ${category.name}"
                    else changes += BudgetTemplateChange(
                        group.name, id, category.name, category.assignedCents, amount,
                    )
                }
        }
        return BudgetTemplatePreview(
            month = month,
            changes = changes,
            unchangedCount = unchanged,
            unsupportedCategories = unsupported.distinct(),
            limitedCategories = limited.distinct(),
            cappedCategories = capped.distinct(),
            skippedExistingCount = skippedExisting,
            overwriteExisting = overwriteExisting,
            goalChanges = goalChanges,
            snoozedCategories = snoozed,
        )
    }

    /**
     * What the automations would budget for [category] in [month] on their own, ignoring what is
     * already assigned and available funds, or null when it has none (or none Actua can evaluate).
     * The same dry run the automations editor's estimate uses; it writes nothing.
     */
    fun monthlyTarget(
        group: BudgetGroup, category: BudgetCategory, month: String,
        schedules: List<BudgetScheduleFunding> = emptyList(), hideFraction: Boolean = false,
    ): Long? {
        if (category.isIncome || (category.automations.isEmpty() && category.target == null)) return null
        if (!category.automationsEvaluable) return null
        val preview = preview(
            listOf(group.copy(categories = listOf(category))), month,
            overwriteExisting = true, schedules = schedules, hideFraction = hideFraction,
        )
        // An unchanged category is absent from the changes: it already holds exactly its target.
        val amount = preview.changes.firstOrNull { it.categoryId == category.id }?.proposedCents
            ?: category.assignedCents.takeIf { preview.unchangedCount > 0 }
        return amount?.takeIf { it > 0 }
    }

    private fun distributeRemainder(
        eligible: List<Pair<BudgetGroup, BudgetCategory>>,
        proposed: MutableMap<BudgetCategory, Long>,
        startingAvailable: Long,
        month: String,
        hideFraction: Boolean = false,
    ): Long {
        var available = startingAvailable
        if (available == Long.MAX_VALUE || available <= 0L) return available
        while (available > 0L) {
            val active = eligible.mapNotNull { (_, category) ->
                val targets = category.automations.ifEmpty { category.target?.let(::listOf).orEmpty() }
                val remainderTargets = targets.filter { it.type == BudgetTarget.Type.REMAINDER }
                val weight = remainderTargets.sumOf { it.weight.toLong() }
                if (weight <= 0L) return@mapNotNull null
                val before = proposed[category] ?: 0L
                val caps = buildList<Long> {
                    remainderTargets.firstOrNull()?.takeIf { it.limitAmountCents != null }
                        ?.let { add(it.limitForMonth(month)) }
                    capTarget(category)?.let { add(it.capForMonth(month)) }
                }
                val cap = caps.minOrNull()?.let { maxLimit ->
                    val remaining = max(0L, maxLimit - category.carryoverCents - before)
                    if (remaining <= 0L) 0L else remaining
                }
                if (cap != null && cap <= 0L) return@mapNotNull null
                Triple(category, weight, cap)
            }
            if (active.isEmpty()) break
            val totalWeight = active.sumOf { it.second }
            val beforePass = available
            val allocations = if (hideFraction) {
                // upstream `runRemainder`: whole units, and the last whole unit goes to the category
                // that would leave 1.00 or less behind.
                var left = available
                active.map { (category, weight, cap) ->
                    var share = removeFraction(Math.round(available.toDouble() * weight / totalWeight))
                    if (share > left || left - share <= 100L) share = left
                    share = minOf(share, cap ?: Long.MAX_VALUE)
                    left -= share
                    category to share
                }
            } else active.map { (category, weight, cap) ->
                val base = (available * weight) / totalWeight
                category to minOf(base, cap ?: Long.MAX_VALUE)
            }
            allocations.forEach { (category, allocated) ->
                if (allocated > 0L) {
                    proposed[category] = (proposed[category] ?: 0L) + allocated
                    available -= allocated
                }
            }
            if (available > 0L && !hideFraction) {
                active.asReversed().forEach { (category, _, cap) ->
                    if (available <= 0L) return@forEach
                    val before = proposed[category] ?: 0L
                    val hasCapacity = cap == null || category.carryoverCents + before < cap
                    if (hasCapacity) {
                        proposed[category] = before + 1L
                        available--
                    }
                }
            }
            if (available == beforePass) break
        }
        return available
    }

    /** Upstream `removeFraction`: rounds cents to whole units like JavaScript `Math.round`. */
    internal fun removeFraction(amountCents: Long): Long =
        kotlin.math.floor(amountCents / 100.0 + 0.5).toLong() * 100L

    private fun remainderLimit(category: BudgetCategory): BudgetTarget? =
        category.automations.ifEmpty { category.target?.let(::listOf).orEmpty() }
            .firstOrNull { it.type == BudgetTarget.Type.REMAINDER && it.limitAmountCents != null }

    /** A simple template's inline "up to" cap (upstream `checkLimit` reads `template.limit`). */
    private fun simpleLimit(category: BudgetCategory): BudgetTarget? =
        category.automations.ifEmpty { category.target?.let(::listOf).orEmpty() }
            .firstOrNull { it.type == BudgetTarget.Type.FIXED && it.simple && it.limitAmountCents != null }

    private fun releasesExcess(category: BudgetCategory): Boolean =
        listOfNotNull(capTarget(category), remainderLimit(category), simpleLimit(category)).any { !it.limitHold }

    private fun capTarget(category: BudgetCategory): BudgetTarget? =
        category.automations.ifEmpty { category.target?.let(::listOf).orEmpty() }
            .firstOrNull { it.type == BudgetTarget.Type.LIMIT }

    private fun effectiveCap(category: BudgetCategory, month: String): Long? = listOfNotNull(
        remainderLimit(category)?.limitForMonth(month),
        simpleLimit(category)?.limitForMonth(month),
        capTarget(category)?.capForMonth(month),
    ).minOrNull()

    private fun requestedAtPriority(
        targets: List<BudgetTarget>,
        category: BudgetCategory,
        month: String,
        availableAtPriorityStart: Long,
        schedules: List<BudgetScheduleFunding>,
        percentageSources: Map<String, Long>,
        previousPercentageSources: Map<String, Long>,
    ): Long {
        val by = targets.filter { it.type == BudgetTarget.Type.BY_DATE }
        val ordinary = targets.filterNot {
            it.type == BudgetTarget.Type.BY_DATE || it.type == BudgetTarget.Type.REFILL ||
            it.type.isOption || it.type == BudgetTarget.Type.REMAINDER ||
            it.type == BudgetTarget.Type.PERCENTAGE || it.type == BudgetTarget.Type.SCHEDULE
        }
            .sumOf { it.suggestedBudget(category, month) }
        val schedule = scheduleRequest(targets, category, month, schedules)
        val percentage = targets.filter { it.type == BudgetTarget.Type.PERCENTAGE }
            .sumOf { target ->
            if (target.percentagePrevious && !target.percentageSource.equals("available funds", ignoreCase = true)) {
                // upstream `runPercentage` with `previous`: last month's income, rounded then floored at 0.
                val income = previousPercentageSources.entries.firstOrNull {
                    it.key.equals(target.percentageSource, ignoreCase = true)
                }?.value ?: 0L
                return@sumOf max(0L, Math.round(income.toDouble() * target.percentage / 100.0))
            }
            val source = if (target.percentageSource.equals("available funds", ignoreCase = true)) {
                availableAtPriorityStart
            } else {
                percentageSources.entries.firstOrNull {
                    it.key.equals(target.percentageSource, ignoreCase = true)
                }?.value ?: 0L
            }
            if (source == Long.MAX_VALUE) 0L
            else Math.round(max(0L, source).toDouble() * target.percentage / 100.0)
            }
        val byAmount = if (by.isEmpty()) 0L else byDateRequest(by, category, month)
        val refill = targets.firstOrNull { it.type == BudgetTarget.Type.REFILL }
            ?.let { capTarget(category)?.capForMonth(month) }
            ?.let { max(0L, it - category.carryoverCents) } ?: 0L
        return max(0L, ordinary + byAmount + refill + percentage + schedule)
    }

    /**
     * Upstream runs a priority's schedule templates together when it reaches the first one, with
     * the balance so far: last month's balance plus what the templates before it requested.
     */
    internal fun scheduleRequest(
        targets: List<BudgetTarget>,
        category: BudgetCategory,
        month: String,
        schedules: List<BudgetScheduleFunding>,
    ): Long {
        val first = targets.indexOfFirst { it.type == BudgetTarget.Type.SCHEDULE }
        if (first < 0) return 0L
        val earlier = targets.take(first).filter {
            it.type == BudgetTarget.Type.FIXED || it.type == BudgetTarget.Type.HISTORICAL
        }.sumOf { it.suggestedBudget(category, month) }
        val previous = runCatching { YearMonth.parse(month).minusMonths(1).toString() }.getOrNull()
        val previousGoal = category.history.firstOrNull { it.month == previous }?.goalCents ?: 0L
        return ScheduleTemplateFunding.request(
            targets = targets,
            schedules = schedules,
            category = category,
            month = month,
            balance = category.carryoverCents + earlier,
            lastMonthBalance = category.carryoverCents,
            previousMonthGoal = previousGoal,
        )
    }

    private fun targetReference(target: BudgetTarget): String =
        target.scheduleId?.takeIf(String::isNotBlank)
            ?: target.scheduleName?.trim().orEmpty()

    /**
     * The full balance a category is working toward, independent of how much of it is
     * budgeted this month. An explicit long-term goal wins when present; otherwise a
     * "Save by date" or "Cover schedule" template contributes its whole target amount, so
     * progress reflects completion of the goal rather than this month's installment.
     */
    internal fun targetBalanceGoal(
        targets: List<BudgetTarget>,
        category: BudgetCategory,
        schedules: List<BudgetScheduleFunding>,
    ): Long? {
        targets.firstOrNull { it.type == BudgetTarget.Type.GOAL }?.let { return it.amountCents }
        val byDate = targets.filter { it.type == BudgetTarget.Type.BY_DATE }.sumOf { it.amountCents }
        val schedule = targets.filter { it.type == BudgetTarget.Type.SCHEDULE }.sumOf { target ->
            schedules.firstOrNull {
                targetReference(target) in it.referenceNames &&
                    (it.categoryId == null || it.categoryId == category.id)
            }?.amountCents ?: 0L
        }
        val total = byDate + schedule
        return total.takeIf { it > 0L }
    }

    /**
     * Upstream `runBy` for sibling `by` templates: passed repeating targets roll forward by their
     * period; templates due after the shortest window are interpolated back into it; carryover
     * is deducted once.
     */
    internal fun byDateRequest(targets: List<BudgetTarget>, category: BudgetCategory, month: String): Long {
        val current = runCatching { YearMonth.parse(month) }.getOrNull() ?: return 0L
        val months = targets.map { it.monthsUntilTarget(current) ?: 0L }
        val shortest = months.minOrNull() ?: 0L
        // A passed, non-repeating target: Actual refuses to run it (see hasPassedTarget).
        if (shortest < 0L) return 0L
        val needed = targets.zip(months).sumOf { (target, targetMonths) ->
            val period = target.repeatPeriodMonths
            when {
                targetMonths > shortest && period != null ->
                    Math.round(target.amountCents.toDouble() / period * (period - targetMonths + shortest))
                targetMonths > shortest ->
                    Math.round(target.amountCents.toDouble() / (targetMonths + 1L) * (shortest + 1L))
                else -> target.amountCents
            }
        }
        // Money already set aside beyond the targets stays in the category (upstream `runBy`, #9462).
        return max(0L, Math.round((needed - category.carryoverCents).toDouble() / (shortest + 1L)))
    }
}
