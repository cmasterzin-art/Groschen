package com.azimulkabir.actua.data.network

import org.json.JSONObject

/**
 * Readers for Actual's normalized bank-sync answers, shared by the server client and by Groschen's
 * on-device Pluggy source, which builds the same answer locally.
 */
internal object BankSyncFeedParsing {
    fun singleDownload(root: JSONObject, accountId: String): BankSyncDownload {
        val data = root.optJSONObject("data") ?: throw ActualServerException.InvalidResponse
        data.optString("error_code").takeIf(String::isNotBlank)?.let {
            return BankSyncDownload(accountId, emptyList(), status(it), data.optString("reason", "Bank sync failed ($it)."))
        }
        // Pluggy.ai, Akahu and Enable Banking report a failed feed as `data.error` (Actual throws a
        // `Connection` BankSyncError), which must not read as an empty, successful download.
        data.optionalString("error")?.let { return BankSyncDownload(accountId, emptyList(), "failed", it) }
        return BankSyncDownload(
            accountId, rows(data.optJSONObject("transactions")?.optJSONArray("all")), "ok",
            balanceCents = startingBalanceOf(data),
        )
    }

    fun pluggyAccounts(root: JSONObject): ProviderAccountsResult {
        providerError(root)?.let { return ProviderAccountsResult.Error(it) }
        val accounts = root.optJSONObject("data")?.optJSONArray("accounts")
            ?: return ProviderAccountsResult.Available(emptyList())
        return ProviderAccountsResult.Available(buildList {
            for (index in 0 until accounts.length()) {
                val item = accounts.optJSONObject(index) ?: continue
                val id = item.optionalString("id") ?: continue
                val name = item.optionalString("name") ?: id
                val isBank = item.optString("type") == "BANK"
                // Desktop Actual labels an account "<name> - <tax number | owner>". Groschen leaves the tax number out:
                // the name is stored, synced and shown everywhere.
                val holder = item.optionalString("owner").takeUnless { isBank }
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

    /** A provider failure: `data.error`, or the top-level `reason` of an `error_code` answer. */
    fun providerError(root: JSONObject): String? {
        val data = root.optJSONObject("data")
        return data?.optionalString("error") ?: data?.optionalString("reason")
            ?: if (root.optString("status") == "error") root.optionalString("reason") else null
    }

    /**
     * Actual's `normalizeBankSyncTransactions` field rules: `booked` absent means pending, the
     * amount is `transactionAmount.amount` (or `amount`) rounded like `amountToInteger`, and a row
     * without an id is still imported. Rows without a date are skipped (Actual rejects them).
     */
    fun rows(all: org.json.JSONArray?): List<BankSyncTransaction> = buildList {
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
    fun startingBalanceOf(data: JSONObject): Long? =
        if (data.has("startingBalance") && !data.isNull("startingBalance")) data.optDouble("startingBalance").takeIf { it.isFinite() }?.let { Math.round(it) }
        else null

    /** loot-core `amountToInteger`: `Math.round(amount * 100)` on a double, rounding halves up. */
    fun amountToInteger(amount: Double): Long = kotlin.math.floor(amount * 100 + 0.5).toLong()

    fun status(code: String): String = when (code) {
        "ITEM_LOGIN_REQUIRED", "INVALID_ACCESS_TOKEN" -> "reauth-required"
        "ACCOUNT_NEEDS_ATTENTION" -> "attention-required"
        "RATE_LIMIT_EXCEEDED" -> "rate-limit-exceeded"
        "TIMED_OUT" -> "timed-out"
        "SERVER_DOWN" -> "server-down"
        "ACCOUNT_MISSING" -> "account-missing"
        else -> "failed"
    }
}

private fun JSONObject.optionalString(key: String): String? =
    if (has(key) && !isNull(key)) optString(key).takeIf(String::isNotBlank) else null
