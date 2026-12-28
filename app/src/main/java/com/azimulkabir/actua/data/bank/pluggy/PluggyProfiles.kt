package com.azimulkabir.actua.data.bank.pluggy

import com.azimulkabir.actua.data.network.BankSyncDownload
import com.azimulkabir.actua.data.network.ProviderAccount
import com.azimulkabir.actua.data.network.ProviderAccountsResult
import java.io.InterruptedIOException
import java.security.MessageDigest
import java.util.concurrent.CancellationException

/** Fixed slots rather than a mutable "active" profile: linked accounts keep their origin. */
enum class PluggyProfileSlot { PRIMARY, SECONDARY }

/**
 * Actual's historic wire IDs (including investment:...) remain unchanged for the primary slot.
 * Secondary IDs include a non-secret identifier of the Pluggy application, not a credential.
 * Replacing its application cannot silently repoint old links, even if a provider ID is reused.
 */
object PluggyProfileIds {
    private const val INVESTMENT = "investment:"
    private const val SECONDARY = "groschen-p2:"
    private const val PRIMARY_SCOPE = "pluggy-primary"
    private const val TAG_LENGTH = 32
    private const val HEX = "0123456789abcdef"

    /** Recognize the reserved namespace even when its contents are damaged: never route it as primary. */
    fun slot(externalId: String): PluggyProfileSlot =
        if (externalId.contains(SECONDARY.removeSuffix(":"), ignoreCase = true)) PluggyProfileSlot.SECONDARY
        else PluggyProfileSlot.PRIMARY

    fun external(slot: PluggyProfileSlot, clientId: String, rawId: String): String {
        val id = rawId.removePrefix(INVESTMENT)
        require(validRaw(id)) { "Identificador de conta Pluggy inválido." }
        if (slot == PluggyProfileSlot.PRIMARY) return rawId
        require(clientId.isNotBlank()) { "Perfil Pluggy sem identificação." }
        val prefix = if (rawId.startsWith(INVESTMENT)) INVESTMENT else ""
        return prefix + SECONDARY + applicationTag(clientId) + ":" + id
    }

    /** Shared by accounts and investments of one origin; null explicitly means "do not associate". */
    fun scope(externalId: String): String? {
        val body = externalId.removePrefix(INVESTMENT)
        if (!body.startsWith(SECONDARY)) return PRIMARY_SCOPE.takeIf { validRaw(body) }
        val tag = body.removePrefix(SECONDARY).substringBefore(':')
        val id = body.removePrefix(SECONDARY).substringAfter(':', "")
        return (SECONDARY + tag).takeIf {
            tag.length == TAG_LENGTH && tag.all { it in HEX } && validRaw(id)
        }
    }

    internal fun raw(externalId: String, slot: PluggyProfileSlot, clientId: String): String? {
        val group = scope(externalId) ?: return null
        if (slot == PluggyProfileSlot.PRIMARY) return externalId.takeIf { group == PRIMARY_SCOPE }
        if (group != SECONDARY + applicationTag(clientId)) return null
        val id = externalId.removePrefix(INVESTMENT).removePrefix("$group:")
        return if (externalId.startsWith(INVESTMENT)) INVESTMENT + id else id
    }

    /** Decode only the validated local envelope. Keep investment: as part of the provider identity. */
    internal fun providerId(externalId: String): String? {
        val group = scope(externalId) ?: return null
        if (group == PRIMARY_SCOPE) return externalId
        val bare = externalId.removePrefix(INVESTMENT).removePrefix("$group:")
        return if (externalId.startsWith(INVESTMENT)) INVESTMENT + bare else bare
    }

    internal fun embeddedTag(externalId: String): String? =
        scope(externalId)?.takeIf { it.startsWith(SECONDARY) }?.removePrefix(SECONDARY)

