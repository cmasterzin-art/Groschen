package com.azimulkabir.actua.data.reports

import com.azimulkabir.actua.data.home.MonthStartRule
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class SavedReportEngineTest {
    private fun row(range: String?, static: Boolean = false, start: String? = null, end: String? = null) =
        SavedReportRow("r", "R", start, end, static, range, "Category", "Payment", false, false, true, null,
            "DonutGraph", null, "and", "Monthly")

    @Test fun `a report grouped by tag splits spending by tag without double counting`() {
        // Upstream 26.11 tagGroups.test.ts data (#1415): the groups add up to the report total of 210.
        fun tx(id: String, amount: Long, notes: String?) = com.azimulkabir.actua.data.budget.model.ActualTransaction(
            id, "a", 20260115, amount, null, null, null, null, notes, false, false, null, false, null, false, null, null, null, null)
        val rows = listOf(
            tx("1", 125, "#red #circle #red"), tx("2", 75, "#red #unmanaged"), tx("3", 50, "#redder and ##red"), tx("4", -40, null),
        )
        val account = com.azimulkabir.actua.data.budget.model.ActualAccount(
            "a", "Checking", com.azimulkabir.actua.data.budget.model.ActualAccountType.CHECKING, false, false, 1.0, 0)
        val tags = listOf(
            com.azimulkabir.actua.data.budget.model.ActualTag("red-id", "red"),
            com.azimulkabir.actua.data.budget.model.ActualTag("circle-id", "circle"),
        )
        val report = SavedReportRow("r", "R", "2026-01", "2026-01", true, null, "Tag", "Net", false, false, true, null,
            "BarGraph", null, "and", "Monthly")
        val widget = SavedReportEngine.compute(
            report, rows, listOf(account), emptyList(), LocalDate.of(2026, 3, 1),
            shared = SavedReportEngine.Shared(rows, listOf(account), emptyList(), tags = tags),
        )
        assertEquals(
            mapOf("#circle + #red" to 125L, "#red" to 75L, "Untagged" to 10L),
            widget.categories.associate { it.name to it.spentCents },
        )
        assertEquals(210L, widget.valueCents)
        // Largest first by default; the combined bucket is not a category.
        assertEquals(listOf("#circle + #red", "#red", "Untagged"), widget.categories.map { it.name })
    }

    @Test fun `show empty lists every tag and Untagged at zero and a selected scope limits the tags`() {
        fun tx(id: String, amount: Long, notes: String?) = com.azimulkabir.actua.data.budget.model.ActualTransaction(
            id, "a", 20260115, amount, null, null, null, null, notes, false, false, null, false, null, false, null, null, null, null)
        val rows = listOf(tx("1", 100, "#red"))
        val account = com.azimulkabir.actua.data.budget.model.ActualAccount(
            "a", "Checking", com.azimulkabir.actua.data.budget.model.ActualAccountType.CHECKING, false, false, 1.0, 0)
        val tags = listOf(
            com.azimulkabir.actua.data.budget.model.ActualTag("red-id", "red"),
            com.azimulkabir.actua.data.budget.model.ActualTag("circle-id", "circle"),
        )
        val base = SavedReportRow("r", "R", "2026-01", "2026-01", true, null, "Tag", "Net", false, false, true, null,
            "BarGraph", null, "and", "Monthly", sortBy = "budget", showEmpty = true)
        fun names(report: SavedReportRow) = SavedReportEngine.compute(
            report, rows, listOf(account), emptyList(), LocalDate.of(2026, 3, 1),
            shared = SavedReportEngine.Shared(rows, listOf(account), emptyList(), tags = tags),
        ).categories.map { it.name }
        assertEquals(listOf("#red", "#circle", "Untagged"), names(base))
        val scoped = base.copy(metadata = """{"tagScope":{"mode":"selected","tagIds":["circle-id"]}}""")
        // #red is out of scope, so its transaction is Untagged.
        assertEquals(listOf("#circle", "Untagged"), names(scoped))
    }

    @Test fun `relative ranges resolve from today`() {
        val today = LocalDate.of(2026, 9, 22)
        assertEquals(LocalDate.of(2026, 6, 1) to LocalDate.of(2026, 8, 31), SavedReportEngine.dateRange(row("Last 3 months"), today))
        assertEquals(LocalDate.of(2026, 1, 1) to today, SavedReportEngine.dateRange(row("Year to date"), today))
    }

    @Test fun `include_current extends last-N ranges through the current interval`() {
        // Upstream getLiveRange: "Last 6 months" with include_current spans Mar-Sep, not Mar-Aug (actua#637).
        val today = LocalDate.of(2026, 9, 27)
        val included = row("Last 6 months").copy(includeCurrent = true)
        assertEquals(LocalDate.of(2026, 3, 1) to LocalDate.of(2026, 8, 31), SavedReportEngine.dateRange(row("Last 6 months"), today))
        assertEquals(LocalDate.of(2026, 3, 1) to LocalDate.of(2026, 9, 30), SavedReportEngine.dateRange(included, today))
        assertEquals(LocalDate.of(2026, 8, 1) to LocalDate.of(2026, 9, 30),
            SavedReportEngine.dateRange(row("Last month").copy(includeCurrent = true), today))
        // Sunday-start weeks: today is Sunday 2026-09-27.
        assertEquals(LocalDate.of(2026, 9, 20) to LocalDate.of(2026, 9, 26), SavedReportEngine.dateRange(row("Last week"), today))
        assertEquals(LocalDate.of(2026, 9, 20) to LocalDate.of(2026, 10, 3),
            SavedReportEngine.dateRange(row("Last week").copy(includeCurrent = true), today))
    }

    @Test fun `week, quarter and 30-day presets resolve live instead of falling back to stored dates`() {
        val today = LocalDate.of(2026, 9, 23)
        val stale = { range: String -> row(range, start = "2025-01", end = "2025-01") }
        assertEquals(LocalDate.of(2026, 9, 20) to LocalDate.of(2026, 9, 26), SavedReportEngine.dateRange(stale("This week"), today))
        assertEquals(LocalDate.of(2026, 9, 13) to LocalDate.of(2026, 9, 19), SavedReportEngine.dateRange(stale("Last week"), today))
        assertEquals(LocalDate.of(2026, 7, 1) to LocalDate.of(2026, 9, 30), SavedReportEngine.dateRange(stale("Current quarter"), today))
        assertEquals(LocalDate.of(2026, 4, 1) to LocalDate.of(2026, 6, 30), SavedReportEngine.dateRange(stale("Previous quarter"), today))
        assertEquals(LocalDate.of(2026, 8, 25) to today, SavedReportEngine.dateRange(stale("Last 30 days"), today))
    }

    @Test fun `static ranges use stored month bounds`() {
        val r = SavedReportEngine.dateRange(row(null, true, "2026-02", "2026-03"), LocalDate.of(2026, 9, 22))
        assertEquals(LocalDate.of(2026, 2, 1) to LocalDate.of(2026, 3, 31), r)
    }

    @Test fun `balance types map upstream's stored keys and format literals`() {
        // Upstream ReportOptions.ts balanceTypeOptions: key -> format (actua#646).
        mapOf(
            "Payment" to ReportBalanceType.DEBTS, "totalDebts" to ReportBalanceType.DEBTS,
            "Deposit" to ReportBalanceType.ASSETS, "totalAssets" to ReportBalanceType.ASSETS,
            "Net" to ReportBalanceType.NET, "totalTotals" to ReportBalanceType.NET,
            "Net Payment" to ReportBalanceType.NET_DEBTS, "netDebts" to ReportBalanceType.NET_DEBTS,
            "Net Deposit" to ReportBalanceType.NET_ASSETS, "netAssets" to ReportBalanceType.NET_ASSETS,
            "Budgeted" to ReportBalanceType.BUDGETED, "totalBudgeted" to ReportBalanceType.BUDGETED,
            "" to ReportBalanceType.DEBTS,
        ).forEach { (stored, expected) -> assertEquals(stored, expected, SavedReportEngine.balanceType(stored)) }
    }

    @Test fun `a period start day shifts the month presets to pay periods`() {
        val today = LocalDate.of(2026, 9, 22)
        fun range(r: SavedReportRow) = SavedReportEngine.dateRange(r, today, monthStart = MonthStartRule(25))
        assertEquals(LocalDate.of(2026, 8, 25) to LocalDate.of(2026, 9, 24), range(row("This month")))
        assertEquals(LocalDate.of(2026, 7, 25) to LocalDate.of(2026, 8, 24), range(row("Last month")))
        assertEquals(LocalDate.of(2026, 5, 25) to LocalDate.of(2026, 8, 24), range(row("Last 3 months")))
        assertEquals(LocalDate.of(2026, 5, 25) to LocalDate.of(2026, 9, 24), range(row("Last 3 months").copy(includeCurrent = true)))
    }

    @Test fun `start day 1 and static ranges are unchanged`() {
        val today = LocalDate.of(2026, 9, 22)
        assertEquals(SavedReportEngine.dateRange(row("Last 3 months"), today),
            SavedReportEngine.dateRange(row("Last 3 months"), today, monthStart = MonthStartRule(1)))
        val static = row(null, static = true, start = "2026-01-10", end = "2026-02-09")
        assertEquals(LocalDate.of(2026, 1, 10) to LocalDate.of(2026, 2, 9), SavedReportEngine.dateRange(static, today, monthStart = MonthStartRule(25)))
        assertEquals(LocalDate.of(2026, 9, 1) to LocalDate.of(2026, 9, 30),
            SavedReportEngine.dateRange(row("This month"), today))
    }

    @Test fun `a start day past a short month uses its last day`() {
        val today = LocalDate.of(2027, 3, 2)
        assertEquals(LocalDate.of(2027, 2, 28) to LocalDate.of(2027, 3, 30),
            SavedReportEngine.dateRange(row("This month"), today, monthStart = MonthStartRule(31)))
    }
}

