package com.azimulkabir.actua.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.data.preferences.DisplayPreferences
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "pt-rBR-w320dp-h640dp")
class DailyLedgerAccessibilityTest {
    @get:Rule val compose = createComposeRule()
    private val originalVisibility = BalanceVisibility.hidden
    @After fun restoreVisibility() { BalanceVisibility.hidden = originalVisibility }

    @Test fun togglingPrivacyUpdatesMountedAmountAndNeverAnnouncesUnmaskedHeroDescription() {
        BalanceVisibility.hidden = false
        val visible = formatMoneyCents(12345, false)
        compose.setContent {
            MaterialTheme {
                ActuaHeroAmount(
                    amount = formatMoneyCents(12345, false), contentDescription = "Saldo: $visible", onClick = {},
                )
            }
        }
        compose.onNodeWithContentDescription("Saldo: $visible").assertHasClickAction()
        compose.runOnIdle { BalanceVisibility.hidden = true }
        compose.onNodeWithText(visible, useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithContentDescription("Saldo: $visible", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithContentDescription("Valor oculto").assertHasClickAction()
        compose.runOnIdle { BalanceVisibility.hidden = false }
        compose.onNodeWithContentDescription("Saldo: $visible").assertHasClickAction()
    }

    @Test fun privacyDismissesTheFinancialFeedbackWithoutShowingAnAmountOrCategory() {
        BalanceVisibility.hidden = true
        var dismissed = false
        compose.setContent {
            val context = LocalContext.current
            val prefs = remember(context) { DisplayPreferences(context) }
            var cues by remember { mutableStateOf(listOf(TransactionImpactCue("Padaria", 15000, 9900))) }
            TransactionImpactPopup(cues, prefs, false, onDismiss = { dismissed = true; cues = emptyList() })
        }
        compose.onNodeWithTag("transactionImpactCue").assertDoesNotExist()
        compose.onNodeWithText("Padaria", useUnmergedTree = true).assertDoesNotExist()
        compose.runOnIdle { assertEquals(true, dismissed) }
    }

    @Test fun headingsAreNavigableAndAdjacentSheetActionsOwnSeparateTouchTargets() {
        var clicked = ""
        compose.setContent {
            MaterialTheme {
                Column {
                    ActuaScreenHeader("Extrato")
                    ActuaSectionHeader("Movimentações")
                    ActuaSheetTitle("Opções")
                    SheetAction({ clicked = "ok" }) { Text("OK") }
                    SheetAction({ clicked = "no" }) { Text("Não") }
                }
            }
        }
        val heading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)
        listOf("Extrato", "Movimentações", "Opções").forEach {
            compose.onAllNodes(heading and hasText(it)).assertCountEquals(1)
        }
        compose.onNodeWithText("OK").assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp).performClick()
        compose.runOnIdle { assertEquals("ok", clicked) }
        compose.onNodeWithText("Não").assertHeightIsAtLeast(48.dp).performClick()
        compose.runOnIdle { assertEquals("no", clicked) }
    }
}
