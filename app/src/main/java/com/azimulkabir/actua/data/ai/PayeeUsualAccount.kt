package com.azimulkabir.actua.data.ai

/** The account a payee is usually paid from, judged from its recent transactions. */
internal object PayeeUsualAccount {
    /** How many of the payee's latest transactions are counted. */
    const val RECENT_TRANSACTIONS = 50

    /** The account id used strictly more often than any other in [recentAccountIds], or null on a tie or no history. */
    fun pick(recentAccountIds: List<String>): String? {
        val counts = recentAccountIds.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }
        val top = counts.firstOrNull() ?: return null
        return top.key.takeIf { counts.getOrNull(1)?.value != top.value }
    }
}
