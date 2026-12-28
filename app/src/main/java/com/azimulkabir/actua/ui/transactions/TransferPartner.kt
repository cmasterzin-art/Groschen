package com.azimulkabir.actua.ui.transactions

import com.azimulkabir.actua.model.Transaction

/**
 * The register row on the other side of a transfer, for "Go to other side" (upstream #9326). The pair is
 * linked by `transfer_id`; when the other side belongs to a split transaction the partner is the split's
 * parent row, which is what the register lists. Null for anything that isn't a transfer or whose other
 * side isn't loaded.
 */
internal fun transferPartner(transaction: Transaction, all: List<Transaction>): Transaction? {
    val partnerId = transaction.transferTransactionId ?: return null
    return all.firstOrNull { it.id == partnerId && it.id != transaction.id }
        ?: all.firstOrNull { parent -> parent.id != transaction.id && parent.splits.any { it.childId == partnerId } }
}

/**
 * The position of transaction [id] in the register's lazy list, which opens with the account details (for an
 * account), an optional bank difference notice and the total row, then lists the rows: under one sticky header per date when [grouped], or
 * straight through. Null when [id] isn't a listed row.
 */
internal fun registerItemIndex(
    hasAccountDetails: Boolean,
    grouped: Boolean,
    visible: List<Transaction>,
    groupedByDate: Map<String, List<Transaction>>,
    id: String,
    hasBankBalanceNotice: Boolean = false,
): Int? {
    var position = 1 + (if (hasAccountDetails) 1 else 0) + (if (hasBankBalanceNotice) 1 else 0)
    if (!grouped) {
        val index = visible.indexOfFirst { it.id == id }
        return if (index < 0) null else position + index
    }
    for ((_, rows) in groupedByDate) {
        position += 1
        val index = rows.indexOfFirst { it.id == id }
        if (index >= 0) return position + index
        position += rows.size
    }
    return null
}
