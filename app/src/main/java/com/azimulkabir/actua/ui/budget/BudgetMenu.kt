package com.azimulkabir.actua.ui.budget

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.UnfoldLess
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.R
import com.azimulkabir.actua.model.BudgetGroup
import com.azimulkabir.actua.ui.components.ActuaCardDivider
import com.azimulkabir.actua.ui.components.ActuaExpandableMenuItem
import com.azimulkabir.actua.ui.components.ActuaMenuItem
import com.azimulkabir.actua.ui.components.ActuaRaisedDropdownMenu
import com.azimulkabir.actua.ui.components.ActuaListRow
import com.azimulkabir.actua.ui.components.ActuaSheetCard
import com.azimulkabir.actua.ui.components.ActuaSheetContent
import com.azimulkabir.actua.ui.components.ActuaSheetTitle
import com.azimulkabir.actua.ui.components.ActuaSwitchMenuItem
import com.azimulkabir.actua.ui.settings.BudgetSelectionItem
import com.azimulkabir.actua.ui.theme.Spacing

/** A whole-month action from the Budget menu's Budget actions row; each opens its existing preview or runs as before. */
internal sealed interface BudgetMenuAction {
    data class ApplyTemplates(val overwrite: Boolean) : BudgetMenuAction
    data object MonthEndCleanup : BudgetMenuAction
    data object CopyLastMonth : BudgetMenuAction
    data class Average(val months: Int) : BudgetMenuAction
    data object SetBudgetsToZero : BudgetMenuAction
}

/**
 * The Budget menu, a dropdown from the app icon at the left of the Budget toolbar: every budget-wide
 * control in one place. Rows that open something else close the menu first; Plan view closes it too, as before.
 */
