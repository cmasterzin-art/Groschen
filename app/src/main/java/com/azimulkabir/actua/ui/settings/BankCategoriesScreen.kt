package com.azimulkabir.actua.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.bank.BankCategoriesState
import com.azimulkabir.actua.data.bank.BankCategoryRow
import com.azimulkabir.actua.ui.components.ActuaGroupedItem
import com.azimulkabir.actua.ui.components.ActuaListRow
import com.azimulkabir.actua.ui.components.ActuaScreenHeader
import com.azimulkabir.actua.ui.components.GroupPosition
import com.azimulkabir.actua.ui.bankpanel.label
import com.azimulkabir.actua.ui.navigation.floatingBarClearance
import com.azimulkabir.actua.ui.theme.Spacing
import com.azimulkabir.actua.ui.theme.actuaButtonShape

/** The screen's starting choices: what the user saved, else the suggestion, else none. */
internal fun initialDraft(rows: List<BankCategoryRow>): Map<String, String?> =
    rows.associate { it.category.id to (it.savedCategoryId ?: it.suggestedCategoryId) }

/** Kinds of operation carry a key instead of a Pluggy name; they are named in the user's language. */
@Composable
private fun rowLabel(row: BankCategoryRow): String =
    com.azimulkabir.actua.data.bank.BankCategoryMap.operationOf(row.category.id)?.let { stringResource(it.label()) } ?: row.category.label

/** The map to save: Pluggy categories with a chosen budget category. */
internal fun draftToMap(draft: Map<String, String?>): Map<String, String> =
    draft.mapNotNull { (key, value) -> value?.let { key to it } }.toMap()

/**
 * "Categorias do banco": each Pluggy category seen in this budget beside the budget category it
 * becomes. Nothing is saved until "Salvar"; "Aplicar" categorizes old uncategorized rows after a
 * confirmation that says how many.
 */
@Composable
internal fun BankCategoriesScreen(
    state: BankCategoriesState,
    applyCount: Int,
    onSave: (Map<String, String>) -> Unit,
    onApply: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val saved = remember(state) { state.rows.mapNotNull { row -> row.savedCategoryId?.let { row.category.id to it } }.toMap() }
    var draft by remember(state) { mutableStateOf(initialDraft(state.rows)) }
    var picking by rememberSaveable { mutableStateOf<String?>(null) }
    var confirming by rememberSaveable { mutableStateOf(false) }
    val names = remember(state) { state.budgetCategories.toMap() }
    val changed = draftToMap(draft) != saved
    Column(modifier.fillMaxSize()) {
        ActuaScreenHeader(title = stringResource(R.string.bank_categories_title), onBack = onBack)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = floatingBarClearance() + Spacing.xl)) {
            item {
                Text(
                    stringResource(R.string.bank_categories_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.sm),
                )
            }
            if (state.rows.isEmpty()) item {
                Text(
                    stringResource(R.string.bank_categories_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.md),
                )
            }
            itemsIndexed(state.rows, key = { _, row -> row.category.id }) { index, row ->
                val chosen = draft[row.category.id]
                val chosenName = chosen?.let(names::get)
                val isSuggestion = chosen != null && chosen == row.suggestedCategoryId && row.savedCategoryId == null
                ActuaGroupedItem(GroupPosition.of(index, state.rows.size), dividerInset = Spacing.lg) {
                    ActuaListRow(
                        title = { Text(rowLabel(row), style = MaterialTheme.typography.bodyLarge) },
                        subtitle = {
                            Column {
                                Text(
                                    when {
                                        chosenName == null -> stringResource(R.string.bank_categories_none)
                                        isSuggestion -> stringResource(R.string.bank_categories_suggestion, chosenName)
                                        else -> chosenName
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isSuggestion) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    stringResource(R.string.bank_categories_count, row.count),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        onClick = { picking = row.category.id },
                    )
                }
            }
            if (state.rows.isNotEmpty()) item {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    Button(
                        onClick = { onSave(draftToMap(draft)) },
                        enabled = changed,
                        shape = actuaButtonShape(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text(stringResource(R.string.bank_categories_save)) }
                    OutlinedButton(
                        onClick = { confirming = true },
                        enabled = !changed && applyCount > 0,
                        shape = actuaButtonShape(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text(stringResource(R.string.bank_categories_apply)) }
                    if (!changed && applyCount == 0 && saved.isNotEmpty()) {
                        Text(
                            stringResource(R.string.bank_categories_apply_none),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    picking?.let { id ->
        val row = state.rows.firstOrNull { it.category.id == id }
        if (row == null) {
            picking = null
        } else AlertDialog(
            onDismissRequest = { picking = null },
            title = { Text(stringResource(R.string.bank_categories_pick_title, rowLabel(row))) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    (listOf<Pair<String?, String>>(null to stringResource(R.string.bank_categories_none)) + state.budgetCategories)
                        .forEach { (categoryId, name) ->
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(
                                    selected = draft[id] == categoryId,
                                    role = Role.RadioButton,
                                    onClick = { draft = draft + (id to categoryId); picking = null },
                                ),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = draft[id] == categoryId, onClick = null)
                                Text(name, Modifier.padding(start = Spacing.sm))
                            }
                        }
                }
            },
            confirmButton = { TextButton(onClick = { picking = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    if (confirming) AlertDialog(
        onDismissRequest = { confirming = false },
        text = { Text(stringResource(R.string.bank_categories_apply_confirm, applyCount)) },
        confirmButton = {
            TextButton(onClick = { confirming = false; onApply() }) { Text(stringResource(R.string.bank_categories_apply_action)) }
        },
        dismissButton = { TextButton(onClick = { confirming = false }) { Text(stringResource(R.string.action_cancel)) } },
    )
}