/**
 * Regression coverage for https://github.com/azimul-kabir/actua/issues/646: upstream's
 * `totalTotals`/`netAssets`/`netDebts` (recalculate.ts, custom-spreadsheet.ts, filterEmptyRows.ts).
 */
class SavedReportNetBalanceTest {
    private val accounts = listOf(
        com.azimulkabir.actua.data.budget.model.ActualAccount("a", "A", com.azimulkabir.actua.data.budget.model.ActualAccountType.CHECKING, false, false, 0.0, 0),
    )
    private val groups = listOf(
        com.azimulkabir.actua.data.budget.model.ActualCategoryGroup("gi", "Income", true, false, 1.0,
            listOf(com.azimulkabir.actua.data.budget.model.ActualCategory("pay", "Pay", "gi", true, false, 1.0))),
        com.azimulkabir.actua.data.budget.model.ActualCategoryGroup("ge", "Bills", false, false, 2.0,
            listOf(
                com.azimulkabir.actua.data.budget.model.ActualCategory("groceries", "Groceries", "ge", false, false, 1.0),
                com.azimulkabir.actua.data.budget.model.ActualCategory("rent", "Rent", "ge", false, false, 2.0),
            )),
    )
    private fun tx(id: String, date: Int, amount: Long, cat: String) = com.azimulkabir.actua.data.budget.model.ActualTransaction(
        id, "a", date, amount, null, null, cat, null, null, false, false, null, false, null, false, null, null, null, null)
    private val today = LocalDate.of(2026, 3, 15)
    private fun saved(balanceType: String, graphType: String = "BarGraph", mode: String = "total") =
        SavedReportRow("r", "R", "2026-01", "2026-02", true, null, "Category", balanceType, false, false, true,
            null, graphType, null, "and", "Monthly", mode = mode)

    // Jan nets +185,000 (pay 300,000, rent -100,000, groceries -20,000 with a 5,000 refund);
    // Feb nets -110,000. The whole range nets +75,000.
    private val rows = listOf(
        tx("1", 20260105, 300000, "pay"), tx("2", 20260106, -100000, "rent"),
        tx("3", 20260107, -20000, "groceries"), tx("4", 20260108, 5000, "groceries"),
        tx("5", 20260205, -100000, "rent"), tx("6", 20260210, -10000, "groceries"),
    )
    private fun compute(row: SavedReportRow, transactions: List<com.azimulkabir.actua.data.budget.model.ActualTransaction> = rows) =
        SavedReportEngine.compute(row, transactions, accounts, groups, today)

    @Test fun `Net is the signed sum per group, per interval and overall`() {
        val w = compute(saved("Net"))
        assertEquals(75000L, w.valueCents)
        assertEquals(
            setOf("Pay" to 300000L, "Rent" to -200000L, "Groceries" to -25000L),
            w.categories.map { it.name to it.spentCents }.toSet(),
        )
        assertEquals(listOf(185000L, -110000L), w.points.map { it.primaryCents })
    }

    @Test fun `Net Deposit keeps positive nets and sums per-interval clamped totals`() {
        val w = compute(saved("Net Deposit"))
        // Rent and Groceries net negative, so upstream's filterEmptyRows hides them.
        assertEquals(listOf("Pay" to 300000L), w.categories.map { it.name to it.spentCents })
        assertEquals(listOf(185000L, 0L), w.points.map { it.primaryCents })
        // max(185,000, 0) + max(-110,000, 0), not max(75,000, 0).
        assertEquals(185000L, w.valueCents)
    }

    @Test fun `Net Payment keeps negative nets, netting refunds, and sums per-interval clamped totals`() {
        val w = compute(saved("Net Payment"))
        // Groceries nets its refund (-30,000 + 5,000); Payment (DEBTS) would have ignored it.
        assertEquals(
            listOf("Rent" to -200000L, "Groceries" to -25000L),
            w.categories.map { it.name to it.spentCents },
        )
        assertEquals(listOf(0L, -110000L), w.points.map { it.primaryCents })
        assertEquals(-110000L, w.valueCents)
        assertEquals(listOf("3", "4", "6"), w.categories.first { it.name == "Groceries" }.transactionIds.sorted())
    }

    @Test fun `a group that nets to zero stays in Net but drops out of Net Deposit and Net Payment`() {
        val wash = listOf(tx("1", 20260105, -500, "groceries"), tx("2", 20260106, 500, "groceries"))
        assertEquals(listOf("Groceries" to 0L), compute(saved("Net"), wash).categories.map { it.name to it.spentCents })
        assertEquals(emptyList<String>(), compute(saved("Net Deposit"), wash).categories.map { it.name })
        assertEquals(emptyList<String>(), compute(saved("Net Payment"), wash).categories.map { it.name })
    }

    @Test fun `Net Deposit and Net Payment summaries total and average the per-interval clamped nets`() {
        val deposit = compute(saved("Net Deposit")).summary!!
        assertEquals(com.azimulkabir.actua.model.ReportSummaryKind.NET_DEPOSIT, deposit.kind)
        assertEquals(185000L to 92500L, deposit.totalCents to deposit.averageCents)
        val payment = compute(saved("Net Payment")).summary!!
        assertEquals(com.azimulkabir.actua.model.ReportSummaryKind.NET_PAYMENT, payment.kind)
        assertEquals(-110000L to -55000L, payment.totalCents to payment.averageCents)
    }

    @Test fun `stacked Net Payment clamps each group's net per interval`() {
        val stackedRows = listOf(
            tx("1", 20260105, 3000, "groceries"), tx("2", 20260106, -1000, "rent"),
            tx("3", 20260210, -10000, "groceries"),
        )
        val w = compute(saved("Net Payment", graphType = "StackedBarGraph", mode = "time"), stackedRows)
        val jan = w.points.first { it.period == "2026-01" }.segments.associate { it.name to it.spentCents }
        val feb = w.points.first { it.period == "2026-02" }.segments.associate { it.name to it.spentCents }
        // Groceries' January refund nets positive, so it contributes nothing to that month's payments.
        assertEquals(mapOf("Groceries" to 0L, "Rent" to -1000L), jan)
        assertEquals(mapOf("Groceries" to -10000L, "Rent" to 0L), feb)
        // The total clamps each interval's net across all groups: January nets +2,000, so only
        // February's -10,000 counts, even though Rent's January segment shows -1,000.
        assertEquals(-10000L, w.valueCents)
    }
}

