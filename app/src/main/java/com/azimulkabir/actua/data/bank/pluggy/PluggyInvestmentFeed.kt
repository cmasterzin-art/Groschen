package com.azimulkabir.actua.data.bank.pluggy

import com.azimulkabir.actua.data.bank.institution.centsOf
import com.azimulkabir.actua.data.bank.pluggy.PluggyFeed.nonBlank
import com.azimulkabir.actua.data.bank.pluggy.PluggyFeed.optInstant
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import kotlin.math.abs

/**
 * Groschen only: a Pluggy investment (a Mercado Pago "cofrinho", a CDB, a fund) as a linked
 * account. Actual's server has no such feed, so the account id carries [INVESTMENT_PREFIX] and
 * the answer has the shape of [PluggyFeed.transactionsResponse] for the same pipeline.
 */
internal object PluggyInvestmentFeed {
    const val INVESTMENT_PREFIX = "investment:"

    /** Pluggy keeps a fully withdrawn investment listed; it is not offered for linking. */
    fun isActive(investment: JSONObject): Boolean = investment.optString("status") != "TOTAL_WITHDRAWAL"

    /** The investment in the shape `/pluggyai/accounts` lists, with its current value as balance. */
    fun asAccount(investment: JSONObject): JSONObject = JSONObject()
        .put("id", INVESTMENT_PREFIX + investment.optString("id"))
        .put("name", investment.nonBlank("name") ?: investment.optString("id"))
        .put("type", "INVESTMENT")
        .apply { centsOf(investment.opt("balance"))?.let { put("balance", it / 100.0) } }
        .put("currencyCode", investment.opt("currencyCode"))
        .put("itemId", investment.opt("itemId"))

    /**
     * Money moved into the investment (`movementType` CREDIT) is positive and money taken out
     * (DEBIT) negative. Yield is not a movement: the balance carries it. [startDate] is `YYYY-MM-DD`.
     */
    fun transactionsResponse(investment: JSONObject, movements: List<JSONObject>, startDate: String): JSONObject {
        val start = LocalDate.parse(startDate)
        val balance = centsOf(investment.opt("balance"))
        val balances = JSONArray().apply {
            if (balance != null) put(JSONObject()
                .put("balanceAmount", JSONObject().put("amount", balance).put("currency", investment.opt("currencyCode")))
                .put("balanceType", "expected"))
        }
        val rows = movements.mapNotNull { movement ->
            val date = movement.optInstant("date") ?: return@mapNotNull null
            if (PluggyFeed.utcDay(date) < start) return@mapNotNull null
            val id = movement.nonBlank("id") ?: return@mapNotNull null
            val raw = centsOf(movement.opt("amount"))?.takeUnless { it == Long.MIN_VALUE } ?: return@mapNotNull null
            // Pluggy defines missing direction as BUY=CREDIT, all other documented types=DEBIT.
            val direction = movement.nonBlank("movementType") ?: when (movement.nonBlank("type")) {
                "BUY" -> "CREDIT"
                "SELL", "TAX", "TRANSFER", "INTEREST", "AMORTIZATION" -> "DEBIT"
                else -> return@mapNotNull null
            }
            val signed = when (direction) {
                "CREDIT" -> abs(raw)
                "DEBIT" -> -abs(raw)
                else -> return@mapNotNull null
            }
            JSONObject()
                .put("booked", movement.optString("status") != "PENDING")
                .put("date", PluggyFeed.utcDay(date).toString())
                .put("payeeName", movement.nonBlank("description") ?: payeeFor(movement.optString("type")))
                .put("transactionAmount", JSONObject().put("amount", signed / 100.0).put("currency", investment.opt("currencyCode")))
                .put("transactionId", id)
                .put("type", movement.opt("type"))
                .put("movementType", direction)
                .put("sortOrder", date.toEpochMilli())
        }.sortedByDescending { it.getLong("sortOrder") }
        val transactions = JSONObject()
            .put("all", JSONArray(rows))
            .put("booked", JSONArray(rows.filter { it.getBoolean("booked") }))
            .put("pending", JSONArray(rows.filterNot { it.getBoolean("booked") }))
        return JSONObject().put("status", "ok").put(
            "data",
            JSONObject().put("balances", balances).apply { balance?.let { put("startingBalance", it) } }.put("transactions", transactions),
        )
    }

    private fun payeeFor(type: String): String = when (type) {
        "BUY" -> "Aplicação"
        "SELL" -> "Resgate"
        "TAX" -> "Imposto"
        else -> "Movimentação"
    }
}
