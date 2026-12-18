package com.azimulkabir.actua.data.bank.pluggy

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
        .put("balance", investment.optDouble("balance", 0.0).takeIf { it.isFinite() } ?: 0.0)
        .put("currencyCode", investment.opt("currencyCode"))
        .put("itemId", investment.opt("itemId"))

    /**
     * Money moved into the investment (`movementType` CREDIT) is positive and money taken out
     * (DEBIT) negative. Yield is not a movement: the balance carries it. [startDate] is `YYYY-MM-DD`.
     */
    fun transactionsResponse(investment: JSONObject, movements: List<JSONObject>, startDate: String): JSONObject {
        val start = LocalDate.parse(startDate)
        val balance = PluggyFeed.roundHalfUp((investment.optDouble("balance", 0.0).takeIf { it.isFinite() } ?: 0.0) * 100)
        val balances = JSONArray().put(
            JSONObject()
                .put("balanceAmount", JSONObject().put("amount", balance).put("currency", investment.opt("currencyCode")))
                .put("balanceType", "expected"),
        )
        val rows = movements.mapNotNull { movement ->
            val date = movement.optInstant("date") ?: return@mapNotNull null
            if (PluggyFeed.utcDay(date) < start) return@mapNotNull null
            val size = abs(movement.optDouble("amount", 0.0).takeIf { it.isFinite() } ?: 0.0)
            val cents = PluggyFeed.roundHalfUp(size * 100)
            val signed = if (movement.optString("movementType") == "DEBIT") -cents else cents
            JSONObject()
                .put("booked", true)
                .put("date", PluggyFeed.utcDay(date).toString())
                .put("payeeName", movement.nonBlank("description") ?: payeeFor(movement.optString("type")))
                .put("transactionAmount", JSONObject().put("amount", signed / 100.0).put("currency", investment.opt("currencyCode")))
                .put("transactionId", movement.opt("id"))
                .put("type", movement.opt("type"))
                .put("movementType", movement.opt("movementType"))
                .put("sortOrder", date.toEpochMilli())
        }.sortedByDescending { it.getLong("sortOrder") }
        val transactions = JSONObject()
            .put("all", JSONArray(rows))
            .put("booked", JSONArray(rows))
            .put("pending", JSONArray())
        return JSONObject().put("status", "ok").put(
            "data",
            JSONObject().put("balances", balances).put("startingBalance", balance).put("transactions", transactions),
        )
    }

    private fun payeeFor(type: String): String = when (type) {
        "BUY" -> "Aplicação"
        "SELL" -> "Resgate"
        "TAX" -> "Imposto"
        else -> "Movimentação"
    }
}
