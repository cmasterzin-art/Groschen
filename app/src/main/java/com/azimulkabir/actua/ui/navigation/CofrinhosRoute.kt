package com.azimulkabir.actua.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.ActuaRepository
import com.azimulkabir.actua.data.bank.InvestedBalance
import com.azimulkabir.actua.model.Account
import com.azimulkabir.actua.model.Transaction
import com.azimulkabir.actua.data.bank.institution.HomeBank
import com.azimulkabir.actua.data.bank.institution.PotSort
import com.azimulkabir.actua.data.bank.institution.PotsOverview
import com.azimulkabir.actua.ui.bankpanel.BankPanelActions
import com.azimulkabir.actua.ui.bankpanel.PotDetailScreen
import com.azimulkabir.actua.ui.cofrinhos.CofrinhosScreen
import com.azimulkabir.actua.data.bank.institution.CdiClient
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.azimulkabir.actua.ui.cofrinhos.RendendoLine
import com.azimulkabir.actua.ui.cofrinhos.cofrinhosScreenModel
import java.time.YearMonth

private class CofrinhosLoad(val statementRows: List<Transaction>, val invested: Map<String, InvestedBalance>, val keywords: List<String>, val overview: PotsOverview? = null, val sort: PotSort = PotSort.BALANCE_HIGH)

/** The linked banks' part of Home, loaded apart so Home never waits for it. */
@Composable
internal fun rememberHomeBank(repository: ActuaRepository, dataVersion: Int): HomeBank? = rememberLoaded(repository, dataVersion, initial = null) { repository.homeBank() }

/** "Cofrinhos", kept out of AppNavigation's destination lambda (JVM method size). */
@Composable
internal fun CofrinhosRoute(
    modifier: Modifier,
    repository: ActuaRepository,
    dataVersion: Int,
    accounts: List<Account>,
    transactions: List<Transaction>,
    hideDecimals: Boolean,
    onOpenAccount: (Account) -> Unit,
    onBack: () -> Unit,
    mutate: (label: Int, action: () -> Boolean) -> Unit,
) {
    var monthText by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    val month = YearMonth.parse(monthText)
    val loaded = rememberLoaded(repository, dataVersion, initial = CofrinhosLoad(emptyList(), emptyMap(), emptyList())) {
        CofrinhosLoad(repository.cofrinhoStatementRows(), repository.investedBalances(), repository.cofrinhoKeywords(),
            PotsOverview(repository.bankPanels(), LocalDate.now()), repository.potSort())
    }
    val model = remember(accounts, transactions, loaded, month) {
        cofrinhosScreenModel(accounts, transactions, loaded.statementRows, month)
    }
    val rendendo = remember(accounts, loaded) {
        val byId = accounts.filter { !it.closed }.associateBy { it.id }
        loaded.invested.mapNotNull { (id, balance) -> byId[id]?.let { RendendoLine(id, it.name, balance) } }
            .filter { it.balance.cents != 0L }
            .sortedBy { it.accountName }
    }
    var openPot by rememberSaveable { mutableStateOf<String?>(null) }
    val overview = loaded.overview
    val pot = overview?.let { it.pots + it.gone }?.firstOrNull { it.key == openPot }
    if (overview != null && pot != null) {
        val save = R.string.panel_saving
        PotDetailScreen(
            pot, overview.gone.filter { it.accountId == pot.accountId && it.key != pot.key }, overview.today, hideDecimals,
            BankPanelActions(
                onSavePot = { mutate(save) { repository.savePotSettings(it) } }, onDeletePot = { key -> mutate(save) { repository.deleteLocalPot(key) } },
                onAssignRow = { id, answer, text, remember -> mutate(save) { repository.assignPotRow(id, answer, text, remember) } },
                fetchCdi = { withContext(Dispatchers.IO) { try { CdiClient().latest() } catch (_: IOException) { null } } },
            ),
            onBack = { openPot = null }, modifier = modifier,
        )
        return
    }
    CofrinhosScreen(
        model = model,
        rendendo = rendendo,
        keywords = loaded.keywords,
        month = month,
        hideDecimals = hideDecimals,
        onMonthChange = { monthText = it.toString() },
        onOpenAccount = onOpenAccount,
        onSaveKeywords = { words -> mutate(R.string.navigation_saving_cofrinho_keywords) { repository.saveCofrinhoKeywords(words) } },
        onBack = onBack,
        modifier = modifier,
        overview = overview,
        sort = loaded.sort,
        onSort = { mutate(R.string.panel_saving) { repository.savePotSort(it) } },
        onReorder = { mutate(R.string.panel_saving) { repository.savePots(it) } },
        onOpenPot = { openPot = it },
    )
}
