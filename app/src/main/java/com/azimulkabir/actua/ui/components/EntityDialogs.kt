package com.azimulkabir.actua.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.budget.model.ActualAccountGroup
import com.azimulkabir.actua.ui.theme.Spacing

@Composable
fun NewCategoryDialog(groups: List<String>, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable(groups) { mutableStateOf(groups.firstOrNull().orEmpty()) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(stringResource(R.string.categories_new_category)) }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.fs_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            if (groups.size > 1) {
                ActuaFormCard {
                    ActuaMenuRow(
                        icon = Icons.Outlined.Category,
                        label = stringResource(R.string.categories_group),
                        value = group.ifBlank { stringResource(R.string.categories_select_group) },
                        valueIsPlaceholder = group.isBlank(),
                        choices = groups.map { it to it },
                    ) { group = it }
                }
            }
        }
    }, dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } }, confirmButton = {
        TextButton(enabled = name.trim().isNotEmpty() && group.isNotEmpty(), onClick = { onSave(group, name.trim()) }) { Text(stringResource(R.string.action_add)) }
    })
}

@Composable
fun MoveCategoryDialog(
    categoryName: String,
    groups: List<String>,
    currentGroup: String,
    onDismiss: () -> Unit,
    onMove: (String) -> Unit,
) {
    var selected by remember(groups) { mutableStateOf(groups.firstOrNull { it != currentGroup }.orEmpty()) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(stringResource(R.string.categories_move_named, categoryName)) }, text = {
        RadioOptions(groups, selected, disabled = setOf(currentGroup)) { selected = it }
    }, dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } }, confirmButton = {
        TextButton(enabled = selected.isNotEmpty() && selected != currentGroup, onClick = { onMove(selected) }) { Text(stringResource(R.string.action_move)) }
    })
}

val AccountTypeOptions = listOf("Checking", "Savings", "Credit", "Investment", "Mortgage", "Debt", "Other")

/** An account type's display name; unknown tokens fall back to the capitalized token itself. */
@Composable
internal fun accountTypeLabel(type: String): String = when (type.lowercase()) {
    "checking" -> stringResource(R.string.home_account_checking)
    "savings" -> stringResource(R.string.home_account_savings)
    "credit" -> stringResource(R.string.home_account_credit)
    "investment" -> stringResource(R.string.home_account_investment)
    "mortgage" -> stringResource(R.string.home_account_mortgage)
    "debt" -> stringResource(R.string.home_account_debt)
    "other" -> stringResource(R.string.account_kind_other)
    else -> type.replaceFirstChar { it.uppercase() }
}

@Composable
fun NewAccountDialog(
    accountGroups: List<ActualAccountGroup> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (String, Boolean, String, String, String?) -> Unit,
) {
    var name by remember { mutableStateOf("") }; var balance by remember { mutableStateOf("") }
    var offBudget by remember { mutableStateOf(false) }
    var type by remember { mutableStateOf(AccountTypeOptions.first()) }
    var selectedGroupId by remember { mutableStateOf<String?>(null) }
    val normalized = normalizeStartingBalance(balance)
    AlertDialog(onDismissRequest = onDismiss, title = { Text(stringResource(R.string.account_add)) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.fs_account_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(balance, { balance = it },
                label = { Text(stringResource(R.string.account_starting_balance)) },
                isError = normalized == null,
                supportingText = if (normalized == null) {
                    { Text(stringResource(R.string.import_problem_invalid_amount)) }
                } else null, singleLine = true, modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            ActuaFormCard {
                ActuaMenuRow(
                    icon = Icons.Outlined.AccountBalanceWallet,
                    label = stringResource(R.string.account_kind),
                    value = accountTypeLabel(type),
                    choices = AccountTypeOptions.map { accountTypeLabel(it) to it },
                ) { type = it }
                if (accountGroups.isNotEmpty()) {
                    ActuaCardDivider()
                    val groupChoices = listOf(stringResource(R.string.common_none) to "") + accountGroups.map { it.name to it.id }
                    ActuaMenuRow(
                        icon = Icons.Outlined.Folder,
                        label = stringResource(R.string.categories_group),
                        value = accountGroups.firstOrNull { it.id == selectedGroupId }?.name ?: stringResource(R.string.common_none),
                        choices = groupChoices,
                    ) { selectedGroupId = it.ifEmpty { null } }
                }
                ActuaCardDivider()
                ActuaFormRow(
                    icon = Icons.Outlined.VisibilityOff,
                    label = stringResource(R.string.entity_off_budget),
                    value = null,
                    checked = offBudget,
                    onClick = { offBudget = !offBudget },
                )
            }
        }
    }, dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } }, confirmButton = {
        TextButton(enabled = name.isNotBlank() && normalized != null, onClick = { onSave(name.trim(), offBudget, normalized ?: return@TextButton, type, selectedGroupId) }) { Text(stringResource(R.string.action_add)) }
    })
}

