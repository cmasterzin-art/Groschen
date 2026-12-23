package com.azimulkabir.actua.ui.accounts

import com.azimulkabir.actua.ui.theme.actuaButtonShape
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.layout.PinnableContainer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.R
import com.azimulkabir.actua.ui.navigation.floatingBarClearance
import com.azimulkabir.actua.data.budget.AccountDragReorder
import com.azimulkabir.actua.data.budget.AccountReorderPlanner
import com.azimulkabir.actua.data.budget.AccountGroupReorderPlanner
import com.azimulkabir.actua.data.budget.AccountSort
import com.azimulkabir.actua.data.budget.ReorderChunk
import com.azimulkabir.actua.data.budget.model.ActualAccount
import com.azimulkabir.actua.data.budget.model.ActualAccountGroup
import com.azimulkabir.actua.ui.components.CategoryIconLabel
import com.azimulkabir.actua.ui.components.ActuaGroupedItem
import com.azimulkabir.actua.ui.components.ActuaScreenHeader
import com.azimulkabir.actua.ui.components.GroupPosition
import com.azimulkabir.actua.ui.components.RenameDialog
import com.azimulkabir.actua.ui.components.dragReorderHandle
import com.azimulkabir.actua.ui.components.longPressDragReorder
import com.azimulkabir.actua.ui.components.rememberActuaHaptics
import com.azimulkabir.actua.ui.components.rememberReorderListDrag
import com.azimulkabir.actua.ui.theme.Spacing

private const val ROW_HEIGHT_DP = 56
private const val CLOSED_SECTION_TITLE = "Closed accounts"
private const val ACCOUNT_KEY_PREFIX = "account:"

private fun accountKey(accountId: String) = ACCOUNT_KEY_PREFIX + accountId

/** A quick sort waiting for confirmation: [label] names the section or group, [accounts] in their current order. */
internal data class PendingAccountSort(val label: String, val key: AccountSort.Key, val accounts: List<ActualAccount>)

/**
 * The displayed accounts with [orderedIds] filling the places those accounts hold now, regrouped into
 * chunks. Accounts keep their groups, so a section sort orders each of its groups.
 */
internal fun sortedReorderChunks(
    chunks: List<ReorderChunk>,
    orderedIds: List<String>,
    groups: List<ActualAccountGroup>,
): List<ReorderChunk> {
    val displayed = chunks.flatMap { it.accounts }
    val byId = displayed.associateBy { it.id }
    val members = orderedIds.toSet()
    val queue = ArrayDeque(orderedIds.mapNotNull { byId[it] })
    val reordered = displayed.map { if (it.id in members && queue.isNotEmpty()) queue.removeFirst() else it }
    return buildReorderChunks(reordered, groups)
}

/** Splits accounts into section chunks, then splits each section by account group, mirroring AccountsScreen. */
internal fun buildReorderChunks(accounts: List<ActualAccount>, groups: List<ActualAccountGroup>): List<ReorderChunk> {
    val groupsById = groups.associateBy { it.id }
    val sections = listOf(
        "On budget" to accounts.filter { !it.offBudget && !it.closed },
        "Off budget" to accounts.filter { it.offBudget && !it.closed },
        CLOSED_SECTION_TITLE to accounts.filter { it.closed },
    ).filter { (_, sectionAccounts) -> sectionAccounts.isNotEmpty() }

    return sections.flatMap { (title, sectionAccounts) ->
        if (sectionAccounts.none { it.groupId != null }) {
            listOf(ReorderChunk(title, null, sectionAccounts, groupId = null))
        } else {
            val grouped = sectionAccounts.groupBy { it.groupId }
            val orderedGroupIds = grouped.keys.filterNotNull()
                .sortedWith(compareBy({ groupsById[it]?.sortOrder ?: 0.0 }, { it }))
            val groupChunks = orderedGroupIds.map { groupId ->
                ReorderChunk(title, groupsById[groupId]?.name ?: "Group", grouped.getValue(groupId), groupId = groupId)
            }
            val ungrouped = grouped[null].orEmpty()
            if (ungrouped.isEmpty()) groupChunks else groupChunks + ReorderChunk(title, null, ungrouped, groupId = null)
        }
    }
}

