package com.azimulkabir.actua.ui.budget

import com.azimulkabir.actua.ui.theme.isFlatLayout
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.preferences.BudgetDisplayOptions
import com.azimulkabir.actua.ui.components.ActuaCardDivider
import com.azimulkabir.actua.ui.components.ActuaListRow
import com.azimulkabir.actua.ui.components.ActuaSheetCard
import com.azimulkabir.actua.ui.components.ActuaSheetContent
import com.azimulkabir.actua.ui.components.ActuaSheetTitle
import com.azimulkabir.actua.ui.settings.CategoryStatusColorSettings
import com.azimulkabir.actua.ui.theme.LocalCategoryStatusColors
import com.azimulkabir.actua.ui.theme.Spacing

/**
 * The Budget tab's device-local display switches. Each switch applies immediately.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BudgetDisplayOptionsSheet(
    options: BudgetDisplayOptions,
    onOptionsChange: (BudgetDisplayOptions) -> Unit,
    planView: Boolean,
    onDismiss: () -> Unit,
    /** How many categories and groups are hidden, shown on the Hidden categories row. */
    hiddenCount: Int = 0,
    /** Opens the hidden categories list; null leaves the row out. */
    onOpenHiddenCategories: (() -> Unit)? = null,
    hideIncomeGroup: Boolean = false,
    /** Changes the device-local Hide income group switch; null leaves the switch out. */
    onHideIncomeGroupChange: ((Boolean) -> Unit)? = null,
    /** Opens the category status colors page; null leaves the row out. */
    onOpenCategoryColors: (() -> Unit)? = null,
) {
    val statusColors = LocalCategoryStatusColors.current
    val statusDots = statusColors?.showDots ?: true

    ModalBottomSheet(onDismissRequest = onDismiss) {
        ActuaSheetContent {
            ActuaSheetTitle(stringResource(R.string.budget_display_options_title))
            OptionsSection(stringResource(R.string.budget_options_section_page)) {
                OptionSwitchRow(stringResource(R.string.budget_show_overview), options.showOverview) {
                    onOptionsChange(options.copy(showOverview = it))
                }
                OptionDivider()
                OptionSwitchRow(stringResource(R.string.budget_show_warnings), options.showBudgetStatusBanners) {
                    onOptionsChange(options.copy(showBudgetStatusBanners = it))
                }
                OptionDivider()
                OptionSwitchRow(stringResource(R.string.budget_show_filters), options.showCategoryFilters) {
                    onOptionsChange(options.copy(showCategoryFilters = it))
                }
            }
            OptionsSection(stringResource(R.string.budget_options_section_rows)) {
                OptionSwitchRow(
                    if (planView) stringResource(R.string.budget_show_spending_details)
                    else stringResource(R.string.budget_show_spent_column),
                    options.showSpent,
                ) { onOptionsChange(options.copy(showSpent = it)) }
                OptionDivider()
                OptionSwitchRow(stringResource(R.string.budget_show_progress_bars), options.showProgressBars) {
                    onOptionsChange(options.copy(showProgressBars = it))
                }
                OptionDivider()
                OptionSwitchRow(
                    stringResource(R.string.budget_show_status_dots),
                    statusDots,
                    stringResource(R.string.settings_category_status_dot_description),
                ) { statusColors?.updateShowDots(it) }
                if (onOpenCategoryColors != null) {
                    OptionDivider()
                    OptionLinkRow(
                        stringResource(R.string.settings_category_status_colors),
                        stringResource(R.string.settings_category_status_colors_description),
                        onClick = onOpenCategoryColors,
                    )
                }
                OptionDivider()
                OptionSwitchRow(stringResource(R.string.budget_show_balance_pills), options.showBalancePills) {
                    onOptionsChange(options.copy(showBalancePills = it))
                }
                OptionDivider()
                OptionSwitchRow(stringResource(R.string.budget_show_goal_icons), options.showGoalIcons) {
                    onOptionsChange(options.copy(showGoalIcons = it))
                }
                OptionDivider()
                OptionSwitchRow(stringResource(R.string.budget_show_category_icons), options.showCategoryIcons) {
                    onOptionsChange(options.copy(showCategoryIcons = it))
                }
                OptionDivider()
                OptionSwitchRow(stringResource(R.string.budget_show_group_totals), options.showGroupTotals) {
                    onOptionsChange(options.copy(showGroupTotals = it))
                }
                if (!planView) {
                    OptionDivider()
                    // The Flat layout style always draws the table edge to edge without changing the
                    // saved choice, so the switch shows on and locked until the style is Card again.
                    val flatLayout = isFlatLayout()
                    OptionSwitchRow(
                        stringResource(R.string.budget_flat_table),
                        options.flatTable || flatLayout,
                        stringResource(
                            if (flatLayout) R.string.budget_flat_table_layout_style else R.string.budget_flat_table_description,
                        ),
                        enabled = !flatLayout,
                    ) { onOptionsChange(options.copy(flatTable = it)) }
                }
            }
            OptionsSection(stringResource(R.string.budget_options_section_categories)) {
                OptionSwitchRow(stringResource(R.string.budget_hide_fully_spent), options.hideFullySpent) {
                    onOptionsChange(options.copy(hideFullySpent = it))
                }
                if (onHideIncomeGroupChange != null) {
                    OptionDivider()
                    OptionSwitchRow(stringResource(R.string.settings_hide_income_group), hideIncomeGroup, onCheckedChange = onHideIncomeGroupChange)
                }
                OptionDivider()
                OptionSwitchRow(stringResource(R.string.budget_show_hidden), options.showHidden) {
                    onOptionsChange(options.copy(showHidden = it))
                }
                if (onOpenHiddenCategories != null) {
                    OptionDivider()
                    OptionLinkRow(
                        stringResource(R.string.budget_hidden_categories),
                        trailingText = hiddenCount.toString(),
                        onClick = onOpenHiddenCategories,
                    )
                }
            }
        }
    }
}

