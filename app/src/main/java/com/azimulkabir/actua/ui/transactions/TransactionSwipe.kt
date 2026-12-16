package com.azimulkabir.actua.ui.transactions

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.R
import com.azimulkabir.actua.model.Transaction
import com.azimulkabir.actua.model.Type
import com.azimulkabir.actua.ui.theme.isFlatLayout

/**
 * What a swipe on a transaction row does (#1372). [NONE] turns that direction off. Every action
 * is also reachable without swiping: through the details sheet, the editor and the cleared
 * indicator, and as an accessibility custom action on the row.
 */
enum class TransactionSwipeAction(val key: String, @StringRes val labelRes: Int) {
    NONE("none", R.string.settings_none),
    EDIT("edit", R.string.action_edit),
    DELETE("delete", R.string.action_delete),
    TOGGLE_CLEARED("toggle_cleared", R.string.settings_swipe_toggle_cleared),
    DUPLICATE("duplicate", R.string.action_duplicate),
    CATEGORIZE("categorize", R.string.transactions_categorize);

    companion object {
        /** The action stored under [key], or [default] when it is missing or no longer exists. */
        fun fromKey(key: String?, default: TransactionSwipeAction): TransactionSwipeAction =
            entries.firstOrNull { it.key == key } ?: default
    }
}

/** Defaults from #1372: swiping right edits, swiping left deletes (Undo is offered afterwards). */
val DefaultSwipeRightAction = TransactionSwipeAction.EDIT
val DefaultSwipeLeftAction = TransactionSwipeAction.DELETE

/**
 * Whether [transaction] can be swiped. Upcoming (scheduled) rows are projections with their own
 * menu, and rows in selection mode only toggle their checkbox.
 */
internal fun isSwipeable(transaction: Transaction, selectionMode: Boolean): Boolean =
    !transaction.isUpcoming && !selectionMode

/**
 * Whether a Categorize swipe can set the category straight from the category list. A split, a
 * transfer or an off-budget row opens the editor instead, which knows whether and where it takes
 * a category.
 */
internal fun swipeCategorizesDirectly(transaction: Transaction): Boolean =
    transaction.splits.isEmpty() && transaction.type != Type.TRANSFER && !transaction.accountOffBudget

/** The label for the cleared toggle, which names the state the row is about to take. */
@StringRes
internal fun swipeActionLabelRes(action: TransactionSwipeAction, transaction: Transaction): Int =
    if (action == TransactionSwipeAction.TOGGLE_CLEARED) {
        if (transaction.cleared) R.string.transactions_mark_uncleared else R.string.transactions_mark_cleared
    } else action.labelRes

private fun TransactionSwipeAction.icon(): ImageVector = when (this) {
    TransactionSwipeAction.EDIT -> Icons.Outlined.Edit
    TransactionSwipeAction.DELETE -> Icons.Outlined.DeleteOutline
    TransactionSwipeAction.DUPLICATE -> Icons.Outlined.ContentCopy
    TransactionSwipeAction.CATEGORIZE -> Icons.Outlined.Category
    TransactionSwipeAction.TOGGLE_CLEARED, TransactionSwipeAction.NONE -> Icons.Outlined.CheckCircleOutline
}

/**
 * Wraps a transaction row with swipe actions. A swipe only runs [onAction]; the row always snaps
 * back, so what the action does (including any reconciled-row confirmation) stays with the caller.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TransactionSwipeRow(
    transaction: Transaction,
    swipeRight: TransactionSwipeAction,
    swipeLeft: TransactionSwipeAction,
    onAction: (TransactionSwipeAction) -> Unit,
    content: @Composable () -> Unit,
) {
    val currentOnAction by rememberUpdatedState(onAction)
    val currentRight by rememberUpdatedState(swipeRight)
    val currentLeft by rememberUpdatedState(swipeLeft)
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> currentOnAction(currentRight)
                SwipeToDismissBoxValue.EndToStart -> currentOnAction(currentLeft)
                SwipeToDismissBoxValue.Settled -> Unit
            }
            false
        },
    )
    val rowColor = if (isFlatLayout()) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.surfaceContainer
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = swipeRight != TransactionSwipeAction.NONE,
        enableDismissFromEndToStart = swipeLeft != TransactionSwipeAction.NONE,
        backgroundContent = {
            val action = when (state.dismissDirection) {
                SwipeToDismissBoxValue.StartToEnd -> swipeRight
                SwipeToDismissBoxValue.EndToStart -> swipeLeft
                SwipeToDismissBoxValue.Settled -> TransactionSwipeAction.NONE
            }
            if (action != TransactionSwipeAction.NONE) {
                val destructive = action == TransactionSwipeAction.DELETE
                Box(
                    Modifier.fillMaxSize()
                        .background(if (destructive) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer)
                        .padding(horizontal = 20.dp),
                    contentAlignment = if (state.dismissDirection == SwipeToDismissBoxValue.StartToEnd) Alignment.CenterStart else Alignment.CenterEnd,
                ) {
                    Icon(
                        action.icon(), contentDescription = null,
                        tint = if (destructive) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
        },
    ) {
        Box(Modifier.background(rowColor)) { content() }
    }
}

/**
 * A transaction row that swipes when [isSwipeable] allows it. The configured actions are also
 * handed to [content] as accessibility custom actions, so they work without a swipe gesture.
 */
@Composable
internal fun SwipeableTransactionRow(
    transaction: Transaction,
    selectionMode: Boolean,
    swipeRight: TransactionSwipeAction,
    swipeLeft: TransactionSwipeAction,
    onAction: (Transaction, TransactionSwipeAction) -> Unit,
    content: @Composable (swipeActions: List<CustomAccessibilityAction>) -> Unit,
) {
    val enabledActions = listOf(swipeRight, swipeLeft).filter { it != TransactionSwipeAction.NONE }.distinct()
    if (!isSwipeable(transaction, selectionMode) || enabledActions.isEmpty()) {
        content(emptyList())
        return
    }
    val customActions = enabledActions.map { action ->
        CustomAccessibilityAction(stringResource(swipeActionLabelRes(action, transaction))) {
            onAction(transaction, action); true
        }
    }
    TransactionSwipeRow(transaction, swipeRight, swipeLeft, { onAction(transaction, it) }) { content(customActions) }
}
