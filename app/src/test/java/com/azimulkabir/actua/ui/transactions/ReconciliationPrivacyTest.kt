package com.azimulkabir.actua.ui.transactions

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.azimulkabir.actua.R
import com.azimulkabir.actua.model.Account
import com.azimulkabir.actua.model.LoanConfig
import com.azimulkabir.actua.model.LoanStatus
import com.azimulkabir.actua.model.PickerChoices
import com.azimulkabir.actua.ui.components.BalanceVisibility
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.settings.LoansScreen
import com.azimulkabir.actua.ui.settings.paidOffPercentText
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "pt-rBR-w360dp-h800dp")
class ReconciliationPrivacyTest {
    @get:Rule val compose = createComposeRule()
    private val previous = BalanceVisibility.hidden
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val account = Account("Conta teste", 0, "checking", id = "check-a", clearedCents = 12345,
        bankSyncSource = "pluggyai", lastSyncedBalanceCents = 98765)

    @Before fun hide() { BalanceVisibility.hidden = true }
    @After fun restore() { BalanceVisibility.hidden = previous }

    private fun absent(value: String) {
        val pattern = hasContentDescription(value, substring = true) or hasText(value, substring = true)
        listOf(false, true).forEach { unmerged ->
            compose.onAllNodes(pattern, useUnmergedTree = unmerged).assertCountEquals(0)
        }
    }

    @Test fun bankAdjustmentMustBeRevealedThenConfirmedAndCancelForgetsReveal() {
        val difference = account.lastSyncedBalanceCents!! - account.clearedCents
        val money = formatMoneyCents(difference, false, showPositiveSign = true, respectBalanceVisibility = false)
        val match = context.getString(R.string.bank_balance_match)
        val prompt = context.getString(R.string.bank_balance_match_confirm, money)
        val reveal = context.getString(R.string.g080_reconcile_reveal)
        var writes = 0
        compose.setContent {
            MaterialTheme { BankBalanceNotice(account, difference, hideDecimalPlaces = true, onMatchBank = { writes++ }) }
        }
        compose.onNodeWithText(match).performClick()
        absent(money)
        compose.onNodeWithText(reveal).performClick()
        compose.onNodeWithText(prompt).assertExists()
        compose.runOnIdle { assertEquals(0, writes) }
        compose.onNodeWithText(context.getString(android.R.string.cancel)).performClick()
        compose.onNodeWithText(match).performClick()
        absent(money)
        compose.onNodeWithText(reveal).performClick()
        compose.onNode(hasText(match) and hasAnyAncestor(isDialog())).performClick()
        compose.runOnIdle { assertEquals(1, writes); assertEquals(true, BalanceVisibility.hidden) }
    }

    @Test fun reconcileHidesBalancesAndInputUntilRevealedAndAsksOnReentry() {
        val balance = formatMoneyCents(account.clearedCents, false, respectBalanceVisibility = false)
        val synced = formatMoneyCents(account.lastSyncedBalanceCents!!, false, respectBalanceVisibility = false)
        val action = context.getString(R.string.transactions_reconcile)
        val reveal = context.getString(R.string.g080_reconcile_reveal)
        compose.setContent { MaterialTheme {
            TransactionsScreen(accountName = account.name, onBack = {}, onEdit = {}, transactions = emptyList(), account = account)
        } }
        fun open() {
            compose.onNodeWithContentDescription(context.getString(R.string.transactions_options)).performClick()
            compose.onNodeWithText(action).performClick()
            compose.waitForIdle()
        }
        open()
        absent(balance); absent(synced)
        compose.onNodeWithText(context.getString(R.string.reconcile_use_cleared_balance)).assertDoesNotExist()
        compose.onNodeWithText(reveal).performClick()
        compose.onNodeWithText(balance).assertExists()
        compose.onNodeWithContentDescription(context.getString(R.string.action_back)).performClick()
        open()
        absent(balance); absent(synced)
        compose.onNodeWithText(reveal).assertExists()
    }

    @Test fun loanRegisterOmitsPayoffRatioEvenFromUnmergedAccessibilityTree() {
        val loan = LoanStatus("l", "Empréstimo", -87500,
            LoanConfig(originalBalanceCents = 100000, annualRatePercent = 0.0, minimumPaymentCents = 10000), closed = false)
        val percent = paidOffPercentText(loan.paidOffPermille)
        compose.setContent { MaterialTheme {
            AccountDetails(account = account, card = null, note = "", onSaveNote = {}, hideDecimals = false,
                showSummary = false, showNotes = false, loan = loan)
        } }
        absent(percent)
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo),
            useUnmergedTree = true).assertCountEquals(0)
    }

    @Test fun privateLoanHasNoRawDocumentAmountPercentageOrProgressSemantics() {
        val document = "123.456.789-00" // synthetic, deliberately invalid and punctuation-formatted
        val loan = LoanStatus("l", "Empréstimo • $document", -87500,
            LoanConfig(originalBalanceCents = 100000, annualRatePercent = 0.0, minimumPaymentCents = 10000), closed = false)
        val balance = formatMoneyCents(loan.balanceCents, false, respectBalanceVisibility = false)
        val percent = paidOffPercentText(loan.paidOffPermille)
        compose.setContent { MaterialTheme {
            LoansScreen(listOf(loan), emptyList(), PickerChoices.EMPTY, false, {}, { _, _ -> }, {})
        } }
        absent(document); absent(balance); absent(percent)
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo),
            useUnmergedTree = true).assertCountEquals(0)
        compose.runOnIdle { BalanceVisibility.hidden = false }
        absent(document)
        compose.onNode(hasContentDescription(balance, substring = true)).assertExists()
    }
}
