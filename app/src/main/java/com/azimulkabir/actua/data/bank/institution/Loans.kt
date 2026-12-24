package com.azimulkabir.actua.data.bank.institution

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** A payment the bank lists for a contract. */
data class LoanPayment(
    /** `YYYYMMDD`; null when the bank sent no date. */
    val day: Int?,
    val cents: Long,
    /** Outside the agreed installments: an early or one-time payment. */
    val extra: Boolean,
    /** The bank's id of the installment, equal for parts of the same one. */
    val installmentId: String? = null,
)

/** A rate as the contract states it, in percent. */
data class LoanRate(val fixedPercent: Double?, val indexer: String?, val indexerPercent: Double?, val monthly: Boolean?)

/** An installment still to come. */
data class LoanDue(val date: LocalDate, val cents: Long?, /** Worked out by Groschen from the first due date and the interval. */ val projected: Boolean)

enum class LoanStatus { ACTIVE, SETTLED, UNKNOWN }

/** A credit contract as Pluggy's `/loans` describes it. Every field the bank left out stays null. */
data class LoanContract(
    val id: String,
    val product: String?,
    /** Open Finance's code for the product family. */
    val type: String?,
    val contractDay: Int? = null,
    val firstDueDay: Int? = null,
    val dueDay: Int? = null,
    val settlementDay: Int? = null,
    /** What was contracted. Never the debt. */
    val contractCents: Long? = null,
    /** `payments.contractOutstandingBalance`: what settles the debt today. */
    val outstandingCents: Long? = null,
    val currency: String? = null,
    val cetPercent: Double? = null,
    val rates: List<LoanRate> = emptyList(),
    val periodicity: String? = null,
    /** The whole term and its unit (`MONTH`, `DAY`…). A term, not a number of installments. */
    val term: Int? = null,
    val termUnit: String? = null,
    val paid: Int? = null,
    val due: Int? = null,
    val pastDue: Int? = null,
    /** Non-regular installments, the only ones the bank dates and values. */
    val balloons: List<LoanDue> = emptyList(),
    val payments: List<LoanPayment> = emptyList(),
) {
    /** Installments of the contract, only when the bank counts all three groups. */
    val installments: Int? get() = if (paid != null && due != null && pastDue != null) (paid + due + pastDue).takeIf { it > 0 } else null

    val paidCents: Long? get() = payments.takeIf { it.isNotEmpty() }?.sumOf { it.cents }

    /**
     * Settled or active only on the bank's word. Signs that contradict each other (a settlement date with
     * debt left, everything paid with debt left) read as unknown.
     */
    fun status(today: LocalDate): LoanStatus {
        val owes = outstandingCents?.let { it > 0 }
        val open = if (due == null && pastDue == null) null else (due ?: 0) + (pastDue ?: 0) > 0
        val closedOn = settlementDay?.let { day(it) <= today } == true
        val allPaid = open == false && (paid ?: 0) > 0
        return when {
            closedOn && owes != true && open != true -> LoanStatus.SETTLED
            closedOn -> LoanStatus.UNKNOWN
            owes == true && open != false || owes == true && installments == null -> LoanStatus.ACTIVE
            owes == null && open == true -> LoanStatus.ACTIVE
            owes == false && open != true && (allPaid || contractCents != null) || owes == null && allPaid -> LoanStatus.SETTLED
            else -> LoanStatus.UNKNOWN
        }
    }

    /** The regular installment's value, when the last two paid ones were equal. An estimate: the bank does not send it. */
    val installmentCents: Long? get() {
        val regular = payments.filter { !it.extra && it.day != null }
        // Parts of one installment count together; without ids each payment is one.
        val values = regular.withIndex().groupBy { (index, it) -> it.installmentId ?: "#$index" }.values
            .map { parts -> parts.maxOf { it.value.day!! } to parts.sumOf { it.value.cents } }.sortedBy { it.first }.takeLast(2).map { it.second }
        return values.firstOrNull()?.takeIf { values.size == 2 && values.distinct().size == 1 }
    }

    /** The next installments, at most [limit]. Dates are the bank's when it gives them and marked projected otherwise. */
    fun upcoming(today: LocalDate, limit: Int = 12): List<LoanDue> {
        if (status(today) != LoanStatus.ACTIVE) return emptyList()
        val informed = balloons.filter { it.date >= today }
        val left = (due ?: return informed.take(limit)) - informed.size
        val end = dueDay?.let(::day)
        if (left == 1 && end != null && end >= today) return (informed + LoanDue(end, installmentCents, false)).sortedBy { it.date }.take(limit)
        val first = firstDueDay?.let(::day)
        val done = paid?.plus(pastDue ?: 0)
        if (left <= 0 || first == null || done == null || periodicity !in STEPS) return informed.take(limit)
        val projected = (done until done + minOf(left, limit)).map { LoanDue(step(first, it), installmentCents, true) }
        // A schedule that lands in the past, or beyond the contract's end, does not describe this contract.
        val fits = projected.first().date >= today && (end == null || projected.all { it.date <= end.plusDays(5) })
        return (informed + if (fits) projected else emptyList()).sortedBy { it.date }.take(limit)
    }

    /** The installments the bank counts as past due, dated by the interval; null when their dates cannot be told. */
    fun overdue(today: LocalDate): List<LoanDue>? {
        val late = (pastDue ?: 0).takeIf { it > 0 } ?: return emptyList()
        val first = firstDueDay?.let(::day)
        if (first == null || paid == null || periodicity !in STEPS) return null
        return (paid until paid + late).map { LoanDue(step(first, it), installmentCents, true) }.takeIf { list -> list.all { it.date <= today } }
    }

    private fun step(first: LocalDate, times: Int): LocalDate {
        val (count, unit) = STEPS.getValue(periodicity!!)
        return first.plus(times.toLong() * count, unit)
    }

    /** What the contract takes from a month; null when its installment or interval is not known. */
    val monthlyCents: Long? get() = installmentCents?.takeIf { periodicity == "MONTHLY" }

    fun toJson(): JSONObject = JSONObject().put("id", id).putOpt("product", product).putOpt("type", type).putOpt("contractDay", contractDay)
        .putOpt("firstDueDay", firstDueDay).putOpt("dueDay", dueDay).putOpt("settlementDay", settlementDay).putOpt("contract", contractCents)
        .putOpt("outstanding", outstandingCents).putOpt("currency", currency).putOpt("cet", cetPercent).putOpt("periodicity", periodicity)
        .putOpt("term", term).putOpt("termUnit", termUnit).putOpt("paid", paid).putOpt("due", due).putOpt("pastDue", pastDue)
        .put("rates", JSONArray(rates.map { JSONObject().putOpt("fixed", it.fixedPercent).putOpt("indexer", it.indexer).putOpt("percent", it.indexerPercent).putOpt("monthly", it.monthly) }))
        .put("balloons", JSONArray(balloons.map { JSONObject().put("date", it.date.toString()).putOpt("cents", it.cents) }))
        .put("payments", JSONArray(payments.map { JSONObject().putOpt("day", it.day).put("cents", it.cents).put("extra", it.extra).putOpt("installment", it.installmentId) }))

    companion object {
        private val STEPS = mapOf(
            "WEEKLY" to (1L to ChronoUnit.WEEKS), "FORTNIGHTLY" to (2L to ChronoUnit.WEEKS), "MONTHLY" to (1L to ChronoUnit.MONTHS),
            "BIMONTHLY" to (2L to ChronoUnit.MONTHS), "QUARTERLY" to (3L to ChronoUnit.MONTHS), "SEMESTERLY" to (6L to ChronoUnit.MONTHS), "YEARLY" to (1L to ChronoUnit.YEARS),
        )

        fun fromJson(json: JSONObject): LoanContract {
            fun JSONObject.int(key: String) = if (has(key)) getInt(key) else null
            fun JSONObject.long(key: String) = if (has(key)) getLong(key) else null
            fun JSONObject.text(key: String) = if (has(key)) getString(key) else null
            fun JSONObject.double(key: String) = if (has(key)) getDouble(key) else null
            fun list(key: String) = json.optJSONArray(key)?.let { a -> (0 until a.length()).map(a::getJSONObject) }.orEmpty()
            return LoanContract(
                json.getString("id"), json.text("product"), json.text("type"), json.int("contractDay"), json.int("firstDueDay"), json.int("dueDay"), json.int("settlementDay"),
                json.long("contract"), json.long("outstanding"), json.text("currency"), json.double("cet"),
                list("rates").map { LoanRate(it.double("fixed"), it.text("indexer"), it.double("percent"), if (it.has("monthly")) it.getBoolean("monthly") else null) },
                json.text("periodicity"), json.int("term"), json.text("termUnit"), json.int("paid"), json.int("due"), json.int("pastDue"),
                list("balloons").map { LoanDue(LocalDate.parse(it.getString("date")), it.long("cents"), false) },
                list("payments").map { LoanPayment(it.int("day"), it.getLong("cents"), it.getBoolean("extra"), it.text("installment")) },
            )
        }
    }
}

