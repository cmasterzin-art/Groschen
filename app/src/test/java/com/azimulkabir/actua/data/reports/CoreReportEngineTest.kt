package com.azimulkabir.actua.data.reports

import com.azimulkabir.actua.data.home.StartDayAdjustment
import com.azimulkabir.actua.data.home.MonthStartRule
import com.azimulkabir.actua.data.budget.model.ActualBudgetMonth
import com.azimulkabir.actua.data.budget.model.ActualCategoryBudget
import com.azimulkabir.actua.data.budget.model.ActualIncomeBudget
import com.azimulkabir.actua.data.budget.model.ActualCategory
import com.azimulkabir.actua.data.budget.model.ActualCategoryGroup
import com.azimulkabir.actua.data.budget.model.ActualTransaction
import com.azimulkabir.actua.data.rules.RuleContext
import com.azimulkabir.actua.data.schedules.ActualScheduleSummary
import com.azimulkabir.actua.data.schedules.DayDate
import com.azimulkabir.actua.data.schedules.ScheduleAmountOp
import com.azimulkabir.actua.data.schedules.ScheduleDateCondition
import com.azimulkabir.actua.data.schedules.ScheduledAmount
import com.azimulkabir.actua.model.ForecastContributor
import com.azimulkabir.actua.model.ReportWidget
import com.azimulkabir.actua.model.ReportWidgetKind
import com.azimulkabir.actua.model.SankeyLayer
import com.azimulkabir.actua.model.SankeyNodeRole
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class SankeyTest {
    private val groups = listOf(
        ActualCategoryGroup("gi", "Income", true, false, 1.0, listOf(
            ActualCategory("salary", "Salary", "gi", true, false, 1.0),
            ActualCategory("bonus", "Bonus", "gi", true, false, 2.0),
        )),
        ActualCategoryGroup("ge", "Bills", false, false, 2.0, listOf(
            ActualCategory("rent", "Rent", "ge", false, false, 1.0),
        )),
    )
    private val context = RuleContext(
        categoryNames = groups.flatMap { it.categories }.associate { it.id to it.name },
        categoryGroupIds = groups.flatMap { it.categories }.associate { it.id to it.groupId },
        categoryGroupNames = groups.associate { it.id to it.name },
    )
    private val incomeCategoryIds = groups.flatMap { it.categories }.filter { it.isIncome }.mapTo(mutableSetOf()) { it.id }

    private fun tx(id: String, date: Int, amount: Long, cat: String?) = ActualTransaction(
        id, "a", date, amount, null, null, cat, null, null, false, false, null, false, null, false, null, null, null, null)

    private fun row(meta: String? = null) = DashboardWidgetRow("w", "sankey-card", meta)

    private fun ReportWidget.column(c: Int) = sankey!!.nodes.filter { it.column == c }.map { it.name to it.valueCents }
    private fun ReportWidget.flows() = sankey!!.links.associate { "${sankey!!.nodes[it.source].name}>${sankey!!.nodes[it.target].name}" to it.cents }

    @Test fun `draws income categories, the account, category groups and categories as columns`() {
        val rows = listOf(
            tx("1", 20260405, 800000, "salary"),
            tx("2", 20260406, 200000, "bonus"),
            tx("3", 20260410, -300000, "rent"),
        )
        val widget = CoreReportEngine.compute(
            row("""{"timeFrame":{"mode":"static","start":"2026-04","end":"2026-04"}}"""),
            rows, context, incomeCategoryIds,
        )
        assertEquals(ReportWidgetKind.SANKEY, widget.kind)
        assertEquals(1000000L, widget.valueCents)
        assertEquals(300000L, widget.comparisonCents)
        assertEquals(listOf("Salary" to 800000L, "Bonus" to 200000L), widget.column(0))
        assertEquals(listOf("(Unnamed account)" to 1000000L), widget.column(1))
        assertEquals(listOf("Bills" to 300000L), widget.column(2))
        assertEquals(listOf("Rent" to 300000L), widget.column(3))
        assertEquals(
            listOf(SankeyLayer.INCOME_CATEGORY, SankeyLayer.ACCOUNT, SankeyLayer.CATEGORY_GROUP, SankeyLayer.CATEGORY),
            widget.sankey!!.columnLayers,
        )
    }

    @Test fun `budgeted mode aggregates calendar month cells in envelope and tracking budgets`() {
        val aprilMonth = YearMonth.of(2026, 4)
        val mayMonth = aprilMonth.plusMonths(1)
        for (tracking in listOf(false, true)) {
            fun budget(month: YearMonth, rent: Long, released: Long, received: Long) = ActualBudgetMonth(
                month = month.toString(),
                categories = listOf(
                    ActualCategoryBudget(month.toString(), "rent", "Rent", "ge", "Bills", 0.0, 0.0,
                        rent, -900, 0, 0, false, false, null, false, false, null, null, null),
                ),
                hiddenCategories = listOf(
                    ActualCategoryBudget(month.toString(), "fund", "Fund", "ge", "Bills", 0.0, 0.0,
                        released, 0, 0, 0, true, false, null, false, false, null, null, null),
                ),
                incomeCategories = listOf(
                    ActualIncomeBudget(month.toString(), "salary", "Salary", "Income", 0.0,
                        5000, received, false, false),
                ),
                hiddenIncomeCategories = emptyList(),
                toBudgetCents = if (tracking) null else 100L,
                bufferedCents = if (tracking) 0 else 200,
                fromLastMonthCents = if (tracking) 0 else 300,
                lastMonthOverspentCents = if (tracking) 0 else -50,
            )
            val months = mapOf(
                aprilMonth to budget(aprilMonth, 600, -250, 1000),
                mayMonth to budget(mayMonth, 800, 50, 900),
            )
            val widget = CoreReportEngine.compute(
                row("""{"mode":"budgeted","timeFrame":{"mode":"static","start":"2026-04","end":"2026-05"},
                    "conditions":[{"field":"account","op":"is","value":"other"}]}"""),
                listOf(tx("spent", 20260420, -42, "rent")), context, incomeCategoryIds,
                budgetMonth = months::get, monthStart = MonthStartRule(25),
            )
            assertEquals(true, widget.sankey!!.budgeted)
            val common = mapOf(
                "Salary>Available funds" to 1900L, "From Fund>Budgeted" to 200L,
                "Available funds>Budgeted" to 1200L, "Budgeted>Bills" to 1400L, "Bills>Rent" to 1400L,
            )
            assertEquals(
                if (tracking) common else common + mapOf(
                    "From Mar 2026>Available funds" to 300L, "Available funds>To budget" to 100L,
                    "Available funds>For Jun 2026" to 200L, "Available funds>Overspent" to 100L,
                ),
                widget.flows(),
            )
            assertEquals(SankeyNodeRole.NEGATIVE, widget.sankey!!.nodes.first { it.name == "From Fund" }.role)
        }
    }

    private val april = """{"timeFrame":{"mode":"static","start":"2026-04","end":"2026-04"}}"""

    @Test fun `a start day turns the default window into the last 6 pay periods`() {
        // today 2026-08-20, start day 25: the current period is 07-25..08-24, six periods reach back to 02-25.
        val rows = listOf(
            tx("before", 20260224, 100000, "salary"),
            tx("first", 20260225, 200000, "salary"),
            tx("last", 20260824, 400000, "salary"),
            tx("after", 20260825, 800000, "salary"),
        )
        val today = LocalDate.of(2026, 8, 20)
        val pay = CoreReportEngine.compute(row(), rows, context, incomeCategoryIds, today = today, monthStart = MonthStartRule(25))
        assertEquals(600000L, pay.valueCents)
        assertEquals("2026-02-25 - 2026-08-24", pay.subtitle)
        // Start day 1 keeps upstream's calendar window (Mar-Aug).
        assertEquals(1200000L, CoreReportEngine.compute(row(), rows, context, incomeCategoryIds, today = today).valueCents)
        assertEquals(0L, CoreReportEngine.compute(row(april), rows, context, incomeCategoryIds, today = today, monthStart = MonthStartRule(25)).valueCents)
    }

    @Test fun `a start day turns saved month-shaped time frames into pay periods`() {
        // today 2026-08-20, start day 25: this period is 07-25..08-24, the one before is 06-25..07-24.
        val rows = listOf(
            tx("older", 20260624, 100000, "salary"),
            tx("prev", 20260625, 200000, "salary"),
            tx("prevEnd", 20260724, 400000, "salary"),
            tx("cur", 20260725, 800000, "salary"),
            tx("curEnd", 20260824, 1600000, "salary"),
            tx("after", 20260825, 3200000, "salary"),
        )
        val today = LocalDate.of(2026, 8, 20)
        fun total(frame: String, startDay: Int = 25) = CoreReportEngine.compute(
            row("""{"timeFrame":$frame}"""), rows, context, incomeCategoryIds, today = today, monthStart = MonthStartRule(startDay),
        ).valueCents
        val thisMonth = """{"mode":"sliding-window","start":"2026-08","end":"2026-08"}"""
        assertEquals(2400000L, total(thisMonth))
        assertEquals(600000L, total("""{"mode":"lastMonth"}"""))
        assertEquals(3000000L, total("""{"mode":"sliding-window","start":"2026-07","end":"2026-08"}"""))
        // Calendar months at start day 1, and ranges that are not month-shaped keep their upstream meaning.
        assertEquals(4800000L, total(thisMonth, startDay = 1))
        assertEquals(2400000L, total("""{"mode":"static","start":"2026-07","end":"2026-07"}"""))
        assertEquals(4800000L, total("""{"mode":"static","start":"2026-08-01","end":"2026-08-10"}"""))
        assertEquals(4800000L, total("""{"mode":"sliding-window","start":"2026-08-01","end":"2026-08-10"}"""))
    }

    @Test fun `fixed month ranges use adjusted pay period boundaries in the graph and drill-down`() {
        val rows = listOf(
            tx("before", 20260423, -100, "rent"),
            tx("start", 20260424, -200, "rent"),
            tx("end", 20260524, -400, "rent"),
            tx("after", 20260525, -800, "rent"),
        )
        val widget = CoreReportEngine.compute(
            row(april), rows, context, incomeCategoryIds,
            monthStart = MonthStartRule(25, StartDayAdjustment.PREVIOUS_WORKING_DAY),
        )
        assertEquals(600L, widget.comparisonCents)
        assertEquals("2026-04-24 - 2026-05-24", widget.subtitle)
        val rent = widget.sankey!!.nodes.single { it.name == "Rent" }
        assertEquals(20260424, rent.drillDownQuery!!.startDate)
        assertEquals(20260524, rent.drillDownQuery!!.endDate)
    }

    @Test fun `expanded month preset ends in the pay period containing today`() {
        val widget = CoreReportEngine.dashboards(
            listOf(DashboardPageRow("p", "Page")), widgets = { listOf(row(april)) },
            transactions = listOf(
                tx("before", 20260524, -100, "rent"),
                tx("start", 20260525, -200, "rent"),
                tx("end", 20260824, -400, "rent"),
                tx("after", 20260825, -800, "rent"),
            ),
            accounts = emptyList(), groups = groups, today = LocalDate.of(2026, 8, 20),
            monthStart = MonthStartRule(25), range = com.azimulkabir.actua.model.ReportRange.THREE_MONTHS,
        ).single().widgets.single()
        assertEquals(600L, widget.comparisonCents)
        assertEquals("2026-05-25 - 2026-08-24", widget.subtitle)
    }

    @Test fun `a refund to an expense category reduces that category's outflow instead of adding income`() {
        val rows = listOf(
            tx("1", 20260405, 800000, "salary"),
            tx("2", 20260410, -300000, "rent"),
            tx("3", 20260412, 50000, "rent"),
        )
        val widget = CoreReportEngine.compute(row(april), rows, context, incomeCategoryIds)
        assertEquals(800000L, widget.valueCents)
        assertEquals(listOf("Bills" to 250000L), widget.column(2))
        assertEquals(250000L, widget.comparisonCents)
    }

    @Test fun `uncategorized transactions and transfers stay out of the graph`() {
        val transfer = tx("4", 20260415, -100000, null).copy(transferAccountId = "savings")
        val rows = listOf(
            tx("1", 20260405, 800000, "salary"),
            tx("2", 20260410, -300000, "rent"),
            tx("3", 20260411, 20000, null),
            tx("5", 20260412, -7000, null),
            transfer,
        )
        val widget = CoreReportEngine.compute(row(april), rows, context, incomeCategoryIds)
        assertEquals(800000L, widget.valueCents)
        assertEquals(300000L, widget.comparisonCents)
        assertEquals(listOf("Salary"), widget.column(0).map { it.first })
    }

    @Test fun `a net-positive expense category flows in rather than counting as spending`() {
        val rows = listOf(
            tx("1", 20260410, -10000, "rent"),
            tx("2", 20260412, 30000, "rent"),
        )
        val widget = CoreReportEngine.compute(row(april), rows, context, incomeCategoryIds)
        // The refund comes in from "(No payee)" through a Rent income-category node to the account;
        // nothing flows out to a group or category.
        assertEquals(listOf("(No payee)" to 20000L), widget.column(0))
        assertEquals(listOf("Rent" to 20000L), widget.column(1))
        assertEquals(emptyList<Any>(), widget.sankey!!.nodes.filter { it.layer == SankeyLayer.CATEGORY_GROUP || it.layer == SankeyLayer.CATEGORY })
    }

    @Test fun `a net-negative income category flows out`() {
        val rows = listOf(
            tx("1", 20260405, 800000, "salary"),
            tx("2", 20260406, -5000, "bonus"),
        )
        val widget = CoreReportEngine.compute(row(april), rows, context, incomeCategoryIds)
        assertEquals(800000L, widget.valueCents)
        val bonus = widget.sankey!!.nodes.single { it.role == SankeyNodeRole.NEGATIVE }
        assertEquals(listOf("Bonus", SankeyLayer.CATEGORY_GROUP, 5000L), listOf(bonus.name, bonus.layer, bonus.valueCents))
    }

    @Test fun `sets a subtitle with the resolved date range`() {
        val widget = CoreReportEngine.compute(
            row("""{"timeFrame":{"mode":"static","start":"2026-04","end":"2026-09"}}"""),
            emptyList(), context, incomeCategoryIds,
        )
        assertEquals("Apr 2026 - Sep 2026", widget.subtitle)
    }

    @Test fun `single-month range collapses the subtitle to one month`() {
        val widget = CoreReportEngine.compute(
            row("""{"timeFrame":{"mode":"static","start":"2026-04","end":"2026-04"}}"""),
            emptyList(), context, incomeCategoryIds,
        )
        assertEquals("Apr 2026", widget.subtitle)
    }
}

