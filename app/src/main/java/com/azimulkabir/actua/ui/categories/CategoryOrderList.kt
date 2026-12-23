package com.azimulkabir.actua.ui.categories

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.budget.CategoryDragReorder
import com.azimulkabir.actua.data.budget.CategoryReorderPlanner
import com.azimulkabir.actua.data.budget.GroupDragReorder
import com.azimulkabir.actua.data.budget.model.ActualCategoryGroup
import com.azimulkabir.actua.ui.components.ActuaGroupedItem
import com.azimulkabir.actua.ui.components.ActuaScreenHeader
import com.azimulkabir.actua.ui.components.CategoryIconLabel
import com.azimulkabir.actua.ui.components.LocalCategoryEmojis
import com.azimulkabir.actua.ui.components.LocalCategoryIconEditor
import com.azimulkabir.actua.model.PickerChoices
import com.azimulkabir.actua.ui.components.GroupPosition
import com.azimulkabir.actua.ui.components.MoveCategoryDialog
import com.azimulkabir.actua.ui.components.dragReorderHandle
import com.azimulkabir.actua.ui.components.rememberReorderListDrag
import com.azimulkabir.actua.ui.navigation.floatingBarClearance
import com.azimulkabir.actua.ui.theme.Spacing

internal val CategoryOrderRowHeight = 56.dp

/**
 * Inline ordering controls and row actions for Budget categories and groups. The queue provides
 * the optimistic order after the drop and replaces it with the authoritative order after saving.
 */
