package com.azimulkabir.actua.data.forecast

import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** The forecast's rows in Actual's `preferences` table, which Actual ignores. They follow the budget's sync and backup. */
object ForecastPreferences {
    /** Safety margin, in cents. */
    const val MARGIN = "groschen-forecast-margin"

    /** Commitment key → [transaction] or [NONE]. */
    const val LINK_PREFIX = "groschen-forecast-link-"

    /** Commitment key → [ForecastOverride]. */
    const val OVERRIDE_PREFIX = "groschen-forecast-override-"

    /** The user said no transaction pays it, so none is linked by itself again. */
    const val NONE = "none"
    private const val TRANSACTION = "tx:"

    fun transaction(id: String): String = TRANSACTION + id
    fun transactionId(link: String?): String? = link?.takeIf { it.startsWith(TRANSACTION) }?.removePrefix(TRANSACTION)
    fun margin(value: String?): Long = value?.toLongOrNull()?.coerceAtLeast(0) ?: 0
}

/** What the user corrected on one commitment. */
data class ForecastOverride(val dueDate: LocalDate? = null, val dismissed: Boolean = false) {
    /** Null when there is nothing left to keep. */
    fun toJson(): String? = if (dueDate == null && !dismissed) null else JSONObject().apply {
        dueDate?.let { put("dueDate", it.format(DateTimeFormatter.BASIC_ISO_DATE).toInt()) }
        if (dismissed) put("dismissed", true)
    }.toString()

    companion object {
        fun parse(text: String?): ForecastOverride? = text?.let {
            runCatching {
                val json = JSONObject(it)
                val date = json.optInt("dueDate").takeIf { value -> value > 0 }
                ForecastOverride(date?.let { value -> LocalDate.of(value / 10_000, value / 100 % 100, value % 100) }, json.optBoolean("dismissed"))
            }.getOrNull()
        }
    }
}
