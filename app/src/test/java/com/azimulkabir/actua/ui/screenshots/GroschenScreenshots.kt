package com.azimulkabir.actua.ui.screenshots

import com.azimulkabir.actua.data.finance.MoneyFlow
import com.azimulkabir.actua.data.finance.MoneyNature
import com.azimulkabir.actua.data.finance.MoneySummary
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.azimulkabir.actua.model.Account
import com.azimulkabir.actua.model.Transaction
import com.azimulkabir.actua.ui.accounts.AccountsScreen
import com.azimulkabir.actua.data.bank.pluggy.PluggyProfileSlot
import com.azimulkabir.actua.ui.banksync.DevicePluggyUiState
import com.azimulkabir.actua.ui.banksync.BankSyncScreen
import com.azimulkabir.actua.ui.banksync.DiscoveryState
import com.azimulkabir.actua.ui.home.CofrinhosSummary
import com.azimulkabir.actua.ui.home.GroschenHomeFigures
import com.azimulkabir.actua.ui.home.HomeDashboardProjection
import com.azimulkabir.actua.ui.home.HomeScreen
import com.azimulkabir.actua.ui.theme.ActuaTheme
import com.azimulkabir.actua.ui.transactions.TransactionsScreen
import com.azimulkabir.actua.data.bank.BankCategoriesState
import com.azimulkabir.actua.data.bank.BankCategory
import com.azimulkabir.actua.data.bank.BankCategoryRow
import com.azimulkabir.actua.data.bank.InvestedBalance
import com.azimulkabir.actua.ui.cofrinhos.CofrinhosScreen
import com.azimulkabir.actua.ui.cofrinhos.RendendoLine
import com.azimulkabir.actua.ui.cofrinhos.cofrinhosScreenModel
import com.azimulkabir.actua.ui.settings.BankCategoriesScreen
import java.time.YearMonth
import com.github.takahirom.roborazzi.captureRoboImage
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.text.TextLayoutResult
import com.azimulkabir.actua.data.home.HomeLayout
import com.azimulkabir.actua.ui.components.formatMoneyCents
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.unit.dp
import org.junit.After
import org.junit.Before
import org.junit.Rule
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.azimulkabir.actua.data.bank.AssistantCategory
import com.azimulkabir.actua.data.bank.AssistantRow
import com.azimulkabir.actua.data.bank.CategoryReview
import com.azimulkabir.actua.data.bank.ProposalGroup
import com.azimulkabir.actua.data.bank.ProposalSource
import com.azimulkabir.actua.data.bank.institution.OperationKind
import com.azimulkabir.actua.data.preferences.BudgetDisplayFormats
import com.azimulkabir.actua.data.preferences.EffectiveDisplayFormats
import com.azimulkabir.actua.model.BudgetCategory
import com.azimulkabir.actua.model.BudgetGroup
import com.azimulkabir.actua.model.BudgetOverview
import com.azimulkabir.actua.ui.budget.BudgetScreen
import com.azimulkabir.actua.ui.categories.CategoryReviewScreen
import com.azimulkabir.actua.ui.components.BalanceVisibility
import com.azimulkabir.actua.ui.components.applyDisplayFormats
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * The main screens with synthetic data, light and dark, for design review. They always render;
 * with `-Pcapturas` the PNGs are written to docs/superpowers/captures/0.4.2.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "pt-rBR-w411dp-h891dp-xxhdpi")
class GroschenScreenshots {
    @get:Rule val compose = createComposeRule()

    private val mercadoPago = Account(
        name = "Mercado Pago", balance = 0, type = "Checking", id = "mp", balanceCents = 84_210, clearedCents = 84_210,
        bankSyncSource = "pluggyai", bankSyncStatus = "ok", lastSyncedBalanceCents = 236_555,
    )
    private val carteira = Account(name = "Carteira", balance = 0, type = "Other", id = "cash", balanceCents = 12_000)
    private val cofrinho = Account(
        name = "Cofrinho Viagem", balance = 0, type = "Savings", id = "cofre", balanceCents = 152_345, clearedCents = 152_345, offBudget = true,
        bankSyncSource = "pluggyai", isCofrinho = true, lastSyncedBalanceCents = 152_345,
    )
    private val cartao = Account(name = "Cartão Mercado Pago", balance = 0, type = "Credit", id = "card", balanceCents = -48_990)
    private val accounts = listOf(mercadoPago, carteira, cofrinho, cartao)

