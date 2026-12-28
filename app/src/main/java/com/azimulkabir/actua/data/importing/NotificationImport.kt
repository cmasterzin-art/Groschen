package com.azimulkabir.actua.data.importing

import android.app.Notification
import android.content.Context
import android.content.SharedPreferences
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.azimulkabir.actua.data.notifications.CapturedTransactionNotifications
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import java.time.LocalDate
import java.util.Currency
import java.util.Locale
import java.util.UUID

object FinancialMessageParser {
    private val currencyAmount = Regex("(?i)(?:BDT|TK\\.?|USD|EUR|GBP|৳|\\$)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)")
    private val labeledAmount = Regex("(?i)(?:amount|debited|credited|paid|spent|charged)[: ]+(?:BDT|TK\\.?|USD|EUR|GBP|৳|\\$)?\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)")
    private val reference = Regex("(?i)(?:ref(?:erence)?|trx|txn|transaction)(?:\\s*(?:id|no))?[:# -]*([A-Z0-9-]{4,})")
    private val date = Regex("\\b(\\d{1,2})[/-](\\d{1,2})[/-](\\d{4})\\b")
    private val account = Regex("(?i)(?:card|a/c|account)[^0-9]{0,12}(?:x+|\\*+)?([0-9]{3,6})")
    /**
     * A card purchase alert with no wording around it, as CIBC Banking sends: "<card name>, <last 4>
     * <MERCHANT> $<amount>", e.g. "CIBC Costco Mastercard, 2085 COSTCO GAS W160 $115.52".
     */
    private val cardPurchase = Regex(
        "((?:[\\p{L}][\\p{L}\\p{N}&'.-]*\\s+){0,5}[\\p{L}][\\p{L}\\p{N}&'.-]*),\\s*(\\d{4})\\s+(.+?)\\s+\\$\\s?\\d[\\d,]*\\.\\d{2}\\s*\\.?$",
    )
    private val trailingWord = Regex("^(.+)\\s+([A-Z]{3})$")

    /** Drops a currency code before the amount ("CAD $12.00"), but only a real ISO code, so "SHELL OIL" stays whole. */
    private fun withoutCurrencyCode(merchant: String): String {
        val (rest, code) = trailingWord.find(merchant)?.destructured ?: return merchant
        val isCurrency = runCatching { Currency.getInstance(code) }.isSuccess
        return if (isCurrency) rest.trim() else merchant
    }
    val defaultProfile = FinancialMessageProfile()

    fun parse(text: String, source: String = "Shared text", today: LocalDate = LocalDate.now(),
        profile: FinancialMessageProfile = defaultProfile, sourcePackage: String? = null): ImportParseResult {
        parseCapturePattern(text, source, sourcePackage, today, profile)?.let { return it }
        val normalized = text.replace(Regex("\\s+"), " ").trim()
        val wording = directionWording(normalized, source)
        val card = cardPurchase.find(normalized)
        // A card alert that says nothing about direction is a purchase; an explicit credit word still wins.
        val outgoing = profile.outgoing(wording) ?: if (card != null) true
            else return failure(ImportProblemCode.DEBIT_OR_CREDIT_NOT_RECOGNIZED)
        val parsedAmount = (currencyAmount.find(normalized) ?: labeledAmount.find(normalized))?.groupValues?.get(1)
            ?.replace(",", "")?.toBigDecimalOrNull()
            ?: return failure(ImportProblemCode.TRANSACTION_AMOUNT_NOT_RECOGNIZED)
        val magnitude = runCatching { parsedAmount.movePointRight(2).longValueExact() }.getOrNull()
            ?: return failure(ImportProblemCode.AMOUNT_TOO_LARGE)
        val cents = if (outgoing) -magnitude else magnitude
        val parsedDate = date.find(normalized)?.destructured?.let { (day, month, year) ->
            runCatching { LocalDate.of(year.toInt(), month.toInt(), day.toInt()) }.getOrNull()
        } ?: today
        val merchant = (card?.groupValues?.get(3)?.trim()?.let(::withoutCurrencyCode) ?: counterparty(normalized, outgoing = outgoing))?.takeIf { it != source }
        val ref = reference.find(normalized)?.groupValues?.get(1)
        val accountHint = card?.let { "${it.groupValues[1].trim()} ${it.groupValues[2]}" }
            ?: account.find(normalized)?.groupValues?.get(1)
        val confidence = when {
            ref != null && merchant != null -> ImportConfidence.HIGH
            merchant != null -> ImportConfidence.MEDIUM
            else -> ImportConfidence.LOW
        }
        val encodedDate = parsedDate.year * 10_000 + parsedDate.monthValue * 100 + parsedDate.dayOfMonth
        return ImportParseResult(listOf(ImportCandidate(1, encodedDate, merchant ?: profile.fallbackPayee(source),
            profile.importedNotes(source), cents, ref, confidence, source, accountHint, keepPayeeCase = true)), emptyList())
    }

