package com.azimulkabir.actua.ui.transactions

import com.azimulkabir.actua.model.SplitLine

internal sealed interface SplitChange {
    data object All : SplitChange
    data class Line(val index: Int, val line: SplitLine) : SplitChange
    data class Transfer(val payee: String) : SplitChange
}

/** Blank placeholder lines can disappear directly. A saved child or any entered field deserves a confirmation. */
internal fun hasEnteredSplitDetails(line: SplitLine): Boolean =
    line.childId != null || line.categoryId != null || line.category.isNotBlank() || line.payee.isNotBlank() ||
        line.notes.isNotBlank() || line.amountCents != 0L || line.isOpposite
