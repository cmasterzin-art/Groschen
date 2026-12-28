package com.azimulkabir.actua.ui.bankpanel

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.azimulkabir.actua.data.bank.institution.BankPanels
import com.azimulkabir.actua.data.bank.institution.Institutions
import com.azimulkabir.actua.data.bank.institution.PanelAccount
import com.azimulkabir.actua.data.bank.institution.PanelInput
import com.azimulkabir.actua.data.bank.institution.PotSettings
import com.azimulkabir.actua.data.bank.institution.PotSource
import com.azimulkabir.actua.data.bank.institution.PotView
import com.azimulkabir.actua.data.bank.institution.SnapshotKind
import com.azimulkabir.actua.data.budget.model.ActualTransaction
import com.azimulkabir.actua.ui.components.BalanceVisibility
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.LocalDate

/** Only synthetic local fixtures: a cached statement and products from two independent profiles. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "pt-rBR-w360dp-h760dp-xhdpi")
class BankPanelEverydayComposeTest {
    @get:Rule val compose = createComposeRule()
    @After fun restoreVisibility() { BalanceVisibility.hidden = false }
    private val today = LocalDate.of(2026, 12, 28)
    private fun account(id: String, name: String, kind: SnapshotKind) =
        PanelAccount(id, name, kind, 0L, 0L, null, null)
    private fun movement(id: String, accountId: String, title: String) = ActualTransaction(
        id = id, accountId = accountId, date = 20261228, amountCents = -1200L,
        payeeId = null, payeeName = title, categoryId = null, categoryName = "Alimentação", notes = null,
        cleared = true, reconciled = false, transferId = null, isParent = false, parentId = null, tombstone = false,
        sortOrder = null, importedPayee = null, scheduleId = null, transferAccountId = null,
    )
    private fun panel(accounts: List<PanelAccount> = emptyList(), rows: List<ActualTransaction> = emptyList()) =
        BankPanels.build(PanelInput(institution = Institutions.ITAU, accounts = accounts, openedAccountId = accounts.firstOrNull()?.id.orEmpty(),
            transactions = rows, potSettings = emptyList(), potRules = emptyMap(), defaultWords = emptyList(), potAnswers = emptyMap(),
            refundAnswers = emptyMap(), history = emptyList(), investedChoice = null, now = Instant.parse("2026-12-28T12:00:00Z"), today = today))

    @Test fun overviewCardOpensThatSpecificCardAndLoansRemainSeparate() {
        val model = panel(listOf(account("c1", "Cartão Azul", SnapshotKind.CARD), account("c2", "Cartão Verde", SnapshotKind.CARD)))
        compose.setContent { MaterialTheme { BankPanelScreen(model, PanelPotRules(), null, false, false, BankPanelActions(), today = today) } }
        compose.onNodeWithText("Cartão Verde").performClick()
        compose.onNode(hasText("Cartão Verde") and isSelected()).assertIsDisplayed()
        compose.onNodeWithText("Cartões").assertIsSelected()
        compose.onNodeWithText("Empréstimos").performClick()
        compose.onNodeWithText("Esta conexão não enviou contratos.", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Cartões").performClick()
        compose.onNode(hasText("Cartão Verde") and isSelected()).assertIsDisplayed()
    }

    @Test fun noYieldEvidenceDoesNotPresentSixZeroFigures() {
        compose.setContent { MaterialTheme { BankPanelScreen(panel(), PanelPotRules(), null, false, false, BankPanelActions(),
            today = today, initialTab = PanelTab.POTS) } }
        compose.onNodeWithText("Rendimentos").performClick()
        compose.onNodeWithText("Nenhum rendimento registrado.", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Projeção pelo CDI", substring = true).assertDoesNotExist()
    }

    @Test fun searchWorksWithoutAccentsAndDoesNotTravelToAnotherProfile() {
        val account = account("a", "Conta de teste", SnapshotKind.BANK)
        val first = panel(listOf(account), listOf(movement("one", "a", "Café Central"), movement("two", "a", "Padaria")))
        val slot = mutableStateOf(1)
        compose.setContent { MaterialTheme { BankPanelScreen(first.copy(profileNumber = slot.value), PanelPotRules(), null, false,
            false, BankPanelActions(), today = today, initialTab = PanelTab.STATEMENT) } }
        compose.onNodeWithContentDescription("Buscar transações").performClick()
        compose.onNodeWithTag("bank_statement_query").performTextInput("cafe")
        compose.onNodeWithText("Café Central").assertIsDisplayed()
        compose.onNodeWithText("Padaria").assertDoesNotExist()
        compose.runOnIdle { slot.value = 2 }
        compose.onNodeWithTag("bank_statement_query").assertDoesNotExist()
        compose.onNodeWithText("Padaria").assertIsDisplayed()
    }

    @Test fun hiddenGoalExposesNoPercentageOrProgressRangeOnListOrDetail() {
        val goal = PotView("local:p", PotSource.LOCAL, "Meta", 3700L, PotSettings("local:p", goalCents = 10000L), "example")
        BalanceVisibility.hidden = true
        compose.setContent { MaterialTheme { Column { GoalLines(goal, false, remaining = false); GoalLines(goal, false) } } }
        compose.onNodeWithText("37%", substring = true).assertDoesNotExist()
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)).assertCountEquals(0)
    }
}
