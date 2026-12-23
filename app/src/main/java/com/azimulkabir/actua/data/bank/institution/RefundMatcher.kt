package com.azimulkabir.actua.data.bank.institution

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** A row on either side of a refund. Purchases are negative, refunds positive. */
data class RefundRow(val id: String, val accountId: String, val date: LocalDate, val amountCents: Long, val merchant: String)

/** A refund with its purchase, or with the purchases it could belong to. */
data class RefundMatch(
    val refundId: String,
    val purchaseId: String?,
    /** Purchases to choose from when none is certain. */
    val candidates: List<String>,
    val confirmedByUser: Boolean = false,
)

/**
 * Pairs a refund with the purchase it undoes. Certain only when exactly one earlier purchase in the
 * same account, up to [MAX_DAYS] before, has the same merchant and value, and no other refund wants
 * it. Same value alone, or a partial refund, is offered for review and never assumed.
 */
object RefundMatcher {
    const val MAX_DAYS = 180L

    /** [decisions] are the user's answers: refund id → purchase id, or an empty string for "none of them". */
    fun match(refunds: List<RefundRow>, purchases: List<RefundRow>, decisions: Map<String, String> = emptyMap()): List<RefundMatch> {
        val taken = decisions.values.filter(String::isNotEmpty).toSet()
        val pending = refunds.filter { it.id !in decisions }
        fun exact(refund: RefundRow) = purchases.filter { it.id !in taken && inWindow(refund, it) && sameMerchant(refund, it) && it.amountCents == -refund.amountCents }
        val wanted = pending.flatMap { refund -> exact(refund).map { it.id } }.groupingBy { it }.eachCount()
        return refunds.map { refund ->
            decisions[refund.id]?.let { choice ->
                return@map RefundMatch(refund.id, choice.ifEmpty { null }, emptyList(), confirmedByUser = true)
            }
            val sure = exact(refund).singleOrNull()?.takeIf { wanted[it.id] == 1 }
            if (sure != null) return@map RefundMatch(refund.id, sure.id, emptyList())
            val possible = purchases.filter {
                it.id !in taken && inWindow(refund, it) &&
                    (it.amountCents == -refund.amountCents || (sameMerchant(refund, it) && -it.amountCents >= refund.amountCents))
            }.sortedByDescending { it.date }.take(MAX_CANDIDATES).map { it.id }
            RefundMatch(refund.id, null, possible)
        }
    }

    private fun inWindow(refund: RefundRow, purchase: RefundRow): Boolean = purchase.accountId == refund.accountId &&
        ChronoUnit.DAYS.between(purchase.date, refund.date) in 0..MAX_DAYS

    private fun sameMerchant(a: RefundRow, b: RefundRow): Boolean {
        val first = key(a.merchant)
        return first.isNotEmpty() && first == key(b.merchant)
    }

    private fun key(text: String): String = StatementReader.words(text).replace(NOISE, " ").replace(Regex(" +"), " ").trim()

    private val NOISE = Regex("\\b(estorno|estornad[oa]|reembolso|devolucao|cancelamento|cancelad[oa]|refund|compra|pagamento|de|da|do)\\b")
    private const val MAX_CANDIDATES = 5

    /** Synced preference holding the user's answer for one refund. */
    const val PREFERENCE_PREFIX = "groschen-refund-"
}
