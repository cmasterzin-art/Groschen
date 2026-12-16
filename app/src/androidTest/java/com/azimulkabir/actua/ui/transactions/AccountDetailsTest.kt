package com.azimulkabir.actua.ui.transactions

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.ui.theme.LayoutStyle
import com.azimulkabir.actua.ui.theme.LocalLayoutStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.azimulkabir.actua.R
import com.azimulkabir.actua.model.Account
import com.azimulkabir.actua.model.CreditCardConfig
import com.azimulkabir.actua.model.CreditCardStatus
import org.junit.Rule
import org.junit.Test

/**
 * Covers #276: Cleared/Balance/Uncleared are always visible in a three-column row, while
 * Reconciled (and, for credit cards, Available credit / Credit limit) stay behind a
 * collapsible toggle.
 */
class AccountDetailsTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    /** Labels are read from the resources the screen renders with, so the suite tracks translations. */
    private val strings get() = compose.activity

    // AccountDetails persists its expand/collapse state to real SharedPreferences keyed by
    // account id, so each test uses a distinct id to avoid leaking state across test methods.
    private fun account(id: String) = Account(
        name = id,
        balance = 500,
        type = "checking",
        clearedCents = 40_000L,
        unclearedCents = 10_000L,
        reconciledCents = 30_000L,
    )

    private fun cardStatus(account: Account, limitCents: Long? = 200_000L) = CreditCardStatus(
        accountId = account.id,
        accountName = account.name,
        balanceCents = account.balanceCents,
        config = CreditCardConfig(statementDay = 15, limitCents = limitCents),
        cycleSpendCents = 5_000L,
        availableCreditCents = 150_000L,
        closed = false,
    )

    private fun hasContentDescriptionContaining(substring: String) = SemanticsMatcher(
        "ContentDescription contains '$substring'"
    ) { node ->
        node.config.getOrNull(SemanticsProperties.ContentDescription)?.any { it.contains(substring) } == true
    }

    @Test
    fun clearedBalanceAndUnclearedAreAlwaysVisible() {
        compose.setContent {
            MaterialTheme {
                AccountDetails(account("acct-always-visible"), null, "", {},
                    hideDecimals = false, showSummary = true, showNotes = false)
            }
        }

        compose.onNode(hasContentDescriptionContaining(strings.getString(R.string.transaction_cleared))).assertExists()
        compose.onNode(hasContentDescriptionContaining(strings.getString(R.string.account_balance))).assertExists()
        compose.onNode(hasContentDescriptionContaining(strings.getString(R.string.transaction_uncleared))).assertExists()
    }

    @Test
    fun reconciledStaysCollapsedUntilToggled() {
        compose.setContent {
            MaterialTheme {
                AccountDetails(account("acct-toggle"), null, "", {},
                    hideDecimals = false, showSummary = true, showNotes = false)
            }
        }

        // Only the toggle row itself says "Reconciled" until it is expanded.
        compose.onAllNodesWithText(strings.getString(R.string.transaction_reconciled)).assertCountEquals(1)

        compose.onNodeWithText(strings.getString(R.string.transaction_reconciled)).performClick()

        compose.onAllNodesWithText(strings.getString(R.string.transaction_reconciled)).assertCountEquals(2)
    }

    @Test
    fun creditLimitSitsUnderAvailableCreditWhenExpanded() {
        val account = account("acct-credit-card")
        compose.setContent {
            MaterialTheme {
                AccountDetails(account, cardStatus(account), "", {},
                    hideDecimals = false, showSummary = true, showNotes = false)
            }
        }

        compose.onNode(hasText(strings.getString(R.string.account_available_credit))).assertDoesNotExist()
        compose.onNode(hasText(strings.getString(R.string.account_credit_limit))).assertDoesNotExist()

        compose.onNodeWithText(strings.getString(R.string.transaction_reconciled)).performClick()

        val order = compose.onAllNodesWithText(strings.getString(R.string.account_available_credit)).fetchSemanticsNodes() +
            compose.onAllNodesWithText(strings.getString(R.string.account_credit_limit)).fetchSemanticsNodes()
        // Available credit must appear before Credit limit in layout order (top to bottom).
        assert(order[0].boundsInRoot.top < order[1].boundsInRoot.top)
    }

    /** #1966: in Flat the header's note section reaches the screen edges; in Card it stays inside the margins. */
    @Test
    fun noteSectionIsFullWidthOnlyInTheFlatLayoutStyle() {
        var style by mutableStateOf(LayoutStyle.Card)
        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalLayoutStyle provides style) {
                    AccountDetails(account("acct-flat-note"), null, "", {},
                        hideDecimals = false, showSummary = true, showNotes = true)
                }
            }
        }
        val addNote = compose.onNodeWithText(strings.getString(R.string.account_add_note))
        assertTrue(addNote.getBoundsInRoot().left > 0.dp)

        style = LayoutStyle.Flat
        compose.waitForIdle()

        assertEquals(0f, addNote.getBoundsInRoot().left.value, 0.5f)
        addNote.performClick()
        assertTrue(compose.onAllNodesWithText(strings.getString(R.string.account_note_placeholder)).fetchSemanticsNodes().isNotEmpty())
    }
}
