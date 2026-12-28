package com.azimulkabir.actua.ui.reports

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.azimulkabir.actua.data.finance.MoneyFlow
import com.azimulkabir.actua.data.reports.*
import com.azimulkabir.actua.ui.components.BalanceVisibility
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.theme.ActuaTheme
import java.time.YearMonth
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "pt-rBR-w360dp-h720dp-xxhdpi")
class MonthlyClosePrivacyTest {
    @get:Rule val compose = createComposeRule()
    private val previouslyHidden = BalanceVisibility.hidden
    @After fun restore() { BalanceVisibility.hidden = previouslyHidden }
    private val month = YearMonth.of(2026, 12)
    private val category = "Synthetic confidential category"
    private val amount = 41577L
    private val report = MonthlyClose(month, month.atDay(28), MonthClosePeriod.CURRENT, amount, 132L,
        MoneyFlow(802, 0, 1), -123L, listOf(MonthlyCloseLimit("id", category, 132, 111)), null, 333L, 2, 1)

    @Test fun linksUseSelectedMonthAndNextCalendarMonthWithoutUpdatingEntries() {
        var budget = ""; var categories = ""; var bills = 0
        compose.setContent { ActuaTheme { MonthlyCloseContent(month, listOf(month), report, false, {}, {},
            { categories = it }, { bills++ }, { budget = it }, {}) } }
        click("monthlyCloseCategories")
        assertEquals("2026-12", categories)
        click("monthlyCloseBudget")
        assertEquals("2026-12", budget)
        click("monthlyCloseNextBudget")
        assertEquals("2027-01", budget)
        compose.onNodeWithTag("monthlyCloseScroll").performScrollToNode(hasTestTag("monthlyCloseBills"))
        compose.onNodeWithTag("monthlyCloseBills").assertTextContains("Abrir calendário atual de contas")
        click("monthlyCloseBills")
        assertEquals(1, bills)
    }

    @Test fun hidingAmountsAlsoHidesCategoryAndStatusCluesInAccessibilityTree() {
        BalanceVisibility.hidden = false
        val displayedMoney = formatMoneyCents(amount, false)
        compose.setContent { ActuaTheme { MonthlyCloseContent(month, listOf(month), report, false, {}, {}, {}, {}, {}, {}) } }
        assertTrue(compose.onAllNodesWithText(displayedMoney, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        compose.runOnIdle { BalanceVisibility.hidden = true }
        assertTrue(compose.onAllNodesWithText(displayedMoney, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        click("monthlyCloseBudget")
        assertTrue(compose.onAllNodesWithText(category, useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    }

    private fun click(tag: String) {
        compose.onNodeWithTag("monthlyCloseScroll").performScrollToNode(hasTestTag(tag))
        compose.onNodeWithTag(tag).performScrollTo().performClick()
    }
}
