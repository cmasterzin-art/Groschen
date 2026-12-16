package com.azimulkabir.actua.data.network

import com.azimulkabir.actua.data.sync.ServerKeyInfo
import com.azimulkabir.actua.data.diagnostics.DiagnosticsLog
import org.json.JSONObject
import com.azimulkabir.actua.data.security.ClientCertificateStore
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager

data class LoginMethod(val method: String, val displayName: String, val active: Boolean)
data class RemoteBudgetFile(val fileId: String, val groupId: String?, val name: String, val encryptedKeyId: String?)
data class ActualFileInfo(
    val fileId: String,
    val groupId: String?,
    val name: String,
    val deleted: Boolean,
    val encryption: FileEncryptionMetadata?,
)
data class FileEncryptionMetadata(
    val keyId: String,
    val algorithm: String?,
    val ivBase64: String?,
    val authTagBase64: String?,
)

data class BankSyncTransaction(
    /** The provider's `transactionId`; null when it sent none (Actual then imports it without one). */
    val financialId: String?,
    val date: Int,
    val amountCents: Long,
    /** The provider's payee name, possibly blank. */
    val payeeName: String,
    val notes: String?,
    val booked: Boolean,
    /** The provider's own id, used for booked rows that carry no [financialId]. */
    val internalTransactionId: String? = null,
    /** The provider row as JSON, kept as Actual's `raw_synced_data`. */
    val rawJson: String? = null,
    /** `transactionAmount.amount` as sent, for Actual's SimpleFIN starting-balance arithmetic. */
    val amountText: String? = null,
)

data class BankSyncDownload(
    val externalAccountId: String,
    val transactions: List<BankSyncTransaction>,
    val status: String,
    val problem: String? = null,
    /** The server's `startingBalance`, which is the account's current balance in integer cents. */
    val balanceCents: Long? = null,
)

/** A SimpleFIN account; Actual keys its `banks` row on [orgDomain] ?? [orgId] and names it [orgName]. */
data class SimpleFinAccount(
    val id: String, val name: String, val orgName: String?,
    val orgDomain: String? = null, val orgId: String? = null,
)
data class GoCardlessInstitution(val id: String, val name: String, val transactionTotalDays: Int?)
data class GoCardlessWebToken(val link: String, val requisitionId: String)
data class GoCardlessAccount(
    val id: String, val iban: String?, val name: String?, val institutionId: String?,
    /** The institution's name, which Actual stores as the `banks` row name. */
    val institutionName: String? = null,
)

/** A bank (ASPSP) Enable Banking can connect, from `/enablebanking/aspsps`. */
data class EnableBankingBank(
    val name: String, val country: String, val maxConsentValiditySeconds: Int?, val psuTypes: List<String>,
)
/** Where to send the user to authorize a bank, and the `state` that [ActualServerClient.enableBankingPollAuth] waits on. */
data class EnableBankingAuthStart(val url: String, val state: String)
data class EnableBankingAccount(val accountId: String, val name: String, val institution: String, val iban: String?)

/** Accounts the bank returned once the user authorized it, or why none came back. */
sealed class EnableBankingAuthResult {
    data class Available(val accounts: List<EnableBankingAccount>) : EnableBankingAuthResult()
    data class Error(val reason: String) : EnableBankingAuthResult()
}

/**
 * A Pluggy.ai or Akahu account to link. Actual keys the `banks` row on [bankId] and names it
 * [institution]; [balance] is the provider's current balance in major units, for display only.
 */
data class ProviderAccount(
    val id: String, val name: String, val institution: String?, val bankId: String?, val balance: Double?,
)

/** Discovered Pluggy.ai or Akahu accounts, or why none could be listed. */
sealed class ProviderAccountsResult {
    data class Available(val accounts: List<ProviderAccount>) : ProviderAccountsResult()
    data class Error(val reason: String) : ProviderAccountsResult()
}

/** A discovered SimpleFIN account, or why none could be listed. */
sealed class SimpleFinAccountsResult {
    data class Available(val accounts: List<SimpleFinAccount>) : SimpleFinAccountsResult()
    data class Error(val reason: String) : SimpleFinAccountsResult()
}

/** Discovered GoCardless accounts for a requisition, or why none are available yet. */
sealed class GoCardlessAccountsResult {
    data class Available(val accounts: List<GoCardlessAccount>) : GoCardlessAccountsResult()
    /** The requisition exists but the user has not finished authorizing it at their bank yet. */
    data class Pending(val status: String) : GoCardlessAccountsResult()
    data class Error(val reason: String) : GoCardlessAccountsResult()
}

sealed class ActualServerException(message: String) : Exception(message) {
    data object Unauthorized : ActualServerException(
        "The server or a proxy in front of it refused the request. Check the server address and custom headers.",
    )
    /** Actual's `file-access-not-allowed`: the budget belongs to someone else on a multi-user server. */
    data object FileAccessDenied : ActualServerException(
        "You don't have access to do this with this budget. Only its owner or a server admin can.",
    )
    /** `/account/login` refused to sign in; [reason] is Actual's reason code. */
    class LoginRejected(val reason: String) : ActualServerException(loginReasonMessage(reason))
    /** Actual rejected the session token because it expired or was revoked. Signing in again fixes it. */
    data object SessionExpired : ActualServerException(
        "Your Actual server session has expired. Sign in again to resume syncing.",
    )
    data object FileNotFound : ActualServerException("Budget file not found")
    /** `/sync` refused the request with Actual's [reason] code, e.g. `file-has-reset`. Retrying can't help. */
    class SyncRejected(val reason: String) : ActualServerException(syncRejectionMessage(reason))
    data object InvalidResponse : ActualServerException("The server returned an invalid response")
    class Http(val status: Int, body: String) : ActualServerException("HTTP $status: $body")
}

data class ActualHttpRequest(
    val url: URL,
    val method: String,
    val headers: Map<String, String> = emptyMap(),
    val body: ByteArray? = null,
    /** Overrides the transport's default read timeout, e.g. for slow bank-sync downloads. */
    val readTimeoutMillis: Int? = null,
)

/** Default read timeout for server requests. */
const val DEFAULT_READ_TIMEOUT_MILLIS = 30_000

/** Actual's `poll-auth` request waits slightly longer than the server's own 5-minute poll timeout. */
const val ENABLE_BANKING_POLL_TIMEOUT_MILLIS = 310_000

/**
 * Read timeout for bank-sync downloads. The server waits on the bank's bridge, so Actual gives its
 * SimpleFIN batch download 5 minutes (`downloadSimpleFinTransactions` in loot-core
 * `server/accounts/sync.ts`) and sets no client timeout on GoCardless downloads.
 */
const val BANK_SYNC_READ_TIMEOUT_MILLIS = 300_000
/** A provider-level bank sync error (`error_code`) the server relayed, with the `bank_sync_status` Actual stores for it. */
class BankSyncProviderException(message: String, val status: String) : Exception(message)
data class ActualHttpResponse(val status: Int, val body: ByteArray)
fun interface ActualHttpTransport { fun execute(request: ActualHttpRequest): ActualHttpResponse }

