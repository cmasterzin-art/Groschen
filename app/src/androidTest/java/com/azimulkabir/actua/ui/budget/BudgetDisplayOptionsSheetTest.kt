package com.azimulkabir.actua.ui.budget

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.preferences.BudgetDisplayOptions
import com.azimulkabir.actua.ui.theme.CategoryStatusColorState
import com.azimulkabir.actua.ui.theme.LayoutStyle
import com.azimulkabir.actua.ui.theme.LocalCategoryStatusColors
import com.azimulkabir.actua.ui.theme.LocalLayoutStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** #1312: the short Budget menu, the collapsible Display options sheet, and Copy last month in the sparkle sheet. */
@RunWith(AndroidJUnit4::class)
class BudgetDisplayOptionsSheetTest {
    @get:Rule val compose = createComposeRule()

    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private fun label(id: Int) = context.getString(id)

    private var options by mutableStateOf(BudgetDisplayOptions())
    private var copied = 0
    private val createdGroups = mutableListOf<String>()

    private fun setBudget(
        statusColors: CategoryStatusColorState? = null,
        layoutStyle: LayoutStyle = LayoutStyle.Card,
        budgetView: String = "Plan",
    ) {
        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalCategoryStatusColors provides statusColors, LocalLayoutStyle provides layoutStyle) {
                    BudgetScreen(
                        budgetView = budgetView,
                        displayOptions = options,
                        onDisplayOptionsChange = { options = it },
                        onCopyPreviousMonth = { copied++ },
                        onCreateGroup = { createdGroups += it },
                        categoryOrderContent = {},
                    )
                }
            }
        }
    }

    private fun openMenu() {
        compose.onNodeWithContentDescription(label(R.string.budget_display_options)).performClick()
    }

    private fun openSheet() {
        openMenu()
        compose.onNodeWithText(label(R.string.budget_display_options_menu)).performScrollTo().performClick()
    }

    @Test fun theMenuIsShortAndDisplaySwitchesLiveInTheSheet() {
        setBudget()
        openMenu()
        compose.onNodeWithText(label(R.string.budget_plan_view)).assertExists()
        // Category and group items are folded under one section until it is expanded.
        compose.onNodeWithText(label(R.string.categories_add_group)).assertDoesNotExist()
        compose.onNodeWithText(label(R.string.category_order_edit)).assertDoesNotExist()
        compose.onNodeWithText(label(R.string.budget_expand_all_groups)).assertDoesNotExist()
        val plan = compose.onNodeWithText(label(R.string.budget_plan_view)).fetchSemanticsNode().boundsInRoot
        val categories = compose.onNodeWithText(label(R.string.budget_menu_categories)).fetchSemanticsNode().boundsInRoot
        assertTrue(categories.top >= plan.bottom)
        compose.onNodeWithText(label(R.string.budget_menu_categories)).performClick()
        compose.onNodeWithText(label(R.string.categories_add_group)).assertExists()
        compose.onNodeWithText(label(R.string.category_order_edit)).assertExists()
        compose.onNodeWithText(label(R.string.budget_expand_all_groups)).performScrollTo().assertExists()
        compose.onNodeWithText(label(R.string.budget_collapse_all_groups)).performScrollTo().assertExists()
        compose.onNodeWithText(label(R.string.budget_display_options_menu)).assertExists()
        compose.onNodeWithText(label(R.string.budget_show_overview)).assertDoesNotExist()
        compose.onNodeWithText(label(R.string.budget_show_balance_pills)).assertDoesNotExist()
        compose.onNodeWithText(label(R.string.budget_copy_last_month)).assertDoesNotExist()
        compose.onNodeWithText(label(R.string.budget_actions)).assertExists()
    }

    @Test fun allSectionsAreAlwaysVisibleInTheSheet() {
        setBudget()
        openSheet()
        // Page, Each category row, and Categories shown are all visible immediately.
        compose.onNodeWithText(label(R.string.budget_show_overview)).assertExists()
        compose.onNodeWithText(label(R.string.budget_show_goal_icons)).assertExists()
        compose.onNodeWithText(label(R.string.budget_hide_fully_spent)).performScrollTo().assertExists()
    }

    @Test fun aSwitchInTheSheetAppliesImmediately() {
        setBudget()
        openSheet()

        compose.onNodeWithText(label(R.string.budget_show_goal_icons)).performScrollTo().performClick()

        assertFalse(options.showGoalIcons)
        assertTrue(options.showBalancePills)

        compose.onNodeWithText(label(R.string.budget_show_category_icons)).performScrollTo().performClick()

        assertTrue(options.showCategoryIcons)
    }

    @Test fun flatLayoutStyleLocksEdgeToEdgeGroupsOnWithoutChangingTheSavedChoice() {
        options = options.copy(flatTable = false)
        setBudget(layoutStyle = LayoutStyle.Flat, budgetView = "Table")
        openSheet()

        val edgeToEdge = compose.onNodeWithText(label(R.string.budget_flat_table))
        edgeToEdge.performScrollTo().assertIsOn().assertIsNotEnabled()
        compose.onNodeWithText(label(R.string.budget_flat_table_layout_style)).assertExists()
        edgeToEdge.performClick()

        assertFalse(options.flatTable)
    }

    @Test fun cardLayoutStyleKeepsTheSavedEdgeToEdgeChoiceEditable() {
        options = options.copy(flatTable = false)
        setBudget(layoutStyle = LayoutStyle.Card, budgetView = "Table")
        openSheet()

        compose.onNodeWithText(label(R.string.budget_flat_table)).performScrollTo().assertIsOff().assertIsEnabled().performClick()

        assertTrue(options.flatTable)
    }

    @Test fun statusDotsFollowTheSharedSetting() {
        val state = CategoryStatusColorState(context)
        val before = state.showDots
        try {
            state.updateShowDots(true)
            setBudget(state)
            openSheet()
            compose.onNodeWithText(label(R.string.budget_show_status_dots)).performScrollTo().performClick()
            assertFalse(state.showDots)
        } finally {
            state.updateShowDots(before)
        }
    }

    @Test fun useAccentColorMovedToDisplaySettings() {
        setBudget(CategoryStatusColorState(context))
        openSheet()
        compose.onNodeWithText(label(R.string.settings_color_balances)).assertDoesNotExist()
    }

    @Test fun budgetActionsAreCollapsedInTheBudgetMenuAndCopyLastMonthRuns() {
        setBudget()
        openMenu()
        compose.onNodeWithText(label(R.string.budget_copy_last_month)).assertDoesNotExist()
        compose.onNodeWithText(label(R.string.budget_actions)).performClick()
        compose.onNodeWithText(label(R.string.budget_apply_templates)).assertExists()
        compose.onNodeWithText(label(R.string.budget_set_budgets_zero)).performScrollTo().assertExists()
        compose.onNodeWithText(label(R.string.budget_copy_last_month)).performScrollTo().performClick()
        assertEquals(1, copied)
        // The menu closes after copying.
        compose.onNodeWithText(label(R.string.budget_copy_last_month)).assertDoesNotExist()
    }

    @Test fun theSparkleButtonIsGone() {
        setBudget()
        compose.onNodeWithContentDescription(label(R.string.budget_apply_templates)).assertDoesNotExist()
        compose.onNodeWithContentDescription(label(R.string.budget_display_options)).assertExists()
        compose.onNodeWithContentDescription(label(R.string.common_search_actua)).assertExists()
        compose.onNodeWithContentDescription(label(R.string.budget_previous_month)).assertExists()
        compose.onNodeWithContentDescription(label(R.string.budget_next_month)).assertExists()
    }

    @Test fun addsAGroupFromTheBudgetMenu() {
        setBudget()
        openMenu()
        compose.onNodeWithText(label(R.string.budget_menu_categories)).performClick()
        compose.onNodeWithText(label(R.string.categories_add_group)).performScrollTo().performClick()
        compose.onNodeWithText(label(R.string.categories_new_group)).assertExists()
        compose.onNode(hasSetTextAction()).performTextInput("New expenses")
        compose.onNodeWithText(label(R.string.action_save)).performClick()
        compose.runOnIdle { assertEquals(listOf("New expenses"), createdGroups) }
    }
}