/** Every contract of a bank, once each, with totals that say what they leave out. */
data class LoansSummary(
    val active: List<LoanContract>,
    val settled: List<LoanContract>,
    val unknown: List<LoanContract>,
    /** Debt of the active contracts that state it, and how many do not. */
    val outstandingCents: Long,
    val withoutOutstanding: Int,
    val monthlyCents: Long,
    val withoutMonthly: Int,
    /** Installments past due, as the bank counts them. */
    val pastDue: Int,
    val next: Pair<LoanContract, LoanDue>?,
) {
    val all: List<LoanContract> get() = active + unknown + settled

    companion object {
        /** Two accounts of one connection bring the same contracts, so they are told apart by id. */
        fun of(contracts: List<LoanContract>, today: LocalDate): LoansSummary {
            val by = contracts.distinctBy { it.id }.sortedByDescending { it.contractDay ?: 0 }.groupBy { it.status(today) }
            val active = by[LoanStatus.ACTIVE].orEmpty()
            val reais = active.filter { it.currency == null || it.currency == "BRL" }
            return LoansSummary(
                active, by[LoanStatus.SETTLED].orEmpty(), by[LoanStatus.UNKNOWN].orEmpty(),
                outstandingCents = reais.sumOf { it.outstandingCents ?: 0 }, withoutOutstanding = active.count { it !in reais || it.outstandingCents == null },
                monthlyCents = reais.sumOf { it.monthlyCents ?: 0 }, withoutMonthly = active.count { it !in reais || it.monthlyCents == null },
                pastDue = active.sumOf { it.pastDue ?: 0 },
                next = active.mapNotNull { loan -> loan.upcoming(today, 1).firstOrNull()?.let { loan to it } }.minByOrNull { it.second.date },
            )
        }
    }
}