/**
 * PWA's own spending query (`spending-spreadsheet.ts`/`makeQuery.ts`) has no transfer exclusion —
 * it only drops the leg whose own account is off-budget or whose category is income. Actua used to
 * additionally hardcode `transferAccountId == null`, which silently dropped transfers PWA counts
 * (see actua#531).
 */
class SpendingTest {
    private val context = RuleContext(offBudgetAccountIds = setOf("off"))

    private fun tx(
        id: String, accountId: String, date: Int, amount: Long,
        transferAccountId: String? = null, categoryId: String? = null,
    ) = ActualTransaction(id, accountId, date, amount, null, null, categoryId, null, null, false, false, null,
        false, null, false, null, null, null, transferAccountId)

    private fun row(meta: String? = null) = DashboardWidgetRow("w", "spending-card", meta)

    @Test fun `counts an on-budget-to-on-budget transfer leg as spending, matching PWA's hardcoded filters`() {
        val rows = listOf(tx("1", "checking", 20260405, -50000, transferAccountId = "savings"))
        val widget = CoreReportEngine.compute(
            row("""{"isLive":false,"compare":"2026-04"}"""), rows, context,
            today = LocalDate.of(2026, 4, 20),
        )
        assertEquals(ReportWidgetKind.SPENDING, widget.kind)
        assertEquals(50000L, widget.valueCents)
    }

    @Test fun `excludes only the leg whose own account is off-budget, not the whole transfer`() {
        val rows = listOf(
            tx("1", "checking", 20260405, -50000, transferAccountId = "off"),
            tx("2", "off", 20260405, 50000, transferAccountId = "checking"),
        )
        val widget = CoreReportEngine.compute(
            row("""{"isLive":false,"compare":"2026-04"}"""), rows, context,
            today = LocalDate.of(2026, 4, 20),
        )
        assertEquals(50000L, widget.valueCents)
    }

    @Test fun `spending changes use the same filtered rows and partial months as the card`() {
        val rows = listOf(
            tx("current", "checking", 20260402, -5000, categoryId = "food"),
            tx("refund", "checking", 20260409, 1000, categoryId = "food"),
            tx("previous", "checking", 20260305, -2000, categoryId = "food"),
            tx("comparison-only", "checking", 20260308, -1500, categoryId = "travel"),
            tx("outside-current", "checking", 20260411, -1000, categoryId = "food"),
            tx("outside-comparison", "checking", 20260311, -1000, categoryId = "food"),
            tx("other-account", "savings", 20260404, -9000, categoryId = "food"),
            tx("income", "checking", 20260404, 40000, categoryId = "income"),
        )
        val widget = CoreReportEngine.compute(
            row("""{"compare":"2026-04","compareTo":"2026-03",
                |"conditions":[{"field":"account","op":"is","value":"checking"}]}""".trimMargin()),
            rows, context.copy(categoryNames = mapOf("food" to "Groceries", "travel" to "Travel")),
            incomeCategoryIds = setOf("income"), today = LocalDate.of(2026, 4, 10),
        )
        assertEquals(4000L, widget.valueCents)
        assertEquals(3500L, widget.comparisonCents)
        assertEquals(20260410, widget.valueDrillDownQuery?.endDate)
        assertEquals(20260310, widget.comparisonDrillDownQuery?.endDate)
        val (food, travel) = widget.spendingChanges
        assertEquals("Groceries", food.categoryName)
        assertEquals(2000L, food.changeCents)
        assertEquals(listOf("current", "refund"), food.current.transactionIds)
        assertEquals(listOf("previous"), food.comparison.transactionIds)
        assertEquals(-1500L, travel.changeCents)
        assertEquals(listOf("comparison-only"), travel.comparison.transactionIds)
        assertTrue(travel.current.transactionIds.isEmpty())
    }

    @Test fun `all-time average range starts from the budget's earliest transaction, not the scoped one`() {
        // Earliest transaction overall is a 2024-01 off-budget opening balance, excluded from the
        // spending scope; on-budget spending only starts 2024-03. All-time average must still divide
        // by the number of months since 2024-01, matching PWA's unfiltered get-earliest-transaction.
        val rows = listOf(
            tx("1", "off", 20240101, 100_000),
            tx("2", "checking", 20240305, -600),
            tx("3", "checking", 20240405, -1_200),
        )
        val widget = CoreReportEngine.compute(
            row("""{"isLive":false,"compare":"2024-05","mode":"average",
                |"averageRange":{"mode":"all-time"}}""".trimMargin()),
            rows, context,
            today = LocalDate.of(2024, 5, 20),
        )
        // 4 months elapsed from 2024-01 to 2024-05 (exclusive of compare month); spend only in Mar/Apr,
        // averaged over all 4 months: (600 + 1200) / 4 = 450.
        assertEquals(450L, widget.comparisonCents)
        assertTrue(widget.spendingChanges.isEmpty())
    }
}

