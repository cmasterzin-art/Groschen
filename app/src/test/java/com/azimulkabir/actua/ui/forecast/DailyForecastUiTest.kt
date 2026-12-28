package com.azimulkabir.actua.ui.forecast

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.azimulkabir.actua.data.budget.model.ActualAccount
import com.azimulkabir.actua.data.budget.model.ActualAccountType
import com.azimulkabir.actua.data.forecast.DailyForecast
import com.azimulkabir.actua.data.forecast.ForecastBuilder
import com.azimulkabir.actua.data.forecast.ForecastCard
import com.azimulkabir.actua.data.forecast.ForecastOverride
import com.azimulkabir.actua.data.forecast.ForecastSchedule
import com.azimulkabir.actua.data.forecast.ForecastSource
import com.azimulkabir.actua.data.forecast.StatementRow
import com.azimulkabir.actua.data.home.HomeSection
import com.azimulkabir.actua.data.schedules.ActualScheduleSummary
import com.azimulkabir.actua.data.schedules.DayDate
import com.azimulkabir.actua.data.schedules.ScheduleAmountOp
import com.azimulkabir.actua.data.schedules.ScheduleDateCondition
import com.azimulkabir.actua.data.schedules.ScheduleListItem
import com.azimulkabir.actua.data.schedules.ScheduleStatus
import com.azimulkabir.actua.data.schedules.ScheduledAmount
import com.azimulkabir.actua.ui.components.BalanceVisibility
import com.azimulkabir.actua.data.preferences.BudgetDisplayFormats
import com.azimulkabir.actua.data.preferences.EffectiveDisplayFormats
import com.azimulkabir.actua.ui.components.applyDisplayFormats
import com.azimulkabir.actua.ui.home.HomeScreen
import com.azimulkabir.actua.ui.navigation.millisToNextDay
import com.azimulkabir.actua.ui.theme.ActuaTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "pt-rBR-w411dp-h891dp-xxhdpi")
class DailyForecastUiTest {
    @get:Rule val compose = createComposeRule()
    private val events = mutableListOf<String>()
    private val rentKey = "sched:mp:aluguel:20260420"

    @Before fun brazilianFormats() {
        val formats = BudgetDisplayFormats.from(emptyMap(), brazilian = true)
        applyDisplayFormats(EffectiveDisplayFormats(formats.currencyCode, true, formats.symbolAfterAmount, formats.spaceBetweenAmountAndSymbol,
            formats.dateFormat, formats.numberFormat, hideDecimals = false, hideBalances = false))
    }

    @After fun originalFormats() {
        applyDisplayFormats(EffectiveDisplayFormats("USD", true, false, false, "System default", "System default", hideDecimals = false, hideBalances = false))
        BalanceVisibility.hidden = false
    }

    private fun schedule(id: String, name: String, date: Int, cents: Long) = DayDate.fromYyyymmdd(date)!!.let { day ->
        ForecastSchedule(ScheduleListItem(ActualScheduleSummary(id, name, null, day, null, null, "mp", null, ScheduledAmount.Fixed(cents), ScheduleAmountOp.EXACT, "is",
            ScheduleDateCondition.Fixed(day), false, false, null, null, false, null, null, null), ScheduleStatus.UPCOMING, "mp", null))
    }

    private fun forecast(balance: Long = 120_000, rows: List<StatementRow> = emptyList(), cards: List<ForecastCard> = emptyList(), today: LocalDate = LocalDate.of(2026, 4, 16),
        links: Map<String, String> = emptyMap(), overrides: Map<String, ForecastOverride> = emptyMap()): DailyForecast = requireNotNull(ForecastBuilder.build(ForecastSource(
        today, today.atStartOfDay(ZoneId.of("UTC")).toInstant(), listOf(ActualAccount("mp", "Conta", ActualAccountType.CHECKING, false, false, 0.0, balance)), emptyList(),
        listOf(schedule("aluguel", "Aluguel", 20260420, -70_000), schedule("salario", "Salário", 20260421, 100_000)), cards, emptyList(), rows, 20_000, links, overrides)))

    private val ambiguous = listOf(StatementRow("a", "mp", LocalDate.of(2026, 4, 18), -70_000, "Pix Ana"), StatementRow("b", "mp", LocalDate.of(2026, 4, 19), -70_000, "Pix Bia"))

