package com.azimulkabir.actua.ui.budget

import android.content.Context
import androidx.compose.material3.MaterialTheme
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
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** #1979: the budget's own settings moved from Settings → Budget to the Budget menu and Display options. */
@RunWith(AndroidJUnit4::class)
class BudgetMenuSettingsTest {
    @get:Rule val compose = createComposeRule()

    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private fun label(id: Int) = context.getString(id)

    private val typeChanges = mutableListOf<String>()
    private val incomeGroupChanges = mutableListOf<Boolean>()
    private val created = mutableListOf<Pair<String, String>>()

    private fun setBudget() {
        compose.setContent {
            MaterialTheme {
                BudgetScreen(
                    budgetType = "envelope",
                    onBudgetTypeChange = { typeChanges += it },
                    onHideIncomeGroupChange = { incomeGroupChanges += it },
                    onCreateCategory = { group, name -> created += group to name },
                )
            }
        }
    }

    private fun openMenu() {
        compose.onNodeWithContentDescription(label(R.string.budget_display_options)).performClick()
    }

    private fun chooseTracking() {
        openMenu()
        compose.onNodeWithText(label(R.string.settings_budget_type)).performClick()
        compose.onNodeWithText(label(R.string.settings_budget_type_tracking)).performScrollTo().performClick()
    }

    @Test fun cancellingTheBudgetTypeChangeLeavesItUnchanged() {
        setBudget()
        chooseTracking()
        compose.onNodeWithText(label(R.string.budget_type_confirm_title_tracking)).assertExists()
        compose.onNodeWithText(label(R.string.common_cancel)).performClick()
        compose.runOnIdle { assertEquals(emptyList<String>(), typeChanges) }
    }

    @Test fun confirmingTheBudgetTypeChangeAppliesIt() {
        setBudget()
        chooseTracking()
        compose.onNodeWithText(label(R.string.budget_type_confirm_action)).performClick()
        compose.runOnIdle { assertEquals(listOf("tracking"), typeChanges) }
    }

    @Test fun hideIncomeGroupAndCategoryColorsLiveInDisplayOptions() {
        setBudget()
        openMenu()
        compose.onNodeWithText(label(R.string.budget_display_options_menu)).performScrollTo().performClick()
        compose.onNodeWithText(label(R.string.settings_hide_income_group)).performScrollTo().performClick()
        compose.runOnIdle { assertEquals(listOf(true), incomeGroupChanges) }
        compose.onNodeWithText(label(R.string.settings_category_status_colors)).performScrollTo().performClick()
        compose.onNodeWithText(label(R.string.settings_page_category_colors)).assertExists()
    }

    @Test fun addCategoryFromTheMenuOffersAGroupChoice() {
        setBudget()
        openMenu()
        compose.onNodeWithText(label(R.string.budget_menu_categories)).performClick()
        compose.onNodeWithText(label(R.string.categories_add_category)).performScrollTo().performClick()
        compose.onNodeWithText(label(R.string.categories_group)).assertExists()
        compose.onNode(hasSetTextAction()).performTextInput("Pets")
        compose.onNodeWithText(label(R.string.action_add)).performClick()
        compose.runOnIdle { assertEquals("Pets", created.single().second) }
    }
}
