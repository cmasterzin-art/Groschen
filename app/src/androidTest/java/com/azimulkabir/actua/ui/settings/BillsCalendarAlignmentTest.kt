package com.azimulkabir.actua.ui.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.schedules.BillCalendarItem
import com.azimulkabir.actua.data.schedules.DayDate
import com.azimulkabir.actua.data.schedules.ScheduleStatus
import com.azimulkabir.actua.ui.components.formatMoneyCents
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BillsCalendarAlignmentTest {
    @get:Rule val compose = createComposeRule()

    @Test fun amountSeparatorAndDueLabelShareABaselineInBothTabs() {
        val today = DayDate.today()
        val recurring = BillCalendarItem(
            "rent", today.addingDays(5), "Rent fixture", -1_234L, null, null, ScheduleStatus.UPCOMING,
        )
        val cardBill = BillCalendarItem(
            "card", today.addingDays(7), "Card fixture", -4_567L, null, null, ScheduleStatus.UPCOMING,
            isCreditCard = true,
        )
        compose.setContent {
            MaterialTheme {
                BillsCalendarScreen(
                    loadItems = { _, _, cardMode -> listOf(if (cardMode) cardBill else recurring) },
                    refreshKey = 0, hideDecimalPlaces = false, onBack = {},
                    onAddSchedule = {}, onConfigureCards = {}, onEditSchedule = {},
                    onPost = { _, _ -> }, onSkip = {}, onDelete = {},
                )
            }
        }

        val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources
        for ((bill, days) in listOf(recurring to 5, cardBill to 7)) {
            if (bill.isCreditCard) {
                compose.onNodeWithText(resources.getString(R.string.fs_card_bills)).performScrollTo().performClick()
            }
            val amount = formatMoneyCents(bill.amountCents, false)
            val due = resources.getQuantityString(R.plurals.fs_due_in_days, days, days)
            compose.waitUntil(5_000) {
                compose.onAllNodesWithText(amount, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText(amount, useUnmergedTree = true).performScrollTo()
            assertEquals(baseline(amount), baseline("·"), 1f)
            assertEquals(baseline(amount), baseline(due), 1f)
        }
    }

    private fun baseline(text: String): Float {
        val node = compose.onNodeWithText(text, useUnmergedTree = true)
        val layouts = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return node.fetchSemanticsNode().boundsInRoot.top + layouts.single().firstBaseline
    }
}
