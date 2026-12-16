package com.azimulkabir.actua.data.importing

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.azimulkabir.actua.data.notifications.CapturedTransactionNotifications
import java.math.BigDecimal
import java.security.MessageDigest
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.Locale

/**
 * Accepts transactions already parsed by Tasker or another automation app and adds them to the
 * notification review queue. Nothing reaches the budget until the user imports it from review.
 */
class AutomationIntentReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != AutomationIntent.ACTION_QUEUE_TRANSACTION) return
        val bundle = intent.extras
        val extras = AutomationIntent.EXTRAS.associateWith { key ->
            @Suppress("DEPRECATION") // Tasker infers numeric extra types, so accept any value.
            bundle?.get(key)?.toString()
        }
        val store = NotificationImportPreferences(context)
        val result = handleAutomationExtras(store.automationEnabled, store.automationToken, extras, profile = store.profile())
        result.candidates.forEach { CapturedTransactionNotifications.queue(context, store, it) }
        result.rejection?.let(store::recordAutomationRejection) ?: store.clearAutomationRejection()
    }
}

/** What one broadcast queues, or why it was dropped; [rejection] never contains extras' values. */
data class AutomationResult(val candidates: List<ImportCandidate>, val rejection: String?)

/** Authorizes and parses one broadcast, naming the reason when nothing is queued (#1032). */
fun handleAutomationExtras(
    enabled: Boolean,
    expectedToken: String?,
    extras: Map<String, String?>,
    today: LocalDate = LocalDate.now(),
    profile: FinancialMessageProfile = FinancialMessageParser.defaultProfile,
    tokenAdvice: String = "Copy the current token from this screen",
): AutomationResult {
    val providedToken = extras[AutomationIntent.EXTRA_TOKEN]
    val rejection = when {
        !enabled || expectedToken.isNullOrBlank() -> "Received while Accept transactions from automation apps was off"
        providedToken.isNullOrBlank() -> "No token extra. Write each extra as key:value, for example token:…"
        !isAuthorizedAutomation(enabled, expectedToken, providedToken) -> "Wrong token. $tokenAdvice"
        else -> null
    }
    if (rejection != null) return AutomationResult(emptyList(), rejection)
    val parsed = parseAutomationExtras(extras, today, profile)
    return AutomationResult(parsed.candidates,
        if (parsed.candidates.isEmpty()) {
            parsed.problems.firstOrNull()?.let { automationRejectionText(it.code) } ?: "Nothing to queue"
        } else null)
}

/**
 * English reason for a dropped automation broadcast, shown on the "Last broadcast ignored" row.
 * Deliberately a fixed data-layer catalog: the review screen and tests treat these as constants.
 */
internal fun automationRejectionText(code: ImportProblemCode): String = when (code) {
    ImportProblemCode.NO_AMOUNT_OR_TEXT -> "No amount or text was provided"
    ImportProblemCode.INVALID_AMOUNT -> "Amount must be a number with at most two decimals"
    ImportProblemCode.AMOUNT_TOO_LARGE -> "Amount is too large"
    ImportProblemCode.INVALID_TYPE -> "Type must be debit or credit"
    ImportProblemCode.INVALID_DATE -> "Date must use YYYY-MM-DD"
    ImportProblemCode.DEBIT_OR_CREDIT_NOT_RECOGNIZED -> "No debit or credit wording was recognized"
    ImportProblemCode.TRANSACTION_AMOUNT_NOT_RECOGNIZED -> "No transaction amount was recognized"
    else -> "Nothing to queue"
}

object AutomationIntent {
    const val ACTION_QUEUE_TRANSACTION = "com.azimulkabir.actua.action.QUEUE_TRANSACTION"
    const val EXTRA_TOKEN = "token"
    const val EXTRA_AMOUNT = "amount"
    const val EXTRA_TYPE = "type"
    const val EXTRA_PAYEE = "payee"
    const val EXTRA_DATE = "date"
    const val EXTRA_NOTES = "notes"
    const val EXTRA_REFERENCE = "reference"
    const val EXTRA_ACCOUNT = "account"
    const val EXTRA_SOURCE = "source"
    const val EXTRA_TEXT = "text"
    const val DEFAULT_SOURCE = "Automation"
    /** The default source before #1756; accounts remembered under it still apply to [DEFAULT_SOURCE]. */
    const val LEGACY_DEFAULT_SOURCE = "Tasker"
    val EXTRAS = listOf(EXTRA_TOKEN, EXTRA_AMOUNT, EXTRA_TYPE, EXTRA_PAYEE, EXTRA_DATE, EXTRA_NOTES,
        EXTRA_REFERENCE, EXTRA_ACCOUNT, EXTRA_SOURCE, EXTRA_TEXT)
}

