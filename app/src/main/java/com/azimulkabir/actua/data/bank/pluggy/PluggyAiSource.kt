package com.azimulkabir.actua.data.bank.pluggy

import com.azimulkabir.actua.data.bank.institution.InvestedRelation
import com.azimulkabir.actua.data.network.ActualServerClient
import com.azimulkabir.actua.data.network.BankSyncDownload
import com.azimulkabir.actua.data.network.BankSyncFeedParsing
import com.azimulkabir.actua.data.network.ProviderAccountsResult
import java.time.Instant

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
    private val investmentsFailed: (bank: String, status: Int) -> String =
        { bank, status -> "Não foi possível consultar os investimentos de $bank (HTTP $status). Isso não quer dizer que não existam" },
    private val partialMessage: (bank: String) -> String = { "O Pluggy só conseguiu atualizar parte dos dados de $it" },
    /** The relation the user confirmed for a Pluggy account id, if any. */
    private val investedRelation: (accountId: String) -> InvestedRelation? = { null },
    /**
     * Ask the bank itself for each bank account's balance before reading Pluggy's copy. Only for a refresh
     * the user asked for: it spends the bank's monthly quota of balance reads.
     */
    private val liveBalances: Boolean = false,
    private val now: () -> Instant = Instant::now,
) : PluggyAiSource {
    private val items = mutableMapOf<String, PluggyItem>()

    /** Each item is asked once per sync: its linked accounts share the answer. */
    private fun item(id: String): PluggyItem = items.getOrPut(id) {
        client.item(id).also { check(it.id.equals(id, ignoreCase = true)) { "O Pluggy devolveu outra conexão." } }
    }

    private val loans = mutableMapOf<String, Result<List<org.json.JSONObject>>>()
    private val consents = mutableMapOf<String, List<org.json.JSONObject>?>()

    /** A malformed optional product is unavailable, not empty. Never swallow cancellation or transport failures. */
    private inline fun <T> optionalProduct(read: () -> T): Result<T> = try {
        Result.success(read())
    } catch (error: PluggyHttpException) {
        Result.failure(error)
    } catch (error: org.json.JSONException) {
        Result.failure(error)
    }

    /** Contracts and consents are extra, like bills: a refusal is kept and the account still syncs. */
    private fun loansOf(itemId: String) = loans.getOrPut(itemId) {
        optionalProduct { client.loans(itemId) }
    }

    private fun consentsOf(itemId: String) = consents.getOrPut(itemId) {
        optionalProduct { client.consents(itemId) }.getOrNull()
    }

    override fun accounts(): ProviderAccountsResult {
        val problems = mutableListOf<String>()
        val banksWithoutInvestments = mutableListOf<String>()
        val bankTotals = mutableMapOf<String, Long?>()
        var investmentsFound = false
        // A mistyped or deleted Item ID is named; the other banks stay listable. Refused
        // credentials and a lost connection still fail the whole listing.
        val accounts = itemIds.flatMap { itemId ->
            try {
                val item = item(itemId)
                if (item.needsRenewal(now())) {
                    problems += renewMessage(item.connectorName ?: unknownBank)
                    emptyList()
                } else {
                    val bank = item.connectorName ?: unknownBank
                    var skippedOtherItem = false
                    fun belongs(record: org.json.JSONObject): Boolean {
                        // These collections were requested for exactly one Item. Ignore any row
                        // explicitly belonging to another; detail downloads also require proof.
                        val match = record.isNull("itemId") || record.optString("itemId").equals(itemId, ignoreCase = true)
                        if (!match) skippedOtherItem = true
                        return match
                    }
                    val listed = client.accounts(itemId).filter(::belongs)
                    listed.filter { it.optString("type") != "CREDIT" }.forEach {
                        bankTotals[it.optString("id")] = PluggyFeed.accountTotalCents(it, PluggySnapshots.institution(it, item), null)
                    }
                    val investments = try {
                        client.investments(itemId).filter(::belongs).filter(PluggyInvestmentFeed::isActive).map(PluggyInvestmentFeed::asAccount)
                            .also { if (it.isEmpty() && !skippedOtherItem) banksWithoutInvestments += bank }
                    } catch (error: PluggyHttpException) {
                        // Not every connector offers investments, but a refusal is not "none": it is said.
                        problems += investmentsFailed(bank, error.status)
                        emptyList()
                    }
                    if (skippedOtherItem) problems += "O Pluggy retornou dados de outra conexão. Esses registros foram ignorados."
                    investmentsFound = investmentsFound || investments.isNotEmpty()
                    listed + investments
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
                // The shared reader adds the invested figure as Actual's client does; here the resolved total is shown.
                accounts = parsed.accounts.map { account ->
                    if (account.id in bankTotals) account.copy(balance = bankTotals[account.id]?.let { it / 100.0 }) else account
                },
                problems = problems,
                notes = if (investmentsFound) emptyList() else banksWithoutInvestments.distinct().map(noInvestments),
            )
            is ProviderAccountsResult.Error -> parsed
        }
    }

    private fun renew(accountId: String, item: PluggyItem) =
        BankSyncDownload(accountId, emptyList(), "reauth-required", renewMessage(item.connectorName ?: unknownBank))

    /**
     * After a consent ends Pluggy answers 404 for its accounts. When one of the user's items needs
     * renewal, that is the cause worth telling; otherwise the account really is gone.
     */
    private fun <T> orRenewal(accountId: String, found: (T) -> BankSyncDownload, read: () -> T): BankSyncDownload {
        val value = try {
            read()
        } catch (error: PluggyHttpException) {
            if (error.status != 404) throw error
            // A 404 does not identify its Item. With two or more Items an unrelated
            // expired consent is not evidence about this account.
            val id = itemIds.distinct().singleOrNull() ?: throw error
            val ended = try { item(id).takeIf { it.needsRenewal(now()) } } catch (_: PluggyHttpException) { null }
            if (ended == null) throw error
            return renew(accountId, ended)
        }
        return found(value)
    }

    /** What the user should know about a download Pluggy could not fully refresh; null when it did. */
    private fun staleNote(item: PluggyItem?): String? = when {
        item == null -> null
        // OUTDATED: the last refresh failed but can be retried; Pluggy still has the earlier rows.
        item.status == "OUTDATED" -> outdatedMessage(item.connectorName ?: unknownBank)
        item.executionStatus == "PARTIAL_SUCCESS" || item.staleProducts.isNotEmpty() -> partialMessage(item.connectorName ?: unknownBank)
        else -> null
    }

    // A newly configured Item/application must not adopt an old link merely because its account
    // ID is accepted by the API. Enforce membership before reading balances, movements or bills.
    private fun ownerOf(record: org.json.JSONObject, rawId: String): String? {
        if (record.optString("id") != rawId || record.isNull("itemId")) return null
        val itemId = record.optString("itemId")
        return itemId.takeIf { candidate -> candidate.isNotBlank() && itemIds.any { it.equals(candidate, ignoreCase = true) } }
    }

    private fun outsideProfile(accountId: String) = BankSyncDownload(
        accountId, emptyList(), "attention-required", "A conta não pertence aos Item IDs configurados neste perfil Pluggy.",
    )

    private fun downloadInvestment(accountId: String, startDate: String): BankSyncDownload =
        orRenewal(accountId, found@{ investment ->
            val id = accountId.removePrefix(PluggyInvestmentFeed.INVESTMENT_PREFIX)
            val owner = ownerOf(investment, id) ?: return@found outsideProfile(accountId)
            val item = item(owner)
            if (item.needsRenewal(now())) return@found renew(accountId, item)
            val movements = client.investmentTransactions(investment.optString("id"))
            val download = BankSyncFeedParsing.singleDownload(
                PluggyInvestmentFeed.transactionsResponse(investment, movements, startDate), accountId,
            )
            download.copy(
                problem = download.problem ?: staleNote(item),
                snapshot = PluggySnapshots.investment(investment, item, now().toEpochMilli()),
            )
        }) { client.investment(accountId.removePrefix(PluggyInvestmentFeed.INVESTMENT_PREFIX)) }

    override fun download(accountId: String, startDate: String): BankSyncDownload {
        if (accountId.startsWith(PluggyInvestmentFeed.INVESTMENT_PREFIX)) return downloadInvestment(accountId, startDate)
        return orRenewal(accountId, found@{ account ->
            val owner = ownerOf(account, accountId) ?: return@found outsideProfile(accountId)
            val item = item(owner)
            if (item.needsRenewal(now())) return@found renew(accountId, item)
            val institution = PluggySnapshots.institution(account, item)
            val card = account.optString("type") == "CREDIT"
            val relation = investedRelation(accountId)
            val readAt = if (liveBalances && !card) readLiveBalance(accountId, account) else null
            val balance = if (card) null else PluggyFeed.bankBalance(account, institution, relation)
            // Bills are extra: without them the card still syncs, and the panel says why they are missing.
            val bills = if (card) optionalProduct { client.bills(accountId) } else null
            val feed = PluggyFeed.transactionsResponse(
                account, client.transactions(accountId, startDate), startDate, PluggyFeed.accountTotalCents(account, institution, relation),
            )
            val download = BankSyncFeedParsing.singleDownload(feed, accountId)
            download.copy(
                problem = download.problem ?: staleNote(item),
                investedCents = PluggyFeed.investedCents(account),
                snapshot = PluggySnapshots.account(account, item, institution, balance, bills, now().toEpochMilli(),
                    if (card) null else loansOf(item.id), if (card) null else consentsOf(item.id))
                    .copy(balanceReadAt = readAt?.toEpochMilli(), productScope = client.productScope(owner, accountId)),
            )
        }) { client.account(accountId) }
    }

    /**
     * Puts the bank's current balance into [account] and returns when the bank dated it. Any refusal
     * (connector without it, quota spent, bank down) keeps the balance of the last update.
     */
    private fun readLiveBalance(accountId: String, account: org.json.JSONObject): Instant? = try {
        val live = client.liveBalance(accountId)
        val bank = account.optJSONObject("bankData") ?: org.json.JSONObject().also { account.put("bankData", it) }
        // With overdraft in use the stored balance carries an adjustment this answer does not have.
        if (!live.has("balance") || live.isNull("balance") || bank.optDouble("overdraftUsedLimit", 0.0) > 0) null else {
            account.put("balance", live.get("balance"))
            listOf("closingBalance", "automaticallyInvestedBalance").forEach { key ->
                if (live.has(key) && !live.isNull(key)) bank.put(key, live.get(key))
            }
            with(PluggyFeed) { live.optInstant("updateDateTime") } ?: now()
        }
    } catch (_: PluggyHttpException) {
        null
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

    override fun download(accountId: String, startDate: String): BankSyncDownload {
        if (PluggyProfileIds.slot(accountId) == PluggyProfileSlot.SECONDARY) {
            return BankSyncDownload(accountId, emptyList(), "attention-required", "Esse vínculo Pluggy só pode ser usado no aparelho configurado.")
        }
        return server.downloadPluggyAiTransactions(serverUrl, token, accountId, startDate, fileId)
    }
}
