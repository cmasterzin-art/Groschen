package com.azimulkabir.actua.ui.accounts

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.azimulkabir.actua.data.budget.model.ActualAccount
import com.azimulkabir.actua.data.budget.model.ActualAccountGroup
import com.azimulkabir.actua.data.budget.model.ActualAccountType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Regression coverage for #1164: tapping the folder icon in Reorder Accounts opens Manage Account Groups sheet without crashing. */
@RunWith(AndroidJUnit4::class)
class ReorderAccountsScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun tappingFolderButtonOpensManageAccountGroupsSheetWithoutCrashing() {
        val account = ActualAccount(
            id = "acc-1",
            name = "Checking",
            type = ActualAccountType.CHECKING,
            offBudget = false,
            closed = false,
            sortOrder = 1.0,
            balanceCents = 100_00L,
            groupId = "grp-1",
        )
        val group = ActualAccountGroup(
            id = "grp-1",
            name = "Daily Spending",
            sortOrder = 1.0,
        )

        compose.setContent {
            MaterialTheme {
                ReorderAccountsScreen(
                    accounts = listOf(account),
                    groups = listOf(group),
                    onBack = {},
                    onMoveAccount = { true },
                    onMoveGroup = { true },
                    onCreateGroup = {},
                    onRenameGroup = { _, _ -> },
                    onDeleteGroup = {},
                )
            }
        }

        // Tap the folder icon in the top right header
        compose.onNodeWithContentDescription("Manage account groups")
            .assertIsDisplayed()
            .performClick()

        compose.waitForIdle()

        // Verify the manage account groups sheet is displayed without layout measurement crashing
        compose.onNodeWithText("Manage account groups").assertIsDisplayed()
        compose.onNodeWithContentDescription("New account group").assertIsDisplayed()
        compose.onAllNodesWithText("Daily Spending").assertCountEquals(2)
    }

    private fun account(id: String, name: String, order: Double, balance: Long, groupId: String? = null) = ActualAccount(
        id = id, name = name, type = ActualAccountType.CHECKING, offBudget = false, closed = false,
        sortOrder = order, balanceCents = balance, groupId = groupId,
    )

    /** #1969: a group's ⋮ menu sorts its accounts after confirmation and passes the previous order for Undo. */
    @Test
    fun sortingAGroupByBalanceConfirmsAndReportsTheNewAndPreviousOrder() {
        val group = ActualAccountGroup(id = "grp", name = "Everyday", sortOrder = 1.0)
        val accounts = listOf(
            account("wallet", "Wallet", 1.0, 20_00L, "grp"),
            account("savings", "Savings", 2.0, 900_00L, "grp"),
            account("checking", "Checking", 3.0, 150_00L, "grp"),
        )
        var saved: Triple<List<String>, List<String>, String>? = null
        compose.setContent {
            MaterialTheme {
                ReorderAccountsScreen(
                    accounts = accounts,
                    groups = listOf(group),
                    onBack = {},
                    onMoveAccount = { true },
                    onSortAccounts = { ordered, previous, message -> saved = Triple(ordered, previous, message); true },
                )
            }
        }

        compose.onNodeWithContentDescription("Group options for Everyday").performClick()
        compose.onNodeWithText("Sort by balance").performClick()
        compose.onNodeWithText("Sort Everyday by balance?").assertIsDisplayed()
        compose.onNodeWithText("Sort").performClick()

        compose.runOnIdle {
            assertEquals(listOf("savings", "checking", "wallet"), saved?.first)
            assertEquals(listOf("wallet", "savings", "checking"), saved?.second)
            assertEquals("Sorted Everyday by balance", saved?.third)
        }
        assertTrue(compose.onNodeWithText("Savings").fetchSemanticsNode().boundsInRoot.top <
            compose.onNodeWithText("Wallet").fetchSemanticsNode().boundsInRoot.top)
    }

    /** #1969: a sort that would change nothing is offered disabled, and Cancel writes nothing. */
    @Test
    fun alreadySortedOrderIsDisabledAndCancelWritesNothing() {
        val accounts = listOf(
            account("a", "Alpha", 1.0, 5_00L),
            account("b", "Bravo", 2.0, 9_00L),
        )
        var calls = 0
        compose.setContent {
            MaterialTheme {
                ReorderAccountsScreen(
                    accounts = accounts,
                    onBack = {},
                    onMoveAccount = { true },
                    onSortAccounts = { _, _, _ -> calls++; true },
                )
            }
        }

        // Long-pressing the section header opens the same menu as its ⋮ button.
        compose.onNodeWithText("On budget").performTouchInput { longClick() }
        compose.onNodeWithText("Sort by name").assertIsNotEnabled()
        compose.onNodeWithText("Sort by balance").performClick()
        compose.onNodeWithText("Cancel").performClick()
        compose.runOnIdle { assertEquals(0, calls) }
    }
}