class UrlConnectionTransport(
    private val certificateStore: TrustedCertificateStore? = null,
    private val clientCertificates: ClientCertificateStore? = null,
) : ActualHttpTransport {
    override fun execute(request: ActualHttpRequest): ActualHttpResponse {
        val connection = request.url.openConnection() as HttpURLConnection
        if (connection is HttpsURLConnection) {
            val pinnedFingerprint = certificateStore?.fingerprint(request.url.host)
            // The user's client certificate, if any, for servers that require mutual TLS.
            val keyManagers = clientCertificates?.keyManagers()
            if (pinnedFingerprint != null || keyManagers != null) {
                val trustManagers = pinnedFingerprint?.let { fingerprint ->
                    arrayOf<TrustManager>(
                        PinnedCertificateTrustManager(
                            system = systemTrustManager(),
                            host = request.url.host,
                            expectedFingerprint = fingerprint,
                        ),
                    )
                }
                val sslContext = SSLContext.getInstance("TLS").apply {
                    init(keyManagers, trustManagers, null)
                }
                connection.sslSocketFactory = sslContext.socketFactory
                // Keep HttpsURLConnection's default hostname verifier. The pin only supplements
                // certificate-chain trust; it never disables hostname verification.
            }
        }
        return try {
            connection.requestMethod = request.method
            connection.connectTimeout = 15_000
            connection.readTimeout = request.readTimeoutMillis ?: DEFAULT_READ_TIMEOUT_MILLIS
            request.headers.forEach(connection::setRequestProperty)
            request.body?.let { body ->
                connection.doOutput = true
                connection.outputStream.use { it.write(body) }
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            ActualHttpResponse(status, stream?.use { it.readBytes() } ?: byteArrayOf())
        } finally {
            connection.disconnect()
        }
    }
}

/** Actual's sign-out waits five seconds for the server before signing out locally anyway. */
private const val LOGOUT_TIMEOUT_MILLIS = 5_000

class ActualServerClient(private val transport: ActualHttpTransport = UrlConnectionTransport()) {
    /** Sent with every request, e.g. Cloudflare Access service-token headers. Never overrides a protocol header. */
    var customHeaders: Map<String, String> = emptyMap()

    fun normalizeServerUrl(value: String): String {
        val trimmed = value.trim().trimEnd('/')
        val withScheme = if ("://" in trimmed) trimmed else "https://$trimmed"
        val uri = URI(withScheme)
        require(uri.scheme == "https" || uri.scheme == "http") { "Use an http or https server URL." }
        require(!uri.host.isNullOrBlank()) { "Enter a valid server URL." }
        require(uri.scheme == "https" || isPrivateHost(uri.host)) {
            "Cleartext HTTP is only allowed for a private or local server address."
        }
        return withScheme
    }

    /**
     * Whether cleartext HTTP may go to [rawHost]: a local hostname, a private, loopback or
     * link-local IPv4 address, or an IPv6 loopback, unique local (fc00::/7) or link-local
     * (fe80::/10) literal. IPv6 prefixes apply only to parsed IPv6 literals, never to hostnames
     * that happen to start with the same letters (#1512). No DNS lookup is made.
     */
    private fun isPrivateHost(rawHost: String): Boolean {
        val lowered = rawHost.lowercase()
        // URI hosts give IPv6 literals in brackets, and a hostname can never contain ':'.
        if (lowered.startsWith("[") || ':' in lowered) {
            val hextets = parseIpv6(lowered.removePrefix("[").removeSuffix("]")) ?: return false
            val first = hextets[0]
            val loopback = hextets.dropLast(1).all { it == 0 } && hextets.last() == 1
            return loopback || first and 0xfe00 == 0xfc00 || first and 0xffc0 == 0xfe80
        }
        val host = lowered
        if (host == "localhost" || host.endsWith(".localhost") || host.endsWith(".local")) return true
        val octets = host.split('.').mapNotNull(String::toIntOrNull)
        if (octets.size != 4 || octets.any { it !in 0..255 }) return false
        return octets[0] == 10 || octets[0] == 127 ||
            (octets[0] == 169 && octets[1] == 254) ||
            (octets[0] == 192 && octets[1] == 168) ||
            (octets[0] == 172 && octets[1] in 16..31)
    }

    /**
     * The eight 16-bit groups of an IPv6 literal, or null when [literal] isn't one. Accepts `::`
     * compression, a trailing dotted IPv4 part and a `%zone` suffix. Purely textual: unlike
     * `InetAddress.getByName`, it never falls back to a DNS lookup.
     */
    private fun parseIpv6(literal: String): List<Int>? {
        val address = literal.substringBefore('%')
        if (address.isEmpty() || address.split("::").size > 2) return null
        fun groups(part: String): List<Int>? {
            if (part.isEmpty()) return emptyList()
            val pieces = part.split(':')
            return buildList {
                pieces.forEachIndexed { index, piece ->
                    if (index == pieces.lastIndex && '.' in piece) {
                        val octets = piece.split('.').map { it.toIntOrNull() ?: return null }
                        if (octets.size != 4 || octets.any { it !in 0..255 }) return null
                        add(octets[0] shl 8 or octets[1])
                        add(octets[2] shl 8 or octets[3])
                    } else {
                        if (piece.length !in 1..4) return null
                        add(piece.toIntOrNull(16) ?: return null)
                    }
                }
            }
        }
        val halves = address.split("::")
        val head = groups(halves[0]) ?: return null
        if (halves.size == 1) return head.takeIf { it.size == 8 }
        val tail = groups(halves[1]) ?: return null
        val missing = 8 - head.size - tail.size
        if (missing < 1) return null
        return head + List(missing) { 0 } + tail
    }

    fun loginMethods(serverUrl: String): List<LoginMethod> {
        val response = request(serverUrl, "/account/login-methods", "GET")
        if (response.status == 404) return listOf(LoginMethod("password", "Password", true))
        requireSuccess(response)
        val json = response.json()
        if (json.optString("status") != "ok") throw ActualServerException.InvalidResponse
        val methods = json.optJSONArray("methods") ?: return listOf(LoginMethod("password", "Password", true))
        return buildList {
            for (index in 0 until methods.length()) {
                val item = methods.getJSONObject(index)
                add(LoginMethod(item.getString("method"), item.optString("displayName", item.getString("method")), item.optInt("active", 0) != 0))
            }
        }
    }

    fun login(serverUrl: String, password: String): String {
        val response = request(
            serverUrl, "/account/login", "POST", mapOf("Content-Type" to "application/json"),
            JSONObject()
                .put("loginMethod", "password")
                .put("password", password)
                .toString()
                .encodeToByteArray(),
        )
        try {
            checkLogin(response, fallbackReason = "invalid-password")
        } catch (rejected: ActualServerException.LoginRejected) {
            // A server nobody has set up also answers invalid-password; say so instead.
            if (rejected.reason == "invalid-password" && needsBootstrap(serverUrl) == true) {
                throw ActualServerException.LoginRejected(REASON_NEEDS_BOOTSTRAP)
            }
            throw rejected
        }
        return response.json().getJSONObject("data").getString("token")
    }

    /** Actual's `/account/needs-bootstrap`, or null when the server doesn't say. Never bootstraps. */
    fun needsBootstrap(serverUrl: String): Boolean? = runCatching {
        val response = request(serverUrl, "/account/needs-bootstrap", "GET")
        if (response.status != 200) return@runCatching null
        val data = response.json().optJSONObject("data") ?: return@runCatching null
        if (!data.has("bootstrapped")) null else !data.getBoolean("bootstrapped")
    }.getOrNull()

    /**
     * Starts Actual's server-mediated OpenID Connect flow. The returned URL is the identity-provider
     * authorization URL that should be opened in the user's browser. Actual will eventually redirect
     * to [returnUrl]/openid-cb?token=... after completing the provider callback.
     */
    fun startOpenIdLogin(serverUrl: String, returnUrl: String, password: String = ""): String {
        val body = JSONObject()
            .put("loginMethod", "openid")
            .put("returnUrl", returnUrl.trimEnd('/'))
            .apply { if (password.isNotBlank()) put("password", password) }
            .toString()
            .encodeToByteArray()
        val response = request(
            serverUrl,
            "/account/login",
            "POST",
            mapOf("Content-Type" to "application/json"),
            body,
        )
        checkLogin(response, fallbackReason = "openid-failed")
        return response.json().optJSONObject("data")?.optString("returnUrl")?.takeIf(String::isNotBlank)
            ?: throw ActualServerException.InvalidResponse
    }

    fun listFiles(serverUrl: String, token: String): List<RemoteBudgetFile> {
        val json = authenticatedGet(serverUrl, "/sync/list-user-files", token).json()
        if (json.optString("status") != "ok") throw ActualServerException.InvalidResponse
        val files = json.optJSONArray("data") ?: throw ActualServerException.InvalidResponse
        return buildList {
            for (index in 0 until files.length()) {
                val file = files.getJSONObject(index)
                if (file.optInt("deleted", 0) == 0) {
                    add(RemoteBudgetFile(file.getString("fileId"), file.optionalString("groupId"), file.getString("name"), file.optionalString("encryptKeyId")))
                }
            }
        }
    }

    fun downloadFile(serverUrl: String, token: String, fileId: String): ByteArray {
        val response = request(serverUrl, "/sync/download-user-file", "GET", actualHeaders(token) + ("X-ACTUAL-FILE-ID" to fileId))
        checkAuthorization(response)
        if (response.status == 400 || response.status == 404) throw ActualServerException.FileNotFound
        requireSuccess(response)
        return response.body
    }

    fun uploadFile(serverUrl: String, token: String, fileId: String, name: String, archive: ByteArray): String {
        val encodedName = encodeURIComponent(name)
        val response = request(
            serverUrl, "/sync/upload-user-file", "POST",
            actualHeaders(token) + mapOf(
                "X-ACTUAL-FILE-ID" to fileId,
                "X-ACTUAL-NAME" to encodedName,
                "X-ACTUAL-FORMAT" to "2",
                "Content-Type" to "application/encrypted-file",
            ),
            archive,
        )
        checkAuthorization(response)
        requireSuccess(response)
        val json = response.json()
        if (json.optString("status") != "ok") throw ActualServerException.InvalidResponse
        return json.optString("groupId").takeIf(String::isNotBlank)
            ?: throw ActualServerException.InvalidResponse
    }

    /**
     * Ends [token]'s session on the server like Actual 26.11's sign-out (`POST /account/logout` with
     * `{ token }`, five second timeout). Best effort: signing out locally must work offline and against
     * older servers, so a failure is never thrown. Returns whether the server answered at all (any HTTP
     * status, e.g. 404 from a server without the endpoint), so a caller can stop trying other addresses.
     */
    fun logout(serverUrl: String, token: String): Boolean = try {
        val body = JSONObject().put("token", token).toString().encodeToByteArray()
        request(
            serverUrl, "/account/logout", "POST", mapOf("Content-Type" to "application/json"), body,
            readTimeoutMillis = LOGOUT_TIMEOUT_MILLIS,
        )
        true
    } catch (_: Exception) {
        false
    }

    fun deleteFile(serverUrl: String, token: String, fileId: String) {
        val body = JSONObject().put("token", token).put("fileId", fileId).toString().encodeToByteArray()
        val response = request(
            serverUrl, "/sync/delete-user-file", "POST",
            actualHeaders(token) + ("Content-Type" to "application/json"), body,
        )
        checkAuthorization(response)
        if (response.status == 400 && response.body.decodeToString() == "file-not-found") {
            throw ActualServerException.FileNotFound
        }
        requireSuccess(response)
    }

    /**
     * Renames the server's copy of a budget file, as Actual's client does when the budget name is saved
     * (`saveMetadataPrefs` in loot-core `server/preferences/app.ts`). A missing file is
     * `400 file-not-found` and someone else's file is `403 file-access-not-allowed`.
     */
    fun updateFileName(serverUrl: String, token: String, fileId: String, name: String) {
        val body = JSONObject().put("token", token).put("fileId", fileId).put("name", name).toString().encodeToByteArray()
        val response = request(
            serverUrl, "/sync/update-user-filename", "POST",
            actualHeaders(token) + ("Content-Type" to "application/json"), body,
        )
        checkAuthorization(response)
        if (response.status == 400 && response.body.decodeToString().trim() == "file-not-found") {
            throw ActualServerException.FileNotFound
        }
        requireSuccess(response)
    }

    fun getFileInfo(serverUrl: String, token: String, fileId: String): ActualFileInfo {
        val response = request(serverUrl, "/sync/get-user-file-info", "GET", actualHeaders(token) + ("X-ACTUAL-FILE-ID" to fileId))
        checkAuthorization(response)
        // Actual answers a missing or deleted file with 400 {reason: "file-not-found"}.
        if (response.status == 400 || response.status == 404) throw ActualServerException.FileNotFound
        requireSuccess(response)
        val root = response.json()
        val data = if (root.optString("status") == "ok") root.optJSONObject("data") else null
            ?: throw ActualServerException.FileNotFound
        val encryption = data.optJSONObject("encryptMeta")?.let {
            FileEncryptionMetadata(it.getString("keyId"), it.optionalString("algorithm"), it.optionalString("iv"), it.optionalString("authTag"))
        }
        return ActualFileInfo(data.getString("fileId"), data.optionalString("groupId"), data.getString("name"), data.optInt("deleted", 0) != 0, encryption)
    }

    fun getKeyInfo(serverUrl: String, token: String, fileId: String): ServerKeyInfo {
        val body = JSONObject().put("token", token).put("fileId", fileId).toString().encodeToByteArray()
        val response = request(serverUrl, "/sync/user-get-key", "POST", actualHeaders(token) + ("Content-Type" to "application/json"), body)
        checkAuthorization(response)
        requireSuccess(response)
        val root = response.json()
        val data = if (root.optString("status") == "ok") root.optJSONObject("data") else null
            ?: throw ActualServerException.InvalidResponse
        return ServerKeyInfo(data.getString("id"), data.getString("salt"), data.optionalString("test"))
    }

    fun postSync(serverUrl: String, token: String, requestData: ByteArray): ByteArray {
        val response = request(
            serverUrl, "/sync/sync", "POST",
            actualHeaders(token) + ("Content-Type" to "application/actual-sync"), requestData,
        )
        checkAuthorization(response)
        // Actual reports why it refused a sync as a 4xx reason; 5xx, 408 and 429 stay retryable HTTP errors.
        if (response.status in 400..499 && response.status != 408 && response.status != 429) {
            syncRejectionReason(response.body)?.let { throw ActualServerException.SyncRejected(it) }
        }
        requireSuccess(response)
        return response.body
    }

    /** Downloads Actual's normalized server-hosted SimpleFIN feed. */
    fun downloadSimpleFinTransactions(
        serverUrl: String,
        token: String,
        accountIds: List<String>,
        startDates: List<String>,
    ): List<BankSyncDownload> {
        require(accountIds.isNotEmpty() && accountIds.size == startDates.size)
        val body = JSONObject()
            .put("accountId", org.json.JSONArray(accountIds))
            .put("startDate", org.json.JSONArray(startDates))
            .toString().encodeToByteArray()
        val response = request(
            serverUrl, "/simplefin/transactions", "POST",
            actualHeaders(token) + ("Content-Type" to "application/json"), body,
            readTimeoutMillis = BANK_SYNC_READ_TIMEOUT_MILLIS,
        )
        checkAuthorization(response)
        if (response.status in setOf(404, 405, 501)) {
            throw IllegalStateException("This Actual server does not support SimpleFIN bank sync.")
        }
        requireSuccess(response)
        return parseSimpleFinDownloads(response.json(), accountIds)
    }

    /** Stores an admin-managed provider secret (e.g. `simplefin_token`, `gocardless_secretId`) on the server. */
    fun setSecret(serverUrl: String, token: String, name: String, value: String, fileId: String? = null) {
        val body = JSONObject().put("name", name).put("value", value).toString().encodeToByteArray()
        val response = request(
            serverUrl, "/secret/", "POST",
            actualHeaders(token) + fileIdHeader(fileId) + ("Content-Type" to "application/json"), body,
        )
        if (response.status == 403) {
            // Per-budget secrets need access to the file; global ones need an admin.
            error(if (fileId != null) "You don't have permission to configure bank sync for this budget."
                else "You must be an admin on this server to configure bank sync.")
        }
        checkAuthorization(response)
        requireSuccess(response)
    }

    fun simpleFinStatus(serverUrl: String, token: String): Boolean =
        providerConfigured(serverUrl, token, "/simplefin/status")

    fun goCardlessStatus(serverUrl: String, token: String): Boolean =
        providerConfigured(serverUrl, token, "/gocardless/status")

    private fun fileIdHeader(fileId: String?): Map<String, String> =
        if (fileId.isNullOrBlank()) emptyMap() else mapOf("X-Actual-File-Id" to fileId)

    private fun providerConfigured(
        serverUrl: String, token: String, path: String, extraHeaders: Map<String, String> = emptyMap(),
    ): Boolean {
        val response = request(serverUrl, path, "POST", actualHeaders(token) + extraHeaders)
        checkAuthorization(response)
        if (response.status in setOf(404, 405, 501)) return false
        requireSuccess(response)
        return response.json().optJSONObject("data")?.optBoolean("configured", false) ?: false
    }

    fun simpleFinAccounts(serverUrl: String, token: String): SimpleFinAccountsResult {
        val response = request(serverUrl, "/simplefin/accounts", "POST", actualHeaders(token))
        checkAuthorization(response)
        requireSuccess(response)
        val data = response.json().optJSONObject("data") ?: throw ActualServerException.InvalidResponse
        data.optString("error_code").takeIf(String::isNotBlank)?.let {
            return SimpleFinAccountsResult.Error(data.optString("reason", "SimpleFIN error ($it)."))
        }
        val accounts = data.optJSONArray("accounts") ?: return SimpleFinAccountsResult.Available(emptyList())
        return SimpleFinAccountsResult.Available(buildList {
            for (index in 0 until accounts.length()) {
                val item = accounts.optJSONObject(index) ?: continue
                val id = item.optString("id").takeIf(String::isNotBlank) ?: continue
                val org = item.optJSONObject("org")
                add(SimpleFinAccount(
                    id, item.optString("name", id), org?.optionalString("name"),
                    orgDomain = org?.optionalString("domain"), orgId = org?.optionalString("id"),
                ))
            }
        })
    }

    fun goCardlessInstitutions(serverUrl: String, token: String, country: String): List<GoCardlessInstitution> {
        val body = JSONObject().put("country", country).toString().encodeToByteArray()
        val response = request(
            serverUrl, "/gocardless/get-banks", "POST",
            actualHeaders(token) + ("Content-Type" to "application/json"), body,
        )
        checkAuthorization(response)
        requireSuccess(response)
        val data = response.json().optJSONArray("data") ?: return emptyList()
        return buildList {
            for (index in 0 until data.length()) {
                val item = data.optJSONObject(index) ?: continue
                val id = item.optString("id").takeIf(String::isNotBlank) ?: continue
                add(GoCardlessInstitution(id, item.optString("name", id), item.optInt("transaction_total_days", 0).takeIf { it > 0 }))
            }
        }
    }

    /** Starts a GoCardless bank authorization. Open [GoCardlessWebToken.link] in a browser for the user to complete it. */
    fun goCardlessCreateWebToken(
        serverUrl: String, token: String, institutionId: String, origin: String, returnToApp: Boolean = true,
    ): GoCardlessWebToken {
        // `returnToApp` (upstream #9599) ends the browser flow on a page that reopens the app; older servers ignore it.
        val body = JSONObject().put("institutionId", institutionId).put("origin", origin).put("returnToApp", returnToApp)
            .toString().encodeToByteArray()
        val response = request(
            serverUrl, "/gocardless/create-web-token", "POST",
            actualHeaders(token) + ("Content-Type" to "application/json"), body,
        )
        checkAuthorization(response)
        requireSuccess(response)
        val data = response.json().optJSONObject("data") ?: throw ActualServerException.InvalidResponse
        val link = data.optString("link").takeIf(String::isNotBlank) ?: throw ActualServerException.InvalidResponse
        val requisitionId = data.optString("requisitionId").takeIf(String::isNotBlank) ?: throw ActualServerException.InvalidResponse
        return GoCardlessWebToken(link, requisitionId)
    }

    /** Call after the user returns from authorizing their bank, to check whether accounts are ready to link. */
    fun goCardlessAccounts(serverUrl: String, token: String, requisitionId: String): GoCardlessAccountsResult {
        val body = JSONObject().put("requisitionId", requisitionId).toString().encodeToByteArray()
        val response = request(
            serverUrl, "/gocardless/get-accounts", "POST",
            actualHeaders(token) + ("Content-Type" to "application/json"), body,
        )
        checkAuthorization(response)
        requireSuccess(response)
        val root = response.json()
        root.optString("requisitionStatus").takeIf(String::isNotBlank)?.let {
            return GoCardlessAccountsResult.Pending(it)
        }
        val data = root.optJSONObject("data") ?: throw ActualServerException.InvalidResponse
        data.optString("error_code").takeIf(String::isNotBlank)?.let {
            return GoCardlessAccountsResult.Error(data.optString("reason", "GoCardless error ($it)."))
        }
        val accounts = data.optJSONArray("accounts") ?: return GoCardlessAccountsResult.Available(emptyList())
        return GoCardlessAccountsResult.Available(buildList {
            for (index in 0 until accounts.length()) {
                val item = accounts.optJSONObject(index) ?: continue
                val id = item.optString("account_id", item.optString("id")).takeIf(String::isNotBlank) ?: continue
                add(GoCardlessAccount(
                    id, item.optionalString("iban"), item.optionalString("name") ?: item.optionalString("displayName"),
                    item.optionalString("institution_id"),
                    institutionName = item.optionalString("institution")
                        ?: item.optJSONObject("institution")?.optionalString("name"),
                ))
            }
        })
    }

    /** Deletes a GoCardless requisition no account uses any more, as Actual's `unlinkAccount` does. */
    fun goCardlessRemoveAccount(serverUrl: String, token: String, requisitionId: String) {
        val body = JSONObject().put("requisitionId", requisitionId).toString().encodeToByteArray()
        val response = request(
            serverUrl, "/gocardless/remove-account", "POST",
            actualHeaders(token) + ("Content-Type" to "application/json"), body,
        )
        checkAuthorization(response)
        requireSuccess(response)
    }

    /** Downloads Actual's normalized GoCardless feed for a single linked account. */
    fun downloadGoCardlessTransactions(
        serverUrl: String, token: String, requisitionId: String, accountId: String,
        startDate: String, includeBalance: Boolean,
    ): BankSyncDownload {
        // Like Actual's client: no end date, and balances only for an account's first sync.
        val body = JSONObject().put("requisitionId", requisitionId).put("accountId", accountId)
            .put("startDate", startDate).put("includeBalance", includeBalance).toString().encodeToByteArray()
        val response = request(
            serverUrl, "/gocardless/transactions", "POST",
            actualHeaders(token) + ("Content-Type" to "application/json"), body,
            readTimeoutMillis = BANK_SYNC_READ_TIMEOUT_MILLIS,
        )
        checkAuthorization(response)
        if (response.status in setOf(404, 405, 501)) {
            throw IllegalStateException("This Actual server does not support GoCardless bank sync.")
        }
        requireSuccess(response)
        return parseSingleBankSyncDownload(response.json(), accountId)
    }

    fun enableBankingStatus(serverUrl: String, token: String): Boolean =
        providerConfigured(serverUrl, token, "/enablebanking/status")

    /**
     * Sends the Enable Banking Application ID and private key to the server, which validates them
     * against Enable Banking before storing them (`/enablebanking/configure`). They aren't kept here.
     */
    fun enableBankingConfigure(serverUrl: String, token: String, applicationId: String, secretKey: String) {
        val body = JSONObject().put("applicationId", applicationId).put("secretKey", secretKey)
            .toString().encodeToByteArray()
        val response = request(
            serverUrl, "/enablebanking/configure", "POST",
            actualHeaders(token) + ("Content-Type" to "application/json"), body,
        )
        checkAuthorization(response)
        if (response.status in setOf(404, 405, 501)) {
            throw IllegalStateException("This Actual server doesn't support Enable Banking. Update it and turn on Enable Banking there.")
        }
        requireSuccess(response)
        val data = response.json().optJSONObject("data") ?: throw ActualServerException.InvalidResponse
        data.optionalString("error_code")?.let {
            error(data.optionalString("error_type") ?: "Enable Banking rejected these credentials ($it).")
        }
        if (!data.optBoolean("configured", false)) throw ActualServerException.InvalidResponse
    }

    fun enableBankingBanks(serverUrl: String, token: String, country: String): List<EnableBankingBank> {
        val body = JSONObject().put("country", country).toString().encodeToByteArray()
        val response = request(
            serverUrl, "/enablebanking/aspsps", "POST",
            actualHeaders(token) + ("Content-Type" to "application/json"), body,
        )
        checkAuthorization(response)
        requireSuccess(response)
        val root = response.json()
        root.optJSONObject("data")?.optionalString("error")?.let { error(it) }
        val data = root.optJSONArray("data") ?: return emptyList()
        return buildList {
            for (index in 0 until data.length()) {
                val item = data.optJSONObject(index) ?: continue
                val name = item.optString("name").takeIf(String::isNotBlank) ?: continue
                val psuTypes = item.optJSONArray("psu_types")?.let { types ->
                    (0 until types.length()).mapNotNull { types.optString(it).takeIf(String::isNotBlank) }
                }.orEmpty()
                add(EnableBankingBank(
                    name, item.optString("country", country),
                    item.optInt("maximum_consent_validity", 0).takeIf { it > 0 }, psuTypes,
                ))
            }
        }.sortedBy { it.name.lowercase() }
    }

    /** Starts a bank authorization. Open [EnableBankingAuthStart.url] in a browser, then call [enableBankingPollAuth]. */
    fun enableBankingStartAuth(
        serverUrl: String, token: String, bank: EnableBankingBank, redirectUrl: String, psuType: String = "personal",
        returnToApp: Boolean = true,
    ): EnableBankingAuthStart {
        val body = JSONObject()
            .put("aspsp", JSONObject().put("name", bank.name).put("country", bank.country))
            .put("redirectUrl", redirectUrl)
            .put("psuType", psuType)
            // Upstream #9599: the server's last page reopens the app (older servers ignore this).
            .put("returnToApp", returnToApp)
            .apply { bank.maxConsentValiditySeconds?.let { put("maxConsentValidity", it) } }
            .toString().encodeToByteArray()
        val response = request(
            serverUrl, "/enablebanking/start-auth", "POST",
            actualHeaders(token) + ("Content-Type" to "application/json"), body,
        )
        checkAuthorization(response)
        requireSuccess(response)
        val data = response.json().optJSONObject("data") ?: throw ActualServerException.InvalidResponse
        (data.optionalString("error") ?: data.optionalString("error_type"))?.let { error(it) }
        val url = data.optionalString("url") ?: throw ActualServerException.InvalidResponse
        val state = data.optionalString("state") ?: throw ActualServerException.InvalidResponse
        return EnableBankingAuthStart(url, state)
    }

    /**
     * Waits (up to the server's 5 minutes) for the user to finish authorizing the bank in the browser,
     * then returns the accounts the bank granted. Run it off the main thread; it blocks.
     */
    fun enableBankingPollAuth(serverUrl: String, token: String, state: String): EnableBankingAuthResult {
        val body = JSONObject().put("state", state).toString().encodeToByteArray()
        val response = request(
            serverUrl, "/enablebanking/poll-auth", "POST",
            actualHeaders(token) + ("Content-Type" to "application/json"), body,
            readTimeoutMillis = ENABLE_BANKING_POLL_TIMEOUT_MILLIS,
        )
        checkAuthorization(response)
        requireSuccess(response)
        return parseEnableBankingAuth(response.json())
    }

    internal fun parseEnableBankingAuth(root: JSONObject): EnableBankingAuthResult {
        val data = root.optJSONObject("data") ?: throw ActualServerException.InvalidResponse
        (data.optionalString("error") ?: data.optionalString("error_type"))?.let {
            return EnableBankingAuthResult.Error(it)
        }
        val accounts = data.optJSONArray("accounts") ?: return EnableBankingAuthResult.Available(emptyList())
        return EnableBankingAuthResult.Available(buildList {
            for (index in 0 until accounts.length()) {
                val item = accounts.optJSONObject(index) ?: continue
                val id = item.optionalString("account_id") ?: continue
                add(EnableBankingAccount(
                    accountId = id,
                    name = item.optionalString("name") ?: item.optionalString("iban") ?: id,
                    institution = item.optionalString("institution") ?: "Unknown",
                    iban = item.optionalString("iban"),
                ))
            }
        })
    }

    /** Downloads Actual's normalized Enable Banking feed for a single linked account. */
    fun downloadEnableBankingTransactions(
        serverUrl: String, token: String, accountId: String, startDate: String, importPending: Boolean = true,
    ): BankSyncDownload {
        // Upstream #9549: the account's "import pending" setting goes to the server, which then
        // leaves pending rows out of the feed (and out of the opening balance it works out).
        val body = JSONObject().put("accountId", accountId).put("startDate", startDate).put("importPending", importPending)
            .toString().encodeToByteArray()
        val response = request(
            serverUrl, "/enablebanking/transactions", "POST",
            actualHeaders(token) + ("Content-Type" to "application/json"), body,
            readTimeoutMillis = BANK_SYNC_READ_TIMEOUT_MILLIS,
        )
        checkAuthorization(response)
        if (response.status in setOf(404, 405, 501)) {
            throw IllegalStateException("This Actual server does not support Enable Banking bank sync.")
        }
        requireSuccess(response)
        return parseSingleBankSyncDownload(response.json(), accountId)
    }

    /** [fileId] also finds credentials stored for that budget file (`X-Actual-File-Id`). */
    fun pluggyAiStatus(serverUrl: String, token: String, fileId: String? = null): Boolean =
        providerConfigured(serverUrl, token, "/pluggyai/status", fileIdHeader(fileId))

    fun akahuStatus(serverUrl: String, token: String): Boolean =
        providerConfigured(serverUrl, token, "/akahu/status")

    /** Lists the accounts of the Pluggy.ai items the server has credentials for (`/pluggyai/accounts`). */
    fun pluggyAiAccounts(serverUrl: String, token: String, fileId: String? = null): ProviderAccountsResult =
        providerAccounts(serverUrl, token, "/pluggyai/accounts", "Pluggy.ai", ::parsePluggyAiAccounts, fileIdHeader(fileId))

    /** Lists the accounts of the Akahu user the server has tokens for (`/akahu/accounts`). */
    fun akahuAccounts(serverUrl: String, token: String): ProviderAccountsResult =
        providerAccounts(serverUrl, token, "/akahu/accounts", "Akahu", ::parseAkahuAccounts)

    private fun providerAccounts(
        serverUrl: String, token: String, path: String, provider: String,
        parse: (JSONObject) -> ProviderAccountsResult,
        extraHeaders: Map<String, String> = emptyMap(),
    ): ProviderAccountsResult {
        val response = request(
            serverUrl, path, "POST", actualHeaders(token) + extraHeaders,
            readTimeoutMillis = BANK_SYNC_READ_TIMEOUT_MILLIS,
        )
        checkAuthorization(response)
        if (response.status in setOf(404, 405, 501)) {
            throw IllegalStateException("This Actual server does not support $provider bank sync.")
        }
        // Actual's server answers `{status: 'error'|'ok', data: {error}}` for provider failures.
        if (response.status == 400) {
            val reason = runCatching { JSONObject(response.body.decodeToString()) }.getOrNull()
                ?.let { it.optionalString("details") ?: it.optionalString("reason") }
            if (reason != null) return ProviderAccountsResult.Error(reason)
        }
        requireSuccess(response)
        return parse(response.json())
    }

    internal fun parsePluggyAiAccounts(root: JSONObject): ProviderAccountsResult {
        providerError(root)?.let { return ProviderAccountsResult.Error(it) }
        val accounts = root.optJSONObject("data")?.optJSONArray("accounts")
            ?: return ProviderAccountsResult.Available(emptyList())
        return ProviderAccountsResult.Available(buildList {
            for (index in 0 until accounts.length()) {
                val item = accounts.optJSONObject(index) ?: continue
                val id = item.optionalString("id") ?: continue
                val name = item.optionalString("name") ?: id
                val isBank = item.optString("type") == "BANK"
                // Desktop Actual labels an account "<name> - <tax number | owner>".
                val holder = item.optionalString(if (isBank) "taxNumber" else "owner")
                val bankData = item.optJSONObject("bankData")
                val balance = if (isBank) {
                    (bankData?.optDouble("automaticallyInvestedBalance", 0.0) ?: 0.0) +
                        (bankData?.optDouble("closingBalance", 0.0) ?: 0.0)
                } else item.optDouble("balance").takeIf { it.isFinite() }
                add(ProviderAccount(
                    id = id, name = if (holder != null) "${name.trim()} - $holder" else name.trim(),
                    institution = name, bankId = id, balance = balance,
                ))
            }
        })
    }

    internal fun parseAkahuAccounts(root: JSONObject): ProviderAccountsResult {
        providerError(root)?.let { return ProviderAccountsResult.Error(it) }
        val accounts = root.optJSONObject("data")?.optJSONArray("accounts")
            ?: return ProviderAccountsResult.Available(emptyList())
        return ProviderAccountsResult.Available(buildList {
            for (index in 0 until accounts.length()) {
                val item = accounts.optJSONObject(index) ?: continue
                val id = item.optionalString("_id") ?: continue
                val connection = item.optJSONObject("connection")
                // Desktop Actual uses the connection's name as both the institution and `bank_id`.
                val connectionName = connection?.optionalString("name")
                add(ProviderAccount(
                    id = id, name = item.optionalString("name") ?: id,
                    institution = connectionName, bankId = connectionName ?: connection?.optionalString("_id"),
                    balance = item.optJSONObject("balance")?.optDouble("current")?.takeIf { it.isFinite() },
                ))
            }
        })
    }

    /** A provider failure: `data.error`, or the top-level `reason` of an `error_code` answer. */
    private fun providerError(root: JSONObject): String? {
        val data = root.optJSONObject("data")
        return data?.optionalString("error") ?: data?.optionalString("reason")
            ?: if (root.optString("status") == "error") root.optionalString("reason") else null
    }

    /** Downloads Actual's normalized Pluggy.ai feed for a single linked account. */
    fun downloadPluggyAiTransactions(
        serverUrl: String, token: String, accountId: String, startDate: String, fileId: String? = null,
    ): BankSyncDownload = downloadSingleAccount(
        serverUrl, token, "/pluggyai/transactions", "Pluggy.ai", accountId, startDate, fileIdHeader(fileId),
    )

    /** Downloads Actual's normalized Akahu feed for a single linked account. */
    fun downloadAkahuTransactions(
        serverUrl: String, token: String, accountId: String, startDate: String,
    ): BankSyncDownload = downloadSingleAccount(serverUrl, token, "/akahu/transactions", "Akahu", accountId, startDate)

    private fun downloadSingleAccount(
        serverUrl: String, token: String, path: String, provider: String, accountId: String, startDate: String,
        extraHeaders: Map<String, String> = emptyMap(),
    ): BankSyncDownload {
        val body = JSONObject().put("accountId", accountId).put("startDate", startDate)
            .toString().encodeToByteArray()
        val response = request(
            serverUrl, path, "POST",
            actualHeaders(token) + extraHeaders + ("Content-Type" to "application/json"), body,
            readTimeoutMillis = BANK_SYNC_READ_TIMEOUT_MILLIS,
        )
        checkAuthorization(response)
        if (response.status in setOf(404, 405, 501)) {
            throw IllegalStateException("This Actual server does not support $provider bank sync.")
        }
        requireSuccess(response)
        return parseSingleBankSyncDownload(response.json(), accountId)
    }

    private fun authenticatedGet(serverUrl: String, path: String, token: String): ActualHttpResponse {
        val response = request(serverUrl, path, "GET", actualHeaders(token))
        checkAuthorization(response)
        requireSuccess(response)
        return response
    }

    private fun request(
        serverUrl: String,
        path: String,
        method: String,
        headers: Map<String, String> = emptyMap(),
        body: ByteArray? = null,
        readTimeoutMillis: Int? = null,
    ): ActualHttpResponse {
        val started = System.nanoTime()
        fun elapsedMillis() = (System.nanoTime() - started) / 1_000_000
        // Diagnostics get the method, the path's shape, the status and the timing only (#225).
        return try {
            transport.execute(
                ActualHttpRequest(
                    URL(normalizeServerUrl(serverUrl) + path), method,
                    mapOf("Accept" to "application/json") + customHeaders + headers, body, readTimeoutMillis,
                ),
            ).also { DiagnosticsLog.http(method, path, it.status, elapsedMillis()) }
        } catch (error: Exception) {
            DiagnosticsLog.http(method, path, null, elapsedMillis(), error)
            throw error
        }
    }

    private fun actualHeaders(token: String) = mapOf("X-ACTUAL-TOKEN" to token)

    internal fun parseSimpleFinDownloads(root: JSONObject, accountIds: List<String>): List<BankSyncDownload> {
        val data = root.optJSONObject("data") ?: throw ActualServerException.InvalidResponse
        data.optString("error_code").takeIf(String::isNotBlank)?.let {
            throw BankSyncProviderException(data.optString("reason", "Bank sync failed ($it)."), bankSyncStatus(it))
        }
        val errors = data.optJSONObject("errors")
        return accountIds.mapNotNull { accountId ->
            val account = data.optJSONObject(accountId)
            val accountErrors = errors?.optJSONArray(accountId)
            val firstError = accountErrors?.optJSONObject(0)
            if (account == null && firstError == null) return@mapNotNull null
            val status = firstError?.optString("error_code")?.let(::bankSyncStatus) ?: "ok"
            // Actual's `simpleFinBatchSync` imports nothing for an account the batch reports an error for.
            val transactions = if (firstError != null) emptyList()
                else parseBankSyncRows(account?.optJSONObject("transactions")?.optJSONArray("all"))
            BankSyncDownload(accountId, transactions, status,
                firstError?.optString("reason")?.takeIf(String::isNotBlank),
                balanceCents = account?.startingBalance().takeIf { firstError == null })
        }
    }

    /** A single-account normalized bank-sync response, e.g. GoCardless's `/transactions`. */
    internal fun parseSingleBankSyncDownload(root: JSONObject, accountId: String): BankSyncDownload {
        val data = root.optJSONObject("data") ?: throw ActualServerException.InvalidResponse
        data.optString("error_code").takeIf(String::isNotBlank)?.let {
            return BankSyncDownload(accountId, emptyList(), bankSyncStatus(it), data.optString("reason", "Bank sync failed ($it)."))
        }
        // Pluggy.ai, Akahu and Enable Banking report a failed feed as `data.error` (Actual throws a
        // `Connection` BankSyncError), which must not read as an empty, successful download.
        data.optionalString("error")?.let { return BankSyncDownload(accountId, emptyList(), "failed", it) }
        return BankSyncDownload(
            accountId, parseBankSyncRows(data.optJSONObject("transactions")?.optJSONArray("all")), "ok",
            balanceCents = data.startingBalance(),
        )
    }

    /**
     * Actual's `normalizeBankSyncTransactions` field rules: `booked` absent means pending, the
     * amount is `transactionAmount.amount` (or `amount`) rounded like `amountToInteger`, and a row
     * without an id is still imported. Rows without a date are skipped (Actual rejects them).
     */
    private fun parseBankSyncRows(all: org.json.JSONArray?): List<BankSyncTransaction> = buildList {
        if (all == null) return@buildList
        for (index in 0 until all.length()) {
            val item = all.optJSONObject(index) ?: continue
            val date = item.optionalString("date")?.replace("-", "")?.toIntOrNull() ?: continue
            val amountText = item.optionalString("amount")
                ?: item.optJSONObject("transactionAmount")?.optionalString("amount")
            val amount = amountText?.toDoubleOrNull()?.takeIf { it.isFinite() }?.let(::amountToInteger) ?: continue
            add(BankSyncTransaction(
                financialId = item.optionalString("transactionId"),
                date = date,
                amountCents = amount,
                payeeName = if (item.isNull("payeeName")) "" else item.optString("payeeName"),
                notes = if (item.isNull("notes")) null else item.optString("notes"),
                booked = item.optBoolean("booked", false),
                internalTransactionId = item.optionalString("internalTransactionId"),
                rawJson = item.toString(),
                amountText = item.optJSONObject("transactionAmount")?.optionalString("amount"),
            ))
        }
    }

    /** The server's integer-cent `startingBalance`, or null when it sent none. */
    private fun JSONObject.startingBalance(): Long? =
        if (has("startingBalance") && !isNull("startingBalance")) optDouble("startingBalance").takeIf { it.isFinite() }?.let { Math.round(it) }
        else null

    /** loot-core `amountToInteger`: `Math.round(amount * 100)` on a double, rounding halves up. */
    private fun amountToInteger(amount: Double): Long = kotlin.math.floor(amount * 100 + 0.5).toLong()

    private fun bankSyncStatus(code: String): String = when (code) {
        "ITEM_LOGIN_REQUIRED", "INVALID_ACCESS_TOKEN" -> "reauth-required"
        "ACCOUNT_NEEDS_ATTENTION" -> "attention-required"
        "RATE_LIMIT_EXCEEDED" -> "rate-limit-exceeded"
        "TIMED_OUT" -> "timed-out"
        "SERVER_DOWN" -> "server-down"
        "ACCOUNT_MISSING" -> "account-missing"
        else -> "failed"
    }
    private fun checkAuthorization(response: ActualHttpResponse) {
        if (response.status == 401 && isRejectedSession(response.body)) throw ActualServerException.SessionExpired
        if (response.status == 403 && response.body.decodeToString().trim() == "file-access-not-allowed") {
            throw ActualServerException.FileAccessDenied
        }
        if (response.status == 401 || response.status == 403) throw ActualServerException.Unauthorized
    }
    private fun requireSuccess(response: ActualHttpResponse) {
        if (response.status != 200) throw ActualServerException.Http(response.status, response.body.decodeToString())
    }

    /**
     * Actual's `/account/login` reports errors as `400 {reason}`, header-auth errors as
     * `200 {status:"error", reason}`, and its rate limit as `429 {reason:"too-many-requests"}`.
     */
    private fun checkLogin(response: ActualHttpResponse, fallbackReason: String) {
        if (response.status !in setOf(200, 400, 401, 429)) requireSuccess(response)
        val json = runCatching { JSONObject(response.body.decodeToString()) }.getOrNull()
        if (response.status == 200) {
            if (json == null) throw ActualServerException.InvalidResponse
            if (json.optString("status") == "ok") return
        }
        val reason = json?.optString("reason")?.takeIf(String::isNotBlank)
            ?: if (response.status == 429) "too-many-requests" else fallbackReason
        throw ActualServerException.LoginRejected(reason)
    }
    private fun ActualHttpResponse.json(): JSONObject = try {
        JSONObject(body.decodeToString())
    } catch (_: Exception) {
        throw ActualServerException.InvalidResponse
    }
}

private fun encodeURIComponent(value: String): String = buildString {
    val unreserved = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_.!~*'()"
    value.encodeToByteArray().forEach { byte ->
        val code = byte.toInt() and 0xff
        val character = code.toChar()
        if (character in unreserved) append(character) else append("%%%02X".format(code))
    }
}

private fun JSONObject.optionalString(key: String): String? =
    if (has(key) && !isNull(key)) optString(key).takeIf(String::isNotBlank) else null

/**
 * Actual's session check answers 401 with `token-expired`, or `unauthorized` + `token-not-found` for
 * a token it no longer knows. Its client treats both as an expired session (`getServerErrorReason`).
 */
internal fun isRejectedSession(body: ByteArray): Boolean = runCatching {
    val json = JSONObject(body.decodeToString())
    val reason = json.optString("reason")
    reason == "token-expired" || (reason == "unauthorized" && json.optString("details") == "token-not-found")
}.getOrDefault(false)

/**
 * Actual's `/sync` sends its reason as plain text (`file-has-reset`, `file-not-found`, …) or as JSON
 * `{reason, details}`. Anything that isn't a reason code, such as a proxy's HTML page, returns null.
 * A rejected session (401) is classified earlier by `checkAuthorization`.
 */
internal fun syncRejectionReason(body: ByteArray): String? {
    val text = body.decodeToString().trim()
    val reason = if (text.startsWith("{")) {
        runCatching { JSONObject(text).optString("reason") }.getOrNull() ?: return null
    } else {
        text
    }
    return reason.takeIf { SYNC_REASON_PATTERN.matches(it) }
}

private val SYNC_REASON_PATTERN = Regex("[a-z][a-z0-9-]{0,63}")

/** Actionable text for Actual's `/sync` rejection reasons; local data is never touched for any of them. */
internal fun syncRejectionMessage(reason: String): String = when (reason) {
    "file-has-reset" ->
        "This budget's sync was reset in Actual. Syncing is paused and this device's copy is unchanged. " +
            "Choose Back up and re-download to save a backup and fetch the server's copy; " +
            "changes here that haven't synced won't carry over."
    "file-has-new-key" ->
        "This budget's encryption key was changed in Actual. Syncing is paused and this device's copy is unchanged. " +
            "Choose Back up and re-download, enter the new password, and Groschen saves a backup and fetches the server's copy; " +
            "changes here that haven't synced won't carry over."
    "file-old-version", "file-needs-upload" ->
        "The server's copy of this budget needs attention. Open it in Actual's web app and follow its sync " +
            "prompt, then sync again. Your local changes are kept."
    "file-key-mismatch" ->
        "This budget's encryption key doesn't match the server's. Open it in Actual's web app to fix its " +
            "encryption, then sync again. Your local changes are kept."
    "file-not-found" ->
        "This budget is no longer on the server. It may have been deleted. Your local copy is unchanged."
    "clock-drift" ->
        "The server refused changes from this device because their timestamps are more than 5 minutes ahead " +
            "of the server's clock, which happens when a device clock was set ahead while editing. Turn on " +
            "automatic date and time in Android settings on every device that edits this budget, then sync " +
            "again. Syncing is paused and your local changes are kept."
    "invalid-timestamp" ->
        "The server refused a change from this device because its timestamp could not be read. Syncing is " +
            "paused and your local changes are kept. Update Groschen and Actual's server, then sync again."
    else -> "The server refused to sync this budget ($reason). Your local changes are kept."
}

/** Actua's reason for an invalid-password answer from a server that hasn't been set up yet. */
internal const val REASON_NEEDS_BOOTSTRAP = "needs-bootstrap"

/** Readable text for Actual's `/account/login` reason codes; unknown codes are shown as-is. */
internal fun loginReasonMessage(reason: String): String = when (reason) {
    "invalid-password" -> "Incorrect server password."
    REASON_NEEDS_BOOTSTRAP ->
        "This Actual server hasn't been set up yet. Open it in a browser to create its password, then connect."
    "too-many-requests" -> "Too many sign-in attempts. Wait 15 minutes, then try again."
    "invalid-header" ->
        "This server signs in through an authentication proxy, but the proxy didn't send a password header."
    "proxy-not-trusted" -> "This server only accepts header sign-in from a trusted proxy."
    "user-not-found" -> "The server has no user for this password. Finish setting it up in Actual first."
    "Invalid redirect URL", "invalid-return-url" ->
        "The server rejected Groschen's OpenID return address. Check the server's OpenID settings."
    "openid-failed" -> "Could not start OpenID sign-in."
    else -> "Sign-in failed: $reason"
}
