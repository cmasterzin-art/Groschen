package com.azimulkabir.actua.data.bank

/**
 * One bank sync at a time in this process. The daily worker and the app each open their own
 * repository; two downloads checking `financial_id` at once would both import the same rows.
 */
object BankSyncLock {
    private val lock = Any()

    fun <T> withLock(block: () -> T): T = synchronized(lock, block)
}
