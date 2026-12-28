package com.azimulkabir.actua.ui.bankpanel

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "pt-rBR-w360dp-h760dp-xhdpi")
class BankReviewEntryComposeTest {
    @get:Rule val compose = createComposeRule()

    @Test fun lookupIsOptInAndTargetKeyIsNeverDisplayed() {
        val requested = mutableStateOf(false)
        val calls = mutableListOf<String?>()
        val privateKey = "synthetic-local-key"
        compose.setContent {
            MaterialTheme {
                BankReviewCard(BankReviewEvidence.DATED, requested.value, false, privateKey.takeIf { requested.value },
                    onCheck = { requested.value = true }, onOpen = calls::add)
            }
        }
        compose.onNodeWithText("Procurar pagamento para comparar").performClick()
        compose.runOnIdle { assertEquals(emptyList<String?>(), calls) }
        compose.onNodeWithText(privateKey, substring = true).assertDoesNotExist()
        compose.onNodeWithText("Revisar o próximo possível vínculo").performClick()
        compose.onNodeWithText("Abrir calendário de todas as contas").performClick()
        compose.runOnIdle { assertEquals(listOf(privateKey, null), calls) }
    }

    @Test fun partialBankSnapshotOffersOnlyBudgetWideFallback() {
        var openCount = 0
        compose.setContent {
            MaterialTheme {
                BankReviewCard(BankReviewEvidence.PARTIAL, true, false, "stale-key",
                    onCheck = { error("No bank comparison without current data") },
                    onOpen = { check(it == null); openCount++ })
            }
        }
        compose.onNodeWithText("A atualização do banco foi parcial.", substring = true).assertExists()
        compose.onNodeWithText("Revisar o próximo possível vínculo").assertDoesNotExist()
        compose.onNodeWithText("Abrir calendário de todas as contas").performClick()
        compose.runOnIdle { assertEquals(1, openCount) }
    }
}