    private fun tx(id: String, date: String, payee: String, category: String, cents: Long, account: Account = mercadoPago) =
        Transaction(
            id = id, date = date, payee = payee, category = category, account = account.name, amount = 0,
            cleared = true, amountCents = cents, accountId = account.id,
        )

    private val transactions = listOf(
        tx("1", "2026-12-17", "Padaria Pão Quente", "Alimentação", -1_850),
        tx("2", "2026-12-16", "Salário", "Renda", 450_000),
        tx("3", "2026-12-15", "Uber", "Transporte", -2_390),
        tx("4", "2026-12-14", "Supermercado Dia", "Mercado", -18_734),
        tx("5", "2026-12-12", "Conta de luz", "Moradia", -21_260),
        tx("6", "2026-12-10", "Farmácia", "Saúde", -4_599),
        tx("7", "2026-12-08", "Aplicação", "", 20_000, cofrinho),
        tx("8", "2026-12-05", "Streaming", "Lazer", -3_990),
    )

    private val home = HomeDashboardProjection.empty().copy(
        recentTransactions = transactions,
        monthTransactions = transactions,
        groschen = GroschenHomeFigures(
            overallBalanceCents = accounts.filter { it.id != "card" }.sumOf { it.balanceCents },
            accounts = listOf(mercadoPago, carteira, cofrinho),
            money = MoneySummary(mapOf(MoneyNature.INCOME to MoneyFlow(450_000, 0, 1), MoneyNature.EXPENSE to MoneyFlow(0, 52_823, 1), MoneyNature.PENDING to MoneyFlow(20_000, 35_000, 4))),
            cards = emptyList(),
            limits = emptyList(),
            cofrinhos = CofrinhosSummary(totalCents = 152_345, inCents = 20_000, outCents = 0, yieldCents = 1_187),
        ),
    )

    @Before fun brazilianFormats() {
        val formats = BudgetDisplayFormats.from(emptyMap(), brazilian = true)
        applyDisplayFormats(EffectiveDisplayFormats(formats.currencyCode, true, formats.symbolAfterAmount, formats.spaceBetweenAmountAndSymbol,
            formats.dateFormat, formats.numberFormat, hideDecimals = false, hideBalances = false))
    }

    @After fun originalFormats() {
        applyDisplayFormats(EffectiveDisplayFormats("USD", true, false, false, "System default", "System default", hideDecimals = false, hideBalances = false))
        BalanceVisibility.hidden = false
    }

    private fun limit(id: String, name: String, limitCents: Long, spentCents: Long, income: Boolean = false) =
        BudgetCategory(name, 0, 0, id = id, spentCents = spentCents, actualAssignedCents = limitCents, isIncome = income)

    private val budgetGroups = listOf(
        BudgetGroup("Despesas do dia a dia", listOf(
            limit("casa", "Moradia", 150_000, 121_260), limit("mercado", "Mercado", 80_000, 48_734), limit("comida", "Alimentação", 30_000, 41_850),
            limit("transporte", "Transporte", 0, 12_390), limit("saude", "Saúde", 0, 4_599), limit("lazer", "Lazer", 0, 0), limit("impostos", "Impostos", 0, 0))),
        BudgetGroup("Receitas", listOf(limit("salario", "Salário", 0, -450_000, income = true)), isIncome = true),
    )

