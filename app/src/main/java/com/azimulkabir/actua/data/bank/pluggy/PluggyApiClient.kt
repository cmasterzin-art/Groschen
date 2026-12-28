package com.azimulkabir.actua.data.bank.pluggy

import com.azimulkabir.actua.data.bank.institution.ConsentDates
import com.azimulkabir.actua.data.bank.pluggy.PluggyFeed.nonBlank
import com.azimulkabir.actua.data.bank.pluggy.PluggyFeed.optInstant
import com.azimulkabir.actua.data.diagnostics.DiagnosticsLog
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONException
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.time.Instant

/** Whether Pluggy could refresh one product (`accounts`, `transactions`…) on its last update. */
data class PluggyProductState(val name: String, val updated: Boolean, val warningCodes: List<String> = emptyList())

/** An item (one bank connection made in Meu Pluggy) and its sync status. */
data class PluggyItem(
    val id: String,
    val status: String,
    val connectorName: String?,
    val connectorId: Int? = null,
    val executionStatus: String? = null,
    /** When Pluggy last got data from the bank. */
    val lastUpdatedAt: Instant? = null,
    val nextAutoSyncAt: Instant? = null,
    val consentExpiresAt: Instant? = null,
    /** The products of a partial update; empty when Pluggy sends no detail. */
    val products: List<PluggyProductState> = emptyList(),
    /** The bank sent an end date so far away that it stands for "no end". */
    val openEndedConsent: Boolean = false,
) {
    /**
     * The user has to act in Meu Pluggy. Once a consent ends Pluggy answers lists as empty, so this is
     * checked before any list is believed (OUTDATED only needs a retry).
     */
    fun needsRenewal(now: Instant = Instant.now()): Boolean = status in RENEWAL_STATUSES || executionStatus in RENEWAL_EXECUTIONS ||
        (consentExpiresAt != null && consentExpiresAt <= now)

    val staleProducts: List<String> get() = products.filterNot { it.updated }.map { it.name }

    private companion object {
        val RENEWAL_STATUSES = setOf("LOGIN_ERROR", "WAITING_USER_INPUT", "WAITING_USER_ACTION")
        val RENEWAL_EXECUTIONS = setOf("USER_AUTHORIZATION_EXPIRED", "USER_AUTHORIZATION_REVOKED", "USER_AUTHORIZATION_NOT_GRANTED")
    }
}

/** Pluggy refused the Client ID or Client Secret. */
class PluggyCredentialsRejected : Exception("Pluggy rejected the Client ID or Client Secret")

/** Pluggy answered with an HTTP error; not an [IOException], so it is never mistaken for a lost connection. */
class PluggyHttpException(val status: Int) : Exception("Pluggy answered HTTP $status")

/**
 * Talks to Pluggy's API from the device, with the person's own Meu Pluggy credentials. Endpoints
 * follow Pluggy's official SDK (pluggy-sdk 0.98). The API key lives only in memory.
 */
