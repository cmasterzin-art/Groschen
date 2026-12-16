package com.azimulkabir.actua.data.bank.pluggy

import com.azimulkabir.actua.data.network.ActualServerClient
import com.azimulkabir.actua.data.network.BankSyncDownload
import com.azimulkabir.actua.data.network.BankSyncFeedParsing
import com.azimulkabir.actua.data.network.ProviderAccountsResult

/** Where Pluggy accounts and transactions come from: straight from Pluggy on this device, or via an Actual server. */
interface PluggyAiSource {
    fun accounts(): ProviderAccountsResult

    /** [startDate] is `YYYY-MM-DD`. */
    fun download(accountId: String, startDate: String): BankSyncDownload
}

/**
 * Calls api.pluggy.ai from the device with the user's own Meu Pluggy credentials and builds the
 * same JSON an Actual server returns, so the existing reader, rules and dedup do the rest.
 */
class DevicePluggySource(
    private val client: PluggyApiClient,
    private val itemIds: List<String>,
    private val renewMessage: (bank: String) -> String = { "Renove a conexão com $it no Meu Pluggy" },
    private val unknownBank: String = "o banco",
) : PluggyAiSource {
    override fun accounts(): ProviderAccountsResult {
        val problems = mutableListOf<String>()
        val accounts = itemIds.flatMap { itemId ->
            val item = client.item(itemId)
            if (item.needsRenewal()) {
                problems += renewMessage(item.connectorName ?: unknownBank)
                emptyList()
            } else client.accounts(itemId)
        }
        if (accounts.isEmpty() && problems.isNotEmpty()) return ProviderAccountsResult.Error(problems.joinToString("\n"))
        return when (val parsed = BankSyncFeedParsing.pluggyAccounts(PluggyFeed.accountsResponse(accounts))) {
            is ProviderAccountsResult.Available -> parsed.copy(problems = problems)
            is ProviderAccountsResult.Error -> parsed
        }
    }

    override fun download(accountId: String, startDate: String): BankSyncDownload {
        val account = client.account(accountId)
        account.optString("itemId").takeIf(String::isNotBlank)?.let(client::item)?.takeIf { it.needsRenewal() }?.let { item ->
            return BankSyncDownload(accountId, emptyList(), "failed", renewMessage(item.connectorName ?: unknownBank))
        }
        val feed = PluggyFeed.transactionsResponse(account, client.transactions(accountId, startDate), startDate)
        return BankSyncFeedParsing.singleDownload(feed, accountId)
    }

    private fun PluggyItem.needsRenewal(): Boolean = status in RENEWAL_STATUSES

    private companion object {
        val RENEWAL_STATUSES = setOf("LOGIN_ERROR", "OUTDATED", "WAITING_USER_INPUT")
    }
}

/** The Actual server's Pluggy endpoints, as before. */
class ServerPluggySource(
    private val server: ActualServerClient,
    private val serverUrl: String,
    private val token: String,
    private val fileId: String?,
) : PluggyAiSource {
    override fun accounts(): ProviderAccountsResult = server.pluggyAiAccounts(serverUrl, token, fileId)

    override fun download(accountId: String, startDate: String): BankSyncDownload =
        server.downloadPluggyAiTransactions(serverUrl, token, accountId, startDate, fileId)
}
