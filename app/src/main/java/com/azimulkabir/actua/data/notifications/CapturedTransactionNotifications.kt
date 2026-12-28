package com.azimulkabir.actua.data.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.azimulkabir.actua.MainActivity
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.ActuaRepository
import com.azimulkabir.actua.data.budget.ActiveBudgetStore
import com.azimulkabir.actua.data.importing.ImportCandidate
import com.azimulkabir.actua.data.importing.ImportGroup
import com.azimulkabir.actua.data.importing.ImportHistoryEntry
import com.azimulkabir.actua.data.importing.ImportPreferences
import com.azimulkabir.actua.data.importing.NotificationImportPreferences
import com.azimulkabir.actua.data.importing.StatementFormat
import com.azimulkabir.actua.data.importing.importAccountMemoryKey
import com.azimulkabir.actua.data.importing.prefilledImportAccount
import com.azimulkabir.actua.data.sync.SyncSignals
import com.azimulkabir.actua.data.preferences.DisplayPreferences
import com.azimulkabir.actua.data.preferences.withAppLanguage
import com.azimulkabir.actua.model.Account
import com.azimulkabir.actua.ui.components.CurrencyDisplay
import com.azimulkabir.actua.ui.components.applyDisplayFormats
import com.azimulkabir.actua.ui.components.formatMoneyCents

/**
 * Optional notifications for captured transactions (#1046): each queued row can be reviewed in
 * Actua, or imported with one tap when its account is already known. Importing goes through the
 * same [ActuaRepository.importTransactions] path as the review screen, only after a tap.
 */
object CapturedTransactionNotifications {
    const val ACTION_REVIEW = "com.azimulkabir.actua.action.REVIEW_CAPTURED"
    const val ACTION_VIEW_TRANSACTIONS = "com.azimulkabir.actua.action.VIEW_CAPTURED_TRANSACTIONS"
    const val ACTION_IMPORT = "com.azimulkabir.actua.action.IMPORT_CAPTURED"
    const val EXTRA_QUEUE_ID = "queueId"
    const val EXTRA_ACCOUNT_ID = "accountId"
    const val EXTRA_BUDGET_ID = "budgetId"
    private const val CHANNEL_ID = "captured-transactions"

    /** Queues [candidate] for review and, when enabled, schedules its notification. */
    fun queue(context: Context, store: NotificationImportPreferences, candidate: ImportCandidate) {
        val stored = store.enqueue(candidate)
        val queueId = stored.queueId ?: return
        if (!store.confirmNotificationsEnabled) return
        WorkManager.getInstance(context).enqueueUniqueWork(
            "captured-notify-$queueId", ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<CapturedTransactionNotifyWorker>()
                .setInputData(workDataOf(EXTRA_QUEUE_ID to queueId)).build(),
        )
    }

    fun notificationId(queueId: String) = queueId.hashCode()

    /**
     * Drops the queued row [queueId] the user rejected on review, and its notification (#1076).
     * A notification still being prepared finds the row gone and posts nothing.
     */
    fun reject(context: Context, store: NotificationImportPreferences, queueId: String) {
        store.removeQueued(queueId)
        cancel(context, listOf(queueId))
    }

    /** Removes the notifications of rows imported or dropped elsewhere, e.g. on the review screen. */
    fun cancel(context: Context, queueIds: Collection<String>) {
        val manager = NotificationManagerCompat.from(context)
        queueIds.forEach { manager.cancel(notificationId(it)) }
    }

