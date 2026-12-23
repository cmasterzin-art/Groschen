package com.azimulkabir.actua.data.bank

import com.azimulkabir.actua.data.bank.institution.BankPanels
import com.azimulkabir.actua.data.bank.institution.Evidence
import com.azimulkabir.actua.data.bank.institution.Institution
import com.azimulkabir.actua.data.bank.institution.Institutions
import com.azimulkabir.actua.data.bank.institution.OperationAnswers
import com.azimulkabir.actua.data.bank.institution.OperationKind
import com.azimulkabir.actua.data.bank.pluggy.PluggyInvestmentFeed
import com.azimulkabir.actua.data.budget.ActualBudgetDatabase
import com.azimulkabir.actua.data.budget.model.ActualAccountType
import com.azimulkabir.actua.data.budget.model.ActualTransaction
import java.util.concurrent.ConcurrentHashMap

/**
 * Groschen only: what kind of operation each stored Pluggy row is, the user's own answer first. Null when
 * nothing says. Every list of transactions asks for it, so a row already read is not parsed again.
 */
class BankKinds private constructor(
    private val accounts: Map<String, Pair<Boolean, Institution?>>,
    private val answers: Map<String, OperationKind>,
) {
    fun of(row: ActualTransaction): OperationKind? {
        val (card, institution) = accounts[row.accountId] ?: return null
        answers[row.id]?.let { return it }
        if (row.rawSyncedData == null) return null
        val key = listOf(row.rawSyncedData, row.amountCents, row.cleared, card, institution?.id).hashCode()
        cache[row.id]?.takeIf { it.first == key }?.let { return it.second }
        val kind = BankPanels.read(row, card, institution).takeIf { it.evidence != Evidence.NONE }?.kind
        if (cache.size > MAX_CACHED) cache.clear()
        cache[row.id] = key to kind
        return kind
    }

    companion object {
        private const val MAX_CACHED = 20_000
        private val cache = ConcurrentHashMap<String, Pair<Int, OperationKind?>>()

        /**
         * Reads the linked accounts of [db]. [institutionOf] and [isCard] are what the last sync learned;
         * without them the account's name and type say it.
         */
        fun of(
            db: ActualBudgetDatabase,
            institutionOf: (ActualBudgetDatabase.BankSyncAccount) -> Institution? = { Institutions.byName(it.name) },
            isCard: (ActualBudgetDatabase.BankSyncAccount, ActualAccountType?) -> Boolean = { _, type -> type == ActualAccountType.CREDIT },
        ): BankKinds {
            val links = db.fetchBankSyncAccounts().filter { it.source == "pluggyai" && !it.externalId.startsWith(PluggyInvestmentFeed.INVESTMENT_PREFIX) }
            if (links.isEmpty()) return BankKinds(emptyMap(), emptyMap())
            val types = db.fetchAccounts().associate { it.id to it.type }
            return BankKinds(
                links.associate { it.id to (isCard(it, types[it.id]) to institutionOf(it)) },
                db.fetchPreferencesWithPrefix(OperationAnswers.PREFERENCE_PREFIX).mapNotNull { (id, value) ->
                    OperationAnswers.of(value)?.let { id.removePrefix(OperationAnswers.PREFERENCE_PREFIX) to it }
                }.toMap(),
            )
        }
    }
}
