package com.azimulkabir.actua.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.azimulkabir.actua.data.ActuaRepository
import com.azimulkabir.actua.data.bank.institution.BankPanel
import com.azimulkabir.actua.data.bank.institution.HomeBank
import com.azimulkabir.actua.data.home.HomeSection
import com.azimulkabir.actua.model.BudgetGroup
import com.azimulkabir.actua.ui.budget.SpendingLimitStatus
import com.azimulkabir.actua.ui.budget.spendingLimitStatus
import kotlinx.coroutines.CancellationException
import java.time.LocalDate
import java.time.YearMonth

/** New selections, days and generations start unknown. Never turn a failed read into an empty queue. */
@Composable
internal fun <T> rememberHomeRead(repository: ActuaRepository, version: Int, period: Any, enabled: Boolean, read: () -> T): T? =
    if (!enabled || !repository.isUsingActualBudget) null else rememberLoaded<T?>(
        repository, selectionKey = version to period, initial = null,
    ) { availableRead(read) }

private inline fun <T> availableRead(read: () -> T): T? = try {
    read()
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    // This source is unavailable; the independent sources can still render.
    null
}

internal data class BankHomeRead(val panels: List<BankPanel>, val home: HomeBank?)
internal data class HomeActionData(val banks: BankHomeRead?, val uncategorized: Int?, val overLimit: Int?)

internal fun countExceededCategories(groups: List<BudgetGroup>): Int =
    groups.filterNot { it.isIncome || it.hidden }.sumOf { group ->
        group.categories.count { !it.isIncome && !it.hidden && spendingLimitStatus(it.spentCents, it.assignedCents) == SpendingLimitStatus.OVER }
    }

internal fun needsHomeForecast(sections: List<HomeSection>): Boolean =
    HomeSection.DAILY_FORECAST in sections || HomeSection.ACTION_CENTER in sections

@Composable
internal fun rememberHomeActionData(
    repository: ActuaRepository, version: Int, day: LocalDate, sections: List<HomeSection>,
    selectedMonth: String, freshSelected: BudgetMonthData?, tracking: Boolean?,
): HomeActionData {
    val center = HomeSection.ACTION_CENTER in sections
    val bankSummary = HomeSection.NET_WORTH in sections || HomeSection.MY_COFRINHOS in sections || HomeSection.COMMITMENTS in sections
    val banks = rememberHomeRead(repository, version, day to bankSummary, center || bankSummary) {
        val panels = repository.bankPanels(day)
        BankHomeRead(panels, if (bankSummary) availableRead { repository.homeBank(day, panels) } else null)
    }
    val month = YearMonth.from(day).toString()
    val categories = rememberHomeRead(repository, version, month, center) {
        repository.categoryReview(month).groups.sumOf { it.rows.size }
    }
    // If the Budget tab is already loading this month, reuse exactly its completed generation.
    // If a historical month is selected there, read today's amount separately, without switching tabs.
    val overLimit = if (!center || tracking == null) null
    else if (!tracking) 0 // Envelope allocations are not spending limits.
    else if (selectedMonth == month) {
        remember(center, freshSelected, month) {
            freshSelected?.takeIf { center && it.month == month }?.groups?.let(::countExceededCategories)
        }
    } else rememberHomeRead(repository, version, month, center) { countExceededCategories(repository.budgetGroups(month)) }
    return HomeActionData(banks, categories, overLimit)
}
