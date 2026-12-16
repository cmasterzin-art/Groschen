package com.azimulkabir.actua.data.sync

import com.azimulkabir.actua.data.diagnostics.DiagnosticsLog
import android.annotation.SuppressLint
import android.content.Context
import android.os.SystemClock
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.azimulkabir.actua.data.budget.ActiveBudgetStore
import com.azimulkabir.actua.data.budget.ActualBudgetDatabase
import com.azimulkabir.actua.data.budget.ActualEntityWriter
import com.azimulkabir.actua.data.budget.ActualTransactionWriter
import com.azimulkabir.actua.data.budget.BackupService
import com.azimulkabir.actua.data.budget.BudgetFileManager
import com.azimulkabir.actua.data.budget.DemoBudgetManager
import com.azimulkabir.actua.data.network.ActualServerClient
import com.azimulkabir.actua.data.network.ActualServerException
import com.azimulkabir.actua.data.network.TrustedCertificateStore
import com.azimulkabir.actua.data.network.UrlConnectionTransport
import com.azimulkabir.actua.data.notifications.CreditCardDueNotificationScheduler
import com.azimulkabir.actua.data.notifications.ScheduleReminderScheduler
import com.azimulkabir.actua.data.schedules.ActualScheduleWriter
import com.azimulkabir.actua.data.schedules.SchedulePoster
import com.azimulkabir.actua.data.security.BudgetEncryptionKeyStore
import com.azimulkabir.actua.data.security.ClientCertificateStore
import com.azimulkabir.actua.data.security.CredentialStore
import java.util.concurrent.TimeUnit
import com.azimulkabir.actua.widget.WidgetUpdater

sealed interface SyncRunResult {
    data class Success(val outcome: SyncOutcome, val postedSchedules: Int) : SyncRunResult
    data object NotConfigured : SyncRunResult
    data object EncryptionKeyUnavailable : SyncRunResult
}

/** Headless equivalent of iOS syncInBackground, excluding Wallet/FinanceKit. */
object ActualSyncRunner {
    private var lastSuccessBudgetId: String? = null
    private var lastSuccessElapsedMillis: Long = Long.MIN_VALUE
    private var lastSuccess: SyncRunResult.Success? = null

    internal fun resetForTesting() = clearRecentSuccess()

    private fun clearRecentSuccess() {
        lastSuccessBudgetId = null
        lastSuccessElapsedMillis = Long.MIN_VALUE
        lastSuccess = null
    }

    /**
     * Runs [block] while no sync can start or be mid-flight, e.g. to replace the budget's files.
     * The recent-success shortcut is cleared afterwards so the next sync really talks to the server.
     */
    @Synchronized
    fun <T> whileSyncPaused(block: () -> T): T = try {
        block()
    } finally {
        clearRecentSuccess()
    }

    // Persisted separately from cleared sync status so queued work stays invalid after process death.
    internal fun workGeneration(context: Context): Long = context.applicationContext
        .getSharedPreferences("actua-sync-work", Context.MODE_PRIVATE).getLong("generation", 0L)

    @SuppressLint("ApplySharedPref") // The new generation must be on disk before queued work can run after process death.
    @Synchronized
    internal fun invalidateScheduledWork(context: Context) {
        check(context.applicationContext.getSharedPreferences("actua-sync-work", Context.MODE_PRIVATE)
            .edit().putLong("generation", workGeneration(context) + 1L).commit())
    }

    /** Includes completion writes and follow-up work in the same critical section as disconnect. */
    @Synchronized
    internal fun <T : Any> runScheduledWork(context: Context, generation: Long, block: () -> T): T? =
        if (generation == workGeneration(context)) block() else null

