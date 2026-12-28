package com.azimulkabir.actua.ui.accounts

import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.foundation.background
import com.azimulkabir.actua.ui.theme.isFlatLayout
import com.azimulkabir.actua.ui.components.actuaFlatBandColor
import com.azimulkabir.actua.ui.navigation.RootRequestEffect
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.MoveToInbox
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.UnfoldLess
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.activity.compose.BackHandler
import androidx.compose.material3.TextButton
import androidx.compose.runtime.saveable.rememberSaveable
import com.azimulkabir.actua.data.budget.AccountGroupReorderPlanner
import com.azimulkabir.actua.data.budget.AccountReorderPlanner
import com.azimulkabir.actua.data.budget.AccountSort
import com.azimulkabir.actua.data.budget.model.ActualAccount
import com.azimulkabir.actua.data.budget.model.ActualAccountType
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.azimulkabir.actua.data.home.MonthStartRule
import com.azimulkabir.actua.ui.components.formatDate
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.data.budget.ActiveBudgetStore
import com.azimulkabir.actua.R
import com.azimulkabir.actua.model.Account
import com.azimulkabir.actua.model.CreditCardStatus
import com.azimulkabir.actua.model.Transaction
import com.azimulkabir.actua.data.budget.model.ActualAccountGroup
import com.azimulkabir.actua.ui.components.ActuaCardDivider
import com.azimulkabir.actua.ui.components.ActuaSectionCard
import com.azimulkabir.actua.ui.components.ActuaExpandableMenuItem
import com.azimulkabir.actua.ui.components.ActuaGroupedItem
import com.azimulkabir.actua.ui.components.ActuaMenuItem
import com.azimulkabir.actua.ui.components.ActuaRaisedDropdownMenu
import com.azimulkabir.actua.ui.components.HeroFigure
import com.azimulkabir.actua.ui.components.HeroSlab
import com.azimulkabir.actua.ui.components.ActuaScreenHeader
import com.azimulkabir.actua.ui.components.ActuaSheetAction
import com.azimulkabir.actua.ui.components.ActuaSheetCard
import com.azimulkabir.actua.ui.components.ActuaSheetContent
import com.azimulkabir.actua.ui.components.ActuaSheetTitle
import com.azimulkabir.actua.ui.components.ActuaSwitchMenuItem
import com.azimulkabir.actua.ui.components.ChangeAccountGroupDialog
import com.azimulkabir.actua.ui.components.ChangeAccountTypeDialog
import com.azimulkabir.actua.ui.components.GroupPosition
import com.azimulkabir.actua.ui.components.MonetaryText
import com.azimulkabir.actua.ui.components.NewAccountDialog
import com.azimulkabir.actua.ui.components.RenameDialog
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.theme.Sizes
import com.azimulkabir.actua.ui.theme.Spacing
import com.azimulkabir.actua.ui.theme.accentSuccessColor
import com.azimulkabir.actua.ui.theme.danger
import com.azimulkabir.actua.ui.navigation.bottomContentInset

private data class AccountSection(val title: String, val accounts: List<Account>)

/** One named sub-bucket of an [AccountSection], derived from Actual's experimental account groups. `groupName` is null for the ungrouped bucket. */
internal data class AccountGroupChunk(
    val groupName: String?,
    val accounts: List<Account>,
    val groupId: String? = null,
) {
    /** The group's balance as Actual's sidebar shows it, over the accounts listed in this chunk. */
    val totalCents: Long get() = accounts.sumOf { it.balanceCents }
}

/**
 * Splits a section's accounts into group chunks, preserving each account's existing sort order.
 * Returns a single ungrouped chunk untouched when none of the accounts have a group assigned,
 * so users who have not enabled Actual's account grouping see no behavior change.
 */
internal fun List<Account>.chunkedByGroup(): List<AccountGroupChunk> {
    if (none { it.groupId != null }) return listOf(AccountGroupChunk(null, this))
    val grouped = groupBy { it.groupId }
    val orderedGroupIds = grouped.keys.filterNotNull()
        .sortedWith(compareBy({ grouped[it]!!.first().groupSortOrder }, { it }))
    val chunks = orderedGroupIds.map { groupId ->
        val accountsInGroup = grouped.getValue(groupId)
        AccountGroupChunk(accountsInGroup.first().groupName, accountsInGroup, groupId = groupId)
    }
    val ungrouped = grouped[null].orEmpty()
    return if (ungrouped.isEmpty()) chunks else chunks + AccountGroupChunk(null, ungrouped, groupId = null)
}