internal fun isAuthorizedAutomation(enabled: Boolean, expectedToken: String?, providedToken: String?): Boolean =
    enabled && !expectedToken.isNullOrBlank() && providedToken != null &&
        MessageDigest.isEqual(expectedToken.toByteArray(), providedToken.trim().toByteArray())

/** Converts automation extras into at most one review candidate; invalid input yields a problem. */
fun parseAutomationExtras(
    extras: Map<String, String?>,
    today: LocalDate = LocalDate.now(),
    profile: FinancialMessageProfile = FinancialMessageParser.defaultProfile,
): ImportParseResult {
    fun value(key: String) = extras[key]?.trim()?.takeIf(String::isNotEmpty)
    val source = value(AutomationIntent.EXTRA_SOURCE)?.take(80) ?: AutomationIntent.DEFAULT_SOURCE
    val rawAmount = value(AutomationIntent.EXTRA_AMOUNT)
    if (rawAmount == null) {
        val text = value(AutomationIntent.EXTRA_TEXT)
            ?: return automationFailure(ImportProblemCode.NO_AMOUNT_OR_TEXT)
        val parsed = FinancialMessageParser.parse(text, source, today, profile, sourcePackage = value(AutomationIntent.EXTRA_SOURCE))
        val account = value(AutomationIntent.EXTRA_ACCOUNT)?.take(100) ?: return parsed
        return parsed.copy(candidates = parsed.candidates.map { it.copy(accountHint = account) })
    }
    val amount = rawAmount.replace(",", "").replace(" ", "").toBigDecimalOrNull()
        ?.stripTrailingZeros()?.takeIf { it.scale() <= 2 }
        ?: return automationFailure(ImportProblemCode.INVALID_AMOUNT)
    if (amount.abs() >= MAX_AUTOMATION_AMOUNT) return automationFailure(ImportProblemCode.AMOUNT_TOO_LARGE)
    val cents = amount.setScale(2).movePointRight(2).longValueExact()
    val signed = when (value(AutomationIntent.EXTRA_TYPE)?.lowercase(Locale.ROOT)) {
        null -> cents
        "debit", "expense", "outflow" -> -kotlin.math.abs(cents)
        "credit", "income", "inflow" -> kotlin.math.abs(cents)
        else -> return automationFailure(ImportProblemCode.INVALID_TYPE)
    }
    val date = value(AutomationIntent.EXTRA_DATE)?.let {
        try { LocalDate.parse(it) } catch (_: DateTimeParseException) { null }
            ?: return automationFailure(ImportProblemCode.INVALID_DATE)
    } ?: today
    val candidate = ImportCandidate(
        sourceRow = 1,
        date = date.year * 10_000 + date.monthValue * 100 + date.dayOfMonth,
        payee = value(AutomationIntent.EXTRA_PAYEE)?.take(200) ?: profile.fallbackPayee(source),
        notes = value(AutomationIntent.EXTRA_NOTES)?.take(500) ?: profile.importedNotes(source),
        amountCents = signed,
        reference = value(AutomationIntent.EXTRA_REFERENCE)?.take(100),
        confidence = ImportConfidence.HIGH,
        sourceLabel = source,
        accountHint = value(AutomationIntent.EXTRA_ACCOUNT)?.take(100),
        keepPayeeCase = true,
    )
    return ImportParseResult(listOf(candidate), emptyList())
}

private val MAX_AUTOMATION_AMOUNT = BigDecimal("10000000000")

private fun automationFailure(code: ImportProblemCode) =
    ImportParseResult(emptyList(), listOf(ImportProblem(1, code)))
