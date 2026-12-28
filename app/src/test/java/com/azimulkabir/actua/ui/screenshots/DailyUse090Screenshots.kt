package com.azimulkabir.actua.ui.screenshots

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.data.finance.MoneyFlow
import com.azimulkabir.actua.data.forecast.*
import com.azimulkabir.actua.data.home.HomeDisplayMode
import com.azimulkabir.actua.data.home.HomeLayout
import com.azimulkabir.actua.data.reports.*
import com.azimulkabir.actua.ui.components.*
import com.azimulkabir.actua.ui.forecast.*
import com.azimulkabir.actua.ui.home.GroschenHomeFigures
import com.azimulkabir.actua.ui.home.HomeDashboardProjection
import com.azimulkabir.actua.ui.home.HomeScreen
import com.azimulkabir.actua.ui.reports.MonthlyCloseContent
import com.azimulkabir.actua.ui.theme.ActuaTheme
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** PT-BR release evidence: only deterministic, invented amounts and labels. No connected accounts. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "pt-rBR-w411dp-h900dp-xhdpi")
class DailyUse090Screenshots {
    @get:Rule val compose = createComposeRule()
    private val oldHidden = BalanceVisibility.hidden
    private val oldCurrency = CurrencyDisplay.code
    private val oldPlaces = CurrencyDisplay.decimalPlaces
    private val oldFormat = NumberDisplay.format
    @Before fun format() {
        BalanceVisibility.hidden = false; CurrencyDisplay.code = "BRL"
        CurrencyDisplay.decimalPlaces = 2; NumberDisplay.format = "1.234,56"
    }
    @After fun restore() {
        BalanceVisibility.hidden = oldHidden; CurrencyDisplay.code = oldCurrency
        CurrencyDisplay.decimalPlaces = oldPlaces; NumberDisplay.format = oldFormat
    }
    private val today = LocalDate.of(2026, 12, 14)
    private val paidRow = StatementRow("row-1", "test-a", today, -12_345L, "Energia · débito de teste", accountName = "Conta exemplo")
    private val bill = ForecastCommitment("sched:test-a:energy:20261214", CommitmentSource.SCHEDULE,
        "Energia", "test-a", paidRow.cents, today, today)
    private val salary = ForecastCommitment("income-test", CommitmentSource.SCHEDULE,
        "Recebimento previsto", "test-a", 195_000L, today.plusDays(4), today.plusDays(4))
    private fun forecast(review: Boolean = false): DailyForecast {
        val items = listOf(if (review) bill.copy(status = CommitmentStatus.NEEDS_REVIEW,
            candidates = listOf(paidRow), singleExactSuggestion = true) else bill, salary)
        return DailyForecast(today, 214_000, 0L, items, emptyList(), emptyList(),
            ForecastCalculator.calculate(today, 214_000, 0L, items.map { ForecastMovement(it.dueDate, it.cents) }, true),
            null, if (review) listOf(paidRow) else emptyList())
    }
    private fun render(dark: Boolean = false, scale: Float = 1f, content: @Composable () -> Unit) =
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale)) {
                ActuaTheme(appearance = if (dark) "Dark" else "Light") { Surface(Modifier.fillMaxSize()) { content() } }
            }
        }
    private fun capture(name: String, node: SemanticsNodeInteraction = compose.onRoot()) {
        val target = File(System.getProperty("groschen.captures.dir") ?: "build/captures", "g090-$name.png")
        node.captureRoboImage(target.path)
    }
    private fun tag(s: String) = compose.onNodeWithTag(s, useUnmergedTree = true)

    @Test fun essentialPartial() {
        val layout = HomeLayout.default(true)
        val f = forecast()
        val figures = GroschenHomeFigures.from(emptyList(), emptyList(), emptyList(), emptyList(), today).copy(overallBalanceCents = f.accountsCents)
        render {
            HomeScreen(projection = HomeDashboardProjection.empty().copy(groschen = figures),
                sections = layout.sectionsFor(HomeDisplayMode.ESSENTIAL, true), forecast = f,
                actionToday = today, actionBankPanels = null, actionUncategorizedCount = 2, actionOverLimitCount = 0)
        }
        tag("actionCenterPartial").assertExists()
        tag("actionCenterRow_UNCATEGORIZED").assertExists()
        tag("actionCenterClear").assertDoesNotExist()
        capture("essential-partial")
    }

    @Test fun weeklyPurchaseDarkLargeFont() {
        val f = forecast()
        render(dark = true, scale = 1.25f) {
            Box(Modifier.fillMaxWidth().padding(8.dp)) {
                WeeklyPlanCard(f, false, remember { WeeklyPlanDraft().apply { expanded = true; input = "123,45" } })
            }
        }
        tag("weeklyPrice").assertTextContains("123,45", substring = true)
        tag("weeklyLeftAfter").assertExists()
        capture("weekly-purchase-dark")
    }

    @Test fun reconciliationPreviewWithoutWriting() {
        val f = forecast(true)
        render { Column(Modifier.padding(12.dp)) { CommitmentCard(f.commitments.first(), f, false,
            ForecastActions(onReviewedLink = { _, _ -> error("A preview must never commit") })) } }
        tag("forecastCandidate_0").performClick()
        tag("forecastConfirmLink").assertExists()
        capture("reconciliation-preview", compose.onNode(isDialog()))
    }

    @Test fun maskedReconciliation() {
        BalanceVisibility.hidden = true
        val f = forecast(true)
        render(dark = true) { Column(Modifier.padding(12.dp)) { CommitmentCard(f.commitments.first(), f, false, ForecastActions()) } }
        tag("forecastReviewHidden").assertExists()
        tag("forecastCandidate_0").assertDoesNotExist()
        compose.onNodeWithText(paidRow.title, substring = true, useUnmergedTree = true).assertDoesNotExist()
        capture("reconciliation-hidden")
    }

    @Test fun historicalMonthlyClose() {
        val m = YearMonth.from(today).minusMonths(1)
        val report = MonthlyClose(m, m.atEndOfMonth(), MonthClosePeriod.COMPLETED, 215_000L, 160_000L,
            MoneyFlow(0L, 3800L, 2), 19_000L, listOf(MonthlyCloseLimit("cat", "Mercado", 48_000, 45_000)), null, null, 18, 1)
        render { MonthlyCloseContent(m, listOf(m, m.plusMonths(1)), report, false, {}, {}, {}, {}, {}, {}) }
        tag("monthlyCloseScroll").assertExists()
        tag("monthlyCloseCategories").assertExists()
        capture("month-history")
    }
}
