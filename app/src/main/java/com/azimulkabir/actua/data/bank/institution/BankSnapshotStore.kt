package com.azimulkabir.actua.data.bank.institution

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * The last [BankAccountSnapshot] of each linked account, per budget. Device only: never synced,
 * backed up or logged. Losing it costs nothing but a new sync.
 */
class BankSnapshotStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun record(budgetId: String, snapshots: Map<String, BankAccountSnapshot>) {
        if (snapshots.isEmpty()) return
        preferences.edit().apply {
            snapshots.forEach { (id, value) ->
                val key = "$budgetId|$id"
                val prior = if (value.billsState == DataState.ERROR || value.loansState == DataState.ERROR)
                    preferences.getString(key, null)?.let(BankAccountSnapshot::fromJson) else null
                putString(key, value.retainingUnavailableProducts(prior).toJson().toString())
            }
        }.apply()
    }

    fun read(budgetId: String): Map<String, BankAccountSnapshot> {
        val prefix = "$budgetId|"
        return preferences.all.mapNotNull { (key, value) ->
            if (!key.startsWith(prefix)) return@mapNotNull null
            (value as? String)?.let(BankAccountSnapshot::fromJson)?.let { key.removePrefix(prefix) to it }
        }.toMap()
    }

    companion object {
        const val FILE = "groschen_bank_snapshots"
    }
}

/** What started a sync. */
enum class SyncTrigger { MANUAL, AUTOMATIC, APP_OPEN }

/** One account of a past sync. [problem] is the message the user saw. */
data class SyncRunAccount(val accountId: String, val imported: Int, val updated: Int, val matched: Int, val problem: String?, val downloaded: Boolean)

data class SyncRun(val at: Long, val trigger: SyncTrigger, val accounts: List<SyncRunAccount>) {
    val imported: Int get() = accounts.sumOf { it.imported }
    val updated: Int get() = accounts.sumOf { it.updated }
    val matched: Int get() = accounts.sumOf { it.matched }
    val failed: Int get() = accounts.count { !it.downloaded }

    fun toJson(): JSONObject = JSONObject().put("at", at).put("trigger", trigger.name).put("accounts", JSONArray(accounts.map {
        JSONObject().put("id", it.accountId).put("new", it.imported).put("updated", it.updated).put("matched", it.matched)
            .putOpt("problem", it.problem).put("downloaded", it.downloaded)
    }))

    companion object {
        fun fromJson(json: JSONObject): SyncRun? = runCatching {
            val accounts = json.getJSONArray("accounts")
            SyncRun(json.getLong("at"), SyncTrigger.valueOf(json.getString("trigger")), (0 until accounts.length()).map {
                val account = accounts.getJSONObject(it)
                SyncRunAccount(
                    account.getString("id"), account.getInt("new"), account.getInt("updated"), account.getInt("matched"),
                    if (account.has("problem")) account.getString("problem") else null, account.getBoolean("downloaded"),
                )
            })
        }.getOrNull()
    }
}

/** The last [KEPT] syncs of each budget, newest first. Device only, like [BankSnapshotStore]. */
class SyncHistoryStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun record(budgetId: String, run: SyncRun) {
        val runs = (listOf(run) + read(budgetId)).take(KEPT)
        preferences.edit().putString(budgetId, JSONArray(runs.map(SyncRun::toJson)).toString()).apply()
    }

    fun read(budgetId: String): List<SyncRun> {
        val array = preferences.getString(budgetId, null)?.let { runCatching { JSONArray(it) }.getOrNull() } ?: return emptyList()
        return (0 until array.length()).mapNotNull { array.optJSONObject(it)?.let(SyncRun::fromJson) }
    }

    companion object {
        const val FILE = "groschen_sync_history"
        const val KEPT = 20
    }
}

/** How far a running sync is. [accountName] is empty while the downloaded rows are being written. */
data class SyncProgress(val done: Int, val total: Int, val accountName: String)

/** The running bank sync, for whichever screen is open; null when none runs. */
object BankSyncProgress {
    private val state = MutableStateFlow<SyncProgress?>(null)
    val current: StateFlow<SyncProgress?> = state

    fun report(progress: SyncProgress?) { state.value = progress }
}