/**
 * A section styled like the settings screens: a primary label over a rounded card of switch rows.
 */
@Composable
private fun OptionsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Text(
        title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(
            start = Spacing.screenHorizontal + Spacing.xs,
            end = Spacing.screenHorizontal,
            top = Spacing.sm,
        ),
    )
    ActuaSheetCard { content() }
}

/** Divider between the rows of an options card, inset like the Settings cards. */
@Composable
private fun OptionDivider() = ActuaCardDivider(inset = Spacing.screenHorizontal)

/**
 * A switch row built like the Settings toggles: a title with an optional grey [detail] and a trailing
 * switch, toggling as a whole and announced as a single switch.
 */
@Composable
private fun OptionSwitchRow(
    label: String,
    checked: Boolean,
    detail: String? = null,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    ActuaListRow(
        title = { Text(label, style = MaterialTheme.typography.bodyLarge) },
        subtitle = detail?.let {
            { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        },
        trailing = { Switch(checked = checked, onCheckedChange = null, enabled = enabled) },
        enabled = enabled,
        onClick = { onCheckedChange(!checked) },
        modifier = Modifier.semantics(mergeDescendants = true) {
            role = Role.Switch
            toggleableState = ToggleableState(checked)
        },
    )
}

/** A row that opens another page: a title, an optional grey [detail] or [trailingText], and a chevron. */
@Composable
private fun OptionLinkRow(label: String, detail: String? = null, trailingText: String? = null, onClick: () -> Unit) {
    ActuaListRow(
        title = { Text(label, style = MaterialTheme.typography.bodyLarge) },
        subtitle = detail?.let {
            { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        },
        trailing = {
            trailingText?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        onClick = onClick,
        modifier = Modifier.semantics(mergeDescendants = true) { role = Role.Button },
    )
}

/** The category status colors page (formerly Settings → Budget → Category status colors), opened from Display options. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CategoryStatusColorsSheet(onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        ActuaSheetContent {
            ActuaSheetTitle(stringResource(R.string.settings_page_category_colors))
            CategoryStatusColorSettings()
        }
    }
}