    private fun show(name: String, dark: Boolean = false, content: @Composable () -> Unit) {
        compose.setContent { ActuaTheme(appearance = if (dark) "Dark" else "Light") { Surface(color = MaterialTheme.colorScheme.background) { content() } } }
        compose.onRoot().captureRoboImage(File("build/captures", "$name-${if (dark) "escuro" else "claro"}.png").path)
    }

    @Composable private fun Home(forecast: DailyForecast?) = HomeScreen(sections = listOf(HomeSection.DAILY_FORECAST), forecast = forecast,
        onForecastCalculationClick = { events += "calculation" }, onForecastCalendarClick = { events += "calendar" })

    private val actions = ForecastActions(
        onLink = { key, id -> events += "link $key $id" }, onOverride = { key, override -> events += "override $key ${override.toJson()}" },
        onResolve = { events += "resolve ${it.kind}" },
    )

    private fun text(part: String) = compose.onNodeWithText(part, substring = true)

    @Test fun homeSuggestsTheAmountOfTheExample() {
        show("previsao-inicio") { Home(forecast()) }
        text("Quanto posso gastar hoje?").assertIsDisplayed()
        compose.onNodeWithTag("forecastAmount").assertIsDisplayed()
        text("300,00 livres para os próximos 15 dias, incluindo hoje.").assertIsDisplayed()
        // The commitment is now a single accessible calendar action, with a title, date and amount.
        val next = compose.onNode(hasTestTag("homeNextCommitment") and hasText("Aluguel") and hasText("20/04") and hasText("700,00", substring = true))
        next.assertIsDisplayed()
        compose.onNodeWithText("Ver cálculo ›").performClick()
        next.performClick()
        assertEquals(listOf("calculation", "calendar"), events)
    }

    @Test fun homeInTheDarkNamesTheRisk() {
        show("previsao-falta", dark = true) { Home(forecast(balance = 80_000)) }
        text("Primeira data em risco: 20/04/2026").assertIsDisplayed()
        text("100,00 para cobrir os compromissos e a margem").assertIsDisplayed()
    }

    @Test fun homeHoldsTheAmountWhileSomethingIsInDoubt() {
        show("previsao-suspensa") { Home(forecast(rows = ambiguous, today = LocalDate.of(2026, 4, 20))) }
        compose.onNodeWithTag("forecastSuspended").assertIsDisplayed()
        compose.onNodeWithTag("forecastAmount").assertDoesNotExist()
        text("Aluguel: há lançamentos no extrato").assertIsDisplayed()
    }

    @Test fun hiddenBalancesShowNoAmount() {
        BalanceVisibility.hidden = true
        show("previsao-oculta") { Home(forecast()) }
        assertEquals(0, compose.onAllNodesWithText("R$", substring = true).fetchSemanticsNodes().size)
        compose.onNodeWithTag("forecastAmount").assertIsDisplayed()
    }

    @Test fun homeDrawsNothingWithoutAForecast() {
        show("previsao-vazia") { Home(null) }
        compose.onNodeWithTag("home_daily_forecast").assertDoesNotExist()
    }

    @Test fun calculationExplainsAndCorrects() {
        show("previsao-calculo") { ForecastCalculationScreen(forecast(), false, actions, {}, {}) }
        text("20,00/dia").assertIsDisplayed()
        val list = compose.onNodeWithTag("forecastCalculation")
        list.performScrollToNode(hasText("Remover previsão duplicada"))
        compose.onNodeWithText("Remover previsão duplicada").performClick()
        assertEquals(listOf("override $rentKey {\"dismissed\":true}"), events)
        list.performScrollToNode(hasText("Com a entrada prevista"))
        text("Sem a entrada").assertExists()
        assertEquals(1, compose.onAllNodesWithText("1.380,00", substring = true).fetchSemanticsNodes().size)
    }

    @Test fun aRemovedForecastCanComeBack() {
        show("previsao-removida", dark = true) { ForecastCalculationScreen(forecast(overrides = mapOf(rentKey to ForecastOverride(dismissed = true))), false, actions, {}, {}) }
        compose.onNodeWithTag("forecastCalculation").performScrollToNode(hasText("Restaurar"))
        compose.onNodeWithText("Restaurar").performClick()
        assertEquals(listOf("override $rentKey null"), events)
    }