/**
 * Ported from Actual's `crossover-spreadsheet.ts`: the default annual return is the CAGR between
 * the first and last historical monthly balance (not the widget's safe-withdrawal-rate fallback),
 * the projection seeds from that last historical balance (not the account's live balance), and the
 * expense projection reads `projectionType` (`hampel`/`median`/`mean`) instead of a plain average.
 */
class CrossoverTest {
    private fun tx(id: String, accountId: String, date: Int, amount: Long, categoryId: String? = null) =
        ActualTransaction(id, accountId, date, amount, null, null, categoryId, null, null, false, false, null,
            false, null, false, null, null, null, null)

    private fun row(meta: String) = DashboardWidgetRow("w", "crossover-card", meta)

    @Test fun `default return is the CAGR of historical balances, seeded from the last historical balance not the live one`() {
        // "invest" grows 10%/month for 3 months (100000 -> 110000 -> 121000 -> 133100), so the CAGR
        // is exactly 10%/month. accountBalances carries a deliberately different "live" balance to
        // prove the projection seeds from the last *historical* balance (133100), not it.
        val rows = listOf(
            tx("1", "invest", 20260105, 100_000),
            tx("2", "invest", 20260205, 10_000),
            tx("3", "invest", 20260305, 11_000),
            tx("4", "invest", 20260405, 12_100),
            tx("5", "checking", 20260110, -100, "rent"),
            tx("6", "checking", 20260210, -100, "rent"),
            tx("7", "checking", 20260310, -100, "rent"),
            tx("8", "checking", 20260410, -100, "rent"),
        )
        val widget = CoreReportEngine.compute(
            row("""{"timeFrame":{"mode":"static","start":"2026-01","end":"2026-04"},
                |"incomeAccountIds":["invest"],"safeWithdrawalRate":1.0}""".trimMargin()),
            rows, accountBalances = mapOf("invest" to 999_999_999L),
            today = LocalDate.of(2026, 5, 15),
        )
        assertEquals(ReportWidgetKind.CROSSOVER, widget.kind)
        assertEquals(
            listOf("2026-01" to (8333L to 100L), "2026-02" to (9167L to 100L),
                "2026-03" to (10083L to 100L), "2026-04" to (11092L to 100L)),
            widget.points.take(4).map { it.period to (it.primaryCents to it.secondaryCents) },
        )
        // First projected month (2026-05): balance grown 10% from the historical seed (133100 -> 146410).
        val projected = widget.points[4]
        assertEquals("2026-05", projected.period)
        assertEquals(12_201L, projected.primaryCents)
        assertEquals(100L, projected.secondaryCents)
        assertEquals(0L, widget.valueCents)
        assertEquals(100L, widget.comparisonCents)
    }

    @Test fun `expense projection reads projectionType instead of always averaging`() {
        // Monthly expenses 100, 100, 200, 100000: mean is pulled way up by the outlier, plain median
        // isn't, and the Hampel filter drops the outlier before taking the median of what remains.
        val rows = listOf(
            tx("1", "invest", 20260105, 100_000),
            tx("2", "checking", 20260110, -100, "rent"),
            tx("3", "checking", 20260210, -100, "rent"),
            tx("4", "checking", 20260310, -200, "rent"),
            tx("5", "checking", 20260410, -100_000, "rent"),
        )
        fun comparison(projectionType: String) = CoreReportEngine.compute(
            row("""{"timeFrame":{"mode":"static","start":"2026-01","end":"2026-04"},
                |"incomeAccountIds":["invest"],"safeWithdrawalRate":1.0,"projectionType":"$projectionType"}""".trimMargin()),
            rows, today = LocalDate.of(2026, 5, 15),
        ).comparisonCents
        assertEquals(25_100L, comparison("mean"))
        assertEquals(150L, comparison("median"))
        assertEquals(100L, comparison("hampel"))
    }

    @Test fun `a refund posted to an expense category nets against that month's spend instead of being dropped`() {
        // Upstream's expense query has no amount-sign filter: it sums every transaction in the
        // selected categories for the month and negates the total, so a positive refund/reimbursement
        // reduces that month's projected expense. Filtering to amountCents < 0 (as a naive port would)
        // drops the refund entirely and inflates the expense, understating years-to-retire.
        val rows = listOf(
            tx("1", "invest", 20260105, 100_000),
            tx("2", "checking", 20260110, -500, "rent"),
            tx("3", "checking", 20260115, 200, "rent"),
        )
        val widget = CoreReportEngine.compute(
            row("""{"timeFrame":{"mode":"static","start":"2026-01","end":"2026-01"},
                |"incomeAccountIds":["invest"],"expenseCategoryIds":["rent"]}""".trimMargin()),
            rows, today = LocalDate.of(2026, 2, 1),
        )
        assertEquals(300L, widget.points.first().secondaryCents)
    }

    @Test fun `an off-budget or transfer transaction in a selected expense category still counts, matching upstream`() {
        val rows = listOf(
            tx("1", "invest", 20260105, 100_000),
            tx("2", "checking", 20260110, -500, "rent").copy(transferAccountId = "savings"),
        )
        val context = RuleContext(offBudgetAccountIds = setOf("checking"))
        val widget = CoreReportEngine.compute(
            row("""{"timeFrame":{"mode":"static","start":"2026-01","end":"2026-01"},
                |"incomeAccountIds":["invest"],"expenseCategoryIds":["rent"]}""".trimMargin()),
            rows, context, today = LocalDate.of(2026, 2, 1),
        )
        assertEquals(500L, widget.points.first().secondaryCents)
    }

    @Test fun `an explicit, even empty, expenseCategoryIds list is honored as-is instead of matching everything`() {
        // Upstream's expenseCategoryIds memo only falls back to "every non-income category" when the
        // widget meta key is absent; an explicitly stored empty list means "no categories selected",
        // i.e. zero expenses every month - not "no filter, match everything".
        val rows = listOf(
            tx("1", "invest", 20260105, 100_000),
            tx("2", "checking", 20260110, -100, "rent"),
        )
        val widget = CoreReportEngine.compute(
            row("""{"timeFrame":{"mode":"static","start":"2026-01","end":"2026-01"},
                |"incomeAccountIds":["invest"],"expenseCategoryIds":[]}""".trimMargin()),
            rows, today = LocalDate.of(2026, 2, 1),
        )
        assertEquals(0L, widget.points.first().secondaryCents)
    }

    @Test fun `without an explicit expenseCategoryIds list, hidden categories are excluded by default`() {
        val context = RuleContext(hiddenCategoryIds = setOf("archived-rent"))
        val rows = listOf(
            tx("1", "invest", 20260105, 100_000),
            tx("2", "checking", 20260110, -100, "archived-rent"),
            tx("3", "checking", 20260110, -50, "groceries"),
        )
        val widget = CoreReportEngine.compute(
            row("""{"timeFrame":{"mode":"static","start":"2026-01","end":"2026-01"},
                |"incomeAccountIds":["invest"]}""".trimMargin()),
            rows, context, today = LocalDate.of(2026, 2, 1),
        )
        assertEquals(50L, widget.points.first().secondaryCents)
    }

    @Test fun `sliding-window mode re-anchors live to previous month instead of statically shifting the stored months`() {
        // Mirrors upstream's calculateTimeRange/getLatestRange plus Crossover.tsx's own -1-month
        // shift: the stored window's WIDTH (2 months, Jan-Mar) must be preserved but re-anchored to
        // end at "previous month" relative to `today`, not statically shifted from whatever start/end
        // was last saved - otherwise the historical window (and the CAGR/expense base it drives) goes
        // stale the longer it's been since the widget was saved.
        val months = generateSequence(YearMonth.of(2025, 11)) { it.plusMonths(1) }
            .takeWhile { !it.isAfter(YearMonth.of(2026, 7)) }.toList()
        val rows = months.mapIndexed { i, m -> tx("t$i", "invest", m.year * 10_000 + m.monthValue * 100 + 5, 1_000) }
        val widget = CoreReportEngine.compute(
            row("""{"timeFrame":{"mode":"sliding-window","start":"2026-01","end":"2026-03"},
                |"incomeAccountIds":["invest"]}""".trimMargin()),
            rows, today = LocalDate.of(2026, 8, 15),
        )
        assertEquals(listOf("2026-05", "2026-06", "2026-07"), widget.points.take(3).map { it.period })
    }

    @Test fun `showHiddenCategories includes hidden categories in the default expense set`() {
        val context = RuleContext(hiddenCategoryIds = setOf("archived-rent"))
        val rows = listOf(
            tx("1", "invest", 20260105, 100_000),
            tx("2", "checking", 20260110, -100, "archived-rent"),
            tx("3", "checking", 20260110, -50, "groceries"),
        )
        val widget = CoreReportEngine.compute(
            row("""{"timeFrame":{"mode":"static","start":"2026-01","end":"2026-01"},
                |"incomeAccountIds":["invest"],"showHiddenCategories":true}""".trimMargin()),
            rows, context, today = LocalDate.of(2026, 2, 1),
        )
        assertEquals(150L, widget.points.first().secondaryCents)
    }

