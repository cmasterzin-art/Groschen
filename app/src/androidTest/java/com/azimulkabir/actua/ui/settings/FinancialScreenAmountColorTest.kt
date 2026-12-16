package com.azimulkabir.actua.ui.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.azimulkabir.actua.data.schedules.ActualScheduleSummary
import com.azimulkabir.actua.data.schedules.BillCalendarItem
import com.azimulkabir.actua.data.schedules.DayDate
import com.azimulkabir.actua.data.schedules.ScheduleAmountOp
import com.azimulkabir.actua.data.schedules.ScheduleDateCondition
import com.azimulkabir.actua.data.schedules.ScheduleListItem
import com.azimulkabir.actua.data.schedules.ScheduleStatus
import com.azimulkabir.actua.data.schedules.ScheduledAmount
import com.azimulkabir.actua.model.CreditCardConfig
import com.azimulkabir.actua.model.CreditCardStatus
import com.azimulkabir.actua.model.LoanConfig
import com.azimulkabir.actua.model.LoanStatus
import com.azimulkabir.actua.model.PickerChoices
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.theme.danger
import com.azimulkabir.actua.ui.theme.success
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FinancialScreenAmountColorTest {
    @get:Rule val compose = createComposeRule()

    private val colors = lightColorScheme()
    private var danger = Color.Unspecified
    private var success = Color.Unspecified

    @Test fun scheduledAmountsUseTheColorForTheirSign() {
        showScreen {
            SchedulesScreen(
                schedules = listOf(schedule("Rent", -1_250L), schedule("Income", 9_350L), schedule("Zero", 0L)),
                hideDecimalPlaces = false,
                canAdd = true,
                onBack = {},
                onAdd = {},
                onFind = {},
                onCalendar = {},
                onEdit = {},
                onPost = { _, _ -> },
                onSkip = {},
                onSetCompleted = { _, _ -> },
                onDelete = {},
            )
        }

        assertColor(amountNode(-1_250L), danger)
        assertColor(amountNode(9_350L), success)
        assertColor(amountNode(0L), colors.onSurface)
    }

    @Test fun negativeCreditCardBalanceUsesDangerColor() {
        val card = CreditCardStatus(
            "visa", "Visa fixture", -12_350L, CreditCardConfig(20), 2_000L, 10_000L, closed = false,
        )
        showScreen {
            CreditCardsScreen(
                cards = listOf(card), accounts = emptyList(), hideDecimalPlaces = false,
                onBack = {}, onSave = { _, _, _, _ -> }, onRemove = {},
            )
        }
        assertColor(compose.onNodeWithContentDescription(card.accountName, substring = true), danger)
    }

    @Test fun negativeLoanBalanceUsesDangerColor() {
        val loan = LoanStatus("loan", "Loan fixture", -120_000L, LoanConfig(200_000L, 4.0, 20_000L), closed = false)
        showScreen {
            LoansScreen(
                loans = listOf(loan), accounts = emptyList(), categoryChoices = PickerChoices.categories(emptyList()),
                hideDecimalPlaces = false, onBack = {}, onSave = { _, _ -> }, onRemove = {},
            )
        }
        assertColor(compose.onNodeWithContentDescription(loan.accountName, substring = true), danger)
    }

    @Test fun negativeBillAmountUsesDangerColor() {
        val amount = -2_750L
        val bill = BillCalendarItem("rent", DayDate.today(), "Rent fixture", amount, null, null, ScheduleStatus.DUE)
        showScreen {
            BillsCalendarScreen(
                loadItems = { _, _, _ -> listOf(bill) }, refreshKey = 0, hideDecimalPlaces = false,
                onBack = {}, onAddSchedule = {}, onConfigureCards = {}, onEditSchedule = {},
                onPost = { _, _ -> }, onSkip = {}, onDelete = {},
            )
        }

        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(formatMoneyCents(amount, false), useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        assertColor(amountNode(amount).performScrollTo(), danger)
    }

    private fun showScreen(content: @Composable () -> Unit) {
        compose.setContent {
            MaterialTheme(colorScheme = colors) {
                danger = colors.danger
                success = colors.success
                content()
            }
        }
    }

    private fun amountNode(amount: Long) =
        compose.onNodeWithText(formatMoneyCents(amount, false), useUnmergedTree = true)

    private fun assertColor(node: SemanticsNodeInteraction, expected: Color) {
        val pixels = node.captureToImage().toPixelMap()
        assertTrue((0 until pixels.height).any { y ->
            (0 until pixels.width).any { x -> pixels[x, y] == expected }
        })
    }

    private fun schedule(name: String, amount: Long): ScheduleListItem {
        val day = DayDate(2026, 10, 15)
        return ScheduleListItem(
            ActualScheduleSummary(
                name, name, null, day, null, null, "checking", null,
                ScheduledAmount.Fixed(amount), ScheduleAmountOp.EXACT, "is", ScheduleDateCondition.Fixed(day),
                false, false, null, null, false, null, null, null,
            ),
            ScheduleStatus.UPCOMING,
            "Checking",
            null,
        )
    }
}
