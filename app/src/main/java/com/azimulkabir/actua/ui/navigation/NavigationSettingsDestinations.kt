package com.azimulkabir.actua.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import com.azimulkabir.actua.ui.accounts.FirstAccountCard
import com.azimulkabir.actua.ui.components.NewAccountDialog
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.R
import com.azimulkabir.actua.ui.accounts.AccountsScreen
import com.azimulkabir.actua.ui.accounts.CloseAccountOptions
import com.azimulkabir.actua.ui.accounts.CloseCategoryGroup
import com.azimulkabir.actua.ui.categories.CategoryOrderList
import com.azimulkabir.actua.ui.accounts.ReorderAccountsScreen
import com.azimulkabir.actua.model.Account
import com.azimulkabir.actua.model.CreditCardStatus
import com.azimulkabir.actua.model.Transaction
import com.azimulkabir.actua.data.ActuaRepository
import com.azimulkabir.actua.data.home.MonthStartRule
import androidx.compose.runtime.getValue

@Composable
internal fun NavigationBudgetCategoryOrder(
    repository: ActuaRepository,
    dataVersion: Int,
    contentModifier: Modifier,
    hasFab: Boolean,
    onDone: () -> Unit,
    reorders: NavigationReorders,
) = key(repository) {
    LaunchedEffect(repository, dataVersion) { reorders.queue.refresh() }
    CategoryOrderList(
        groups = reorders.queue.view.snapshot.categories,
        onDone = onDone,
        extraBottomPadding = if (hasFab) TransactionFabClearance else 0.dp,
        onMoveCategory = reorders::category,
        onMoveGroup = reorders::categoryGroup,
        modifier = contentModifier,
    )
}

@Composable
internal fun NavigationReorderAccountsScreen(
    repository: ActuaRepository,
    dataVersion: Int,
    contentModifier: Modifier,
    onBack: () -> Unit,
    onMutate: (labelRes: Int, action: () -> Boolean) -> Unit,
    reorders: NavigationReorders,
    onSortAccounts: ((List<String>, List<String>, String) -> Boolean)? = null,
) = key(repository) {
    LaunchedEffect(repository, dataVersion) { reorders.queue.refresh() }
    val state = reorders.queue.view
    val accounts = state.snapshot.accounts
    val groups = state.snapshot.accountGroups
    ReorderAccountsScreen(
        reorderRevision = state.revision,
        savingOrder = state.saving,
        accounts = accounts,
        groups = groups,
        onBack = onBack,
        onMoveAccount = reorders::account,
        onMoveGroup = reorders::accountGroup,
        onMoveGroupFromSheet = { reorders.accountGroup(it) },
        onCreateGroup = { name -> onMutate(R.string.navigation_creating_account_group) { repository.createAccountGroup(name) } },
        onRenameGroup = { id, name -> onMutate(R.string.navigation_renaming_account_group) { repository.renameAccountGroup(id, name) } },
        onDeleteGroup = { id -> onMutate(R.string.navigation_deleting_account_group) { repository.deleteAccountGroup(id) } },
        modifier = contentModifier,
        onSortAccounts = onSortAccounts,
    )
}