    @Test fun `hidden categories named in an explicit expense list are excluded unless showHiddenCategories`() {
        // Upstream filters the resolved list with `showHiddenCategories || !c.hidden` after applying
        // the stored ids, so an explicit selection doesn't bring hidden categories back in.
        val context = RuleContext(hiddenCategoryIds = setOf("archived-rent"))
        val rows = listOf(
            tx("1", "invest", 20260105, 100_000),
            tx("2", "checking", 20260110, -100, "archived-rent"),
            tx("3", "checking", 20260110, -50, "groceries"),
        )
        fun expense(showHidden: Boolean) = CoreReportEngine.compute(
            row("""{"timeFrame":{"mode":"static","start":"2026-01","end":"2026-01"},"incomeAccountIds":["invest"],
                |"expenseCategoryIds":["archived-rent","groceries"],"showHiddenCategories":$showHidden}""".trimMargin()),
            rows, context, today = LocalDate.of(2026, 2, 1),
        ).points.first().secondaryCents
        assertEquals(50L, expense(showHidden = false))
        assertEquals(150L, expense(showHidden = true))
    }

    @Test fun `months to retire counts whole months from today to the start of the crossover month`() {
        // Income 100/month on a 1200 balance at 100% SWR, +1200 contributed monthly with 0% return:
        // income reaches the 400 expense in the third projected month (2026-04). Upstream's
        // differenceInMonths(2026-04-01, 2026-02-10) is 1, not the 2 calendar months between Feb and Apr.
        val rows = listOf(
            tx("1", "invest", 20260105, 1_200),
            tx("2", "checking", 20260110, -400, "rent"),
        )
        val widget = CoreReportEngine.compute(
            row("""{"timeFrame":{"mode":"static","start":"2026-01","end":"2026-01"},"incomeAccountIds":["invest"],
                |"safeWithdrawalRate":1.0,"estimatedReturn":0,"expectedContribution":1200}""".trimMargin()),
            rows, today = LocalDate.of(2026, 2, 10),
        )
        assertEquals("2026-04", widget.points.first { it.primaryCents >= 400 }.period)
        assertEquals(1L, widget.valueCents)
    }
}

/**
 * Ported from Actual's `age-of-money-spreadsheet.ts` (`buildTransferInclusionFilter`): without an
 * `account` condition on the widget, a transfer only counts as real money in/out of the pool when
 * its counterpart account is off-budget. With an `account` condition, a transfer whose counterpart
 * falls outside that filtered set also counts, even when the counterpart is itself on-budget (see
 * actua#532).
 */
class AgeOfMoneyTest {
    private val context = RuleContext()

    private fun tx(id: String, accountId: String, date: Int, amount: Long, transferAccountId: String? = null) =
        ActualTransaction(id, accountId, date, amount, null, null, null, null, null, false, false, null,
            false, null, false, null, null, null, transferAccountId)

    private fun row(meta: String) = DashboardWidgetRow("w", "age-of-money-card", meta)

    @Test fun `without an account filter, a transfer to an on-budget counterpart is excluded from the pool`() {
        val rows = listOf(
            tx("1", "checking", 20260401, 100_000),
            tx("2", "checking", 20260410, -50_000, transferAccountId = "cc"),
        )
        val widget = CoreReportEngine.compute(
            row("""{"timeFrame":{"mode":"static","start":"2026-04","end":"2026-04"}}"""),
            rows, context, today = LocalDate.of(2026, 4, 20),
        )
        assertEquals(ReportWidgetKind.AGE_OF_MONEY, widget.kind)
        assertEquals(null, widget.valueCents)
    }

    @Test fun `with an account filter, a transfer to an on-budget counterpart outside the filtered set counts as an expense`() {
        val rows = listOf(
            tx("1", "checking", 20260401, 100_000),
            tx("2", "checking", 20260410, -50_000, transferAccountId = "cc"),
        )
        val widget = CoreReportEngine.compute(
            row("""{"timeFrame":{"mode":"static","start":"2026-04","end":"2026-04"},
                |"conditions":[{"op":"is","field":"account","value":"checking"}]}""".trimMargin()),
            rows, context, today = LocalDate.of(2026, 4, 20),
        )
        assertEquals(ReportWidgetKind.AGE_OF_MONEY, widget.kind)
        assertEquals(9L, widget.valueCents)
    }

    @Test fun `with an account filter, a transfer to a counterpart inside the filtered set is still excluded`() {
        val rows = listOf(
            tx("1", "checking", 20260401, 100_000),
            tx("2", "checking", 20260410, -50_000, transferAccountId = "savings"),
        )
        val widget = CoreReportEngine.compute(
            row("""{"timeFrame":{"mode":"static","start":"2026-04","end":"2026-04"},
                |"conditions":[{"op":"oneOf","field":"account","value":["checking","savings"]}]}""".trimMargin()),
            rows, context, today = LocalDate.of(2026, 4, 20),
        )
        assertEquals(null, widget.valueCents)
    }

    /**
     * Ported from Actual's `age-of-money-spreadsheet.ts` (`makeIncomeQuery`/`makeExpenseQuery`):
     * both queries cap at `fixedEnd` (`minOf(end, today)`) *before* the FIFO draining runs, so a
     * post-dated transaction never enters the pool at all. Actua used to only filter the already-
     * computed ages afterward, so a post-dated income bucket could still be drained by an earlier
     * expense and silently zero out its age (see actua#543).
     */
    @Test fun `a post-dated income transaction is excluded from the FIFO pool, not just the displayed ages`() {
        val rows = listOf(
            tx("1", "checking", 20260901, 10_000),
            tx("2", "checking", 20261005, 50_000), // after "today" - must not enter the pool
            tx("3", "checking", 20260910, -60_000),
        )
        val widget = CoreReportEngine.compute(
            row("""{"timeFrame":{"mode":"static","start":"2026-09","end":"2026-09"}}"""),
            rows, context, today = LocalDate.of(2026, 9, 24),
        )
        // Without the post-dated bucket, the Sep-10 expense only drains the Sep-1 bucket and stops
        // there (age 9 days); with it, it would also drain the Oct-5 bucket and report a bogus age
        // of 0 (a future bucket date clamped by coerceAtLeast(0)).
        assertEquals(9L, widget.valueCents)
    }
}

/**
 * Ported from Actual's `isScheduleOccurrencePosted`/`buildFutureScheduleOccurrences`
 * (forecast-schedules.ts): an occurrence that already has a matching posted transaction must not
 * also be projected as a synthetic schedule delta, or the running balance and the "N scheduled
 * transactions included" count both double it (see actua#539).
 */
class BalanceForecastTest {
    private val context = RuleContext()

    private fun tx(id: String, date: Int, amount: Long, scheduleId: String? = null) = ActualTransaction(
        id, "checking", date, amount, null, null, null, null, null, false, false, null,
        false, null, false, null, scheduleId, null, null)

    private fun schedule(
        id: String, day: DayDate, amount: Long, dateOp: String? = "is", postsTransaction: Boolean = false,
    ) = ActualScheduleSummary(
        id, null, null, day, null, null, "checking", null, ScheduledAmount.Fixed(amount), ScheduleAmountOp.EXACT,
        dateOp, ScheduleDateCondition.Fixed(day), postsTransaction, false, null, null, false, null, null, null,
    )

    private fun row(meta: String? = null) = DashboardWidgetRow("w", "balance-forecast-card", meta)

    @Test fun `the zero-based y axis option is read from the card and defaults to automatic`() {
        // Actual 26.11 `yAxisBase` (#1416).
        fun zeroBased(meta: String?) = CoreReportEngine.compute(
            row(meta), emptyList(), context, today = LocalDate.of(2026, 9, 10), accountBalances = mapOf("checking" to 100_000L),
        ).zeroBasedAxis
        assertEquals(true, zeroBased("""{"yAxisBase":"Zero-Based"}"""))
        assertEquals(false, zeroBased("""{"yAxisBase":"Auto"}"""))
        assertEquals(false, zeroBased("""{}"""))
        assertEquals(false, zeroBased(null))
        assertEquals(false, zeroBased("""{"yAxisBase":"zero-based"}"""))
    }

    @Test fun `an occurrence already posted as a real transaction is not also projected as a schedule delta`() {
        val today = LocalDate.of(2026, 9, 10)
        val rows = listOf(tx("posted-1", 20260905, -50_000, scheduleId = "rent"))
        val schedules = listOf(schedule("rent", DayDate(2026, 9, 5), -50_000))
        val widget = CoreReportEngine.compute(
            row("""{"timeFrame":{"mode":"static","start":"2026-09","end":"2026-09"}}"""),
            rows, context, today = today, accountBalances = mapOf("checking" to -50_000L), schedules = schedules,
        )
        assertEquals(-50_000L, widget.valueCents)
        assertEquals("No scheduled transactions in this range", widget.subtitle)
    }

    @Test fun `an unposted occurrence is still projected as a schedule delta`() {
        val today = LocalDate.of(2026, 9, 1)
        val schedules = listOf(schedule("rent", DayDate(2026, 9, 5), -50_000))
        val widget = CoreReportEngine.compute(
            row("""{"timeFrame":{"mode":"static","start":"2026-09","end":"2026-09"}}"""),
            emptyList(), context, today = today, accountBalances = mapOf("checking" to 0L), schedules = schedules,
        )
        assertEquals(-50_000L, widget.valueCents)
        assertEquals("1 scheduled transactions included", widget.subtitle)
    }