    private val budgetRows: List<Transaction> = buildList {
        fun add(cents: Long, category: String?, date: String = "20261210", kind: OperationKind? = null, party: String = "Loja exemplo") = add(Transaction(
            "b$size", date, party, category ?: "Uncategorized", "Mercado Pago", 0, true, amountCents = cents, accountId = "mp", categoryId = category,
            categoryIsIncome = category?.let { it == "salario" }, bankKind = kind))
        add(450_000, "salario"); add(-121_260, "casa"); add(-48_734, "mercado"); add(-41_850, "comida"); add(-12_390, "transporte"); add(-4_599, "saude")
        add(-40_000, null, kind = OperationKind.APPLICATION); add(12_500, null, kind = OperationKind.REDEMPTION); add(118, null, kind = OperationKind.YIELD)
        add(20_000, null, kind = OperationKind.PIX_IN); add(-35_000, null, kind = OperationKind.PIX_OUT)
        add(430_000, "salario", "20261105"); add(-120_000, "casa", "20261108"); add(-61_000, "mercado", "20261111"); add(-22_000, "comida", "20261115")
    }

    @Composable private fun Orcamento(onEvent: (String) -> Unit = {}) = BudgetScreen(
        groups = budgetGroups, overview = BudgetOverview(null, 0, 0, 0), month = "2026-12", allTransactions = budgetRows, budgetType = "tracking",
        trackingSummary = true, hasFab = false, onReviewCategories = { onEvent("review") }, onShowCategoryTransactions = { category, _, _ -> onEvent(category.name) },
        onSetBudgetAmount = { _, category, cents -> onEvent("$category=$cents") },
    )

    private val review = CategoryReview(
        listOf(
            ProposalGroup("a", "Supermercado Exemplo", listOf(AssistantRow("1", 20261210, -18_734, "", null), AssistantRow("2", 20261203, -9_000, "", null)), "mercado", ProposalSource.BANK_MAP),
            ProposalGroup("b", "Padaria Exemplo", listOf(AssistantRow("3", 20261209, -1_850, "", null)), "comida", ProposalSource.HISTORY),
            ProposalGroup("c", "Pix enviado", listOf(AssistantRow("4", 20261208, -10_000, "", null)), null, null),
        ),
        listOf(AssistantCategory("mercado", "Mercado", false), AssistantCategory("comida", "Alimentação", false), AssistantCategory("salario", "Salário", true)),
    )

    @Test fun orcamentoClaro() = capture("orcamento", dark = false) { Orcamento() }
    @Test fun orcamentoEscuro() = capture("orcamento", dark = true) { Orcamento() }
    @Test fun orcamentoFonteGrande() = capture("orcamento", dark = false, fontScale = 1.3f) { Orcamento() }
    @Test fun revisaoClaro() = capture("revisao-categorias", dark = false) { CategoryReviewScreen(review, false, {}, {}, {}) }
    @Test fun revisaoEscuro() = capture("revisao-categorias", dark = true) { CategoryReviewScreen(review, false, {}, {}, {}) }

    @Test fun budgetShowsTheMonthAndOpensWhatItNames() {
        val events = mutableListOf<String>()
        capture("orcamento", dark = false) { Orcamento { events += it } }
        val list = compose.onNodeWithTag("trackingBudget")
        compose.onNodeWithText("Sem categoria: 2").assertIsDisplayed()
        list.performScrollToNode(hasTestTag("reviewPending")); compose.onNodeWithTag("reviewPending").performClick()
        list.performScrollToNode(hasTestTag("exceededLimits")); compose.onNodeWithText("Acima do limite: Alimentação").assertIsDisplayed()
        list.performScrollToNode(hasTestTag("tracked_transporte")); compose.onNodeWithTag("tracked_transporte").performClick()
        compose.onNodeWithTag("limit_transporte").performClick()
        compose.waitForIdle()
        assertEquals(listOf("review", "Transporte"), events)
        compose.onAllNodesWithText("Transporte", substring = true).onFirst().assertExists()
    }