private val sampleAccountSections = listOf(
    AccountSection("On budget", listOf(
        Account("Everyday account", 48_250, "Bank"),
        Account("Cash", 3_400, "Cash"),
        Account("Savings", 86_500, "Savings"),
        Account("Credit card", -12_780, "Credit"),
    )),
    AccountSection("Off budget", listOf(
        Account("Investment account", 125_000, "Investment"),
        Account("Motorbike loan", -65_000, "Loan"),
    )),
    AccountSection("Closed accounts", listOf(
        Account("Old bank account", 0, "Bank"),
    )),
)

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AccountsScreen(
    modifier: Modifier = Modifier,
    accounts: List<Account> = sampleAccountSections.flatMap { it.accounts },
    transactions: List<Transaction> = emptyList(),
    hideDecimalPlaces: Boolean = false,
    showMonthlySummary: Boolean = true,
    onShowMonthlySummaryChange: (Boolean) -> Unit = {},
    showAccountTypeLabels: Boolean = true,
    onShowAccountTypeLabelsChange: (Boolean) -> Unit = {},
    showAccountTypeIcons: Boolean = true,
    onShowAccountTypeIconsChange: (Boolean) -> Unit = {},
    creditCards: List<CreditCardStatus> = emptyList(),
    onAccountClick: (String) -> Unit = {},
    onAllAccountsClick: () -> Unit = {},
    loadCloseOptions: suspend (Account) -> CloseAccountOptions = { CloseAccountOptions(true, emptyList()) },
    onCloseAccount: (Account, transferAccountId: String?, categoryId: String?, forced: Boolean) -> Unit = { _, _, _, _ -> },
    onReopenAccount: (Account) -> Unit = {},
    onRenameAccount: (Account, String) -> Unit = { _, _ -> },
    onChangeAccountType: (Account, String) -> Unit = { _, _ -> },
    onCreateAccount: (String, Boolean, String, String, String?) -> Unit = { _, _, _, _, _ -> },
    accountGroups: List<ActualAccountGroup> = emptyList(),
    onSetAccountGroup: (Account, String?) -> Unit = { _, _ -> },
    onReorderAccounts: () -> Unit = {},
    onSearch: () -> Unit = {},
    onSetUpBankSync: () -> Unit = {},
    onCofrinhosClick: () -> Unit = {},
    localBudget: Boolean = false,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    favoriteAccountIds: Set<String> = emptySet(),
    onFavoriteAccountChange: (String, Boolean) -> Unit = { _, _ -> },
    onFavoriteFeedback: (accountName: String, favorite: Boolean) -> Unit = { _, _ -> },
    scrollToTopRequest: Int = 0,
    hasFab: Boolean = true,
    pendingCaptureCount: Int = 0,
    onReviewCaptures: () -> Unit = {},
    /** How many transactions bank sync added that haven't been looked at, by account id (#1066). */
    newTransactionCounts: Map<String, Int> = emptyMap(),
    monthStart: MonthStartRule = MonthStartRule.CALENDAR_MONTH,
    accountsForReorder: List<ActualAccount> = emptyList(),
    onMoveAccount: (AccountReorderPlanner.AccountMove) -> Boolean = { false },
    onMoveGroup: ((AccountGroupReorderPlanner.GroupMove) -> Boolean)? = null,
    /** Optional handler for sheet moves without a local preview; falls back to [onMoveGroup]. */
    onMoveGroupFromSheet: ((AccountGroupReorderPlanner.GroupMove) -> Unit)? = null,
    onCreateGroup: ((String) -> Unit)? = null,
    onRenameGroup: ((String, String) -> Unit)? = null,
    onDeleteGroup: ((String) -> Unit)? = null,
    initialEditMode: Boolean = false,
    reorderRevision: Long = 0,
    savingOrder: Boolean = false,
    onSortAccounts: ((orderedIds: List<String>, previousIds: List<String>, message: String) -> Boolean)? = null,
    /** Prefer identity when opening a linked account: two different bank profiles can use the same display name. */
    onAccountSelected: (Account) -> Unit = { onAccountClick(it.name) },
) {
    val listState = rememberLazyListState()
    RootRequestEffect(scrollToTopRequest) { listState.animateScrollToItem(0) }
    val context = LocalContext.current
    val accountsUiPreferences = remember(context) {
        context.applicationContext.getSharedPreferences("budget_ui_preferences", android.content.Context.MODE_PRIVATE)
    }
    val activeBudgetId = remember(context) { ActiveBudgetStore(context).budgetId ?: "no-budget" }
    val collapsedSectionsKey = "collapsed_account_sections_$activeBudgetId"
    var collapsedSections by remember(activeBudgetId) {
        mutableStateOf(
            accountsUiPreferences.getStringSet(collapsedSectionsKey, setOf("Closed accounts")).orEmpty().toSet(),
        )
    }
    fun saveCollapsedSections(value: Set<String>) {
        collapsedSections = value
        accountsUiPreferences.edit().putStringSet(collapsedSectionsKey, value).apply()
    }
    val collapsedGroupsKey = "collapsed_account_groups_$activeBudgetId"
    var collapsedGroups by remember(activeBudgetId) {
        mutableStateOf(
            accountsUiPreferences.getStringSet(collapsedGroupsKey, emptySet()).orEmpty().toSet(),
        )
    }
    fun saveCollapsedGroups(value: Set<String>) {
        collapsedGroups = value
        accountsUiPreferences.edit().putStringSet(collapsedGroupsKey, value).apply()
    }
    var selectedAccount by remember { mutableStateOf<Account?>(null) }
    var showAddSheet by remember { mutableStateOf(false) }
    var showNewAccountDialog by remember { mutableStateOf(false) }
    var accountMenuExpanded by remember { mutableStateOf(false) }
    var isEditMode by rememberSaveable { mutableStateOf(initialEditMode) }
    var showManageGroupsSheet by remember { mutableStateOf(false) }
    val accountIconEditor = LocalAccountIconEditor.current
    var editingIconAccountId by rememberSaveable(accountIconEditor?.budgetId) { mutableStateOf<String?>(null) }
    var renamingAccount by remember { mutableStateOf<Account?>(null) }
    var closingAccount by remember { mutableStateOf<Account?>(null) }
    var changingTypeAccount by remember { mutableStateOf<Account?>(null) }
    var changingGroupAccount by remember { mutableStateOf<Account?>(null) }
    var pendingSort by remember { mutableStateOf<PendingAccountSort?>(null) }

    BackHandler(enabled = isEditMode) {
        isEditMode = false
    }

    val reorderAccounts = remember(accountsForReorder, accounts) {
        if (accountsForReorder.isNotEmpty()) {
            accountsForReorder
        } else {
            accounts.mapIndexed { index, account ->
                ActualAccount(
                    id = account.id,
                    name = account.name,
                    type = ActualAccountType.fromDatabase(account.type),
                    offBudget = account.offBudget,
                    closed = account.closed,
                    sortOrder = (index + 1).toDouble(),
                    balanceCents = account.balanceCents,
                    clearedCents = account.clearedCents,
                    unclearedCents = account.unclearedCents,
                    reconciledCents = account.reconciledCents,
                    groupId = account.groupId,
                )
            }
        }
    }
    // Otherwise this re-filters the whole account list on every recomposition of this screen
    // (e.g. opening the overflow menu or selecting an account), not just when `accounts` changes.
    val accountSections = remember(accounts, favoriteAccountIds) {
        listOf(
            AccountSection("Favorites", accounts.filter { it.id in favoriteAccountIds && !it.closed }),
            AccountSection("On budget", accounts.filter { !it.offBudget && !it.closed }),
            AccountSection("Off budget", accounts.filter { it.offBudget && !it.closed }),
            AccountSection("Closed accounts", accounts.filter { it.closed }),
        ).filter { it.accounts.isNotEmpty() }
    }
    val sectionGroupChunks = remember(accountSections) {
        accountSections.associate { section ->
            val chunks = if (section.title == "Favorites") {
                listOf(AccountGroupChunk(null, section.accounts))
            } else {
                section.accounts.chunkedByGroup()
            }
            section.title to chunks
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        ActuaScreenHeader(
            title = if (isEditMode) stringResource(R.string.g080_ac_reorder) else stringResource(R.string.navigation_accounts),
            onBack = if (isEditMode) { { isEditMode = false } } else null,
        ) {
            if (isEditMode) {
                if (onCreateGroup != null || onMoveGroup != null) {
                    IconButton(onClick = { showManageGroupsSheet = true }) {
                        Icon(Icons.Outlined.Folder, contentDescription = stringResource(R.string.g080_ac_manage_groups))
                    }
                }
                TextButton(onClick = { isEditMode = false }) {
                    Text(stringResource(R.string.ui_done))
                }
            } else {
                Surface(
                    // Flat drops the tinted, raised pill behind the header actions.
                    shape = MaterialTheme.shapes.extraLarge,
                    // The same bare actions as every other screen's header.
                    color = androidx.compose.ui.graphics.Color.Transparent,
                    tonalElevation = if (isFlatLayout()) 0.dp else 2.dp,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (pendingCaptureCount > 0) PendingCapturesButton(pendingCaptureCount, onReviewCaptures)
                        IconButton(onClick = onSearch) {
                            Icon(Icons.Outlined.Search, contentDescription = stringResource(R.string.ui_search_groschen))
                        }
                        IconButton(onClick = { showAddSheet = true }) {
                            Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.account_add))
                        }
                        Box {
                            IconButton(onClick = { accountMenuExpanded = true }) {
                                Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.g080_ac_options))
                            }
                            // Styled and folded like the Budget menu: display switches, then the list's own tools.
                            var listToolsExpanded by remember(accountMenuExpanded) { mutableStateOf(false) }
                            ActuaRaisedDropdownMenu(
                                expanded = accountMenuExpanded,
                                onDismissRequest = { accountMenuExpanded = false },
                            ) {
                                ActuaMenuItem(stringResource(R.string.cofrinhos_title), Icons.Outlined.Savings) {
                                    accountMenuExpanded = false
                                    onCofrinhosClick()
                                }
                                HorizontalDivider()
                                ActuaSwitchMenuItem(
                                    label = stringResource(R.string.g080_ac_monthly),
                                    checked = showMonthlySummary,
                                    onCheckedChange = onShowMonthlySummaryChange,
                                    icon = Icons.Outlined.CalendarMonth,
                                )
                                ActuaSwitchMenuItem(
                                    label = stringResource(R.string.account_show_icons),
                                    checked = showAccountTypeIcons,
                                    onCheckedChange = onShowAccountTypeIconsChange,
                                    icon = Icons.Outlined.Category,
                                )
                                ActuaSwitchMenuItem(
                                    label = stringResource(R.string.account_show_type_labels),
                                    checked = showAccountTypeLabels,
                                    onCheckedChange = onShowAccountTypeLabelsChange,
                                    icon = Icons.Outlined.AccountBalance,
                                )
                                HorizontalDivider()
                                ActuaExpandableMenuItem(
                                    label = stringResource(R.string.account_order_menu_section),
                                    icon = Icons.Outlined.AccountBalance,
                                    expanded = listToolsExpanded,
                                    onToggle = { listToolsExpanded = !listToolsExpanded },
                                )
                                if (listToolsExpanded) {
                                    ActuaMenuItem(stringResource(R.string.g080_ac_reorder), Icons.Outlined.SwapVert, indented = true) {
                                        accountMenuExpanded = false
                                        isEditMode = true
                                        onReorderAccounts()
                                    }
                                    ActuaMenuItem(stringResource(R.string.g080_ac_expand_all), Icons.Outlined.UnfoldMore, indented = true) {
                                        saveCollapsedSections(emptySet())
                                        saveCollapsedGroups(emptySet())
                                        accountMenuExpanded = false
                                    }
                                    ActuaMenuItem(stringResource(R.string.g080_ac_collapse_all), Icons.Outlined.UnfoldLess, indented = true) {
                                        saveCollapsedSections(accountSections.mapTo(mutableSetOf()) { it.title })
                                        accountMenuExpanded = false
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isEditMode) {
            ReorderAccountsContent(
                accounts = reorderAccounts,
                onMoveAccount = onMoveAccount,
                reorderRevision = reorderRevision,
                savingOrder = savingOrder,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                groups = accountGroups,
                onMoveGroup = onMoveGroup,
                onMoveGroupFromSheet = onMoveGroupFromSheet,
                onCreateGroup = onCreateGroup,
                onRenameGroup = onRenameGroup,
                onDeleteGroup = onDeleteGroup,
                showManageGroupsSheet = showManageGroupsSheet,
                onDismissManageGroupsSheet = { showManageGroupsSheet = false },
                contentPadding = PaddingValues(bottom = bottomContentInset(hasFab)),
                onSortAccounts = onSortAccounts,
            )
        } else {
            // Otherwise this is a linear scan repeated per visible row, per recomposition
            // (O(accounts x creditCards) overall), instead of a single O(creditCards) pass.
            val creditCardByAccountId = remember(creditCards) { creditCards.associateBy { it.accountId } }

            val haptics = com.azimulkabir.actua.ui.components.rememberActuaHaptics()
            PullToRefreshBox(isRefreshing = isRefreshing, onRefresh = { haptics.refresh(); onRefresh() }, modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomContentInset(hasFab)),
                ) {
                    if (localBudget && accounts.isEmpty()) {
                        item { FirstAccountCard(onManual = { showNewAccountDialog = true }, onPluggy = onSetUpBankSync) }
                    } else {
                        item { AccountsSummary(accounts, transactions, onAllAccountsClick, hideDecimalPlaces, showMonthlySummary, monthStart) }
                        if (accounts.any { !it.closed && (it.isCofrinho || it.bankSyncSource == "pluggyai") }) item("cofrinhos-shortcut") {
                            TextButton(onClick = onCofrinhosClick,
                                modifier = Modifier.padding(horizontal = Spacing.screenHorizontal)) {
                                Icon(Icons.Outlined.Savings, contentDescription = null)
                                Spacer(Modifier.width(Spacing.sm))
                                Text(stringResource(R.string.cofrinhos_title))
                            }
                        }
                    }
                    accountSections.forEach { section ->
                        val collapsed = section.title in collapsedSections
                        // Long-press sorts On budget and Off budget (#1969); Favorites and Closed have no sort.
                        val sortableAccounts = if (onSortAccounts != null && section.title in SORTABLE_SECTIONS) {
                            val byId = reorderAccounts.associateBy { it.id }
                            sectionGroupChunks[section.title].orEmpty().flatMap { it.accounts }.mapNotNull { byId[it.id] }
                        } else emptyList()
                        stickyHeader(key = "account-header-${section.title}") {
                            AccountSectionHeader(
                                section = section,
                                collapsed = collapsed,
                                hideDecimalPlaces = hideDecimalPlaces,
                                sortableAccounts = sortableAccounts,
                                onSort = { key -> pendingSort = PendingAccountSort(section.title, key, sortableAccounts) },
                                onClick = {
                                    saveCollapsedSections(
                                        if (collapsed) collapsedSections - section.title
                                        else collapsedSections + section.title,
                                    )
                                },
                            )
                        }
                        val groupChunks = sectionGroupChunks[section.title].orEmpty()
                        groupChunks.forEachIndexed { chunkIndex, chunk ->
                            val hasGroupHeader = chunk.groupId != null || groupChunks.size > 1
                            // Persist by identity, not a mutable or non-unique display name.
                            val groupKey = "${section.title}-${chunk.groupId.orEmpty()}"
                            val isGroupCollapsed = groupKey in collapsedGroups
                            if (hasGroupHeader) {
                                item(key = "account-group-$groupKey") {
                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = !collapsed,
                                        enter = fadeIn(tween(180)),
                                        exit = fadeOut(tween(120)),
                                    ) {
                                        AccountGroupHeader(
                                            groupName = chunk.groupName?.takeIf { it.isNotBlank() } ?: stringResource(
                                                if (chunk.groupId == null) R.string.g080_ac_ungrouped else R.string.g080_ac_unnamed_group,
                                            ),
                                            totalCents = chunk.totalCents,
                                            collapsed = isGroupCollapsed,
                                            hideDecimalPlaces = hideDecimalPlaces,
                                            isFirstGroup = chunkIndex == 0,
                                            onClick = {
                                                saveCollapsedGroups(
                                                    if (isGroupCollapsed) collapsedGroups - groupKey
                                                    else collapsedGroups + groupKey,
                                                )
                                            },
                                        )
                                    }
                                }
                            }
                            itemsIndexed(chunk.accounts, key = { _, account -> "${section.title}-${account.id}" }) { index, account ->
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = !collapsed && (!hasGroupHeader || !isGroupCollapsed),
                                    enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { -it / 3 },
                                    exit = fadeOut(tween(120)) + slideOutVertically(tween(180)) { -it / 3 },
                                ) {
                                    AccountRow(
                                        account = account,
                                        creditCard = creditCardByAccountId[account.id],
                                        position = GroupPosition.of(index, chunk.accounts.size),
                                        onClick = { onAccountSelected(account) },
                                        onLongClick = { selectedAccount = account },
                                        hideDecimalPlaces = hideDecimalPlaces,
                                        newTransactions = newTransactionCounts[account.id] ?: 0,
                                        showTypeIcon = showAccountTypeIcons,
                                        showTypeLabel = showAccountTypeLabels,
                                    )
                                }
                            }
                        }
                    }
                    // The Transaction button's clearance already ends the list, so the spacer would double the gap above it.
                    if (!hasFab) item { Spacer(Modifier.height(20.dp)) }
                }
            }
        }
    }

    selectedAccount?.let { account ->
        AccountActionsSheet(
            account = account,
            onDismiss = { selectedAccount = null },
            onViewTransactions = { selectedAccount = null; onAccountSelected(account) },
            onRename = { selectedAccount = null; renamingAccount = account },
            onChangeType = { selectedAccount = null; changingTypeAccount = account },
            onChangeIcon = if (accountIconEditor != null && !account.closed) {
                { selectedAccount = null; editingIconAccountId = account.id }
            } else null,
            onChangeGroup = { selectedAccount = null; changingGroupAccount = account },
            onClose = {
                selectedAccount = null
                if (account.closed) onReopenAccount(account) else closingAccount = account
            },
            favorite = account.id in favoriteAccountIds,
            onFavoriteChange = {
                onFavoriteAccountChange(account.id, it)
                onFavoriteFeedback(account.name, it)
            },
        )
    }
    closingAccount?.let { account ->
        CloseAccountSheet(
            account = account,
            accounts = accounts,
            hideDecimalPlaces = hideDecimalPlaces,
            loadOptions = loadCloseOptions,
            onDismiss = { closingAccount = null },
            onClose = { transferAccountId, categoryId ->
                closingAccount = null; onCloseAccount(account, transferAccountId, categoryId, false)
            },
            onForceClose = { closingAccount = null; onCloseAccount(account, null, null, true) },
        )
    }
    if (showAddSheet) AddAccountSheet(
        localBudget = localBudget,
        onDismiss = { showAddSheet = false },
        onCreateLocal = { showAddSheet = false; showNewAccountDialog = true },
        onSetUpBankSync = { showAddSheet = false; onSetUpBankSync() },
    )
    if (showNewAccountDialog) NewAccountDialog(
        accountGroups = accountGroups,
        onDismiss = { showNewAccountDialog = false },
    ) { name, offBudget, balance, type, groupId ->
        onCreateAccount(name, offBudget, balance, type, groupId); showNewAccountDialog = false
    }
    renamingAccount?.let { account ->
        RenameDialog(
            "Rename account", account.name,
            onDismiss = { renamingAccount = null },
            onSave = { name -> onRenameAccount(account, name); renamingAccount = null },
            extraAction = if (accountIconEditor != null && !account.closed) {
                {
                    TextButton(onClick = { editingIconAccountId = account.id }) {
                        Text(stringResource(R.string.account_icon))
                    }
                }
            } else null,
        )
    }
    editingIconAccountId?.takeIf { id -> accounts.any { it.id == id && !it.closed } }?.let { id ->
        EditAccountIconSheet(id, onDismiss = { editingIconAccountId = null })
    }
    changingTypeAccount?.let { account -> ChangeAccountTypeDialog(account.name, account.type,
        onDismiss = { changingTypeAccount = null },
        onSave = { type -> onChangeAccountType(account, type); changingTypeAccount = null }) }
    pendingSort?.let { sort ->
        AccountSortDialog(sort, onDismiss = { pendingSort = null }) { orderedIds, previousIds, message ->
            pendingSort = null
            onSortAccounts?.invoke(orderedIds, previousIds, message)
        }
    }
    changingGroupAccount?.let { account ->
        ChangeAccountGroupDialog(
            accountName = account.name,
            currentGroupId = account.groupId,
            accountGroups = accountGroups,
            onDismiss = { changingGroupAccount = null },
            onSave = { groupId ->
                onSetAccountGroup(account, groupId)
                changingGroupAccount = null
            },
        )
    }
}