    private fun transferSchedule(day: DayDate, amount: Long) = ActualScheduleSummary(
        "save", null, null, day, null, null, "checking", "to-savings", ScheduledAmount.Fixed(amount),
        ScheduleAmountOp.EXACT, "is", ScheduleDateCondition.Fixed(day), false, false, null, null, false,
        null, null, null,
    )

    @Test fun `a transfer schedule between two forecast accounts nets out and counts once`() {
        val widget = CoreReportEngine.compute(
            row("""{"timeFrame":{"mode":"static","start":"2026-09","end":"2026-09"}}"""),
            emptyList(), context, today = LocalDate.of(2026, 9, 1),
            accountBalances = mapOf("checking" to 0L, "savings" to 0L),
            schedules = listOf(transferSchedule(DayDate(2026, 9, 5), -20_000)),
            transferAccountByPayee = mapOf("to-savings" to "savings", "to-checking" to "checking"),
        )
        assertEquals(0L, widget.valueCents)
        assertEquals("1 scheduled transactions included", widget.subtitle)
    }

    @Test fun `a transfer schedule into an account outside the forecast still leaves it`() {
        val widget = CoreReportEngine.compute(
            row("""{"accounts":["checking"],"timeFrame":{"mode":"static","start":"2026-09","end":"2026-09"}}"""),
            emptyList(), context, today = LocalDate.of(2026, 9, 1),
            accountBalances = mapOf("checking" to 0L, "savings" to 0L),
            schedules = listOf(transferSchedule(DayDate(2026, 9, 5), -20_000)),
            transferAccountByPayee = mapOf("to-savings" to "savings"),
        )
        assertEquals(-20_000L, widget.valueCents)
    }

    @Test fun `the breakdown ranks scheduled inflows and outflows and reconciles with the balance`() {
        // Upstream #9208: schedules grouped by direction, largest first, over the visible range.
        val today = LocalDate.of(2026, 9, 1)
        val schedules = listOf(
            schedule("rent", DayDate(2026, 9, 5), -80_000).copy(name = "Rent"),
            schedule("pay", DayDate(2026, 9, 10), 300_000).copy(name = "Pay"),
            schedule("gym", DayDate(2026, 9, 12), -4_000),
        )
        val widget = CoreReportEngine.compute(
            row("""{"timeFrame":{"mode":"static","start":"2026-09","end":"2026-09"}}"""),
            listOf(tx("t", 20260903, -1_000)), context, today = today,
            accountBalances = mapOf("checking" to 50_000L), schedules = schedules,
        )
        val breakdown = widget.forecastBreakdown!!
        assertEquals(listOf("Pay"), breakdown.inflows.map { it.scheduleName })
        assertEquals(listOf("Rent", ""), breakdown.outflows.map { it.scheduleName })
        assertEquals(-1_000L, breakdown.recordedNetCents)
        assertEquals(216_000L, breakdown.scheduledNetCents)
        assertEquals(breakdown.openingCents + breakdown.recordedNetCents + breakdown.scheduledNetCents, breakdown.endingCents)
        assertEquals(widget.valueCents, breakdown.endingCents)
    }

    @Test fun `a transfer between forecast accounts is counted as an internal transfer, not a contributor`() {
        val widget = CoreReportEngine.compute(
            row("""{"timeFrame":{"mode":"static","start":"2026-09","end":"2026-09"}}"""),
            emptyList(), context, today = LocalDate.of(2026, 9, 1),
            accountBalances = mapOf("checking" to 0L, "savings" to 0L),
            schedules = listOf(transferSchedule(DayDate(2026, 9, 5), -20_000)),
            transferAccountByPayee = mapOf("to-savings" to "savings", "to-checking" to "checking"),
        )
        val breakdown = widget.forecastBreakdown!!
        assertEquals(1, breakdown.internalTransferCount)
        assertEquals(emptyList<Any>(), breakdown.inflows + breakdown.outflows)
    }

    @Test fun `a schedule that changes direction keeps an inflow and an outflow row`() {
        val breakdown = CoreReportEngine.forecastBreakdown(
            0, 0, 0,
            listOf(
                ForecastContributor("s", "S", 5_000, 1, isTransfer = false, isAccountless = false),
                ForecastContributor("s", "S", -2_000, 1, isTransfer = false, isAccountless = false),
                ForecastContributor("s", "S", 1_000, 1, isTransfer = false, isAccountless = false),
            ),
        )
        assertEquals(6_000L, breakdown.inflows.single().amountCents)
        assertEquals(2, breakdown.inflows.single().count)
        assertEquals(-2_000L, breakdown.outflows.single().amountCents)
    }

    @Test fun `a rolling range starts today, carries the opening balance and ends the day before its anniversary`() {
        // Upstream #9207: `monthsFromToday` runs from today through the day before the anniversary.
        val today = LocalDate.of(2026, 3, 10)
        val rows = listOf(
            tx("opening", 20260301, 100_000), tx("earlier", 20260309, -20_000), tx("today", 20260310, -5_000),
            tx("last-day", 20260909, -7_000), tx("outside", 20260910, -50_000),
        )
        val widget = CoreReportEngine.compute(
            // The saved range is ignored while `monthsFromToday` is set.
            row("""{"monthsFromToday":6,"timeFrame":{"mode":"static","start":"2025-01","end":"2025-02"}}"""),
            rows, context, today = today, accountBalances = mapOf("checking" to 0L),
            schedules = listOf(schedule("gym", DayDate(2026, 4, 15), -1_000)),
        )
        // 80,000 before today, then today's -5,000, the 15 April occurrence and the last day's -7,000.
        assertEquals(67_000L, widget.valueCents)
        assertEquals(listOf("2026-03" to 75_000L), widget.points.take(1).map { it.period to it.primaryCents })
        assertEquals("2026-09", widget.points.last().period)
    }

    @Test fun `monthsFromToday must be a positive whole number, otherwise the saved range applies`() {
        val today = LocalDate.of(2026, 3, 10)
        val saved = LocalDate.of(2026, 1, 1) to LocalDate.of(2026, 1, 31)
        fun range(meta: String) = CoreReportEngine.forecastRange(org.json.JSONObject(meta), today, saved.first, saved.second)
        assertEquals(today to LocalDate.of(2026, 9, 9), range("""{"monthsFromToday":6}"""))
        assertEquals(today to LocalDate.of(2027, 3, 9), range("""{"monthsFromToday":12}"""))
        assertEquals(saved, range("""{"monthsFromToday":0}"""))
        assertEquals(saved, range("""{"monthsFromToday":-3}"""))
        assertEquals(saved, range("""{"monthsFromToday":2.5}"""))
        assertEquals(saved, range("""{"monthsFromToday":"6"}"""))
        assertEquals(saved, range("""{}"""))
        // A month-end anniversary is clamped, as date-fns does.
        assertEquals(
            LocalDate.of(2026, 1, 31) to LocalDate.of(2026, 2, 27),
            CoreReportEngine.forecastRange(org.json.JSONObject("""{"monthsFromToday":1}"""), LocalDate.of(2026, 1, 31), saved.first, saved.second),
        )
    }

    @Test fun `series compare named lines that each carry their own accounts and conditions`() {
        // Upstream #9209: each line is its own forecast; the widget's accounts and conditions do not apply.
        val rows = listOf(
            tx("pay", 20260902, 100_000), tx("rent", 20260903, -30_000),
            ActualTransaction("save", "savings", 20260904, 5_000, null, null, null, null, null, false, false, null,
                false, null, false, null, null, null, null),
        )
        val meta = """{"accounts":["savings"],"timeFrame":{"mode":"static","start":"2026-09","end":"2026-09"},"series":[""" +
            """{"id":"a","name":"Everything","conditions":[],"conditionsOp":"and"},""" +
            """{"id":"b","name":"Checking","accounts":["checking"],"conditions":[],"conditionsOp":"and"},""" +
            """{"id":"c","name":"Spending","conditions":[{"field":"amount","op":"lt","value":0}],"conditionsOp":"and"}]}"""
        val widget = CoreReportEngine.compute(
            row(meta), rows, context, today = LocalDate.of(2026, 9, 1),
            accountBalances = mapOf("checking" to 0L, "savings" to 0L),
        )
        assertEquals(listOf("Everything", "Checking", "Spending"), widget.lines.map { it.name })
        assertEquals(listOf(75_000L, 70_000L, -30_000L), widget.lines.map { it.endingCents })
        // The first line also drives the widget's own headline figures.
        assertEquals(75_000L, widget.valueCents)
        assertEquals(widget.lines.first().points, widget.points)
    }

    @Test fun `a card without series keeps a single line`() {
        val widget = CoreReportEngine.compute(
            row("""{"timeFrame":{"mode":"static","start":"2026-09","end":"2026-09"},"series":[]}"""),
            emptyList(), context, today = LocalDate.of(2026, 9, 1), accountBalances = mapOf("checking" to 0L),
        )
        assertEquals(emptyList<com.azimulkabir.actua.model.ReportLine>(), widget.lines)
    }

    @Test fun `only the receiving leg is projected when just the destination account is selected`() {
        val widget = CoreReportEngine.compute(
            row("""{"accounts":["savings"],"timeFrame":{"mode":"static","start":"2026-09","end":"2026-09"}}"""),
            emptyList(), context, today = LocalDate.of(2026, 9, 1),
            accountBalances = mapOf("checking" to 0L, "savings" to 0L),
            schedules = listOf(transferSchedule(DayDate(2026, 9, 5), -20_000)),
            transferAccountByPayee = mapOf("to-savings" to "savings"),
        )
        assertEquals(20_000L, widget.valueCents)
        assertEquals("1 scheduled transactions included", widget.subtitle)
    }
}

