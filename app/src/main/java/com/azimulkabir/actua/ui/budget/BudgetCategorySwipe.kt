package com.azimulkabir.actua.ui.budget

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.translate
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.preferences.DisplayPreferences
import com.azimulkabir.actua.model.BudgetCategory
import com.azimulkabir.actua.ui.components.GroupPosition
import com.azimulkabir.actua.ui.components.groupedItemShape
import com.azimulkabir.actua.ui.theme.Spacing

/** What swiping a budget category row in one direction does (#2147). */
enum class BudgetSwipeAction(val key: String, @StringRes val labelRes: Int) {
    NONE("none", R.string.settings_none),
    MOVE_MONEY("move_money", R.string.settings_swipe_budget_move_money),
    ADD_TRANSACTION("add_transaction", R.string.transaction_add),
    VIEW_TRANSACTIONS("view_transactions", R.string.budget_transactions_month);

    companion object {
        /** The action stored under [key], or [default] when it is missing or no longer exists. */
        fun fromKey(key: String?, default: BudgetSwipeAction): BudgetSwipeAction =
            entries.firstOrNull { it.key == key } ?: default
    }
}

val DefaultBudgetSwipeRight = BudgetSwipeAction.MOVE_MONEY
val DefaultBudgetSwipeLeft = BudgetSwipeAction.ADD_TRANSACTION

/** The saved swipe actions as Compose state, so a change applies without recreating the activity. */
class BudgetSwipeState(context: Context) {
    private val preferences = DisplayPreferences(context.applicationContext)

    var right by mutableStateOf(BudgetSwipeAction.fromKey(preferences.budgetSwipeRight, DefaultBudgetSwipeRight))
        private set
    var left by mutableStateOf(BudgetSwipeAction.fromKey(preferences.budgetSwipeLeft, DefaultBudgetSwipeLeft))
        private set

    fun updateRight(action: BudgetSwipeAction) {
        preferences.budgetSwipeRight = action.key
        right = action
    }

    fun updateLeft(action: BudgetSwipeAction) {
        preferences.budgetSwipeLeft = action.key
        left = action
    }
}

/**
 * Reads and changes the swipe settings; null in tests and other activities, where the defaults apply. A local
 * rather than parameters because the navigation composable is at the JVM method size limit.
 */
val LocalBudgetSwipeState = staticCompositionLocalOf<BudgetSwipeState?> { null }

/** Opens a new transaction with the category filled in; provided by the navigation. */
val LocalBudgetAddTransaction = staticCompositionLocalOf<((BudgetCategory) -> Unit)?> { null }

/**
 * Whether [action] applies to [category]. Income categories have no swipes. Moving money needs a balance to
 * move or an overspending to cover, as in the category actions menu; the other actions work on any balance.
 */
internal fun budgetSwipeApplies(action: BudgetSwipeAction, category: BudgetCategory): Boolean = when (action) {
    BudgetSwipeAction.NONE -> false
    BudgetSwipeAction.MOVE_MONEY -> !category.isIncome && category.available != 0
    BudgetSwipeAction.ADD_TRANSACTION, BudgetSwipeAction.VIEW_TRANSACTIONS -> !category.isIncome
}

/** The short text for [action] on this row; moving money reads "Cover overspending" when overspent. */
@StringRes
internal fun budgetSwipeLabelRes(action: BudgetSwipeAction, category: BudgetCategory): Int =
    if (action == BudgetSwipeAction.MOVE_MONEY) {
        if (category.available < 0) R.string.budget_cover_overspending else R.string.budget_move_money_plain
    } else {
        action.labelRes
    }

private fun BudgetSwipeAction.icon(): ImageVector = when (this) {
    BudgetSwipeAction.ADD_TRANSACTION -> Icons.Outlined.Add
    BudgetSwipeAction.VIEW_TRANSACTIONS -> Icons.AutoMirrored.Outlined.ReceiptLong
    BudgetSwipeAction.MOVE_MONEY, BudgetSwipeAction.NONE -> Icons.Outlined.SwapHoriz
}

