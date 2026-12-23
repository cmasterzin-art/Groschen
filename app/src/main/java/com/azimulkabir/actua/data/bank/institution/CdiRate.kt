package com.azimulkabir.actua.data.bank.institution

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.IOException
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** The CDI of one business day, in percent per day, as Banco Central publishes it. */
data class CdiRate(val day: LocalDate, val dailyPercent: BigDecimal)

/**
 * Banco Central's open data (SGS series 12, CDI per day). Called only when the user asks for a
 * projection; the request carries nothing about the user.
 */
class CdiClient(
    private val http: OkHttpClient = OkHttpClient(),
    private val url: HttpUrl = "https://api.bcb.gov.br/dados/serie/bcdata.sgs.12/dados/ultimos/1?formato=json".toHttpUrl(),
) {
    fun latest(): CdiRate = http.newCall(Request.Builder().url(url).get().build()).execute().use { response ->
        if (!response.isSuccessful) throw IOException("Banco Central answered HTTP ${response.code}")
        parse(response.body?.string().orEmpty()) ?: throw IOException("Unexpected answer from Banco Central")
    }

    companion object {
        /** `[{"data":"22/12/2026","valor":"0.050788"}]`; the last entry counts. */
        fun parse(text: String): CdiRate? = runCatching {
            val array = JSONArray(text)
            val last = array.getJSONObject(array.length() - 1)
            CdiRate(LocalDate.parse(last.getString("data"), DateTimeFormatter.ofPattern("dd/MM/yyyy")), BigDecimal(last.getString("valor")))
                .takeIf { it.dailyPercent.signum() >= 0 && it.dailyPercent < BigDecimal.ONE }
        }.getOrNull()
    }
}
