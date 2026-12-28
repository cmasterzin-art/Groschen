package com.azimulkabir.actua.ui.bankpanel

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.azimulkabir.actua.data.bank.institution.BankPanels
import com.azimulkabir.actua.data.bank.institution.Institution
import com.azimulkabir.actua.data.bank.institution.Institutions
import com.azimulkabir.actua.data.bank.institution.PanelInput
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.LocalDate

/** Small offline phone with synthetic data; these assertions do not depend on either bank returning a product. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "pt-rBR-w360dp-h640dp-xhdpi")
class BankProductPanelComposeTest {
    @get:Rule val compose = createComposeRule()

    private fun showWithoutProducts(bank: Institution, slot: Int? = null) {
        val today = LocalDate.of(2026, 12, 28)
        val panel = BankPanels.build(PanelInput(institution = bank, accounts = emptyList(), openedAccountId = "fixture",
            transactions = emptyList(), potSettings = emptyList(), potRules = emptyMap(), defaultWords = emptyList(),
            potAnswers = emptyMap(), refundAnswers = emptyMap(), history = emptyList(), investedChoice = null,
            now = Instant.parse("2026-12-28T12:00:00Z"), today = today)).copy(profileNumber = slot)
        compose.setContent {
            MaterialTheme {
                BankPanelScreen(panel, PanelPotRules(), null, false, false, BankPanelActions(),
                    today = today, initialTab = PanelTab.POTS)
            }
        }
        compose.onNodeWithText(if (slot == null) bank.displayName else "${bank.displayName} · Perfil $slot").assertIsDisplayed()
        compose.onNodeWithText("Reservas").assertIsDisplayed()
        compose.onNodeWithText("Isso não significa saldo zero.", substring = true).assertIsDisplayed()
    }

    @Test fun nubankDoesNotInventCaixinhasForEmptyConnection() = showWithoutProducts(Institutions.NUBANK)
    @Test fun itauDoesNotInventBankBalanceForEmptyConnection() = showWithoutProducts(Institutions.ITAU, 2)
    @Test fun firstLocalProfileIsLabeledOnlyWhenIdentified() = showWithoutProducts(Institutions.NUBANK, 1)
}
