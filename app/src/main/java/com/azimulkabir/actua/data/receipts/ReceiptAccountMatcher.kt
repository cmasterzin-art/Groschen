package com.azimulkabir.actua.data.receipts

import java.util.Locale

/**
 * A user's rule for payment screenshots: when every word of [text] appears in the screenshot's payer and
 * payment method (for example "示例银行 1234" or "示例甲 零钱"), the transaction suggests [accountId].
 */
data class ReceiptAccountMapping(val text: String, val accountId: String) {
    /** The words a screenshot must contain, compared without spaces, punctuation or case. */
    internal val terms: List<String> get() = text.split(Regex("""\s+""")).map(::compactText).filter { it.isNotEmpty() }
}

/** An open account a screenshot can be matched to, by its id and the name shown in pickers. */
data class MatchableAccount(val id: String, val name: String)

sealed interface ReceiptAccountMatch {
    /** The screenshot named no payer or payment method; the account is left as it is. */
    data object NothingToMatch : ReceiptAccountMatch

    data class Matched(val accountId: String, val byMapping: Boolean) : ReceiptAccountMatch

    /** The account is left as it is and the user is asked to check it. */
    data class Unclear(val reason: Reason, val source: String) : ReceiptAccountMatch

    enum class Reason { NoMatch, SeveralAccounts, SeveralSources }
}

/**
 * Picks the account that paid, from a payment screen's payer and payment method rows. The user's mappings come
 * first, in their order. Otherwise an account matches when its name contains the bank or wallet (such as
 * "示例银行" or "零钱") or the card's last four digits, and the payer narrows several matches down to one. Only an
 * unambiguous result is suggested: several funding sources, no match, or several equal matches leave the
 * account unchanged. No account is ever created.
 */
object ReceiptAccountMatcher {
    fun match(
        payer: String?,
        paymentMethods: List<String>,
        accounts: List<MatchableAccount>,
        mappings: List<ReceiptAccountMapping>,
    ): ReceiptAccountMatch {
        if (payer == null && paymentMethods.isEmpty()) return ReceiptAccountMatch.NothingToMatch
        val source = (listOfNotNull(payer) + paymentMethods).joinToString(" ")
        if (paymentMethods.size > 1 || paymentMethods.any { "组合" in it }) {
            return ReceiptAccountMatch.Unclear(ReceiptAccountMatch.Reason.SeveralSources, source)
        }
        val byId = accounts.associateBy { it.id }
        val compactSource = compactText(source)
        mappings.firstOrNull { mapping ->
            val terms = mapping.terms
            terms.isNotEmpty() && terms.all { it in compactSource } && mapping.accountId in byId
        }?.let { return ReceiptAccountMatch.Matched(it.accountId, byMapping = true) }

        val method = paymentMethods.singleOrNull()
        val last4 = method?.let(ChinesePaymentText::cardLast4)
        val fundingSource = method?.let(ChinesePaymentText::fundingSourceName)?.let(::compactText)?.takeIf { it.length >= 2 }
        val payerName = payer?.let(::compactText)?.takeIf { it.isNotEmpty() }
        val names = accounts.map { it to compactText(it.name) }
        var candidates = if (method != null) {
            names.filter { (_, name) -> (fundingSource != null && fundingSource in name) || (last4 != null && last4 in name) }
        } else {
            names.filter { (_, name) -> payerName != null && payerName in name }
        }
        // Each detail that is shown narrows the matches, but never down to none.
        fun narrow(keep: (String) -> Boolean) {
            val narrowed = candidates.filter { (_, name) -> keep(name) }
            if (narrowed.isNotEmpty()) candidates = narrowed
        }
        if (last4 != null) narrow { last4 in it }
        if (fundingSource != null) narrow { fundingSource in it }
        if (payerName != null) narrow { payerName in it }
        return when (candidates.size) {
            1 -> ReceiptAccountMatch.Matched(candidates.single().first.id, byMapping = false)
            0 -> ReceiptAccountMatch.Unclear(ReceiptAccountMatch.Reason.NoMatch, source)
            else -> ReceiptAccountMatch.Unclear(ReceiptAccountMatch.Reason.SeveralAccounts, source)
        }
    }
}

/** Letters and digits only, lower case, so "示例银行-示例甲" contains "示例银行" and "示例甲". */
internal fun compactText(text: String): String = text.lowercase(Locale.ROOT).filter(Char::isLetterOrDigit)