@Composable
internal fun CategoryOrderList(
    groups: List<ActualCategoryGroup>,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    onMoveCategory: ((CategoryReorderPlanner.CategoryMove) -> Boolean)? = null,
    onMoveGroup: ((CategoryReorderPlanner.GroupMove) -> Boolean)? = null,
    extraBottomPadding: Dp = 0.dp,
) {
    val canSwitch = onMoveGroup != null && onMoveCategory != null
    var showGroups by rememberSaveable { mutableStateOf(false) }
    val groupsOnly = onMoveCategory == null || (canSwitch && showGroups)
    val listState = key(groupsOnly) { rememberLazyListState() }
    val categoryEmojis = if (LocalCategoryIconEditor.current?.showIcons == true) LocalCategoryEmojis.current else emptyMap()
    var movingCategoryId by rememberSaveable { mutableStateOf<String?>(null) }
    val groupsByType = remember(groups) { groups.groupBy { it.isIncome } }
    // Key the preview on the input snapshot so a sync or a rejected save cancels a stale gesture.
    var preview by remember(groups, groupsOnly) { mutableStateOf<List<ActualCategoryGroup>?>(null) }
    val ordered = preview ?: groups

    fun step(current: List<ActualCategoryGroup>, id: String, direction: Int): List<ActualCategoryGroup>? =
        if (!groupsOnly) CategoryDragReorder.step(current, id, direction)
        else if (direction < 0) CategoryReorderPlanner.moveGroupUp(current, id)?.first
        else CategoryReorderPlanner.moveGroupDown(current, id)?.first

    fun save(result: List<ActualCategoryGroup>, id: String) {
        if (groupsOnly) {
            if (GroupDragReorder.hasMoved(groups, result, id)) {
                GroupDragReorder.finalMove(result, id)?.let { onMoveGroup?.invoke(it) }
            }
        } else if (CategoryDragReorder.hasMoved(groups, result, id)) {
            CategoryDragReorder.finalMove(result, id)?.let { onMoveCategory?.invoke(it) }
        }
    }

    val (drag, move) = rememberReorderListDrag(listState) { id, direction ->
        preview?.let { step(it, id, direction) }?.let {
            preview = it
            true
        } ?: false
    }

    val orderRow: @Composable (String, String, Int, Int, Boolean, Int, String?, (@Composable () -> Unit)?) -> Unit =
        { name, id, index, lastIndex, hidden, hiddenLabel, emoji, rowActions ->
            Row(
                Modifier.fillMaxWidth().height(CategoryOrderRowHeight).padding(horizontal = Spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (lastIndex > 0) {
                    val itemContainer = LocalPinnableContainer.current
                    Icon(
                        Icons.Outlined.DragHandle,
                        contentDescription = stringResource(R.string.category_order_drag, name),
                        modifier = Modifier.size(48.dp)
                            .dragReorderHandle(
                                key = id,
                                onDragStart = { if (drag.start(id, itemContainer)) preview = groups },
                                onDrag = { move(id, it) },
                                onDragEnd = {
                                    if (drag.end(id)) {
                                        preview?.let { save(it, id) }
                                        preview = null
                                    }
                                },
                                onDragCancel = { if (drag.end(id)) preview = null },
                            )
                            .padding(12.dp),
                    )
                }
                CategoryIconLabel(
                    name,
                    emoji = emoji,
                    reserveSlot = emoji != null,
                    modifier = Modifier.weight(1f).padding(start = Spacing.sm),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (hidden) {
                    Icon(Icons.Outlined.VisibilityOff, stringResource(hiddenLabel), Modifier.size(16.dp))
                }
                if (lastIndex > 0) {
                    IconButton(enabled = drag.key == null && index > 0, onClick = {
                        step(groups, id, -1)?.let { save(it, id) }
                    }) {
                        Icon(Icons.Outlined.KeyboardArrowUp, stringResource(R.string.home_move_up, name))
                    }
                    IconButton(enabled = drag.key == null && index < lastIndex, onClick = {
                        step(groups, id, 1)?.let { save(it, id) }
                    }) {
                        Icon(Icons.Outlined.KeyboardArrowDown, stringResource(R.string.home_move_down, name))
                    }
                }
                rowActions?.invoke()
            }
        }

    BackHandler(onBack = onDone)
    Column(modifier.fillMaxSize()) {
        ActuaScreenHeader(
            title = stringResource(
                if (groupsOnly && !canSwitch) R.string.category_order_groups else R.string.category_order_edit,
            ),
            onBack = onDone,
        ) {
            TextButton(onClick = onDone) { Text(stringResource(R.string.category_order_done)) }
        }
        if (canSwitch) {
            SingleChoiceSegmentedButtonRow(
                Modifier.fillMaxWidth().padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.sm),
            ) {
                SegmentedButton(
                    selected = !groupsOnly,
                    onClick = { showGroups = false },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    enabled = drag.key == null,
                ) { Text(stringResource(R.string.category_order_categories_tab)) }
                SegmentedButton(
                    selected = groupsOnly,
                    onClick = { showGroups = true },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    enabled = drag.key == null,
                ) { Text(stringResource(R.string.category_order_groups_tab)) }
            }
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = floatingBarClearance() + extraBottomPadding + Spacing.xl),
        ) {
            if (groupsOnly) {
                val expenses = ordered.filterNot { it.isIncome }
                itemsIndexed(expenses, key = { _, group -> group.id }) { index, group ->
                    ActuaGroupedItem(GroupPosition.of(index, expenses.size), modifier = with(drag) { itemModifier(group.id) }) {
                        orderRow(group.name, group.id, index, expenses.lastIndex, group.hidden,
                            R.string.category_order_hidden_group, null, null)
                    }
                }
            } else {
                ordered.forEach { group ->
                    val canChangeGroup = groupsByType.getValue(group.isIncome).size > 1
                    item(key = "order-header:${group.id}", contentType = "group-header") {
                        Row(
                            Modifier.fillMaxWidth().padding(start = Spacing.screenHorizontal, end = Spacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                group.name,
                                modifier = Modifier.weight(1f).padding(vertical = Spacing.md),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            if (group.hidden) {
                                Icon(
                                    Icons.Outlined.VisibilityOff,
                                    stringResource(R.string.category_order_hidden_group),
                                    Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                    itemsIndexed(group.categories, key = { _, category -> category.id }) { index, category ->
                        ActuaGroupedItem(GroupPosition.of(index, group.categories.size), modifier = with(drag) { itemModifier(category.id) }) {
                            orderRow(
                                category.name,
                                category.id,
                                index,
                                group.categories.lastIndex,
                                group.hidden || category.hidden,
                                R.string.category_order_hidden_category,
                                categoryEmojis[category.id],
                            ) {
                                if (canChangeGroup) {
                                    IconButton(enabled = drag.key == null, onClick = { movingCategoryId = category.id }) {
                                        Icon(
                                            Icons.AutoMirrored.Outlined.DriveFileMove,
                                            stringResource(R.string.category_order_move_to_group, category.name),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    movingCategoryId?.let { id ->
        val source = groups.firstOrNull { group -> group.categories.any { it.id == id } }
        val category = source?.categories?.first { it.id == id }
        if (source != null && category != null) {
            val compatible = groupsByType.getValue(source.isIncome)
            val choices = remember(compatible) { PickerChoices.accounts(compatible.map { it.id to it.name }) }
            if (choices.labels.size > 1) {
                MoveCategoryDialog(
                    categoryName = category.name,
                    groups = choices.labels,
                    currentGroup = choices.labelOf(source.id, source.name),
                    onDismiss = { movingCategoryId = null },
                    onMove = { target ->
                        choices.choice(target)?.let { onMoveCategory?.invoke(CategoryReorderPlanner.CategoryMove(id, it.id, null)) }
                        movingCategoryId = null
                    },
                )
            }
        }
    }

}
