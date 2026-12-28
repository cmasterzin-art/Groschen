package com.azimulkabir.actua.ui.transactions

import com.azimulkabir.actua.model.Transaction

/** A net amount for the rows currently shown, not an account balance; scheduled projections never count. */
internal data class RegisterSummary(val count: Int, val netCents: Long)

internal fun registerSummary(rows: List<Transaction>, categoryName: String?, categoryId: String?): RegisterSummary {
    var count = 0
    var net = 0L
    for (row in rows) {
        if (row.isUpcoming) continue
        count++
        net += postedContributionCents(row, categoryName, categoryId) ?: 0L
    }
    return RegisterSummary(count, net)
}

/** A category filter owns its matching split lines, not the whole receipt. IDs distinguish identically named categories. */
internal fun postedContributionCents(row: Transaction, categoryName: String?, categoryId: String?): Long? {
    if (row.isUpcoming) return null
    if (categoryName == null && categoryId == null) return row.amountCents
    fun matches(label: String, id: String?): Boolean = if (categoryId != null) id == categoryId else label == categoryName
    if (row.splits.isEmpty()) return row.amountCents.takeIf { matches(row.category, row.categoryId) }
    var found = false
    var sum = 0L
    for (line in row.splits) {
        if (!matches(line.category, line.categoryId)) continue
        found = true
        val negative = (row.amountCents < 0L) != line.isOpposite
        sum += if (negative) -line.amountCents else line.amountCents
    }
    return sum.takeIf { found }
}
