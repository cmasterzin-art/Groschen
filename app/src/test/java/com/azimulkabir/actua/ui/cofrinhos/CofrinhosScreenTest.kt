package com.azimulkabir.actua.ui.cofrinhos

import androidx.compose.ui.test.junit4.createComposeRule
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.bank.institution.PotsOverview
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

    @Test fun completedEmptyOverviewOffersKeywordsButLoadingNeverClaimsNoPots() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var ready by mutableStateOf(false)
        compose.setContent {
            ActuaTheme {
                CofrinhosScreen(
                    model = CofrinhosScreenModel(emptyList(), emptyList()), rendendo = emptyList(), keywords = emptyList(),
                    month = YearMonth.of(2026, 12), hideDecimals = false, onMonthChange = {},
                    onOpenAccount = {}, onSaveKeywords = {}, onBack = {},
                    overview = if (ready) PotsOverview(emptyList(), java.time.LocalDate.of(2026, 12, 1)) else null,
                )
            }
        }
        compose.onNodeWithText(context.getString(R.string.fs_loading)).assertExists()
        compose.onNodeWithText(context.getString(R.string.cofrinhos_empty)).assertDoesNotExist()
        compose.runOnIdle { ready = true }
        compose.onNodeWithText(context.getString(R.string.fs_loading)).assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.cofrinhos_empty)).performClick()
        compose.onNodeWithText(context.getString(R.string.cofrinhos_keywords_help)).assertExists()
    }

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
