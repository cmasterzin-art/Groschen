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
import com.azimulkabir.actua.ui.cofrinhos.CofrinhosScreen
import com.azimulkabir.actua.ui.cofrinhos.RendendoLine
import com.azimulkabir.actua.ui.cofrinhos.cofrinhosScreenModel
import java.time.YearMonth

private class CofrinhosLoad(val statementRows: List<Transaction>, val invested: Map<String, InvestedBalance>, val keywords: List<String>)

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
        CofrinhosLoad(repository.cofrinhoStatementRows(), repository.investedBalances(), repository.cofrinhoKeywords())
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
    )
}
