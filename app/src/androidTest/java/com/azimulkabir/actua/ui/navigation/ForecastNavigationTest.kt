package com.azimulkabir.actua.ui.navigation

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.espresso.Espresso.pressBack
import androidx.test.platform.app.InstrumentationRegistry
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.ActuaRepository
import com.azimulkabir.actua.data.budget.ActiveBudgetStore
import com.azimulkabir.actua.data.budget.BudgetFileManager
import com.azimulkabir.actua.data.navigation.TabBarLayout
import com.azimulkabir.actua.data.preferences.DisplayPreferences
import com.azimulkabir.actua.data.preferences.TabBarPreferences
import org.junit.Rule
import org.junit.Test

class ForecastNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun waitFor(tag: String) {
        compose.waitUntil(20_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag(tag).assertIsDisplayed()
    }

    @Test fun calendarReturnsToItsCallerAndCalculationReturnsHome() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val active = ActiveBudgetStore(context)
        val display = DisplayPreferences(context)
        val tabs = TabBarPreferences(context)
        val previous = active.budgetId
        val page = display.startPage
        val layout = tabs.layout()
        val files = BudgetFileManager(context)
        val budget = files.createBudget("Forecast navigation")
        val showing = mutableStateOf(true)
        try {
            active.budgetId = budget.id
            display.startPage = "Home"
            tabs.save(TabBarLayout.localStart())
            val repository = ActuaRepository(context)
            try {
                check(repository.createAccount("Checking", false, "1200"))
            } finally {
                repository.close()
            }
            compose.setContent { if (showing.value) MaterialTheme { AppNavigation() } }
            waitFor("forecastAmount")
            compose.onNodeWithText(context.getString(R.string.forecast_see_calculation)).performScrollTo().performClick()
            waitFor("forecastCalculation")
            // On a short screen the first scroll that shows the button leaves it behind the floating tab bar,
            // so bring its row (after the steps) to the top.
            compose.onNodeWithTag("forecastCalculation").performScrollToIndex(1)
            compose.onNodeWithText(context.getString(R.string.forecast_open_calendar)).performClick()
            waitFor("forecastCalendar")
            pressBack()
            waitFor("forecastCalculation")
            pressBack()
            waitFor("forecastAmount")
            compose.onNodeWithText(context.getString(R.string.forecast_open_calendar)).performScrollTo().performClick()
            waitFor("forecastCalendar")
            pressBack()
            waitFor("forecastAmount")
        } finally {
            compose.runOnIdle { showing.value = false }
            compose.waitForIdle()
            active.budgetId = previous
            display.startPage = page
            tabs.save(layout)
            files.deleteBudget(budget.id)
        }
    }
}
