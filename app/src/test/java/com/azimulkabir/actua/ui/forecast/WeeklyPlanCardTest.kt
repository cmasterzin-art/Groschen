package com.azimulkabir.actua.ui.forecast

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import com.azimulkabir.actua.data.forecast.CommitmentSource
import com.azimulkabir.actua.data.forecast.DailyForecast
import com.azimulkabir.actua.data.forecast.ForecastCalculator
import com.azimulkabir.actua.data.forecast.ForecastCommitment
import com.azimulkabir.actua.data.forecast.ForecastDoubt
import com.azimulkabir.actua.data.forecast.ForecastDoubtKind
import com.azimulkabir.actua.data.forecast.ForecastMovement
import com.azimulkabir.actua.ui.components.BalanceVisibility
import com.azimulkabir.actua.ui.components.CurrencyDisplay
import com.azimulkabir.actua.ui.components.DateDisplay
import com.azimulkabir.actua.ui.components.formatDate
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.theme.ActuaTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "pt-rBR-w411dp-h891dp-xxhdpi")
class WeeklyPlanCardTest {
    @get:Rule val compose = createComposeRule()
    private val originalHidden = BalanceVisibility.hidden
    private val originalDecimals = CurrencyDisplay.decimalPlaces

    @Before fun setup() {
        BalanceVisibility.hidden = false
        CurrencyDisplay.decimalPlaces = 2
    }

    @After fun restore() {
        BalanceVisibility.hidden = originalHidden
        CurrencyDisplay.decimalPlaces = originalDecimals
    }

    private val today = LocalDate.of(2026, 4, 21)
    private fun fixture(suspended: Boolean = false): DailyForecast {
        fun entry(name: String, date: Int, cents: Long) = ForecastCommitment(name, CommitmentSource.SCHEDULE,
            name, "synthetic", cents, today.withDayOfMonth(date), today.withDayOfMonth(date))
        val items = listOf(entry("Synthetic bill", 23, -50_000), entry("Synthetic income", 25, 900_000))
        return DailyForecast(today = today, accountsCents = 100_100L, reservedCents = 0L,
            commitments = items, dismissed = emptyList(), doubts = if (suspended) listOf(ForecastDoubt(ForecastDoubtKind.STALE, "Synthetic")) else emptyList(),
            calculation = ForecastCalculator.calculate(today, 100_100L, 100L,
                items.map { ForecastMovement(it.dueDate, it.cents) }, !suspended), updatedAt = null, statement = emptyList())
    }

    private val forbiddenWrites = ForecastActions(
        onMargin = { error("Margin changed") }, onLink = { _, _ -> error("Statement linked") },
        onForgetLink = { error("Link forgotten") }, onOverride = { _, _ -> error("Overridden") },
        onResolve = { error("Resolved") },
    )

    private fun show(forecast: DailyForecast) {
        compose.setContent { ActuaTheme { ForecastCalculationScreen(forecast, false, forbiddenWrites, {}, {}) } }
    }

    private fun tag(s: String) = compose.onNodeWithTag(s)
    private fun scrollTo(s: String) = tag("forecastCalculation").performScrollToNode(hasTestTag(s))
    private fun expand() { scrollTo("weeklyExpand"); tag("weeklyExpand").performClick() }
    private fun enter(s: String) {
        scrollTo("weeklyPrice")
        tag("weeklyPrice").performClick().performTextReplacement(s)
        tag("weeklyPrice").performImeAction()
    }

    @Test fun purchasePreviewSubtractsOnceAndResetPreservesForecastAndWritesNothing() {
        val f = fixture()
        show(f)
        expand()
        enter("123,45")
        scrollTo("weeklyLeftAfter")
        tag("weeklyLeftBefore").assertTextContains(formatMoneyCents(35_000L, false), substring = true)
        tag("weeklyLeftAfter").assertTextContains(formatMoneyCents(22_655L, false), substring = true)
        scrollTo("weeklyDayAfter")
        tag("weeklyDayAfter").assertTextContains(formatMoneyCents(87_755L, false), substring = true)
        scrollTo("weeklyClear")
        tag("weeklyClear").performClick()
        tag("weeklyLeftAfter").assertDoesNotExist()
        scrollTo("weeklySafe")
        tag("weeklySafe").assertTextContains(formatMoneyCents(35_000L, false))
        assertEquals(100_100L, f.accountsCents)
        assertEquals(listOf(-50_000L, 900_000L), f.commitments.map { it.cents })
        assertEquals(emptyList<Any>(), f.statement)
    }