    @Test fun calendarAsksWhichDebitPaid() {
        show("previsao-calendario") { ForecastCalendarScreen(forecast(rows = ambiguous, today = LocalDate.of(2026, 4, 20)), false, actions, {}) }
        compose.onNodeWithText("Resolver").performClick()
        compose.onNodeWithTag("forecastDay_20").performClick()
        val list = compose.onNodeWithTag("forecastCalendar")
        list.performScrollToNode(hasTestTag("commitment_$rentKey"))
        text("A conferir").assertExists()
        compose.onNodeWithTag("forecastAmbiguous").assertExists()
        text("Pix Bia").performClick()
        text("Conferir associação").assertExists()
        text("Os dois são da mesma conta.").assertExists()
        assertEquals(listOf("resolve AMBIGUOUS_MATCH"), events)
        compose.onNodeWithTag("forecastConfirmLink").performClick()
        compose.onNodeWithTag("commitment_sched:mp:salario:20260421").assertDoesNotExist()
        assertEquals(listOf("resolve AMBIGUOUS_MATCH", "link $rentKey b"), events)
    }

    @Test fun calendarOffersEvenASingleCoincidenceForConfirmation() {
        show("previsao-possivel") { ForecastCalendarScreen(forecast(rows = ambiguous.take(1), today = LocalDate.of(2026, 4, 20)), false, actions, {}) }
        compose.onNodeWithTag("forecastCalendar").performScrollToNode(hasTestTag("commitment_$rentKey"))
        text("A conferir").assertExists()
        compose.onNodeWithTag("forecastSuggestion").assertExists()
        compose.onNodeWithTag("forecastCandidate_0").performClick()
        text("Os valores coincidem.").assertExists()
        assertEquals(emptyList<String>(), events)
        compose.onNodeWithText("Cancelar").performClick()
        assertEquals(emptyList<String>(), events)
        compose.onNodeWithTag("forecastCandidate_0").performClick()
        compose.onNodeWithTag("forecastConfirmLink").performClick()
        assertEquals(listOf("link $rentKey a"), events)
    }

    private fun assertNoPrivateLabels() {
        for (leak in listOf("R$", "700,00", "Synthetic vendor", "Synthetic account")) {
            assertEquals(0, compose.onAllNodesWithText(leak, substring = true, useUnmergedTree = true).fetchSemanticsNodes().size)
            assertEquals(0, compose.onAllNodesWithContentDescription(leak, substring = true, useUnmergedTree = true).fetchSemanticsNodes().size)
        }
    }

    @Test fun turningPrivacyOnDiscardsSelectionAndHidesWholeCardUntilFreshReview() {
        val row = ambiguous.first().copy(title = "Synthetic vendor Pix R$ 700,00", accountName = "Synthetic account")
        val original = forecast(rows = listOf(row), today = LocalDate.of(2026, 4, 20))
        val item = original.commitments.first { it.key == rentKey }.copy(name = "Aluguel R$ 700,00")
        val f = original.copy(commitments = original.commitments.map { if (it.key == item.key) item else it })
        compose.setContent { ActuaTheme { CommitmentCard(item, f, true, actions) } }
        compose.onNodeWithTag("forecastCandidate_0").performClick()
        compose.onNodeWithTag("forecastConfirmLink").assertExists()
        compose.runOnIdle { BalanceVisibility.hidden = true }
        compose.onNodeWithTag("forecastReviewHidden").assertExists()
        compose.onNodeWithTag("forecastCandidate_0").assertDoesNotExist()
        compose.onNodeWithTag("forecastConfirmLink").assertDoesNotExist()
        compose.onNodeWithText("Associar a um lançamento").assertDoesNotExist()
        assertNoPrivateLabels()
        assertEquals(emptyList<String>(), events)
        compose.runOnIdle { BalanceVisibility.hidden = false }
        compose.onNodeWithTag("forecastConfirmLink").assertDoesNotExist()
        compose.onNodeWithTag("forecastCandidate_0").performClick()
        compose.onNodeWithTag("forecastConfirmLink").performClick()
        assertEquals(listOf("link $rentKey a"), events)
    }