    // Provider IDs are path-segment tokens (normally UUIDs). Never send an encoded/local ID, blank
    // segment, query component or path to the API in place of a provider identifier.
    private fun validRaw(id: String): Boolean =
        id.isNotEmpty() && id != "." && id != ".." && !id.contains(SECONDARY.removeSuffix(":"), ignoreCase = true) &&
            id.all { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' || it == '-' || it == '_' || it == '.' }

    /** Does not contain a Client ID, secret, Item ID or key; stable when a slot changes. */
    internal fun applicationTag(clientId: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(clientId.trim().lowercase(java.util.Locale.ROOT).toByteArray(Charsets.UTF_8))
        return buildString(TAG_LENGTH) {
            for (i in 0 until TAG_LENGTH / 2) {
                val n = bytes[i].toInt() and 255
                append(HEX[n ushr 4]); append(HEX[n and 15])
            }
        }
    }
}

/**
 * BYO on-device sources only. Accounts from both applications can be linked in the same budget.
 * Creating a source never shares a key, retries with a different application or talks to Actual.
 */
class DevicePluggyProfilesSource(
    profiles: Map<PluggyProfileSlot, PluggyCredentials>,
    private val profileLabel: (PluggyProfileSlot) -> String = {
        if (it == PluggyProfileSlot.PRIMARY) "Perfil 1" else "Perfil 2"
    },
    private val failureMessage: (Throwable) -> String = { failure ->
        when (failure) {
            is PluggyCredentialsRejected -> "O Pluggy recusou as credenciais deste perfil."
            is PluggyHttpException -> "O Pluggy recusou a consulta (HTTP ${failure.status})."
            else -> "Não foi possível consultar o Pluggy."
        }
    },
    private val unreadableSlots: Set<PluggyProfileSlot> = emptySet(),
    /** Only the original 0.6 primary may retain unqualified loan IDs. New profiles are scoped independent of slot. */
    private val legacyLoanOrigin: String? = null,
    sourceFor: (PluggyProfileSlot, PluggyCredentials) -> PluggyAiSource,
) : PluggyAiSource, OriginBoundPluggySource {
    private val credentials = profiles.toMap()
    private val sources = credentials.mapValues { (slot, value) -> lazy { sourceFor(slot, value) } }

    override fun accounts(): ProviderAccountsResult {
        val accounts = linkedMapOf<String, ProviderAccount>()
        val problems = mutableListOf<String>()
        val notes = mutableListOf<String>()
        var anyAvailable = false
        for (slot in PluggyProfileSlot.entries) {
            if (slot in unreadableSlots) {
                problems += "${profileLabel(slot)}: as credenciais salvas não puderam ser lidas neste aparelho."
                continue
            }
            val creds = credentials[slot] ?: continue
            fun labeled(text: String) =
                if (credentials.size > 1 || slot == PluggyProfileSlot.SECONDARY) "${profileLabel(slot)}: $text" else text
            val result = try {
                sources.getValue(slot).value.accounts()
            } catch (e: Exception) {
                if (e is CancellationException || e is InterruptedException || (e is InterruptedIOException && Thread.currentThread().isInterrupted)) throw e
                problems += labeled(failureMessage(e))
                continue
            }
            when (result) {
                is ProviderAccountsResult.Error -> problems += labeled(result.reason)
                is ProviderAccountsResult.Available -> {
                    anyAvailable = true
                    problems += result.problems.map(::labeled)
                    notes += result.notes.map(::labeled)
                    for (account in result.accounts) {
                        try {
                            val key = PluggyProfileIds.external(slot, creds.clientId, account.id)
                            val bankKey = account.bankId?.let { PluggyProfileIds.external(slot, creds.clientId, it) }
                            if (key !in accounts) accounts[key] = account.copy(id = key, bankId = bankKey, pluggyOrigin = PluggyProfileIds.applicationTag(creds.clientId))
                        } catch (_: IllegalArgumentException) {
                            problems += labeled("O Pluggy devolveu um identificador de conta inválido.")
                        }
                    }
                }
            }
        }
        return if (anyAvailable) ProviderAccountsResult.Available(accounts.values.toList(), problems.distinct(), notes.distinct())
        else ProviderAccountsResult.Error(problems.distinct().joinToString("\n").ifEmpty { "Nenhum perfil Pluggy disponível neste aparelho." })
    }

    override fun download(accountId: String, startDate: String): BankSyncDownload {
        val slot = PluggyProfileIds.slot(accountId)
        val credentials = credentials[slot]
        val raw = credentials?.let { PluggyProfileIds.raw(accountId, slot, it.clientId) }
            ?: return BankSyncDownload(accountId, emptyList(), "attention-required", "${profileLabel(slot)}: confira o vínculo e as credenciais desta conta no aparelho.")
        return downloadResolved(accountId, startDate, slot, raw)
    }

    private fun slotForOrigin(accountId: String, appTag: String): PluggyProfileSlot? {
        if (PluggyProfileIds.providerId(accountId) == null) return null
        val embedded = PluggyProfileIds.embeddedTag(accountId)
        if (embedded != null && embedded != appTag) return null
        return credentials.entries.singleOrNull { PluggyProfileIds.applicationTag(it.value.clientId) == appTag }?.key
    }

    override fun canDownloadForOrigin(accountId: String, appTag: String): Boolean = slotForOrigin(accountId, appTag) != null

    override fun downloadForOrigin(accountId: String, startDate: String, appTag: String): BankSyncDownload {
        val slot = slotForOrigin(accountId, appTag)
            ?: return BankSyncDownload(accountId, emptyList(), "attention-required", PluggyOrigins.RELINK_MESSAGE)
        return downloadResolved(accountId, startDate, slot, requireNotNull(PluggyProfileIds.providerId(accountId)))
    }

    private fun downloadResolved(accountId: String, startDate: String, slot: PluggyProfileSlot, raw: String): BankSyncDownload {
        val result = sources.getValue(slot).value.download(raw, startDate)
        if (result.externalAccountId != raw) {
            return BankSyncDownload(accountId, emptyList(), "failed", "${profileLabel(slot)}: a resposta não corresponde à conta solicitada.")
        }
        // Loan contracts repeat on all bank accounts of an Item and are deduplicated across the
        // budget. Keep repetition within one application, not between two different applications.
        // This key is local snapshot metadata only, never a parameter sent to Pluggy.
        val snapshot = result.snapshot
        val appTag = PluggyProfileIds.applicationTag(credentials.getValue(slot).clientId)
        val scopedSnapshot = if (appTag != legacyLoanOrigin && snapshot != null && snapshot.loans.isNotEmpty()) {
            snapshot.copy(loans = snapshot.loans.map { loan -> loan.copy(id = "groschen-p2:$appTag:loan:${loan.id}") })
        } else snapshot
        return result.copy(externalAccountId = accountId, snapshot = scopedSnapshot)
    }
}
