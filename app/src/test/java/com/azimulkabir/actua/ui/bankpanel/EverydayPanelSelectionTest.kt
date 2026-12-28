package com.azimulkabir.actua.ui.bankpanel

import com.azimulkabir.actua.data.bank.institution.Evidence
import com.azimulkabir.actua.data.bank.institution.OperationKind
import com.azimulkabir.actua.data.bank.institution.PanelRow
import com.azimulkabir.actua.data.bank.institution.StatementReading
import com.azimulkabir.actua.data.budget.model.ActualTransaction
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.darkColorScheme
import com.azimulkabir.actua.ui.components.DateDisplay
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EverydayPanelSelectionTest {
    @Test fun cardRemovedAtSyncFallsBackOnlyWithinCurrentPanel() {
        assertEquals("two", selectedPanelCard("two", listOf("one", "two")))
        assertEquals("one", selectedPanelCard("other-profile-card", listOf("one", "two")))
        assertNull(selectedPanelCard("two", emptyList()))
    }

    @Test fun statementSearchUsesOnlyMaskedDisplayFieldsAndVisibleOrIsoDate() {
        val row = PanelRow(ActualTransaction("local-identifier", "bank-link-id", 20261228, -2350L, null,
            "Café da Praça", null, "Alimentação", "private-note", true, false, null, false, null, false, null,
            null, null, null, rawSyncedData = "hidden-provider-field"), false,
            StatementReading(OperationKind.DEBIT_PURCHASE, Evidence.STRUCTURED, counterparty = "Café da Praça - 123.456.789-09",
                partyKey = "private-party-key", original = "private-raw-bank-description", providerId = "remote-row-id"))
        val previous = DateDisplay.format
        val text = try {
            DateDisplay.format = "DD/MM/YYYY"
            row.statementSearchKey()
        } finally {
            DateDisplay.format = previous
        }
        assertTrue(statementTerms(" CAFÉ   pracA alimentação 2026-12-28 ").all(text::contains))
        assertTrue(statementTerms("café 28/12/2026").all(text::contains))
        assertTrue(statementTerms("   ").isEmpty())
        listOf("123.456.789-09", "private", "provider-field", "local-identifier", "remote-row-id", "bank-link-id").forEach {
            assertFalse("Unexpected field in local search index: $it", text.contains(it))
        }
    }
    @Test fun hiddenStatementAmountsHaveNoSignColorInEitherTheme() {
        listOf(lightColorScheme(), darkColorScheme()).forEach { scheme ->
            listOf(-12345L, 0L, 12345L).forEach { cents ->
                assertEquals(scheme.onSurfaceVariant, statementAmountColor(scheme, cents, hidden = true, positiveColor = Color.Green))
            }
            assertEquals(Color.Green, statementAmountColor(scheme, 12345, hidden = false, positiveColor = Color.Green))
            assertEquals(scheme.onSurface, statementAmountColor(scheme, -12345, hidden = false, positiveColor = Color.Green))
        }
    }
}
