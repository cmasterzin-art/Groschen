package com.azimulkabir.actua.ui.forecast

import com.azimulkabir.actua.data.forecast.CommitmentStatus
import com.azimulkabir.actua.data.forecast.ForecastCommitment
import java.time.LocalDate

/** A display filter, not a change to what is reserved or to the forecast calculation. */
internal enum class AgendaFilter {
    ALL, OPEN, REVIEW;

    fun includes(item: ForecastCommitment): Boolean = when (this) {
        ALL -> true
        OPEN -> item.isOpen
        REVIEW -> item.isOpen && (!item.reliable || item.status == CommitmentStatus.NEEDS_REVIEW)
    }
}

internal sealed interface AgendaEntry {
    val key: String

    data class Day(val date: LocalDate?) : AgendaEntry {
        override val key: String = "day-${date ?: "unknown"}"
    }

    data class Item(val commitment: ForecastCommitment) : AgendaEntry {
        override val key: String = commitment.key
    }
}

internal class ForecastAgenda(commitments: List<ForecastCommitment>, filter: AgendaFilter) {
    private val visible = commitments.filter(filter::includes)
    // Unknown due dates have a placeholder for conservative arithmetic. It is NOT a calendar date.
    val byDate: Map<LocalDate, List<ForecastCommitment>> =
        visible.filter { it.dateKnown }.groupBy { it.dueDate }.toSortedMap()
    private val undated = visible.filterNot { it.dateKnown }

    fun entries(selected: LocalDate?): List<AgendaEntry> = buildList {
        fun group(date: LocalDate?, list: List<ForecastCommitment>) {
            add(AgendaEntry.Day(date))
            list.forEach { add(AgendaEntry.Item(it)) }
        }
        if (selected == null) {
            if (undated.isNotEmpty()) group(null, undated)
            byDate.forEach { (date, list) -> group(date, list) }
        } else {
            byDate[selected]?.let { group(selected, it) }
        }
    }
}
