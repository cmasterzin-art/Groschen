package com.azimulkabir.actua.ui.settings

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.azimulkabir.actua.R
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsAutomationNavigationTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val strings get() = composeRule.activity

    @Test
    fun billsCalendarIsASeparateAutomationDestination() {
        var opened = false
        composeRule.setContent {
            SettingsScreen(onBillsCalendarClick = { opened = true })
        }

        composeRule.onNodeWithText(strings.getString(R.string.settings_bills_calendar))
            .performScrollTo()
            .performClick()

        composeRule.waitUntil(5_000) { opened }
        assertTrue(opened)
        composeRule.onNodeWithText(strings.getString(R.string.settings_scheduled_transactions)).assertExists()
    }
    @Test
    fun creditCardsAndLoansShareAnEntry() {
        var opened = ""
        composeRule.setContent {
            SettingsScreen(onCreditCardsClick = { opened = "cards" }, onLoansClick = { opened = "loans" })
        }

        composeRule.onNodeWithText(strings.getString(R.string.settings_credit_cards)).assertDoesNotExist()
        composeRule.onNodeWithText(strings.getString(R.string.settings_loans)).assertDoesNotExist()
        composeRule.onNodeWithText(strings.getString(R.string.settings_credit_cards_loans)).performScrollTo().performClick()
        composeRule.onNodeWithText(strings.getString(R.string.settings_credit_cards)).performScrollTo().performClick()
        composeRule.waitUntil(5_000) { opened == "cards" }
        composeRule.onNodeWithText(strings.getString(R.string.settings_loans)).performScrollTo().performClick()
        composeRule.waitUntil(5_000) { opened == "loans" }
    }
}