/** Regression coverage for https://github.com/azimul-kabir/actua/issues/546. */
class SavedReportBudgetedTest {
    private val groups = listOf(
        com.azimulkabir.actua.data.budget.model.ActualCategoryGroup("gi", "Income", true, false, 1.0,
            listOf(com.azimulkabir.actua.data.budget.model.ActualCategory("pay", "Pay", "gi", true, false, 1.0))),
        com.azimulkabir.actua.data.budget.model.ActualCategoryGroup("ge", "Bills", false, false, 2.0,
            listOf(
                com.azimulkabir.actua.data.budget.model.ActualCategory("groceries", "Groceries", "ge", false, false, 1.0),
                com.azimulkabir.actua.data.budget.model.ActualCategory("rent", "Rent", "ge", false, false, 2.0),
            )),
    )
    private val accounts = listOf(
        com.azimulkabir.actua.data.budget.model.ActualAccount("a", "A", com.azimulkabir.actua.data.budget.model.ActualAccountType.CHECKING, false, false, 0.0, 0),
    )
    private fun tx(id: String, date: Int, amount: Long, cat: String) = com.azimulkabir.actua.data.budget.model.ActualTransaction(
        id, "a", date, amount, null, null, cat, null, null, false, false, null, false, null, false, null, null, null, null)
    private fun categoryBudget(categoryId: String, name: String, groupId: String, groupName: String, budgeted: Long, spent: Long) =
        com.azimulkabir.actua.data.budget.model.ActualCategoryBudget(
            "2026-06", categoryId, name, groupId, groupName, 0.0, 0.0, budgeted, spent, 0, 0,
            false, false, null, false, false, null, null, null,
        )
    private fun incomeBudget(categoryId: String, name: String, groupName: String) =
        com.azimulkabir.actua.data.budget.model.ActualIncomeBudget("2026-06", categoryId, name, groupName, 0.0, 0, 0, false, false)
    private val budgetMonth = com.azimulkabir.actua.data.budget.model.ActualBudgetMonth(
        "2026-06",
        listOf(categoryBudget("groceries", "Groceries", "ge", "Bills", 50000, -12000), categoryBudget("rent", "Rent", "ge", "Bills", 150000, -150000)),
        listOf(incomeBudget("pay", "Pay", "Income")), 0, emptyList(), emptyList(),
    )
    private val saved = SavedReportRow("r", "R", "2026-06", "2026-06", true, null, "Category", "Budgeted", false, false, true,
        null, "DonutGraph", null, "and", "Monthly")

    @Test fun `reads budget-engine cells rather than summing transactions`() {
        // $500 budgeted to Groceries but only $120 spent - the report must show the budgeted
        // amount, not the transaction sum that the DEBTS branch would silently compute.
        val transactions = listOf(tx("1", 20260605, -12000, "groceries"))
        val w = SavedReportEngine.compute(saved, transactions, accounts, groups, budgetMonth = { budgetMonth })
        assertEquals(200000L, w.valueCents)
        assertEquals(setOf("Groceries" to 50000L, "Rent" to 150000L), w.categories.map { it.name to it.spentCents }.toSet())
        assertEquals(com.azimulkabir.actua.model.ReportSummaryKind.BUDGETED, w.summary?.kind)
        assertEquals(200000L, w.summary?.totalCents)
        assertEquals(200000L, w.summary?.averageCents)
    }

    @Test fun `excludes income categories`() {
        val monthWithIncome = budgetMonth.copy(
            categories = budgetMonth.categories + categoryBudget("pay", "Pay", "gi", "Income", 999999, 0),
        )
        val w = SavedReportEngine.compute(saved, emptyList(), accounts, groups, budgetMonth = { monthWithIncome })
        assertEquals(false, w.categories.any { it.name == "Pay" })
    }

    @Test fun `groups by category group when requested`() {
        val w = SavedReportEngine.compute(saved.copy(groupBy = "Group"), emptyList(), accounts, groups, budgetMonth = { budgetMonth })
        assertEquals(listOf("Bills" to 200000L), w.categories.map { it.name to it.spentCents })
    }

    @Test fun `a quarterly budgeted report rolls the budget months up into quarters`() {
        val quarterly = saved.copy(startDate = "2026-01", endDate = "2026-06", interval = "Quarterly", mode = "time")
        val w = SavedReportEngine.compute(quarterly, emptyList(), accounts, groups, budgetMonth = { budgetMonth })
        // Every month budgets 500.00 + 1,500.00, so each quarter holds three of them.
        assertEquals(listOf("Q1 '26" to 600000L, "Q2 '26" to 600000L), w.points.map { it.period to it.primaryCents })
        assertEquals(1200000L, w.valueCents)
    }

    @Test fun `no budget data for the month yields zero rather than falling back to transactions`() {
        val transactions = listOf(tx("1", 20260605, -12000, "groceries"))
        val w = SavedReportEngine.compute(saved, transactions, accounts, groups, budgetMonth = { null })
        assertEquals(0L, w.valueCents)
        assertEquals(emptyList<com.azimulkabir.actua.model.ReportCategory>(), w.categories)
    }
}

class SavedReportViewFilterTest {
    private val accounts = listOf(
        com.azimulkabir.actua.data.budget.model.ActualAccount("a", "A", com.azimulkabir.actua.data.budget.model.ActualAccountType.CHECKING, false, false, 0.0, 0),
        com.azimulkabir.actua.data.budget.model.ActualAccount("b", "B", com.azimulkabir.actua.data.budget.model.ActualAccountType.CHECKING, false, false, 1.0, 0),
    )
    private val groups = listOf(com.azimulkabir.actua.data.budget.model.ActualCategoryGroup("g", "G", false, false, 1.0,
        listOf(com.azimulkabir.actua.data.budget.model.ActualCategory("c", "C", "g", false, false, 1.0))))
    private fun tx(id: String, acct: String, date: Int, amount: Long) = com.azimulkabir.actua.data.budget.model.ActualTransaction(
        id, acct, date, amount, null, null, "c", null, null, false, false, null, false, null, false, null, null, null, null)
    private val saved = SavedReportRow("r", "R", "2026-01", "2026-01", true, null, "Category", "Payment", false, false, true,
        null, "DonutGraph", null, "and", "Monthly")
    private val rows = listOf(tx("1", "a", 20260110, -100), tx("2", "b", 20260111, -50), tx("3", "a", 20250601, -7))
    private val today = LocalDate.of(2026, 9, 22)

    @Test fun `account override narrows totals`() {
        val w = SavedReportEngine.compute(saved, rows, accounts, groups, today,
            com.azimulkabir.actua.model.ReportViewFilter(accountIds = setOf("a")))
        assertEquals(-100L, w.valueCents)
    }

    @Test fun `a payee report's total leaves out rows without a payee`() {
        val withPayee = tx("4", "a", 20260112, -30).copy(payeeId = "p", payeeName = "Shop")
        val w = SavedReportEngine.compute(saved.copy(groupBy = "Payee"), rows + withPayee, accounts, groups, today)
        assertEquals(-30L, w.valueCents)
        assertEquals(listOf("Shop" to -30L), w.categories.map { it.name to it.spentCents })
    }

    @Test fun `date preset overrides saved range`() {
        val w = SavedReportEngine.compute(saved, rows, accounts, groups, today,
            com.azimulkabir.actua.model.ReportViewFilter(datePreset = "All time"))
        assertEquals(-157L, w.valueCents)
    }
}

