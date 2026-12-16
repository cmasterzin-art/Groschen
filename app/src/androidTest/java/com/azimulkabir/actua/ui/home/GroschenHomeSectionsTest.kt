package com.azimulkabir.actua.ui.home

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.home.HomeLayout
import com.azimulkabir.actua.data.home.HomeSection
import com.azimulkabir.actua.model.Account
import com.azimulkabir.actua.ui.components.formatMoneyCents
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GroschenHomeSectionsTest {
    @get:Rule val compose = createComposeRule()

    private val figures = GroschenHomeFigures(
        overallBalanceCents = 150_000,
        accounts = listOf(Account(name = "Corrente", balance = 0, type = "checking", balanceCents = 150_000, id = "corrente")),
        monthIncomeCents = 300_000,
        monthExpenseCents = 120_000,
        cards = listOf(CardSummary("cartao", "Cartão", 30_000, null)),
        limits = listOf(LimitUsage("lazer", "Lazer", 45_000, 30_000), LimitUsage("mercado", "Mercado", 20_000, 80_000)),
    )

    private fun text(res: Int, vararg args: Any) =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(res, *args)

    @Test fun trackingHomeShowsTheFiveBlocksInOrder() {
        val sections = HomeLayout.default(tracking = true).visibleSections
        compose.setContent {
            MaterialTheme {
                // Tall enough that every block is composed at once, so their positions can be compared.
                HomeScreen(
                    modifier = Modifier.requiredHeight(6_000.dp),
                    projection = HomeDashboardProjection.empty().copy(groschen = figures),
                    sections = sections,
                    hasFab = true,
                )
            }
        }
        val tops = HomeSection.GROSCHEN.map { section ->
            compose.onNodeWithTag(section.blockTag).assertExists().getUnclippedBoundsInRoot().top.value
        }
        assertEquals(tops.sorted(), tops)
        assertEquals(tops.size, tops.toSet().size)
    }

    @Test fun anOverspentLimitShowsAFullBarAndTheExcess() {
        compose.setContent {
            MaterialTheme {
                SpendingLimitsSection(figures.limits, hideDecimals = false, onBudgetClick = {}, onCategoryClick = {})
            }
        }
        compose.onNodeWithTag("limitBar_lazer")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo(1f, 0f..1f)))
        compose.onNodeWithText(text(R.string.home_limit_over, formatMoneyCents(15_000, false))).assertExists()
        compose.onNodeWithTag("limitBar_mercado")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo(0.25f, 0f..1f)))
    }
}
