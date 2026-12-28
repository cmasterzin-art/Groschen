package com.azimulkabir.actua.ui.reports

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.bank.InvestmentSync
import com.azimulkabir.actua.data.ActuaRepository
import com.azimulkabir.actua.data.budget.ActualBudgetDatabase
import com.azimulkabir.actua.data.budget.model.ActualTransaction
import com.azimulkabir.actua.data.reports.*
import com.azimulkabir.actua.model.LoanConfig
import com.azimulkabir.actua.ui.components.ActuaFormCard
import com.azimulkabir.actua.ui.components.BalanceVisibility
import com.azimulkabir.actua.ui.components.Text
import com.azimulkabir.actua.ui.components.formatDate
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.navigation.DayChangeEffect
import com.azimulkabir.actua.ui.navigation.rememberLoaded
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.concurrent.CancellationException

/** Current calendar month plus months represented in the active ledger. No fabricated/future closes. */
internal fun monthlyReviewMonths(today: LocalDate, dates: Sequence<Int>): List<YearMonth> {
    val months = sortedSetOf(YearMonth.from(today))
    val cutoff = today.numericDay()
    dates.filter { it in 10000101..cutoff }.distinct().forEach { n ->
        runCatching { LocalDate.of(n / 10_000, n / 100 % 100, n % 100) }.getOrNull()?.let { months += YearMonth.from(it) }
    }
    return months.toList()
}

private fun LocalDate.numericDay() = year * 10_000 + monthValue * 100 + dayOfMonth

/** A local book balance, not a bank confirmation. Do not invent opening balances, or use future rows. */
internal fun trackedCloseBalance(
    ids: Set<String>, entries: List<ActualTransaction>, today: LocalDate, debt: Boolean,
): Long? {
    if (ids.isEmpty()) return null
    val cutoff = today.numericDay()
    val balances = mutableMapOf<String, Long>()
    for (row in entries) {
        if (row.accountId !in ids || row.unpostedForClose || row.tombstone || row.isParent || row.date !in 10000101..cutoff) continue
        // Estimated yield is not a confirmed close; do not relabel the lower pre-estimate sum as a complete balance.
        if (row.financialId?.startsWith(InvestmentSync.YIELD_ID_PREFIX) == true) return null
        balances[row.accountId] = Math.addExact(balances[row.accountId] ?: 0L, row.amountCents)
    }
    if (!balances.keys.containsAll(ids)) return null
    if (!debt && balances.values.any { it < 0 }) return null
    return balances.values.fold(0L) { sum, balance -> Math.addExact(sum, if (debt) LoanConfig.owedCents(balance) else balance) }
}

private inline fun <T> optionalRead(block: () -> T): T? = try {
    block()
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    null
}

private data class CloseSource(
    val data: ReportDataSnapshot?, val months: List<YearMonth>, val reserveIds: Set<String>, val snapshot: MonthlyCloseSnapshot?,
)

private fun closeSource(repo: ActuaRepository, today: LocalDate): CloseSource {
    val ledger = optionalRead { repo.monthlyCloseData() }
    val data = ledger?.data
    val rows = data?.transactions.orEmpty()
    val eligibleAccounts = data?.accounts.orEmpty().mapTo(mutableSetOf()) { it.id }
    val months = monthlyReviewMonths(today, rows.asSequence().filter {
        !it.tombstone && !it.isParent && it.accountId in eligibleAccounts
    }.map { it.date })
    if (ledger == null) return CloseSource(null, months, emptySet(), null)
    val reserves = optionalRead { trackedCloseBalance(ledger.openReserveIds, rows, today, false) }
    val debt = optionalRead { trackedCloseBalance(ledger.openLoanIds, rows, today, true) }
    return CloseSource(data, months, ledger.reserveIds, MonthlyCloseSnapshot(today, debt, reserves))
}