/** Regression coverage for https://github.com/azimul-kabir/actua/issues/547. */
class SavedReportTransferTest {
    private val accounts = listOf(
        com.azimulkabir.actua.data.budget.model.ActualAccount("chk", "Checking", com.azimulkabir.actua.data.budget.model.ActualAccountType.CHECKING, false, false, 0.0, 0),
        com.azimulkabir.actua.data.budget.model.ActualAccount("sav", "Savings", com.azimulkabir.actua.data.budget.model.ActualAccountType.SAVINGS, false, false, 1.0, 0),
    )
    private val groups = listOf(com.azimulkabir.actua.data.budget.model.ActualCategoryGroup("ge", "Bills", false, false, 1.0,
        listOf(com.azimulkabir.actua.data.budget.model.ActualCategory("rent", "Rent", "ge", false, false, 1.0))))
    private fun tx(id: String, date: Int, amount: Long, cat: String?, transferTo: String? = null) =
        com.azimulkabir.actua.data.budget.model.ActualTransaction(id, "chk", date, amount, null, null, cat, null, null, false, false,
            transferTo?.let { "x" }, false, null, false, null, null, null, transferTo)

    // groupBy Category, balanceType Net (defaults), showUncategorized true - a default, unedited saved report.
    private val saved = SavedReportRow("r", "R", "2026-01", "2026-01", true, null, "Category", "Net", false, false, true,
        null, "DonutGraph", null, "and", "Monthly")

    @Test fun `on-budget-to-on-budget transfer joins the Transfers bucket and the total, like upstream`() {
        val rows = listOf(tx("1", 20260110, -100000, "rent"), tx("2", 20260112, -100000, null, transferTo = "sav"))
        val w = SavedReportEngine.compute(saved, rows, accounts, groups)
        assertEquals(-200000L, w.valueCents)
        assertEquals(
            setOf("Rent" to -100000L, "Transfers" to -100000L),
            w.categories.map { it.name to it.spentCents }.toSet(),
        )
    }
}

class IntervalPointsTest {
    private fun tx(date: Int, amount: Long) = com.azimulkabir.actua.data.budget.model.ActualTransaction(
        "t$date", "a", date, amount, null, null, null, null, null, false, false, null, false, null, false, null, null, null, null)
    private val today = LocalDate.of(2026, 3, 15)

    @Test fun `monthly buckets fill gaps and sum cents`() {
        val pts = SavedReportEngine.intervalPoints(listOf(tx(20260105, -100), tx(20260120, -1), tx(20260310, -5)),
            "Monthly", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31), today)
        assertEquals(listOf("2026-01" to -101L, "2026-02" to 0L, "2026-03" to -5L), pts.map { it.period to it.primaryCents })
    }

    @Test fun `weekly buckets start on Sunday`() {
        val pts = SavedReportEngine.intervalPoints(listOf(tx(20260304, -10), tx(20260308, -20)),
            "Weekly", LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 14), today)
        assertEquals(listOf("2026-03-01" to -10L, "2026-03-08" to -20L), pts.map { it.period to it.primaryCents })
    }

    @Test fun `monthly buckets follow pay periods with a custom month start day`() {
        val pts = SavedReportEngine.intervalPoints(
            listOf(tx(20260125, -1), tx(20260224, -2), tx(20260225, -4), tx(20260324, -8)),
            "Monthly", LocalDate.of(2026, 1, 25), LocalDate.of(2026, 3, 24), today, monthStart = MonthStartRule(25),
        )
        assertEquals(listOf("2026-01" to -3L, "2026-02" to -12L), pts.map { it.period to it.primaryCents })
    }

    @Test fun `quarterly buckets are calendar quarters labelled like upstream and fill gaps`() {
        val pts = SavedReportEngine.intervalPoints(
            listOf(tx(20260105, -100), tx(20260331, -1), tx(20260401, -5), tx(20261015, -7)),
            "Quarterly", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31), today,
        )
        assertEquals(
            listOf("Q1 '26" to -101L, "Q2 '26" to -5L, "Q3 '26" to 0L, "Q4 '26" to -7L),
            pts.map { it.period to it.primaryCents },
        )
    }

    @Test fun `quarterly buckets cross a year boundary`() {
        val pts = SavedReportEngine.intervalPoints(
            listOf(tx(20251115, -3), tx(20260220, -4)),
            "Quarterly", LocalDate.of(2025, 11, 1), LocalDate.of(2026, 2, 28), today,
        )
        assertEquals(listOf("Q4 '25" to -3L, "Q1 '26" to -4L), pts.map { it.period to it.primaryCents })
    }

    @Test fun `quarterly buckets follow pay periods with a custom month start day`() {
        // A pay period belongs to the month its start falls in, so with a 25th start day Q1 runs 2026-01-25..2026-04-24 and Q2 2026-04-25..2026-07-24.
        val pts = SavedReportEngine.intervalPoints(
            listOf(tx(20260424, -1), tx(20260425, -2), tx(20260724, -4), tx(20260725, -8)),
            "Quarterly", LocalDate.of(2026, 1, 25), LocalDate.of(2026, 9, 24), today, monthStart = MonthStartRule(25),
        )
        assertEquals(
            listOf("Q1 '26" to -1L, "Q2 '26" to -6L, "Q3 '26" to -8L),
            pts.map { it.period to it.primaryCents },
        )
    }

    @Test fun `quarterly interval count spans every quarter in the range`() {
        assertEquals(1, SavedReportEngine.intervalCount("Quarterly", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31)))
        assertEquals(4, SavedReportEngine.intervalCount("Quarterly", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31)))
        assertEquals(3, SavedReportEngine.intervalCount("Quarterly", LocalDate.of(2025, 12, 20), LocalDate.of(2026, 5, 2)))
    }
}

class IncomeExpenseTest {
    private val accounts = listOf(
        com.azimulkabir.actua.data.budget.model.ActualAccount("a", "A", com.azimulkabir.actua.data.budget.model.ActualAccountType.CHECKING, false, false, 0.0, 0),
        com.azimulkabir.actua.data.budget.model.ActualAccount("b", "B", com.azimulkabir.actua.data.budget.model.ActualAccountType.SAVINGS, false, false, 1.0, 0),
    )
    private val groups = listOf(
        com.azimulkabir.actua.data.budget.model.ActualCategoryGroup("gi", "Income", true, false, 1.0,
            listOf(com.azimulkabir.actua.data.budget.model.ActualCategory("pay", "Pay", "gi", true, false, 1.0))),
        com.azimulkabir.actua.data.budget.model.ActualCategoryGroup("ge", "Bills", false, false, 2.0,
            listOf(com.azimulkabir.actua.data.budget.model.ActualCategory("rent", "Rent", "ge", false, false, 1.0))),
    )
    private fun tx(id: String, date: Int, amount: Long, cat: String?, transferTo: String? = null) =
        com.azimulkabir.actua.data.budget.model.ActualTransaction(id, "a", date, amount, null, null, cat, null, null, false, false,
            transferTo?.let { "x" }, false, null, false, null, null, null, transferTo)

    @Test fun `classifies by category, nets refunds and ignores transfers`() {
        val rows = listOf(
            tx("1", 20260105, 300000, "pay"), tx("2", 20260106, -100000, "rent"), tx("3", 20260107, 2500, "rent"),
            tx("4", 20260108, -50000, null, transferTo = "b"),
        )
        val today = LocalDate.of(2026, 1, 20)
        val w = SavedReportEngine.incomeExpense(rows, com.azimulkabir.actua.model.ReportViewFilter("This month"), today,
            SavedReportEngine.Shared(rows, accounts, groups))
        assertEquals(300000L, w.categories[0].spentCents)
        assertEquals(97500L, w.categories[1].spentCents)
        assertEquals(202500L, w.valueCents)
        assertEquals(listOf("1"), w.categories[0].transactionIds)
        assertEquals(300000L to 97500L, w.points.single().primaryCents to w.points.single().secondaryCents)
    }
}

