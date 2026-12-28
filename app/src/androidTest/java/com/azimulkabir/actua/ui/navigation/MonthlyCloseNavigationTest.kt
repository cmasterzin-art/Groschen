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
import com.azimulkabir.actua.model.Transaction
import org.junit.Rule
import org.junit.Test
import java.time.YearMonth
import java.time.format.DateTimeFormatter

class MonthlyCloseNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun waitFor(matcher: SemanticsMatcher) = compose.waitUntil(30_000) {
        compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
    }

    @Test fun reportsHistoricalCloseOpensOnlyThatMonthsRowsAndRestoresCaller() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val active = ActiveBudgetStore(context)
        val display = DisplayPreferences(context)
        val tabs = TabBarPreferences(context)
        val previous = active.budgetId
        val page = display.startPage
        val regularBar = display.useRegularBottomBar
        val oldPrivacy = display.privacyMode
        val layout = tabs.layout()
        val files = BudgetFileManager(context)
        val budget = files.createBudget("Synthetic monthly review")
        val showing = mutableStateOf(true)
        val old = YearMonth.now().minusMonths(1)
        try {
            active.budgetId = budget.id
            // "Reports" is deliberately migrated to "Home" by DisplayPreferences; enter the actual tab.
            display.startPage = "Budget"
            display.useRegularBottomBar = true
            display.privacyMode = com.azimulkabir.actua.data.preferences.EffectiveDisplayFormats.SHOW
            tabs.save(TabBarLayout.default())
            val repo = ActuaRepository(context)
            try {
                check(repo.createAccount("Local fixture", false, "200"))
                val account = repo.accounts().single { it.name == "Local fixture" }
                listOf(old to "Previous fixture", old.plusMonths(1) to "Current fixture").forEach { (month, name) ->
                    checkNotNull(repo.saveTransaction(Transaction("", month.atDay(1).toString(), name,
                        "", account.name, -1, false, amountCents = -100L, accountId = account.id)))
                }
                check(repo.categoryReview(old.toString()).groups.sumOf { it.rows.size } == 1)
            } finally { repo.close() }

            val restoration = StateRestorationTester(compose)
            restoration.setContent { if (showing.value) MaterialTheme { AppNavigation() } }
            val reportTab = hasContentDescription(context.getString(R.string.navigation_reports))
            compose.waitUntil(30_000) { compose.onAllNodes(reportTab, useUnmergedTree = true).fetchSemanticsNodes().size == 1 }
            compose.onNode(reportTab, useUnmergedTree = true).performClick()
            waitFor(hasTestTag("reportsMonthlyClose"))
            compose.onNodeWithTag("reportsMonthlyClose").performScrollTo().performClick()
            val previousMonth = hasContentDescription(context.getString(R.string.budget_previous_month))
            waitFor(previousMonth and isEnabled())
            compose.onNode(previousMonth).performClick()
            waitFor(hasTestTag("monthlyCloseScroll"))
            compose.onNodeWithTag("monthlyCloseScroll").performScrollToNode(hasTestTag("monthlyCloseCategories"))
            compose.onNodeWithTag("monthlyCloseCategories").performScrollTo().performClick()
            waitFor(hasText("Previous fixture"))
            compose.onNodeWithText("Current fixture").assertDoesNotExist()
            restoration.emulateSavedInstanceStateRestore()
            waitFor(hasText("Previous fixture"))
            pressBack()
            val oldLabel = old.format(DateTimeFormatter.ofPattern("LLLL yyyy", context.resources.configuration.locales[0]))
            waitFor(hasText(oldLabel))
            compose.onNode(previousMonth).assertIsNotEnabled()
            pressBack()
            waitFor(hasTestTag("reportsMonthlyClose"))
        } finally {
            compose.runOnIdle { showing.value = false }
            compose.waitForIdle()
            active.budgetId = previous; display.startPage = page
            display.useRegularBottomBar = regularBar; display.privacyMode = oldPrivacy; tabs.save(layout)
            files.deleteBudget(budget.id)
        }
    }
}