@Composable
private fun AccountsSummary(
    accounts: List<Account>,
    transactions: List<Transaction>,
    onClick: () -> Unit,
    hideDecimalPlaces: Boolean,
    showMonthlySummary: Boolean,
    monthStart: MonthStartRule = MonthStartRule.CALENDAR_MONTH,
) {
    val locale = LocalConfiguration.current.locales[0]
    val total = accounts.sumOf { it.balanceCents }
    // Skip the full-transaction-list scan and calculator entirely when the summary isn't shown,
    // and otherwise only recompute it when `transactions` actually changes, not on every
    // recomposition of this row (e.g. opening the overflow menu elsewhere on the screen).
    val summary = if (showMonthlySummary) {
        remember(transactions, accounts, monthStart) {
            val (monthTransactions, period) = filterTransactionsForSummary(transactions, monthStart)
            AccountMonthlySummaryCalculator.calculate(monthTransactions) to period
        }
    } else null
    val totalText = if (accounts.isEmpty()) stringResource(R.string.panel_state_not_reported) else formatMoneyCents(total, hideDecimalPlaces)
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.sm)) {
        HeroSlab(Modifier.padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.sm), onClick) {
            HeroFigure(stringResource(R.string.g080_ac_ledger_total), totalText)
            Text(stringResource(R.string.budget_all_transactions) + " ›", style = MaterialTheme.typography.bodyMedium)
        }
        if (summary != null) {
            val (stats, period) = summary
            ActuaSectionCard {
                Column(Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md)) {
                    Text(
                        if (period != null) {
                            "${formatDate(period.start)} – ${formatDate(period.endInclusive)}"
                        } else {
                            java.text.SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(locale, "yMMMM"), locale).format(java.util.Date())
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("accountSummaryPeriod"),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        SummaryStat(stringResource(R.string.home_income), stats.incomeCents, hideDecimalPlaces = hideDecimalPlaces)
                        SummaryStat(stringResource(R.string.home_expenses), stats.expenseCents, Alignment.CenterHorizontally, hideDecimalPlaces)
                        SummaryStat(stringResource(R.string.money_pending_net), stats.netCents, Alignment.End, hideDecimalPlaces)
                    }
                    if (stats.pending.count > 0) Text(
                        stringResource(R.string.attention_uncategorized, stats.pending.count),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = Spacing.sm).testTag("accountSummaryPending"),
                    )
                }
            }
        }
    }
}

