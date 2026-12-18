package com.azimulkabir.actua.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.ActuaRepository
import com.azimulkabir.actua.data.bank.BankCategoriesState
import com.azimulkabir.actua.ui.settings.BankCategoriesScreen

/** "Categorias do banco", kept out of AppNavigation's destination lambda (JVM method size). */
@Composable
internal fun BankCategoriesRoute(
    modifier: Modifier,
    repository: ActuaRepository,
    dataVersion: Int,
    onBack: () -> Unit,
    mutate: (label: Int, action: () -> Boolean) -> Unit,
) {
    val (state, applyCount) = rememberLoaded(repository, dataVersion, initial = BankCategoriesState(emptyList(), emptyList()) to 0) {
        val loaded = repository.bankCategoriesState()
        val saved = loaded.rows.mapNotNull { row -> row.savedCategoryId?.let { row.category.id to it } }.toMap()
        loaded to repository.bankCategoryApplyCount(saved)
    }
    BankCategoriesScreen(
        state = state,
        applyCount = applyCount,
        onSave = { map -> mutate(R.string.navigation_saving_bank_categories) { repository.saveBankCategoryMap(map) } },
        onApply = {
            val saved = state.rows.mapNotNull { row -> row.savedCategoryId?.let { row.category.id to it } }.toMap()
            mutate(R.string.navigation_saving_bank_categories) { repository.applyBankCategories(saved) > 0 }
        },
        onBack = onBack,
        modifier = modifier,
    )
}
