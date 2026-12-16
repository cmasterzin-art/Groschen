package com.azimulkabir.actua.ui.navigation

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.budget.CategoryReorderPlanner
import com.azimulkabir.actua.ui.budget.BudgetScreen
import com.azimulkabir.actua.ui.categories.CategoryOrderList
import org.junit.Assert.assertEquals
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.azimulkabir.actua.data.budget.model.ActualAccount
import com.azimulkabir.actua.data.budget.model.ActualAccountGroup
import com.azimulkabir.actua.data.budget.model.ActualAccountType
import com.azimulkabir.actua.data.budget.model.ActualCategory
import com.azimulkabir.actua.data.budget.model.ActualCategoryGroup
import com.azimulkabir.actua.ui.accounts.ReorderAccountsScreen
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ReorderReconciliationTest {
    @get:Rule val compose = createComposeRule()
    private fun account(id: String, group: String? = null) = ActualAccount(
        id, id, ActualAccountType.CHECKING, false, false, 1.0, 0L, groupId = group,
    )
    private fun categoryGroup(id: String, categories: List<ActualCategory> = emptyList()) =
        ActualCategoryGroup(id, id, false, false, 1.0, categories)

    private fun assertBefore(first: String, second: String) {
        compose.waitForIdle()
        val a = compose.onNodeWithText(first).fetchSemanticsNode().boundsInRoot.top
        val b = compose.onNodeWithText(second).fetchSemanticsNode().boundsInRoot.top
        assertTrue("$first must precede $second", a < b)
    }

    @Test fun rejectedAccountMoveRevertsEvenWhenTheSourceIdsNeverChanged() {
        val saving = mutableStateOf(false)
        val revision = mutableLongStateOf(0)
        val accounts = listOf(account("First"), account("Second"))
        compose.setContent {
            MaterialTheme {
                ReorderAccountsScreen(
                    accounts = accounts, onBack = {}, savingOrder = saving.value, reorderRevision = revision.longValue,
                    onMoveAccount = { saving.value = true; true },
                )
            }
        }
        compose.onNodeWithContentDescription("Move Second account up").performClick()
        assertBefore("Second", "First")
        compose.runOnIdle { saving.value = false; revision.longValue++ }
        assertBefore("First", "Second")
    }

    @Test fun accountGroupMovesAreVisibleWhilePendingAndThenReconcile() {
        val saving = mutableStateOf(false)
        val revision = mutableLongStateOf(0)
        val groups = listOf(ActualAccountGroup("one", "First group", 1.0), ActualAccountGroup("two", "Second group", 2.0))
        compose.setContent {
            MaterialTheme {
                ReorderAccountsScreen(
                    accounts = listOf(account("First", "one"), account("Second", "two")), groups = groups,
                    onBack = {}, onMoveAccount = { true }, onMoveGroup = { saving.value = true; true },
                    savingOrder = saving.value, reorderRevision = revision.longValue,
                )
            }
        }
        compose.onNodeWithContentDescription("Move Second group group up").performClick()
        assertBefore("Second group", "First group")
        compose.runOnIdle { saving.value = false; revision.longValue++ }
        assertBefore("First group", "Second group")
    }

    @Test fun rejectedCategoryGroupMoveReconcilesInBudget() {
        val confirmed = listOf(categoryGroup("First"), categoryGroup("Second"))
        val groups = mutableStateOf(confirmed)
        compose.setContent {
            MaterialTheme {
                categories(groups.value, onMoveGroup = { move ->
                    groups.value = CategoryReorderPlanner.moveGroup(groups.value, move.groupId, move.beforeGroupId)!!.first
                    true
                })
            }
        }
        openBudgetEditor()
        compose.onNodeWithText(label(R.string.category_order_groups_tab)).performClick()
        compose.onNodeWithContentDescription(label(R.string.home_move_up, "Second")).performClick()
        assertBefore("Second", "First")
        compose.runOnIdle { groups.value = confirmed }
        assertBefore("First", "Second")
        compose.onNodeWithText(label(R.string.category_order_done)).performClick()
        compose.onNodeWithText(label(R.string.category_order_edit)).assertDoesNotExist()
    }

    @Test fun rejectedCategoryMoveReconcilesInBudgetEditor() {
        val confirmed = categoryGroups()
        val groups = mutableStateOf(confirmed)
        compose.setContent {
            MaterialTheme {
                categories(groups.value, onMoveCategory = { move ->
                    groups.value = CategoryReorderPlanner.moveCategory(
                        groups.value, move.categoryId, move.groupId, move.beforeCategoryId,
                    )!!.first
                    true
                })
            }
        }
        openBudgetEditor()
        compose.onNodeWithContentDescription(label(R.string.home_move_up, "Second")).performClick()
        assertBefore("Second", "First")
        compose.runOnIdle { groups.value = confirmed }
        assertBefore("First", "Second")
    }

    @Test fun budgetOrderModeSavesExactlyOneMoveOnDropAndNoneOnCancel() {
        val groups = categoryGroups()
        val moves = mutableListOf<CategoryReorderPlanner.CategoryMove>()
        compose.setContent {
            MaterialTheme {
                BudgetScreen(categoryOrderContent = { onDone ->
                    CategoryOrderList(groups, onDone, Modifier, onMoveCategory = {
                        moves += it
                        false
                    })
                })
            }
        }
        compose.onNodeWithContentDescription(label(R.string.budget_display_options)).performClick()
        compose.onNodeWithText(label(R.string.budget_menu_categories)).performClick()
        compose.onNodeWithText(label(R.string.category_order_edit)).performScrollTo().performClick()
        val handle = compose.onNodeWithContentDescription(label(R.string.category_order_drag, "First"))
        handle.performTouchInput {
            down(center)
            moveBy(Offset(0f, 56.dp.toPx()))
            cancel()
        }
        compose.runOnIdle { assertEquals(emptyList<CategoryReorderPlanner.CategoryMove>(), moves) }
        handle.performTouchInput {
            swipe(center, center + Offset(0f, 56.dp.toPx()), durationMillis = 240)
        }
        compose.runOnIdle {
            assertEquals(listOf(CategoryReorderPlanner.CategoryMove("First", "group", null)), moves)
        }
        assertBefore("First", "Second")
        compose.onNodeWithText(label(R.string.category_order_done)).performClick()
        handle.assertDoesNotExist()
    }

    @Test fun budgetOrderModeMovesCategoriesBetweenGroupsAndReordersGroups() {
        val source = categoryGroups().single()
        val destination = categoryGroup("destination").copy(name = "Other expenses")
        val groups = listOf(source, destination)
        val moves = mutableListOf<CategoryReorderPlanner.CategoryMove>()
        val groupMoves = mutableListOf<CategoryReorderPlanner.GroupMove>()
        compose.setContent {
            MaterialTheme {
                BudgetScreen(categoryOrderContent = { onDone ->
                    CategoryOrderList(
                        groups,
                        onDone,
                        onMoveCategory = {
                            moves += it
                            true
                        },
                        onMoveGroup = {
                            groupMoves += it
                            true
                        },
                    )
                })
            }
        }
        compose.onNodeWithContentDescription(label(R.string.budget_display_options)).performClick()
        compose.onNodeWithText(label(R.string.budget_menu_categories)).performClick()
        compose.onNodeWithText(label(R.string.category_order_edit)).performScrollTo().performClick()
        compose.onNodeWithContentDescription(label(R.string.category_order_move_to_group, "First")).performClick()
        compose.onNode(hasText(destination.name) and hasClickAction()).performClick()
        compose.onNodeWithText(label(R.string.action_move)).performClick()

        compose.runOnIdle {
            assertEquals(listOf(CategoryReorderPlanner.CategoryMove("First", destination.id, null)), moves)
        }
        compose.onNodeWithText(label(R.string.category_order_groups_tab)).performClick()
        compose.onNodeWithContentDescription(label(R.string.home_move_up, destination.name)).performClick()
        compose.runOnIdle {
            assertEquals(listOf(CategoryReorderPlanner.GroupMove(destination.id, source.id)), groupMoves)
        }
    }

    @Test fun holdingNearTheTopScrollsAndReordersALongSyntheticList() {
        val group = categoryGroup("group", List(250) { i ->
            ActualCategory("cat-$i", "Category $i", "group", false, false, i.toDouble())
        })
        val moves = mutableListOf<CategoryReorderPlanner.CategoryMove>()
        compose.setContent {
            MaterialTheme {
                CategoryOrderList(listOf(group), onDone = {}, onMoveCategory = {
                    moves += it
                    false
                })
            }
        }

        val list = compose.onNode(hasScrollToIndexAction())
        // The group header takes slot zero. Category 100 begins at the top of the viewport.
        list.performScrollToIndex(101)
        compose.mainClock.autoAdvance = false
        try {
            compose.onNodeWithContentDescription(label(R.string.category_order_drag, "Category 100"))
                .performTouchInput {
                    down(center)
                    moveBy(Offset(0f, -25.dp.toPx()))
                }
            repeat(30) {
                compose.mainClock.advanceTimeByFrame()
                compose.waitForIdle()
            }
            compose.runOnIdle { assertTrue(moves.isEmpty()) }
            list.performTouchInput { up() }
        } finally {
            compose.mainClock.autoAdvance = true
        }
        compose.runOnIdle {
            assertEquals("Only a drop publishes a move", 1, moves.size)
            val move = moves.single()
            assertEquals("cat-100", move.categoryId)
            val destination = move.beforeCategoryId?.removePrefix("cat-")?.toInt() ?: Int.MAX_VALUE
            assertTrue("Holding at the edge should move beyond the adjacent row", destination < 98)
        }
    }

    @Test fun editOrderNoLongerOffersUnhide() {
        val source = categoryGroups().single().let { group ->
            group.copy(categories = group.categories.map { it.copy(hidden = it.name == "First") })
        }
        compose.setContent {
            MaterialTheme {
                BudgetScreen(categoryOrderContent = { onDone -> CategoryOrderList(listOf(source), onDone, onMoveCategory = { false }) })
            }
        }
        openBudgetEditor()
        compose.onNodeWithContentDescription(label(R.string.category_order_drag, "First")).assertExists()
        compose.onNodeWithContentDescription(label(R.string.budget_unhide_category)).assertDoesNotExist()
    }

    private fun openBudgetEditor() {
        compose.onNodeWithContentDescription(label(R.string.budget_display_options)).performClick()
        compose.onNodeWithText(label(R.string.budget_menu_categories)).performClick()
        compose.onNodeWithText(label(R.string.category_order_edit)).performScrollTo().performClick()
    }

    private fun label(id: Int, vararg args: Any) =
        ApplicationProvider.getApplicationContext<Context>().getString(id, *args)

    private fun categoryGroups() = listOf(categoryGroup("group", listOf(
        ActualCategory("First", "First", "group", false, false, 1.0),
        ActualCategory("Second", "Second", "group", false, false, 2.0),
    )))

    @Composable
    private fun categories(
        groups: List<ActualCategoryGroup>,
        onMoveCategory: (CategoryReorderPlanner.CategoryMove) -> Boolean = { false },
        onMoveGroup: (CategoryReorderPlanner.GroupMove) -> Boolean = { false },
    ) {
        BudgetScreen(categoryOrderContent = { onDone ->
            CategoryOrderList(groups, onDone, onMoveCategory = onMoveCategory, onMoveGroup = onMoveGroup)
        })
    }
}