    private fun failure(code: ImportProblemCode) = ImportParseResult(emptyList(), listOf(ImportProblem(1, code)))

    /**
     * The alert's text, lower-cased, without wording that only names the card (#1072): "credit
     * card" and the source app's own "<App> Credit" product, so "Fold Credit: you spent…" isn't
     * read as money in.
     */
    internal fun directionWording(text: String, source: String): String {
        var wording = text.lowercase(Locale.ROOT).replace(Regex("\\bcredit\\s+cards?\\b"), " ")
        val app = source.trim().lowercase(Locale.ROOT)
        if (app.isNotEmpty()) wording = wording.replace(Regex("\\b${Regex.escape(app)}\\s+credit\\b"), " ")
        return wording
    }

    private val party = Regex("(?i)\\b(at|to|from)\\s+(.+?)(?=\\s+(?:at|to|from|on|ref|trx|txn|using|card|a/c|account)\\b|[.;]|$)")

    /** "your wallet", "card ending 1234", "account XX5678": where the money came from or went, not who. */
    private val fundingSource = Regex("(?i)^(?:(?:your|my)\\s+)?(?:wallet|balance|card|account|a/c)\\b.*")

    /**
     * The other party of a transaction (#1044): for money out the first "at"/"to" phrase, for money
     * in the first "from" phrase, skipping phrases that name the funding source; otherwise the first
     * remaining phrase. "Paid $5 to Starbucks from Wallet" is Starbucks, not Wallet.
     */
    internal fun counterparty(text: String, outgoing: Boolean): String? {
        val phrases = party.findAll(text)
            .map { it.groupValues[1].lowercase(Locale.ROOT) to it.groupValues[2].trim() }
            .filterNot { (_, phrase) -> phrase.isEmpty() || fundingSource.matches(phrase) }
            .toList()
        val preferred = if (outgoing) setOf("at", "to") else setOf("from")
        return (phrases.firstOrNull { it.first in preferred } ?: phrases.firstOrNull())?.second
    }
}

data class FinancialMessageProfile(
    val debitKeywords: Set<String> = setOf("debited", "debit", "purchase", "paid", "withdrawn", "withdrawal", "spent", "charged"),
    val creditKeywords: Set<String> = setOf("credited", "credit", "refund", "received", "deposited", "deposit"),
    /** Leave the payee empty, instead of the source's name, when a message names no merchant (#1761). */
    val blankUnknownPayee: Boolean = false,
    /** Leave notes empty instead of "Imported from <source>" (#1761). */
    val blankNotes: Boolean = false,
    /** Custom note for imported transactions; blank keeps "Imported from <source>". `{app}` is the source name (#1823). */
    val notesTemplate: String = "",
    val substringKeywords: Boolean = false,
    val patterns: List<FinancialCapturePattern> = emptyList(),
) {
    internal fun outgoing(wording: String): Boolean? {
        fun matches(keyword: String): Boolean = if (substringKeywords) wording.contains(keyword, ignoreCase = true)
            else wording.containsWord(keyword)
        return when {
            debitKeywords.any(::matches) -> true
            creditKeywords.any(::matches) -> false
            else -> null
        }
    }

    /** Whether [keyword] appears as whole words, so "credit" doesn't match inside another word. */
    private fun String.containsWord(keyword: String): Boolean =
        Regex("(?<![\\p{L}\\p{N}])${Regex.escape(keyword.lowercase(Locale.ROOT))}(?![\\p{L}\\p{N}])").containsMatchIn(this)


    fun fallbackPayee(source: String): String = if (blankUnknownPayee) "" else source
    fun importedNotes(source: String): String = when {
        blankNotes -> ""
        notesTemplate.isBlank() -> "Imported from $source"
        else -> notesTemplate.trim().replace(NOTES_SOURCE_TOKEN, source).take(MAX_NOTES_TEMPLATE_LENGTH * 2)
    }

    companion object {
        const val NOTES_SOURCE_TOKEN = "{app}"
        const val MAX_NOTES_TEMPLATE_LENGTH = 100
    }
}

