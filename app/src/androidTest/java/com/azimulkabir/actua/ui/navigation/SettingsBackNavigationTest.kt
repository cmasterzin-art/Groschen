package com.azimulkabir.actua.ui.navigation

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.espresso.Espresso.pressBack
import androidx.test.platform.app.InstrumentationRegistry
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.preferences.DisplayPreferences
import com.azimulkabir.actua.data.budget.ActiveBudgetStore
import com.azimulkabir.actua.data.budget.BudgetFileManager
import com.azimulkabir.actua.data.budget.DemoBudgetManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * Regression coverage for #570: the back gesture from the full-screen "Customize Home" and
 * "Customize Tab Bar" destinations must return to the Settings page they were opened from
 * (General, Display), not reset all the way to the Manage root the way other Settings rows do.
 * Uses the demo budget so AppNavigation's eager repository reads don't crash during composition
 * (see AppNavigationRestorationTest).
 */
class SettingsBackNavigationTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val files = BudgetFileManager(context)
    private val activeBudget = ActiveBudgetStore(context)
    private var previousBudgetId: String? = null
    private var previousUseRegularBottomBar = false
    private val strings get() = composeRule.activity

    @Before fun seedDemoBudget() {
        previousBudgetId = activeBudget.budgetId
        previousUseRegularBottomBar = DisplayPreferences(context).useRegularBottomBar
        // Rows are tapped right after scrolling to them, which the floating bar would cover.
        DisplayPreferences(context).useRegularBottomBar = true
        runCatching { if (files.budgetDirectory(DemoBudgetManager.BUDGET_ID).exists()) files.deleteBudget(DemoBudgetManager.BUDGET_ID) }
        DemoBudgetManager.recreate(files)
        activeBudget.budgetId = DemoBudgetManager.BUDGET_ID
    }

    @After fun restorePreviousBudget() {
        activeBudget.budgetId = previousBudgetId
        DisplayPreferences(context).useRegularBottomBar = previousUseRegularBottomBar
        runCatching { files.deleteBudget(DemoBudgetManager.BUDGET_ID) }
    }

    @Test fun appearancePickerReturnsToAppearanceThenManage() {
        composeRule.setContent { MaterialTheme { AppNavigation() } }
        composeRule.waitForNavigation()

        composeRule.onNodeWithContentDescription("Manage", useUnmergedTree = true).performClick()
        composeRule.onNodeWithContentDescription(strings.getString(R.string.settings_open_settings)).assertDoesNotExist()
        composeRule.onNodeWithText(strings.getString(R.string.settings_appearance)).performScrollTo().performClick()
        composeRule.onNodeWithText(strings.getString(R.string.settings_theme_mode)).assertExists()
        composeRule.onNodeWithText(strings.getString(R.string.budget_show_balance_pills)).assertDoesNotExist()
        composeRule.onNodeWithText(strings.getString(R.string.budget_show_goal_icons)).assertDoesNotExist()
        composeRule.onNodeWithText(strings.getString(R.string.settings_category_status_colors)).assertDoesNotExist()
        composeRule.onNodeWithText(strings.getString(R.string.settings_app_icon_description)).assertExists()
        composeRule.onNodeWithText(strings.getString(R.string.settings_app_icon)).performScrollTo().performClick()
        composeRule.onNodeWithText(strings.getString(R.string.settings_theme_mode)).assertDoesNotExist()
        val defaultIconTop = composeRule.onNodeWithText(strings.getString(R.string.settings_app_icon_default))
            .fetchSemanticsNode().boundsInRoot.top
        val classicIconTop = composeRule.onNodeWithText(strings.getString(R.string.settings_app_icon_classic))
            .fetchSemanticsNode().boundsInRoot.top
        val darkIconTop = composeRule.onNodeWithText(strings.getString(R.string.settings_app_icon_dark))
            .fetchSemanticsNode().boundsInRoot.top
        assertEquals(defaultIconTop, classicIconTop, 1f)
        assertTrue(darkIconTop > classicIconTop)

        pressBack()
        composeRule.onNodeWithText(strings.getString(R.string.settings_theme_mode)).assertExists()
        pressBack()
        composeRule.onNodeWithText(strings.getString(R.string.settings_bills_calendar)).assertExists()
    }

    @Test fun backFromCustomizeHomeReturnsToHome() {
        composeRule.setContent { MaterialTheme { AppNavigation() } }
        composeRule.waitForNavigation()

        composeRule.onNodeWithContentDescription("Manage", useUnmergedTree = true).performClick()
        composeRule.onNodeWithText(strings.getString(R.string.settings_manage_home)).performScrollTo().performClick()
        val customizeHome = composeRule.onNodeWithContentDescription(strings.getString(R.string.home_customize))
        customizeHome.performClick()
        composeRule.onNodeWithText(strings.getString(R.string.home_customize)).assertExists()

        pressBack()

        customizeHome.assertExists()
    }

    @Test fun backFromCustomizeTabBarReturnsToAppearance() {
        composeRule.setContent { MaterialTheme { AppNavigation() } }
        composeRule.waitForNavigation()

        composeRule.onNodeWithContentDescription("Manage", useUnmergedTree = true).performClick()
        composeRule.onNodeWithText(strings.getString(R.string.settings_appearance)).performScrollTo().performClick()
        composeRule.onNodeWithText(strings.getString(R.string.settings_tab_bar)).performScrollTo().performClick()

        composeRule.onNodeWithContentDescription("Restore default tab bar").assertExists()

        pressBack()

        composeRule.onNodeWithText(strings.getString(R.string.settings_tab_bar)).assertExists()
        composeRule.onNodeWithText(strings.getString(R.string.settings_theme_mode)).assertExists()
    }
}