/** A contract's payment and the statement row it is, or the rows it could be. */
data class LoanPaymentMatch(val key: String, val loanId: String, val payment: LoanPayment, val rowId: String?, val candidates: List<String>, val confirmedByUser: Boolean)

/** Finds the statement row of each payment, so the same money is not read as two. Nothing is written to the budget. */
object LoanPayments {
    /** Synced preference holding the user's answer: payment key → row id, or empty for none. */
    const val PREFERENCE_PREFIX = "groschen-loan-payment-"
    private const val MAX_DAYS = 3L

    data class Row(val id: String, val date: LocalDate, val cents: Long, /** The bank or its text says credit. */ val credit: Boolean)

    fun match(loans: List<LoanContract>, rows: List<Row>, answers: Map<String, String>): List<LoanPaymentMatch> {
        val payments = loans.flatMap { loan ->
            val seen = HashMap<String, Int>()
            loan.payments.map { payment ->
                val base = "${loan.id}|${payment.day ?: 0}|${payment.cents}"
                val order = seen.merge(base, 1, Int::plus)!!
                Triple(if (order == 1) base else "$base|$order", loan.id, payment)
            }
        }
        val out = rows.filter { it.cents < 0 }
        val taken = answers.values.filter(String::isNotEmpty).toSet()
        fun options(payment: LoanPayment) = payment.day?.let(::day)?.let { date ->
            out.filter { it.id !in taken && it.cents == -payment.cents && kotlin.math.abs(ChronoUnit.DAYS.between(date, it.date)) <= MAX_DAYS }
        }.orEmpty()
        val open = payments.filter { it.first !in answers }.associate { it.first to options(it.third) }
        val wanted = open.values.flatten().groupingBy { it.id }.eachCount()
        return payments.map { (key, loan, payment) ->
            answers[key]?.let { return@map LoanPaymentMatch(key, loan, payment, it.ifEmpty { null }, emptyList(), true) }
            val found = open.getValue(key)
            val sure = found.singleOrNull()?.takeIf { it.credit && wanted[it.id] == 1 }
            LoanPaymentMatch(key, loan, payment, sure?.id, if (sure == null) found.map { it.id } else emptyList(), false)
        }
    }
}
