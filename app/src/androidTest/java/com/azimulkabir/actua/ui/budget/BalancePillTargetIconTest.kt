package com.azimulkabir.actua.ui.budget

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.azimulkabir.actua.model.BudgetProgressState
import com.azimulkabir.actua.model.TargetFunding
import com.azimulkabir.actua.model.BudgetTarget
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.theme.CategoryStatusColorState
import com.azimulkabir.actua.ui.theme.LocalCategoryStatusColors
import com.azimulkabir.actua.ui.theme.categoryStatusColor
import com.azimulkabir.actua.ui.theme.statusTextColor
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** #1278, #1287: a balance pill shows a target icon only for a category with a target, in the Plan and table views. */
@RunWith(AndroidJUnit4::class)
class BalancePillTargetIconTest {
    @get:Rule val compose = createComposeRule()

    private fun icons() = compose.onAllNodesWithContentDescription("Has a target")

    @Test fun overfundedAmountAndIconUseTheirStatusColorInEitherPalette() {
        val status = BudgetProgressState.GOAL_OVERFUNDED
        val state = CategoryStatusColorState(ApplicationProvider.getApplicationContext())
        val originalAccent = state.colorBudgetedAmounts
        val scheme = lightColorScheme(primary = Color(0xFF1465AC), tertiary = Color(0xFF69369A))
        var expectedColor = Color.Unspecified

        try {
            state.updateColorBudgetedAmounts(false)
            compose.setContent {
                MaterialTheme(colorScheme = scheme) {
                    // A fixed high density gives the 14dp icon's thin strokes fully covered pixels; at the
                    // emulators' low density every stroke pixel is anti-aliased and never the exact color.
                    CompositionLocalProvider(
                        LocalCategoryStatusColors provides state,
                        LocalDensity provides Density(density = 4f, fontScale = 1f),
                    ) {
                        expectedColor = statusTextColor(categoryStatusColor(status))
                        BalancePill(18_475L, false, status, targetFunding = TargetFunding.OVERFUNDED)
                    }
                }
            }

            val amount = compose.onNodeWithText(formatMoneyCents(18_475L, false), useUnmergedTree = true)
            val icon = compose.onNodeWithContentDescription("Funded past goal", useUnmergedTree = true)

            fun assertColor(node: SemanticsNodeInteraction) {
                val pixels = node.captureToImage().toPixelMap()
                assertTrue((0 until pixels.height).any { y ->
                    (0 until pixels.width).any { x -> pixels[x, y] == expectedColor }
                })
            }

            assertColor(amount)
            assertColor(icon)

            compose.runOnIdle { state.updateColorBudgetedAmounts(true) }
            compose.waitForIdle()

            assertColor(amount)
            assertColor(icon)
        } finally {
            compose.runOnIdle { state.updateColorBudgetedAmounts(originalAccent) }
        }
    }

    @Test fun aCategoryWithATargetShowsTheIcon() {
        compose.setContent {
            MaterialTheme { BalancePill(10_000, false, BudgetProgressState.FUNDED, targetFunding = TargetFunding.PLAIN) }
        }
        icons().assertCountEquals(1)
    }

    @Test fun regularBadgesAnnounceTheAutomationType() {
        compose.setContent {
            MaterialTheme {
                BalancePill(10_000, false, BudgetProgressState.FUNDED,
                    targetFunding = TargetFunding.PLAIN, targetType = BudgetTarget.Type.FIXED)
                BalancePill(10_000, false, BudgetProgressState.FUNDED,
                    tableAmount = true, targetFunding = TargetFunding.PLAIN, targetType = BudgetTarget.Type.HISTORICAL)
            }
        }
        compose.onNodeWithContentDescription("Fixed amount").assertExists()
        compose.onNodeWithContentDescription("From history").assertExists()
        icons().assertCountEquals(0)
    }

    @Test fun fundingStatusTakesPrecedenceOverTheAutomationType() {
        compose.setContent {
            MaterialTheme {
                BalancePill(10_000, false, BudgetProgressState.GOAL_IN_PROGRESS,
                    targetFunding = TargetFunding.PLAIN, targetType = BudgetTarget.Type.FIXED, goalFraction = 0.25f)
                BalancePill(10_000, false, BudgetProgressState.GOAL_REACHED,
                    tableAmount = true, targetFunding = TargetFunding.REACHED, targetType = BudgetTarget.Type.HISTORICAL)
            }
        }
        compose.onNodeWithContentDescription("25% funded").assertExists()
        compose.onNodeWithContentDescription("Goal reached").assertExists()
        compose.onNodeWithContentDescription("Fixed amount").assertDoesNotExist()
        compose.onNodeWithContentDescription("From history").assertDoesNotExist()
    }

    private fun assertDescribedAs(state: TargetFunding, description: String) {
        compose.setContent {
            MaterialTheme { BalancePill(10_000, false, BudgetProgressState.FUNDED, targetFunding = state) }
        }
        compose.onAllNodesWithContentDescription(description).assertCountEquals(1)
    }

    @Test fun notStartedGoalIsDescribed() = assertDescribedAs(TargetFunding.NOT_STARTED, "Goal not started")
    @Test fun partialGoalIsDescribed() = assertDescribedAs(TargetFunding.PARTIAL, "Goal in progress")
    @Test fun reachedGoalIsDescribed() = assertDescribedAs(TargetFunding.REACHED, "Goal reached")
    @Test fun overfundedGoalIsDescribed() = assertDescribedAs(TargetFunding.OVERFUNDED, "Funded past goal")

    @Test fun aCategoryWithoutATargetShowsNoIcon() {
        compose.setContent {
            MaterialTheme { BalancePill(10_000, false, BudgetProgressState.FUNDED) }
        }
        icons().assertCountEquals(0)
    }

    @Test fun theTableViewShowsTheIconToo() {
        compose.setContent {
            MaterialTheme { BalancePill(10_000, false, BudgetProgressState.FUNDED, targetFunding = TargetFunding.PLAIN, tableAmount = true) }
        }
        icons().assertCountEquals(1)
    }

    @Test fun theTableViewShowsTheGoalRingInsideThePill() {
        compose.setContent {
            MaterialTheme {
                BalancePill(10_000, false, BudgetProgressState.GOAL_IN_PROGRESS,
                    targetFunding = TargetFunding.PARTIAL, goalFraction = 0.4f, tableAmount = true)
            }
        }
        compose.onNodeWithContentDescription("40% funded").assertExists()
        compose.onNodeWithContentDescription("Goal in progress").assertDoesNotExist()
    }

    @Test fun aTableCategoryWithoutATargetShowsNoIcon() {
        compose.setContent {
            MaterialTheme { BalancePill(10_000, false, BudgetProgressState.FUNDED, tableAmount = true) }
        }
        icons().assertCountEquals(0)
    }

    @Test fun hidingGoalIconsRemovesTheIconInBothViews() {
        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalShowGoalIcons provides false) {
                    BalancePill(10_000, false, BudgetProgressState.FUNDED, targetFunding = TargetFunding.PLAIN)
                    BalancePill(10_000, false, BudgetProgressState.FUNDED, targetFunding = TargetFunding.PLAIN, tableAmount = true)
                }
            }
        }
        icons().assertCountEquals(0)
    }
}
