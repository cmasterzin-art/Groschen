package com.azimulkabir.actua.ui.transactions

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.azimulkabir.actua.R
import com.azimulkabir.actua.model.Account
import com.azimulkabir.actua.ui.components.formatMoneyCents
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class BankBalanceNoticeTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val account = Account(
        name = "Conta", balance = 0, type = "checking", balanceCents = 0,
        bankSyncSource = "pluggyai", lastSyncedBalanceCents = 152345,
    )

    @Test fun showsBothBalancesAndConfirmsBeforeMatching() {
        var matched = 0
        compose.setContent { BankBalanceNotice(account, 152345, hideDecimalPlaces = false, onMatchBank = { matched++ }) }
        val activity = compose.activity
        val text = activity.getString(
            R.string.bank_balance_differs, formatMoneyCents(152345, false), formatMoneyCents(0, false),
        )
        compose.onNodeWithText(text).assertIsDisplayed()
        val match = activity.getString(R.string.bank_balance_match)
        compose.onNodeWithText(match).performClick()
        assertEquals(0, matched)
        // The dialog's confirm button is the second node with the same label.
        compose.onAllNodesWithText(match)[1].performClick()
        assertEquals(1, matched)
    }
}