data class AutomationRejection(val reason: String, val atMillis: Long)

class NotificationImportPreferences(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("notification_import", Context.MODE_PRIVATE)
    var enabled: Boolean
        get() = preferences.getBoolean("enabled", false)
        set(value) { preferences.edit().putBoolean("enabled", value).apply() }

    var allowedPackages: Set<String>
        get() = preferences.getStringSet("allowedPackages", emptySet())?.toSet().orEmpty()
        set(value) { preferences.edit().putStringSet("allowedPackages", value).apply() }

    var automationEnabled: Boolean
        get() = preferences.getBoolean("automationEnabled", false)
        set(value) {
            if (value && automationToken == null) regenerateAutomationToken()
            preferences.edit().putBoolean("automationEnabled", value).apply()
            clearAutomationRejection()
        }

    val automationToken: String?
        get() = preferences.getString("automationToken", null)

    fun regenerateAutomationToken(): String {
        val token = ByteArray(16).also(SecureRandom()::nextBytes).joinToString("") { "%02x".format(it) }
        preferences.edit().putString("automationToken", token).apply()
        clearAutomationRejection()
        return token
    }

    /** Why the latest automation broadcast was dropped, and when; only a fixed reason is kept. */
    val automationRejection: AutomationRejection?
        get() = preferences.getString("automationRejection", null)?.let {
            AutomationRejection(it, preferences.getLong("automationRejectedAt", 0))
        }

    fun recordAutomationRejection(reason: String, atMillis: Long = System.currentTimeMillis()) {
        preferences.edit().putString("automationRejection", reason).putLong("automationRejectedAt", atMillis).apply()
    }

    fun clearAutomationRejection() {
        if (preferences.contains("automationRejection")) {
            preferences.edit().remove("automationRejection").remove("automationRejectedAt").apply()
        }
    }

    /** Calls [onChange] when the rejection changes; invoke the returned function to stop. */
    fun observeAutomationRejection(onChange: () -> Unit): () -> Unit {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key == "automationRejection") onChange()
        }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        return { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    private var cachedPatternsJson: String? = null
    private var cachedPatterns = emptyList<FinancialCapturePattern>()

    @Synchronized
    fun capturePatterns(): List<FinancialCapturePattern> {
        val json = preferences.getString("capturePatterns", null)
        if (json != cachedPatternsJson) {
            cachedPatterns = json?.let { runCatching { CapturePatternJson.decode(it) }.getOrNull() }.orEmpty()
            cachedPatternsJson = json
        }
        return cachedPatterns
    }

    fun saveCapturePatterns(patterns: List<FinancialCapturePattern>) {
        require(patterns.size <= MAX_CAPTURE_PATTERNS && patterns.all { capturePatternProblem(it) == null })
        preferences.edit().putString("capturePatterns", CapturePatternJson.encode(patterns)).apply()
    }

    var substringKeywords: Boolean
        get() = preferences.getBoolean("substringKeywords", false)
        set(value) { preferences.edit().putBoolean("substringKeywords", value).apply() }

    fun profile(): FinancialMessageProfile = FinancialMessageProfile(
        preferences.getStringSet("debitKeywords", FinancialMessageParser.defaultProfile.debitKeywords)
            ?: FinancialMessageParser.defaultProfile.debitKeywords,
        preferences.getStringSet("creditKeywords", FinancialMessageParser.defaultProfile.creditKeywords)
            ?: FinancialMessageParser.defaultProfile.creditKeywords,
        blankUnknownPayee = blankUnknownPayee,
        blankNotes = blankNotes,
        notesTemplate = notesTemplate,
        substringKeywords = substringKeywords,
        patterns = capturePatterns(),
    )

    var blankUnknownPayee: Boolean
        get() = preferences.getBoolean("blankUnknownPayee", false)
        set(value) { preferences.edit().putBoolean("blankUnknownPayee", value).apply() }

    var blankNotes: Boolean
        get() = preferences.getBoolean("blankNotes", false)
        set(value) { preferences.edit().putBoolean("blankNotes", value).apply() }

    /** Per-device note text for imports; blank means the default. Trimmed and capped when saved. */
    var notesTemplate: String
        get() = preferences.getString("notesTemplate", "").orEmpty()
        set(value) {
            val clean = value.replace(Regex("[\\r\\n]+"), " ").trim().take(FinancialMessageProfile.MAX_NOTES_TEMPLATE_LENGTH)
            preferences.edit().putString("notesTemplate", clean).apply()
        }

    fun saveProfile(profile: FinancialMessageProfile) {
        preferences.edit().putStringSet("debitKeywords", profile.debitKeywords)
            .putStringSet("creditKeywords", profile.creditKeywords).apply()
    }

    /** Adds [candidate] to the front of the queue and returns it with its queue id. */
    fun enqueue(candidate: ImportCandidate): ImportCandidate {
        val stored = candidate.copy(queueId = candidate.queueId ?: UUID.randomUUID().toString())
        synchronized(NotificationImportPreferences::class.java) {
            writeQueue(queued().toMutableList().apply { add(0, stored) })
        }
        return stored
    }

    private companion object {
        // Notification WorkManager and foreground review may race in this process. Never hold
        // the preference lock across a ledger write, and never persist an in-flight claim.
        val reviewing = mutableSetOf<String>()
    }

    /** Commit only when every reviewed capture is still present. Failure leaves all rows queued. */
    internal fun withReviewedCaptures(ids: Set<String>, budgetId: String?, write: () -> Boolean): Boolean {
        if (ids.isEmpty()) return write()
        synchronized(NotificationImportPreferences::class.java) {
            if (budgetId == null) return false
            val current = queued()
            val present = current.associateBy(ImportCandidate::queueId)
            if (ids.any { id ->
                id in reviewing || present[id] == null || present[id]?.captureBudgetId?.let { it != budgetId } == true
            }) return false
            // If the process stops after the SQLite commit but before queue acknowledgement, the
            // same capture can retry only in the original budget (including after account switches).
            if (ids.any { present[it]?.captureBudgetId == null } && !writeQueue(current.map { row ->
                if (row.queueId in ids) row.copy(captureBudgetId = budgetId) else row
            }, durable = true)) return false
            reviewing.addAll(ids)
        }
        try {
            val committed = write()
            if (committed) finishReview(ids, emptyMap())
            return committed
        } finally {
            synchronized(NotificationImportPreferences::class.java) { reviewing.removeAll(ids) }
        }
    }

    /** Removes a queued row, unless already claimed by a review or handled elsewhere. */
    fun removeQueued(queueId: String): ImportCandidate? = synchronized(NotificationImportPreferences::class.java) {
        if (queueId in reviewing) return@synchronized null
        val rows = queued()
        rows.firstOrNull { it.queueId == queueId }?.also { removed -> writeQueue(rows - removed) }
    }

    /** Whether captured rows also post a notification to review or import them (#1046). Off by default. */
    var confirmNotificationsEnabled: Boolean
        get() = preferences.getBoolean("confirmNotifications", false)
        set(value) { preferences.edit().putBoolean("confirmNotifications", value).apply() }

    /** Keeps only [candidates] queued, e.g. the rows an import left without an account (#1037). */
    fun replaceQueue(candidates: List<ImportCandidate>) {
        synchronized(NotificationImportPreferences::class.java) { writeQueue(candidates) }
    }

    /**
     * After a successful write, remove ONLY the imported identities from the live queue. Captures
     * can arrive or be handled by a notification while this screen is open. Do not replace the queue
     * with a snapshot: that drops arrivals, unchecked rows, and can resurrect already handled rows.
     */
    internal fun finishReview(importedIds: Set<String>, edits: Map<String, ImportCandidate>): List<ImportCandidate> =
        synchronized(NotificationImportPreferences::class.java) {
            val current = queued()
            val remaining = current.filterNot { it.queueId in importedIds }.map { row ->
                row.queueId?.let(edits::get)?.copy(queueId = row.queueId, captureBudgetId = row.captureBudgetId) ?: row
            }
            if (remaining != current) writeQueue(remaining)
            remaining
        }

    private fun writeQueue(candidates: List<ImportCandidate>, durable: Boolean = false): Boolean {
        // Do not evict rows with an unacknowledged ledger commit when fresh notifications arrive.
        var free = (100 - candidates.count { it.captureBudgetId != null }).coerceAtLeast(0)
        val bounded = candidates.filter { it.captureBudgetId != null || free-- > 0 }
        val json = JSONArray(bounded.map { JSONObject().put("id", it.queueId ?: UUID.randomUUID().toString())
            .put("date", it.date).put("payee", it.payee)
            .put("notes", it.notes).put("amount", it.amountCents).put("reference", it.reference)
            .put("confidence", it.confidence.name).put("source", it.sourceLabel).put("accountHint", it.accountHint)
            .put("financialId", it.financialId).put("categoryId", it.categoryId).put("captureBudgetId", it.captureBudgetId) })
        val change = preferences.edit().putString("queue", json.toString())
        return if (durable) change.commit() else { change.apply(); true }
    }

    fun queued(): List<ImportCandidate> = synchronized(NotificationImportPreferences::class.java) { runCatching {
        val array = JSONArray(preferences.getString("queue", "[]"))
        var assignedId = false
        val candidates = (0 until array.length()).map { index -> array.getJSONObject(index).let { row ->
            // Rows captured by an older version had no stable identity. Assign one once, keeping
            // any additional fields in the original JSON; all queue writers share this lock.
            if (row.isNull("id") || row.optString("id").isBlank()) {
                row.put("id", UUID.randomUUID().toString())
                assignedId = true
            }
            ImportCandidate(
            index + 1, row.getInt("date"), row.getString("payee"), row.optString("notes"), row.getLong("amount"),
            row.optString("reference").takeIf { it.isNotBlank() && it != "null" },
            ImportConfidence.valueOf(row.getString("confidence")), row.getString("source"),
            row.optString("accountHint").takeIf { it.isNotBlank() && it != "null" },
            row.getString("id"), keepPayeeCase = true,
            financialId = row.optString("financialId").takeIf { !row.isNull("financialId") && it.isNotBlank() },
            categoryId = row.optString("categoryId").takeIf { !row.isNull("categoryId") && it.isNotBlank() },
            captureBudgetId = row.optString("captureBudgetId").takeIf { !row.isNull("captureBudgetId") && it.isNotBlank() }) } }
        if (assignedId) preferences.edit().putString("queue", array.toString()).apply()
        candidates
    }.getOrDefault(emptyList()) }

    fun clearQueue() = preferences.edit().remove("queue").apply()

    /** Calls [onChange] when the review queue changes (#1050); invoke the returned function to stop. */
    fun observeQueue(onChange: () -> Unit): () -> Unit {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key == "queue") onChange()
        }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        return { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    /** The account last imported for a captured row's hint or source in [budgetId] (#1045). */
    fun rememberedAccount(budgetId: String, key: String): String? =
        preferences.getString(accountMemoryKey(budgetId, key), null)

    fun rememberAccounts(budgetId: String, choices: Map<String, String>) {
        if (choices.isEmpty()) return
        preferences.edit().apply { choices.forEach { (key, id) -> putString(accountMemoryKey(budgetId, key), id) } }.apply()
    }

    /** The account captures in [budgetId] fall back to (#1064); null clears it. */
    fun defaultAccount(budgetId: String): String? = rememberedAccount(budgetId, DEFAULT_IMPORT_ACCOUNT_KEY)

    fun setDefaultAccount(budgetId: String, accountId: String?) {
        val key = accountMemoryKey(budgetId, DEFAULT_IMPORT_ACCOUNT_KEY)
        preferences.edit().apply { if (accountId == null) remove(key) else putString(key, accountId) }.apply()
    }

    /**
     * Whether imports into [budgetId] are marked cleared: the choice last made on the import and
     * Review captured screens, which notification imports follow too (#1529). On until changed,
     * matching Actual's "Clear transactions on import".
     */
    fun markCleared(budgetId: String): Boolean = preferences.getBoolean(markClearedKey(budgetId), true)

    fun setMarkCleared(budgetId: String, cleared: Boolean) {
        preferences.edit().putBoolean(markClearedKey(budgetId), cleared).apply()
    }

    private fun markClearedKey(budgetId: String) = "markCleared:$budgetId"

    private fun accountMemoryKey(budgetId: String, key: String) = "accountMemory:$budgetId:$key"
    // clear() only notifies listeners from API 30, so remove each key to keep the queue and
    // rejection observers current on API 28-29 without a second notification on newer releases.
    fun clearAll() = preferences.edit().apply { preferences.all.keys.forEach { remove(it) } }.apply()
}