@Composable
fun ChangeAccountGroupDialog(
    accountName: String,
    currentGroupId: String?,
    accountGroups: List<ActualAccountGroup>,
    onDismiss: () -> Unit,
    onSave: (String?) -> Unit,
) {
    var selected by remember(currentGroupId) { mutableStateOf(currentGroupId) }
    val options = listOf<Pair<String?, String>>(null to "None (Ungrouped)") + accountGroups.map { it.id to it.name }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Account group for \"$accountName\"") },
        text = {
            Column(Modifier.selectableGroup()) {
                options.forEach { (groupId, groupName) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(
                                selected = selected == groupId,
                                role = Role.RadioButton,
                                onClick = { selected = groupId },
                            ),
                    ) {
                        RadioButton(selected = selected == groupId, onClick = null)
                        Text(groupName, modifier = Modifier.padding(start = Spacing.md))
                    }
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ui_cancel)) } },
        confirmButton = {
            TextButton(
                enabled = selected != currentGroupId,
                onClick = { onSave(selected) },
            ) { Text(stringResource(R.string.ui_save)) }
        },
    )
}

@Composable
fun ChangeAccountTypeDialog(
    accountName: String,
    currentType: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var selected by remember(currentType) { mutableStateOf(currentType) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Change type of \"$accountName\"") }, text = {
        RadioOptions(AccountTypeOptions, selected) { selected = it }
    }, dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ui_cancel)) } }, confirmButton = {
        TextButton(enabled = selected != currentType, onClick = { onSave(selected) }) { Text(stringResource(R.string.ui_save)) }
    })
}

/** A single-choice list of [options] whose whole rows are radio buttons; [disabled] ones can't be picked. */
@Composable
private fun RadioOptions(
    options: List<String>,
    selected: String,
    disabled: Set<String> = emptySet(),
    onSelect: (String) -> Unit,
) {
    Column(Modifier.selectableGroup()) {
        options.forEach { option ->
            val enabled = option !in disabled
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(
                    selected = option == selected,
                    enabled = enabled,
                    role = Role.RadioButton,
                    onClick = { onSelect(option) },
                ),
            ) {
                RadioButton(selected = option == selected, onClick = null, enabled = enabled)
                Text(option, modifier = Modifier.padding(start = Spacing.md))
            }
        }
    }
}

/** Opens the device-local picker separately from saving the synced category name. */
@Composable
internal fun EditCategoryDialog(
    title: String,
    currentName: String,
    categoryId: String?,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit,
) {
    val editor = LocalCategoryIconEditor.current
    val renameState = rememberSaveableStateHolder()
    var showIcons by rememberSaveable(categoryId) { mutableStateOf(false) }
    if (showIcons && editor != null && categoryId != null) {
        EditCategoryIconSheet(categoryId) { showIcons = false }
    } else renameState.SaveableStateProvider(currentName) {
        RenameDialog(
            title = title,
            currentName = currentName,
            onDismiss = onDismiss,
            onSave = onRename,
            extraAction = if (editor != null && categoryId != null) {
                { TextButton(onClick = { showIcons = true }) { Text(stringResource(R.string.category_icon)) } }
            } else null,
        )
    }
}