@Composable
internal fun accountBalanceColor(cents: Long) = when {
    // Money at rest is not good news or bad news: only a debt gets a color,
    // unless the user asked for the accent on amounts.
    cents > 0 -> accentSuccessColor(MaterialTheme.colorScheme.primary) ?: MaterialTheme.colorScheme.onSurface
    cents < 0 -> MaterialTheme.colorScheme.danger
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
private fun SummaryStat(label: String, amount: Long, alignment: Alignment.Horizontal = Alignment.Start,
    hideDecimalPlaces: Boolean, modifier: Modifier = Modifier) {
    Column(horizontalAlignment = alignment, modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        MonetaryText(amount, hideDecimalPlaces)
    }
}

/** Sticky section label with its total; it keeps the page background so rows don't show through. */
@Composable
private fun AccountSectionHeader(section: AccountSection, collapsed: Boolean,
    hideDecimalPlaces: Boolean, onClick: () -> Unit,
    sortableAccounts: List<ActualAccount> = emptyList(),
    onSort: (AccountSort.Key) -> Unit = {}) {
    val rotation by animateFloatAsState(if (collapsed) -90f else 0f, tween(220), label = "account section")
    val total = section.accounts.sumOf { it.balanceCents }
    val sectionLabel = when (section.title) {
        "Favorites" -> stringResource(R.string.budget_favorites)
        "On budget" -> stringResource(R.string.account_on_budget)
        "Off budget" -> stringResource(R.string.entity_off_budget)
        "Closed accounts" -> stringResource(R.string.account_closed_list)
        else -> section.title
    }
    val canSort = sortableAccounts.size > 1
    var sortMenuExpanded by remember { mutableStateOf(false) }
    val flat = isFlatLayout()
    Surface(color = MaterialTheme.colorScheme.background) {
        Box {
        Row(
            // Same rounded press area, padding and thickness as the Budget tab's group headers; in the
            // Flat layout, the same full-width band as the edge-to-edge Budget table's headers.
            modifier = Modifier.fillMaxWidth()
                .then(
                    if (flat) Modifier.background(actuaFlatBandColor())
                    else Modifier.padding(start = Spacing.screenHorizontal, end = Spacing.screenHorizontal, top = Spacing.md)
                        .clip(MaterialTheme.shapes.large),
                )
                .combinedClickable(
                    role = Role.Button,
                    onClick = onClick,
                    onLongClickLabel = if (canSort) stringResource(R.string.account_order_section_options, sectionLabel) else null,
                    onLongClick = if (canSort) ({ sortMenuExpanded = true }) else null,
                )
                // End inset matches an account row (4dp + its 24dp chevron) so the totals line up with
                // the balances below them.
                .padding(start = Spacing.lg, end = Spacing.xs, top = Spacing.sm, bottom = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(sectionLabel, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).semantics { heading() })
            MonetaryText(total, hideDecimalPlaces, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Icon(Icons.Outlined.KeyboardArrowDown,
                contentDescription = stringResource(if (collapsed) R.string.home_expand_section else R.string.home_collapse_section, sectionLabel),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.rotate(rotation))
        }
        DropdownMenu(expanded = sortMenuExpanded, onDismissRequest = { sortMenuExpanded = false }) {
            AccountSortMenuItems(sortableAccounts) { key -> sortMenuExpanded = false; onSort(key) }
        }
        }
    }
}

private val SORTABLE_SECTIONS = setOf("On budget", "Off budget")

/**
 * Collapsible label, total, and chevron for an Actual account group nested inside an on/off-budget section.
 */
@Composable
private fun AccountGroupHeader(
    groupName: String,
    totalCents: Long,
    collapsed: Boolean,
    hideDecimalPlaces: Boolean,
    isFirstGroup: Boolean = false,
    onClick: () -> Unit,
) {
    val rotation by animateFloatAsState(if (collapsed) -90f else 0f, tween(220), label = "account group")
    val flat = isFlatLayout()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = if (flat) 0.dp else Spacing.screenHorizontal,
                end = if (flat) 0.dp else Spacing.screenHorizontal,
                top = if (isFirstGroup) Spacing.xs else Spacing.md,
            )
            .clip(if (flat) RectangleShape else MaterialTheme.shapes.large)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = Spacing.lg, end = Spacing.xs, top = Spacing.sm, bottom = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            groupName,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        MonetaryText(
            totalCents,
            hideDecimalPlaces,
            modifier = Modifier.padding(start = Spacing.sm),
            color = accountBalanceColor(totalCents),
        )
        Icon(
            Icons.Outlined.KeyboardArrowDown,
            contentDescription = stringResource(if (collapsed) R.string.home_expand_section else R.string.home_collapse_section, com.azimulkabir.actua.util.PrivacyText.mask(groupName)),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.rotate(rotation),
        )
    }
}

