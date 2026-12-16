package com.azimulkabir.actua.data.reports

import com.azimulkabir.actua.data.budget.model.ActualTransaction
import com.azimulkabir.actua.data.home.HomeSummaryPeriod
import com.azimulkabir.actua.data.home.MonthStartRule
import com.azimulkabir.actua.data.rules.RuleContext
import com.azimulkabir.actua.data.schedules.DayDate
import com.azimulkabir.actua.model.ReportRange
import com.azimulkabir.actua.model.ReportWidget
import com.azimulkabir.actua.model.ReportWidgetKind
import com.azimulkabir.actua.model.SankeyLayer
import com.azimulkabir.actua.model.SankeyNodeRole
import java.time.LocalDate

/** Native view of Actual Budget Tweaks' Income Breakdown Text widget. */
internal object IncomeBreakdown {
    const val SOURCE_TYPE = "income-breakdown"
    const val TITLE = "Income Breakdown"
    const val MARKER = "placeholder — extension will render here"

    fun compute(
        id: String,
        name: String,
        transactions: List<ActualTransaction>,
        context: RuleContext,
        incomeCategoryIds: Set<String>,
        today: LocalDate,
        monthStart: MonthStartRule,
        range: ReportRange?,
    ): ReportWidget {
        val current = HomeSummaryPeriod.containing(today, monthStart)
        val previousYear = today.minusYears(1)
        val (start, end) = when (range) {
            ReportRange.LAST_MONTH -> current.shiftedByMonths(monthStart, -1).let { it.start to it.endInclusive }
            ReportRange.YEAR_TO_DATE -> today.withDayOfYear(1) to today.withDayOfMonth(today.lengthOfMonth())
            ReportRange.LAST_YEAR -> previousYear.withDayOfYear(1) to previousYear.withMonth(12).withDayOfMonth(31)
            ReportRange.PRIOR_YEAR_TO_DATE -> previousYear.withDayOfYear(1) to previousYear
            ReportRange.ALL_TIME -> LocalDate.of(2000, 1, 1) to today
            else -> current.shiftedByMonths(monthStart, 1L - (range?.months ?: 1)).start to current.endInclusive
        }

        val dates = DayDate.from(start).yyyymmdd..DayDate.from(end).yyyymmdd
        val incomeByPayee = linkedMapOf<String, Long>()
        val incomeCategoriesByPayee = mutableMapOf<String, MutableSet<String>>()
        val expenseByCategory = linkedMapOf<String, Long>()
        for (transaction in transactions) {
            if (transaction.tombstone || transaction.isParent || transaction.date !in dates) continue
            val category = transaction.categoryId?.takeIf(context.categoryNames::containsKey) ?: continue
            if (category in incomeCategoryIds) {
                val payee = transaction.payeeId ?: continue
                incomeByPayee[payee] = (incomeByPayee[payee] ?: 0L) + transaction.amountCents
                incomeCategoriesByPayee.getOrPut(payee) { linkedSetOf() }.add(category)
            } else if (category in context.categoryGroupIds) {
                expenseByCategory[category] = (expenseByCategory[category] ?: 0L) + transaction.amountCents
            }
        }

        val graph = SankeyGraph()
        val income = graph.addNode("income", SankeyLayer.BUDGET, "Income", SankeyNodeRole.POOL)
        var totalIncome = 0L
        var totalExpense = 0L
        for ((payee, cents) in incomeByPayee) {
            if (cents <= 0L) continue
            val node = graph.addNode("payee-$payee", SankeyLayer.PAYEE, context.payeeNames[payee].orEmpty().ifBlank { "Unknown" })
            node.tag(payeeId = payee)
            node.categoryIds.addAll(incomeCategoriesByPayee.getValue(payee))
            graph.link(node.key, income.key, cents)
            totalIncome += cents
        }
        for ((category, cents) in expenseByCategory) {
            if (cents == 0L) continue
            val name = context.categoryNames.getValue(category)
            if (cents > 0L) {
                val node = graph.addNode("category-$category", SankeyLayer.PAYEE, name)
                node.tag(categoryId = category)
                graph.link(node.key, income.key, cents)
                totalIncome += cents
            } else {
                val groupId = context.categoryGroupIds.getValue(category)
                val group = graph.addNode("group-$groupId", SankeyLayer.CATEGORY_GROUP, context.categoryGroupNames[groupId] ?: "Unknown group")
                val node = graph.addNode("category-$category", SankeyLayer.CATEGORY, name)
                group.tag(categoryId = category)
                node.tag(categoryId = category)
                graph.link(income.key, group.key, -cents)
                graph.link(group.key, node.key, -cents)
                totalExpense -= cents
            }
        }
        if (totalExpense > totalIncome) {
            val loss = graph.addNode("net-loss", SankeyLayer.PAYEE, "Net loss", SankeyNodeRole.NEGATIVE, isNegative = true)
            graph.link(loss.key, income.key, totalExpense - totalIncome)
        } else if (totalIncome > totalExpense) {
            val gain = graph.addNode("net-gain", SankeyLayer.CATEGORY, "Net gain", SankeyNodeRole.TO_BUDGET)
            graph.link(income.key, gain.key, totalIncome - totalExpense)
        }

        val diagram = buildSankeyDiagram(
            graph, SankeyOptions(topN = Int.MAX_VALUE), SankeyBudgetOrder(),
            dates.first, dates.last, budgeted = false,
        )
        return ReportWidget(
            id, ReportWidgetKind.SANKEY, name, valueCents = totalIncome, comparisonCents = totalExpense,
            subtitle = "$start - $end", sourceType = SOURCE_TYPE, sankey = diagram,
        )
    }
}
