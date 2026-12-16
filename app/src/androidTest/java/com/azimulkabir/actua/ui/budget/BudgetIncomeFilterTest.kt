package com.azimulkabir.actua.ui.budget

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.azimulkabir.actua.data.preferences.BudgetDisplayOptions
import com.azimulkabir.actua.model.BudgetCategory
import com.azimulkabir.actua.model.BudgetCategoryView
import com.azimulkabir.actua.model.BudgetGroup
import com.azimulkabir.actua.model.BudgetOverview
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BudgetIncomeFilterTest {
    @get:Rule val compose = createComposeRule()

    @Test fun incomeIsHiddenByCategoryFiltersAndReturnsInAll() {
        var budgetView by mutableStateOf("Plan")
        var categoryView by mutableStateOf(BudgetCategoryView.ALL)
        var hideFullySpent by mutableStateOf(false)
        var hideIncomeGroup by mutableStateOf(false)
        var favoritesOnly by mutableStateOf(false)
        val income = BudgetCategory(name = "Salary fixture", assigned = 0, spent = 150, actualAvailable = 150, id = "salary", isIncome = true)
        val expense = BudgetCategory(name = "Rent fixture", assigned = 200, spent = 50, id = "rent")
        val groups = listOf(
            BudgetGroup("Income fixture", listOf(income), isIncome = true),
            BudgetGroup("Expenses fixture", listOf(expense)),
        )

        compose.setContent {
            MaterialTheme {
                BudgetScreen(
                    groups = groups,
                    overview = BudgetOverview(0, 0, 0, 0),
                    budgetView = budgetView,
                    categoryView = categoryView.label,
                    hideIncomeGroup = hideIncomeGroup,
                    favoritesOnly = favoritesOnly,
                    favoriteCategoryIds = setOf("salary", "rent"),
                    displayOptions = BudgetDisplayOptions(showOverview = false, hideFullySpent = hideFullySpent),
                )
            }
        }

        val incomeHeader = compose.onNodeWithText("Income fixture")
        val incomeRow = compose.onNodeWithText("Salary fixture")
        val expenseRow = compose.onNodeWithText("Rent fixture")

        for (view in listOf("Plan", "Table")) {
            compose.runOnIdle { budgetView = view }
            incomeHeader.assertExists()
            incomeRow.assertExists()

            compose.runOnIdle { categoryView = BudgetCategoryView.MONEY_AVAILABLE }
            incomeHeader.assertDoesNotExist()
            incomeRow.assertDoesNotExist()
            expenseRow.assertExists()

            compose.runOnIdle {
                categoryView = BudgetCategoryView.ALL
                hideFullySpent = true
            }
            incomeHeader.assertDoesNotExist()
            incomeRow.assertDoesNotExist()
            expenseRow.assertExists()

            compose.runOnIdle { hideFullySpent = false }
            incomeHeader.assertExists()
            incomeRow.assertExists()
        }

        compose.runOnIdle { favoritesOnly = true }
        incomeHeader.assertDoesNotExist()
        incomeRow.assertExists()

        compose.runOnIdle {
            favoritesOnly = false
            hideIncomeGroup = true
        }
        incomeHeader.assertDoesNotExist()
        incomeRow.assertDoesNotExist()
    }
}
