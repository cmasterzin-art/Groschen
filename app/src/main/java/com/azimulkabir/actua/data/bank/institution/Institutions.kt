package com.azimulkabir.actua.data.bank.institution

import com.azimulkabir.actua.data.bank.BankCategorySuggestions

/** How a bank's "automatically invested" figure relates to its available balance. */
enum class InvestedRelation(val code: String) {
    /** The available balance already holds the invested money: the total is the balance alone. */
    INCLUDED_IN_BALANCE("included"),

    /** The invested figure already holds the available balance (Open Finance's own definition): the total is that figure. */
    CONTAINS_BALANCE("contains"),

    /** Two separate amounts: the total is their sum. Only used once the user confirms it. */
    SEPARATE("separate");

    companion object {
        fun of(code: String?): InvestedRelation? = entries.firstOrNull { it.code == code }
    }
}

/** What a provider answer says about who holds an account. */
data class BankIdentity(
    val connectorId: Int? = null,
    val connectorName: String? = null,
    val accountName: String? = null,
    /** COMPE code of the bank, the start of Pluggy's `bankData.transferNumber`. */
    val compe: String? = null,
)

/**
 * One financial institution Groschen treats specially. Every bank-specific rule hangs from here, so
 * no other code compares bank names. A new bank gets an entry in [Institutions], nothing else.
 */
data class Institution(
    val id: String,
    val displayName: String,
    /** Pluggy connector ids. */
    val connectorIds: Set<Int> = emptySet(),
    val compeCodes: Set<String> = emptySet(),
    /** Accent-free lowercase words that name the bank. */
    val names: List<String> = emptyList(),
    /** The documented relation of the invested figure, or null when nobody documents it. */
    val investedRelation: InvestedRelation? = null,
    /** Whether opening one of its accounts shows the institution's own panel. */
    val hasPanel: Boolean = false,
    /** Reads the bank's own statement wording; null leaves only the generic reading. */
    val statementHints: StatementHints? = null,
    /** Legacy panel that explicitly presents the sum of pending purchases as an estimate. In
     * Open Finance in general, PENDING does not identify a complete, currently open invoice. */
    val pendingBillEstimate: Boolean = false,
)

/** The institutions Groschen knows. Anything else keeps the generic behavior. */
object Institutions {
    val MERCADO_PAGO = Institution(
        id = "mercado-pago",
        displayName = "Mercado Pago",
        // Pluggy's Open Finance connectors (docs.pluggy.ai, Investments Open Finance coverage).
        connectorIds = setOf(606, 665),
        // Banco Central's STR participants list: Mercado Pago IP is 323, Mercado Crédito SCFI is 518.
        compeCodes = setOf("323", "518"),
        names = listOf("mercado pago", "mercadopago"),
        investedRelation = null,
        hasPanel = true,
        statementHints = MercadoPagoStatementHints,
        pendingBillEstimate = true,
    )

    // Open Finance PF and PJ connector ids: https://docs.pluggy.ai/en/docs/open-finance/investments
    val NUBANK = Institution(
        id = "nubank", displayName = "Nubank", connectorIds = setOf(612, 664), compeCodes = setOf("260"),
        names = listOf("nubank", "nu pagamentos"), hasPanel = true,
    )
    val ITAU = Institution(
        id = "itau", displayName = "Itaú", connectorIds = setOf(601, 618), compeCodes = setOf("341"),
        names = listOf("itau"), investedRelation = InvestedRelation.INCLUDED_IN_BALANCE, hasPanel = true,
    )

    /** Other banks whose Pluggy `balance` already includes the automatically invested money. */
    private val balanceIncludesInvested = listOf(
        Institution(
            "banco-do-brasil", "Banco do Brasil", connectorIds = setOf(611, 662), compeCodes = setOf("001"), names = listOf("banco do brasil"),
            investedRelation = InvestedRelation.INCLUDED_IN_BALANCE,
        ),
        Institution(
            "banrisul", "Banrisul", connectorIds = setOf(659, 660), compeCodes = setOf("041"), names = listOf("banrisul"),
            investedRelation = InvestedRelation.INCLUDED_IN_BALANCE,
        ),
    )

    val all: List<Institution> = listOf(MERCADO_PAGO, NUBANK, ITAU) + balanceIncludesInvested

    fun byId(id: String?): Institution? = all.firstOrNull { it.id == id }

    /**
     * The institution behind [identity]: by connector, then by bank code, then by the names the
     * provider sent. The account name counts too, because a "MeuPluggy" connection names the
     * aggregator, not the bank, as its connector.
     */
    fun identify(identity: BankIdentity): Institution? {
        identity.connectorId?.let { id -> all.firstOrNull { id in it.connectorIds }?.let { return it } }
        identity.compe?.let { code -> all.firstOrNull { code in it.compeCodes }?.let { return it } }
        return listOfNotNull(identity.connectorName, identity.accountName).firstNotNullOfOrNull(::byName)
    }

    /** The institution [name] spells out, as whole words; null when it names none or is unknown. */
    fun byName(name: String?): Institution? {
        val text = " " + BankCategorySuggestions.normalize(name ?: return null).replace(Regex("[^a-z0-9]+"), " ").trim() + " "
        return all.firstOrNull { institution -> institution.names.any { " $it " in text } }
    }
}
