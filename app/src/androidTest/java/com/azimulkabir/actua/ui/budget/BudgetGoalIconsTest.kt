package com.azimulkabir.actua.ui.budget

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.azimulkabir.actua.data.preferences.BudgetDisplayOptions
import com.azimulkabir.actua.model.BudgetCategory
import com.azimulkabir.actua.model.BudgetGroup
import com.azimulkabir.actua.model.BudgetOverview
import com.azimulkabir.actua.model.BudgetTarget
import com.azimulkabir.actua.ui.components.CurrencyDisplay
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** #1310: "Show goal icons" off removes the target icon in both the table and plan views. */
@RunWith(AndroidJUnit4::class)
class BudgetGoalIconsTest {
    @get:Rule val compose = createComposeRule()

    private var previousCurrency = CurrencyDisplay.code
    private val showIcons = mutableStateOf(true)

    @Before fun useUsd() {
        previousCurrency = CurrencyDisplay.code
        CurrencyDisplay.code = "USD"
    }

    @After fun restoreCurrency() {
        CurrencyDisplay.code = previousCurrency
    }

    private val fundedBalance = mutableStateOf(5_000L)
    private val groups = listOf(
        BudgetGroup(
            name = "Savings",
            categories = listOf(
                BudgetCategory(
                    name = "Holiday", assigned = 0, spent = 0,
                    actualAssignedCents = 0, spentCents = 0, availableCents = 5_000,
                    target = BudgetTarget(BudgetTarget.Type.GOAL, amountCents = 20_000),
                ),
            ),
        ),
    )

    private fun setBudget(view: String) {
        compose.setContent {
            MaterialTheme {
                Box(Modifier.width(600.dp)) {
                    BudgetScreen(
                        groups = groups.map { group ->
                            group.copy(categories = group.categories.map { it.copy(availableCents = fundedBalance.value) })
                        },
                        overview = BudgetOverview(0L, 0L, 0L, 5_000L),
                        budgetView = view,
                        displayOptions = BudgetDisplayOptions(
                            showSpent = false,
                            showGroupTotals = false,
                            showGoalIcons = showIcons.value,
                            showBudgetStatusBanners = false,
                        ),
                    )
                }
            }
        }
        compose.waitForIdle()
    }

    private fun assertRingFollowsTheOption() {
        compose.onNodeWithContentDescription("25% funded").assertExists()
        compose.runOnIdle { showIcons.value = false }
        compose.onNodeWithContentDescription("25% funded").assertDoesNotExist()
        compose.runOnIdle { showIcons.value = true }
        compose.onNodeWithContentDescription("25% funded").assertExists()
    }

    @Test fun planViewHidesTheRingAndShowsItAgain() {
        setBudget("Plan")
        assertRingFollowsTheOption()
    }

    @Test fun tableViewHidesTheRingAndShowsItAgain() {
        setBudget("Table")
        assertRingFollowsTheOption()
    }

    @Test fun ringUpdatesAndDisappearsWhenFunded() {
        fundedBalance.value = 0
        setBudget("Table")
        compose.onNodeWithContentDescription("0% funded").assertExists()
        compose.runOnIdle { fundedBalance.value = 10_000 }
        compose.onNodeWithContentDescription("50% funded").assertExists()
        compose.runOnIdle { fundedBalance.value = 20_000 }
        compose.onNodeWithContentDescription("50% funded").assertDoesNotExist()
        assertTrue(compose.onAllNodesWithContentDescription("Goal reached", useUnmergedTree = true)
            .fetchSemanticsNodes().isNotEmpty())
    }
}