    @Test fun privacyOnRemovesTheDraftFromSemanticsAndTurningItOffDoesNotRestoreIt() {
        show(fixture())
        expand()
        enter("92,37")
        compose.runOnIdle { BalanceVisibility.hidden = true }
        scrollTo("weeklyHidden")
        tag("weeklySafe").assertDoesNotExist()
        tag("weeklyStatus").assertDoesNotExist()
        tag("weeklyPrice").assertDoesNotExist()
        tag("weeklyLeftAfter").assertDoesNotExist()
        assertEquals(0, compose.onAllNodesWithText("92,37", substring = true, useUnmergedTree = true).fetchSemanticsNodes().size)
        compose.runOnIdle { BalanceVisibility.hidden = false }
        expand()
        scrollTo("weeklyPrice")
        tag("weeklyClear").assertDoesNotExist()
        tag("weeklyStatus").assertDoesNotExist()
    }

    @Test fun heldForecastDoesNotSuggestAnAmountOrOfferASimulator() {
        show(fixture(suspended = true))
        scrollTo("weeklyUnavailable")
        tag("weeklySafe").assertDoesNotExist()
        tag("weeklyPrice").assertDoesNotExist()
        tag("weeklyExpand").assertDoesNotExist()
    }

    @Test fun nextIncomeChangesTheHorizonButNeverAddsFutureMoney() {
        show(fixture())
        expand()
        scrollTo("weeklyHorizon")
        tag("weeklyHorizon").performClick()
        scrollTo("weeklySafe")
        // Five days (Apr 21–25), not seven, and the 900,000-cent expected income is not available.
        tag("weeklySafe").assertTextContains(formatMoneyCents(25_000L, false))
        scrollTo("weeklyHorizon")
        tag("weeklyHorizon").performClick()
        scrollTo("weeklySafe")
        tag("weeklySafe").assertTextContains(formatMoneyCents(35_000L, false))
    }

    @Test fun editingDateShowsTheClosingCashAndMonthlyGapWithoutCountingTheExpectedCredit() {
        show(fixture())
        expand()
        enter("501")
        scrollTo("weeklyDate")
        tag("weeklyDate").performClick()
        val day = today.plusDays(4)
        val display = if (DateDisplay.format == "System default")
            day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.forLanguageTag("pt-BR")))
        else formatDate(day)
        compose.onNodeWithText(display).performClick()
        scrollTo("weeklyDayAfter")
        tag("weeklyDayBefore").assertTextContains(formatMoneyCents(50_100L, false), substring = true)
        tag("weeklyDayAfter").assertTextContains(formatMoneyCents(0L, false), substring = true)
        scrollTo("weeklyGapAfter")
        tag("weeklyGapBefore").assertTextContains(formatMoneyCents(0L, false), substring = true)
        tag("weeklyGapAfter").assertTextContains(formatMoneyCents(100L, false), substring = true)
    }

    @Test fun integerInputIsExactInLocalizedDecimalOrWholeUnitCurrencies() {
        assertEquals(12_345L, weeklyInputCents("123,45", 2))
        assertEquals(1L, weeklyInputCents(".01", 2))
        assertEquals(120L, weeklyInputCents("١٫٢", 2))
        assertEquals(15_000L, weeklyInputCents("150", 0))
        for (bad in listOf("-4", "0", "3.456", "1e2", "1.2.3", "1234567891234567890", "NaN", "12abc", "+", "12,")) {
            assertNull(bad, weeklyInputCents(bad, 2))
        }
        assertNull(weeklyInputCents("1,1", 0))
        assertEquals("< " + formatMoneyCents(0L, true), weeklyDisplayAmount(-20L, true))
        assertEquals("> " + formatMoneyCents(100L, true), weeklyDisplayAmount(190L, true))
        BalanceVisibility.hidden = true
        assertEquals(formatMoneyCents(190L, true), weeklyDisplayAmount(-20L, true))
    }
}