class PluggyApiClient(
    private val clientId: String,
    private val clientSecret: String,
    http: OkHttpClient = OkHttpClient(),
    private val baseUrl: HttpUrl = "https://api.pluggy.ai/".toHttpUrl(),
    /** Waits between attempts; tests pass a recorder. */
    private val sleep: (Long) -> Unit = Thread::sleep,
) {
    // Never forward a grant or an API key on a redirect and never disk-cache financial payloads.
    private val transport = http.newBuilder()
        .followRedirects(false).followSslRedirects(false).cache(null).build()
    private var apiKey: String? = null

    /** Local snapshot cache identity; never serialize/log an application ID, Item ID, secret or API key. */
    internal fun productScope(itemId: String, accountId: String): String {
        val parts = listOf(PluggyProfileIds.applicationTag(clientId), itemId.lowercase(java.util.Locale.ROOT), accountId)
        val key = parts.joinToString("") { "${it.length}:$it" }.toByteArray(Charsets.UTF_8)
        return java.security.MessageDigest.getInstance("SHA-256").digest(key).joinToString("") { "%02x".format(java.util.Locale.ROOT, it) }
    }

    fun accounts(itemId: String): List<JSONObject> =
        pages(listOf("accounts"), mapOf("itemId" to itemId), omitFirstPage = true)

    fun account(accountId: String): JSONObject = get(listOf("accounts", accountId))

    /** Every transaction of [accountId] from [from] (`YYYY-MM-DD`), following the cursor to the end. */
    fun transactions(accountId: String, from: String): List<JSONObject> = buildList {
        val seen = HashSet<String>()
        var after: String? = null
        do {
            val query = buildMap {
                put("accountId", accountId)
                put("dateFrom", from)
                after?.let { put("after", it) }
            }
            val page = get(listOf("v2", "transactions"), query)
            addAll(page.results().checkedScope("accountId", accountId))
            after = if (page.isNull("next")) null else {
                // Follow only the cursor, preserving our original account, date and endpoint.
                val next = (page.opt("next") as? String)?.let(baseUrl::resolve) ?: invalidResponse()
                if (next.scheme != baseUrl.scheme || next.host != baseUrl.host || next.port != baseUrl.port) invalidResponse()
                val cursor = next.queryParameterValues("after").singleOrNull()?.takeIf(String::isNotBlank) ?: invalidResponse()
                if (!seen.add(cursor) || seen.size >= MAX_PAGES) invalidResponse()
                cursor
            }
        } while (after != null)
    }

    /** The item's investments (Mercado Pago's cofrinhos among them), every page. */
    fun investments(itemId: String): List<JSONObject> = pages(listOf("investments"), mapOf("itemId" to itemId))

    fun investment(investmentId: String): JSONObject = get(listOf("investments", investmentId))

    /** Every movement of [investmentId] (BUY, SELL, TAX, TRANSFER), every page. */
    fun investmentTransactions(investmentId: String): List<JSONObject> =
        pages(listOf("investments", investmentId, "transactions")).checkedScope("investmentId", investmentId)

    /** The bills of a credit card, every page. Open bills are not listed until the bank closes them. */
    fun bills(accountId: String): List<JSONObject> = pages(listOf("bills"), mapOf("accountId" to accountId)).checkedScope("accountId", accountId)

    /** The item's loans (Mercado Crédito among them, when the bank shares them), every page. */
    fun loans(itemId: String): List<JSONObject> = pages(listOf("loans"), mapOf("itemId" to itemId)).checkedScope("itemId", itemId)

    /** The consents behind the item, every page. */
    fun consents(itemId: String): List<JSONObject> = pages(listOf("consents"), mapOf("itemId" to itemId)).checkedScope("itemId", itemId)

    /**
     * The balance read from the bank right now (Open Finance connectors only). It counts toward the
     * bank's monthly limit of balance reads, so it is only called when the user asks for it.
     */
    fun liveBalance(accountId: String): JSONObject = get(listOf("accounts", accountId, "balance"))

    /** A filtered collection can omit its parent ID, but must never override that filter. */
    private fun List<JSONObject>.checkedScope(field: String, expected: String): List<JSONObject> = also { rows ->
        if (rows.any { row -> !row.isNull(field) && (row.opt(field) as? String)?.equals(expected, ignoreCase = field == "itemId") != true }) {
            invalidResponse()
        }
    }

    /** Keep the initially announced boundary; a truncated or changing listing is not a complete snapshot. */
    private fun pages(
        segments: List<String>, query: Map<String, String> = emptyMap(), omitFirstPage: Boolean = false,
    ): List<JSONObject> = buildList {
        var page = 1
        var lastPage = 1
        do {
            val parameters = if (omitFirstPage && page == 1) query else query + ("page" to page.toString())
            val answer = get(segments, parameters)
            if (answer.has("page") && answer.optInt("page", -1) != page) invalidResponse()
            // Some connectors only include totalPages on their first page.
            if (answer.has("totalPages")) {
                val total = answer.optInt("totalPages", -1)
                if (total !in 0..MAX_PAGES || (page > 1 && total != lastPage)) invalidResponse()
                lastPage = total
            }
            val rows = answer.results()
            // A single empty collection is valid (some connectors report one page).
            // If multiple pages were advertised, an empty page, including the last, is not a complete list.
            if ((lastPage == 0 && rows.isNotEmpty()) || (lastPage > 1 && rows.isEmpty())) invalidResponse()
            addAll(rows)
            page++
        } while (page <= lastPage)
    }

    fun item(itemId: String): PluggyItem {
        val item = get(listOf("items", itemId))
        val connector = item.optJSONObject("connector")
        val detail = item.optJSONObject("statusDetail")
        return PluggyItem(
            id = item.optString("id", itemId),
            status = item.optString("status"),
            connectorName = connector?.nonBlank("name"),
            connectorId = connector?.optInt("id", 0)?.takeIf { it > 0 },
            executionStatus = item.nonBlank("executionStatus"),
            lastUpdatedAt = item.optInstant("lastUpdatedAt"),
            nextAutoSyncAt = item.optInstant("nextAutoSyncAt"),
            consentExpiresAt = item.optInstant("consentExpiresAt")?.takeIf(ConsentDates::isReal),
            openEndedConsent = item.optInstant("consentExpiresAt")?.let { !ConsentDates.isReal(it) } ?: false,
            products = detail?.keys()?.asSequence()?.mapNotNull { name ->
                detail.optJSONObject(name)?.let { state ->
                    PluggyProductState(name, state.optBoolean("isUpdated", true),
                        state.optJSONArray("warnings").objects().mapNotNull { it.nonBlank("code") })
                }
            }?.toList().orEmpty(),
        )
    }

    private fun get(segments: List<String>, query: Map<String, String> = emptyMap()): JSONObject {
        val url = baseUrl.newBuilder().apply {
            segments.forEach { addPathSegment(it) }
            query.forEach { (key, value) -> addQueryParameter(key, value) }
        }.build()
        val path = "/" + segments.first()
        var status = call(Request.Builder().url(url).header("X-API-KEY", key()).get().build(), path)
        if (status.first == 401) {
            // The key expired between calls: mint a new one and try once more.
            apiKey = null
            status = call(Request.Builder().url(url).header("X-API-KEY", key()).get().build(), path)
        }
        if (status.first !in 200..299) throw PluggyHttpException(status.first)
        return readObject(status.second)
    }

    private fun key(): String = apiKey ?: authenticate().also { apiKey = it }

    private fun authenticate(): String {
        val body = JSONObject().put("clientId", clientId).put("clientSecret", clientSecret).put("nonExpiring", false)
        val request = Request.Builder()
            .url(baseUrl.newBuilder().addPathSegment("auth").build())
            .post(body.toString().toRequestBody(JSON))
            .build()
        val (status, text) = call(request, "/auth")
        if (status == 400 || status == 401 || status == 403) throw PluggyCredentialsRejected()
        if (status !in 200..299) throw PluggyHttpException(status)
        // Reject invalid header values here, before an HTTP validation error could reveal their text.
        return (readObject(text).opt("apiKey") as? String)
            ?.takeIf { it.isNotEmpty() && it.all { character -> character.code in 33..126 } } ?: invalidResponse()
    }

    /**
     * [once], again when Pluggy is limiting requests (429), failing (5xx) or unreachable, waiting longer
     * each time. A 429 says how long to wait; past [MAX_WAIT_MILLIS] the error is reported instead.
     * Every call made here only reads, so repeating it is safe.
     */
    private fun call(request: Request, pathShape: String): Pair<Int, String> {
        var attempt = 1
        while (true) {
            val wait = BACKOFF_MILLIS * (1L shl (attempt - 1))
            val answer = try {
                once(request, pathShape)
            } catch (error: IOException) {
                if (attempt >= MAX_ATTEMPTS || error is java.io.InterruptedIOException && Thread.currentThread().isInterrupted) throw error
                null
            }
            if (answer != null) {
                val retry = answer.status == 429 || answer.status >= 500
                val seconds = answer.retryAfterSeconds?.takeIf { answer.status == 429 && it >= 0 } ?: 0L
                if (!retry || attempt >= MAX_ATTEMPTS || seconds > MAX_WAIT_MILLIS / 1_000L) return answer.status to answer.body
                sleep(maxOf(wait, seconds * 1_000L))
            } else sleep(wait)
            attempt++
        }
    }

    private class Answer(val status: Int, val body: String, val retryAfterSeconds: Long?)

    /** Diagnostics get the method, the path's first segment, the status and the timing only. */
    private fun once(request: Request, pathShape: String): Answer {
        val started = System.nanoTime()
        fun elapsed() = (System.nanoTime() - started) / 1_000_000
        try {
            transport.newCall(request).execute().use { response ->
                DiagnosticsLog.http(request.method, pathShape, response.code, elapsed())
                val wait = (response.header("RateLimit-Reset") ?: response.header("Retry-After"))?.trim()?.toLongOrNull()
                return Answer(response.code, if (response.isSuccessful) response.body?.string().orEmpty() else "", wait)
            }
        } catch (error: IOException) {
            DiagnosticsLog.http(request.method, pathShape, null, elapsed(), error)
            throw error
        }
    }

    // Some JSON parsers include raw data in syntax errors. Upstream callers get only this fixed error.
    private fun invalidResponse(): Nothing = throw JSONException("Invalid response from Pluggy")

    private fun readObject(body: String): JSONObject = try { JSONObject(body) } catch (_: JSONException) { invalidResponse() }

    private fun JSONObject.results(): List<JSONObject> {
        val items = optJSONArray("results") ?: invalidResponse()
        return (0 until items.length()).map { items.optJSONObject(it) ?: invalidResponse() }
    }

    private fun JSONArray?.objects(): List<JSONObject> =
        if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

    private companion object {
        val JSON = "application/json".toMediaType()

        /** A guard against a server that never stops paging. */
        const val MAX_PAGES = 100

        const val MAX_ATTEMPTS = 3
        const val BACKOFF_MILLIS = 1_000L
        const val MAX_WAIT_MILLIS = 30_000L
    }
}