    internal fun allowed(context: Context) = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    internal fun post(
        context: Context,
        queueId: String,
        contentIntent: PendingIntent,
        build: NotificationCompat.Builder.() -> Unit,
    ) {
        if (!allowed(context)) return
        val localized = context.withAppLanguage()
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(
            CHANNEL_ID,
            localized.getString(R.string.captured_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = localized.getString(R.string.captured_channel_description)
        })
        val publicVersion = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_actua)
            .setContentTitle(localized.getString(R.string.captured_notification_public_title))
            .build()
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_actua)
            .setLargeIcon(context.notificationLargeIcon())
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .apply(build)
        try {
            NotificationManagerCompat.from(context).notify(notificationId(queueId), builder.build())
        } catch (_: SecurityException) {
            // Permission revoked between the check and the post.
        }
    }

    internal fun reviewIntent(context: Context, queueId: String): PendingIntent =
        launchIntent(context, queueId, ACTION_REVIEW)

    internal fun transactionsIntent(context: Context, queueId: String): PendingIntent =
        launchIntent(context, queueId, ACTION_VIEW_TRANSACTIONS)

    private fun launchIntent(context: Context, queueId: String, action: String): PendingIntent = PendingIntent.getActivity(
        context, notificationId(queueId),
        Intent(context, MainActivity::class.java).setAction(action)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    internal fun importIntent(context: Context, queueId: String, accountId: String, budgetId: String): PendingIntent = PendingIntent.getBroadcast(
        context, notificationId(queueId),
        Intent(context, CapturedImportReceiver::class.java).setAction(ACTION_IMPORT)
            .putExtra(EXTRA_QUEUE_ID, queueId).putExtra(EXTRA_ACCOUNT_ID, accountId).putExtra(EXTRA_BUDGET_ID, budgetId),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** Formats amounts like the rest of the app, hiding them when balances are hidden. */
    internal fun amountFormatter(context: Context, repository: ActuaRepository): (Long) -> String {
        CurrencyDisplay.decimalPlaces = repository.budgetDecimalPlaces()
        val display = DisplayPreferences(context).resolve(repository.budgetDisplayFormats())
        applyDisplayFormats(display)
        return { cents ->
            if (display.hideBalances) "••••"
            else formatMoneyCents(cents, display.hideDecimals, showPositiveSign = true, respectBalanceVisibility = false)
        }
    }
}

/** What a captured row's notification says, and whether it may offer Import (#1046). */
data class CapturedNotificationContent(val title: String, val text: String, val importAccountId: String?)

fun capturedNotificationContent(
    payee: String,
    amountText: String,
    account: Account?,
    fallbackTitle: String,
    chooseAccountLabel: String,
): CapturedNotificationContent = CapturedNotificationContent(
    title = payee.trim().ifEmpty { fallbackTitle },
    text = if (account != null) "$amountText · ${account.name}" else "$amountText · $chooseAccountLabel",
    importAccountId = account?.id,
)

/** Posts the notification for one queued row, with Import only when its account is pre-filled. */
class CapturedTransactionNotifyWorker(context: Context, parameters: WorkerParameters) :
    CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val store = NotificationImportPreferences(applicationContext)
        if (!store.confirmNotificationsEnabled || !CapturedTransactionNotifications.allowed(applicationContext)) {
            return Result.success()
        }
        val queueId = inputData.getString(CapturedTransactionNotifications.EXTRA_QUEUE_ID) ?: return Result.failure()
        val candidate = store.queued().firstOrNull { it.queueId == queueId } ?: return Result.success()
        val repository = ActuaRepository(applicationContext)
        val budgetId = repository.activeMetadata?.id
        val content = try {
            val format = CapturedTransactionNotifications.amountFormatter(applicationContext, repository)
            val account = if (!repository.isUsingActualBudget || budgetId == null ||
                candidate.captureBudgetId?.let { it != budgetId } == true) null else {
                prefilledImportAccount(candidate.accountHint, candidate.sourceLabel, repository.accounts()) {
                    store.rememberedAccount(budgetId, it)
                }
            }
            val localized = applicationContext.withAppLanguage()
            capturedNotificationContent(
                candidate.payee, format(candidate.amountCents), account,
                localized.getString(R.string.captured_fallback_title),
                localized.getString(R.string.captured_choose_account),
            )
        } finally {
            repository.close()
        }
        val review = CapturedTransactionNotifications.reviewIntent(applicationContext, queueId)
        CapturedTransactionNotifications.post(applicationContext, queueId, review) {
            setContentTitle(content.title)
            setContentText(content.text)
            val localized = applicationContext.withAppLanguage()
            addAction(0, localized.getString(R.string.captured_action_review), review)
            if (budgetId != null) content.importAccountId?.let { accountId ->
                addAction(0, localized.getString(R.string.captured_action_import),
                    CapturedTransactionNotifications.importIntent(applicationContext, queueId, accountId, budgetId))
            }
        }
        return Result.success()
    }
}

/** Turns a tap on Import into background work; nothing is written on the main thread. */
class CapturedImportReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != CapturedTransactionNotifications.ACTION_IMPORT) return
        val queueId = intent.getStringExtra(CapturedTransactionNotifications.EXTRA_QUEUE_ID) ?: return
        val accountId = intent.getStringExtra(CapturedTransactionNotifications.EXTRA_ACCOUNT_ID) ?: return
        WorkManager.getInstance(context).enqueueUniqueWork(
            "captured-import-$queueId", ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<CapturedImportWorker>().setInputData(workDataOf(
                CapturedTransactionNotifications.EXTRA_QUEUE_ID to queueId,
                CapturedTransactionNotifications.EXTRA_ACCOUNT_ID to accountId,
                CapturedTransactionNotifications.EXTRA_BUDGET_ID to intent.getStringExtra(CapturedTransactionNotifications.EXTRA_BUDGET_ID),
            )).build(),
        )
    }
}

