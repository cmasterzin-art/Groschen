package com.azimulkabir.actua.ui.home

import com.azimulkabir.actua.data.finance.MoneyFlow
import com.azimulkabir.actua.data.finance.MoneyNature
import com.azimulkabir.actua.data.finance.MoneySummary
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.bank.institution.HomeBank
import com.azimulkabir.actua.data.bank.institution.LoanContract
import com.azimulkabir.actua.data.bank.institution.LoanDue
import com.azimulkabir.actua.data.bank.institution.PotSettings
import com.azimulkabir.actua.data.bank.institution.PotSource
import com.azimulkabir.actua.data.bank.institution.PotView
import com.azimulkabir.actua.data.bank.institution.YieldAmount
import com.azimulkabir.actua.data.budget.model.ActualAccount
import com.azimulkabir.actua.data.budget.model.ActualAccountType
import com.azimulkabir.actua.data.forecast.ForecastBuilder
import com.azimulkabir.actua.data.forecast.ForecastSource
import com.azimulkabir.actua.data.home.HomeLayout
import com.azimulkabir.actua.data.home.HomeSection
import com.azimulkabir.actua.model.Account
import com.azimulkabir.actua.ui.components.formatMoneyCents
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class GroschenHomeSectionsTest {
    @get:Rule val compose = createComposeRule()

    private val figures = GroschenHomeFigures(
        overallBalanceCents = 150_000,
        accounts = listOf(Account(name = "Corrente", balance = 0, type = "checking", balanceCents = 150_000, id = "corrente")),
        money = MoneySummary(mapOf(MoneyNature.INCOME to MoneyFlow(300_000, 0, 1), MoneyNature.EXPENSE to MoneyFlow(0, 120_000, 1), MoneyNature.PENDING to MoneyFlow(20_000, 35_000, 4))),
        cards = listOf(CardSummary("cartao", "Cartão", 30_000, null)),
        limits = listOf(LimitUsage("lazer", "Lazer", 45_000, 30_000), LimitUsage("mercado", "Mercado", 20_000, 80_000)),
    )

    private fun text(res: Int, vararg args: Any) =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(res, *args)

    private val pot = PotView("reserved:corrente:1", PotSource.RESERVED, "Viagem", 50_000, PotSettings("reserved:corrente:1"), "corrente")
    private val loan = LoanContract("1", "Crédito", null, outstandingCents = 20_000)
    private val bank = HomeBank(
        accountsCents = 150_000, potsCents = 50_000, potsInsideCents = 0, debtsCents = 20_000, doubts = emptySet(), pots = listOf(pot), yieldMonth = YieldAmount(),
        dues = listOf(loan to LoanDue(LocalDate.of(2027, 1, 10), 10_000, projected = true)), pastDue = 0, updatedAt = null, stale = false,
    )

    private val forecast = ForecastBuilder.build(ForecastSource(
        LocalDate.of(2026, 4, 16), java.time.Instant.EPOCH,
        listOf(ActualAccount("corrente", "Corrente", ActualAccountType.CHECKING, false, false, 0.0, 150_000)),
        emptyList(), emptyList(), emptyList(), emptyList(), emptyList(),
    ))

    private fun showHome(bank: HomeBank?) = compose.setContent {
        MaterialTheme {
            // Tall enough that every block is composed at once, so their positions can be compared.
            HomeScreen(
                modifier = Modifier.requiredHeight(6_000.dp),
                projection = HomeDashboardProjection.empty().copy(groschen = figures),
                sections = HomeLayout.default(tracking = true).visibleSections,
                hasFab = true,
                bank = bank, forecast = forecast,
            )
        }
    }

    private fun assertInOrder(sections: List<HomeSection>) {
        val tops = sections.map { section ->
            compose.onNodeWithTag(section.blockTag).assertExists().getUnclippedBoundsInRoot().top.value
        }
        assertEquals(tops.sorted(), tops)
        assertEquals(tops.size, tops.toSet().size)
    }

    private val fromBanks = listOf(HomeSection.NET_WORTH, HomeSection.MY_COFRINHOS, HomeSection.COMMITMENTS)

    @Test fun trackingHomeShowsEveryBlockInOrderWithALinkedBank() {
        showHome(bank)
        assertInOrder(HomeSection.GROSCHEN - HomeSection.OVERALL_BALANCE)
        // The forecast is the one highlight; the balance is beside "Accounts".
        compose.onNodeWithTag(HomeSection.OVERALL_BALANCE.blockTag).assertDoesNotExist()
    }

    /** Someone without cofrinhos or contracts keeps the Home they had: no empty blocks. */
    @Test fun trackingHomeShowsItsBlocksInOrderWithoutABank() {
        showHome(null)
        assertInOrder(HomeSection.GROSCHEN - fromBanks.toSet() - HomeSection.OVERALL_BALANCE)
        fromBanks.forEach { compose.onNodeWithTag(it.blockTag).assertDoesNotExist() }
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