/**
 * Wraps a budget category row so a swipe opens the screen or sheet chosen for that direction. Nothing is
 * written by the swipe itself; the row always snaps back. [content] also receives the actions as
 * accessibility custom actions, so they work without a gesture.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BudgetCategorySwipeRow(
    category: BudgetCategory,
    swipeRight: BudgetSwipeAction,
    swipeLeft: BudgetSwipeAction,
    onAction: (BudgetSwipeAction) -> Unit,
    /** The row's place in its card, or null for a full-width row. */
    cardPosition: GroupPosition?,
    content: @Composable (swipeActions: List<CustomAccessibilityAction>) -> Unit,
) {
    val right = swipeRight.takeIf { budgetSwipeApplies(it, category) } ?: BudgetSwipeAction.NONE
    val left = swipeLeft.takeIf { budgetSwipeApplies(it, category) } ?: BudgetSwipeAction.NONE
    val enabled = listOf(right, left).filter { it != BudgetSwipeAction.NONE }.distinct()
    if (enabled.isEmpty()) {
        content(emptyList())
        return
    }
    val customActions = enabled.map { action ->
        CustomAccessibilityAction(stringResource(budgetSwipeLabelRes(action, category))) { onAction(action); true }
    }
    val currentOnAction by rememberUpdatedState(onAction)
    val currentRight by rememberUpdatedState(right)
    val currentLeft by rememberUpdatedState(left)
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
    // A card row draws its own screen margins, so the swipe is clipped to the card inside them.
    val cardInset = if (cardPosition != null) Spacing.screenHorizontal else 0.dp
    val clip = if (cardPosition != null) {
        Modifier.clip(InsetShape(groupedItemShape(cardPosition, MaterialTheme.shapes.large), cardInset))
    } else {
        Modifier
    }
    SwipeToDismissBox(
        state = state,
        modifier = clip,
        enableDismissFromStartToEnd = right != BudgetSwipeAction.NONE,
        enableDismissFromEndToStart = left != BudgetSwipeAction.NONE,
        backgroundContent = {
            val fromStart = state.dismissDirection == SwipeToDismissBoxValue.StartToEnd
            val action = when (state.dismissDirection) {
                SwipeToDismissBoxValue.StartToEnd -> right
                SwipeToDismissBoxValue.EndToStart -> left
                SwipeToDismissBoxValue.Settled -> BudgetSwipeAction.NONE
            }
            if (action != BudgetSwipeAction.NONE) {
                val color = MaterialTheme.colorScheme.onSecondaryContainer
                Row(
                    Modifier.fillMaxSize()
                        .background(MaterialTheme.colorScheme.secondaryContainer)
                        .padding(horizontal = cardInset + 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm, if (fromStart) Alignment.Start else Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val icon = @Composable { Icon(action.icon(), contentDescription = null, tint = color) }
                    if (fromStart) icon()
                    Text(stringResource(budgetSwipeLabelRes(action, category)), color = color,
                        style = MaterialTheme.typography.labelLarge)
                    if (!fromStart) icon()
                }
            }
        },
    ) {
        // A card row is opaque itself; painting behind its margins would leave a strip beside the reveal.
        val rowBackground = if (cardPosition == null) Modifier.background(MaterialTheme.colorScheme.background) else Modifier
        Box(rowBackground) { content(customActions) }
    }
}

/** [shape] drawn [inset] in from the left and right edges. */
internal class InsetShape(private val shape: Shape, private val inset: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val side = with(density) { inset.toPx() }
        val inner = Size((size.width - 2 * side).coerceAtLeast(0f), size.height)
        val offset = Offset(side, 0f)
        return when (val outline = shape.createOutline(inner, layoutDirection, density)) {
            is Outline.Rectangle -> Outline.Rectangle(outline.rect.translate(offset))
            is Outline.Rounded -> Outline.Rounded(outline.roundRect.translate(offset))
            is Outline.Generic -> Outline.Generic(Path().apply { addPath(outline.path, offset) })
        }
    }
}