    @Synchronized
    fun run(
        context: Context,
        makeBackup: Boolean = false,
        allowRecentSuccess: Boolean = false,
        trigger: String = SYNC_TRIGGER_MANUAL,
    ): SyncRunResult {
        val app = context.applicationContext
        DiagnosticsLog.attach(app)
        val status = SyncStatusStore(app)
        val budgetId = ActiveBudgetStore(app).budgetId ?: return SyncRunResult.NotConfigured.also {
            status.stoppedWithoutSync()
        }
        val files = BudgetFileManager(app)
        val metadata = files.listLocalBudgets().firstOrNull { it.id == budgetId }
            ?: return SyncRunResult.NotConfigured.also { status.stoppedWithoutSync() }
        if (metadata.isDemo) return SyncRunResult.NotConfigured.also {
            status.stoppedWithoutSync()
        }

        if (metadata.isUserLocalOnly) {
            val nowElapsed = SystemClock.elapsedRealtime()
            if (SyncCoalescingPolicy.shouldReuse(
                    allowRecentSuccess = allowRecentSuccess,
                    requestedBudgetId = budgetId,
                    completedBudgetId = lastSuccessBudgetId,
                    completedElapsedMillis = lastSuccessElapsedMillis,
                    nowElapsedMillis = nowElapsed,
                )
            ) {
                if (makeBackup) runCatching { BackupService(app, files).makeBackup(budgetId) }
                if (trigger == SYNC_TRIGGER_APP_OPEN) status.foregroundRefreshFinished()
                return requireNotNull(lastSuccess)
            }
            status.stoppedWithoutSync()
            if (trigger == SYNC_TRIGGER_APP_OPEN) status.foregroundRefreshFinished()
            val databaseFile = files.databaseFile(budgetId)
            if (!databaseFile.isFile) return SyncRunResult.NotConfigured
            return try {
                val posted = ActualBudgetDatabase.open(databaseFile).use { database ->
                    val poster = SchedulePoster(app, database, ActualTransactionWriter(database), ActualScheduleWriter(database))
                    poster.runIfNeeded(budgetId)
                }
                if (posted > 0) {
                    SyncSignals.dataChanged()
                }
                if (makeBackup) {
                    runCatching { BackupService(app, files).makeBackup(budgetId) }
                }
                val outcome = SyncOutcome(
                    sentMessages = 0,
                    receivedMessages = 0,
                    attempts = 0,
                    timestamp = java.time.Instant.now().toString(),
                )
                val result = SyncRunResult.Success(outcome, posted)
                lastSuccessBudgetId = budgetId
                lastSuccessElapsedMillis = SystemClock.elapsedRealtime()
                lastSuccess = result
                result
            } catch (error: Exception) {
                status.failed(error)
                throw error
            }
        }

        val credentials = CredentialStore(app)
        val token = credentials.token() ?: return SyncRunResult.NotConfigured.also { status.stoppedWithoutSync() }
        val serverUrl = credentials.serverUrl.takeIf(String::isNotBlank)
            ?: return SyncRunResult.NotConfigured.also { status.stoppedWithoutSync() }
        val fallbackUrl = credentials.fallbackServerUrl.takeIf { it.isNotBlank() && it != serverUrl }
        val fileId = metadata.cloudFileId ?: return SyncRunResult.NotConfigured.also { status.stoppedWithoutSync() }
        val groupId = metadata.groupId ?: return SyncRunResult.NotConfigured.also { status.stoppedWithoutSync() }
        val loadedKey = metadata.encryptKeyId?.let {
            BudgetEncryptionKeyStore(app).load(fileId) ?: return SyncRunResult.EncryptionKeyUnavailable.also {
                status.failed(SyncStatusException.EncryptionKeyUnavailable)
            }
        }
        if (metadata.encryptKeyId != null && loadedKey?.keyId != metadata.encryptKeyId) {
            return SyncRunResult.EncryptionKeyUnavailable.also {
                status.failed(SyncStatusException.EncryptionKeyUnavailable)
            }
        }
        val nowElapsed = SystemClock.elapsedRealtime()
        if (SyncCoalescingPolicy.shouldReuse(
                allowRecentSuccess = allowRecentSuccess,
                requestedBudgetId = budgetId,
                completedBudgetId = lastSuccessBudgetId,
                completedElapsedMillis = lastSuccessElapsedMillis,
                nowElapsedMillis = nowElapsed,
            )
        ) {
            if (makeBackup) runCatching { BackupService(app, files).makeBackup(budgetId) }
            if (trigger == SYNC_TRIGGER_APP_OPEN) status.foregroundRefreshFinished()
            return requireNotNull(lastSuccess)
        }
        status.started(trigger)
        DiagnosticsLog.syncStarted(trigger)
        val startedAt = SystemClock.elapsedRealtime()
        return try {
            // Taken before the round trip, so an edit made during it is never counted as sent.
            var sentThrough: String? = null
            val result = ActualBudgetDatabase.open(files.databaseFile(budgetId)).use { database ->
                sentThrough = database.maxMessageTimestamp()
                val server = ActualServerClient(UrlConnectionTransport(TrustedCertificateStore(context), ClientCertificateStore(context))).apply { customHeaders = credentials.customHeaders }
                fun syncAt(url: String) = ActualSyncClient(url, token, server, database, fileId, groupId,
                    loadedKey?.keyId, loadedKey?.let { ActualMessageCipher(it.key) }).sync()
                fun syncWithFallback() = try { syncAt(serverUrl) } catch (primary: Exception) {
                    if (!SyncFailurePolicy.triesFallback(primary)) throw primary
                    fallbackUrl?.let(::syncAt) ?: throw primary
                }
                var outcome = syncWithFallback()
                val poster = SchedulePoster(app, database, ActualTransactionWriter(database), ActualScheduleWriter(database))
                val posted = poster.runIfNeeded(budgetId)
                // Only after a successful sync, so a page another client already created isn't duplicated.
                val repairedDashboard = runCatching { ActualEntityWriter(database).ensureDashboardPage() }.getOrDefault(false)
                if (posted > 0 || repairedDashboard) outcome = syncWithFallback()
                if (makeBackup) runCatching { BackupService(app, files).makeBackup(budgetId) }
                SyncRunResult.Success(outcome, posted)
            }
            lastSuccessBudgetId = budgetId
            lastSuccessElapsedMillis = SystemClock.elapsedRealtime()
            lastSuccess = result
            status.succeeded(result.outcome)
            SyncedLogMarkers(app).record(budgetId, sentThrough)
            DiagnosticsLog.syncSucceeded(
                result.outcome.sentMessages, result.outcome.receivedMessages, result.outcome.attempts,
                SystemClock.elapsedRealtime() - startedAt,
            )
            SyncSignals.dataChanged()
            result
        } catch (error: Exception) {
            if (error is ActualServerException.SessionExpired) credentials.expireSession()
            status.failed(error)
            DiagnosticsLog.syncFailed(error, SystemClock.elapsedRealtime() - startedAt)
            throw error
        }
    }
}