class FinancialNotificationListenerService : NotificationListenerService() {
    private val store by lazy { NotificationImportPreferences(this) }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!shouldCaptureNotification(store.enabled, store.allowedPackages, sbn.packageName, packageName)) return
        val extras = sbn.notification.extras
        val content = notificationCaptureText(
            title = extras.getCharSequence(Notification.EXTRA_TITLE),
            text = extras.getCharSequence(Notification.EXTRA_TEXT),
            bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT),
            lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.asList().orEmpty(),
        )
        FinancialMessageParser.parse(
            content, notificationAppLabel(sbn.packageName), profile = store.profile(), sourcePackage = sbn.packageName,
        ).candidates.forEach { CapturedTransactionNotifications.queue(this, store, it) }
    }
}

/** Expanded content often repeats the collapsed text, so prefer the detailed copy. */
internal fun notificationCaptureText(
    title: CharSequence?,
    text: CharSequence?,
    bigText: CharSequence?,
    lines: List<CharSequence?>,
): String {
    val expanded = (listOf(bigText) + lines).mapNotNull { it?.toString()?.trim()?.takeIf(String::isNotEmpty) }.distinct()
    if (expanded.isEmpty()) return listOfNotNull(title, text).joinToString(" ").trim()
    val collapsed = text?.toString()?.trim()
    val body = (expanded + listOfNotNull(collapsed)).distinct()
    return (listOfNotNull(title?.toString()?.trim()) + body.filter { part ->
        part.isNotEmpty() && body.none { other -> other.length > part.length && other.contains(part) }
    }).filter(String::isNotEmpty).distinct().joinToString("\n")
}

/** The app's name as the launcher shows it, so a payee-less alert reads "Chase", not its package. */
private fun Context.notificationAppLabel(sourcePackage: String): String = runCatching {
    packageManager.getApplicationLabel(packageManager.getApplicationInfo(sourcePackage, 0)).toString()
}.getOrNull()?.takeIf(String::isNotBlank) ?: sourcePackage

internal fun shouldCaptureNotification(
    enabled: Boolean,
    allowedPackages: Set<String>,
    sourcePackage: String,
    ownPackage: String,
): Boolean = enabled && sourcePackage != ownPackage && sourcePackage in allowedPackages