class StackedIntervalPointsTest {
    private val accounts = listOf(
        com.azimulkabir.actua.data.budget.model.ActualAccount("a", "A", com.azimulkabir.actua.data.budget.model.ActualAccountType.CHECKING, false, false, 0.0, 0),
    )
    private val groups = listOf(
        com.azimulkabir.actua.data.budget.model.ActualCategoryGroup("g", "G", false, false, 1.0,
            listOf(
                com.azimulkabir.actua.data.budget.model.ActualCategory("rent", "Rent", "g", false, false, 1.0),
                com.azimulkabir.actua.data.budget.model.ActualCategory("food", "Food", "g", false, false, 2.0),
            )),
    )
    private fun tx(id: String, date: Int, amount: Long, cat: String) = com.azimulkabir.actua.data.budget.model.ActualTransaction(
        id, "a", date, amount, null, null, cat, null, null, false, false, null, false, null, false, null, null, null, null)
    private val today = LocalDate.of(2026, 3, 15)
    private val saved = SavedReportRow("r", "R", null, null, false, "Last 3 months", "Category", "Payment", false, false, true,
        null, "StackedBarGraph", null, "and", "Monthly", mode = "time")

    @Test fun `stacked bar mode carries a per-category breakdown for each interval`() {
        val rows = listOf(
            tx("1", 20260105, -1000, "rent"), tx("2", 20260110, -200, "food"),
            tx("3", 20260210, -1200, "rent"),
        )
        val w = SavedReportEngine.compute(saved, rows, accounts, groups, today)
        assertEquals(true, w.timeMode)
        val jan = w.points.first { it.period == "2026-01" }
        assertEquals(setOf("Rent", "Food"), jan.segments.map { it.name }.toSet())
        assertEquals(-1000L, jan.segments.first { it.name == "Rent" }.spentCents)
        assertEquals(-200L, jan.segments.first { it.name == "Food" }.spentCents)
        assertEquals(listOf("1"), jan.segments.first { it.name == "Rent" }.transactionIds)

        // A category with no activity that period is zero-filled rather than dropped, so every
        // bar keeps the same stack order and the same set of categories.
        val feb = w.points.first { it.period == "2026-02" }
        assertEquals(-1200L, feb.segments.first { it.name == "Rent" }.spentCents)
        assertEquals(0L, feb.segments.first { it.name == "Food" }.spentCents)
        assertEquals(emptyList<String>(), feb.segments.first { it.name == "Food" }.transactionIds)
    }

    @Test fun `non-stacked graph types keep the flat per-interval total with no segments`() {
        val rows = listOf(tx("1", 20260105, -1000, "rent"), tx("2", 20260110, -200, "food"))
        val w = SavedReportEngine.compute(saved.copy(graphType = "BarGraph"), rows, accounts, groups, today)
        assertEquals(-1200L, w.points.first { it.period == "2026-01" }.primaryCents)
        assertEquals(true, w.points.all { it.segments.isEmpty() })
    }
}

class ViewFilterGroupTest {
    @Test fun `default only when nothing is overridden`() {
        assertEquals(true, com.azimulkabir.actua.model.ReportViewFilter().isDefault)
        assertEquals(false, com.azimulkabir.actua.model.ReportViewFilter(categoryGroupIds = setOf("g")).isDefault)
        assertEquals(false, com.azimulkabir.actua.model.ReportViewFilter(includeOffBudget = true).isDefault)
    }
}

/** Upstream `ReportSummary.tsx` total and per-interval average (actua#644). */
class SavedReportSummaryTest {
    private val accounts = listOf(
        com.azimulkabir.actua.data.budget.model.ActualAccount("a", "A", com.azimulkabir.actua.data.budget.model.ActualAccountType.CHECKING, false, false, 0.0, 0),
    )
    private val groups = listOf(com.azimulkabir.actua.data.budget.model.ActualCategoryGroup("g", "G", false, false, 1.0,
        listOf(com.azimulkabir.actua.data.budget.model.ActualCategory("c", "C", "g", false, false, 1.0))))
    private fun tx(id: String, date: Int, amount: Long) = com.azimulkabir.actua.data.budget.model.ActualTransaction(
        id, "a", date, amount, null, null, "c", null, null, false, false, null, false, null, false, null, null, null, null)
    private fun report(range: String, balanceType: String = "Payment", interval: String = "Monthly", includeCurrent: Boolean = false) =
        SavedReportRow("r", "R", null, null, false, range, "Interval", balanceType, false, false, true,
            null, "BarGraph", null, "and", interval, mode = "time", includeCurrent = includeCurrent)
    private val today = LocalDate.of(2026, 9, 27)

    @Test fun `average rounds like JavaScript Math round in integer cents`() {
        assertEquals(333L, SavedReportEngine.roundedAverage(1000, 3))
        assertEquals(-333L, SavedReportEngine.roundedAverage(-1000, 3))
        assertEquals(3L, SavedReportEngine.roundedAverage(5, 2))
        assertEquals(-2L, SavedReportEngine.roundedAverage(-5, 2))
        assertEquals(0L, SavedReportEngine.roundedAverage(0, 6))
    }

    @Test fun `interval count spans the whole range inclusively`() {
        assertEquals(6, SavedReportEngine.intervalCount("Monthly", LocalDate.of(2026, 3, 1), LocalDate.of(2026, 8, 31)))
        assertEquals(2, SavedReportEngine.intervalCount("Yearly", LocalDate.of(2025, 1, 1), LocalDate.of(2026, 12, 31)))
        // Sunday-start weeks: 2026-09-20 and 2026-09-27.
        assertEquals(2, SavedReportEngine.intervalCount("Weekly", LocalDate.of(2026, 9, 20), LocalDate.of(2026, 10, 3)))
        assertEquals(30, SavedReportEngine.intervalCount("Daily", LocalDate.of(2026, 8, 25), LocalDate.of(2026, 9, 23)))
        assertEquals(1, SavedReportEngine.intervalCount("Monthly", LocalDate.of(2026, 9, 1), LocalDate.of(2026, 8, 1)))
    }

    @Test fun `monthly interval count counts pay periods with a custom month start day`() {
        // 2026-10-25 is a Sunday, so October's period starts on Friday 2026-10-23: two periods, less than two calendar months apart.
        val rule = MonthStartRule(25, com.azimulkabir.actua.data.home.StartDayAdjustment.PREVIOUS_WORKING_DAY)
        assertEquals(2, SavedReportEngine.intervalCount("Monthly", LocalDate.of(2026, 9, 25), LocalDate.of(2026, 11, 24), monthStart = rule))
        assertEquals(3, SavedReportEngine.intervalCount("Monthly", LocalDate.of(2026, 6, 25), LocalDate.of(2026, 9, 24), monthStart = MonthStartRule(25)))
    }

    @Test fun `a monthly report with a custom month start day charts one bar per pay period`() {
        val rows = listOf(tx("1", 20260626, -3000), tx("2", 20260924, -3000), tx("3", 20260925, -500))
        val shared = SavedReportEngine.Shared(rows, accounts, groups, monthStart = MonthStartRule(25))
        val widget = SavedReportEngine.compute(report("Last 3 months"), rows, accounts, groups, today, shared = shared)
        assertEquals(listOf("2026-06" to -3000L, "2026-07" to 0L, "2026-08" to -3000L), widget.points.map { it.period to it.primaryCents })
        assertEquals(3, widget.summary!!.intervalCount)
        assertEquals(-2000L, widget.summary!!.averageCents)
    }

    @Test fun `include_current adds the current month to the average's interval count`() {
        val rows = listOf(tx("1", 20260310, -6000), tx("2", 20260915, -1000))
        val live = SavedReportEngine.compute(report("Last 6 months", includeCurrent = true), rows, accounts, groups, today)
        val summary = live.summary!!
        assertEquals(com.azimulkabir.actua.model.ReportSummaryKind.SPENDING, summary.kind)
        assertEquals(-7000L, summary.totalCents)
        assertEquals(live.points.sumOf { it.primaryCents }, summary.totalCents)
        assertEquals(7, summary.intervalCount)
        assertEquals(-1000L, summary.averageCents)

        val excluded = SavedReportEngine.compute(report("Last 6 months"), rows, accounts, groups, today).summary!!
        assertEquals(6, excluded.intervalCount)
        assertEquals(-6000L, excluded.totalCents)
        assertEquals(-1000L, excluded.averageCents)
    }

