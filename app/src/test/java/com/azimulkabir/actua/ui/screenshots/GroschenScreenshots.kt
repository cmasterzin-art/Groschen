package com.azimulkabir.actua.ui.screenshots

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.azimulkabir.actua.model.Account
import com.azimulkabir.actua.model.Transaction
import com.azimulkabir.actua.ui.accounts.AccountsScreen
import com.azimulkabir.actua.ui.banksync.BankSyncScreen
import com.azimulkabir.actua.ui.banksync.DiscoveryState
import com.azimulkabir.actua.ui.home.CofrinhosSummary
import com.azimulkabir.actua.ui.home.GroschenHomeFigures
import com.azimulkabir.actua.ui.home.HomeDashboardProjection
import com.azimulkabir.actua.ui.home.HomeScreen
import com.azimulkabir.actua.ui.theme.ActuaTheme
import com.azimulkabir.actua.ui.transactions.TransactionsScreen
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * The main screens with synthetic data, light and dark, for design review. They always render;
 * with `-Pcapturas` the PNGs are written to docs/superpowers/captures/0.2.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "pt-rBR-w411dp-h891dp-xxhdpi")
class GroschenScreenshots {
    @get:Rule val compose = createComposeRule()

    private val mercadoPago = Account(
        name = "Mercado Pago", balance = 0, type = "Checking", id = "mp", balanceCents = 84_210,
        bankSyncSource = "pluggyai", bankSyncStatus = "ok", lastSyncedBalanceCents = 236_555,
    )
    private val carteira = Account(name = "Carteira", balance = 0, type = "Cash", id = "cash", balanceCents = 12_000)
    private val cofrinho = Account(
        name = "Cofrinho Viagem", balance = 0, type = "Savings", id = "cofre", balanceCents = 152_345, offBudget = true,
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
            monthIncomeCents = 450_000,
            monthExpenseCents = 52_823,
            cards = emptyList(),
            limits = emptyList(),
            cofrinhos = CofrinhosSummary(totalCents = 152_345, inCents = 20_000, outCents = 0, yieldCents = 1_187),
        ),
    )

    private fun capture(name: String, dark: Boolean, content: @Composable () -> Unit) {
        compose.setContent {
            ActuaTheme(appearance = if (dark) "Dark" else "Light") {
                Surface(color = MaterialTheme.colorScheme.background) {
                    Box(Modifier.fillMaxSize()) { content() }
                }
            }
        }
        val dir = System.getProperty("groschen.captures.dir") ?: "build/captures"
        compose.onRoot().captureRoboImage(File(dir, "$name-${if (dark) "escuro" else "claro"}.png").path)
    }

    @Composable private fun Inicio() = HomeScreen(projection = home)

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
        onLinkExisting = { _, _, _ -> }, onCreateAndLink = { _, _, _, _ -> }, onUnlink = {},
    )

    @Test fun inicioClaro() = capture("inicio", dark = false) { Inicio() }
    @Test fun inicioEscuro() = capture("inicio", dark = true) { Inicio() }
    @Test fun contasClaro() = capture("contas", dark = false) { Contas() }
    @Test fun contasEscuro() = capture("contas", dark = true) { Contas() }
    @Test fun lancamentosContaClaro() = capture("lancamentos-conta", dark = false) { LancamentosConta() }
    @Test fun lancamentosContaEscuro() = capture("lancamentos-conta", dark = true) { LancamentosConta() }
    @Test fun sincronizacaoClaro() = capture("sincronizacao-bancaria", dark = false) { Sincronizacao() }
    @Test fun sincronizacaoEscuro() = capture("sincronizacao-bancaria", dark = true) { Sincronizacao() }
}
