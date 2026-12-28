package com.azimulkabir.actua.data.bank.pluggy

import com.azimulkabir.actua.data.network.BankSyncDownload

/** The application owns the link, not the current position in Settings. */
interface OriginBoundPluggySource {
    fun canDownloadForOrigin(accountId: String, appTag: String): Boolean
    fun downloadForOrigin(accountId: String, startDate: String, appTag: String): BankSyncDownload
}

internal object PluggyOrigins {
    const val SERVER = "actual-server"
    const val UNKNOWN = "unverified"
    const val NO_OLD_PRIMARY = "no-legacy-device"
    const val RELINK_MESSAGE = "Origem Pluggy indisponível ou não confirmada. Confira o perfil ou vincule novamente a conta existente; seu histórico foi mantido."
    fun key(accountId: String) = "groschen-pluggy-origin-v1-$accountId"
    fun app(tag: String?) = tag != null && tag.length == 32 && tag.all { it in "0123456789abcdef" }
    fun encoded(origin: String, externalId: String) = "$origin|$externalId"

    /** Old raw IDs cannot identify a local application in a budget also served by Actual. */
    fun resolve(externalId: String, saved: String?, oldPrimary: String, serverBacked: Boolean): String {
        if (PluggyProfileIds.providerId(externalId) == null) return UNKNOWN
        val embedded = PluggyProfileIds.embeddedTag(externalId)
        if (saved != null) {
            val bound = saved.substringBefore('|')
            if (saved != encoded(bound, externalId) || !(app(bound) || bound == SERVER) ||
                (embedded != null && embedded != bound)) return UNKNOWN
            return bound
        }
        if (embedded != null) return embedded
        if (!serverBacked && app(oldPrimary)) return oldPrimary
        if (serverBacked && oldPrimary == NO_OLD_PRIMARY) return SERVER
        return UNKNOWN
    }

    /** Distinct banks can emit identical account IDs; unknown legacy ownership is never guessed. */
    fun conflicts(first: String, firstOrigin: String, second: String, secondOrigin: String): Boolean =
        PluggyProfileIds.providerId(first)?.let { it == PluggyProfileIds.providerId(second) &&
            (firstOrigin == secondOrigin || firstOrigin == UNKNOWN || secondOrigin == UNKNOWN) } ?: (first == second)
}