    @Test fun `yearly interval averages per year`() {
        val rows = listOf(tx("1", 20250110, -1001), tx("2", 20251215, -2000))
        val summary = SavedReportEngine.compute(report("Last year", interval = "Yearly"), rows, accounts, groups, today).summary!!
        assertEquals(1, summary.intervalCount)
        assertEquals("Yearly", summary.interval)
        assertEquals(-3001L, summary.averageCents)
    }

    @Test fun `net reports are labelled by whichever side dominates`() {
        val kind = { rows: List<com.azimulkabir.actua.data.budget.model.ActualTransaction>, type: String ->
            SavedReportEngine.compute(report("Last 6 months", balanceType = type), rows, accounts, groups, today).summary!!.kind
        }
        val spendHeavy = listOf(tx("1", 20260410, -5000), tx("2", 20260411, 2000))
        val incomeHeavy = listOf(tx("1", 20260410, -2000), tx("2", 20260411, 5000))
        assertEquals(com.azimulkabir.actua.model.ReportSummaryKind.NET_PAYMENT, kind(spendHeavy, "Net"))
        assertEquals(com.azimulkabir.actua.model.ReportSummaryKind.NET_DEPOSIT, kind(incomeHeavy, "Net"))
        assertEquals(com.azimulkabir.actua.model.ReportSummaryKind.NET_DEPOSIT, kind(spendHeavy, "netAssets"))
        assertEquals(com.azimulkabir.actua.model.ReportSummaryKind.NET_PAYMENT, kind(incomeHeavy, "netDebts"))
        // The stored keys resolve the same way as their format literals (actua#646).
        assertEquals(com.azimulkabir.actua.model.ReportSummaryKind.NET_DEPOSIT, kind(spendHeavy, "Net Deposit"))
        assertEquals(com.azimulkabir.actua.model.ReportSummaryKind.NET_PAYMENT, kind(incomeHeavy, "Net Payment"))
        assertEquals(com.azimulkabir.actua.model.ReportSummaryKind.DEPOSITS, kind(incomeHeavy, "Deposit"))
    }

    @Test fun `empty range yields a zero summary`() {
        val summary = SavedReportEngine.compute(report("Last 3 months"), emptyList(), accounts, groups, today).summary!!
        assertEquals(0L, summary.totalCents)
        assertEquals(0L, summary.averageCents)
        assertEquals(3, summary.intervalCount)
    }

    @Test fun `all time counts intervals from the earliest transaction, not the 1900 sentinel`() {
        val rows = listOf(tx("1", 20250610, -1600), tx("2", 20260110, -1600))
        val summary = SavedReportEngine.compute(report("All time"), rows, accounts, groups, LocalDate.of(2026, 9, 22)).summary!!
        // Upstream's "All time" spans the earliest through the latest transaction: June 2025 - January 2026.
        assertEquals(8, summary.intervalCount)
        assertEquals(-400L, summary.averageCents)
    }

    @Test fun `all time includes future-dated transactions`() {
        val rows = listOf(tx("1", 20260610, -100), tx("2", 20261105, -50))
        val w = SavedReportEngine.compute(report("All time"), rows, accounts, groups, LocalDate.of(2026, 9, 22))
        assertEquals(-150L, w.valueCents)
    }

    @Test fun `year to date averages over the months since the first transaction`() {
        val rows = listOf(tx("1", 20260310, -700), tx("2", 20260905, -700))
        val summary = SavedReportEngine.compute(report("Year to date"), rows, accounts, groups, LocalDate.of(2026, 9, 22)).summary!!
        // March through September 2026.
        assertEquals(7, summary.intervalCount)
        assertEquals(-200L, summary.averageCents)
    }

    @Test fun `last-N ranges are not clamped to the first transaction`() {
        val rows = listOf(tx("1", 20260805, -300))
        val summary = SavedReportEngine.compute(report("Last 3 months"), rows, accounts, groups, LocalDate.of(2026, 9, 22)).summary!!
        assertEquals(3, summary.intervalCount)
    }

    @Test fun `range presets clamp their start to the earliest transaction`() {
        val today = LocalDate.of(2026, 9, 22)
        val row = { range: String -> report(range) }
        val earliest = LocalDate.of(2026, 8, 10)
        assertEquals(earliest to LocalDate.of(2026, 9, 30), SavedReportEngine.dateRange(row("Current quarter"), today, earliest = earliest))
        assertEquals(earliest to today, SavedReportEngine.dateRange(row("Year to date"), today, earliest = earliest))
        assertEquals(LocalDate.of(2026, 6, 1) to LocalDate.of(2026, 8, 31),
            SavedReportEngine.dateRange(row("Last 3 months"), today, earliest = earliest))
    }
}

/** Upstream `sortData`, `filterEmptyRows`, `trimIntervals` and full-range intervals (actua#952). */
class SavedReportDisplaySettingsTest {
    private val accounts = listOf(
        com.azimulkabir.actua.data.budget.model.ActualAccount("a", "A", com.azimulkabir.actua.data.budget.model.ActualAccountType.CHECKING, false, false, 0.0, 0),
    )
    private val groups = listOf(com.azimulkabir.actua.data.budget.model.ActualCategoryGroup("g", "G", false, false, 1.0, listOf(
        com.azimulkabir.actua.data.budget.model.ActualCategory("rent", "Rent", "g", false, false, 1.0),
        com.azimulkabir.actua.data.budget.model.ActualCategory("food", "Food", "g", false, false, 2.0),
        com.azimulkabir.actua.data.budget.model.ActualCategory("bike", "Bike", "g", false, false, 3.0),
    )))
    private fun tx(id: String, date: Int, amount: Long, category: String?) = com.azimulkabir.actua.data.budget.model.ActualTransaction(
        id, "a", date, amount, null, null, category, null, null, false, false, null, false, null, false, null, null, null, null)
    private val today = LocalDate.of(2026, 9, 10)
    private val saved = SavedReportRow("r", "R", "2026-01", "2026-06", true, null, "Category", "Payment", false, false, true,
        null, "BarGraph", null, "and", "Monthly")
    private val rows = listOf(tx("1", 20260310, -100, "rent"), tx("2", 20260412, -300, "food"), tx("3", 20260415, 50, "food"))

    private fun names(row: SavedReportRow, data: List<com.azimulkabir.actua.data.budget.model.ActualTransaction> = rows) =
        SavedReportEngine.compute(row, data, accounts, groups, today).categories.map { it.name to it.spentCents }

    @Test fun `payment desc lists the biggest spending first and asc the smallest`() {
        assertEquals(listOf("Food" to -300L, "Rent" to -100L), names(saved))
        assertEquals(listOf("Rent" to -100L, "Food" to -300L), names(saved.copy(sortBy = "asc")))
    }

    @Test fun `net desc lists the largest value first, not the largest magnitude`() {
        val net = saved.copy(balanceType = "Net")
        val data = rows + tx("4", 20260416, 500, "bike")
        assertEquals(listOf("Bike" to 500L, "Rent" to -100L, "Food" to -250L), names(net, data))
    }

    @Test fun `name and budget sorts`() {
        assertEquals(listOf("Food", "Rent"), names(saved.copy(sortBy = "name")).map { it.first })
        assertEquals(listOf("Rent", "Food"), names(saved.copy(sortBy = "budget")).map { it.first })
    }

    @Test fun `show_empty lists every category at zero`() {
        // Off budget is only listed when the report shows off-budget spending.
        assertEquals(
            listOf("Food" to -300L, "Rent" to -100L, "Bike" to 0L, "Uncategorized" to 0L, "Transfers" to 0L),
            names(saved.copy(showEmpty = true)),
        )
        assertEquals(
            listOf("Food" to -300L, "Rent" to -100L, "Bike" to 0L, "Uncategorized" to 0L, "Off budget" to 0L, "Transfers" to 0L),
            names(saved.copy(showEmpty = true, showOffBudget = true)),
        )
    }

