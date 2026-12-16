package com.azimulkabir.actua.data.search

import android.content.Context
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject

/** A named Global Search: the text typed and the result type chip ([scope], the chip's enum name) it restores. */
data class SavedGlobalSearch(
    val id: String,
    val name: String,
    val query: String,
    val scope: String = DEFAULT_SCOPE,
) {
    companion object {
        const val DEFAULT_SCOPE = "ALL"
    }
}

/** JSON encoding for a budget's saved searches, stored as a single SharedPreferences string. */
object SavedGlobalSearchCodec {
    private const val SCHEMA_VERSION = 1

    fun encode(searches: List<SavedGlobalSearch>): String =
        JSONObject()
            .put("version", SCHEMA_VERSION)
            .put(
                "searches",
                JSONArray(
                    searches.map {
                        JSONObject().put("id", it.id).put("name", it.name).put("query", it.query).put("scope", it.scope)
                    },
                ),
            )
            .toString()

    /** Unreadable payloads and entries without an id, name or query are dropped; a missing scope falls back to all results. */
    fun decode(raw: String?): List<SavedGlobalSearch> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONObject(raw).getJSONArray("searches")
            (0 until array.length()).mapNotNull { index ->
                val item = array.getJSONObject(index)
                val id = item.optString("id")
                val name = item.optString("name").trim()
                val query = item.optString("query")
                if (id.isBlank() || name.isBlank() || query.isBlank()) return@mapNotNull null
                SavedGlobalSearch(id, name, query, item.optString("scope").ifBlank { SavedGlobalSearch.DEFAULT_SCOPE })
            }
        }.getOrDefault(emptyList())
    }
}

/**
 * Saved Global Search searches, scoped to the local budget ID. Device-local: they never enter the budget,
 * its backups or sync.
 */
class SavedGlobalSearches(context: Context) {
    private val values = context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun list(budgetId: String): List<SavedGlobalSearch> = SavedGlobalSearchCodec.decode(values.getString(budgetId, null))

    fun save(budgetId: String, searches: List<SavedGlobalSearch>) {
        values.edit {
            if (searches.isEmpty()) remove(budgetId) else putString(budgetId, SavedGlobalSearchCodec.encode(searches))
        }
    }

    companion object {
        const val PREFERENCES_NAME = "saved_global_searches"
    }
}