/** Each account's 1-based position within its section, counted across all of that section's groups. */
internal fun serialsBySection(chunks: List<ReorderChunk>): Map<String, Int> {
    val serials = mutableMapOf<String, Int>()
    chunks.groupBy { it.sectionTitle }.forEach { (_, sectionChunks) ->
        var position = 1
        sectionChunks.forEach { chunk -> chunk.accounts.forEach { serials[it.id] = position++ } }
    }
    return serials
}

/** Dedicated drag-to-reorder screen for the accounts list (issue #597, grouping/collapsing in #617). */
@Composable
fun ReorderAccountsScreen(
    accounts: List<ActualAccount>,
    onBack: () -> Unit,
    onMoveAccount: (AccountReorderPlanner.AccountMove) -> Boolean,
    modifier: Modifier = Modifier,
    groups: List<ActualAccountGroup> = emptyList(),
    onMoveGroup: ((AccountGroupReorderPlanner.GroupMove) -> Boolean)? = null,
    /** Optional handler for sheet moves without a local preview; falls back to [onMoveGroup]. */
    onMoveGroupFromSheet: ((AccountGroupReorderPlanner.GroupMove) -> Unit)? = null,
    onCreateGroup: ((String) -> Unit)? = null,
    onRenameGroup: ((String, String) -> Unit)? = null,
    onDeleteGroup: ((String) -> Unit)? = null,
    reorderRevision: Long = 0,
    savingOrder: Boolean = false,
    onSortAccounts: ((orderedIds: List<String>, previousIds: List<String>, message: String) -> Boolean)? = null,
) {
    var showManageGroupsSheet by remember { mutableStateOf(false) }

    Column(modifier.fillMaxSize()) {
        ActuaScreenHeader(title = "Reorder Accounts", onBack = onBack) {
            if (onCreateGroup != null || onMoveGroup != null) {
                IconButton(onClick = { showManageGroupsSheet = true }) {
                    Icon(Icons.Outlined.Folder, contentDescription = "Manage account groups")
                }
            }
        }
        ReorderAccountsContent(
            accounts = accounts,
            onMoveAccount = onMoveAccount,
            reorderRevision = reorderRevision,
            savingOrder = savingOrder,
            modifier = Modifier.weight(1f),
            groups = groups,
            onMoveGroup = onMoveGroup,
            onMoveGroupFromSheet = onMoveGroupFromSheet,
            onCreateGroup = onCreateGroup,
            onRenameGroup = onRenameGroup,
            onDeleteGroup = onDeleteGroup,
            showManageGroupsSheet = showManageGroupsSheet,
            onDismissManageGroupsSheet = { showManageGroupsSheet = false },
            contentPadding = PaddingValues(bottom = floatingBarClearance() + Spacing.xl),
            onSortAccounts = onSortAccounts,
        )
    }
}