internal object SyncCoalescingPolicy {
    const val RECENT_SUCCESS_WINDOW_MILLIS = 5_000L

    fun shouldReuse(
        allowRecentSuccess: Boolean,
        requestedBudgetId: String?,
        completedBudgetId: String?,
        completedElapsedMillis: Long,
        nowElapsedMillis: Long,
    ): Boolean = allowRecentSuccess && requestedBudgetId != null && requestedBudgetId == completedBudgetId &&
        nowElapsedMillis >= completedElapsedMillis &&
        nowElapsedMillis - completedElapsedMillis <= RECENT_SUCCESS_WINDOW_MILLIS
}

/** Stable persisted trigger codes; translated only when displayed. */
const val SYNC_TRIGGER_MANUAL = "manual"
const val SYNC_TRIGGER_AFTER_CHANGE = "after_change"
const val SYNC_TRIGGER_APP_OPEN = "app_open"
const val SYNC_TRIGGER_BACKGROUND = "background"
const val SYNC_TRIGGER_PULL_REFRESH = "pull_refresh"

internal fun syncTriggerLabel(reason: String?): String = when (reason) {
    ActualSyncWorker.REASON_MUTATION -> SYNC_TRIGGER_AFTER_CHANGE
    ActualSyncWorker.REASON_FOREGROUND -> SYNC_TRIGGER_APP_OPEN
    else -> SYNC_TRIGGER_BACKGROUND
}

internal fun allowsRecentSuccess(reason: String?): Boolean =
    reason != ActualSyncWorker.REASON_MUTATION

class ActualSyncWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result = ActualSyncRunner.runScheduledWork(
        applicationContext, inputData.getLong(GENERATION_KEY, 0L),
    ) {
        if (isStopped) Result.success() else runSync()
    } ?: Result.success()

    private fun runSync(): Result {
        val reason = inputData.getString(REASON_KEY)
        return try {
            when (val run = ActualSyncRunner.run(
                applicationContext,
                makeBackup = inputData.getBoolean(BACKUP_KEY, false),
                allowRecentSuccess = allowsRecentSuccess(reason),
                trigger = syncTriggerLabel(reason),
            )) {
                is SyncRunResult.Success -> {
                    DiagnosticsLog.background("${syncTriggerLabel(reason)} sync succeeded")
                    CreditCardDueNotificationScheduler.refresh(applicationContext)
                    ScheduleReminderScheduler.refresh(applicationContext)
                    WidgetUpdater.requestAll(applicationContext)
                    Result.success()
                }
                SyncRunResult.NotConfigured -> Result.success()
                    .also { DiagnosticsLog.background("${syncTriggerLabel(reason)} sync not configured") }
                SyncRunResult.EncryptionKeyUnavailable -> Result.failure()
                    .also { DiagnosticsLog.background("${syncTriggerLabel(reason)} sync needs the encryption key") }
            }
        } catch (error: Exception) {
            when {
                // Retrying can't help until the user acts; the next scheduled or manual sync tries again.
                !SyncFailurePolicy.isRetryable(error) -> Result.failure()
                    .also { DiagnosticsLog.background("${syncTriggerLabel(reason)} sync failed, not retrying") }
                runAttemptCount < 5 -> Result.retry()
                    .also { DiagnosticsLog.background("${syncTriggerLabel(reason)} sync failed, retry ${runAttemptCount + 1}") }
                else -> Result.failure()
                    .also { DiagnosticsLog.background("${syncTriggerLabel(reason)} sync failed, out of retries") }
            }
        } finally {
            if (inputData.getBoolean(BACKGROUND_KEY, false)) {
                SyncStatusStore(applicationContext).backgroundRefreshFinished()
            }
        }
    }

    companion object {
        internal const val GENERATION_KEY = "syncGeneration"
        const val BACKUP_KEY = "makeBackup"
        const val BACKGROUND_KEY = "backgroundRefresh"
        const val REASON_KEY = "reason"
        const val REASON_PERIODIC = "periodic"
        const val REASON_MUTATION = "mutation"
        const val REASON_FOREGROUND = "foreground"
    }
}

class LocalBackupWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result = ActualSyncRunner.runScheduledWork(
        applicationContext, inputData.getLong(ActualSyncWorker.GENERATION_KEY, 0L),
    ) {
        if (isStopped) Result.success() else runBackup()
    } ?: Result.success()

    private fun runBackup(): Result {
        return try {
            val budgetId = ActiveBudgetStore(applicationContext).budgetId ?: return Result.success()
            BackupService(applicationContext).makeBackup(budgetId)
            Result.success()
        } catch (_: Exception) {
            if (runAttemptCount < 2) Result.retry() else Result.failure()
        }
    }
}

object ActualSyncScheduler {
    private val network = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    fun schedulePeriodic(context: Context) {
        val request = PeriodicWorkRequestBuilder<ActualSyncWorker>(15, TimeUnit.MINUTES)
            .setInputData(workDataOf(
                ActualSyncWorker.GENERATION_KEY to ActualSyncRunner.workGeneration(context),
                ActualSyncWorker.BACKUP_KEY to true,
                ActualSyncWorker.BACKGROUND_KEY to true,
                ActualSyncWorker.REASON_KEY to ActualSyncWorker.REASON_PERIODIC,
            ))
            .setConstraints(network).setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS).build()
        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            PERIODIC, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    private val mutationExecutor = java.util.concurrent.Executors.newSingleThreadExecutor()

    /**
     * A short delay coalesces the CRDT cells produced by one user operation. A mutation is only
     * queued when no sync is waiting to start: a waiting run will read this mutation when it starts
     * (the write is committed before this is called), while a running one may already have passed it,
     * so that case still appends one run. A running sync is never cancelled.
     */
    fun scheduleMutation(context: Context) {
        val app = context.applicationContext
        // Off the caller's thread: reading the queue blocks, and callers include the main thread.
        mutationExecutor.execute {
            val manager = WorkManager.getInstance(app)
            val states = manager.getWorkInfosForUniqueWork(IMMEDIATE).get().map { it.state }
            if (!MutationSyncPolicy.shouldEnqueue(states)) return@execute
            val request = OneTimeWorkRequestBuilder<ActualSyncWorker>()
                .setInputData(workDataOf(
                    ActualSyncWorker.GENERATION_KEY to ActualSyncRunner.workGeneration(app),
                    ActualSyncWorker.REASON_KEY to ActualSyncWorker.REASON_MUTATION,
                ))
                .setInitialDelay(1, TimeUnit.SECONDS)
                .setConstraints(network).setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS).build()
            manager.enqueueUniqueWork(IMMEDIATE, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
        }
    }

    fun scheduleLocalBackup(context: Context) {
        val request = OneTimeWorkRequestBuilder<LocalBackupWorker>()
            .setInputData(workDataOf(ActualSyncWorker.GENERATION_KEY to ActualSyncRunner.workGeneration(context)))
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(LOCAL_BACKUP, ExistingWorkPolicy.REPLACE, request)
    }

    /** Call while sync is paused; invalidation also covers work whose cancellation arrives late. */
    internal fun cancelForDisconnect(context: Context) {
        ActualSyncRunner.invalidateScheduledWork(context)
        val manager = WorkManager.getInstance(context.applicationContext)
        listOf(PERIODIC, IMMEDIATE, LOCAL_BACKUP).forEach(manager::cancelUniqueWork)
    }

    private const val PERIODIC = "actua-periodic-sync"
    private const val IMMEDIATE = "actua-immediate-sync"
    private const val LOCAL_BACKUP = "actua-local-backup"
}