    @Test fun aNewBudgetShowsItsCategoriesReadyForALimit() {
        val groups = listOf(BudgetGroup("Despesas", listOf(limit("mercado", "Mercado", 0, 0), limit("lazer", "Lazer", 0, 0))))
        capture("orcamento-novo", dark = false) {
            BudgetScreen(groups = groups, overview = BudgetOverview(null, 0, 0, 0), month = "2026-12", trackingSummary = true, hasFab = false)
        }
        compose.onNodeWithTag("limit_mercado").assertIsDisplayed()
        compose.onNodeWithTag("quietCategories").performClick()
        compose.onNodeWithTag("limit_mercado").assertDoesNotExist()
    }

    @Test fun budgetHidesAmounts() {
        BalanceVisibility.hidden = true
        capture("orcamento-oculto", dark = false) { Orcamento() }
        assertEquals(0, compose.onAllNodesWithText("R$", substring = true).fetchSemanticsNodes().size)
    }

    @Test fun reviewWritesOnlyAfterThePreviewAndCanBeUndone() {
        val written = mutableListOf<Map<String, String>>()
        val undone = mutableListOf<Map<String, String>>()
        capture("revisao-categorias", dark = false) { CategoryReviewScreen(review, false, { written += it }, { undone += it }, {}) }
        compose.onNodeWithTag("previewReview").performClick()
        assertTrue(written.isEmpty())
        compose.onNodeWithTag("applyReview").performClick()
        val expected = mapOf("1" to "mercado", "2" to "mercado", "3" to "comida")
        assertEquals(listOf(expected), written)
        compose.onNodeWithTag("undoReview").performClick()
        assertEquals(listOf(expected), undone)
    }