@Composable
internal fun NavigationAccountsScreen(
    repository: ActuaRepository,
    dataVersion: Int,
    contentModifier: Modifier,
    accounts: List<Account>,
    transactions: List<Transaction>,
    hideDecimalPlaces: Boolean,
    showMonthlySummary: Boolean,
    onShowMonthlySummaryChange: (Boolean) -> Unit,
    showAccountTypeLabels: Boolean,
    onShowAccountTypeLabelsChange: (Boolean) -> Unit,
    showAccountTypeIcons: Boolean,
    onShowAccountTypeIconsChange: (Boolean) -> Unit,
    creditCards: List<CreditCardStatus>,
    onAccountSelected: (Account) -> Unit,
    onAllAccountsClick: () -> Unit,
    onMutate: (labelRes: Int, action: () -> Boolean) -> Unit,
    reorders: NavigationReorders,
    pendingCaptureCount: Int,
    onReviewCaptures: () -> Unit,
    newTransactionCounts: Map<String, Int>,
    onSearch: () -> Unit,
    onSetUpBankSync: () -> Unit,
    onCofrinhosClick: () -> Unit,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    favoriteAccountIds: Set<String>,
    onFavoriteAccountChange: (String, Boolean) -> Unit,
    onFavoriteFeedback: (String, Boolean) -> Unit,
    scrollToTopRequest: Int,
    hasFab: Boolean,
    monthStart: MonthStartRule,
    onSortAccounts: ((List<String>, List<String>, String) -> Boolean)? = null,
) = key(repository) {
    LaunchedEffect(repository, dataVersion) { reorders.queue.refresh() }
    val state = reorders.queue.view
    val accountGroups = state.snapshot.accountGroups
    val accountsForReorder = state.snapshot.accounts
    AccountsScreen(
        localBudget = repository.activeMetadata?.isUserLocalOnly == true,
        reorderRevision = state.revision,
        savingOrder = state.saving,
        modifier = contentModifier,
        accounts = accounts,
        transactions = transactions,
        hideDecimalPlaces = hideDecimalPlaces,
        showMonthlySummary = showMonthlySummary,
        onShowMonthlySummaryChange = onShowMonthlySummaryChange,
        showAccountTypeLabels = showAccountTypeLabels,
        onShowAccountTypeLabelsChange = onShowAccountTypeLabelsChange,
        showAccountTypeIcons = showAccountTypeIcons,
        onShowAccountTypeIconsChange = onShowAccountTypeIconsChange,
        creditCards = creditCards,
        onAccountSelected = onAccountSelected,
        onAllAccountsClick = onAllAccountsClick,
        loadCloseOptions = { account ->
            repository.withBackgroundOperation {
                CloseAccountOptions(
                    hasTransactions = repository.accountHasTransactions(account.id),
                    categoryGroups = repository.categoryGroupsForReorder().map { group ->
                        CloseCategoryGroup(group.name, group.categories.map { it.id to it.name })
                    },
                )
            }
        },
        onCloseAccount = { account, transferAccountId, categoryId, forced ->
            onMutate(if (forced) R.string.navigation_force_closing_account else R.string.navigation_closing_account) {
                repository.closeAccount(account.id, transferAccountId, categoryId, forced)
            }
        },
        onReopenAccount = { account ->
            onMutate(R.string.navigation_reopening_account) { repository.reopenAccount(account.id) }
        },
        onRenameAccount = { account, name ->
            onMutate(R.string.navigation_renaming_account) { repository.renameAccount(account.id, name) }
        },
        onChangeAccountType = { account, type ->
            onMutate(R.string.navigation_changing_account_type) { repository.setAccountType(account.id, type) }
        },
        onCreateAccount = { name, offBudget, balance, type, groupId ->
            onMutate(R.string.navigation_creating_account) { repository.createAccount(name, offBudget, balance, type, groupId) }
        },
        accountGroups = accountGroups,
        onSetAccountGroup = { account, groupId ->
            onMutate(R.string.navigation_updating_account_group) { repository.setAccountGroup(account.id, groupId) }
        },
        accountsForReorder = accountsForReorder,
        onMoveAccount = reorders::account,
        onMoveGroup = reorders::accountGroup,
        onMoveGroupFromSheet = { reorders.accountGroup(it) },
        onCreateGroup = { name -> onMutate(R.string.navigation_creating_account_group) { repository.createAccountGroup(name) } },
        onRenameGroup = { id, name -> onMutate(R.string.navigation_renaming_account_group) { repository.renameAccountGroup(id, name) } },
        onDeleteGroup = { id -> onMutate(R.string.navigation_deleting_account_group) { repository.deleteAccountGroup(id) } },
        pendingCaptureCount = pendingCaptureCount,
        onReviewCaptures = onReviewCaptures,
        newTransactionCounts = newTransactionCounts,
        onSearch = onSearch,
        onSetUpBankSync = onSetUpBankSync,
        onCofrinhosClick = onCofrinhosClick,
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        favoriteAccountIds = favoriteAccountIds,
        onFavoriteAccountChange = onFavoriteAccountChange,
        onFavoriteFeedback = onFavoriteFeedback,
        scrollToTopRequest = scrollToTopRequest,
        hasFab = hasFab,
        monthStart = monthStart,
        onSortAccounts = onSortAccounts,
    )
}

@Composable
internal fun FirstLocalAccount(
    onPluggy: () -> Unit,
    onCreate: (String, Boolean, String, String, String?) -> Unit,
) {
    val creating = remember { mutableStateOf(false) }
    FirstAccountCard(onManual = { creating.value = true }, onPluggy = onPluggy)
    if (creating.value) {
        NewAccountDialog(onDismiss = { creating.value = false }) { name, offBudget, balance, type, group ->
            onCreate(name, offBudget, balance, type, group)
            creating.value = false
        }
    }
}
