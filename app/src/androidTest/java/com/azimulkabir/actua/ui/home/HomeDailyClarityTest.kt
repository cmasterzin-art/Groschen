package com.azimulkabir.actua.ui.home

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.budget.model.ActualAccount
import com.azimulkabir.actua.data.budget.model.ActualAccountType
import com.azimulkabir.actua.data.forecast.CommitmentSource
import com.azimulkabir.actua.data.forecast.ForecastBuilder
import com.azimulkabir.actua.data.forecast.ForecastCommitment
import com.azimulkabir.actua.data.forecast.ForecastSource
import com.azimulkabir.actua.data.finance.MoneySummary
import com.azimulkabir.actua.data.home.HomeSection
import com.azimulkabir.actua.model.Account
import com.azimulkabir.actua.ui.components.BalanceVisibility
import com.azimulkabir.actua.ui.components.formatMoneyCents
import java.time.Instant
import java.time.LocalDate
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeDailyClarityTest {
    @get:Rule val compose = createComposeRule()
    private val previousVisibility = BalanceVisibility.hidden
    @After fun restorePrivacy() { BalanceVisibility.hidden = previousVisibility }
    private fun text(id: Int) = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    @Test fun loadingDoesNotLookLikeAnActualZeroBalance() {
        BalanceVisibility.hidden = false
        val shown = mutableStateOf(HomeDashboardProjection.empty())
        val actualZero = Account("Synthetic", 0, "checking", id = "synthetic", balanceCents = 0)
        compose.setContent {
            MaterialTheme {
                HomeScreen(projection = shown.value, sections = listOf(HomeSection.OVERALL_BALANCE))
            }
        }
        compose.onNodeWithTag("homeLedgerLoading").assertExists()
        compose.onNodeWithTag(HomeSection.OVERALL_BALANCE.blockTag).assertDoesNotExist()
        compose.runOnIdle {
            shown.value = shown.value.copy(groschen = GroschenHomeFigures(
                0, listOf(actualZero), MoneySummary(), emptyList(), emptyList(),
            ))
        }
        compose.onNodeWithTag("homeLedgerLoading").assertDoesNotExist()
        compose.onNodeWithText(formatMoneyCents(0, false), useUnmergedTree = true).assertExists()
    }

    @Test fun budgetWithoutAMonthOffersAnActionRatherThanZero() {
        BalanceVisibility.hidden = false
        var opened = false
        compose.setContent { MaterialTheme {
            HomeScreen(sections = listOf(HomeSection.READY_TO_BUDGET), onBudgetClick = { opened = true })
        } }
        compose.onNodeWithText(text(R.string.home_no_budget_month), useUnmergedTree = true).assertExists()
        compose.onNodeWithText(formatMoneyCents(0, false), useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("readyToBudgetHero").performClick()
        compose.runOnIdle { assertTrue(opened) }
    }

    @Test fun hidingBalancesAlsoRemovesTheLimitBarAndItsAccessibilityFraction() {
        BalanceVisibility.hidden = true
        val limits = listOf(LimitUsage("food", "Food", 4_000, 5_000))
        compose.setContent { MaterialTheme { SpendingLimitsSection(limits, false, {}, {}) } }
        compose.onNodeWithText("Food", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("limitBar_food", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test fun nextCommitmentOpensTheCalendarDirectly() {
        val today = LocalDate.of(2026, 4, 16)
        val forecast = ForecastBuilder.build(ForecastSource(today, Instant.EPOCH,
            listOf(ActualAccount("checking", "Synthetic", ActualAccountType.CHECKING, false, false, 0.0, 10000)),
            emptyList(), emptyList(), emptyList(), emptyList(), emptyList()))
        val next = ForecastCommitment("next", CommitmentSource.SCHEDULE, "Rent", "checking", -1500, today, today)
        var opened = false
        compose.setContent { MaterialTheme {
            DailyForecastSection(requireNotNull(forecast).copy(commitments = listOf(next)), false, {}, { opened = true })
        } }
        compose.onNodeWithTag("homeNextCommitment").performClick()
        compose.runOnIdle { assertTrue(opened) }
    }
}
