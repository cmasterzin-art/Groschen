package com.azimulkabir.actua.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.ActuaRepository
import com.azimulkabir.actua.data.bank.CategoryReview
import com.azimulkabir.actua.data.budget.BrazilianCategories
import com.azimulkabir.actua.ui.categories.CategoryReviewScreen

/** The batch review of uncategorized movements, kept out of AppNavigation's destination lambda (JVM method size). */
@Composable
internal fun CategoryReviewRoute(
    modifier: Modifier, repository: ActuaRepository, dataVersion: Int, month: String?, hideDecimals: Boolean, onBack: () -> Unit,
    mutate: (label: Int, action: () -> Boolean) -> Unit,
) {
    val review = rememberLoaded<CategoryReview?>(repository, dataVersion, initial = null, selectionKey = month) { repository.categoryReview(month) }
    CategoryReviewScreen(
        review, hideDecimals,
        onApply = { changes -> mutate(R.string.navigation_saving_bank_categories) { repository.applyCategories(changes) > 0 } },
        onUndo = { changes -> mutate(R.string.navigation_saving_bank_categories) { repository.undoCategories(changes) > 0 } },
        onBack = onBack, modifier = modifier,
    )
}

/** Portuguese names offered for the budget's untouched defaults; empty while it loads. */
@Composable
internal fun rememberCategoryMigration(repository: ActuaRepository, dataVersion: Int): List<BrazilianCategories.Change> =
    rememberLoaded(repository, dataVersion, initial = emptyList()) { repository.brazilianCategoryPlan() }