/**
 * Ported from PWA's `useFormulaExecution.ts` (`prefetchFormulaQueries`) and Actuali's
 * `FormulaEngine.swift`: a saved sub-query with no explicit `timeFrame` mode means "no date
 * restriction" (all-time), not the widget-timeFrame default of the current calendar month; and a
 * `query("name")` referencing a name missing from the widget's `queries` map evaluates to 0
 * instead of silently summing every unfiltered current-month transaction (actua#548).
 */
class FormulaTest {
    private val context = RuleContext()

    private fun tx(id: String, date: Int, amount: Long, categoryId: String? = null) = ActualTransaction(
        id, "a", date, amount, null, null, categoryId, null, null, false, false, null, false, null, false, null, null, null, null)

    private fun row(meta: String) = DashboardWidgetRow("w", "formula-card", meta)

    @Test fun `query count counts live filtered rows in the named date range`() {
        val rows = listOf(
            tx("1", 20260401, -100, "rent"),
            tx("2", 20260430, -300, "rent"),
            tx("3", 20260501, -300, "rent"),
            tx("4", 20260415, -700, "food"),
            tx("5", 20260420, -700, "rent").copy(tombstone = true),
        )
        val meta = JSONObject("""{"queries":{"rent":{"conditions":[{"field":"category","op":"is","value":"rent"}],
            "timeFrame":{"mode":"static","start":"2026-04","end":"2026-04"}}}}""")
            .put("formula", """=QUERY("rent") / QUERY_COUNT("rent") + QUERY_COUNT("unknown")""")
        assertEquals(-200L, CoreReportEngine.compute(row(meta.toString()), rows).valueCents)
    }

    @Test fun `budget query reads signed activity and envelope balances with carryover`() {
        val march = YearMonth.of(2026, 3)
        fun month(offset: Long, rent: Long, activity: Long, balance: Long, rollover: Boolean): ActualBudgetMonth {
            val month = march.plusMonths(offset).toString()
            val category = ActualCategoryBudget(month, "rent", "Rent", "bills", "Bills", 0.0, 0.0,
                rent, activity, balance, 0, false, false, 300L, false, rollover, null, null, null)
            return ActualBudgetMonth(month, listOf(category, category.copy(categoryId = "other", groupId = "other")),
                emptyList(), 0L, emptyList(), emptyList())
        }
        val budgets = mapOf(
            march to month(0, 100, -300, -200, true),
            march.plusMonths(1) to month(1, 500, -700, -400, false),
            march.plusMonths(2) to month(2, 900, -500, 400, false),
        )
        val context = RuleContext(
            categoryNames = mapOf("rent" to "Rent", "other" to "Other"),
            categoryGroupIds = mapOf("rent" to "bills", "other" to "other"),
        )
        val meta = JSONObject("""{"queries":{"q":{"conditions":[
            {"field":"account","op":"is","value":"unrelated"},{"field":"category_group","op":"is","value":"bills"}],
            "timeFrame":{"mode":"static","start":"2026-04","end":"2026-05"}}}}""")
        fun evaluate(formula: String) = CoreReportEngine.compute(
            row(meta.put("formula", formula).toString()), emptyList(), context, budgetMonth = budgets::get,
        )

        for ((dimension, expected) in mapOf(
            "budgeted" to 1400L, "spent" to -1200L, "balance_start" to -200L,
            "balance_end" to 400L, "goal" to 600L,
        )) {
            val formula = """=BUDGET_QUERY("$dimension", QUERY_EXTRACT_CATEGORIES("q"),
                QUERY_EXTRACT_TIMEFRAME_START("q"), QUERY_EXTRACT_TIMEFRAME_END("q"))"""
            assertEquals(dimension, expected, evaluate(formula).valueCents)
        }
        assertEquals(1000L, evaluate("""=BUDGET_QUERY("budgeted", {"rent";"other"}, "2026-04", "2026-04")""").valueCents)
        for (malformed in listOf(
            """=BUDGET_QUERY("unknown", {"rent"}, "2026-04", "2026-05")""",
            """=BUDGET_QUERY("spent", {"rent"}, "2026-14", "2026-05")""",
            """=BUDGET_QUERY("spent", {"rent"}, "2026-06", "2026-05")""",
            """=QUERY_COUNT("q", "extra")""",
        )) {
            val widget = evaluate(malformed)
            assertEquals(malformed, null, widget.valueCents)
            org.junit.Assert.assertNotNull(widget.markdown)
        }
    }

    @Test fun `a sub-query with no explicit timeFrame sums all-time, not just the current month`() {
        val rows = listOf(
            tx("1", 20240115, -1_000, "groceries"),
            tx("2", 20260924, -2_000, "groceries"),
        )
        val widget = CoreReportEngine.compute(
            row("""{"formula":"=query(\"all_groceries\")",
                |"queries":{"all_groceries":{"conditions":[{"field":"category","op":"is","value":"groceries"}]}}}""".trimMargin()),
            rows, context, today = LocalDate.of(2026, 9, 24),
        )
        assertEquals(ReportWidgetKind.FORMULA, widget.kind)
        assertEquals(-3_000L, widget.valueCents)
    }

    @Test fun `an unknown query name evaluates to 0 instead of matching every current-month transaction`() {
        val rows = listOf(tx("1", 20260924, -2_000, "groceries"))
        val widget = CoreReportEngine.compute(
            row("""{"formula":"=query(\"typo\")",
                |"queries":{"all_groceries":{"conditions":[{"field":"category","op":"is","value":"groceries"}]}}}""".trimMargin()),
            rows, context, today = LocalDate.of(2026, 9, 24),
        )
        assertEquals(0L, widget.valueCents)
    }

    @Test fun `a sub-query with an explicit timeFrame mode still applies its date restriction`() {
        val rows = listOf(
            tx("1", 20240115, -1_000, "groceries"),
            tx("2", 20260924, -2_000, "groceries"),
        )
        val widget = CoreReportEngine.compute(
            row("""{"formula":"=query(\"sep_groceries\")",
                |"queries":{"sep_groceries":{"conditions":[{"field":"category","op":"is","value":"groceries"}],
                |"timeFrame":{"mode":"static","start":"2026-09","end":"2026-09"}}}}""".trimMargin()),
            rows, context, today = LocalDate.of(2026, 9, 24),
        )
        assertEquals(-2_000L, widget.valueCents)
    }
}

/**
 * PWA (`calendar-spreadsheet.ts`) and Actuali's `CalendarEngine` both widen the resolved time frame
 * to whole calendar months before filtering transactions; a non-month-aligned resolved range (a
 * `static` range with day-level bounds, or `yearToDate`/`priorYearToDate` ending at `today`) must
 * not drop transactions outside the literal range but inside the containing month (actua#545).
 */
class CalendarTest {
    private val context = RuleContext()

    private fun tx(id: String, date: Int, amount: Long) = ActualTransaction(
        id, "a", date, amount, null, null, null, null, null, false, false, null, false, null, false, null, null, null, null)

    private fun row(meta: String? = null) = DashboardWidgetRow("w", "calendar-card", meta)

    @Test fun `widens a static day-level range to whole calendar months before filtering`() {
        val rows = listOf(
            tx("1", 20240105, 50000),
            tx("2", 20240220, -30000),
        )
        val widget = CoreReportEngine.compute(
            row("""{"timeFrame":{"mode":"static","start":"2024-01-15","end":"2024-02-10"}}"""),
            rows, context,
        )
        assertEquals(ReportWidgetKind.CALENDAR, widget.kind)
        assertEquals(50000L, widget.valueCents)
        assertEquals(30000L, widget.comparisonCents)
        assertEquals(2, widget.points.size)
    }

    @Test fun `widens yearToDate's today-bounded end to the end of the current month`() {
        val rows = listOf(tx("1", 20260930, 40000))
        val widget = CoreReportEngine.compute(
            row("""{"timeFrame":{"mode":"yearToDate"}}"""),
            rows, context, today = LocalDate.of(2026, 9, 24),
        )
        assertEquals(ReportWidgetKind.CALENDAR, widget.kind)
        assertEquals(40000L, widget.valueCents)
        assertEquals(1, widget.points.size)
    }
}

/** Upstream `calculateTimeRange` (`reportRanges.ts`) and the per-card default time frames (actua#948). */
class TimeFrameTest {
    private val today = LocalDate.of(2026, 8, 20)

    private fun range(meta: String?, type: String = "net-worth-card", latest: LocalDate? = null) =
        CoreReportEngine.timeFrame(meta?.let(::JSONObject), today, CoreReportEngine.defaultTimeFrame(type, today), latest)

    private fun tx(id: String, date: Int, amount: Long) = ActualTransaction(
        id, "a", date, amount, null, null, null, null, null, false, false, null, false, null, false, null, null, null, null)

    @Test fun `a card without a time frame or default covers the last 6 months`() {
        assertEquals(LocalDate.of(2026, 3, 1) to LocalDate.of(2026, 8, 31), range(null))
        assertEquals(LocalDate.of(2026, 3, 1) to LocalDate.of(2026, 8, 31), range(null, "sankey-card"))
    }

    @Test fun `card defaults match upstream`() {
        assertEquals(LocalDate.of(2026, 8, 1) to LocalDate.of(2026, 8, 31), range(null, "summary-card"))
        assertEquals(LocalDate.of(2026, 8, 1) to LocalDate.of(2026, 8, 31), range(null, "calendar-card"))
        assertEquals(LocalDate.of(2026, 8, 1) to LocalDate.of(2026, 8, 31), range(null, "cash-flow-card"))
        assertEquals(LocalDate.of(2026, 8, 1) to LocalDate.of(2027, 7, 31), range(null, "balance-forecast-card"))
    }

