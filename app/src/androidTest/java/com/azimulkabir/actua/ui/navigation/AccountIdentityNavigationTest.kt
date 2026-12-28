package com.azimulkabir.actua.ui.navigation

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.espresso.Espresso.pressBack
import androidx.test.platform.app.InstrumentationRegistry
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.ActuaRepository
import com.azimulkabir.actua.data.budget.ActiveBudgetStore
import com.azimulkabir.actua.data.budget.BudgetFileManager
import com.azimulkabir.actua.data.navigation.TabBarLayout
import com.azimulkabir.actua.data.preferences.DisplayPreferences
import com.azimulkabir.actua.data.preferences.TabBarPreferences
import com.azimulkabir.actua.model.Account
import com.azimulkabir.actua.model.Transaction
import com.azimulkabir.actua.data.home.HomeSection
import com.azimulkabir.actua.ui.home.HomeScreen
import com.azimulkabir.actua.ui.home.HomeDashboardProjection
import com.azimulkabir.actua.ui.search.GlobalSearchScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Two real local accounts with the same label. No bank credentials or network are needed. */
class AccountIdentityNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun favoriteAndSearchResultUseTheSpecificRowEvenForIdenticalNames() {
        val accounts = listOf(
            Account("Shared", 10, "checking", id = "a"),
            Account("Shared", 20, "savings", id = "b"),
        )
        val search = mutableStateOf(false)
        val selected = mutableListOf<String>()
        compose.setContent { MaterialTheme {
            if (!search.value) HomeScreen(
                sections = listOf(HomeSection.FAVORITE_ACCOUNTS),
                projection = HomeDashboardProjection.empty().copy(favoriteAccounts = accounts),
                onAccountClick = { error("Name-only home route") },
                onAccountIdClick = { selected.add(it) },
            ) else GlobalSearchScreen(
                transactions = emptyList(), accounts = accounts, payees = emptyList(), categories = emptyList(),
                searchTransactions = { _, _, _ -> emptyList() }, hideDecimalPlaces = false,
                onBack = {}, onTransactionEdit = {}, onTransactionDelete = {}, onTransactionClearedChange = { _, _ -> },
                onTransactionUnlock = {}, onCategoryClick = {}, onPayeeClick = {}, onAccountClick = { error("Name-only search route") },
                onAccountSelected = { selected.add(it.id) },
            )
        } }
        compose.onAllNodesWithText("Shared")[1].performClick()
        compose.runOnIdle { assertEquals(listOf("b"), selected); search.value = true }
        compose.onNode(hasSetTextAction()).performTextInput("Shared")
        val result = hasText("Shared") and hasText("savings") and hasClickAction()
        compose.waitUntil(20_000) { compose.onAllNodes(result).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(result).performScrollTo().performClick()
        compose.runOnIdle { assertEquals(listOf("b", "b"), selected) }
    }

    @Test fun accountTapSearchTabReturnAndSavedStateStayOnTheSelectedId() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val files = BudgetFileManager(context)
        val active = ActiveBudgetStore(context)
        val display = DisplayPreferences(context)
        val tabs = TabBarPreferences(context)
        val previous = active.budgetId
        val layout = tabs.layout()
        val page = display.startPage
        val regular = display.useRegularBottomBar
        val hideTabBar = display.hideTabBarOnScroll
        val summary = display.showAccountsMonthlySummary
        val detail = display.showCurrentBalanceSummary
        val types = display.showAccountTypeLabels
        val budget = files.createBudget("Synthetic register identity")
        val showing = mutableStateOf(true)
        val name = "Duplicate register"
        try {
            active.budgetId = budget.id
            display.startPage = "Accounts"
            tabs.save(TabBarLayout.localStart())
            display.useRegularBottomBar = true
            display.hideTabBarOnScroll = false
            display.showAccountsMonthlySummary = false
            display.showCurrentBalanceSummary = false
            display.showAccountTypeLabels = true
            val repo = ActuaRepository(context)
            val selectedType: String
            try {
                check(repo.createAccount("A", false, "0", "Checking"))
                check(repo.createAccount("B", false, "0", "Savings"))
                val seeded = repo.accounts().filter { it.name == "A" || it.name == "B" }
                check(seeded.size == 2)
                seeded.forEach { check(repo.renameAccount(it.id, name)) }
                val duplicates = repo.accounts().filter { it.name == name }
                // Deliberately tap the account firstOrNull(name) would NOT select.
                selectedType = context.getString(if (duplicates.last().type.equals("savings", true))
                    R.string.home_account_savings else R.string.home_account_checking)
                duplicates.forEachIndexed { index, account ->
                    checkNotNull(repo.saveTransaction(Transaction(
                        "", "2026-09-10", if (index == 0) "Synthetic foreign" else "Synthetic selected",
                        "", name, -12, false, amountCents = -1200L, accountId = account.id,
                    )))
                }
            } finally { repo.close() }

            val restoration = StateRestorationTester(compose)
            restoration.setContent { if (showing.value) MaterialTheme { AppNavigation() } }
            val chosen = hasText(name) and hasText(selectedType) and hasClickAction()
            fun waitFor(matcher: SemanticsMatcher) =
                compose.waitUntil(20_000) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
            fun assertOnlySelected() {
                waitFor(hasText("Synthetic selected"))
                compose.onNodeWithText("Synthetic foreign").assertDoesNotExist()
            }
            waitFor(chosen)
            compose.onNode(chosen).performScrollTo().performClick()
            assertOnlySelected()
            val search = context.getString(R.string.transactions_search)
            compose.onNodeWithContentDescription(search).performClick()
            compose.onNode(hasSetTextAction()).performTextInput("Synthetic")
            compose.onNode(hasSetTextAction()).performImeAction()
            assertOnlySelected()
            compose.onNodeWithContentDescription(context.getString(R.string.g080_tx_close_search)).performClick()

            // Material's regular tab bar merges the icon into a selectable parent. Use the
            // actual icon in the unmerged tree, just as NavigationKeepsPlaceTest does.
            compose.onNodeWithContentDescription(
                context.getString(R.string.navigation_home), useUnmergedTree = true,
            ).performClick()
            compose.waitUntil(20_000) {
                compose.onAllNodesWithContentDescription(
                    context.getString(R.string.home_customize), useUnmergedTree = true,
                ).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithContentDescription(
                context.getString(R.string.navigation_accounts), useUnmergedTree = true,
            ).performClick()
            assertOnlySelected()

            restoration.emulateSavedInstanceStateRestore()
            assertOnlySelected()
            pressBack()
            waitFor(chosen)
        } finally {
            compose.runOnIdle { showing.value = false }
            compose.waitForIdle()
            active.budgetId = previous; tabs.save(layout); display.startPage = page
            display.useRegularBottomBar = regular; display.hideTabBarOnScroll = hideTabBar
            display.showAccountsMonthlySummary = summary
            display.showCurrentBalanceSummary = detail; display.showAccountTypeLabels = types
            files.deleteBudget(budget.id)
        }
    }
}
