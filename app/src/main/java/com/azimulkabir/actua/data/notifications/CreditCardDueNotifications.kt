package com.azimulkabir.actua.data.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.azimulkabir.actua.MainActivity
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.ActuaRepository
import com.azimulkabir.actua.data.preferences.BudgetDisplayFormats
import com.azimulkabir.actua.data.preferences.DisplayPreferences
import com.azimulkabir.actua.data.preferences.withAppLanguage
import com.azimulkabir.actua.data.schedules.DayDate
import com.azimulkabir.actua.model.Account
import com.azimulkabir.actua.model.CreditCardCycle
import com.azimulkabir.actua.model.CreditCardStatus
import com.azimulkabir.actua.ui.components.CurrencyDisplay
import com.azimulkabir.actua.ui.components.applyDisplayFormats
import com.azimulkabir.actua.ui.components.formatDate
import com.azimulkabir.actua.ui.components.formatMoneyCents
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

class CreditCardNotificationSettings(context: Context) {
    private val preferences = context.applicationContext
        .getSharedPreferences("credit_card_notifications", Context.MODE_PRIVATE)

    var isEnabled: Boolean
        get() = preferences.getBoolean(ENABLED, false)
        set(value) { preferences.edit().putBoolean(ENABLED, value).apply() }

    internal var scheduledWorkNames: Set<String>
        get() = preferences.getStringSet(SCHEDULED_WORK, emptySet()).orEmpty().toSet()
        set(value) { preferences.edit().putStringSet(SCHEDULED_WORK, value).apply() }

    private companion object {
        const val ENABLED = "enabled"
        const val SCHEDULED_WORK = "scheduled_work"
    }
}

data class CreditCardReminder(
    val accountId: String,
    val dueDate: DayDate,
    val offsetDays: Int,
    val triggerAt: ZonedDateTime,
) {
    val workName: String get() = "actua-credit-card-due-$accountId-${offsetDays}d"
}

/** Launch contract for tapping a reminder: open the card's account, like Actuali's router. */
object CreditCardDueLaunch {
    const val ACTION = "com.azimulkabir.actua.OPEN_CREDIT_CARD_ACCOUNT"
    const val EXTRA_ACCOUNT_ID = "accountId"

    /**
     * The register key (account name) for the tapped card, or null when the account is gone.
     * The notification carries the id, since the name can change before the tap.
     */
    fun accountName(accounts: List<Account>, accountId: String?): String? =
        accountId?.let { id -> accounts.firstOrNull { it.id == id }?.name }
}

object CreditCardReminderPlanner {
    val reminderOffsets = listOf(7, 5, 3, 1)

    /**
     * The payment a reminder is for, or null when the card needs none: its first unpaid
     * statement that isn't past due, falling back to the live balance and calculated due
     * date when statement data is unavailable.
     */
    fun reminderDue(card: CreditCardStatus, today: DayDate): ReminderDue? {
        if (card.closed) return null
        val dues = card.statementDues
        val statementDue = dues?.firstOrNull { today <= it.dueDate && it.remainingDue > 0 }
        val unpaid = if (dues == null) card.balanceCents < 0 else statementDue != null
        if (!unpaid) return null
        return ReminderDue(statementDue?.dueDate ?: card.cycle.upcomingDueDate(today), statementDue)
    }

    /**
     * "Statement due X" for an unpaid statement, else the live balance owed. The caller
     * supplies the localized sentence patterns (positional placeholders) so this stays a
     * pure, JVM-testable function.
     */
    fun body(
        statementDue: CreditCardCycle.StatementDue?, balanceCents: Long, dueDate: String,
        statementPattern: String, balancePattern: String,
        formatCents: (Long) -> String,
    ): String = if (statementDue != null && statementDue.remainingDue > 0) {
        statementPattern.format(formatCents(statementDue.remainingDue), dueDate)
    } else {
        balancePattern.format(formatCents(kotlin.math.abs(balanceCents)), dueDate)
    }

    data class ReminderDue(val dueDate: DayDate, val statementDue: CreditCardCycle.StatementDue?)

    fun plan(cards: List<CreditCardStatus>, now: ZonedDateTime = ZonedDateTime.now()): List<CreditCardReminder> {
        val today = DayDate.from(now.toLocalDate())
        return cards.asSequence()
            .mapNotNull { card -> reminderDue(card, today)?.let { card to it.dueDate } }
            .flatMap { (card, dueDate) ->
                reminderOffsets.asSequence().mapNotNull { offset ->
                    val reminderDay = dueDate.addingDays(-offset)
                    val trigger = LocalDate.of(reminderDay.year, reminderDay.month, reminderDay.day)
                        .atTime(9, 0).atZone(now.zone)
                    trigger.takeIf { it.isAfter(now) }?.let {
                        CreditCardReminder(card.accountId, dueDate, offset, it)
                    }
                }
            }.toList()
    }
}

