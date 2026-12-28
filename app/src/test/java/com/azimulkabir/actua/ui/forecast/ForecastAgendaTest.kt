package com.azimulkabir.actua.ui.forecast

import com.azimulkabir.actua.data.forecast.CommitmentSource
import com.azimulkabir.actua.data.forecast.CommitmentStatus
import com.azimulkabir.actua.data.forecast.ForecastCommitment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ForecastAgendaTest {
    private val end = LocalDate.of(2028, 2, 29)

    private fun item(key: String, date: LocalDate = end, status: CommitmentStatus = CommitmentStatus.PLANNED,
        dated: Boolean = true, amount: Boolean = true) = ForecastCommitment(
        key, CommitmentSource.CARD_BILL, key, "bank", if (amount) -1500 else 0, date, date,
        status = status, dateKnown = dated, amountKnown = amount,
    )

    @Test fun aMissingDueDateNeverBecomesAnEventOnFebruary29() {
        val unknown = item("unknown", dated = false)
        val known = item("known")
        val agenda = ForecastAgenda(listOf(known, unknown), AgendaFilter.ALL)
        assertEquals(listOf(known), agenda.byDate[end])
        assertEquals(listOf(AgendaEntry.Day(null), AgendaEntry.Item(unknown), AgendaEntry.Day(end), AgendaEntry.Item(known)),
            agenda.entries(null))
        assertEquals(listOf(AgendaEntry.Day(end), AgendaEntry.Item(known)), agenda.entries(end))
        assertTrue(agenda.entries(end.minusDays(1)).isEmpty())
    }

    @Test fun reviewIncludesMissingAmountsAndPendingMatchesButNotSettledItems() {
        val pending = item("candidate", end.minusDays(1), CommitmentStatus.NEEDS_REVIEW).copy(singleExactSuggestion = true)
        val unknown = item("unknown", amount = false)
        val paid = item("paid", status = CommitmentStatus.PAID)
        val planned = item("planned")
        val items = listOf(unknown, paid, planned, pending)
        fun ids(filter: AgendaFilter) = ForecastAgenda(items, filter).entries(null).filterIsInstance<AgendaEntry.Item>().map { it.commitment.key }
        assertEquals(listOf("candidate", "unknown", "paid", "planned"), ids(AgendaFilter.ALL))
        assertEquals(listOf("candidate", "unknown", "planned"), ids(AgendaFilter.OPEN))
        assertEquals(listOf("candidate", "unknown"), ids(AgendaFilter.REVIEW))
        assertTrue(pending.isOpen && pending.isOutflow) // A filter is not a payment or a mutation.
    }
}
