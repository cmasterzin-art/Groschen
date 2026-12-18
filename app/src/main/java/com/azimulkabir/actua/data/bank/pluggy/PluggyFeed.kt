package com.azimulkabir.actua.data.bank.pluggy

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset
import kotlin.math.floor

/**
 * Builds, on the device, the answer Actual's server gives for `/pluggyai/accounts` and
 * `/pluggyai/transactions`, so the existing readers and bank-sync pipeline take it unchanged.
 *
 * Adapted from actualbudget/actual (MIT, Copyright James Long),
 * packages/sync-server/src/app-pluggyai/app-pluggyai.ts.
 */
internal object PluggyFeed {
    private const val SANDBOX_OWNER = "John Doe"

    fun accountsResponse(accounts: List<JSONObject>): JSONObject =
        JSONObject().put("status", "ok").put("data", JSONObject().put("accounts", JSONArray(accounts)))

    /**
     * The account's balance in cents. A bank account also counts the money its bank invests
     * automatically (`bankData.automaticallyInvestedBalance`, Mercado Pago's "rendendo"), which
     * Pluggy leaves out of `balance`; Actual's server uses `balance` alone. A card is negated.
     */
    fun accountTotalCents(account: JSONObject): Long {
        val balance = account.optDouble("balance", 0.0).takeIf { it.isFinite() } ?: 0.0
        if (account.optString("type") == "CREDIT") return -roundHalfUp(balance * 100)
        val invested = account.optJSONObject("bankData")?.optDouble("automaticallyInvestedBalance", 0.0)
            ?.takeIf { it.isFinite() } ?: 0.0
        return roundHalfUp((balance + invested) * 100)
    }

    /**
     * The bank's "rendendo" figure (`bankData.automaticallyInvestedBalance`) in cents, already part of
     * [accountTotalCents]; null for cards and when Pluggy sends none.
     */
    fun investedCents(account: JSONObject): Long? {
        if (account.optString("type") == "CREDIT") return null
        val bankData = account.optJSONObject("bankData") ?: return null
        if (!bankData.has("automaticallyInvestedBalance") || bankData.isNull("automaticallyInvestedBalance")) return null
        val invested = bankData.optDouble("automaticallyInvestedBalance").takeIf { it.isFinite() } ?: return null
        return roundHalfUp(invested * 100)
    }

    /** [startDate] is `YYYY-MM-DD`; rows dated (UTC) before it are left out, as Actual does. */
    fun transactionsResponse(account: JSONObject, transactions: List<JSONObject>, startDate: String): JSONObject {
        val credit = account.optString("type") == "CREDIT"
        val updatedAt = account.optInstant("updatedAt")
            ?: return JSONObject().put("status", "ok").put("data", JSONObject().put("error", "Pluggy account has no update date"))
        // Actual ignores the start date for the sandbox account, whose dates never move.
        val sandbox = account.optString("owner") == SANDBOX_OWNER
        val start = LocalDate.parse(startDate)

        val startingBalance = accountTotalCents(account)
        val balances = JSONArray().put(
            JSONObject()
                .put("balanceAmount", JSONObject().put("amount", startingBalance).put("currency", account.opt("currencyCode")))
                .put("balanceType", "expected")
                .put("referenceDate", utcDay(updatedAt).toString()),
        )

        val rows = transactions.mapNotNull { trans ->
            val date = trans.optInstant("date") ?: return@mapNotNull null
            if (utcDay(date) < start && !sandbox) return@mapNotNull null
            var amount = trans.optDouble("amount", 0.0)
            var inAccountCurrency = if (trans.has("amountInAccountCurrency") && !trans.isNull("amountInAccountCurrency"))
                trans.optDouble("amountInAccountCurrency") else null
            if (credit) {
                if (inAccountCurrency != null && inAccountCurrency != 0.0) inAccountCurrency = -inAccountCurrency
                amount = -amount
            }
            val value = roundHalfUp((inAccountCurrency ?: amount) * 100) / 100.0
            val flattened = flatten(trans).apply { remove("amount") }
            flattened
                .put("booked", trans.optString("status") != "PENDING")
                .put("date", utcDay(correctedDate(trans, date)).toString())
                .put("payeeName", payeeName(trans))
                .put("notes", trans.nonBlank("descriptionRaw") ?: trans.opt("description").takeUnless { it == JSONObject.NULL })
                .put("transactionAmount", JSONObject().put("amount", value).put("currency", trans.opt("currencyCode")))
                .put("transactionId", trans.opt("id"))
                .put("sortOrder", date.toEpochMilli())
                .put("originalDate", utcDay(date).toString())
        }.sortedByDescending { it.getLong("sortOrder") }

        val transactionsJson = JSONObject()
            .put("all", JSONArray(rows))
            .put("booked", JSONArray(rows.filter { it.getBoolean("booked") }))
            .put("pending", JSONArray(rows.filterNot { it.getBoolean("booked") }))
        return JSONObject().put("status", "ok").put(
            "data",
            JSONObject().put("balances", balances).put("startingBalance", startingBalance).put("transactions", transactionsJson),
        )
    }