    @Test fun maskedPaidCardDoesNotReadNotesAsAmountsAndPreservesUndo() {
        val row = ambiguous.first().copy(title = "Synthetic vendor R$ 700,00", accountName = "Synthetic account")
        val f = forecast(rows = listOf(row), today = LocalDate.of(2026, 4, 20), links = mapOf(rentKey to "tx:a"))
        val item = f.commitments.first { it.key == rentKey }.copy(name = "Aluguel R$ 700,00")
        BalanceVisibility.hidden = true
        compose.setContent { ActuaTheme { CommitmentCard(item, f, false, actions) } }
        assertNoPrivateLabels()
        assertEquals(emptyList<String>(), events)
        compose.runOnIdle { BalanceVisibility.hidden = false }
        compose.onNodeWithText("Desfazer associação").performClick()
        assertEquals(listOf("link $rentKey null"), events)
    }

    @Test fun manualSelectionRejectsPendingDebitAndStillRequiresReviewForSettledDebit() {
        val rows = listOf(
            ambiguous.first().copy(id = "pending", title = "Pix pendente", pending = true),
            ambiguous.last().copy(id = "settled", cents = -69_025, title = "Pix compensado"),
        )
        val f = forecast(rows = rows, today = LocalDate.of(2026, 4, 20))
        compose.setContent { ActuaTheme { CommitmentCard(f.commitments.first { it.key == rentKey }, f, true, actions) } }
        compose.onNodeWithText("Associar a um lançamento").performClick()
        text("Pix pendente").assertDoesNotExist()
        text("Pix compensado").performClick()
        text("690,25").assertExists()
        assertEquals(emptyList<String>(), events)
        compose.onNodeWithTag("forecastConfirmLink").performClick()
        assertEquals(listOf("link $rentKey settled"), events)
    }

    @Test fun calendarUndoesAPayment() {
        show("previsao-pago", dark = true) { ForecastCalendarScreen(forecast(rows = ambiguous.take(1), today = LocalDate.of(2026, 4, 20), links = mapOf(rentKey to "tx:a")), false, actions, {}) }
        compose.onNodeWithTag("forecastCalendar").performScrollToNode(hasTestTag("commitment_$rentKey"))
        text("Pago").assertExists()
        compose.onNodeWithText("Desfazer associação").performClick()
        assertEquals(listOf("link $rentKey null"), events)
    }

    @Test fun tappingAnEmptyDayStillShowsItsProjectedClosingBalance() {
        show("previsao-dia-sem-evento") { ForecastCalendarScreen(forecast(), false, actions, {}) }
        compose.onNodeWithTag("forecastDay_19").performClick()
        val list = compose.onNodeWithTag("forecastCalendar")
        list.performScrollToNode(hasText("Nenhum compromisso neste dia."))
        text("Saldo ao fim do dia:").assertExists()
        text("1.120,00").assertExists()
        assertEquals(emptyList<String>(), events)
    }

    @Test fun reviewFilterExplainsEmptyResultsWithoutDismissingOrChangingMoney() {
        show("previsao-filtro") { ForecastCalendarScreen(forecast(), false, actions, {}) }
        val list = compose.onNodeWithTag("forecastCalendar")
        list.performScrollToNode(hasTestTag("forecastFilter_REVIEW"))
        compose.onNodeWithTag("forecastFilter_REVIEW").performClick()
        list.performScrollToNode(hasText("Nenhum compromisso corresponde ao filtro.", substring = true))
        compose.onNodeWithTag("commitment_$rentKey").assertDoesNotExist()
        list.performScrollToNode(hasTestTag("forecastFilter_ALL"))
        compose.onNodeWithTag("forecastFilter_ALL").performClick()
        list.performScrollToNode(hasTestTag("commitment_$rentKey"))
        assertEquals(emptyList<String>(), events)
    }

