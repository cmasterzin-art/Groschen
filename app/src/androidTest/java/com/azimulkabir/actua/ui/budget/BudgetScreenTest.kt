package com.azimulkabir.actua.ui.budget

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import androidx.compose.ui.semantics.SemanticsActions
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.budget.model.ActualCategoryGroup
import com.azimulkabir.actua.model.BudgetCategory
import com.azimulkabir.actua.model.BudgetGroup
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Regression coverage for issue #619: category group collapse state must survive leaving and returning to Budget. */
@RunWith(AndroidJUnit4::class)
class BudgetScreenTest {
    @get:Rule val compose = createComposeRule()
    private val context get() = ApplicationProvider.getApplicationContext<Context>()

    /** Group-header and menu labels come from resources, so assertions follow the app language. */
    private fun label(resId: Int, vararg args: Any) = context.getString(resId, *args)

    @Before fun clear() {
        context.getSharedPreferences("budget_ui_preferences", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("active_budget", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test fun collapsedGroupSurvivesLeavingAndReturningToBudgetScreen() {
        var showScreen by mutableStateOf(true)
        compose.setContent {
            MaterialTheme {
                if (showScreen) BudgetScreen()
            }
        }

        compose.onNodeWithContentDescription(label(R.string.budget_collapse_group, "Monthly bills")).performClick()
        compose.onNodeWithContentDescription(label(R.string.budget_expand_group, "Monthly bills")).assertExists()

        // Simulate leaving the Budget tab (screen torn down) and coming back to it.
        compose.runOnIdle { showScreen = false }
        compose.runOnIdle { showScreen = true }

        compose.onNodeWithContentDescription(label(R.string.budget_expand_group, "Monthly bills")).assertExists()
    }

    @Test fun addsCategoryToTheGroupFromItsBudgetActions() {
        val created = mutableListOf<Pair<String, String>>()
        compose.setContent {
            MaterialTheme {
                BudgetScreen(onCreateCategory = { group, name -> created += group to name })
            }
        }

        compose.onNodeWithContentDescription(label(R.string.budget_collapse_group, "Monthly bills"))
            .performSemanticsAction(SemanticsActions.OnLongClick)
        compose.onNodeWithText(label(R.string.categories_add_category)).performClick()
        compose.onNodeWithText(label(R.string.categories_group)).assertDoesNotExist()
        compose.onNodeWithText(label(R.string.fs_name)).performTextInput("Insurance")
        compose.onNodeWithText(label(R.string.action_add)).performClick()

        compose.runOnIdle { assertEquals(listOf("Monthly bills" to "Insurance"), created) }
    }

    @Test fun groupLongPressSortsAndConfirmsDeletion() {
        val source = ActualCategoryGroup("source", "Monthly bills", false, false, 1.0, emptyList())
        val target = ActualCategoryGroup("target", "Other expenses", false, false, 2.0, emptyList())
        val sorted = mutableListOf<Pair<String, Boolean>>()
        val deleted = mutableListOf<Pair<String, String>>()
        compose.setContent {
            MaterialTheme {
                BudgetScreen(
                    onSortCategories = { name, descending -> sorted += name to descending },
                    loadCategoryGroupsForDelete = { listOf(source, target) },
                    onDeleteGroup = { group, destination -> deleted += group to destination },
                )
            }
        }
        val header = compose.onNodeWithContentDescription(label(R.string.budget_collapse_group, source.name))
        header.performSemanticsAction(SemanticsActions.OnLongClick)
        compose.onNodeWithText(label(R.string.categories_sort_descending)).performScrollTo().performClick()
        compose.runOnIdle { assertEquals(listOf(source.name to true), sorted) }
        header.performSemanticsAction(SemanticsActions.OnLongClick)
        compose.onNodeWithText(label(R.string.categories_delete_group)).performScrollTo().performClick()
        compose.runOnIdle { assertEquals(emptyList<Pair<String, String>>(), deleted) }
        compose.onNodeWithText(label(R.string.action_delete)).performClick()
        compose.runOnIdle { assertEquals(listOf(source.id to target.id), deleted) }
    }

    @Test fun categoryLongPressConfirmsDeletion() {
        val category = BudgetCategory("Rent", 200, 20, id = "rent")
        val deleted = mutableListOf<Pair<String, String>>()
        compose.setContent {
            MaterialTheme {
                BudgetScreen(
                    groups = listOf(BudgetGroup("Monthly bills", listOf(category))),
                    onDeleteCategory = { group, name, _, onChanged ->
                        deleted += group to name
                        onChanged()
                    },
                )
            }
        }
        compose.onNodeWithText(category.name, useUnmergedTree = true).performTouchInput { longClick() }
        compose.onNodeWithText(label(R.string.action_delete)).performScrollTo().performClick()
        compose.runOnIdle { assertEquals(emptyList<Pair<String, String>>(), deleted) }
        compose.onNodeWithText(label(R.string.action_delete)).performClick()
        compose.runOnIdle { assertEquals(listOf("Monthly bills" to "Rent"), deleted) }
    }

    @Test fun collapseAllPersistsAcrossRecomposition() {
        var showScreen by mutableStateOf(true)
        compose.setContent {
            MaterialTheme {
                if (showScreen) BudgetScreen()
            }
        }

        compose.onNodeWithContentDescription(label(R.string.budget_display_options)).performClick()
        compose.onNodeWithText(label(R.string.budget_menu_categories)).performClick()
        compose.onNodeWithText(label(R.string.budget_collapse_all_groups)).performScrollTo().performClick()
        compose.onNodeWithContentDescription(label(R.string.budget_expand_group, "Monthly bills")).assertExists()

        compose.runOnIdle { showScreen = false }
        compose.runOnIdle { showScreen = true }

        compose.onNodeWithContentDescription(label(R.string.budget_expand_group, "Monthly bills")).assertExists()
        compose.onNodeWithContentDescription(label(R.string.budget_expand_group, "Daily spending")).assertExists()
    }

    @Test fun hiddenCategoriesAreUnhiddenFromDisplayOptions() {
        val unhidden = mutableListOf<Pair<String, String>>()
        val groups = listOf(BudgetGroup("Monthly bills", listOf(
            BudgetCategory("Rent", 0, 0, hidden = true),
            BudgetCategory("Power", 0, 0),
        )))
        compose.setContent {
            MaterialTheme {
                BudgetScreen(groups = groups, onSetCategoryHidden = { group, category, hidden, _ ->
                    if (!hidden) unhidden += group to category
                })
            }
        }
        compose.onNodeWithContentDescription(label(R.string.budget_display_options)).performClick()
        compose.onNodeWithText(label(R.string.budget_display_options_menu)).performScrollTo().performClick()
        compose.onNodeWithText(label(R.string.budget_hidden_categories)).performScrollTo().performClick()
        compose.onNodeWithContentDescription(label(R.string.budget_unhide_named, "Rent")).performClick()
        compose.runOnIdle { assertEquals(listOf("Monthly bills" to "Rent"), unhidden) }
    }

    @Test fun currentMonthShortcutHonorsTheSameBoundsAsTheArrows() {
        val previous = java.time.YearMonth.now().minusMonths(12)
        compose.setContent {
            MaterialTheme {
                BudgetScreen(month = previous.toString(), monthRange = previous..previous)
            }
        }
        compose.onNodeWithTag("budgetMonthPicker").performClick()
        compose.onNodeWithText(label(R.string.budget_current_month)).assertIsNotEnabled()
    }

    @Test fun monthArrowsMoveOneMonthWithinTheRange() {
        val months = mutableListOf<String>()
        compose.setContent {
            MaterialTheme {
                BudgetScreen(
                    month = "2026-03",
                    onMonthChange = { months += it },
                    monthRange = java.time.YearMonth.of(2026, 1)..java.time.YearMonth.of(2026, 3),
                )
            }
        }
        compose.onNodeWithContentDescription(label(R.string.budget_next_month)).assertIsNotEnabled()
        compose.onNodeWithContentDescription(label(R.string.budget_previous_month)).performClick()
        compose.runOnIdle { assertEquals(listOf("2026-02"), months) }
    }
}