@Composable
internal fun BudgetMenu(
    expanded: Boolean,
    /** Local budgets; the Switch budget row shows only when there is more than one. */
    budgetOptions: List<BudgetSelectionItem>,
    activeBudgetId: String?,
    onSelectBudget: (String) -> Unit,
    /** The synced budget type, `"envelope"` or `"tracking"`; null leaves the row out. */
    budgetType: String?,
    /** Asks to change the type; the caller confirms first, as every budget type change does. */
    onBudgetTypeChange: (String) -> Unit,
    onBudgetAction: (BudgetMenuAction) -> Unit,
    planView: Boolean,
    onPlanViewChange: (Boolean) -> Unit,
    onEditOrder: (() -> Unit)?,
    onExpandAll: () -> Unit,
    onCollapseAll: () -> Unit,
    /** Opens New category with a group choice; null leaves the item out (a budget with no groups). */
    onAddCategory: (() -> Unit)?,
    onAddGroup: (() -> Unit)?,
    /** The selected month's note; null hides the row (the global Notes display setting is off). */
    monthNote: String?,
    onMonthNote: () -> Unit,
    onDisplayOptions: () -> Unit,
    onDismiss: () -> Unit,
) {
    // Budget actions start collapsed each time the menu opens.
    var actionsExpanded by remember(expanded) { mutableStateOf(false) }
    var budgetsExpanded by remember(expanded) { mutableStateOf(false) }
    var typeExpanded by remember(expanded) { mutableStateOf(false) }
    var categoriesExpanded by remember(expanded) { mutableStateOf(false) }
    val activeBudgetName = budgetOptions.firstOrNull { it.id == activeBudgetId }?.name
    // The table behind shares the menu's tint, so the menu gets a raised colour, an outline and a shadow to stand apart.
    ActuaRaisedDropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        if (budgetOptions.size > 1) {
            val toggleBudgets = { budgetsExpanded = !budgetsExpanded }
            val budgetsRotation by animateFloatAsState(if (budgetsExpanded) 180f else 0f, label = "switchBudgetChevron")
            DropdownMenuItem(
                text = {
                    Column {
                        Text(
                            text = activeBudgetName ?: stringResource(R.string.budget_switch_budget),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (activeBudgetName != null) {
                            Text(
                                text = stringResource(R.string.budget_switch_budget),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                leadingIcon = { Icon(Icons.Outlined.FolderOpen, contentDescription = null) },
                trailingIcon = {
                    Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null, modifier = Modifier.rotate(budgetsRotation))
                },
                onClick = toggleBudgets,
                modifier = Modifier.semantics {
                    if (budgetsExpanded) collapse { toggleBudgets(); true } else expand { toggleBudgets(); true }
                },
            )
            if (budgetsExpanded) {
                // The active budget is marked and does nothing; another one switches through the same path as Settings.
                budgetOptions.forEach { option ->
                    val active = option.id == activeBudgetId
                    DropdownMenuItem(
                        text = { Text(option.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = {
                            Icon(
                                if (active) Icons.Outlined.Check else Icons.Outlined.FolderOpen,
                                contentDescription = null,
                                tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        onClick = { if (active) onDismiss() else onSelectBudget(option.id) },
                        contentPadding = PaddingValues(start = Spacing.xl, end = Spacing.md),
                        modifier = Modifier.semantics { selected = active },
                    )
                }
            }
            HorizontalDivider()
        }
        if (budgetType != null) {
            BudgetTypeItems(
                budgetType = budgetType,
                expanded = typeExpanded,
                onToggle = { typeExpanded = !typeExpanded },
                onChange = onBudgetTypeChange,
            )
            HorizontalDivider()
        }
        ActuaExpandableMenuItem(
            label = stringResource(R.string.budget_actions),
            icon = Icons.Outlined.AutoAwesome,
            expanded = actionsExpanded,
            onToggle = { actionsExpanded = !actionsExpanded },
        )
        if (actionsExpanded) BudgetActionItems(onBudgetAction)
        HorizontalDivider()
        ActuaSwitchMenuItem(
            label = stringResource(R.string.budget_plan_view),
            checked = planView,
            onCheckedChange = onPlanViewChange,
            icon = Icons.Outlined.ViewAgenda,
        )
        // Everything about categories and groups, folded away like Budget actions.
        val categoryItems = listOfNotNull(
            onAddCategory?.let { Triple(stringResource(R.string.categories_add_category), Icons.Outlined.Add, it) },
            onAddGroup?.let { Triple(stringResource(R.string.categories_add_group), Icons.Outlined.CreateNewFolder, it) },
            onEditOrder?.let { Triple(stringResource(R.string.category_order_edit), Icons.Outlined.SwapVert, it) },
            Triple(stringResource(R.string.budget_expand_all_groups), Icons.Outlined.UnfoldMore, onExpandAll),
            Triple(stringResource(R.string.budget_collapse_all_groups), Icons.Outlined.UnfoldLess, onCollapseAll),
        )
        ActuaExpandableMenuItem(
            label = stringResource(R.string.budget_menu_categories),
            icon = Icons.Outlined.Category,
            expanded = categoriesExpanded,
            onToggle = { categoriesExpanded = !categoriesExpanded },
        )
        if (categoriesExpanded) {
            categoryItems.forEach { (label, icon, onClick) -> ActuaMenuItem(label, icon, indented = true, onClick = onClick) }
        }
        HorizontalDivider()
        if (monthNote != null) {
            DropdownMenuItem(
                text = {
                    Column {
                        Text(stringResource(R.string.budget_month_note))
                        monthNote.lineSequence().firstOrNull { it.isNotBlank() }?.let { firstLine ->
                            Text(
                                text = firstLine,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Notes, contentDescription = null) },
                onClick = onMonthNote,
            )
        }
        ActuaMenuItem(stringResource(R.string.budget_display_options_menu), Icons.Outlined.Tune, onClick = onDisplayOptions)
    }
}

/**
 * The Budget type row, showing the current type, and when expanded the two types with the current
 * one checked. Choosing the other type hands it to [onChange], which confirms before changing it.
 */
@Composable
private fun BudgetTypeItems(budgetType: String, expanded: Boolean, onToggle: () -> Unit, onChange: (String) -> Unit) {
    val types = listOf(
        "envelope" to stringResource(R.string.settings_budget_type_envelope),
        "tracking" to stringResource(R.string.settings_budget_type_tracking),
    )
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, label = "budgetTypeChevron")
    DropdownMenuItem(
        text = {
            Column {
                Text(stringResource(R.string.settings_budget_type))
                types.firstOrNull { it.first == budgetType }?.let { (_, label) ->
                    Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        leadingIcon = { Icon(Icons.Outlined.AccountBalanceWallet, contentDescription = null) },
        trailingIcon = { Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null, modifier = Modifier.rotate(rotation)) },
        onClick = onToggle,
        modifier = Modifier.semantics {
            if (expanded) collapse { onToggle(); true } else expand { onToggle(); true }
        },
    )
    if (expanded) {
        types.forEach { (type, label) ->
            val current = type == budgetType
            DropdownMenuItem(
                text = { Text(label) },
                leadingIcon = {
                    if (current) Icon(Icons.Outlined.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    else Spacer(Modifier.size(24.dp))
                },
                onClick = { if (!current) onChange(type) },
                contentPadding = PaddingValues(start = Spacing.xl, end = Spacing.md),
                modifier = Modifier.semantics { selected = current },
            )
        }
    }
}

/** The whole-month budget actions that used to live behind the sparkle button, in the same order, indented under their row. */
@Composable
private fun BudgetActionItems(onAction: (BudgetMenuAction) -> Unit) {
    val rows = buildList<Triple<String, ImageVector, BudgetMenuAction>> {
        add(Triple(stringResource(R.string.budget_apply_templates), Icons.Outlined.AutoAwesome, BudgetMenuAction.ApplyTemplates(overwrite = false)))
        add(Triple(stringResource(R.string.budget_overwrite_templates), Icons.Outlined.RestartAlt, BudgetMenuAction.ApplyTemplates(overwrite = true)))
        add(Triple(stringResource(R.string.budget_month_end_cleanup), Icons.Outlined.CleaningServices, BudgetMenuAction.MonthEndCleanup))
        add(Triple(stringResource(R.string.budget_copy_last_month), Icons.Outlined.Replay, BudgetMenuAction.CopyLastMonth))
        listOf(3, 6, 12).forEach { months ->
            val label = if (months == 12) stringResource(R.string.budget_set_yearly_average)
                else stringResource(R.string.budget_set_month_average, months)
            add(Triple(label, Icons.Outlined.Calculate, BudgetMenuAction.Average(months)))
        }
        add(Triple(stringResource(R.string.budget_set_budgets_zero), Icons.Outlined.DeleteSweep, BudgetMenuAction.SetBudgetsToZero))
    }
    rows.forEach { (label, icon, action) ->
        val destructive = action == BudgetMenuAction.SetBudgetsToZero
        val color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
        DropdownMenuItem(
            text = { Text(label, color = color) },
            leadingIcon = {
                Icon(icon, contentDescription = null, tint = if (destructive) color else MaterialTheme.colorScheme.onSurfaceVariant)
            },
            onClick = { onAction(action) },
            contentPadding = PaddingValues(start = Spacing.xl, end = Spacing.md),
        )
    }
}

/** Hidden categories, grouped, and hidden groups, each with an explicit Unhide button. Opened from Display options. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HiddenCategoriesSheet(
    groups: List<BudgetGroup>,
    onUnhideCategory: (group: String, category: String) -> Unit,
    onUnhideGroup: (group: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val withHiddenCategories = groups.filter { group -> group.categories.any { it.hidden } }
    val hiddenGroups = groups.filter { it.hidden }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        ActuaSheetContent {
            ActuaSheetTitle(stringResource(R.string.budget_hidden_categories))
            if (withHiddenCategories.isEmpty() && hiddenGroups.isEmpty()) {
                Text(
                    stringResource(R.string.budget_hidden_categories_none),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.sheetGutter(),
                )
            }
            withHiddenCategories.forEach { group ->
                HiddenSectionLabel(group.name)
                ActuaSheetCard {
                    group.categories.filter { it.hidden }.forEachIndexed { index, category ->
                        if (index > 0) ActuaCardDivider()
                        HiddenRow(category.name) { onUnhideCategory(group.name, category.name) }
                    }
                }
            }
            if (hiddenGroups.isNotEmpty()) {
                HiddenSectionLabel(stringResource(R.string.budget_hidden_groups))
                ActuaSheetCard {
                    hiddenGroups.forEachIndexed { index, group ->
                        if (index > 0) ActuaCardDivider()
                        HiddenRow(group.name) { onUnhideGroup(group.name) }
                    }
                }
            }
        }
    }
}

private fun Modifier.sheetGutter() =
    padding(start = Spacing.screenHorizontal + Spacing.xs, end = Spacing.screenHorizontal)

@Composable
private fun HiddenSectionLabel(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.sheetGutter().padding(top = Spacing.sm),
    )
}

@Composable
private fun HiddenRow(name: String, onUnhide: () -> Unit) {
    val description = stringResource(R.string.budget_unhide_named, name)
    ActuaListRow(
        title = { Text(name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        trailing = {
            TextButton(
                onClick = onUnhide,
                modifier = Modifier.semantics { contentDescription = description },
            ) { Text(stringResource(R.string.budget_unhide)) }
        },
    )
}