    @Test fun missingRentAmountAtHomeShowsTheNamedScheduleNotAFalseDailyOrMonthlyAmount() {
        val today = LocalDate.of(2026, 4, 16)
        val rent = schedule("aluguel", "Aluguel", 20260420, -1).let { it.copy(item = it.item.copy(schedule = it.item.schedule.copy(amount = null))) }
        val forecast = requireNotNull(ForecastBuilder.build(ForecastSource(today, today.atStartOfDay(ZoneId.of("UTC")).toInstant(),
            listOf(ActualAccount("mp", "Conta", ActualAccountType.CHECKING, false, false, 0.0, 10_000)), emptyList(),
            listOf(rent), emptyList(), emptyList(), emptyList())))
        compose.setContent { ActuaTheme { Home(forecast) } }
        compose.onNodeWithTag("forecastSuspended").assertExists()
        compose.onNodeWithText("Aluguel: o valor do agendamento está indefinido.", substring = true).assertExists()
        compose.onNodeWithTag("forecastAmount").assertDoesNotExist()
        compose.onNodeWithText("livres", substring = true, ignoreCase = true).assertDoesNotExist()
    }

    @Test fun heldForecastDoesNotPublishAnApparentlyReliableRemainderOrDailyTable() {
        show("previsao-calculo-pendente") {
            ForecastCalculationScreen(forecast(rows = ambiguous, today = LocalDate.of(2026, 4, 20)), false, actions, {}, {})
        }
        val list = compose.onNodeWithTag("forecastCalculation")
        list.performScrollToNode(hasText("Aguardando conferência"))
        list.performScrollToNode(hasText("Os saldos diários aparecerão depois que você resolver as pendências."))
        compose.onNodeWithText("Com a entrada prevista").assertDoesNotExist()
    }

    @Test fun daylightSavingChangesTheWaitUntilLocalMidnight() {
        val zone = ZoneId.of("America/New_York")
        assertEquals(23 * 3_600_000L + 1_000, millisToNextDay(LocalDate.of(2026, 3, 8).atStartOfDay(zone)))
        assertEquals(25 * 3_600_000L + 1_000, millisToNextDay(LocalDate.of(2026, 11, 1).atStartOfDay(zone)))
    }

    @Test fun theNextDayIsCountedFromTheClock() {
        assertEquals(61_000L, millisToNextDay(ZonedDateTime.of(2026, 4, 16, 23, 59, 0, 0, ZoneId.of("America/Sao_Paulo"))))
    }

    @Test fun calculationMasksAmountsIncludingTheDailyTable() {
        BalanceVisibility.hidden = true
        show("previsao-calculo-oculto") { ForecastCalculationScreen(forecast(), false, actions, {}, {}) }
        assertEquals(0, compose.onAllNodesWithText("R$", substring = true).fetchSemanticsNodes().size)
        compose.onNodeWithTag("forecastCalculation").performScrollToNode(hasText("Com a entrada prevista"))
        assertEquals(0, compose.onAllNodesWithText("R$", substring = true).fetchSemanticsNodes().size)
    }

    @Test fun calendarMasksTheStatementAndBalance() {
        BalanceVisibility.hidden = true
        show("previsao-calendario-oculto", dark = true) {
            ForecastCalendarScreen(forecast(rows = ambiguous.take(1), today = LocalDate.of(2026, 4, 20), links = mapOf(rentKey to "tx:a")), false, actions, {})
        }
        compose.onNodeWithTag("forecastCalendar").performScrollToNode(hasTestTag("commitment_$rentKey"))
        // 0.9 masks statement/commitment names too: imported free text can contain amounts.
        // The generic linked-posting row is present, so absence is not a LazyColumn viewport accident.
        val statement = compose.onNodeWithText("Lançamento do extrato", substring = true, useUnmergedTree = true)
        fun assertMasked() {
            statement.assertExists()
            assertEquals(0, compose.onAllNodesWithText("Pix Ana", substring = true, useUnmergedTree = true).fetchSemanticsNodes().size)
            assertEquals(0, compose.onAllNodesWithText("R$", substring = true, useUnmergedTree = true).fetchSemanticsNodes().size)
        }
        assertMasked()
        compose.runOnIdle { BalanceVisibility.hidden = false }
        compose.onNodeWithText("Pix Ana", substring = true, useUnmergedTree = true).assertExists()
        compose.runOnIdle { BalanceVisibility.hidden = true }
        assertMasked()
        assertEquals(emptyList<String>(), events)
    }

    @Test fun hidingDecimalsNeverRoundsAnAllowanceUp() {
        assertEquals(formatAllowance(1_900L, true), formatAllowance(1_999L, true))
    }
}
