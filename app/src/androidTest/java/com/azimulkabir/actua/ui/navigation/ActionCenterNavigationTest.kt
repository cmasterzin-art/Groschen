package com.azimulkabir.actua.ui.navigation

import android.content.Context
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
import com.azimulkabir.actua.data.home.*
import com.azimulkabir.actua.data.navigation.TabBarLayout
import com.azimulkabir.actua.data.preferences.*
import com.azimulkabir.actua.model.Transaction
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Uses the actual Home, Customize and review destinations, with disposable local ledger records. */
class ActionCenterNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private fun waitFor(m: SemanticsMatcher) = compose.waitUntil(30_000) {
        compose.onAllNodes(m, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }
    private fun tag(value: String) = compose.onNodeWithTag(value, useUnmergedTree = true)

    @Test fun essentialSurvivesRecreationAndTodaysReviewDoesNotOpenOlderMovements() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val active = ActiveBudgetStore(ctx); val display = DisplayPreferences(ctx); val tabs = TabBarPreferences(ctx)
        val oldBudget = active.budgetId; val oldStart = display.startPage; val oldBar = display.useRegularBottomBar
        val oldLayout = tabs.layout(); val oldPrivacy = display.privacyMode
        val prefs = HomePreferences(ctx); val raw = ctx.getSharedPreferences("home_preferences", Context.MODE_PRIVATE)
        val rawLayout = raw.getString("layout", null); val rawMode = raw.getString("display_mode", null)
        val collapsed = raw.getStringSet("essential_collapsed_sections", null)?.toSet()
        val files = BudgetFileManager(ctx); val budget = files.createBudget("Synthetic action-center routing")
        val visible = mutableStateOf(true)
        fun text(id: Int) = ctx.getString(id)
        val customOrder = listOf(HomeSection.ACCOUNTS, HomeSection.MONTH_INCOME_EXPENSES) +
            HomeSection.entries.filter { it != HomeSection.ACCOUNTS && it != HomeSection.MONTH_INCOME_EXPENSES }
        val custom = HomeLayout(customOrder, HomeSection.entries.toSet() - setOf(HomeSection.ACCOUNTS, HomeSection.MONTH_INCOME_EXPENSES))
        val month = YearMonth.now()
        try {
            active.budgetId = budget.id; display.startPage = "Home"; display.privacyMode = EffectiveDisplayFormats.SHOW
            display.useRegularBottomBar = true; tabs.save(TabBarLayout.localStart())
            prefs.setDisplayMode(HomeDisplayMode.COMPLETE); prefs.save(custom)
            prefs.setCollapsed(HomeSection.ACTION_CENTER, false, HomeDisplayMode.ESSENTIAL)
            val repo = ActuaRepository(ctx)
            try {
                check(repo.createAccount("Conta sintética", false, "200"))
                val account = repo.accounts().single { it.name == "Conta sintética" }
                listOf(month.minusMonths(1) to "Movimento antigo", month to "Movimento deste mês").forEach { (period, title) ->
                    checkNotNull(repo.saveTransaction(Transaction("", period.atDay(1).toString(), title, "", account.name, -1,
                        false, amountCents = -100L, accountId = account.id)))
                }
                check(repo.categoryReview(month.toString()).groups.sumOf { it.rows.size } == 1)
            } finally { repo.close() }
            val restore = StateRestorationTester(compose)
            restore.setContent { if (visible.value) MaterialTheme { AppNavigation() } }
            waitFor(hasTestTag("home_accounts"))
            tag("home_action_center").assertDoesNotExist()

            val customize = hasContentDescription(text(R.string.home_customize))
            compose.onNode(customize, useUnmergedTree = true).performClick()
            compose.onNodeWithText(text(R.string.g090_essential)).performClick()
            pressBack()
            val action = "actionCenterRow_UNCATEGORIZED"
            waitFor(hasTestTag(action))
            restore.emulateSavedInstanceStateRestore()
            waitFor(hasTestTag(action))
            tag(action).performScrollTo().performClick()
            waitFor(hasText("Movimento deste mês"))
            compose.onNodeWithText("Movimento antigo", useUnmergedTree = true).assertDoesNotExist()
            pressBack()
            waitFor(hasTestTag(action))
            tag("homeList").performScrollToIndex(0)
            compose.onNode(customize, useUnmergedTree = true).performClick()
            compose.onNodeWithText(text(R.string.g090_complete)).performClick()
            pressBack()
            waitFor(hasTestTag("home_accounts"))
            tag("home_action_center").assertDoesNotExist()
            assertEquals(custom, prefs.layout(tracking = true))
        } finally {
            compose.runOnIdle { visible.value = false }; compose.waitForIdle()
            active.budgetId = oldBudget; display.startPage = oldStart; display.useRegularBottomBar = oldBar
            display.privacyMode = oldPrivacy; tabs.save(oldLayout)
            raw.edit().putString("layout", rawLayout).putString("display_mode", rawMode)
                .putStringSet("essential_collapsed_sections", collapsed).commit()
            files.deleteBudget(budget.id)
        }
    }
}
