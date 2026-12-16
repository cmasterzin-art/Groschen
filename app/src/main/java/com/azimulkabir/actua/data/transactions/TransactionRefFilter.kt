package com.azimulkabir.actua.data.transactions

import com.azimulkabir.actua.model.Transaction

/**
 * A Transactions filter on one category and/or one account, held as ids so it keeps working when either is
 * renamed. A split matches when any of its lines uses the category.
 */
data class TransactionRefFilter(val categoryId: String? = null, val accountId: String? = null) {
    val isActive: Boolean get() = categoryId != null || accountId != null

    fun matches(transaction: Transaction): Boolean =
        (accountId == null || transaction.accountId == accountId) &&
            (categoryId == null || transaction.categoryId == categoryId || transaction.splits.any { it.categoryId == categoryId })

    /** The ids this filter names that [hasCategory] or [hasAccount] no longer recognise (deleted since it was saved). */
    fun missing(hasCategory: (String) -> Boolean, hasAccount: (String) -> Boolean): MissingRefs =
        MissingRefs(
            category = categoryId != null && !hasCategory(categoryId),
            account = accountId != null && !hasAccount(accountId),
        )
}

/** Which of a saved filter's referenced rows no longer exist. */
data class MissingRefs(val category: Boolean = false, val account: Boolean = false) {
    val any: Boolean get() = category || account
}