internal const val ACCOUNT_EMOJI_ICON_TAG = "account-emoji-icon"
internal const val ACCOUNT_TYPE_ICON_TAG = "account-type-icon"

/** Display-only icon for an account row, from its credit-card status or free-text Actual account type. */
internal fun accountTypeIcon(type: String, isCreditCard: Boolean): ImageVector {
    val normalized = type.lowercase()
    return when {
        isCreditCard || "credit" in normalized -> Icons.Outlined.CreditCard
        "saving" in normalized -> Icons.Outlined.Savings
        "invest" in normalized -> Icons.AutoMirrored.Outlined.TrendingUp
        "mortgage" in normalized -> Icons.Outlined.Home
        "debt" in normalized || "loan" in normalized -> Icons.AutoMirrored.Outlined.ReceiptLong
        "cash" in normalized -> Icons.Outlined.Payments
        else -> Icons.Outlined.AccountBalance
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AccountRow(
    account: Account,
    creditCard: CreditCardStatus?,
    position: GroupPosition,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    hideDecimalPlaces: Boolean,
    newTransactions: Int = 0,
    showTypeIcon: Boolean = true,
    showTypeLabel: Boolean = true,
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val nameStyle = MaterialTheme.typography.bodyLarge
    val icon = resolveAccountIcon(showTypeIcon, LocalAccountEmojis.current[account.id], account.type, creditCard != null)
    val iconSize = if (icon != null) accountIconSize(nameStyle) else 0.dp
    ActuaGroupedItem(
        position = position,
        dividerInset = if (icon != null) Spacing.lg + iconSize + Spacing.lg else Spacing.lg,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .heightIn(min = Sizes.compactRowMinHeight)
                .combinedClickable(role = Role.Button, onClickLabel = stringResource(R.string.g080_ac_open_account),
                    onClick = onClick, onLongClickLabel = stringResource(R.string.g080_ac_actions), onLongClick = onLongClick)
                .padding(start = Spacing.lg, end = Spacing.xs, top = Spacing.sm, bottom = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                AccountIconGlyph(
                    icon, nameStyle, iconSize, tint = muted,
                    modifier = Modifier.testTag(if (icon !is AccountIcon.Type) ACCOUNT_EMOJI_ICON_TAG else ACCOUNT_TYPE_ICON_TAG),
                )
                Spacer(Modifier.width(Spacing.lg))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(account.name, style = nameStyle)
                if (newTransactions > 0) Text(newBankTransactionsLabel(newTransactions),
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                val subtitle = creditCard?.let { "${it.cycle.dueShortSummary(dueDate = it.pendingStatementDue()?.dueDate)} · ${formatMoneyCents(it.cycleSpendCents, hideDecimalPlaces)}" }
                    ?: if (showTypeLabel) com.azimulkabir.actua.ui.components.accountTypeLabel(account.type) else null
                if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = muted)
                val bankAmount = account.lastSyncedBalanceCents
                if (bankAmount != null && com.azimulkabir.actua.ui.transactions.bankBalanceDifference(account) != null) {
                    Text(
                        stringResource(
                            if (account.bankReportsUsedLimit) R.string.g080_ac_bank_used_limit else R.string.bank_balance_bank_line,
                            formatMoneyCents(bankAmount, hideDecimalPlaces),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }
            MonetaryText(
                account.balanceCents,
                hideDecimalPlaces,
                modifier = Modifier.padding(start = Spacing.sm),
                color = accountBalanceColor(account.balanceCents),
            )
            Icon(Icons.Outlined.ChevronRight, contentDescription = com.azimulkabir.actua.util.PrivacyText.mask(account.name), tint = muted)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountActionsSheet(
    account: Account,
    onDismiss: () -> Unit,
    onViewTransactions: () -> Unit,
    onRename: () -> Unit,
    onChangeType: () -> Unit,
    onChangeIcon: (() -> Unit)?,
    onChangeGroup: () -> Unit,
    onClose: () -> Unit,
    favorite: Boolean,
    onFavoriteChange: (Boolean) -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        ActuaSheetContent {
            ActuaSheetTitle(account.name)
            ActuaSheetCard {
                AccountSheetAction(
                    if (favorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    stringResource(if (favorite) R.string.fs_remove_from_favorites else R.string.fs_add_to_favorites),
                    onClick = { onFavoriteChange(!favorite) },
                )
                ActuaCardDivider()
                AccountSheetAction(Icons.AutoMirrored.Outlined.ReceiptLong, stringResource(R.string.ui_view_transactions), onViewTransactions)
                ActuaCardDivider()
                AccountSheetAction(Icons.Outlined.Edit, "Rename account", onRename)
                if (onChangeIcon != null) {
                    ActuaCardDivider()
                    AccountSheetAction(Icons.Outlined.EmojiEmotions, stringResource(R.string.account_icon), onChangeIcon)
                }
                ActuaCardDivider()
                AccountSheetAction(Icons.Outlined.Category, "Change account type", onChangeType)
                ActuaCardDivider()
                AccountSheetAction(Icons.Outlined.Folder, "Change account group", onChangeGroup)
            }
            ActuaSheetCard {
                AccountSheetAction(
                    if (account.closed) Icons.Outlined.LockOpen else Icons.Outlined.Lock,
                    if (account.closed) "Reopen account" else "Close account",
                    onClose,
                    destructive = !account.closed,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddAccountSheet(localBudget: Boolean, onDismiss: () -> Unit, onCreateLocal: () -> Unit, onSetUpBankSync: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        ActuaSheetContent {
            ActuaSheetTitle(stringResource(R.string.account_add))
            ActuaSheetCard {
                AccountSheetAction(Icons.Outlined.AccountBalanceWallet, stringResource(R.string.account_manual), onCreateLocal)
                ActuaCardDivider()
                AccountSheetAction(Icons.Outlined.Sync, stringResource(if (localBudget) R.string.account_connect_pluggy else R.string.fs_bank_sync_title), onSetUpBankSync)
            }
        }
    }
}

/** An icon action row in a sheet card; [destructive] actions use the error color. */
@Composable
private fun AccountSheetAction(icon: ImageVector, label: String, onClick: () -> Unit, destructive: Boolean = false) {
    ActuaSheetAction(label, onClick = onClick, icon = icon, destructive = destructive)
}

/** "3 new from bank sync": an account's unseen synced transactions (#1066). */
@Composable
internal fun newBankTransactionsLabel(count: Int): String = stringResource(R.string.account_new_from_sync, newBankTransactionsCount(count))

/** The list of new rows is capped, so a full one says "200+", not that 200 were imported. */
internal fun newBankTransactionsCount(count: Int): String =
    if (count >= com.azimulkabir.actua.data.bank.MAX_NEW_BANK_TRANSACTIONS_PER_ACCOUNT) "$count+" else count.toString()

/** The badge text for [count] pending captures: the count, capped at "99+". */
internal fun pendingCaptureBadge(count: Int): String = if (count > 99) "99+" else count.toString()

/** Opens the capture review queue; shown only while captured transactions wait to be imported (#1050). */
@Composable
private fun PendingCapturesButton(count: Int, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        // The icon's description already says the count, so TalkBack reads it once.
        BadgedBox(badge = { Badge(Modifier.clearAndSetSemantics {}) { Text(pendingCaptureBadge(count)) } }) {
            Icon(
                Icons.Outlined.MoveToInbox,
                contentDescription = "Review $count captured transaction${if (count == 1) "" else "s"}",
            )
        }
    }
}