@Composable
internal fun MonthlyCloseScreen(
    repository: ActuaRepository, dataVersion: Int, hideDecimals: Boolean, onBack: () -> Unit,
    onCategories: (String) -> Unit, onBills: () -> Unit, onBudget: (String) -> Unit, modifier: Modifier = Modifier,
) {
    var today by remember { mutableStateOf(LocalDate.now()) }
    DayChangeEffect { today = it }
    val current = YearMonth.from(today)
    var selected by rememberSaveable(repository.activeMetadata?.id) { mutableStateOf<String?>(null) }
    var retry by remember { mutableStateOf(0) }
    val source = rememberLoaded<CloseSource?>(repository, dataVersion, retry, initial = null, selectionKey = today) {
        closeSource(repository, today)
    }
    val month = source?.months?.firstOrNull { it.toString() == selected } ?: current
    val close = rememberLoaded<MonthlyClose?>(repository, dataVersion, retry, initial = null, enabled = source != null,
        selectionKey = source to month) {
        val limits = optionalRead {
            // Envelopes are allocations, not spending limits. A failed read is not "none configured".
            if (source?.data == null || repository.budgetType() != ActualBudgetDatabase.BUDGET_TYPE_TRACKING) null
            else repository.budgetGroups(month.toString()).flatMap { it.categories }.mapNotNull { c -> c.id?.let { it to c.assignedCents } }.toMap()
        }
        MonthlyCloseEngine.build(month, today, source?.data, limits, source?.reserveIds.orEmpty(), source?.snapshot)
    }
    MonthlyCloseContent(month, source?.months ?: listOf(current), close, hideDecimals, { selected = it.toString() }, onBack,
        onCategories, onBills, onBudget, { retry++ }, modifier)
}

