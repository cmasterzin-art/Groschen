package com.azimulkabir.actua.data.bank.institution

import org.json.JSONArray
import org.json.JSONObject

/** Whether a piece of bank data arrived, and if not, why. A failure is never the same as "none". */
enum class DataState {
    AVAILABLE, UNAVAILABLE, NOT_REPORTED, EMPTY, ERROR, CONSENT_EXPIRED, STALE, AWAITING_VALIDATION,
}

/** Remuneration the bank reports for reserved money, e.g. 110% of the CDI. Rates, not money. */
data class PotRate(val indexer: String?, val indexerPercent: Double?, val fixedPercent: Double?)

/** Money the bank itself reports as reserved under a name (Pluggy's `reservedBalances`: caixinhas, cofrinhos). */
data class ReservedPot(
    /** The bank's identifier, or one made from the name when it sent none ([provisional]). */
    val id: String,
    val name: String?,
    /** Zero means zero only when [amount] is [PotAmount.KNOWN]. */
    val cents: Long,
    val rate: PotRate? = null,
    val currency: String? = null,
    val amount: PotAmount = PotAmount.KNOWN,
    val provisional: Boolean = false,
)

/** Whether a cofrinho's figure could be read. One that could not is shown as unknown, never as zero. */
enum class PotAmount { KNOWN, MISSING, OTHER_CURRENCY }

data class CardFigures(
    val limitCents: Long?,
    val availableCents: Long?,
    /** What Pluggy calls the card's balance: on Open Finance, the used limit, future installments included. */
    val usedCents: Long?,
    val minimumPaymentCents: Long?,
    /** `YYYYMMDD`. */
    val closeDay: Int?,
    val dueDay: Int?,
    val brand: String?,
    val level: String?,
    val flexibleLimit: Boolean?,
)

data class CardBill(
    val id: String,
    /** `YYYYMMDD`. */
    val dueDay: Int,
    val closeDay: Int?,
    val totalCents: Long,
    val minimumCents: Long?,
    /** Payments the bank lists on this bill; they settle the *previous* one. */
    val paymentsCents: Long,
    /** Interest, fees and IOF. `OTHER` lines are informational and stay out. */
    val chargesCents: Long,
)

/** How much of a bill was paid, from the payments listed on the following bill. */
enum class BillStatus { PAID, PARTIAL, UNPAID, UNKNOWN }

data class BillView(val bill: CardBill, val status: BillStatus, val paidCents: Long?)

object CardBills {
    /**
     * Pluggy's documented rule: bill N is settled when the payments on bill N+1 cover N's total plus
     * the charges on N+1. The newest bill has no following one, so its status is unknown.
     */
    fun views(bills: List<CardBill>, complete: Boolean = true): List<BillView> {
        val ordered = bills.sortedBy { it.dueDay }
        return ordered.mapIndexed { index, bill ->
            if (!complete) return@mapIndexed BillView(bill, BillStatus.UNKNOWN, null)
            val next = ordered.getOrNull(index + 1) ?: return@mapIndexed BillView(bill, BillStatus.UNKNOWN, null)
            val status = when {
                next.paymentsCents >= bill.totalCents + next.chargesCents -> BillStatus.PAID
                next.paymentsCents > 0 -> BillStatus.PARTIAL
                else -> BillStatus.UNPAID
            }
            BillView(bill, status, next.paymentsCents)
        }.reversed()
    }
}

/**
 * Consent end dates. Open Finance lets a consent have no end, and Pluggy documents a missing date for it,
 * but some connections send a far date instead (9999-12-31 was seen). Such a date is not a term.
 */
object ConsentDates {
    private val LIMIT = java.time.Instant.parse("2100-01-01T00:00:00Z")

    fun isReal(end: java.time.Instant): Boolean = end < LIMIT
}

enum class SnapshotKind { BANK, CARD, INVESTMENT }

/**
 * What the bank said about one linked account on the last successful download. It lives only on this
 * device (see [BankSnapshotStore]); the budget itself keeps nothing Actual does not know.
 */
