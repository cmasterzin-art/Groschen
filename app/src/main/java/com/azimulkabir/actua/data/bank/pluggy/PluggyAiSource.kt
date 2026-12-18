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
    private val itemNotFound: (itemId: String) -> String = { "Item ID $it não encontrado no Meu Pluggy" },
    private val outdatedMessage: (bank: String) -> String = { "O Pluggy não conseguiu atualizar $it na última tentativa" },
    private val refused: (status: Int) -> String = { "O Pluggy recusou o pedido (HTTP $it)" },
    private val noInvestments: (bank: String) -> String = { "Nenhum cofrinho encontrado para $it" },
) : PluggyAiSource {
    override fun accounts(): ProviderAccountsResult {
        val problems = mutableListOf<String>()
        val listedBanks = mutableListOf<String>()
        var investmentsFound = false
        // A mistyped or deleted Item ID is named; the other banks stay listable. Refused
        // credentials and a lost connection still fail the whole listing.
        val accounts = itemIds.flatMap { itemId ->
            try {
                val item = client.item(itemId)
                if (item.needsRenewal()) {
                    problems += renewMessage(item.connectorName ?: unknownBank)
                    emptyList()
                } else {
                    val investments = investmentAccounts(itemId)
                    investmentsFound = investmentsFound || investments.isNotEmpty()
                    listedBanks += item.connectorName ?: unknownBank
                    client.accounts(itemId) + investments
                }
            } catch (error: PluggyHttpException) {
                problems += if (error.status == 404) itemNotFound(itemId) else refused(error.status)
                emptyList()
            }
        }
        if (accounts.isEmpty() && problems.isNotEmpty()) return ProviderAccountsResult.Error(problems.joinToString("\n"))
        return when (val parsed = BankSyncFeedParsing.pluggyAccounts(PluggyFeed.accountsResponse(accounts))) {
            // Spec 1b.7: say plainly when no linked bank lists a cofrinho, so a first real test can tell.
            is ProviderAccountsResult.Available -> parsed.copy(
                problems = problems,
                notes = if (investmentsFound) emptyList() else listedBanks.distinct().map(noInvestments),
            )
            is ProviderAccountsResult.Error -> parsed
        }
    }

    /** Not every connector offers investments: a refusal only leaves this item's out. */
    private fun investmentAccounts(itemId: String): List<org.json.JSONObject> = try {
        client.investments(itemId).filter(PluggyInvestmentFeed::isActive).map(PluggyInvestmentFeed::asAccount)
    } catch (_: PluggyHttpException) {
        emptyList()
    }

    private fun downloadInvestment(accountId: String, startDate: String): BankSyncDownload {
        val investment = client.investment(accountId.removePrefix(PluggyInvestmentFeed.INVESTMENT_PREFIX))
        val item = investment.optString("itemId").takeIf(String::isNotBlank)?.let(client::item)
        if (item != null && item.needsRenewal()) {
            return BankSyncDownload(accountId, emptyList(), "reauth-required", renewMessage(item.connectorName ?: unknownBank))
        }
        val movements = client.investmentTransactions(investment.optString("id"))
        val download = BankSyncFeedParsing.singleDownload(
            PluggyInvestmentFeed.transactionsResponse(investment, movements, startDate), accountId,
        )
        return if (item?.status == "OUTDATED" && download.problem == null) {
            download.copy(problem = outdatedMessage(item.connectorName ?: unknownBank))
        } else download
    }

    override fun download(accountId: String, startDate: String): BankSyncDownload {
        if (accountId.startsWith(PluggyInvestmentFeed.INVESTMENT_PREFIX)) return downloadInvestment(accountId, startDate)
        val account = client.account(accountId)
        val item = account.optString("itemId").takeIf(String::isNotBlank)?.let(client::item)
        if (item != null && item.needsRenewal()) {
            return BankSyncDownload(accountId, emptyList(), "reauth-required", renewMessage(item.connectorName ?: unknownBank))
        }
        val feed = PluggyFeed.transactionsResponse(account, client.transactions(accountId, startDate), startDate)
        val download = BankSyncFeedParsing.singleDownload(feed, accountId).copy(investedCents = PluggyFeed.investedCents(account))
        // OUTDATED: the last refresh failed but can be retried; Pluggy still has the earlier rows.
        return if (item?.status == "OUTDATED" && download.problem == null) {
            download.copy(problem = outdatedMessage(item.connectorName ?: unknownBank))
        } else download
    }

    private fun PluggyItem.needsRenewal(): Boolean = status in RENEWAL_STATUSES

    private companion object {
        /** The user has to act in Meu Pluggy (Pluggy's item statuses; OUTDATED only needs a retry). */
        val RENEWAL_STATUSES = setOf("LOGIN_ERROR", "WAITING_USER_INPUT", "WAITING_USER_ACTION")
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
