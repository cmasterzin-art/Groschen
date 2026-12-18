package com.azimulkabir.actua.data.bank

import android.content.Context

/** What the bank last reported as automatically invested ("rendendo") for an account, and on which day. */
data class InvestedBalance(val cents: Long, val day: Int)

/**
 * Groschen only: keeps Pluggy's `automaticallyInvestedBalance` on this device, per budget and
 * account, so the Cofrinhos screen can show it. Never synced, backed up or logged.
 */
class InvestedBalanceStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun record(budgetId: String, values: Map<String, Long>, day: Int) {
        if (values.isEmpty()) return
        preferences.edit().apply { values.forEach { (accountId, cents) -> putString(key(budgetId, accountId), "$cents:$day") } }.apply()
    }

    fun read(budgetId: String): Map<String, InvestedBalance> {
        val prefix = "$budgetId|"
        return preferences.all.mapNotNull { (key, value) ->
            if (!key.startsWith(prefix)) return@mapNotNull null
            val (cents, day) = (value as? String)?.split(':')?.takeIf { it.size == 2 } ?: return@mapNotNull null
            val parsed = InvestedBalance(cents.toLongOrNull() ?: return@mapNotNull null, day.toIntOrNull() ?: return@mapNotNull null)
            key.removePrefix(prefix) to parsed
        }.toMap()
    }

    private fun key(budgetId: String, accountId: String) = "$budgetId|$accountId"

    companion object {
        const val FILE = "groschen_invested_balance"
    }
}
