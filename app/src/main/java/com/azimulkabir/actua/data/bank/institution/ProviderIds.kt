package com.azimulkabir.actua.data.bank.institution

import com.azimulkabir.actua.data.bank.pluggy.PluggyFeed.nonBlank
import com.azimulkabir.actua.data.budget.ActualBudgetDatabase.FuzzyMatchCandidate
import org.json.JSONObject

/**
 * Pluggy gives rows new ids when a bank is reconnected or restates a bill, but Open Finance rows keep
 * the bank's own `providerId`. It decides two cases a value and a date cannot: the same row under a
 * new id, and two different rows that look equal (two Pix of the same value on the same day).
 */
object ProviderIds {
    /** The bank's id and the installment number, since one purchase may keep its id across installments. */
    fun key(raw: String?): String? {
        val json = raw?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return null
        val id = json.nonBlank("providerId") ?: return null
        return id + "#" + json.optInt("creditCardMetadata.installmentNumber", 0)
    }

    /** Whether the stored bank row says it had not posted yet. */
    fun isPending(raw: String?): Boolean =
        raw != null && runCatching { JSONObject(raw).optString("status") == "PENDING" }.getOrDefault(false)

    /**
     * [candidates] per new row, narrowed: a stored row with the same bank id is the only candidate and
     * belongs to that row alone; a posted stored row with another bank id is a different transaction. A
     * pending one may still change its id when it posts, so it stays a candidate.
     */
    fun narrow(newRows: Map<String, String?>, candidates: Map<String, List<FuzzyMatchCandidate>>): Map<String, List<FuzzyMatchCandidate>> {
        val rowKeys = newRows.mapValues { key(it.value) }
        val stored = candidates.values.flatten().distinctBy { it.id }.associate { it.id to key(it.rawSyncedData) }
        val claimed = stored.filterValues { it != null && it in rowKeys.values }
        return candidates.mapValues { (row, list) ->
            val mine = rowKeys[row]
            val same = if (mine == null) emptyList() else list.filter { stored[it.id] == mine }
            same.ifEmpty { list.filter { it.id !in claimed && !(mine != null && stored[it.id] != null && it.cleared) } }
        }
    }
}
