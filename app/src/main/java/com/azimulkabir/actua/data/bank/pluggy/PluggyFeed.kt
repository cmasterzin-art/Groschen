package com.azimulkabir.actua.data.bank.pluggy

import com.azimulkabir.actua.data.bank.institution.BankBalance
import com.azimulkabir.actua.data.bank.institution.centsOf
import com.azimulkabir.actua.data.bank.institution.Institution
import com.azimulkabir.actua.data.bank.institution.InvestedRelation
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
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

    /** A card's balance in cents, negated as in Actual. */
    private fun cardTotalCents(account: JSONObject): Long? =
        centsOf(account.opt("balance"))?.takeUnless { it == Long.MIN_VALUE }?.let { -it }

    /**
     * A bank account's figures. `balance` is the available amount and
     * `bankData.automaticallyInvestedBalance` (Mercado Pago's "rendendo") may or may not repeat it;
     * [BankBalance.resolve] decides the total without adding money of unknown relation.
     */
    fun bankBalance(account: JSONObject, institution: Institution? = null, userChoice: InvestedRelation? = null): BankBalance? =
        centsOf(account.opt("balance"))?.let { reported ->
            BankBalance.resolve(reported, investedCents(account), institution, userChoice)
        }

    fun accountTotalCents(account: JSONObject, institution: Institution? = null, userChoice: InvestedRelation? = null): Long? =
        if (account.optString("type") == "CREDIT") cardTotalCents(account) else bankBalance(account, institution, userChoice)?.totalCents

    /**
     * The bank's "rendendo" figure (`bankData.automaticallyInvestedBalance`) in cents, as the bank
     * reports it; null for cards and when Pluggy sends none.
     */
    fun investedCents(account: JSONObject): Long? {
        if (account.optString("type") == "CREDIT") return null
        val bankData = account.optJSONObject("bankData") ?: return null
        if (!bankData.has("automaticallyInvestedBalance") || bankData.isNull("automaticallyInvestedBalance")) return null
        return centsOf(bankData.opt("automaticallyInvestedBalance"))
    }

    /** [startDate] is `YYYY-MM-DD`; rows dated (UTC) before it are left out, as Actual does. */
    fun transactionsResponse(
        account: JSONObject,
        transactions: List<JSONObject>,
        startDate: String,
        totalCents: Long? = accountTotalCents(account),
    ): JSONObject {
        val credit = account.optString("type") == "CREDIT"
        val updatedAt = account.optInstant("updatedAt")
            ?: return JSONObject().put("status", "ok").put("data", JSONObject().put("error", "Pluggy account has no update date"))
        // Actual ignores the start date for the sandbox account, whose dates never move.
        val sandbox = account.optString("owner") == SANDBOX_OWNER
        val start = LocalDate.parse(startDate)

        val startingBalance = totalCents
        val balances = JSONArray().apply {
            if (startingBalance != null) put(JSONObject()
                .put("balanceAmount", JSONObject().put("amount", startingBalance).put("currency", account.opt("currencyCode")))
                .put("balanceType", "expected")
                .put("referenceDate", utcDay(updatedAt).toString()))
        }

        val rows = transactions.mapNotNull { trans ->
            val date = trans.optInstant("date") ?: return@mapNotNull null
            if (utcDay(date) < start && !sandbox) return@mapNotNull null
            // A missing amount is not a zero, and raw foreign currency is not account currency.
            // Reject the whole account response so the cursor/date can be retried without losing rows.
            val converted = !trans.isNull("amountInAccountCurrency")
            val rowCurrency = trans.nonBlank("currencyCode")
            val accountCurrency = account.nonBlank("currencyCode")
            if (!converted && rowCurrency != null && accountCurrency != null && !rowCurrency.equals(accountCurrency, ignoreCase = true)) {
                throw org.json.JSONException("Missing Pluggy account-currency amount")
            }
            val key = if (converted) "amountInAccountCurrency" else "amount"
            val amount = trans.optDouble(key).takeIf { it.isFinite() && centsOf(trans.opt(key)) != null }
                ?: throw org.json.JSONException("Invalid Pluggy transaction amount")
            // Preserve Actual's existing card sign and rounding for supported amounts.
            val value = roundHalfUp((if (credit) -amount else amount) * 100) / 100.0
            val flattened = flatten(trans).apply { remove("amount") }
            flattened
                .put("booked", trans.optString("status") != "PENDING")
                .put("date", utcDay(correctedDate(trans, date)).toString())
                .put("payeeName", payeeName(trans))
                .put("notes", trans.nonBlank("descriptionRaw") ?: trans.opt("description").takeUnless { it == JSONObject.NULL })
                .put("transactionAmount", JSONObject().put("amount", value).put("currency", if (converted) accountCurrency ?: rowCurrency else rowCurrency))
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
            JSONObject().put("balances", balances).apply { startingBalance?.let { put("startingBalance", it) } }.put("transactions", transactionsJson),
        )
    }

    /**
     * An installment is dated in its own month: purchase date plus (installment − 1) months, day clamped.
     * Without a purchase date Actual shifts `date` itself, but on Open Finance Pluggy already dates the
     * second and later installments on their bill, so shifting again would push them months ahead. Then
     * the bill month the bank reports decides, and without one `date` stays as sent.
     */
    private fun correctedDate(trans: JSONObject, date: Instant): Instant {
        val metadata = trans.optJSONObject("creditCardMetadata") ?: return date
        if (!metadata.has("installmentNumber") || metadata.isNull("installmentNumber")) return date
        val number = metadata.optInt("installmentNumber")
        // plusMonths keeps the day when it exists and clamps it to the month's last day otherwise.
        fun shifted(base: Instant) = base.atOffset(ZoneOffset.UTC).plusMonths((number - 1).toLong()).toInstant()
        metadata.optInstant("purchaseDate")?.let { return shifted(it) }
        val openFinance = trans.nonBlank("providerId") != null ||
            listOf("billId", "billPostDate", "billForecastDate", "paymentType").any { metadata.nonBlank(it) != null }
        if (!openFinance || number < 2) return shifted(date)
        val billed = metadata.optInstant("billPostDate")
            ?: metadata.nonBlank("billForecastDate")?.take(7)?.let { runCatching { LocalDate.parse("$it-15").atStartOfDay(ZoneOffset.UTC).toInstant() }.getOrNull() }
            ?: return date
        fun distance(instant: Instant) = kotlin.math.abs(ChronoUnit.DAYS.between(instant, billed))
        return if (distance(shifted(date)) < distance(date)) shifted(date) else date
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
    fun flatten(source: JSONObject, prefix: String = "", into: JSONObject = JSONObject()): JSONObject {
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
