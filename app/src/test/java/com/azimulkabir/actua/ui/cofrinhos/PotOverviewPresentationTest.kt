package com.azimulkabir.actua.ui.cofrinhos

import com.azimulkabir.actua.data.bank.institution.PotAmount
import com.azimulkabir.actua.data.bank.institution.PotRecord
import com.azimulkabir.actua.data.bank.institution.PotSettings
import com.azimulkabir.actua.data.bank.institution.PotSort
import com.azimulkabir.actua.data.bank.institution.PotSource
import com.azimulkabir.actua.data.bank.institution.PotView
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

class PotOverviewPresentationTest {
    private fun pot(id: String, cents: Long, source: PotSource = PotSource.RESERVED,
        amount: PotAmount = PotAmount.KNOWN, goal: Long? = null) =
        PotView(id, source, id, cents, PotSettings(id, goalCents = goal), "account", amount = amount)

    @Test fun missingBankAmountLocalOnlyAndHistoricalNeverBecomeReportedZero() {
        val local = pot("local", 10_000L, PotSource.LOCAL)
        val zero = pot("zero", 0)
        val missing = pot("missing", 0, amount = PotAmount.MISSING)
        val foreign = pot("foreign", 50_000, amount = PotAmount.OTHER_CURRENCY)
        val day = LocalDate.of(2026, 12, 1)
        val historical = zero.copy(record = PotRecord("former", day, missingSince = day))
        assertEquals(ReportedPotState.NOT_REPORTED, reportedPotState(listOf(local, historical)))
        assertEquals(ReportedPotState.NOT_REPORTED, reportedPotState(listOf(missing, foreign)))
        assertEquals(ReportedPotState.PARTIAL, reportedPotState(listOf(zero, foreign, local)))
        assertEquals(ReportedPotState.COMPLETE, reportedPotState(listOf(zero, historical, local)))
    }

    @Test fun unknownsNeverTakeTheLeadInAmountAndGoalSorts() {
        val unknown = pot("missing", 500_000, amount = PotAmount.MISSING, goal = 1_000)
        val zero = pot("zero", 0, goal = 100)
        val known = pot("balance", 50, goal = 100)
        val pots = listOf(unknown, zero, known)
        assertEquals(listOf(known, zero, unknown), overviewPotOrder(PotSort.BALANCE_HIGH, pots))
        assertEquals(listOf(zero, known, unknown), overviewPotOrder(PotSort.BALANCE_LOW, pots))
        assertEquals(listOf(known, zero, unknown), overviewPotOrder(PotSort.GOAL, pots))
    }

    @Test fun storedDateLookupDoesNotDependOnDeviceDigitShapes() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("ar-EG"))
            assertEquals(true, inMonth("2026-12-31", YearMonth.of(2026, 12)))
            assertEquals(false, inMonth("20270101", YearMonth.of(2026, 12)))
        } finally {
            Locale.setDefault(previous)
        }
    }
}