/** In-place accounts reorder list content with drag-and-drop and up/down movement. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReorderAccountsContent(
    accounts: List<ActualAccount>,
    onMoveAccount: (AccountReorderPlanner.AccountMove) -> Boolean,
    modifier: Modifier = Modifier,
    groups: List<ActualAccountGroup> = emptyList(),
    onMoveGroup: ((AccountGroupReorderPlanner.GroupMove) -> Boolean)? = null,
    /**
     * Saves a group move made from the manage-groups sheet. Unlike [onMoveGroup] it reports no result
     * because the sheet never shows a move optimistically, so the write can run off the main thread.
     * Falls back to [onMoveGroup] when null.
     */
    onMoveGroupFromSheet: ((AccountGroupReorderPlanner.GroupMove) -> Unit)? = null,
    onCreateGroup: ((String) -> Unit)? = null,
    onRenameGroup: ((String, String) -> Unit)? = null,
    onDeleteGroup: ((String) -> Unit)? = null,
    reorderRevision: Long = 0,
    savingOrder: Boolean = false,
    showManageGroupsSheet: Boolean = false,
    onDismissManageGroupsSheet: () -> Unit = {},
    contentPadding: PaddingValues = PaddingValues(bottom = Spacing.xl),
    /**
     * Saves a quick sort or its undo: the accounts in `orderedIds` take the places they hold now. Shows
     * `message` with an Undo action that saves `previousIds`. Returns false when the save was not accepted.
     */
    onSortAccounts: ((orderedIds: List<String>, previousIds: List<String>, message: String) -> Boolean)? = null,
) {
    val orderKey = remember(accounts, groups) {
        accounts.joinToString("|") { it.id } + "::" + groups.joinToString("|") { "${it.id}:${it.sortOrder}" }
    }
    var localGroups by remember { mutableStateOf(groups.sortedWith(compareBy({ it.sortOrder }, { it.id }))) }
    var localChunks by remember { mutableStateOf(buildReorderChunks(accounts, localGroups)) }
    var draggingAccountId by remember { mutableStateOf<String?>(null) }
    var dragStartChunks by remember { mutableStateOf(localChunks) }
    var pendingSort by remember { mutableStateOf<PendingAccountSort?>(null) }
    var collapsedSections by remember { mutableStateOf(setOf(CLOSED_SECTION_TITLE)) }
    var collapsedGroups by remember { mutableStateOf(emptySet<String>()) }
    var renamingGroup by remember { mutableStateOf<ActualAccountGroup?>(null) }
    var deletingGroup by remember { mutableStateOf<ActualAccountGroup?>(null) }
    LaunchedEffect(orderKey, reorderRevision, savingOrder, draggingAccountId) {
        if (draggingAccountId == null && !savingOrder) {
            val sorted = groups.sortedWith(compareBy({ it.sortOrder }, { it.id }))
            localGroups = sorted
            localChunks = buildReorderChunks(accounts, sorted)
        }
    }
    val serials = remember(localChunks) { serialsBySection(localChunks) }

    val listState = rememberLazyListState()
    val haptics = rememberActuaHaptics()

    // Rows swap in memory while the drag lasts; nothing is written until the drop.
    val (drag, dragMove) = rememberReorderListDrag(listState, rampUp = true) { key, direction ->
        val accountId = key.removePrefix(ACCOUNT_KEY_PREFIX)
        val result = if (direction < 0) {
            AccountReorderPlanner.moveAccountUpInSection(localChunks, accountId)
        } else {
            AccountReorderPlanner.moveAccountDownInSection(localChunks, accountId)
        }
        if (result == null) {
            false
        } else {
            localChunks = result.first
            // Dragging into a collapsed group opens it, so the dragged row stays on screen.
            val entered = localChunks.firstOrNull { chunk -> chunk.accounts.any { it.id == accountId } }
            if (entered != null && entered.key in collapsedGroups) collapsedGroups = collapsedGroups - entered.key
            true
        }
    }

    fun onDragStart(accountId: String, itemContainer: PinnableContainer?): Boolean {
        if (!drag.start(accountKey(accountId), itemContainer)) return false
        draggingAccountId = accountId
        dragStartChunks = localChunks
        return true
    }

    fun onDragEnd(accountId: String) {
        if (!drag.end(accountKey(accountId))) return
        val originalAccount = dragStartChunks.flatMap { it.accounts }.firstOrNull { it.id == accountId }
        if (originalAccount != null && AccountDragReorder.hasMoved(dragStartChunks, localChunks, accountId)) {
            val move = AccountDragReorder.finalMove(localChunks, accountId, originalAccount.groupId)
            if (move != null && !onMoveAccount(move)) localChunks = dragStartChunks
        }
        draggingAccountId = null
    }

    fun onDragCancel(accountId: String) {
        if (!drag.end(accountKey(accountId))) return
        localChunks = dragStartChunks
        draggingAccountId = null
    }

    fun requestSort(label: String, key: AccountSort.Key, sectionAccounts: List<ActualAccount>) {
        pendingSort = PendingAccountSort(label, key, sectionAccounts)
    }

    fun stepByButton(accountId: String, direction: Int) {
        val result = if (direction < 0) {
            AccountReorderPlanner.moveAccountUpInSection(localChunks, accountId)
        } else {
            AccountReorderPlanner.moveAccountDownInSection(localChunks, accountId)
        } ?: return
        val (stepped, move) = result
        if (onMoveAccount(move)) localChunks = stepped
    }

    Column(modifier.fillMaxSize()) {
        Text(
            stringResource(R.string.account_order_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
        ) {
            val sectionTitles = localChunks.map { it.sectionTitle }.distinct()
            sectionTitles.forEach { sectionTitle ->
                val sectionCollapsed = sectionTitle in collapsedSections
                val sectionChunks = localChunks.filter { it.sectionTitle == sectionTitle }
                val sectionAccounts = sectionChunks.flatMap { it.accounts }
                stickyHeader(key = "section:$sectionTitle") {
                    ReorderSectionHeader(
                        title = sectionTitle,
                        collapsed = sectionCollapsed,
                        onClick = {
                            collapsedSections = if (sectionCollapsed) collapsedSections - sectionTitle
                            else collapsedSections + sectionTitle
                        },
                        sortableAccounts = if (onSortAccounts != null && drag.key == null) sectionAccounts else emptyList(),
                        onSort = { key -> requestSort(sectionTitle, key, sectionAccounts) },
                    )
                }
                sectionChunks.forEachIndexed { chunkIndex, chunk ->
                    val groupCollapsed = chunk.groupName != null && chunk.key in collapsedGroups
                    if (chunk.groupName != null) {
                        val currentGroup = localGroups.firstOrNull { it.name == chunk.groupName }
                        val groupIndex = if (currentGroup != null) localGroups.indexOfFirst { it.id == currentGroup.id } else -1
                        val canMoveGroupUp = onMoveGroup != null && groupIndex > 0
                        val canMoveGroupDown = onMoveGroup != null && groupIndex >= 0 && groupIndex < localGroups.size - 1
                        item(key = "group:${chunk.key}") {
                            AnimatedVisibility(visible = !sectionCollapsed, modifier = Modifier.animateItem()) {
                                ReorderGroupHeader(
                                    name = chunk.groupName,
                                    collapsed = groupCollapsed,
                                    onClick = {
                                        collapsedGroups = if (groupCollapsed) collapsedGroups - chunk.key
                                        else collapsedGroups + chunk.key
                                    },
                                    onMoveUp = if (canMoveGroupUp) {
                                        {
                                            AccountGroupReorderPlanner.moveGroupUp(localGroups, currentGroup!!.id)?.let { (stepped, move) ->
                                                if (onMoveGroup(move)) {
                                                    localGroups = stepped.mapIndexed { index, group -> group.copy(sortOrder = index.toDouble()) }
                                                    localChunks = buildReorderChunks(localChunks.flatMap { it.accounts }, localGroups)
                                                }
                                            }
                                        }
                                    } else null,
                                    onMoveDown = if (canMoveGroupDown) {
                                        {
                                            AccountGroupReorderPlanner.moveGroupDown(localGroups, currentGroup!!.id)?.let { (stepped, move) ->
                                                if (onMoveGroup(move)) {
                                                    localGroups = stepped.mapIndexed { index, group -> group.copy(sortOrder = index.toDouble()) }
                                                    localChunks = buildReorderChunks(localChunks.flatMap { it.accounts }, localGroups)
                                                }
                                            }
                                        }
                                    } else null,
                                    onRename = if (onRenameGroup != null && currentGroup != null) {
                                        { renamingGroup = currentGroup }
                                    } else null,
                                    onDelete = if (onDeleteGroup != null && currentGroup != null) {
                                        { deletingGroup = currentGroup }
                                    } else null,
                                    isFirstGroup = chunkIndex == 0,
                                    sortableAccounts = if (onSortAccounts != null && drag.key == null) chunk.accounts else emptyList(),
                                    onSort = { key -> requestSort(chunk.groupName, key, chunk.accounts) },
                                )
                            }
                        }
                    } else if (chunkIndex > 0) {
                        item(key = "ungrouped-spacer:$sectionTitle") {
                            AnimatedVisibility(visible = !sectionCollapsed, modifier = Modifier.animateItem()) {
                                Spacer(Modifier.height(Spacing.md))
                            }
                        }
                    }
                    if (!sectionCollapsed && !groupCollapsed) {
                        chunk.accounts.forEachIndexed { index, account ->
                            item(key = accountKey(account.id)) {
                                val isDragging = draggingAccountId == account.id
                                val itemContainer = LocalPinnableContainer.current
                                val sectionIndex = sectionAccounts.indexOfFirst { it.id == account.id }
                                ActuaGroupedItem(
                                    position = GroupPosition.of(index, chunk.accounts.size),
                                    modifier = with(drag) { itemModifier(accountKey(account.id)) }
                                        .alpha(if (isDragging) 0.85f else 1f),
                                ) {
                                    AccountReorderRow(
                                        account = account,
                                        serial = serials[account.id] ?: (index + 1),
                                        modifier = Modifier.fillMaxWidth().height(ROW_HEIGHT_DP.dp),
                                        onDragStart = { onDragStart(account.id, itemContainer) },
                                        onLongPressDragStart = {
                                            if (onDragStart(account.id, itemContainer)) haptics.pickUp()
                                        },
                                        onDrag = { deltaY -> dragMove(accountKey(account.id), deltaY) },
                                        onDragEnd = { onDragEnd(account.id) },
                                        onDragCancel = { onDragCancel(account.id) },
                                        onMoveUp = { stepByButton(account.id, -1) },
                                        onMoveDown = { stepByButton(account.id, +1) },
                                        canMoveUp = drag.key == null && sectionIndex > 0,
                                        canMoveDown = drag.key == null && sectionIndex >= 0 && sectionIndex < sectionAccounts.size - 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showManageGroupsSheet && onCreateGroup != null && onRenameGroup != null && onDeleteGroup != null && onMoveGroup != null) {
        ManageAccountGroupsSheet(
            groups = localGroups,
            onDismiss = onDismissManageGroupsSheet,
            onCreateGroup = onCreateGroup,
            onRenameGroup = onRenameGroup,
            onDeleteGroup = onDeleteGroup,
            onMoveGroup = { move ->
                if (onMoveGroupFromSheet != null) onMoveGroupFromSheet(move) else onMoveGroup(move)
            },
        )
    }

    renamingGroup?.let { group ->
        RenameDialog(
            title = "Rename account group",
            currentName = group.name,
            onDismiss = { renamingGroup = null },
            onSave = { newName ->
                onRenameGroup?.invoke(group.id, newName)
                renamingGroup = null
            },
        )
    }

    pendingSort?.let { sort ->
        AccountSortDialog(sort, onDismiss = { pendingSort = null }) { orderedIds, previousIds, message ->
            pendingSort = null
            if (onSortAccounts?.invoke(orderedIds, previousIds, message) == true) {
                localChunks = sortedReorderChunks(localChunks, orderedIds, localGroups)
            }
        }
    }

    deletingGroup?.let { group ->
        AlertDialog(
            onDismissRequest = { deletingGroup = null },
            title = { Text(stringResource(R.string.ui_delete_account_group_2)) },
            text = { Text("Accounts currently in \"${group.name}\" will become ungrouped.") },
            confirmButton = {
                Button(shape = actuaButtonShape(), 
                    onClick = {
                        onDeleteGroup?.invoke(group.id)
                        deletingGroup = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text(stringResource(R.string.ui_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingGroup = null }) {
                    Text(stringResource(R.string.ui_cancel))
                }
            },
        )
    }
}

/**
 * Asks before a quick sort. [onConfirm] gets the sorted ids, the current ids (for Undo) and the message to
 * show afterwards; it is not called when the accounts are already in that order.
 */
@Composable
internal fun AccountSortDialog(
    sort: PendingAccountSort,
    onDismiss: () -> Unit,
    onConfirm: (orderedIds: List<String>, previousIds: List<String>, message: String) -> Unit,
) {
    val byName = sort.key == AccountSort.Key.NAME
    val sortedMessage = stringResource(
        if (byName) R.string.account_order_sorted_by_name else R.string.account_order_sorted_by_balance,
        sort.label,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(
                if (byName) R.string.account_order_sort_by_name_title else R.string.account_order_sort_by_balance_title,
                sort.label,
            ))
        },
        text = { Text(stringResource(R.string.account_order_sort_message)) },
        confirmButton = {
            Button(shape = actuaButtonShape(), onClick = {
                val previousIds = sort.accounts.map { it.id }
                val orderedIds = AccountSort.sorted(sort.accounts, sort.key).map { it.id }
                if (orderedIds != previousIds) onConfirm(orderedIds, previousIds, sortedMessage) else onDismiss()
            }) { Text(stringResource(R.string.account_order_sort)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.account_order_cancel)) }
        },
    )
}

/** "Sort by name" and "Sort by balance" items, each disabled when [accounts] are already in that order. */
@Composable
internal fun AccountSortMenuItems(accounts: List<ActualAccount>, onSort: (AccountSort.Key) -> Unit) {
    val ids = remember(accounts) { accounts.map { it.id } }
    listOf(
        AccountSort.Key.NAME to R.string.account_order_sort_by_name,
        AccountSort.Key.BALANCE to R.string.account_order_sort_by_balance,
    ).forEach { (key, label) ->
        val alreadySorted = remember(accounts, key) { AccountSort.sorted(accounts, key).map { it.id } == ids }
        DropdownMenuItem(
            text = { Text(stringResource(label)) },
            leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Sort, contentDescription = null) },
            enabled = !alreadySorted,
            onClick = { onSort(key) },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReorderSectionHeader(
    title: String,
    collapsed: Boolean,
    onClick: () -> Unit,
    sortableAccounts: List<ActualAccount> = emptyList(),
    onSort: (AccountSort.Key) -> Unit = {},
) {
    val rotation by animateFloatAsState(if (collapsed) -90f else 0f, tween(220), label = "reorder section")
    var menuExpanded by remember { mutableStateOf(false) }
    // Sticky, so it keeps an opaque page background under the label rather than a tinted bar.
    val canSort = sortableAccounts.size > 1
    Surface(color = MaterialTheme.colorScheme.background) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .combinedClickable(
                    role = Role.Button,
                    onClick = onClick,
                    // Long-press opens the sort menu too, like the ⋮ button.
                    onLongClickLabel = if (canSort) stringResource(R.string.account_order_section_options, title) else null,
                    onLongClick = if (canSort) { { menuExpanded = true } } else null,
                )
                .padding(start = Spacing.screenHorizontal, end = Spacing.screenHorizontal, top = Spacing.lg, bottom = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f).padding(start = Spacing.xs),
            )
            if (canSort) {
                Box {
                    IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(36.dp)) {
                        Icon(
                            Icons.Outlined.MoreVert,
                            contentDescription = stringResource(R.string.account_order_section_options, title),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        AccountSortMenuItems(sortableAccounts) { key -> menuExpanded = false; onSort(key) }
                    }
                }
            }
            Icon(
                Icons.Outlined.KeyboardArrowDown,
                contentDescription = if (collapsed) "Expand $title" else "Collapse $title",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.rotate(rotation),
            )
        }
    }
}

@Composable
private fun ReorderGroupHeader(
    name: String,
    collapsed: Boolean,
    onClick: () -> Unit,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
    onRename: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    isFirstGroup: Boolean = false,
    sortableAccounts: List<ActualAccount> = emptyList(),
    onSort: (AccountSort.Key) -> Unit = {},
) {
    val canSort = sortableAccounts.size > 1
    val rotation by animateFloatAsState(if (collapsed) -90f else 0f, tween(220), label = "reorder group")
    var menuExpanded by remember { mutableStateOf(false) }
    Surface(color = MaterialTheme.colorScheme.background) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .padding(
                    start = Spacing.screenHorizontal + Spacing.xs,
                    end = Spacing.screenHorizontal,
                    top = if (isFirstGroup) Spacing.xs else Spacing.md,
                    bottom = Spacing.sm,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Outlined.KeyboardArrowDown,
                contentDescription = if (collapsed) "Expand $name" else "Collapse $name",
                modifier = Modifier.size(18.dp).rotate(rotation),
            )
            Text(
                name,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f).padding(start = 8.dp),
            )
            if (onMoveUp != null || onMoveDown != null) {
                IconButton(
                    onClick = { onMoveUp?.invoke() },
                    enabled = onMoveUp != null,
                    modifier = Modifier.size(36.dp).semantics {
                        contentDescription = "Move $name group up"
                    },
                ) {
                    Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = { onMoveDown?.invoke() },
                    enabled = onMoveDown != null,
                    modifier = Modifier.size(36.dp).semantics {
                        contentDescription = "Move $name group down"
                    },
                ) {
                    Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
            if (onRename != null || onDelete != null || canSort) {
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(36.dp).semantics {
                            contentDescription = "Group options for $name"
                        },
                    ) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                    ) {
                        if (canSort) {
                            AccountSortMenuItems(sortableAccounts) { key -> menuExpanded = false; onSort(key) }
                            if (onRename != null || onDelete != null) HorizontalDivider()
                        }
                        if (onRename != null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.ui_rename_group)) },
                                leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onRename()
                                },
                            )
                        }
                        if (onDelete != null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.ui_delete_group)) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Outlined.Delete,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onDelete()
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountReorderRow(
    account: ActualAccount,
    serial: Int,
    modifier: Modifier = Modifier,
    onDragStart: () -> Unit,
    onLongPressDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
) {
    Row(modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "$serial.",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            modifier = Modifier.width(28.dp),
        )
        Icon(
            Icons.Outlined.DragHandle,
            contentDescription = "Drag to reorder ${account.name} account",
            modifier = Modifier
                .size(44.dp)
                .padding(8.dp)
                .dragReorderHandle(
                    key = account.id,
                    onDragStart = onDragStart,
                    onDrag = onDrag,
                    onDragEnd = onDragEnd,
                    onDragCancel = onDragCancel,
                ),
        )
        val emoji = LocalAccountEmojis.current[account.id]
        CategoryIconLabel(
            account.name,
            emoji = emoji,
            reserveSlot = emoji != null,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            overflow = TextOverflow.Ellipsis,
            // Long-press the name to pick the row up without reaching for the handle.
            modifier = Modifier.weight(1f).fillMaxHeight()
                .longPressDragReorder(
                    key = account.id,
                    onDragStart = onLongPressDragStart,
                    onDrag = onDrag,
                    onDragEnd = onDragEnd,
                    onDragCancel = onDragCancel,
                )
                .padding(start = 8.dp)
                .wrapContentHeight(),
        )
        IconButton(
            onClick = onMoveUp,
            enabled = canMoveUp,
            modifier = Modifier.semantics { contentDescription = "Move ${account.name} account up" },
        ) { Icon(Icons.Outlined.KeyboardArrowUp, null) }
        IconButton(
            onClick = onMoveDown,
            enabled = canMoveDown,
            modifier = Modifier.semantics { contentDescription = "Move ${account.name} account down" },
        ) { Icon(Icons.Outlined.KeyboardArrowDown, null) }
    }
}