object CreditCardDueNotificationScheduler {
    fun refresh(context: Context, now: ZonedDateTime = ZonedDateTime.now()) {
        val app = context.applicationContext
        val settings = CreditCardNotificationSettings(app)
        val manager = WorkManager.getInstance(app)
        if (!settings.isEnabled) {
            settings.scheduledWorkNames.forEach(manager::cancelUniqueWork)
            settings.scheduledWorkNames = emptySet()
            return
        }

        val repository = ActuaRepository(app)
        val cards = try { repository.creditCards() } finally { repository.close() }
        val reminders = CreditCardReminderPlanner.plan(cards, now)
        val newNames = reminders.mapTo(mutableSetOf()) { it.workName }
        (settings.scheduledWorkNames - newNames).forEach(manager::cancelUniqueWork)
        reminders.forEach { reminder ->
            val delay = maxOf(0, Duration.between(now, reminder.triggerAt).toMillis())
            val request = OneTimeWorkRequestBuilder<CreditCardDueNotificationWorker>()
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .setInputData(reminder.toData())
                .build()
            manager.enqueueUniqueWork(reminder.workName, ExistingWorkPolicy.REPLACE, request)
        }
        settings.scheduledWorkNames = newNames
    }

    fun refreshAsync(context: Context, now: ZonedDateTime = ZonedDateTime.now()) {
        CoroutineScope(Dispatchers.IO).launch {
            refresh(context, now)
        }
    }

    private fun CreditCardReminder.toData() = Data.Builder()
        .putString(CreditCardDueNotificationWorker.ACCOUNT_ID, accountId)
        .putInt(CreditCardDueNotificationWorker.DUE_DATE, dueDate.yyyymmdd)
        .putInt(CreditCardDueNotificationWorker.OFFSET_DAYS, offsetDays)
        .build()
}

class CreditCardDueNotificationWorker(context: Context, parameters: WorkerParameters) :
    CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val settings = CreditCardNotificationSettings(applicationContext)
        if (!settings.isEnabled || !notificationsAllowed(applicationContext)) return Result.success()
        val accountId = inputData.getString(ACCOUNT_ID) ?: return Result.failure()
        val dueDate = DayDate.fromYyyymmdd(inputData.getInt(DUE_DATE, 0)) ?: return Result.failure()
        val offset = inputData.getInt(OFFSET_DAYS, 0)
        if (offset !in CreditCardReminderPlanner.reminderOffsets) return Result.failure()

        val repository = ActuaRepository(applicationContext)
        var budgetFormats = BudgetDisplayFormats()
        val card = try {
            CurrencyDisplay.decimalPlaces = repository.budgetDecimalPlaces()
            budgetFormats = repository.budgetDisplayFormats()
            repository.creditCards().firstOrNull { it.accountId == accountId }
        } finally { repository.close() }
        val today = DayDate.today()
        val due = card?.let { CreditCardReminderPlanner.reminderDue(it, today) }
        if (card == null || due == null || due.dueDate != dueDate || today.daysUntil(dueDate) != offset) {
            return Result.success()
        }
        // Workers resolve the app language explicitly on API 28-32, where the framework
        // per-app locale only applies to activity contexts.
        postNotification(applicationContext.withAppLanguage(), card, dueDate, offset, due.statementDue, budgetFormats)
        return Result.success()
    }

    companion object {
        const val ACCOUNT_ID = "accountId"
        const val DUE_DATE = "dueDate"
        const val OFFSET_DAYS = "offsetDays"
    }
}

private fun notificationsAllowed(context: Context) = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

private fun postNotification(
    context: Context, card: CreditCardStatus, dueDate: DayDate, offset: Int,
    statementDue: CreditCardCycle.StatementDue?,
    budgetFormats: BudgetDisplayFormats,
) {
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
        PackageManager.PERMISSION_GRANTED) return

    val manager = context.getSystemService(NotificationManager::class.java)
    // Channel names/descriptions are read at creation time only; a channel created before
    // a language switch keeps its original name (known Android behavior).
    manager.createNotificationChannel(NotificationChannel(
        CHANNEL_ID,
        context.getString(R.string.credit_card_due_channel_name),
        NotificationManager.IMPORTANCE_DEFAULT,
    ).apply { description = context.getString(R.string.credit_card_due_channel_description) })
    val openAccount = Intent(context, MainActivity::class.java).apply {
        action = CreditCardDueLaunch.ACTION
        addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        putExtra(CreditCardDueLaunch.EXTRA_ACCOUNT_ID, card.accountId)
    }
    val openApp = PendingIntent.getActivity(
        context, card.accountId.hashCode(), openAccount,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    val display = DisplayPreferences(context).resolve(budgetFormats)
    applyDisplayFormats(display)
    val date = formatDate(LocalDate.of(dueDate.year, dueDate.month, dueDate.day))
    val whenText = if (offset == 1) {
        context.getString(R.string.credit_card_due_tomorrow)
    } else {
        context.resources.getQuantityString(R.plurals.credit_card_due_in_days, offset, offset)
    }
    val body = CreditCardReminderPlanner.body(
        statementDue, card.balanceCents, date,
        context.getString(R.string.credit_card_notification_statement_body),
        context.getString(R.string.credit_card_notification_body),
    ) { cents ->
        formatMoneyCents(cents, display.hideDecimals, respectBalanceVisibility = false)
    }
    val notification = NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_stat_actua)
        .setLargeIcon(context.notificationLargeIcon())
        .setContentTitle(context.getString(R.string.credit_card_notification_title, com.azimulkabir.actua.util.PrivacyText.mask(card.accountName), whenText))
        .setContentText(body)
        .setStyle(NotificationCompat.BigTextStyle().bigText(body))
        .setContentIntent(openApp).setAutoCancel(true).setCategory(NotificationCompat.CATEGORY_REMINDER)
        .build()
    NotificationManagerCompat.from(context).notify(card.accountId.hashCode() * 31 + offset, notification)
}

private const val CHANNEL_ID = "credit-card-due"