@Composable
internal fun MonthlyCloseContent(
    month: YearMonth, months: List<YearMonth>, close: MonthlyClose?, hideDecimals: Boolean,
    onMonth: (YearMonth) -> Unit, onBack: () -> Unit, onCategories: (String) -> Unit, onBills: () -> Unit,
    onBudget: (String) -> Unit, onRetry: () -> Unit, modifier: Modifier = Modifier,
) {
    val hidden = BalanceVisibility.hidden
    val locale = LocalConfiguration.current.locales[0]
    val monthFormat = remember(locale) { DateTimeFormatter.ofPattern("LLLL yyyy", locale) }
    val label: (YearMonth) -> String = { it.format(monthFormat) }
    var picker by rememberSaveable { mutableStateOf(false) }
    val index = months.indexOf(month)
    Column(modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.action_back)) }
            Text(stringResource(R.string.g090_close_title), Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { months.getOrNull(index - 1)?.let(onMonth) }, enabled = index > 0) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, stringResource(R.string.budget_previous_month))
            }
            TextButton(onClick = { picker = true }, enabled = months.size > 1, modifier = Modifier.weight(1f)) { Text(label(month)) }
            IconButton(onClick = { months.getOrNull(index + 1)?.let(onMonth) }, enabled = index >= 0 && index < months.lastIndex) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, stringResource(R.string.budget_next_month))
            }
        }
        if (close == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(stringResource(R.string.fs_loading)) }
        } else {
            LazyColumn(modifier = Modifier.testTag("monthlyCloseScroll"), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    ClosePanel(R.string.report_summary) {
                        Text(when (close.period) {
                            MonthClosePeriod.CURRENT -> stringResource(R.string.g090_close_progress, close.through?.let(::formatDate).orEmpty())
                            MonthClosePeriod.COMPLETED -> stringResource(R.string.g090_close_through, close.through?.let(::formatDate).orEmpty())
                            MonthClosePeriod.FUTURE -> stringResource(R.string.g090_close_future)
                        })
                        Metric(R.string.home_income, close.incomeCents, hidden, hideDecimals)
                        Metric(R.string.home_expenses, close.spentCents, hidden, hideDecimals)
                        Metric(R.string.home_net, close.resultCents, hidden, hideDecimals)
                        Text(stringResource(R.string.track_explain_note), style = MaterialTheme.typography.bodySmall)
                        if (close.bookedCount == null && !hidden) TextButton(onClick = onRetry) { Text(stringResource(R.string.disconnect_try_again)) }
                    }
                }
                item {
                    ClosePanel(R.string.g090_close_checklist) {
                        Text(stringResource(R.string.g090_close_readonly), style = MaterialTheme.typography.bodySmall)
                        close.steps.forEach { step ->
                            val status = if (hidden) R.string.fs_hidden else when (step.status) {
                                MonthCloseStatus.READY -> R.string.g090_close_checked
                                MonthCloseStatus.REVIEW -> R.string.captured_action_review
                                MonthCloseStatus.UNAVAILABLE -> R.string.panel_state_unavailable
                            }
                            val name = when (step.check) {
                                MonthCloseCheck.MOVEMENTS -> R.string.transactions_title
                                MonthCloseCheck.CATEGORIES -> R.string.nature_pending
                                MonthCloseCheck.LIMITS -> R.string.track_limits
                                MonthCloseCheck.RESERVES -> R.string.panel_tab_reserves
                                MonthCloseCheck.DEBT -> R.string.settings_loans
                            }
                            Text(stringResource(name) + ": " + stringResource(status), style = MaterialTheme.typography.titleSmall)
                            when (step.check) {
                                MonthCloseCheck.MOVEMENTS -> if (!hidden && close.pendingBankCount != null)
                                    Text(stringResource(R.string.g090_close_bank_pending, close.pendingBankCount))
                                MonthCloseCheck.CATEGORIES -> {
                                    Metric(R.string.panel_in, close.uncategorized?.inCents, hidden, hideDecimals)
                                    Metric(R.string.panel_out, close.uncategorized?.outCents, hidden, hideDecimals)
                                    TextButton(onClick = { onCategories(month.toString()) }, modifier = Modifier.testTag("monthlyCloseCategories")) { Text(stringResource(R.string.review_title)) }
                                }
                                MonthCloseCheck.LIMITS -> {
                                    if (!hidden) {
                                        if (close.limits?.isEmpty() == true) Text(stringResource(R.string.g090_close_no_limits))
                                        close.limits?.take(3)?.forEach { item ->
                                            Text(item.name)
                                            Text(stringResource(R.string.g090_close_limit_pair, formatMoneyCents(item.spentCents, hideDecimals),
                                                formatMoneyCents(item.limitCents, hideDecimals)))
                                        }
                                    }
                                    TextButton(onClick = { onBudget(month.toString()) }, modifier = Modifier.testTag("monthlyCloseBudget")) { Text(stringResource(R.string.home_open_budget)) }
                                }
                                MonthCloseCheck.RESERVES -> {
                                    Metric(R.string.g090_close_reserve_flow, close.savedMovementCents, hidden, hideDecimals)
                                    Metric(R.string.g090_close_reserve_stock, close.reservesCents, hidden, hideDecimals)
                                }
                                MonthCloseCheck.DEBT -> Metric(R.string.g090_close_debt_stock, close.debtCents, hidden, hideDecimals)
                            }
                        }
                        Text(stringResource(R.string.g090_close_stock_note), style = MaterialTheme.typography.bodySmall)
                    }
                }
                item {
                    ClosePanel(R.string.g090_close_next) {
                        Text(stringResource(R.string.g090_close_plan, label(month.plusMonths(1))))
                        TextButton(onClick = { onBudget(month.plusMonths(1).toString()) }, modifier = Modifier.testTag("monthlyCloseNextBudget")) { Text(stringResource(R.string.g090_close_next_budget)) }
                    }
                }
                item {
                    TextButton(onClick = onBills, modifier = Modifier.testTag("monthlyCloseBills")) {
                        Text(stringResource(R.string.g090_close_current_bills))
                    }
                }
            }
        }
    }
    if (picker) AlertDialog(onDismissRequest = { picker = false }, title = { Text(stringResource(R.string.budget_choose_month)) },
        text = { LazyColumn { items(months.asReversed(), key = YearMonth::toString) { chosen ->
            TextButton(onClick = { picker = false; onMonth(chosen) }) { Text(label(chosen)) }
        } } }, confirmButton = { TextButton(onClick = { picker = false }) { Text(stringResource(R.string.action_back)) } })
}

@Composable
private fun ClosePanel(@StringRes title: Int, content: @Composable ColumnScope.() -> Unit) {
    ActuaFormCard {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(title), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun Metric(@StringRes label: Int, amount: Long?, hidden: Boolean, hideDecimals: Boolean) {
    val value = when {
        hidden -> stringResource(R.string.fs_hidden)
        amount == null -> stringResource(R.string.panel_state_unavailable)
        else -> formatMoneyCents(amount, hideDecimals)
    }
    Text(stringResource(label) + ": " + value)
}