data class BankAccountSnapshot(
    val kind: SnapshotKind,
    /** When Groschen read Pluggy's stored copy (epoch milliseconds). Not a new reading by the bank. */
    val fetchedAt: Long,
    /** When Pluggy last got data from the bank. */
    val bankUpdatedAt: Long? = null,
    /** When the bank dated the balance it answered to a refresh the user asked for. */
    val balanceReadAt: Long? = null,
    val institutionId: String? = null,
    val connectorName: String? = null,
    val itemStatus: String? = null,
    val executionStatus: String? = null,
    val consentExpiresAt: Long? = null,
    /** Pluggy products (`accounts`, `transactions`…) the last update could not refresh. */
    val staleProducts: List<String> = emptyList(),
    val balance: BankBalance? = null,
    /** `closingBalance` minus `balance`, when the bank reports a blocked amount. */
    val blockedCents: Long? = null,
    /** Whether the bank says it holds reserved money; null when it does not say. */
    val hasReserved: Boolean? = null,
    val pots: List<ReservedPot> = emptyList(),
    val card: CardFigures? = null,
    val bills: List<CardBill> = emptyList(),
    val billsState: DataState = DataState.NOT_REPORTED,
    /** Ids of Groschen rows the bank listed before and no longer lists. */
    val vanished: List<String> = emptyList(),
    /** The credit contracts of the whole connection: its accounts repeat them. */
    val loans: List<LoanContract> = emptyList(),
    val loansState: DataState = DataState.NOT_REPORTED,
    /** Whether the consent covers credit cards; null when it does not say. */
    val cardsAuthorized: Boolean? = null,
    /** Local opaque key for the validated application, Item and provider account. Absent on older snapshots. */
    val productScope: String? = null,
) {
    internal fun billViews(): List<BillView> = CardBills.views(bills, complete = billsState != DataState.ERROR)

    /** Only complete data from the exact same origin can stand in for an unavailable product. */
    internal fun retainingUnavailableProducts(previous: BankAccountSnapshot?): BankAccountSnapshot {
        if (productScope == null || previous?.productScope != productScope || previous.kind != kind) return this
        return copy(
            bills = if (billsState == DataState.ERROR) previous.bills else bills,
            loans = if (loansState == DataState.ERROR) previous.loans else loans,
        )
    }

    /** Pluggy reported a partial refresh but did not identify which product failed. */
    internal val unspecifiedPartialRefresh: Boolean
        get() = executionStatus == "PARTIAL_SUCCESS" && staleProducts.isEmpty()

    fun toJson(): JSONObject = JSONObject().apply {
        put("kind", kind.name); put("fetchedAt", fetchedAt)
        putOpt("bankUpdatedAt", bankUpdatedAt); putOpt("balanceReadAt", balanceReadAt); putOpt("institutionId", institutionId); putOpt("connectorName", connectorName)
        putOpt("itemStatus", itemStatus); putOpt("executionStatus", executionStatus); putOpt("consentExpiresAt", consentExpiresAt)
        put("staleProducts", JSONArray(staleProducts))
        balance?.let {
            put("balance", JSONObject().put("available", it.availableCents).putOpt("invested", it.investedCents)
                .put("total", it.totalCents).put("confidence", it.confidence.name))
        }
        putOpt("blocked", blockedCents); putOpt("hasReserved", hasReserved)
        put("pots", JSONArray(pots.map { pot ->
            JSONObject().put("id", pot.id).putOpt("name", pot.name).put("cents", pot.cents).putOpt("currency", pot.currency)
                .put("amount", pot.amount.name).put("provisional", pot.provisional).apply {
                pot.rate?.let { putOpt("indexer", it.indexer); putOpt("indexerPercent", it.indexerPercent); putOpt("fixedPercent", it.fixedPercent) }
            }
        }))
        card?.let {
            put("card", JSONObject().putOpt("limit", it.limitCents).putOpt("available", it.availableCents).putOpt("used", it.usedCents)
                .putOpt("minimum", it.minimumPaymentCents).putOpt("close", it.closeDay).putOpt("due", it.dueDay)
                .putOpt("brand", it.brand).putOpt("level", it.level).putOpt("flexible", it.flexibleLimit))
        }
        put("bills", JSONArray(bills.map {
            JSONObject().put("id", it.id).put("due", it.dueDay).putOpt("close", it.closeDay).put("total", it.totalCents)
                .putOpt("minimum", it.minimumCents).put("payments", it.paymentsCents).put("charges", it.chargesCents)
        }))
        putOpt("productScope", productScope)
        put("billsState", billsState.name); put("vanished", JSONArray(vanished))
        put("loans", JSONArray(loans.map(LoanContract::toJson))); put("loansState", loansState.name); putOpt("cardsAuthorized", cardsAuthorized)
    }

    companion object {
        fun fromJson(text: String): BankAccountSnapshot? = runCatching {
            val json = JSONObject(text)
            BankAccountSnapshot(
                kind = SnapshotKind.valueOf(json.getString("kind")),
                fetchedAt = json.getLong("fetchedAt"),
                bankUpdatedAt = json.long("bankUpdatedAt"),
                balanceReadAt = json.long("balanceReadAt"),
                institutionId = json.text("institutionId"),
                connectorName = json.text("connectorName"),
                itemStatus = json.text("itemStatus"),
                executionStatus = json.text("executionStatus"),
                // 0.4.0 stored the "no end" date some banks send as if it were one.
                consentExpiresAt = json.long("consentExpiresAt")?.takeIf { ConsentDates.isReal(java.time.Instant.ofEpochMilli(it)) },
                staleProducts = json.strings("staleProducts"),
                balance = json.optJSONObject("balance")?.let {
                    BankBalance(it.getLong("available"), it.long("invested"), it.getLong("total"), BalanceConfidence.valueOf(it.getString("confidence")))
                },
                blockedCents = json.long("blocked"),
                hasReserved = if (json.has("hasReserved")) json.getBoolean("hasReserved") else null,
                pots = json.objects("pots").map {
                    ReservedPot(it.getString("id"), it.text("name"), it.getLong("cents"),
                        PotRate(it.text("indexer"), it.double("indexerPercent"), it.double("fixedPercent"))
                            .takeIf { rate -> rate.indexer != null || rate.indexerPercent != null || rate.fixedPercent != null },
                        it.text("currency"), PotAmount.valueOf(it.optString("amount", PotAmount.KNOWN.name)), it.optBoolean("provisional"))
                },
                card = json.optJSONObject("card")?.let {
                    CardFigures(it.long("limit"), it.long("available"), it.long("used"), it.long("minimum"), it.long("close")?.toInt(),
                        it.long("due")?.toInt(), it.text("brand"), it.text("level"), if (it.has("flexible")) it.getBoolean("flexible") else null)
                },
                bills = json.objects("bills").map {
                    CardBill(it.getString("id"), it.getInt("due"), it.long("close")?.toInt(), it.getLong("total"), it.long("minimum"),
                        it.getLong("payments"), it.getLong("charges"))
                },
                productScope = json.text("productScope"),
                billsState = DataState.valueOf(json.optString("billsState", DataState.NOT_REPORTED.name)),
                vanished = json.strings("vanished"),
                loans = json.objects("loans").map(LoanContract::fromJson),
                loansState = DataState.valueOf(json.optString("loansState", DataState.NOT_REPORTED.name)),
                cardsAuthorized = if (json.has("cardsAuthorized")) json.getBoolean("cardsAuthorized") else null,
            )
        }.getOrNull()

        private fun JSONObject.long(key: String): Long? = if (has(key) && !isNull(key)) getLong(key) else null
        private fun JSONObject.double(key: String): Double? = if (has(key) && !isNull(key)) getDouble(key) else null
        private fun JSONObject.text(key: String): String? = if (has(key) && !isNull(key)) getString(key) else null
        private fun JSONObject.objects(key: String): List<JSONObject> =
            optJSONArray(key)?.let { array -> (0 until array.length()).map(array::getJSONObject) }.orEmpty()
        private fun JSONObject.strings(key: String): List<String> =
            optJSONArray(key)?.let { array -> (0 until array.length()).map(array::getString) }.orEmpty()
    }
}
