package com.azimulkabir.actua.ui.search

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.TextButton
import androidx.compose.ui.res.stringResource
import com.azimulkabir.actua.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.ui.semantics.Role
import com.azimulkabir.actua.data.search.SavedGlobalSearch
import com.azimulkabir.actua.model.Account
import com.azimulkabir.actua.model.Transaction
import com.azimulkabir.actua.ui.transactions.TransactionDetailsSheet
import com.azimulkabir.actua.ui.transactions.TransactionRow
import com.azimulkabir.actua.ui.transactions.rememberClearedToggle

private enum class SearchFilter(val label: String) { ALL("All"), TRANSACTIONS("Transactions"), ACCOUNTS("Accounts"), PAYEES("Payees"), CATEGORIES("Categories") }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GlobalSearchScreen(
    transactions: List<Transaction>,
    searchTransactions: suspend (String, Int, Int) -> List<Transaction>,
    accounts: List<Account>,
    payees: List<String>,
    categories: List<String>,
    hideDecimalPlaces: Boolean,
    onBack: () -> Unit,
    onTransactionEdit: (Transaction) -> Unit,
    onTransactionDelete: (Transaction) -> Unit,
    onTransactionClearedChange: (Transaction, Boolean) -> Unit,
    onTransactionUnlock: (Transaction) -> Unit,
    onAccountClick: (String) -> Unit,
    onCategoryClick: (String) -> Unit,
    onPayeeClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** Writes every transaction matching the given search term (not just the loaded pages) as CSV to the chosen document. */
    onExportCsv: ((String, Uri) -> Unit)? = null,
    /** Saved searches shown as chips under the type chips; [onSaveSearch] null hides saving. */
    savedSearches: List<SavedGlobalSearch> = emptyList(),
    onSaveSearch: ((name: String, query: String, scope: String) -> Unit)? = null,
    onRenameSearch: (SavedGlobalSearch, String) -> Unit = { _, _ -> },
    onDeleteSearch: (SavedGlobalSearch) -> Unit = {},
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(SearchFilter.ALL) }
    var selectedTransaction by remember { mutableStateOf<Transaction?>(null) }
    var savingSearch by remember { mutableStateOf(false) }
    var managingSearch by remember { mutableStateOf<SavedGlobalSearch?>(null) }
    var renamingSearch by remember { mutableStateOf<SavedGlobalSearch?>(null) }
    var searchName by remember { mutableStateOf("") }
    val toggleCleared = rememberClearedToggle(onTransactionClearedChange, onTransactionUnlock)
    val term = query.trim()
    var page by remember(term, transactions) { mutableStateOf(0) }
    var matchingTransactions by remember(term, transactions) { mutableStateOf(emptyList<Transaction>()) }
    var loading by remember(term, transactions) { mutableStateOf(term.isNotBlank()) }
    var hasMore by remember(term, transactions) { mutableStateOf(false) }
    var searchFailed by remember(term, transactions) { mutableStateOf(false) }
    LaunchedEffect(term, page, transactions, searchTransactions) {
        if (term.isBlank()) return@LaunchedEffect
        loading = true
        searchFailed = false
        try {
            if (page == 0) delay(200)
            val results = searchTransactions(term, 51, page * 50)
            matchingTransactions = (if (page == 0) results.take(50)
                else matchingTransactions + results.take(50)).distinctBy { it.id }
            hasMore = results.size > 50
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            searchFailed = true
        } finally {
            loading = false
        }
    }
    val matchingAccounts = remember(term, accounts) { if (term.isBlank()) emptyList() else accounts.filter { it.name.contains(term, true) } }
    val matchingPayees = remember(term, payees) { if (term.isBlank()) emptyList() else payees.filter { it.contains(term, true) }.take(20) }
    val matchingCategories = remember(term, categories) { if (term.isBlank()) emptyList() else categories.filter { it.contains(term, true) }.take(20) }

    BackHandler(onBack = onBack)
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) onExportCsv?.invoke(term, uri)
    }
    val exportFileName = stringResource(R.string.search_export_csv_filename)
    Column(modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            placeholder = { Text(stringResource(R.string.ui_search_groschen)) },
            leadingIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") } },
            trailingIcon = { Icon(Icons.Outlined.Search, "Search") },
            singleLine = true,
            shape = MaterialTheme.shapes.extraLarge,
        )
        androidx.compose.foundation.lazy.LazyRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
        ) {
            items(SearchFilter.entries) { item ->
                FilterChip(selected = filter == item, onClick = { filter = item }, label = { Text(item.label) })
            }
        }
        if (onSaveSearch != null) {
            val currentSaved = savedSearches.any { it.query == term && it.scope == filter.name }
            if (savedSearches.isNotEmpty() || term.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    savedSearches.forEach { saved ->
                        val selected = saved.query == term && saved.scope == filter.name
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                            border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.combinedClickable(
                                role = Role.Button,
                                onClickLabel = stringResource(R.string.transactions_saved_filter_apply),
                                onLongClickLabel = stringResource(R.string.transactions_saved_filter_manage),
                                onClick = {
                                    query = saved.query
                                    filter = SearchFilter.entries.firstOrNull { it.name == saved.scope } ?: SearchFilter.ALL
                                },
                                onLongClick = { managingSearch = saved },
                            ),
                        ) {
                            Text(
                                saved.name,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                    if (term.isNotBlank() && !currentSaved) {
                        TextButton(onClick = { searchName = ""; savingSearch = true }) {
                            Text(stringResource(R.string.transactions_saved_filter_save))
                        }
                    }
                }
            }
        }
        if (term.isBlank()) {
            Text(stringResource(R.string.ui_search_transactions_accounts_payees_an),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(24.dp))
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                if (filter == SearchFilter.ALL || filter == SearchFilter.TRANSACTIONS) {
                    searchSection("Transactions", matchingTransactions) { transaction ->
                        TransactionRow(
                            transaction = transaction,
                            hideDecimalPlaces = hideDecimalPlaces,
                            showDate = true,
                            showAccount = true,
                            onClick = { selectedTransaction = transaction },
                            onLongClick = { selectedTransaction = transaction },
                            onClearedClick = { toggleCleared(transaction) },
                        )
                    }
                }
                if (filter == SearchFilter.ALL || filter == SearchFilter.TRANSACTIONS) {
                    item("transaction-search-status") {
                        when {
                            loading -> Text(stringResource(R.string.ui_searching), modifier = Modifier.padding(20.dp))
                            searchFailed -> Text(stringResource(R.string.ui_search_failed_change_the_search_to_try), modifier = Modifier.padding(20.dp))
                            hasMore -> TextButton(onClick = { page += 1 }) { Text(stringResource(R.string.ui_load_more_transactions)) }
                            matchingTransactions.isEmpty() -> Text(stringResource(R.string.ui_no_matching_transactions), modifier = Modifier.padding(20.dp))
                        }
                    }
                    if (onExportCsv != null && matchingTransactions.isNotEmpty() && !loading && !searchFailed) {
                        item("transaction-search-export") {
                            TextButton(onClick = { exportLauncher.launch(exportFileName) }) {
                                Text(stringResource(R.string.search_export_csv))
                            }
                        }
                    }
                }
                if (filter == SearchFilter.ALL || filter == SearchFilter.ACCOUNTS) {
                    searchSection("Accounts", matchingAccounts) { account ->
                        SearchRow(account.name, account.type, onClick = { onAccountClick(account.name) })
                    }
                }
                if (filter == SearchFilter.ALL || filter == SearchFilter.PAYEES) {
                    searchSection("Payees", matchingPayees) { payee -> SearchRow(payee, onClick = { onPayeeClick(payee) }) }
                }
                if (filter == SearchFilter.ALL || filter == SearchFilter.CATEGORIES) {
                    searchSection("Categories", matchingCategories) { category -> SearchRow(category, onClick = { onCategoryClick(category) }) }
                }
            }
        }
    }
    if (savingSearch && onSaveSearch != null) {
        SearchNameDialog(
            title = stringResource(R.string.transactions_saved_filter_save),
            name = searchName,
            onNameChange = { searchName = it },
            onConfirm = { onSaveSearch(searchName.trim(), term, filter.name); savingSearch = false },
            onDismiss = { savingSearch = false },
        )
    }
    managingSearch?.let { saved ->
        AlertDialog(
            onDismissRequest = { managingSearch = null },
            title = { Text(saved.name) },
            confirmButton = {
                TextButton(onClick = { searchName = saved.name; renamingSearch = saved; managingSearch = null }) {
                    Text(stringResource(R.string.transactions_saved_filter_rename))
                }
            },
            dismissButton = {
                TextButton(onClick = { onDeleteSearch(saved); managingSearch = null }) { Text(stringResource(R.string.action_delete)) }
            },
        )
    }
    renamingSearch?.let { saved ->
        SearchNameDialog(
            title = stringResource(R.string.transactions_saved_filter_rename),
            name = searchName,
            onNameChange = { searchName = it },
            onConfirm = { onRenameSearch(saved, searchName.trim()); renamingSearch = null },
            onDismiss = { renamingSearch = null },
        )
    }
    selectedTransaction?.let { transaction ->
        TransactionDetailsSheet(
            transaction = transaction,
            hideDecimalPlaces = hideDecimalPlaces,
            onDismiss = { selectedTransaction = null },
            onEdit = { selectedTransaction = null; onTransactionEdit(transaction) },
            onDelete = { selectedTransaction = null; onTransactionDelete(transaction) },
        )
    }
}

private fun <T> androidx.compose.foundation.lazy.LazyListScope.searchSection(
    title: String,
    values: List<T>,
    content: @Composable (T) -> Unit,
) {
    if (values.isEmpty()) return
    item("header-$title") {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp))
    }
    items(values) { value -> content(value) }
}

@Composable
private fun SearchRow(title: String, subtitle: String = "", trailing: String? = null, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        trailing?.let { Text(it, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 12.dp)) }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
}

@Composable
private fun SearchNameDialog(title: String, name: String, onNameChange: (String) -> Unit, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = onNameChange,
                label = { Text(stringResource(R.string.transactions_saved_filter_name)) },
                singleLine = true,
            )
        },
        confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = onConfirm) { Text(stringResource(R.string.action_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
