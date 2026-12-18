package com.azimulkabir.actua.data.bank.pluggy

import com.azimulkabir.actua.data.diagnostics.DiagnosticsLog
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/** An item (one bank connection made in Meu Pluggy) and its sync status. */
data class PluggyItem(val id: String, val status: String, val connectorName: String?)

/** Pluggy refused the Client ID or Client Secret. */
class PluggyCredentialsRejected : Exception("Pluggy rejected the Client ID or Client Secret")

/** Any other unsuccessful Pluggy answer. */
/** Pluggy answered with an HTTP error; not an [IOException], so it is never mistaken for a lost connection. */
class PluggyHttpException(val status: Int) : Exception("Pluggy answered HTTP $status")

/**
 * Talks to Pluggy's API from the device, with the person's own Meu Pluggy credentials. Endpoints
 * follow Pluggy's official SDK (pluggy-sdk 0.98). The API key lives only in memory.
 */
class PluggyApiClient(
    private val clientId: String,
    private val clientSecret: String,
    private val http: OkHttpClient = OkHttpClient(),
    private val baseUrl: HttpUrl = "https://api.pluggy.ai/".toHttpUrl(),
) {
    private var apiKey: String? = null

    fun accounts(itemId: String): List<JSONObject> =
        get(listOf("accounts"), mapOf("itemId" to itemId)).optJSONArray("results").objects()

    fun account(accountId: String): JSONObject = get(listOf("accounts", accountId))

    /** Every transaction of [accountId] from [from] (`YYYY-MM-DD`), following the cursor to the end. */
    fun transactions(accountId: String, from: String): List<JSONObject> = buildList {
        var after: String? = null
        do {
            val query = buildMap {
                put("accountId", accountId)
                put("dateFrom", from)
                after?.let { put("after", it) }
            }
            val page = get(listOf("v2", "transactions"), query)
            addAll(page.optJSONArray("results").objects())
            after = page.optString("next").takeIf { page.has("next") && !page.isNull("next") }
                ?.let { next -> baseUrl.resolve(next)?.queryParameter("after") }
        } while (after != null)
    }

    /** The item's investments (Mercado Pago's cofrinhos among them), every page. */
    fun investments(itemId: String): List<JSONObject> = pages(listOf("investments"), mapOf("itemId" to itemId))

    fun investment(investmentId: String): JSONObject = get(listOf("investments", investmentId))

    /** Every movement of [investmentId] (BUY, SELL, TAX, TRANSFER), every page. */
    fun investmentTransactions(investmentId: String): List<JSONObject> =
        pages(listOf("investments", investmentId, "transactions"))

    /** Pluggy's page-numbered lists: `page` from 1 up to `totalPages`. */
    private fun pages(segments: List<String>, query: Map<String, String> = emptyMap()): List<JSONObject> = buildList {
        var page = 1
        do {
            val answer = get(segments, query + ("page" to page.toString()))
            addAll(answer.optJSONArray("results").objects())
            val total = answer.optInt("totalPages", 1)
            page++
        } while (page <= total && page <= MAX_PAGES)
    }

    fun item(itemId: String): PluggyItem {
        val item = get(listOf("items", itemId))
        return PluggyItem(
            id = item.optString("id", itemId),
            status = item.optString("status"),
            connectorName = item.optJSONObject("connector")?.optString("name")?.takeIf(String::isNotBlank),
        )
    }

    private fun get(segments: List<String>, query: Map<String, String> = emptyMap()): JSONObject {
        val url = baseUrl.newBuilder().apply {
            segments.forEach { addPathSegment(it) }
            query.forEach { (key, value) -> addQueryParameter(key, value) }
        }.build()
        val path = "/" + segments.first()
        var status = call(Request.Builder().url(url).header("X-API-KEY", key()).get().build(), path)
        if (status.first == 401 || status.first == 403) {
            // The key expired between calls: mint a new one and try once more.
            apiKey = null
            status = call(Request.Builder().url(url).header("X-API-KEY", key()).get().build(), path)
        }
        if (status.first !in 200..299) throw PluggyHttpException(status.first)
        return JSONObject(status.second)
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
        return JSONObject(text).optString("apiKey").takeIf(String::isNotBlank) ?: throw PluggyHttpException(status)
    }

    /** Diagnostics get the method, the path's first segment, the status and the timing only. */
    private fun call(request: Request, pathShape: String): Pair<Int, String> {
        val started = System.nanoTime()
        fun elapsed() = (System.nanoTime() - started) / 1_000_000
        try {
            http.newCall(request).execute().use { response ->
                DiagnosticsLog.http(request.method, pathShape, response.code, elapsed())
                return response.code to (response.body?.string().orEmpty())
            }
        } catch (error: IOException) {
            DiagnosticsLog.http(request.method, pathShape, null, elapsed(), error)
            throw error
        }
    }

    private fun JSONArray?.objects(): List<JSONObject> =
        if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

    private companion object {
        val JSON = "application/json".toMediaType()

        /** A guard against a server that never stops paging. */
        const val MAX_PAGES = 100
    }
}