    @Test fun `a time frame without a mode slides`() {
        assertEquals(LocalDate.of(2026, 6, 1) to LocalDate.of(2026, 8, 31),
            range("""{"start":"2025-01","end":"2025-03"}"""))
    }

    @Test fun `quarter modes resolve to quarter bounds`() {
        assertEquals(LocalDate.of(2026, 7, 1) to LocalDate.of(2026, 9, 30), range("""{"mode":"currentQuarter"}"""))
        assertEquals(LocalDate.of(2026, 4, 1) to LocalDate.of(2026, 6, 30), range("""{"mode":"previousQuarter"}"""))
    }

    @Test fun `a day-shaped sliding window keeps its width in days and ends today`() {
        assertEquals(LocalDate.of(2026, 7, 22) to today,
            range("""{"mode":"sliding-window","start":"2025-01-01","end":"2025-01-30"}"""))
    }

    @Test fun `a reversed sliding window stays reversed`() {
        assertEquals(LocalDate.of(2026, 8, 1) to LocalDate.of(2026, 6, 30),
            range("""{"mode":"sliding-window","start":"2025-03","end":"2025-01"}"""))
    }

    @Test fun `full extends to the latest transaction's month when it is in the future`() {
        assertEquals(LocalDate.of(2024, 1, 1) to LocalDate.of(2026, 8, 31), range("""{"mode":"full","start":"2024-01"}"""))
        assertEquals(LocalDate.of(2024, 1, 1) to LocalDate.of(2026, 10, 31),
            range("""{"mode":"full","start":"2024-01"}""", latest = LocalDate.of(2026, 10, 3)))
    }

    @Test fun `static and calendar modes keep their bounds`() {
        assertEquals(LocalDate.of(2026, 1, 15) to LocalDate.of(2026, 2, 28),
            range("""{"mode":"static","start":"2026-01-15","end":"2026-02"}"""))
        assertEquals(LocalDate.of(2026, 1, 1) to LocalDate.of(2026, 8, 31), range("""{"mode":"yearToDate"}"""))
        assertEquals(LocalDate.of(2025, 1, 1) to LocalDate.of(2025, 8, 20), range("""{"mode":"priorYearToDate"}"""))
        assertEquals(LocalDate.of(2026, 7, 1) to LocalDate.of(2026, 7, 31), range("""{"mode":"lastMonth"}"""))
        assertEquals(LocalDate.of(2025, 1, 1) to LocalDate.of(2025, 12, 31), range("""{"mode":"lastYear"}"""))
    }

    @Test fun `a cash flow card without a time frame only counts this month`() {
        val widget = CoreReportEngine.compute(
            DashboardWidgetRow("w", "cash-flow-card", null),
            listOf(tx("old", 20260410, -1_000), tx("now", 20260805, -2_000)), today = today,
        )
        assertEquals(-2_000L, widget.valueCents)
    }

    private val periodRows = listOf(
        tx("before", 20260710, -1_000), tx("julPeriod", 20260726, -2_000), tx("augPeriod", 20260805, -3_000),
    )

    @Test fun `cash flow and summary default to the pay period when a start day is set`() {
        // today 2026-08-20, start day 25: the period is 2026-07-25..2026-08-24.
        val cash = CoreReportEngine.compute(
            DashboardWidgetRow("w", "cash-flow-card", null), periodRows, today = today, monthStart = MonthStartRule(25))
        assertEquals(-5_000L, cash.valueCents)
        assertEquals(1, cash.points.size)
        assertEquals(20260725, cash.points.single().drillDownQuery?.startDate)
        assertEquals(20260820, cash.points.single().drillDownQuery?.endDate)
        val summary = CoreReportEngine.compute(
            DashboardWidgetRow("w", "summary-card", null), periodRows, today = today, monthStart = MonthStartRule(25))
        assertEquals(-5_000L, summary.valueCents)
    }

    @Test fun `a stored time frame and start day 1 keep calendar months`() {
        val stored = DashboardWidgetRow("w", "cash-flow-card", """{"timeFrame":{"mode":"static","start":"2026-07","end":"2026-08"}}""")
        assertEquals(-6_000L, CoreReportEngine.compute(stored, periodRows, today = today, monthStart = MonthStartRule(25)).valueCents)
        assertEquals(-3_000L, CoreReportEngine.compute(
            DashboardWidgetRow("w", "cash-flow-card", null), periodRows, today = today, monthStart = MonthStartRule(1)).valueCents)
    }

    private fun periodCard(type: String, frame: String?, rows: List<ActualTransaction>, on: LocalDate, rule: MonthStartRule) =
        CoreReportEngine.compute(
            DashboardWidgetRow("w", type, frame?.let { """{"timeFrame":$it}""" }), rows, today = on, monthStart = rule)

    @Test fun `a saved 3-month sliding window on cash flow and summary becomes the last 3 pay periods`() {
        // today 2026-08-20, start day 25: the periods are 05-25..06-24, 06-25..07-24 and 07-25..08-24 (up to today).
        val rows = listOf(
            tx("before", 20260510, -500), tx("a", 20260526, -1_000), tx("b", 20260626, -2_000),
            tx("c1", 20260726, -4_000), tx("c2", 20260805, -8_000),
        )
        val frame = """{"mode":"sliding-window","start":"2026-06","end":"2026-08"}"""
        val cash = periodCard("cash-flow-card", frame, rows, today, MonthStartRule(25))
        assertEquals(listOf("2026-05", "2026-06", "2026-07"), cash.points.map { it.period })
        assertEquals(listOf(1_000L, 2_000L, 12_000L), cash.points.map { it.secondaryCents })
        assertEquals(listOf(20260525, 20260625, 20260725), cash.points.map { it.drillDownQuery?.startDate })
        assertEquals(listOf(20260624, 20260724, 20260820), cash.points.map { it.drillDownQuery?.endDate })
        assertEquals(-15_000L, cash.valueCents)
        assertEquals(-15_000L, periodCard("summary-card", frame, rows, today, MonthStartRule(25)).valueCents)
    }

    @Test fun `last month on cash flow and summary is the previous pay period`() {
        val rows = listOf(tx("b", 20260626, -2_000), tx("c", 20260805, -8_000), tx("edge", 20260724, -300))
        val cash = periodCard("cash-flow-card", """{"mode":"lastMonth"}""", rows, today, MonthStartRule(25))
        assertEquals(1, cash.points.size)
        assertEquals(20260625, cash.points.single().drillDownQuery?.startDate)
        assertEquals(20260724, cash.points.single().drillDownQuery?.endDate)
        assertEquals(-2_300L, cash.valueCents)
        assertEquals(-2_300L, periodCard("summary-card", """{"mode":"lastMonth"}""", rows, today, MonthStartRule(25)).valueCents)
    }

    @Test fun `the pay periods follow the working day adjustment for a Friday and Saturday weekend`() {
        // Sep 25 2026 is a Friday, so with "previous working day" that period starts Thursday Sep 24.
        val rule = MonthStartRule(25, StartDayAdjustment.PREVIOUS_WORKING_DAY, setOf(java.time.DayOfWeek.FRIDAY, java.time.DayOfWeek.SATURDAY))
        val on = LocalDate.of(2026, 10, 25)
        val rows = listOf(
            tx("out", 20260824, -100), tx("a1", 20260825, -1_000), tx("a2", 20260923, -2_000),
            tx("b1", 20260924, -4_000), tx("b2", 20261024, -8_000), tx("c", 20261025, -16_000),
        )
        val frame = """{"mode":"sliding-window","start":"2026-08","end":"2026-10"}"""
        val cash = periodCard("cash-flow-card", frame, rows, on, rule)
        assertEquals(listOf("2026-08", "2026-09", "2026-10"), cash.points.map { it.period })
        assertEquals(listOf(3_000L, 12_000L, 16_000L), cash.points.map { it.secondaryCents })
        assertEquals(listOf(20260825, 20260924, 20261025), cash.points.map { it.drillDownQuery?.startDate })
        assertEquals(listOf(20260923, 20261024, 20261025), cash.points.map { it.drillDownQuery?.endDate })
        assertEquals(-31_000L, periodCard("summary-card", frame, rows, on, rule).valueCents)
    }

    @Test fun `saved ranges that are not month-shaped and start day 1 keep calendar months`() {
        val rows = listOf(tx("a", 20260526, -1_000), tx("b", 20260626, -2_000), tx("c", 20260805, -8_000))
        val sliding = """{"mode":"sliding-window","start":"2026-06","end":"2026-08"}"""
        // Start day 1 with no adjustment: calendar months June, July and August.
        val calendar = periodCard("cash-flow-card", sliding, rows, today, MonthStartRule(1))
        assertEquals(listOf("2026-06", "2026-07", "2026-08"), calendar.points.map { it.period })
        assertEquals(-10_000L, calendar.valueCents)
        // A year-to-date range is not month-shaped, so it keeps its meaning even with a start day.
        val ytd = periodCard("cash-flow-card", """{"mode":"yearToDate"}""", rows, today, MonthStartRule(25))
        assertEquals(-11_000L, ytd.valueCents)
    }

