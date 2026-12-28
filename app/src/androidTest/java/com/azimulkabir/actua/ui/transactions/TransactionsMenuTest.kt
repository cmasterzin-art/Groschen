package com.azimulkabir.actua.ui.transactions

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.azimulkabir.actua.R
import com.azimulkabir.actua.model.Transaction
import com.azimulkabir.actua.model.Account
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** #1969: an account's ⋮ menu is styled and folded like the Budget menu. */
class TransactionsMenuTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val strings get() = compose.activity

    @Test
    fun accountMenuKeepsReconcileOnTopAndFoldsTheViewSwitchesUnderDisplay() {
        var groupByDate = false
        compose.setContent {
            MaterialTheme {
                TransactionsScreen(
                    accountName = "Checking",
                    account = Account("Checking", 500, "checking", id = "menu-test-checking"),
                    onBack = {},
                    onEdit = {},
                    transactions = emptyList(),
                    groupTransactionsByDate = false,
                    onGroupTransactionsByDateChange = { groupByDate = it },
                    onExportCsv = { _, _ -> },
                )
            }
        }

        compose.onNodeWithContentDescription(strings.getString(R.string.transactions_options)).performClick()
        compose.onNodeWithText(strings.getString(R.string.transactions_reconcile)).assertExists()
        compose.onNodeWithText(strings.getString(R.string.transactions_export_csv)).assertExists()
        compose.onNodeWithText(strings.getString(R.string.transactions_group_by_date)).assertDoesNotExist()

        compose.onNodeWithText(strings.getString(R.string.transactions_menu_display)).performClick()
        compose.onNodeWithText(strings.getString(R.string.transactions_running_balance)).assertExists()
        compose.onNodeWithText(strings.getString(R.string.transactions_group_by_date)).assertIsOff().performClick()
        compose.runOnIdle { assertTrue(groupByDate) }
    }

    @Test
    fun seededSearchIsVisibleAndClearingFiltersPreservesTheAccountScope() {
        fun row(id: String, payee: String, account: String) =
            Transaction(id, "20261228", payee, "", account, -10, false)
        val rows = listOf(row("1", "Padaria", "Conta"), row("2", "Mercado", "Conta"), row("3", "Farmácia", "Outra"))
        compose.setContent {
            MaterialTheme {
                TransactionsScreen(accountName = "Conta", onBack = {}, onEdit = {}, transactions = rows,
                    initialSearch = "  padaria  ", groupTransactionsByDate = false)
            }
        }
        compose.onNodeWithContentDescription(strings.getString(R.string.widget_clear_search)).assertExists()
        compose.onNodeWithText("Padaria").assertExists()
        compose.onNodeWithText("Mercado").assertDoesNotExist()
        compose.onNodeWithText(strings.getString(R.string.g080_tx_clear_filters)).performClick()
        compose.onNodeWithText("Mercado").assertExists()
        compose.onNodeWithText("Farmácia").assertDoesNotExist()
    }
}