    private fun capture(name: String, dark: Boolean, fontScale: Float = 1f, content: @Composable () -> Unit) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
            ActuaTheme(appearance = if (dark) "Dark" else "Light") {
                Surface(color = MaterialTheme.colorScheme.background) {
                    Box(Modifier.fillMaxSize()) { content() }
                }
            }
            }
        }
        val dir = System.getProperty("groschen.captures.dir") ?: "build/captures"
        val suffix = (if (dark) "escuro" else "claro") + (if (fontScale != 1f) "-fonte130" else "")
        compose.onRoot().captureRoboImage(File(dir, "$name-$suffix.png").path)
    }

    @Composable private fun Inicio() = HomeScreen(projection = home, sections = HomeLayout.default(tracking = true).visibleSections)

    @Composable private fun Contas() = AccountsScreen(accounts = accounts, transactions = transactions)

    @Composable private fun LancamentosConta() = TransactionsScreen(
        accountName = mercadoPago.name, onBack = {}, onEdit = {}, account = mercadoPago,
        transactions = transactions.filter { it.accountId == mercadoPago.id },
    )

    @Composable private fun Sincronizacao() = BankSyncScreen(
        onBack = {}, simpleFinConfigured = false, goCardlessConfigured = false, pluggyAiConfigured = true,
        linkedAccounts = listOf(mercadoPago, cofrinho), linkableAccounts = listOf(carteira),
        onSaveSimpleFinToken = {}, simpleFinDiscovery = DiscoveryState.Idle, onDiscoverSimpleFin = {},
        onSaveGoCardlessCredentials = { _, _ -> }, goCardlessInstitutions = emptyList(),
        goCardlessInstitutionsLoading = false, onLoadGoCardlessInstitutions = {},
        onStartGoCardlessAuthorization = {}, goCardlessDiscovery = DiscoveryState.Idle,
        onCheckGoCardlessAccounts = {}, pluggyAiOnDevice = true, localBudget = true,
        devicePluggy = DevicePluggyUiState(configured = setOf(PluggyProfileSlot.PRIMARY)),
        onLinkExisting = { _, _, _ -> }, onCreateAndLink = { _, _, _, _ -> }, onUnlink = {},
    )

    @Composable private fun CategoriasDoBanco() = BankCategoriesScreen(
        state = BankCategoriesState(
            rows = listOf(
                BankCategoryRow(BankCategory("05000000", "Food and drinks"), 14, savedCategoryId = null, suggestedCategoryId = "food"),
                BankCategoryRow(BankCategory("05070000", "Groceries"), 9, savedCategoryId = "market", suggestedCategoryId = "market"),
                BankCategoryRow(BankCategory("04000000", "Transfer - PIX"), 22, savedCategoryId = null, suggestedCategoryId = null),
            ),
            budgetCategories = listOf("food" to "Alimentação", "market" to "Mercado", "fun" to "Lazer"),
        ),
        applyCount = 0, onSave = {}, onApply = {}, onBack = {},
    )

    private val statementRows = listOf(
        tx("s1", "2026-12-11", "Dinheiro reservado", "", -30_000).copy(isCofrinhoStatement = true),
        tx("s2", "2026-12-03", "Cofrinho resgate", "", 5_000).copy(isCofrinhoStatement = true),
        tx("s3", "2026-11-20", "Dinheiro reservado", "", -40_000).copy(isCofrinhoStatement = true),
    )

    @Composable private fun Cofrinhos() = CofrinhosScreen(
        model = cofrinhosScreenModel(accounts, transactions, statementRows, YearMonth.of(2026, 12)),
        rendendo = listOf(RendendoLine(mercadoPago.id, mercadoPago.name, InvestedBalance(152_345, 20261217))),
        keywords = listOf("cofrinho", "reserva", "reservado", "caixinha", "dinheiro guardado"),
        month = YearMonth.of(2026, 12), hideDecimals = false,
        onMonthChange = {}, onOpenAccount = {}, onSaveKeywords = {}, onBack = {},
    )

    @Test fun categoriasDoBancoClaro() = capture("categorias-do-banco", dark = false) { CategoriasDoBanco() }
    @Test fun categoriasDoBancoEscuro() = capture("categorias-do-banco", dark = true) { CategoriasDoBanco() }
    @Test fun categoriasDoBancoFonteGrande() = capture("categorias-do-banco", dark = false, fontScale = 1.3f) { CategoriasDoBanco() }
    @Test fun cofrinhosClaro() = capture("cofrinhos", dark = false) { Cofrinhos() }
    @Test fun cofrinhosEscuro() = capture("cofrinhos", dark = true) { Cofrinhos() }
    @Test fun cofrinhosFonteGrande() = capture("cofrinhos", dark = false, fontScale = 1.3f) { Cofrinhos() }

    private fun assertInsideScreen(text: String) {
        val node = compose.onAllNodesWithText(text, substring = true, useUnmergedTree = true).onFirst()
        node.assertIsDisplayed()
        val bounds = node.fetchSemanticsNode().boundsInRoot
        val screen = compose.onRoot().fetchSemanticsNode().boundsInRoot
        assertTrue("$text outside the screen: $bounds vs $screen", bounds.left >= screen.left && bounds.right <= screen.right)
    }

    /** At 1.3× text, the cofrinho balance and the month's saved amount stay inside the screen. */
    @Test fun cofrinhosAmountsAreNotClippedAtLargeFont() {
        capture("cofrinhos", dark = false, fontScale = 1.3f) { Cofrinhos() }
        assertInsideScreen(formatMoneyCents(cofrinho.balanceCents, false))
        assertInsideScreen(formatMoneyCents(30_000, false))
    }

    /** At 1.3× text, a long Pluggy category label stays inside the screen. */
    @Test fun bankCategoryLabelsAreNotClippedAtLargeFont() {
        capture("categorias-do-banco", dark = false, fontScale = 1.3f) { CategoriasDoBanco() }
        assertInsideScreen("Transfer - PIX")
    }

    @Test fun inicioClaro() = capture("inicio", dark = false) { Inicio() }
    @Test fun inicioEscuro() = capture("inicio", dark = true) { Inicio() }
    @Test fun contasClaro() = capture("contas", dark = false) { Contas() }
    @Test fun contasEscuro() = capture("contas", dark = true) { Contas() }
    @Test fun lancamentosContaClaro() = capture("lancamentos-conta", dark = false) { LancamentosConta() }
    @Test fun lancamentosContaEscuro() = capture("lancamentos-conta", dark = true) { LancamentosConta() }
    @Test fun sincronizacaoClaro() = capture("sincronizacao-bancaria", dark = false) { Sincronizacao() }
    @Test fun sincronizacaoEscuro() = capture("sincronizacao-bancaria", dark = true) { Sincronizacao() }

    @Test fun inicioFonteGrande() = capture("inicio", dark = false, fontScale = 1.3f) { Inicio() }
    @Test fun contasFonteGrande() = capture("contas", dark = false, fontScale = 1.3f) { Contas() }
    @Test fun lancamentosContaFonteGrande() = capture("lancamentos-conta", dark = false, fontScale = 1.3f) { LancamentosConta() }
    @Test fun sincronizacaoFonteGrande() = capture("sincronizacao-bancaria", dark = false, fontScale = 1.3f) { Sincronizacao() }

    /**
     * Criterion (d): at 1.3× text the overall balance on Home is shown whole, inside the screen. The amount sits
     * in a one-line horizontal scroller (infinite width), so its layout's overflow flag is not meaningful; its
     * measured width against the screen is.
     */
    @Test fun overallBalanceIsNotClippedAtLargeFont() {
        capture("inicio", dark = false, fontScale = 1.3f) { Inicio() }
        val balance = formatMoneyCents(home.groschen!!.overallBalanceCents, false)
        val node = compose.onAllNodesWithText(balance, substring = true, useUnmergedTree = true).onFirst()
        node.assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        val textWidth = layouts.single().let { it.getLineRight(0) - it.getLineLeft(0) }
        val bounds = node.fetchSemanticsNode().boundsInRoot
        val screen = compose.onRoot().fetchSemanticsNode().boundsInRoot
        // 2% slack: under Robolectric the layout size and its own line metrics differ slightly at infinite width.
        assertTrue("balance ${textWidth}px wider than its box ${bounds.width}px", textWidth <= bounds.width * 1.02f)
        assertTrue("balance outside the screen: $bounds vs $screen", bounds.left >= screen.left && bounds.right <= screen.right)
    }

    /** What waits for the user is copper on a white sheet: it has to read there in both themes. */
    @Test fun attentionReadsOnTheSheet() {
        for (dark in listOf(false, true)) {
            val scheme = com.azimulkabir.actua.ui.theme.AccentPalette.Groschen.colorScheme(dark)
            val ratio = androidx.core.graphics.ColorUtils.calculateContrast(scheme.tertiary.toArgb(), scheme.surfaceContainer.toArgb())
            assertTrue("copper is $ratio:1 on the sheet", ratio >= 4.5)
        }
    }

    /** The default launcher icon's layers under a round and a rounded-square mask. */
    @Test fun icone() {
        compose.setContent {
            androidx.compose.foundation.layout.Row(
                Modifier.background(androidx.compose.ui.graphics.Color.White).padding(24.dp),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(24.dp),
            ) {
                listOf(androidx.compose.foundation.shape.CircleShape, androidx.compose.foundation.shape.RoundedCornerShape(28)).forEach { shape ->
                    Box(Modifier.size(144.dp).clip(shape)) {
                        androidx.compose.foundation.Image(
                            androidx.compose.ui.res.painterResource(com.azimulkabir.actua.R.drawable.groschen_launcher_background),
                            null, Modifier.fillMaxSize().scale(1.5f),
                        )
                        androidx.compose.foundation.Image(
                            androidx.compose.ui.res.painterResource(com.azimulkabir.actua.R.drawable.groschen_launcher_foreground),
                            null, Modifier.fillMaxSize().scale(1.5f),
                        )
                    }
                }
            }
        }
        val dir = System.getProperty("groschen.captures.dir") ?: "build/captures"
        compose.onRoot().captureRoboImage(File(dir, "icone.png").path)
    }
}