    @Test fun `a net worth card without a time frame charts the last 6 months`() {
        val widget = CoreReportEngine.compute(
            DashboardWidgetRow("w", "net-worth-card", null),
            listOf(tx("old", 20260410, 1_000), tx("now", 20260805, 2_000)), today = today,
        )
        assertEquals(listOf("2026-03-31", "2026-04-30", "2026-05-31", "2026-06-30", "2026-07-31", "2026-08-31"),
            widget.points.map { it.period })
        assertEquals(3_000L, widget.valueCents)
    }

    @Test fun `a day-shaped sliding window widens to whole months for a card`() {
        val widget = CoreReportEngine.compute(
            DashboardWidgetRow("w", "cash-flow-card",
                """{"timeFrame":{"mode":"sliding-window","start":"2025-01-01","end":"2025-01-30"}}"""),
            listOf(tx("july", 20260702, -1_000), tx("august", 20260805, -2_000)), today = today,
        )
        assertEquals(-3_000L, widget.valueCents)
    }
}

/** Upstream `CustomReportListCards`: a widget whose saved report is gone shows a placeholder (actua#949). */
class MissingCustomReportTest {
    private val today = LocalDate.of(2026, 8, 20)

    private fun tx(id: String, date: Int, amount: Long) = ActualTransaction(
        id, "a", date, amount, null, null, null, null, null, false, false, null, false, null, false, null, null, null, null)

    private fun widgets(savedReports: List<SavedReportRow>) = CoreReportEngine.dashboards(
        pages = emptyList(),
        widgets = { listOf(DashboardWidgetRow("w", "custom-report", """{"id":"r1"}""")) },
        transactions = listOf(tx("spent", 20260805, -2_000)),
        accounts = emptyList(), groups = emptyList(), savedReports = savedReports, today = today,
    ).single().widgets

    @Test fun `a widget for a deleted saved report shows no totals`() {
        val widget = widgets(emptyList()).single()
        assertEquals(ReportWidgetKind.MISSING_REPORT, widget.kind)
        assertEquals("This custom report has been deleted.", widget.markdown)
        assertEquals(null, widget.valueCents)
        assertEquals(0, widget.categories.size + widget.points.size)
    }

    @Test fun `a widget for a live saved report still renders it`() {
        val report = SavedReportRow("r1", "Spending", null, null, false, "This month", "Category", "Payment",
            false, false, true, null, "BarGraph", null, "and", "Monthly")
        val widget = widgets(listOf(report)).single()
        assertEquals(ReportWidgetKind.CUSTOM_REPORT, widget.kind)
        assertEquals("Spending", widget.name)
    }
}

/** Upstream `calculateGraphData` granularity and leading periods (actua#955). */
class AgeOfMoneyGranularityTest {
    private fun tx(id: String, date: Int, amount: Long) = ActualTransaction(
        id, "a", date, amount, null, null, null, null, null, false, false, null, false, null, false, null, null, null, null)
    // Income on Sep 1, spending on Sep 3 (2 days old) and Sep 10 (9 days old).
    private val rows = listOf(tx("in", 20260901, 10_000), tx("e1", 20260903, -1_000), tx("e2", 20260910, -1_000))
    private val today = LocalDate.of(2026, 9, 12)

    private fun points(granularity: String?, timeFrame: String = """{"mode":"static","start":"2026-08","end":"2026-09"}""") =
        CoreReportEngine.compute(
            DashboardWidgetRow("w", "age-of-money-card",
                """{"timeFrame":$timeFrame${granularity?.let { ""","granularity":"$it"""" } ?: ""}}"""),
            rows, today = today,
        ).points.map { it.period to it.primaryCents }

    @Test fun `monthly periods before the first age are omitted`() {
        assertEquals(listOf("2026-09" to 6L), points(null))
    }

    @Test fun `monthly periods run through the range's end month`() {
        assertEquals(listOf("2026-09" to 6L, "2026-10" to 6L),
            points("monthly", """{"mode":"static","start":"2026-09","end":"2026-10"}"""))
    }

    @Test fun `weekly periods start on monday and stop at today`() {
        assertEquals(listOf("2026-08-31" to 2L, "2026-09-07" to 6L), points("weekly"))
    }

    @Test fun `daily periods carry the rolling average forward`() {
        val daily = points("daily")
        assertEquals("2026-09-03" to 2L, daily.first())
        assertEquals("2026-09-12" to 6L, daily.last())
        assertEquals(10, daily.size)
    }
}

/** Upstream `createBudgetAnalysisSpreadsheet` category selection (actua#956). */
class BudgetAnalysisCategoryTest {
    private val today = LocalDate.of(2026, 5, 20)
    private val timeFrame = """"timeFrame":{"mode":"static","start":"2026-05","end":"2026-05"}"""

    private fun category(id: String, budgeted: Long, hidden: Boolean = false, groupHidden: Boolean = false) =
        com.azimulkabir.actua.data.budget.model.ActualCategoryBudget(
            "2026-05", id, id, "group", "Group", 1.0, 1.0, budgeted, 0, budgeted, 0,
            hidden, groupHidden, null, false, false, null, null, null,
        )

    private val month = com.azimulkabir.actua.data.budget.model.ActualBudgetMonth(
        "2026-05",
        listOf(category("food", 1_000), category("rent", 2_000)),
        emptyList(), null,
        // A visible category in a hidden group, and a hidden category.
        listOf(category("travel", 400, groupHidden = true), category("gifts", 500, hidden = true)),
        emptyList(),
    )

    private fun budgeted(meta: String) = CoreReportEngine.compute(
        DashboardWidgetRow("w", "budget-analysis-card", meta), emptyList(),
        budgetMonth = { month }, today = today,
    ).points.single().primaryCents

    @Test fun `a hidden category and a category in a hidden group are left out unless hidden ones are shown`() {
        assertEquals(3_000L, budgeted("{$timeFrame}"))
        assertEquals(3_900L, budgeted("""{$timeFrame,"showHiddenCategories":true}"""))
    }

    @Test fun `the first month's overspending adjustment comes from the month before the range`() {
        fun cat(available: Long, carryover: Boolean) =
            com.azimulkabir.actua.data.budget.model.ActualCategoryBudget(
                "2026-05", "gas", "gas", "group", "Group", 1.0, 1.0, 0, 0, available, 0,
                false, false, null, false, carryover, null, null, null,
            )
        fun overspending(carryover: Boolean) = CoreReportEngine.compute(
            DashboardWidgetRow("w", "budget-analysis-card", "{$timeFrame}"), emptyList(),
            budgetMonth = { m ->
                month.copy(month = m.toString(), categories = listOf(cat(if (m.toString() == "2026-04") -700 else 0, carryover)))
            },
            today = today,
        ).points.single().overspendingCents
        assertEquals(700L, overspending(carryover = false))
        assertEquals(0L, overspending(carryover = true))
    }

    @Test fun `an unsupported condition operator matches no category`() {
        assertEquals(0L, budgeted(
            """{$timeFrame,"conditions":[{"field":"category","op":"gt","value":"food"}]}"""))
        assertEquals(1_000L, budgeted(
            """{$timeFrame,"conditionsOp":"or","conditions":[{"field":"category","op":"gt","value":"x"},""" +
                """{"field":"category","op":"is","value":"food"}]}"""))
    }
}

/** Upstream `projectTrackingBudgetForecast` for a Balance Forecast with `source = tracking-budget` (actua#958). */
class TrackingBudgetForecastTest {
    private val today = LocalDate.of(2026, 5, 20)
    private val context = RuleContext(offBudgetAccountIds = setOf("house"))
    private val balances = mapOf("checking" to 1_000L, "house" to 500L)
    private val meta = """{"source":"tracking-budget","timeFrame":{"mode":"static","start":"2026-05","end":"2026-06"}}"""

    private fun expense(month: String, id: String, budgeted: Long, hidden: Boolean = false) =
        com.azimulkabir.actua.data.budget.model.ActualCategoryBudget(
            month, id, id, "g", "G", 1.0, 1.0, budgeted, 0, budgeted, 0, hidden, false, null, false, false, null, null, null,
        )

    private fun month(month: YearMonth, tracking: Boolean) = com.azimulkabir.actua.data.budget.model.ActualBudgetMonth(
        month.toString(),
        listOf(expense(month.toString(), "rent", 200)),
        listOf(com.azimulkabir.actua.data.budget.model.ActualIncomeBudget(month.toString(), "salary", "Salary", "Income", 1.0, 300, 0, false, false)),
        if (tracking) null else 0L,
        listOf(expense(month.toString(), "gifts", 50, hidden = true)),
        emptyList(),
    )

    private fun forecast(meta: String, tracking: Boolean) = CoreReportEngine.compute(
        DashboardWidgetRow("bf", "balance-forecast-card", meta), emptyList(), context,
        today = today, accountBalances = balances, budgetMonth = { month(it, tracking) },
    )

    @Test fun `a tracking budget forecast adds each month's budgeted income minus expenses to on-budget balances`() {
        val widget = forecast(meta, tracking = true)
        assertEquals(listOf("2026-05" to 1_050L, "2026-06" to 1_100L), widget.points.map { it.period to it.primaryCents })
        assertEquals(1_100L, widget.valueCents)
        assertEquals(1_050L, widget.comparisonCents)
        assertEquals("Forecast = starting balance + budgeted income - budgeted expenses", widget.subtitle)
    }

    @Test fun `an envelope budget or another source uses the schedule forecast`() {
        assertEquals("No scheduled transactions in this range", forecast(meta, tracking = false).subtitle)
        assertEquals("No scheduled transactions in this range",
            forecast(meta.replace("tracking-budget", "schedules"), tracking = true).subtitle)
    }
}
