package com.azimulkabir.actua.ui.screenshots

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import com.azimulkabir.actua.data.bank.institution.BalanceConfidence
import com.azimulkabir.actua.data.bank.institution.BankAccountSnapshot
import com.azimulkabir.actua.data.bank.institution.BankBalance
import com.azimulkabir.actua.data.bank.institution.BankPanel
import com.azimulkabir.actua.data.bank.institution.BankPanels
import com.azimulkabir.actua.data.bank.institution.BankResource
import com.azimulkabir.actua.data.bank.institution.CardBill
import com.azimulkabir.actua.data.bank.institution.CardFigures
import com.azimulkabir.actua.data.bank.institution.ConnectionReport
import com.azimulkabir.actua.data.bank.institution.DataState
import com.azimulkabir.actua.data.bank.institution.DiagnosticsReport
import com.azimulkabir.actua.data.bank.institution.FieldPresence
import com.azimulkabir.actua.data.bank.institution.Institutions
import com.azimulkabir.actua.data.bank.institution.InvestedRelation
import com.azimulkabir.actua.data.bank.institution.PanelAccount
import com.azimulkabir.actua.data.bank.institution.PanelInput
import com.azimulkabir.actua.data.bank.institution.PotRate
import com.azimulkabir.actua.data.bank.institution.PotSettings
import com.azimulkabir.actua.data.bank.institution.ReservedPot
import com.azimulkabir.actua.data.bank.institution.ResourceReport
import com.azimulkabir.actua.data.bank.institution.SnapshotKind
import com.azimulkabir.actua.data.bank.institution.SyncRun
import com.azimulkabir.actua.data.bank.institution.SyncRunAccount
import com.azimulkabir.actua.data.bank.institution.SyncTrigger
import com.azimulkabir.actua.data.budget.model.ActualTransaction
import com.azimulkabir.actua.ui.bankpanel.BankDiagnosticsScreen
import com.azimulkabir.actua.ui.bankpanel.BankPanelActions
import com.azimulkabir.actua.ui.bankpanel.BankPanelScreen
import com.azimulkabir.actua.ui.bankpanel.DiagnosticsDivergence
import com.azimulkabir.actua.ui.bankpanel.DiagnosticsState
import com.azimulkabir.actua.ui.bankpanel.PanelPotRules
import com.azimulkabir.actua.ui.bankpanel.PanelTab
import com.azimulkabir.actua.ui.components.BalanceVisibility
import com.azimulkabir.actua.ui.components.CurrencyDisplay
import com.azimulkabir.actua.ui.components.NumberDisplay
import com.azimulkabir.actua.ui.theme.ActuaTheme
import com.azimulkabir.actua.data.bank.institution.HomeBank
import com.azimulkabir.actua.data.bank.institution.PotObservation
import com.azimulkabir.actua.data.bank.institution.PotRecord
import com.azimulkabir.actua.data.bank.institution.PotSort
import com.azimulkabir.actua.data.bank.institution.PotSource
import com.azimulkabir.actua.data.bank.institution.PotsOverview
import com.azimulkabir.actua.data.bank.institution.ReservedRelation
import com.azimulkabir.actua.data.bank.institution.SyntheticMercadoPago
import com.azimulkabir.actua.ui.bankpanel.PixContactsScreen
import com.azimulkabir.actua.ui.bankpanel.PotDetailScreen
import com.azimulkabir.actua.ui.cofrinhos.CofrinhosScreen
import com.azimulkabir.actua.ui.cofrinhos.CofrinhosScreenModel
import com.azimulkabir.actua.ui.home.CommitmentsSection
import com.azimulkabir.actua.ui.home.MyCofrinhosSection
import com.azimulkabir.actua.ui.home.NetWorthSection
import com.github.takahirom.roborazzi.captureRoboImage
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Instant
import java.time.LocalDate

