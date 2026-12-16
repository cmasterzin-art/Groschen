package com.azimulkabir.actua.data.transactions

import com.azimulkabir.actua.model.Transaction
import kotlin.math.abs

/**
 * An inclusive filter on a transaction's size in integer cents, ignoring direction, so "over 50.00" matches a
 * 50.00 expense and a 50.00 refund alike. Either end may be open.
 */
data class TransactionAmountFilter(val minCents: Long? = null, val maxCents: Long? = null) {
    val isActive: Boolean get() = minCents != null || maxCents != null

    fun matches(transaction: Transaction): Boolean = matches(transaction.amountCents)

    fun matches(amountCents: Long): Boolean {
        val size = abs(amountCents)
        return (minCents == null || size >= minCents) && (maxCents == null || size <= maxCents)
    }
}
