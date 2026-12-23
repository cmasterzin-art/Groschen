package com.azimulkabir.actua.data.bank.pluggy

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.azimulkabir.actua.data.ActuaRepository
import com.azimulkabir.actua.data.bank.institution.SyncTrigger
import com.azimulkabir.actua.data.diagnostics.DiagnosticsLog
import com.azimulkabir.actua.data.sync.ActualSyncRunner
import java.util.concurrent.TimeUnit

/**
 * With a network, downloads the Pluggy accounts linked in the active budget every [intervalHours].
 * This reads what Pluggy already has: Meu Pluggy itself asks the bank about once a day.
 */
object PluggyDailySync {
    const val WORK_NAME = "groschen-pluggy-daily"
    const val PREFERENCES = "groschen_automatic_sync"
    private const val HOURS = "hours"

    /** The choices offered, in hours; 0 turns it off. */
    val INTERVALS = listOf(0, 6, 12, 24)
    const val DEFAULT_HOURS = 24

    fun intervalHours(context: Context): Int =
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).getInt(HOURS, DEFAULT_HOURS).takeIf { it in INTERVALS } ?: DEFAULT_HOURS

    fun setIntervalHours(context: Context, hours: Int) {
        require(hours in INTERVALS)
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).edit().putInt(HOURS, hours).apply()
        schedule(context, ExistingPeriodicWorkPolicy.UPDATE)
    }

    fun schedule(context: Context, policy: ExistingPeriodicWorkPolicy = ExistingPeriodicWorkPolicy.KEEP) {
        val hours = intervalHours(context)
        if (hours == 0) return cancel(context)
        val request = PeriodicWorkRequestBuilder<PluggyDailySyncWorker>(hours.toLong(), TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK_NAME, policy, request)
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }

    fun shouldRun(credentialsPresent: Boolean, linkedPluggyAccounts: Int, activeBudget: Boolean): Boolean =
        credentialsPresent && linkedPluggyAccounts > 0 && activeBudget
}

/**
 * Quiet: no notification. New rows are flagged in the app through [ActuaRepository.syncBanks]
 * (NewBankTransactions), and a server-backed budget is then synced so other devices see them.
 */
class PluggyDailySyncWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val context = applicationContext
        val repository = ActuaRepository(context)
        val changed = try {
            val linked = repository.accounts().filter { it.bankSyncSource == "pluggyai" && !it.closed }.mapTo(mutableSetOf()) { it.id }
            if (!PluggyDailySync.shouldRun(repository.pluggyStoredOnDevice, linked.size, repository.isUsingActualBudget)) {
                DiagnosticsLog.background("Pluggy daily sync skipped")
                return Result.success()
            }
            val result = repository.syncBanks(onlyAccountIds = linked, trigger = SyncTrigger.AUTOMATIC)
            DiagnosticsLog.background("Pluggy daily sync finished")
            result.imported + result.matched + result.updated > 0
        } catch (error: Exception) {
            DiagnosticsLog.actionFailed("Pluggy daily sync", error)
            return Result.success()
        } finally {
            repository.close()
        }
        if (changed) runCatching { ActualSyncRunner.run(context, trigger = "Pluggy daily") }
        return Result.success()
    }
}
