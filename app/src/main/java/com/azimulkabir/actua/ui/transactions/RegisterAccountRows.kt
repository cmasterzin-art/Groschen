package com.azimulkabir.actua.ui.transactions

import com.azimulkabir.actua.model.Transaction

/** Prefer both stable IDs, including when a saved display name is stale. A name-only row may
 * represent either profile: allow it only when the caller established the name is unambiguous. */
internal fun matchesRegisterAccount(
    row: Transaction, name: String?, id: String?, allowNameOnlyRows: Boolean,
): Boolean = when {
    name == null && id == null -> true
    id != null && row.accountId != null -> row.accountId == id
    else -> allowNameOnlyRows && name != null && row.account == name
}

// transactions must be newest-first (as loaded from Actual); reversing gives the chronological fold order.
internal fun accountRunningBalances(
    transactions: List<Transaction>, accountName: String, accountId: String? = null, allowNameOnlyRows: Boolean = true,
): Map<String, Long> {
    var balance = 0L
    val balances = LinkedHashMap<String, Long>()
    for (transaction in transactions.asReversed()) {
        if (!matchesRegisterAccount(transaction, accountName, accountId, allowNameOnlyRows)) continue
        balance += transaction.amountCents
        balances[transaction.id] = balance
    }
    return balances
}
