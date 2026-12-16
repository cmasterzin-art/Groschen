package com.azimulkabir.actua.data.transactions

import com.azimulkabir.actua.ui.components.parseStoredDate
import java.time.LocalDate

/**
 * An inclusive start/end date filter for the Transactions list. Either end may be open, so a range with only a
 * start means "from that day on" and one with only an end means "up to that day".
 */
data class TransactionDateRange(val start: LocalDate? = null, val end: LocalDate? = null) {
    val isActive: Boolean get() = start != null || end != null

    /** True when [date] falls inside the range; an inactive range matches everything, even unreadable dates. */
    fun contains(date: LocalDate): Boolean =
        (start == null || !date.isBefore(start)) && (end == null || !date.isAfter(end))

    /** [contains] for a stored transaction date; a date that can't be read matches only an inactive range. */
    fun containsStored(value: String): Boolean {
        if (!isActive) return true
        val date = parseStoredDate(value) ?: return false
        return contains(date)
    }
}