/** The bank panel and the diagnostics with synthetic data, light and dark, tall enough to show each tab. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "pt-rBR-w411dp-h1700dp-xhdpi")
class BankPanelScreenshots {
    @get:Rule val compose = createComposeRule()

    @Before fun reais() { CurrencyDisplay.code = "BRL"; CurrencyDisplay.spaceBetweenAmountAndSymbol = true; NumberDisplay.format = "1.234,56" }

    @After fun defaults() {
        BalanceVisibility.hidden = false
        CurrencyDisplay.code = "USD"; CurrencyDisplay.spaceBetweenAmountAndSymbol = false; NumberDisplay.format = "System default"
    }

    private val now = Instant.parse("2026-12-20T15:00:00Z")
    private val today = LocalDate.of(2026, 12, 20)
    private var next = 0

    private fun tx(account: String, date: Int, cents: Long, text: String, vararg raw: Pair<String, Any?>, transfer: String? = null, partner: String? = null,
        category: String? = null, id: String = "t${next++}", financialId: String = "f-$id") = ActualTransaction(
        id = id, accountId = account, date = date, amountCents = cents, payeeId = null, payeeName = text, categoryId = null, categoryName = category, notes = null, cleared = raw.none { it.second == "PENDING" },
        reconciled = false, transferId = transfer, isParent = false, parentId = null, tombstone = false, sortOrder = -next.toDouble(), importedPayee = null, scheduleId = null,
        transferAccountId = partner, financialId = financialId, rawSyncedData = JSONObject(raw.toMap() + ("description" to text)).toString(),
    )

    private fun installment(number: Int, date: Int, status: String) = tx("cartao", date, -10_000, "ELETRO CENTRO", "creditCardMetadata.installmentNumber" to number,
        "creditCardMetadata.totalInstallments" to 12, "status" to status)

    private fun snapshot(kind: SnapshotKind) = BankAccountSnapshot(kind, now.toEpochMilli(), now.minusSeconds(7_200).toEpochMilli(), institutionId = "mercado-pago",
        connectorName = "Mercado Pago", itemStatus = "UPDATED", consentExpiresAt = Instant.parse("2027-10-01T12:00:00Z").toEpochMilli())

    private val panel: BankPanel = BankPanels.build(PanelInput(
        institution = Institutions.MERCADO_PAGO, openedAccountId = "conta",
        accounts = listOf(
            PanelAccount("conta", "Mercado Pago", SnapshotKind.BANK, 182_640, 182_640, 152_345,
                snapshot(SnapshotKind.BANK).copy(balance = BankBalance(152_345, 30_295, 152_345, BalanceConfidence.ESTIMATED))),
            PanelAccount("viagem", "Cofrinho Viagem", SnapshotKind.INVESTMENT, 251_187, 251_187, 251_187,
                snapshot(SnapshotKind.INVESTMENT).copy(pots = listOf(ReservedPot("i1", "Viagem", 251_187, PotRate("CDI", 115.0, null))))),
            PanelAccount("cartao", "Cartão Mercado Pago", SnapshotKind.CARD, -48_990, -48_990, -48_990, snapshot(SnapshotKind.CARD).copy(
                card = CardFigures(500_000, 361_010, 138_990, null, null, null, "VISA", null, null), billsState = DataState.AVAILABLE,
                bills = listOf(CardBill("b1", 20261110, 20261103, 41_200, 6_180, 38_000, 0), CardBill("b2", 20261210, 20261203, 52_310, 7_846, 41_200, 0)))),
        ),
        transactions = listOf(
            tx("conta", 20261219, -1_850, "Padaria Pão Quente", "operationType" to "PIX", "description" to "Pagamento com QR", category = "Alimentação"),
            tx("conta", 20261218, 45_000, "Pix recebido", "operationType" to "PIX", "paymentData.payer.name" to "Cliente Exemplo", "paymentData.payer.documentNumber.value" to "52998224725"),
            tx("conta", 20261217, 214, "Rendimentos", "operationType" to "RENDIMENTO_APLIC_FINANCEIRA"),
            tx("conta", 20261215, -20_000, "Dinheiro reservado Cofrinho Viagem", transfer = "in", partner = "viagem", id = "out"),
            tx("conta", 20261212, -5_000, "Reserva Cofrinho Notebook"), tx("conta", 20261211, -2_500, "Cofrinho presente"),
            tx("conta", 20261210, -41_200, "Pagamento de fatura do cartão"), tx("conta", 20261118, 198, "Rendimentos", "operationType" to "RENDIMENTO_APLIC_FINANCEIRA"),
            tx("conta", 20261018, 176, "Rendimentos", "operationType" to "RENDIMENTO_APLIC_FINANCEIRA"),
            tx("viagem", 20261215, 20_000, "Aplicação", transfer = "out", partner = "conta", id = "in"), tx("viagem", 20261005, 230_000, "Aplicação"),
            tx("viagem", 20261130, 612, "Rendimento", "type" to "INTEREST"), tx("viagem", 20261219, 575, "Rendimento", financialId = "groschen-yield-20261219"),
            installment(1, 20261010, "POSTED"), installment(2, 20261110, "POSTED"), installment(3, 20261210, "PENDING"),
            tx("cartao", 20261209, -18_990, "MERCADOLIVRE*VENDEDOR", "status" to "PENDING"), tx("cartao", 20261211, 6_000, "Estorno MERCADOLIVRE"),
            tx("cartao", 20261111, 41_200, "Pagamento recebido", "operationType" to "PAGAMENTO_FATURA"),
        ),
        potSettings = listOf(
            PotSettings("investment:viagem", name = "Viagem", icon = "travel", color = 1, goalCents = 500_000),
            PotSettings("local:nb", name = "Notebook", icon = "school", color = 2, goalCents = 400_000, accountId = "conta", openingCents = 60_000, remembered = listOf("reserva cofrinho notebook")),
            PotSettings("local:em", name = "Emergência", icon = "emergency", color = 0, accountId = "conta", openingCents = 100_000),
        ),
        potRules = emptyMap(), defaultWords = listOf("cofrinho", "reserva"), potAnswers = emptyMap(), refundAnswers = emptyMap(),
        history = listOf(SyncRun(now.toEpochMilli(), SyncTrigger.MANUAL, listOf(SyncRunAccount("conta", 3, 1, 2, null, true)))),
        investedChoice = null, now = now, today = today,
    ))

    private val report = DiagnosticsReport(now, listOf(ConnectionReport(
        "Mercado Pago", 606, "mercado-pago", DataState.AVAILABLE, "UPDATED", "SUCCESS", now.minusSeconds(7_200), now.plusSeconds(80_000), Instant.parse("2027-10-01T12:00:00Z"), emptyList(),
        listOf(
            ResourceReport(BankResource.ACCOUNTS, DataState.AVAILABLE, 1), ResourceReport(BankResource.INVESTED_BALANCE, DataState.AWAITING_VALIDATION, 1),
            ResourceReport(BankResource.RESERVED_BALANCES, DataState.NOT_REPORTED), ResourceReport(BankResource.TRANSACTIONS, DataState.AVAILABLE, 84, fields = listOf(FieldPresence("merchant", null, 0, 84))),
            ResourceReport(BankResource.CARDS, DataState.AVAILABLE, 1), ResourceReport(BankResource.BILLS, DataState.AVAILABLE, 2),
            ResourceReport(BankResource.INVESTMENTS, DataState.ERROR, httpStatus = 500), ResourceReport(BankResource.INVESTMENT_MOVEMENTS, DataState.ERROR),
            ResourceReport(BankResource.LOANS, DataState.EMPTY, 0), ResourceReport(BankResource.CONSENTS, DataState.AVAILABLE, 1),
        ), mapOf("PIX" to 40), listOf("INVESTED_BELOW_AVAILABLE"),
    )))

    @Composable private fun Panel(tab: PanelTab, actions: BankPanelActions = BankPanelActions()) = BankPanelScreen(
        panel = panel, rules = PanelPotRules(defaultWords = listOf("cofrinho", "reserva")), progress = null, refreshing = false, hideDecimals = false,
        actions = actions, today = today, initialTab = tab)

    @Composable private fun Diagnostico() = BankDiagnosticsScreen(
        DiagnosticsState(configured = true, report = report, history = panel.history, accountNames = mapOf("conta" to "Mercado Pago"),
            divergences = listOf(DiagnosticsDivergence("Mercado Pago", -30_295))),
        hideDecimals = false, onRun = {}, onExport = {}, onIntervalChange = {}, onBack = {})

    private fun show(dark: Boolean = false, fontScale: Float = 1f, content: @Composable () -> Unit) = compose.setContent {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
            ActuaTheme(appearance = if (dark) "Dark" else "Light") { Surface(color = MaterialTheme.colorScheme.background) { Box(Modifier.fillMaxSize()) { content() } } }
        }
    }

    private fun capture(name: String, dark: Boolean, fontScale: Float = 1f, content: @Composable () -> Unit) {
        show(dark, fontScale, content)
        val suffix = (if (dark) "escuro" else "claro") + (if (fontScale != 1f) "-fonte130" else "")
        compose.onRoot().captureRoboImage(File(System.getProperty("groschen.captures.dir") ?: "build/captures", "$name-$suffix.png").path)
    }

    @Test fun visaoGeralClaro() = capture("mp-visao-geral", false) { Panel(PanelTab.OVERVIEW) }
    @Test fun visaoGeralEscuro() = capture("mp-visao-geral", true) { Panel(PanelTab.OVERVIEW) }
    @Test fun visaoGeralFonteGrande() = capture("mp-visao-geral", false, 1.3f) { Panel(PanelTab.OVERVIEW) }
    @Test fun extratoClaro() = capture("mp-extrato", false) { Panel(PanelTab.STATEMENT) }
    @Test fun extratoEscuro() = capture("mp-extrato", true) { Panel(PanelTab.STATEMENT) }
    @Test fun cofrinhosClaro() = capture("mp-cofrinhos", false) { Panel(PanelTab.POTS) }
    @Test fun cofrinhosEscuro() = capture("mp-cofrinhos", true) { Panel(PanelTab.POTS) }
    @Test fun cartaoClaro() = capture("mp-cartao", false) { Panel(PanelTab.CREDIT) }
    @Test fun cartaoEscuro() = capture("mp-cartao", true) { Panel(PanelTab.CREDIT) }
    @Test fun diagnosticoClaro() = capture("diagnostico", false) { Diagnostico() }
    @Test fun diagnosticoEscuro() = capture("diagnostico", true) { Diagnostico() }

    /** The adjustment is written only after the user confirms its exact value. */
    @Test fun adjustmentNeedsConfirmation() {
        val adjusted = mutableListOf<Pair<String, Long>>()
        show { Panel(PanelTab.OVERVIEW, BankPanelActions(onAdjust = { id, cents -> adjusted += id to cents })) }
        compose.onNodeWithText("Por que pode ser diferente?").performClick()
        compose.onNodeWithText("Até a versão 0.3.0", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Criar ajuste").performClick()
        assertEquals(emptyList<Pair<String, Long>>(), adjusted)
        compose.onAllNodesWithText("Criar ajuste").let { it[it.fetchSemanticsNodes().size - 1] }.performClick()
        assertEquals(listOf("conta" to -30_295L), adjusted)
    }

    @Test fun balanceQuestionOffersTheTotals() {
        var choice: InvestedRelation? = null
        show { Panel(PanelTab.OVERVIEW, BankPanelActions(onInvestedChoice = { _, relation -> choice = relation })) }
        compose.onNodeWithText("Confirmar o saldo").performClick()
        compose.onAllNodesWithText("1.826,40", substring = true).let { it[it.fetchSemanticsNodes().size - 1] }.performClick()
        assertEquals(InvestedRelation.SEPARATE, choice)
    }

    @Test fun statementFiltersAndOpensTheMovement() {
        show { Panel(PanelTab.STATEMENT) }
        compose.onNodeWithText("Pix").performClick()
        compose.onNodeWithText("Movimentações: 2").assertIsDisplayed()
        // The first one is the list of people on Pix; the row comes after it.
        compose.onAllNodesWithText("Cliente Exemplo")[1].performClick()
        compose.onNodeWithText("***.982.247-**").assertIsDisplayed()
        compose.onNodeWithText("Tipo informado pelo banco.").assertIsDisplayed()
    }

    @Test fun amountsAreShownInReais() {
        show { Panel(PanelTab.OVERVIEW) }
        assertTrue(compose.onAllNodesWithText("1.523,45", substring = true).fetchSemanticsNodes().isNotEmpty())
    }

    @Test fun hiddenAmountsStayHidden() {
        BalanceVisibility.hidden = true
        PanelTab.entries.let { tabs ->
            val tab = mutableStateOf(tabs.first())
            show { key(tab.value) { Panel(tab.value) } }
            tabs.forEach { next ->
                tab.value = next
                compose.waitForIdle()
                assertEquals(next.name, 0, compose.onAllNodesWithText("R$", substring = true).fetchSemanticsNodes().size)
            }
        }
    }

    // The account described by a real 0.4.0 diagnostics file, with invented figures: five reserved balances, five contracts.
    private val bankDay = SyntheticMercadoPago.TODAY

    private fun observation(day: LocalDate, cents: Long) = day.atTime(12, 0).toInstant(java.time.ZoneOffset.UTC).toEpochMilli().let { PotObservation(it, it, cents, "BRL", PotSource.RESERVED) }

    private fun real(relation: ReservedRelation? = null): BankPanel {
        val pots = com.azimulkabir.actua.data.bank.pluggy.PluggySnapshots.reserved(SyntheticMercadoPago.NAMES.indices.map { SyntheticMercadoPago.reserve(it) })
        val account = PanelAccount("conta", "Mercado Pago", SnapshotKind.BANK, 100_000, 100_000, 100_000, snapshot(SnapshotKind.BANK).copy(
            balance = BankBalance(100_000, 100_000, 100_000, BalanceConfidence.CONFIRMED), pots = pots, hasReserved = true, consentExpiresAt = null,
            loans = SyntheticMercadoPago.loans().map { com.azimulkabir.actua.data.bank.pluggy.PluggySnapshots.loan(it)!! }, loansState = DataState.AVAILABLE, cardsAuthorized = false))
        fun key(n: Int) = "reserved:conta:" + SyntheticMercadoPago.uuid(n)
        next = 0
        fun pix(day: Int, cents: Long, name: String, n: Int, category: String? = null) = tx("conta", day, cents, "PIX $name", "operationType" to "PIX",
            (if (cents > 0) "paymentData.payer.name" else "paymentData.receiver.name") to name,
            (if (cents > 0) "paymentData.payer.documentNumber.value" else "paymentData.receiver.documentNumber.value") to "%011d".format(90000000000 + n), category = category)
        val rows = listOf(
            pix(20261218, -120_000, "Aluguel exemplo", 1, "Moradia"), pix(20261117, -120_000, "Aluguel exemplo", 1, "Moradia"), pix(20261018, -118_000, "Aluguel exemplo", 1),
            pix(20261216, 35_000, "Pessoa Igual", 2), pix(20261212, -4_500, "Pessoa Igual", 3), tx("conta", 20261209, -2_000, "PIX sem dados", "operationType" to "PIX"),
            tx("conta", 20261215, 25_000, "Resgate", "operationType" to "RESGATE_APLIC_FINANCEIRA", id = "resgate"),
            tx("conta", 20261205, -50_000, "Reserva exemplo", "operationType" to "TRANSFERENCIA_SALDO_RESERVADO", id = "aplicacao"),
            tx("conta", 20261110, -11_000, "Parcela Mercado Credito", "operationType" to "OPERACAO_CREDITO"),
        )
        val days = (0..5).map { bankDay.minusDays(60L - it * 10) }
        val history = mapOf(
            key(0) to listOf(300_000L, 330_120, 330_260, 375_400, 425_600, 425_000).mapIndexed { n, cents -> observation(days[n], cents) },
            key(1) to listOf(observation(days[0], 200_000), observation(bankDay.minusDays(7), 225_000), observation(bankDay.minusDays(4), 200_050)),
            key(3) to listOf(observation(days[2], 75_125)), key(4) to listOf(observation(days[3], 10_000)),
        )
        return BankPanels.build(PanelInput(
            Institutions.MERCADO_PAGO, listOf(account), "conta", rows,
            listOf(PotSettings(key(0), icon = "emergency", goalCents = 1_000_000), PotSettings(key(1), icon = "travel", color = 1, goalCents = 300_000), PotSettings(key(2), icon = "car", color = 2)),
            emptyMap(), listOf("cofrinho"), mapOf("aplicacao" to key(0)), emptyMap(), emptyList(), null, now, bankDay, listOfNotNull(relation?.let { "conta" to it }).toMap(),
            SyntheticMercadoPago.NAMES.withIndex().associate { (n, name) -> key(n) to PotRecord(name, days[0]) }, history,
        ))
    }

    @Composable private fun Real(tab: PanelTab, actions: BankPanelActions = BankPanelActions(), relation: ReservedRelation? = null) = BankPanelScreen(
        panel = real(relation), rules = PanelPotRules(defaultWords = listOf("cofrinho")), progress = null, refreshing = false, hideDecimals = false, actions = actions, today = bankDay, initialTab = tab)

    @Composable private fun Detalhe() = PotDetailScreen(real().pots.first(), emptyList(), bankDay, false, BankPanelActions(), {})

    @Composable private fun Consolidada(onSort: (PotSort) -> Unit = {}) = CofrinhosScreen(
        model = CofrinhosScreenModel(emptyList(), emptyList()), rendendo = emptyList(), keywords = listOf("cofrinho"), month = java.time.YearMonth.of(2026, 12), hideDecimals = false,
        onMonthChange = {}, onOpenAccount = {}, onSaveKeywords = {}, onBack = {}, overview = PotsOverview(listOf(real()), bankDay), onSort = onSort)

    @Composable private fun Pix() = PixContactsScreen(real().pix, bankDay, false, BankPanelActions(), {}, {})

    @Composable private fun InicioBanco(relation: ReservedRelation?) = androidx.compose.foundation.layout.Column {
        val bank = HomeBank.of(listOf(real(relation).let { panel -> panel.copy(loans = panel.loans.take(4)) }), listOf(HomeBank.Ledger("conta", 100_000, card = false, debt = false)), bankDay)!!
        NetWorthSection(bank, false, { _, _ -> }) {}
        MyCofrinhosSection(bank, false) {}
        CommitmentsSection(bank, false) {}
    }

    /** The whole Home of someone with a linked bank: what the user really opens every day. */
    @Composable private fun InicioCompleto(relation: ReservedRelation?) {
        val zone = java.time.ZoneId.of("UTC")
        fun schedule(id: String, name: String, date: Int, cents: Long) = com.azimulkabir.actua.data.schedules.DayDate.fromYyyymmdd(date)!!.let { day ->
            com.azimulkabir.actua.data.forecast.ForecastSchedule(com.azimulkabir.actua.data.schedules.ScheduleListItem(com.azimulkabir.actua.data.schedules.ActualScheduleSummary(id, name, null, day, null, null, "conta", null,
                com.azimulkabir.actua.data.schedules.ScheduledAmount.Fixed(cents), com.azimulkabir.actua.data.schedules.ScheduleAmountOp.EXACT, "is", com.azimulkabir.actua.data.schedules.ScheduleDateCondition.Fixed(day),
                false, false, null, null, false, null, null, null), com.azimulkabir.actua.data.schedules.ScheduleStatus.UPCOMING, "conta", null))
        }
        val forecast = com.azimulkabir.actua.data.forecast.ForecastBuilder.build(com.azimulkabir.actua.data.forecast.ForecastSource(
            bankDay, bankDay.atStartOfDay(zone).toInstant(), listOf(com.azimulkabir.actua.data.budget.model.ActualAccount("conta", "Conta", com.azimulkabir.actua.data.budget.model.ActualAccountType.CHECKING, false, false, 0.0, 184_210)),
            emptyList(), listOf(schedule("luz", "Conta de luz", 20261227, -18_740)), emptyList(), emptyList(), emptyList(), 20_000, emptyMap(), emptyMap()))
        val accounts = listOf(
            com.azimulkabir.actua.model.Account(name = "Mercado Pago", balance = 1_842, type = "checking", balanceCents = 184_210, id = "conta"),
            com.azimulkabir.actua.model.Account(name = "Carteira", balance = 120, type = "other", balanceCents = 12_000, id = "carteira"),
        )
        val bank = HomeBank.of(listOf(real(relation).let { panel -> panel.copy(loans = panel.loans.take(4)) }), listOf(HomeBank.Ledger("conta", 184_210, card = false, debt = false)), bankDay)!!
        com.azimulkabir.actua.ui.home.HomeScreen(
            projection = com.azimulkabir.actua.ui.home.HomeDashboardProjection.empty().copy(groschen = com.azimulkabir.actua.ui.home.GroschenHomeFigures(
                overallBalanceCents = 196_210, accounts = accounts,
                money = com.azimulkabir.actua.data.finance.MoneySummary(mapOf(
                    com.azimulkabir.actua.data.finance.MoneyNature.INCOME to com.azimulkabir.actua.data.finance.MoneyFlow(450_000, 0, 1),
                    com.azimulkabir.actua.data.finance.MoneyNature.EXPENSE to com.azimulkabir.actua.data.finance.MoneyFlow(0, 252_823, 9),
                    com.azimulkabir.actua.data.finance.MoneyNature.PENDING to com.azimulkabir.actua.data.finance.MoneyFlow(20_000, 35_000, 4))),
                cards = emptyList(), limits = listOf(com.azimulkabir.actua.ui.home.LimitUsage("a", "Alimentação", 41_850, 60_000)),
            )),
            sections = com.azimulkabir.actua.data.home.HomeLayout.default(tracking = true).visibleSections, bank = bank, forecast = forecast,
        )
    }

    @Test fun inicioCompletoClaro() = capture("inicio-completo", false) { InicioCompleto(ReservedRelation.ADDITIONAL) }
    @Test fun inicioCompletoEscuro() = capture("inicio-completo", true) { InicioCompleto(null) }
    @Test fun inicioCompletoFonteGrande() = capture("inicio-completo", false, 1.3f) { InicioCompleto(ReservedRelation.ADDITIONAL) }

    @Test fun reservasVisaoClaro() = capture("mp-reservas-visao-geral", false) { Real(PanelTab.OVERVIEW) }
    @Test fun reservasVisaoEscuro() = capture("mp-reservas-visao-geral", true) { Real(PanelTab.OVERVIEW) }
    @Test fun reservasClaro() = capture("mp-reservas-cofrinhos", false) { Real(PanelTab.POTS) }
    @Test fun reservasEscuro() = capture("mp-reservas-cofrinhos", true) { Real(PanelTab.POTS) }
    @Test fun detalheClaro() = capture("cofrinho-detalhe", false) { Detalhe() }
    @Test fun detalheEscuro() = capture("cofrinho-detalhe", true) { Detalhe() }
    @Test fun detalheFonteGrande() = capture("cofrinho-detalhe", false, 1.3f) { Detalhe() }
    @Test fun consolidadaClaro() = capture("cofrinhos-consolidado", false) { Consolidada() }
    @Test fun consolidadaEscuro() = capture("cofrinhos-consolidado", true) { Consolidada() }
    @Test fun creditoClaro() = capture("mp-credito", false) { Real(PanelTab.CREDIT) }
    @Test fun creditoEscuro() = capture("mp-credito", true) { Real(PanelTab.CREDIT) }
    @Test fun pixClaro() = capture("mp-pix", false) { Pix() }
    @Test fun pixEscuro() = capture("mp-pix", true) { Pix() }
    @Test fun inicioBancoClaro() = capture("inicio-patrimonio", false) { InicioBanco(ReservedRelation.ADDITIONAL) }
    @Test fun inicioBancoEscuro() = capture("inicio-patrimonio", true) { InicioBanco(null) }

    /** Nothing about the total is written until the user picks a reading, and the impossible one cannot be picked. */
    @Test fun worthIsConfirmedByTheUser() {
        val choices = mutableListOf<ReservedRelation?>()
        show { Real(PanelTab.OVERVIEW, BankPanelActions(onReservedChoice = { _, relation -> choices += relation })) }
        // No total is shown, only that there is something to check.
        compose.onNodeWithText("Patrimônio calculado").assertDoesNotExist()
        compose.onNodeWithText("Conferir o patrimônio").performClick()
        compose.onNodeWithText("Já estão incluídos no saldo", substring = true).performClick()
        compose.onNodeWithText("Somam", substring = true, useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("São adicionais ao saldo", substring = true).performClick()
        compose.onNodeWithText("Salvar").performClick()
        assertEquals(listOf<ReservedRelation?>(ReservedRelation.ADDITIONAL), choices)
    }

    @Test fun suggestionWaitsForTheUser() {
        val answers = mutableListOf<Map<String, String?>>()
        show { Real(PanelTab.POTS, BankPanelActions(onAssignRows = { answers += it })) }
        compose.onNodeWithText("1 de 1 selecionadas").performClick()
        compose.onNodeWithText("O saldo de Viagem exemplo mudou neste valor", substring = true).assertIsDisplayed()
        compose.onNodeWithTag("reviewSuggestions").performClick()
        // The preview alone writes nothing.
        assertTrue(answers.isEmpty())
        compose.onNodeWithTag("acceptSuggestions").performClick()
        compose.onNodeWithText("Desfazer").performClick()
        val key = "reserved:conta:" + SyntheticMercadoPago.uuid(1)
        assertEquals(listOf(mapOf("resgate" to key), mapOf("resgate" to null)), answers)
    }

    @Test fun homeConfirmsTheRelationWithoutLeaving() {
        val answers = mutableListOf<Pair<String, ReservedRelation>>()
        val bank = HomeBank.of(listOf(real(null).copy(loans = emptyList())), listOf(HomeBank.Ledger("conta", 100_000, card = false, debt = false)), bankDay)!!
        show { NetWorthSection(bank, false, { id, relation -> answers += id to relation }) {} }
        compose.onNodeWithText("Confirmar saldos").performClick()
        compose.onNodeWithText("São adicionais ao saldo", useUnmergedTree = true).performClick()
        assertEquals(listOf("conta" to ReservedRelation.ADDITIONAL), answers)
    }

    @Test fun cofrinhoOpensItsOwnScreen() {
        show { Real(PanelTab.POTS) }
        compose.onNodeWithText("Reserva de teste").performClick()
        compose.onNodeWithText("Evolução do saldo").assertIsDisplayed()
        compose.onNodeWithText("Acompanhado desde", substring = true).assertIsDisplayed()
    }

    @Test fun everyNewScreenHidesAmounts() {
        BalanceVisibility.hidden = true
        val screens = listOf<Pair<String, @Composable () -> Unit>>("detail" to { Detalhe() }, "all" to { Consolidada() }, "pix" to { Pix() }, "home" to { InicioBanco(ReservedRelation.ADDITIONAL) },
            "overview" to { Real(PanelTab.OVERVIEW) }, "pots" to { Real(PanelTab.POTS) }, "loans" to { Real(PanelTab.CREDIT) })
        val shown = mutableStateOf(0)
        show { key(shown.value) { screens[shown.value].second() } }
        screens.indices.forEach { index ->
            shown.value = index
            compose.waitForIdle()
            assertEquals(screens[index].first, 0, compose.onAllNodesWithText("R$", substring = true).fetchSemanticsNodes().size)
        }
    }
}