    @Test fun `trim_intervals drops leading and trailing empty intervals`() {
        val full = SavedReportEngine.compute(saved.copy(mode = "time"), rows, accounts, groups, today).points.map { it.period }
        assertEquals(listOf("2026-01", "2026-02", "2026-03", "2026-04", "2026-05", "2026-06"), full)
        val trimmed = SavedReportEngine.compute(saved.copy(mode = "time", trimIntervals = true), rows, accounts, groups, today)
            .points.map { it.period }
        assertEquals(listOf("2026-03", "2026-04"), trimmed)
    }

    @Test fun `show_trend_lines carries through to the widget`() {
        assertEquals(false, SavedReportEngine.compute(saved, rows, accounts, groups, today).showTrendLines)
        assertEquals(true, SavedReportEngine.compute(saved.copy(showTrendLines = true), rows, accounts, groups, today).showTrendLines)
    }

    @Test fun `a daily this-month report lists every day of the month, future days included`() {
        val daily = saved.copy(dateStatic = false, dateRange = "This month", interval = "Daily", mode = "time")
        val points = SavedReportEngine.compute(daily, listOf(tx("1", 20260902, -100, "rent")), accounts, groups, today).points
        assertEquals(30, points.size)
        assertEquals("2026-09-30", points.last().period)
    }
}

/** Upstream's `weekFromDate(date, firstDayOfWeekIdx)` for weekly intervals and week ranges (actua#953). */
class FirstDayOfWeekTest {
    private fun tx(date: Int, amount: Long) = com.azimulkabir.actua.data.budget.model.ActualTransaction(
        "t$date", "a", date, amount, null, null, null, null, null, false, false, null, false, null, false, null, null, null, null)
    // Wednesday.
    private val today = LocalDate.of(2026, 9, 23)

    @Test fun `start of week follows the preference`() {
        assertEquals(LocalDate.of(2026, 9, 20), SavedReportEngine.startOfWeek(today, 0))
        assertEquals(LocalDate.of(2026, 9, 21), SavedReportEngine.startOfWeek(today, 1))
        assertEquals(LocalDate.of(2026, 9, 19), SavedReportEngine.startOfWeek(today, 6))
        assertEquals(LocalDate.of(2026, 9, 23), SavedReportEngine.startOfWeek(today, 3))
    }

    @Test fun `monday weeks bucket weekly intervals`() {
        val pts = SavedReportEngine.intervalPoints(
            listOf(tx(20260920, -1), tx(20260921, -10)), "Weekly",
            LocalDate.of(2026, 9, 14), LocalDate.of(2026, 9, 27), today, weekStart = 1,
        )
        assertEquals(listOf("2026-09-14" to -1L, "2026-09-21" to -10L), pts.map { it.period to it.primaryCents })
    }

    @Test fun `this week and last week use the preference`() {
        val row = { range: String -> SavedReportRow("r", "R", null, null, false, range, "Category", "Payment", false, false, true,
            null, "BarGraph", null, "and", "Weekly") }
        assertEquals(LocalDate.of(2026, 9, 21) to LocalDate.of(2026, 9, 27), SavedReportEngine.dateRange(row("This week"), today, 1))
        assertEquals(LocalDate.of(2026, 9, 14) to LocalDate.of(2026, 9, 20), SavedReportEngine.dateRange(row("Last week"), today, 1))
    }

    @Test fun `net worth weeks end the day before the preferred first day`() {
        val widget = CoreReportEngine.compute(
            DashboardWidgetRow("w", "net-worth-card",
                """{"interval":"Weekly","timeFrame":{"mode":"static","start":"2026-09","end":"2026-09"}}"""),
            listOf(tx(20260901, 100)), today = today, firstDayOfWeek = 1,
        )
        assertEquals(listOf("2026-09-06", "2026-09-13", "2026-09-20", "2026-09-27", "2026-09-30"), widget.points.map { it.period })
    }

    @Test fun `the calendar widget carries the preference for its week layout`() {
        val widget = CoreReportEngine.compute(DashboardWidgetRow("w", "calendar-card", null), emptyList(), today = today, firstDayOfWeek = 1)
        assertEquals(1, widget.weekStart)
    }
}

/** `group_by = CategoryGroup` on a donut: groups with their categories nested, as upstream's grouped spreadsheet (actua#1359). */
class CategoryGroupDonutTest {
    private val accounts = listOf(
        com.azimulkabir.actua.data.budget.model.ActualAccount("a", "A", com.azimulkabir.actua.data.budget.model.ActualAccountType.CHECKING, false, false, 0.0, 0),
    )
    private val groups = listOf(
        com.azimulkabir.actua.data.budget.model.ActualCategoryGroup("bills", "Bills", false, false, 1.0, listOf(
            com.azimulkabir.actua.data.budget.model.ActualCategory("rent", "Rent", "bills", false, false, 1.0),
            com.azimulkabir.actua.data.budget.model.ActualCategory("power", "Power", "bills", false, false, 2.0),
        )),
        com.azimulkabir.actua.data.budget.model.ActualCategoryGroup("fun", "Fun", false, false, 2.0, listOf(
            com.azimulkabir.actua.data.budget.model.ActualCategory("food", "Food", "fun", false, false, 1.0),
            com.azimulkabir.actua.data.budget.model.ActualCategory("bike", "Bike", "fun", false, false, 2.0),
        )),
    )
    private fun tx(id: String, amount: Long, category: String?) = com.azimulkabir.actua.data.budget.model.ActualTransaction(
        id, "a", 20260310, amount, null, null, category, null, null, false, false, null, false, null, false, null, null, null, null)
    private val today = LocalDate.of(2026, 9, 10)
    private val saved = SavedReportRow("r", "R", "2026-01", "2026-06", true, null, "CategoryGroup", "Payment", false, false, true,
        null, "DonutGraph", null, "and", "Monthly")
    private val rows = listOf(
        tx("1", -100_000, "rent"), tx("2", -30_000, "power"), tx("3", -50_001, "food"), tx("4", -20_000, "bike"), tx("5", -999, null),
    )

    private fun compute(row: SavedReportRow = saved, data: List<com.azimulkabir.actua.data.budget.model.ActualTransaction> = rows) =
        SavedReportEngine.compute(row, data, accounts, groups, today)

    @Test fun `groups carry their categories and sum them exactly in cents`() {
        val rings = compute().categories
        assertEquals(listOf("Bills", "Fun", "Uncategorized & Off budget"), rings.map { it.name })
        assertEquals(listOf(-130_000L, -70_001L, -999L), rings.map { it.spentCents })
        assertEquals(listOf("Rent" to -100_000L, "Power" to -30_000L), rings[0].children.map { it.name to it.spentCents })
        assertEquals(listOf("Food" to -50_001L, "Bike" to -20_000L), rings[1].children.map { it.name to it.spentCents })
        assertEquals(listOf("Uncategorized" to -999L), rings[2].children.map { it.name to it.spentCents })
        rings.forEach { assertEquals(it.spentCents, it.children.sumOf { c -> c.spentCents }) }
    }

    @Test fun `a group's drill-down covers all of its categories' transactions`() {
        assertEquals(setOf("1", "2"), compute().categories[0].transactionIds.toSet())
    }

    @Test fun `groups with no value are left out of the ring`() {
        val rings = compute(data = rows.filter { it.categoryId != "food" && it.categoryId != "bike" }).categories
        assertEquals(listOf("Bills", "Uncategorized & Off budget"), rings.map { it.name })
    }

    @Test fun `show_empty lists empty categories inside a group but still drops an empty group`() {
        val rings = compute(saved.copy(showEmpty = true), rows.filter { it.categoryId == "rent" }).categories
        assertEquals(listOf("Bills"), rings.map { it.name })
        assertEquals(listOf("Rent" to -100_000L, "Power" to 0L), rings[0].children.map { it.name to it.spentCents })
    }

    @Test fun `sort_by orders groups and the categories inside them`() {
        val rings = compute(saved.copy(sortBy = "asc")).categories
        assertEquals(listOf("Uncategorized & Off budget", "Fun", "Bills"), rings.map { it.name })
        assertEquals(listOf("Power", "Rent"), rings[2].children.map { it.name })
    }

