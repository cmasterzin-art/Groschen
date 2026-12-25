package com.azimulkabir.actua.ui.transactions

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.model.Transaction
import com.azimulkabir.actua.model.Type
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class TransactionRowNotesTest {
    @get:Rule val compose = createComposeRule()

    private val transaction = Transaction(
        id = "demo",
        date = "2026-12-05",
        payee = "Market",
        category = "Groceries",
        account = "Checking",
        amount = -15,
        cleared = false,
        notes = "Weekly shopping at the market with fresh fruit and vegetables #food",
    )

    @Test fun categoryAndNoteShareTwoLinesAndYieldSpaceToTheRunningBalance() {
        var runningBalance by mutableStateOf<Long?>(null)
        compose.setContent {
            MaterialTheme {
                Box(Modifier.width(310.dp)) {
                    TransactionRow(
                        transaction, hideDecimalPlaces = false, showDate = true, showAccount = false,
                        onClick = {}, onLongClick = {}, tagColors = mapOf("food" to "#357A38"),
                        runningBalanceCents = runningBalance,
                    )
                }
            }
        }

        val line = "Groceries •\u00A0${transaction.notes}"
        val withoutBalance = textLayout(line)
        assertEquals(2, withoutBalance.lineCount)
        assertTrue(withoutBalance.getLineEnd(0) > "Groceries •\u00A0".length)

        compose.runOnIdle { runningBalance = 98_765_432_109_876L }
        val withBalance = textLayout(line)
        assertEquals(2, withBalance.lineCount)
        assertTrue(withBalance.layoutInput.constraints.maxWidth < withoutBalance.layoutInput.constraints.maxWidth)
    }

    /** A category is plain text; a transfer keeps its pill, because it can be tapped. */
    @Test fun onlyATransferIsAPillBesideANote() {
        val pill = Color(0xFFA5D6A7)
        var shown by mutableStateOf(transaction.copy(notes = "Short note"))
        compose.setContent {
            MaterialTheme(colorScheme = lightColorScheme(secondaryContainer = pill)) {
                TransactionRow(
                    shown, hideDecimalPlaces = false, showDate = false, showAccount = false,
                    onClick = {}, onLongClick = {}, tagColors = emptyMap(),
                )
            }
        }
        fun edgeOfLabel(): Color {
            val label = "Groceries •\u00A0Short note"
            val placeholder = requireNotNull(textLayout(label).placeholderRects.single())
            val pixels = compose.onNodeWithText(label, useUnmergedTree = true).captureToImage().toPixelMap()
            val y = placeholder.center.y.toInt().coerceIn(0, pixels.height - 1)
            return pixels[(placeholder.left.toInt() + 5).coerceIn(0, pixels.width - 1), y]
        }

        assertTrue(edgeOfLabel() != pill)
        compose.runOnIdle { shown = shown.copy(type = Type.TRANSFER, transferAccount = "Savings") }
        assertEquals(pill, edgeOfLabel())
    }

    @Test fun aTagIsAPillPaddedLikeTheCategoryPill() {
        val tagged = transaction.copy(notes = "Weekly #food")
        compose.setContent {
            MaterialTheme {
                TransactionRow(
                    tagged, hideDecimalPlaces = false, showDate = false, showAccount = false,
                    onClick = {}, onLongClick = {}, tagColors = mapOf("food" to "#357A38"),
                )
            }
        }

        val pills = textLayout("Groceries •\u00A0Weekly #food").placeholderRects.filterNotNull()
        assertEquals(2, pills.size)
        assertEquals(pills[0].height, pills[1].height, 0.5f)
    }

    @Test fun aNoteWithNoCategoryHasNoLeadingBullet() {
        val offBudget = transaction.copy(category = "", accountOffBudget = true, notes = "Short note")
        compose.setContent {
            MaterialTheme {
                TransactionRow(
                    offBudget, hideDecimalPlaces = false, showDate = false, showAccount = false,
                    onClick = {}, onLongClick = {}, tagColors = emptyMap(),
                )
            }
        }

        assertEquals(1, textLayout("Short note").lineCount)
    }

    private fun textLayout(label: String): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(label, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        return results.single()
    }
}