sealed interface CapturedImportOutcome {
    data class Imported(val candidate: ImportCandidate, val accountName: String) : CapturedImportOutcome
    data object NotQueued : CapturedImportOutcome
    data class Failed(val reason: String) : CapturedImportOutcome
}

/**
 * Imports the queued row [queueId] into [accountId] exactly as the review screen would: one group,
 * cleared unless the user turned "Mark as cleared" off for this budget (#1529), through
 * [ActuaRepository.importTransactions]. Keep the row durable and budget-bound until the
 * ledger and its local capture receipt commit. A stopped worker can safely deliver it again.
 */
fun importCapturedTransaction(
    context: Context, queueId: String, accountId: String,
    expectedBudgetId: String? = ActiveBudgetStore(context).budgetId,
): CapturedImportOutcome {
    val localized = context.withAppLanguage()
    val store = NotificationImportPreferences(context)
    val candidate = store.queued().firstOrNull { it.queueId == queueId } ?: return CapturedImportOutcome.NotQueued
    if (expectedBudgetId == null || ActiveBudgetStore(context).budgetId != expectedBudgetId ||
        candidate.captureBudgetId?.let { it != expectedBudgetId } == true
    ) return CapturedImportOutcome.Failed(localized.getString(R.string.g080_capture_budget_changed))
    val failure = CapturedImportOutcome.Failed(localized.getString(R.string.captured_failed_generic))
    var outcome: CapturedImportOutcome = failure
    try {
        val repository = ActuaRepository(context)
        try {
            val account = repository.accounts().firstOrNull { it.id == accountId && !it.closed }
            outcome = when {
                !repository.isUsingActualBudget ->
                    CapturedImportOutcome.Failed(localized.getString(R.string.captured_failed_no_budget))
                repository.activeMetadata?.id != expectedBudgetId ->
                    CapturedImportOutcome.Failed(localized.getString(R.string.g080_capture_budget_changed))
                account == null ->
                    CapturedImportOutcome.Failed(localized.getString(R.string.captured_failed_account_closed))
                store.withReviewedCaptures(setOf(queueId), expectedBudgetId) {
                    repository.importTransactions(
                        listOf(ImportGroup(accountId, listOf(candidate))),
                        cleared = store.markCleared(expectedBudgetId),
                    ) == 1
                } -> CapturedImportOutcome.Imported(candidate, account.name)
                store.queued().none { it.queueId == queueId } -> CapturedImportOutcome.NotQueued
                else -> failure
            }
        } finally {
            repository.close()
        }
    } catch (_: Exception) {
        outcome = failure
    }
    val imported = outcome as? CapturedImportOutcome.Imported
    if (imported != null) {
        store.rememberAccounts(expectedBudgetId, mapOf(importAccountMemoryKey(candidate.accountHint, candidate.sourceLabel) to accountId))
        ImportPreferences(context).addHistory(ImportHistoryEntry(
            localized.getString(R.string.captured_notification_source),
            StatementFormat.NOTIFICATION, imported.accountName, 1, 0, System.currentTimeMillis(),
        ))
        SyncSignals.dataChanged()
    }
    return outcome
}

class CapturedImportWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val queueId = inputData.getString(CapturedTransactionNotifications.EXTRA_QUEUE_ID) ?: return Result.failure()
        val accountId = inputData.getString(CapturedTransactionNotifications.EXTRA_ACCOUNT_ID) ?: return Result.failure()
        val context = applicationContext
        val localized = context.withAppLanguage()
        when (val outcome = importCapturedTransaction(context, queueId, accountId,
            inputData.getString(CapturedTransactionNotifications.EXTRA_BUDGET_ID))) {
            is CapturedImportOutcome.Imported -> CapturedTransactionNotifications.post(
                context, queueId, CapturedTransactionNotifications.transactionsIntent(context, queueId),
            ) {
                setContentTitle(outcome.candidate.payee.trim().takeIf(String::isNotEmpty)
                    ?.let { localized.getString(R.string.captured_imported_title, it) }
                    ?: localized.getString(R.string.captured_fallback_title))
                setContentText(localized.getString(R.string.captured_added_to, com.azimulkabir.actua.util.PrivacyText.mask(outcome.accountName)))
                setTimeoutAfter(10_000)
            }
            CapturedImportOutcome.NotQueued -> CapturedTransactionNotifications.cancel(context, listOf(queueId))
            is CapturedImportOutcome.Failed -> {
                val review = CapturedTransactionNotifications.reviewIntent(context, queueId)
                CapturedTransactionNotifications.post(context, queueId, review) {
                    setContentTitle(localized.getString(R.string.captured_import_failed_title))
                    setContentText(outcome.reason)
                    addAction(0, localized.getString(R.string.captured_action_review), review)
                }
            }
        }
        return Result.success()
    }
}
