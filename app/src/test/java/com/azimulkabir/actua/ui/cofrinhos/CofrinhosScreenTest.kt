package com.azimulkabir.actua.ui.cofrinhos

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import com.azimulkabir.actua.data.bank.InvestedBalance
import com.azimulkabir.actua.ui.theme.ActuaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CofrinhosScreenTest {
    @get:Rule val compose = createComposeRule()

    /** Two Pluggy accounts with the same name each get their rendendo card, without a duplicate-key crash. */
    @Test fun sameNamedAccountsShowTwoRendendoCards() {
        compose.setContent {
            ActuaTheme {
                CofrinhosScreen(
                    model = CofrinhosScreenModel(emptyList(), emptyList()),
                    rendendo = listOf(
                        RendendoLine("a1", "Conta corrente", InvestedBalance(1_000, 20261217)),
                        RendendoLine("a2", "Conta corrente", InvestedBalance(2_000, 20261217)),
                    ),
                    keywords = emptyList(), month = YearMonth.of(2026, 12), hideDecimals = false,
                    onMonthChange = {}, onOpenAccount = {}, onSaveKeywords = {}, onBack = {},
                )
            }
        }
        assertEquals(2, compose.onAllNodesWithText("Conta corrente").fetchSemanticsNodes().size)
    }
}
