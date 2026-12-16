package com.azimulkabir.actua.data.transactions

import android.content.Context
import androidx.core.content.edit
import com.azimulkabir.actua.model.TransactionStatusFilter
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** A named Transactions filter: the search text, status chip and date range it restores. */
data class SavedTransactionFilter(
    val id: String,
    val name: String,
    val search: String,
    val status: TransactionStatusFilter,
    val dateRange: TransactionDateRange = TransactionDateRange(),
    /** Category and account the filter restores, stored as ids so a rename never breaks it. */
    val refs: TransactionRefFilter = TransactionRefFilter(),
    /** Minimum and maximum transaction size in cents. */
    val amount: TransactionAmountFilter = TransactionAmountFilter(),
)

private fun String.toLocalDateOrNull(): LocalDate? = runCatching { LocalDate.parse(this) }.getOrNull()

/** JSON encoding for a budget's saved filters, stored as a single SharedPreferences string. */
object SavedTransactionFilterCodec {
    private const val SCHEMA_VERSION = 1

    fun encode(filters: List<SavedTransactionFilter>): String =
        JSONObject()
            .put("version", SCHEMA_VERSION)
            .put(
                "filters",
                JSONArray(
                    filters.map {
                        JSONObject()
                            .put("id", it.id)
                            .put("name", it.name)
                            .put("search", it.search)
                            .put("status", it.status.name)
                            .apply {
                                it.dateRange.start?.let { start -> put("start", start.toString()) }
                                it.dateRange.end?.let { end -> put("end", end.toString()) }
                                it.refs.categoryId?.let { id -> put("categoryId", id) }
                                it.refs.accountId?.let { id -> put("accountId", id) }
                                it.amount.minCents?.let { cents -> put("minCents", cents) }
                                it.amount.maxCents?.let { cents -> put("maxCents", cents) }
                            }
                    },
                ),
            )
            .toString()

    /** Unreadable payloads and entries without an id or name are dropped; an unknown status falls back to ALL, an unreadable date to open-ended and a blank category or account id or a missing or negative amount bound to no filter. */
    fun decode(raw: String?): List<SavedTransactionFilter> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONObject(raw).getJSONArray("filters")
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val id = item.optString("id")
                val name = item.optString("name").trim()
                if (id.isEmpty() || name.isEmpty()) return@mapNotNull null
                SavedTransactionFilter(
                    id = id,
                    name = name,
                    search = item.optString("search"),
                    status = runCatching { TransactionStatusFilter.valueOf(item.optString("status")) }
                        .getOrDefault(TransactionStatusFilter.ALL),
                    dateRange = TransactionDateRange(
                        start = item.optString("start").toLocalDateOrNull(),
                        end = item.optString("end").toLocalDateOrNull(),
                    ),
                    refs = TransactionRefFilter(
                        categoryId = item.optString("categoryId").ifBlank { null },
                        accountId = item.optString("accountId").ifBlank { null },
                    ),
                    amount = TransactionAmountFilter(
                        minCents = item.optLong("minCents", -1L).takeIf { it >= 0L },
                        maxCents = item.optLong("maxCents", -1L).takeIf { it >= 0L },
                    ),
                )
            }
        }.getOrDefault(emptyList())
    }
}

/**
 * Saved Transactions filters, scoped to the local budget ID. Device-local: they never enter the budget,
 * its backups or sync.
 */
class SavedTransactionFilters(context: Context) {
    private val values = context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun list(budgetId: String): List<SavedTransactionFilter> =
        SavedTransactionFilterCodec.decode(values.getString(budgetId, null))

    fun save(budgetId: String, filters: List<SavedTransactionFilter>) {
        values.edit {
            if (filters.isEmpty()) remove(budgetId) else putString(budgetId, SavedTransactionFilterCodec.encode(filters))
        }
    }

    companion object {
        const val PREFERENCES_NAME = "saved_transaction_filters"
    }
}