    /** An installment is dated in its own month: purchase date plus (installment − 1) months, day clamped. */
    private fun correctedDate(trans: JSONObject, date: Instant): Instant {
        val metadata = trans.optJSONObject("creditCardMetadata") ?: return date
        if (!metadata.has("installmentNumber") || metadata.isNull("installmentNumber")) return date
        val number = metadata.optInt("installmentNumber")
        val base = metadata.optInstant("purchaseDate") ?: date
        // plusMonths keeps the day when it exists and clamps it to the month's last day otherwise.
        val shifted = base.atOffset(ZoneOffset.UTC).plusMonths((number - 1).toLong())
        return shifted.toInstant()
    }

    private fun payeeName(trans: JSONObject): String {
        trans.optJSONObject("merchant")?.let { merchant ->
            (merchant.nonBlank("name") ?: merchant.nonBlank("businessName"))?.let { return it }
        }
        val payment = trans.optJSONObject("paymentData") ?: return ""
        val type = trans.optString("type")
        val party = when (type) {
            "DEBIT" -> payment.optJSONObject("receiver")
            "CREDIT" -> payment.optJSONObject("payer")
            else -> null
        } ?: return ""
        return party.nonBlank("name") ?: party.optJSONObject("documentNumber")?.nonBlank("value") ?: ""
    }

    /** Actual's `flattenObject`: nested objects become `a.b` keys, nulls are dropped, arrays stay. */
    private fun flatten(source: JSONObject, prefix: String = "", into: JSONObject = JSONObject()): JSONObject {
        for (key in source.keys()) {
            val value = source.opt(key)
            val name = if (prefix.isEmpty()) key else "$prefix.$key"
            when {
                value == null || value == JSONObject.NULL -> Unit
                value is JSONObject -> flatten(value, name, into)
                else -> into.put(name, value)
            }
        }
        return into
    }

    internal fun roundHalfUp(value: Double): Long = floor(value + 0.5).toLong()

    internal fun utcDay(instant: Instant): LocalDate = instant.atOffset(ZoneOffset.UTC).toLocalDate()

    internal fun JSONObject.nonBlank(key: String): String? =
        if (has(key) && !isNull(key)) optString(key).takeIf(String::isNotEmpty) else null

    internal fun JSONObject.optInstant(key: String): Instant? {
        val text = nonBlank(key) ?: return null
        return runCatching { Instant.parse(text) }
            .recoverCatching { OffsetDateTime.parse(text).toInstant() }
            .recoverCatching { LocalDate.parse(text.take(10)).atStartOfDay(ZoneOffset.UTC).toInstant() }
            .getOrNull()
    }
}
