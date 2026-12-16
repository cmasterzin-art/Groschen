package com.azimulkabir.actua.ui.budget

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.preferences.BudgetDisplayOptions
import com.azimulkabir.actua.model.BudgetCategory
import com.azimulkabir.actua.model.BudgetGroup
import com.azimulkabir.actua.model.BudgetOverview
import com.azimulkabir.actua.ui.components.formatMoneyCents
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The Plan view's category row offers the Table view's targets: details, budgeted, spent and balance. Plan rows
 * size to their content, so the targets are checked against a smaller minimum than the Table's 48dp cells.
 */
@RunWith(AndroidJUnit4::class)
class BudgetPlanCellActionsTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val category = BudgetCategory(name = "Plan actions fixture", assigned = 25, spent = 40, id = "plan-actions")
    private var transactions: Triple<BudgetCategory, Boolean, Boolean>? = null
    private var details: String? = null

    private fun showPlan(showSpent: Boolean = true) {
        compose.setContent {
            MaterialTheme {
                BudgetScreen(
                    groups = listOf(BudgetGroup("Plan actions group", listOf(category))),
                    overview = BudgetOverview(0, 0, 0, 0),
                    budgetView = "Plan",
                    displayOptions = BudgetDisplayOptions(
                        showOverview = false,
                        showBudgetStatusBanners = false,
                        showCategoryFilters = false,
                        showSpent = showSpent,
                    ),
                    onShowCategoryTransactions = { selected, monthOnly, returnToDetails ->
                        transactions = Triple(selected, monthOnly, returnToDetails)
                    },
                    onCategoryDetailsChange = { details = it },
                )
            }
        }
    }

    private fun target(clickLabel: Int) = compose.onNode(SemanticsMatcher(context.getString(clickLabel)) {
        it.config.getOrNull(SemanticsActions.OnClick)?.label == context.getString(clickLabel) &&
            it.config.getOrNull(SemanticsActions.OnLongClick)?.label == context.getString(R.string.budget_category_options)
    }).assertHeightIsAtLeast(32.dp)

    @Test fun theNameOpensDetails() {
        showPlan()
        compose.onNodeWithText(category.name, useUnmergedTree = true).performTouchInput { click() }
        compose.runOnIdle { assertEquals(category.id, details) }
    }

    @Test fun budgetedOpensTheBudgetEditor() {
        showPlan()
        target(R.string.budget_edit_budgeted).performTouchInput { click() }
        compose.onNodeWithContentDescription(context.getString(R.string.budget_details)).assertExists()
    }

    @Test fun spentOpensTransactionsForTheSelectedMonth() {
        showPlan()
        target(R.string.budget_transactions_month).performTouchInput { click() }
        compose.runOnIdle { assertEquals(Triple(category, true, false), transactions) }
    }

    @Test fun anOverspentBalanceOpensTheMoveSheet() {
        showPlan()
        target(R.string.budget_cover_overspending).performTouchInput { click() }
        compose.onNodeWithText(context.getString(R.string.budget_amount)).assertExists()
    }

    @Test fun eachHalfIsTappableAcrossItsWholeWidth() {
        showPlan()
        val budgeted = compose.onNodeWithTag("planBudgetedTarget").fetchSemanticsNode().boundsInRoot
        val spent = compose.onNodeWithTag("planSpentTarget").fetchSemanticsNode().boundsInRoot
        assertEquals(budgeted.width, spent.width, 2f)
        assertTrue(budgeted.right <= spent.left + 1f)
        // A tap near the middle of the row, away from the Spent text, still opens the transactions.
        compose.onNodeWithTag("planSpentTarget").performTouchInput { click(centerLeft.copy(x = 4f)) }
        compose.runOnIdle { assertEquals(Triple(category, true, false), transactions) }
    }

    @Test fun budgetedStaysWhenSpentIsHidden() {
        showPlan(showSpent = false)
        compose.onNodeWithText(
            context.getString(R.string.budget_budgeted_amount, formatMoneyCents(category.assignedCents, false)),
            useUnmergedTree = true,
        ).assertExists()
        compose.onNodeWithTag("planSpentTarget").assertDoesNotExist()
        target(R.string.budget_edit_budgeted)
    }

    @Test fun longPressOnATargetOpensTheCategoryActions() {
        showPlan()
        target(R.string.budget_transactions_month).performTouchInput { longClick() }
        compose.onNodeWithText(context.getString(R.string.budget_edit_budgeted)).assertExists()
    }

    @Test fun theRowOffersEveryActionToAccessibilityServices() {
        showPlan()
        val actions = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions))
            .fetchSemanticsNode().config[SemanticsActions.CustomActions].map { it.label }
        assertEquals(
            listOf(R.string.budget_budget_details, R.string.budget_edit_budgeted, R.string.budget_transactions_month,
                // The default left swipe adds one; the default right swipe is the cover action already listed.
                R.string.budget_cover_overspending, R.string.transaction_add).map(context::getString),
            actions,
        )
    }
}