    @Test fun `other graph types group by category group without nesting`() {
        val rings = compute(saved.copy(graphType = "BarGraph")).categories
        assertEquals(listOf("Bills", "Fun", "Uncategorized & Off budget"), rings.map { it.name })
        assertEquals(true, rings.all { it.children.isEmpty() })
    }

    @Test fun `category shades run from the group colour to a lighter tint`() {
        assertEquals(0.15f, com.azimulkabir.actua.ui.reports.charts.categoryShadeFraction(0, 4), 1e-6f)
        assertEquals(0.4f, com.azimulkabir.actua.ui.reports.charts.categoryShadeFraction(2, 4), 1e-6f)
        assertEquals(0.15f, com.azimulkabir.actua.ui.reports.charts.categoryShadeFraction(0, 0), 1e-6f)
    }
}

class WeeklyStaticRangeTest {
    private fun row(interval: String, start: String?, end: String?, static: Boolean = true) = SavedReportRow(
        id = "r", name = "Weekly", startDate = start, endDate = end, dateStatic = static, dateRange = "Last 6 months",
        groupBy = "Category", balanceType = "Payment", showOffBudget = false, showHidden = false,
        showUncategorized = true, selectedCategories = null, graphType = "BarGraph", conditions = null,
        conditionsOp = "and", interval = interval, mode = "time", includeCurrent = false, sortBy = "desc",
        showEmpty = false, trimIntervals = false,
    )

    @Test fun `a weekly static range is widened to whole weeks`() {
        // 2026-03-04 is a Wednesday and 2026-03-18 a Wednesday; weeks start on Sunday.
        val widened = SavedReportEngine.widenWeeklyStaticRange(row("Weekly", "2026-03-04", "2026-03-18"), 0)
        assertEquals("2026-03-01", widened.startDate)
        assertEquals("2026-03-21", widened.endDate)
    }

    @Test fun `the week start preference decides where the week ends`() {
        val widened = SavedReportEngine.widenWeeklyStaticRange(row("Weekly", "2026-03-04", "2026-03-18"), 1)
        assertEquals("2026-03-02", widened.startDate)
        assertEquals("2026-03-22", widened.endDate)
    }

    @Test fun `other intervals and relative ranges are left alone`() {
        val monthly = row("Monthly", "2026-03-04", "2026-03-18")
        assertEquals(monthly, SavedReportEngine.widenWeeklyStaticRange(monthly, 0))
        val live = row("Weekly", "2026-03-04", "2026-03-18", static = false)
        assertEquals(live, SavedReportEngine.widenWeeklyStaticRange(live, 0))
    }
}

class EmptyRowEligibilityTest {
    private fun category(id: String, group: String, hidden: Boolean = false) =
        com.azimulkabir.actua.data.budget.model.ActualCategory(id, id, group, false, hidden, 1.0)

    private val shared = SavedReportEngine.Shared(
        transactions = emptyList(), accounts = emptyList(),
        groups = listOf(
            com.azimulkabir.actua.data.budget.model.ActualCategoryGroup(
                "bills", "Bills", false, false, 1.0, listOf(category("rent", "bills"), category("gym", "bills", hidden = true))),
            com.azimulkabir.actua.data.budget.model.ActualCategoryGroup(
                "old", "Old", false, true, 2.0, listOf(category("boat", "old"))),
        ),
    )

    private fun row(conditions: String? = null, op: String = "and", hidden: Boolean = false, uncategorized: Boolean = true) = SavedReportRow(
        id = "r", name = "R", startDate = null, endDate = null, dateStatic = false, dateRange = "This month",
        groupBy = "Category", balanceType = "Payment", showOffBudget = false, showHidden = hidden,
        showUncategorized = uncategorized, selectedCategories = null, graphType = "BarGraph",
        conditions = conditions, conditionsOp = op, interval = "Monthly", showEmpty = true,
    )

    private fun names(row: SavedReportRow, grouping: ReportGrouping = ReportGrouping.CATEGORY) =
        SavedReportEngine.emptyRowNames(grouping, row, shared)

    @Test fun `hidden categories and categories in hidden groups stay out unless hidden ones are shown`() {
        assertEquals(setOf("rent", "Uncategorized", "Transfers"), names(row()))
        assertEquals(setOf("rent", "gym", "boat", "Uncategorized", "Transfers"), names(row(hidden = true)))
    }

    @Test fun `an unchecked category stays out of the empty rows`() {
        val only = """[{"field":"category","op":"oneOf","value":["rent"]}]"""
        // Uncategorized is ruled out too, since a null category is not in the chosen list.
        assertEquals(setOf("rent"), names(row(only, hidden = true)))
    }

    @Test fun `with or a condition on another field cannot rule a category out`() {
        val mixed = """[{"field":"category","op":"is","value":"rent"},{"field":"notes","op":"contains","value":"x"}]"""
        assertEquals(setOf("rent", "Uncategorized", "Transfers"), names(row(mixed, op = "or")))
    }

    @Test fun `a group is listed only while it has an eligible category`() {
        assertEquals(setOf("Bills", "Uncategorized & Off budget"), names(row(), ReportGrouping.CATEGORY_GROUP))
        assertEquals(setOf("Bills", "Old", "Uncategorized & Off budget"), names(row(hidden = true), ReportGrouping.CATEGORY_GROUP))
    }

    @Test fun `payee and account groupings are not restricted`() {
        assertEquals(null, names(row(), ReportGrouping.PAYEE))
    }
}

class FilteredIntervalCountTest {
    private fun row(interval: String, balanceType: String = "Payment") = SavedReportRow(
        id = "r", name = "R", startDate = null, endDate = null, dateStatic = true, dateRange = null,
        groupBy = "Category", balanceType = balanceType, showOffBudget = false, showHidden = false,
        showUncategorized = true, selectedCategories = null, graphType = "BarGraph",
        conditions = null, conditionsOp = "and", interval = interval,
    )

    private fun conditions(json: String, op: String = "and") =
        SavedReportEngine.parseConditions(row("Monthly").copy(conditions = json, conditionsOp = op))

    private val start = LocalDate.of(2026, 1, 1)
    private val end = LocalDate.of(2026, 12, 31)

    @Test fun `a date filter counts only the months it leaves days in`() {
        val march = conditions("""[{"field":"date","op":"gte","value":"2026-03-01"},{"field":"date","op":"lte","value":"2026-05-31"}]""")
        assertEquals(3, SavedReportEngine.filteredIntervalCount(row("Monthly"), march, start, end))
    }

    @Test fun `a partly allowed interval still counts`() {
        val midMonth = conditions("""[{"field":"date","op":"gte","value":"2026-03-15"}]""")
        assertEquals(10, SavedReportEngine.filteredIntervalCount(row("Monthly"), midMonth, start, end))
    }

    @Test fun `no date condition, a budgeted report or other fields leave the plain count`() {
        assertEquals(null, SavedReportEngine.filteredIntervalCount(row("Monthly"), conditions("[]"), start, end))
        val notes = conditions("""[{"field":"notes","op":"contains","value":"x"}]""")
        assertEquals(null, SavedReportEngine.filteredIntervalCount(row("Monthly"), notes, start, end))
        val dated = conditions("""[{"field":"date","op":"gte","value":"2026-03-01"}]""")
        assertEquals(null, SavedReportEngine.filteredIntervalCount(row("Monthly", "Budgeted"), dated, start, end))
    }

    @Test fun `a filter that allows no day falls back to the plain count`() {
        val outside = conditions("""[{"field":"date","op":"gte","value":"2030-01-01"}]""")
        assertEquals(null, SavedReportEngine.filteredIntervalCount(row("Monthly"), outside, start, end))
    }

    @Test fun `weekly intervals are cut to the allowed days`() {
        val oneWeek = conditions("""[{"field":"date","op":"gte","value":"2026-03-04"},{"field":"date","op":"lte","value":"2026-03-10"}]""")
        // Wed 4 March to Tue 10 March touches the weeks of 1 March and 8 March (Sunday start).
        assertEquals(2, SavedReportEngine.filteredIntervalCount(row("Weekly"), oneWeek, start, end))
    }
}
