package com.azimulkabir.actua.ui.home

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.budget.model.ActualAccount
import com.azimulkabir.actua.data.budget.model.ActualAccountType
import com.azimulkabir.actua.data.forecast.CommitmentSource
import com.azimulkabir.actua.data.forecast.ForecastBuilder
import com.azimulkabir.actua.data.forecast.ForecastCommitment
import com.azimulkabir.actua.data.forecast.ForecastSource
import com.azimulkabir.actua.data.home.ActionRoute
import com.azimulkabir.actua.data.home.HomeSection
import com.azimulkabir.actua.ui.components.BalanceVisibility
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ActionCenterCardTest {
    @get:Rule val compose = createComposeRule()
    private val originalHidden = BalanceVisibility.hidden
    @Before fun showActions() { BalanceVisibility.hidden = false }
    @After fun restorePrivacy() { BalanceVisibility.hidden = originalHidden }
    private val today = LocalDate.of(2026, 2, 11)
    private fun text(id: Int, vararg args: Any) =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(id, *args)
    private fun forecast() = requireNotNull(ForecastBuilder.build(ForecastSource(today, Instant.EPOCH,
        listOf(ActualAccount("synthetic", "Synthetic", ActualAccountType.CHECKING, false, false, 0.0, 10000)),
        emptyList(), emptyList(), emptyList(), emptyList(), emptyList())))

    @Test fun missingSourceIsNotAnAllClearAndPrivacyAlsoRemovesStatusSemantics() {
        val available = mutableStateOf(false)
        compose.setContent { MaterialTheme {
            HomeActionCenter(today, forecast(), if (available.value) emptyList() else null, 0, 0) {}
        } }
        compose.onNodeWithTag("actionCenterPartial").assertExists()
        compose.onNodeWithTag("actionCenterClear").assertDoesNotExist()
        compose.runOnIdle { available.value = true }
        compose.onNodeWithTag("actionCenterClear").assertExists()
        compose.runOnIdle { BalanceVisibility.hidden = true }
        compose.onNodeWithTag("actionCenterPrivate").assertExists()
        compose.onNodeWithTag("actionCenterClear").assertDoesNotExist()
        compose.onNodeWithText(text(R.string.g090_actions_clear), useUnmergedTree = true).assertDoesNotExist()
    }

    @Test fun previewShowsPrioritiesExpandsAndRoutesWithoutWritingAnything() {
        var lastRoute: ActionRoute? = null
        val base = forecast()
        val prior = today.minusDays(2)
        val bills = today.plusDays(1)
        val due = today.plusDays(2)
        val items = listOf(
            ForecastCommitment("past", CommitmentSource.SCHEDULE, "Private payee", "synthetic", -100, prior, prior),
            ForecastCommitment("bill", CommitmentSource.CARD_BILL, "Private bank", "synthetic", -250, bills, bills),
            ForecastCommitment("due", CommitmentSource.SCHEDULE, "Private memo", "synthetic", -300, due, due),
        )
        compose.setContent { MaterialTheme { Column(Modifier.verticalScroll(rememberScrollState())) {
            HomeActionCenter(today, base.copy(commitments = items), emptyList(), 7, 1) { lastRoute = it }
        } } }
        compose.onNodeWithTag("actionCenterRow_OVERDUE").assertHasClickAction().performClick()
        compose.runOnIdle { assertEquals(ActionRoute.FORECAST_CALENDAR, lastRoute) }
        compose.onNodeWithTag("actionCenterRow_DUE_BILLS").assertExists()
        compose.onNodeWithTag("actionCenterRow_DUE_SOON").assertExists()
        compose.onNodeWithTag("actionCenterRow_UNCATEGORIZED").assertDoesNotExist()
        compose.onNodeWithTag("actionCenterExpand").performScrollTo().performClick()
        compose.onNodeWithText(text(R.string.g090_actions_count, text(R.string.g090_actions_uncategorized), 7),
            useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("actionCenterRow_UNCATEGORIZED").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(ActionRoute.UNCATEGORIZED, lastRoute) }
        compose.onNodeWithTag("actionCenterRow_OVER_BUDGET").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(ActionRoute.BUDGET, lastRoute) }
        compose.onNodeWithTag("actionCenterExpand").performScrollTo().performClick()
        compose.onNodeWithTag("actionCenterRow_OVER_BUDGET").assertDoesNotExist()
        compose.runOnIdle { BalanceVisibility.hidden = true }
        compose.onNodeWithTag("actionCenterRow_OVERDUE").assertDoesNotExist()
        compose.onNodeWithText(text(R.string.g090_actions_count, text(R.string.g090_actions_overdue), 1),
            useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("actionCenterExpand").assertDoesNotExist()
    }

    @Test fun selectedPastMonthUsesOnlyTheIndependentlyLoadedCurrentMonthCount() {
        val month = mutableStateOf(YearMonth.from(today).minusMonths(1))
        val currentCount = mutableStateOf<Int?>(null)
        var visits = 0
        compose.setContent { MaterialTheme {
            HomeScreen(projection = HomeDashboardProjection.empty().copy(budgetMonth = month.value),
                sections = listOf(HomeSection.ACTION_CENTER), actionToday = today, forecast = forecast(),
                actionBankPanels = emptyList(), actionUncategorizedCount = currentCount.value, actionOverLimitCount = 0,
                onUncategorizedClick = { error("The historical review must not open from the action center") },
                onActionCategories = { visits++ })
        } }
        val row = compose.onNodeWithTag("actionCenterRow_UNCATEGORIZED")
        row.assertDoesNotExist()
        compose.onNodeWithTag("actionCenterPartial").assertExists()
        compose.onNodeWithTag("actionCenterClear").assertDoesNotExist()
        // The independent current-month read completes while the selected budget remains historical.
        compose.runOnIdle { currentCount.value = 4 }
        val count = compose.onNodeWithText(text(R.string.g090_actions_count, text(R.string.g090_actions_uncategorized), 4),
            useUnmergedTree = true)
        count.assertExists()
        row.performClick()
        compose.runOnIdle {
            assertEquals(1, visits)
            assertEquals(YearMonth.from(today).minusMonths(1), month.value)
            month.value = YearMonth.from(today)
        }
        count.assertExists() // Switching the displayed budget month does not change today's count.
        compose.runOnIdle { currentCount.value = 0 }
        row.assertDoesNotExist()
        compose.onNodeWithTag("actionCenterClear").assertExists()
    }
}
