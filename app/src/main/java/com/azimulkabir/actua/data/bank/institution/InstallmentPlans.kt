package com.azimulkabir.actua.data.bank.institution

import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs

/** An imported card row that is one installment. [amountCents] is negative, as in the card account. */
data class InstallmentRow(
    val id: String,
    val date: LocalDate,
    val amountCents: Long,
    val merchant: String,
    val info: InstallmentInfo,
)

/** An installment the bank has not sent yet. Shown only; never written to the budget. */
data class ProjectedInstallment(val number: Int, val month: YearMonth, val cents: Long)

/** The installments of one purchase, imported and still to come. Money is positive cents. */
data class InstallmentPlan(
    val merchant: String,
    val total: Int,
    val purchaseDate: LocalDate,
    val imported: List<InstallmentRow>,
    val installmentCents: Long,
    /** The whole purchase: what the bank said, or the installment value times their number. */
    val purchaseCents: Long,
    val purchaseIsEstimate: Boolean,
    val projected: List<ProjectedInstallment>,
    /** True when two purchases look the same and the bank gives nothing to tell them apart. */
    val ambiguous: Boolean,
) {
    val current: Int get() = imported.maxOf { it.info.number }

    /** What is left after the highest installment imported so far. */
    val remainingCents: Long get() = projected.filter { it.number > current }.sumOf { it.cents }
}

/**
 * Groups installments of the same purchase. Open Finance sends no purchase id, so the key is the
 * merchant, the number of installments, the purchase month (or the exact purchase date, when sent)
 * and a value that varies by at most a few cents. Two rows with the same number never join one plan.
 */
object InstallmentPlans {
    fun build(rows: List<InstallmentRow>): List<InstallmentPlan> {
        val open = mutableListOf<MutableList<InstallmentRow>>()
        rows.filter { it.amountCents < 0 }.sortedWith(compareBy({ it.info.number }, { it.date }, { it.id })).forEach { row ->
            val matches = open.filter { plan -> plan.none { it.info.number == row.info.number } && samePurchase(plan.first(), row) }
            // Prefer the closest value, so two purchases that differ by cents keep to themselves.
            val home = matches.minByOrNull { abs(it.first().amountCents - row.amountCents) }
            if (home != null) home += row else open += mutableListOf(row)
        }
        val plans = open.map(::plan)
        return plans.map { plan ->
            plan.copy(ambiguous = plans.count { other -> samePurchase(other.imported.first(), plan.imported.first()) } > 1)
        }.sortedWith(compareByDescending<InstallmentPlan> { it.remainingCents > 0 }.thenByDescending { it.purchaseDate })
    }

    private fun plan(rows: List<InstallmentRow>): InstallmentPlan {
        val last = rows.maxBy { it.info.number }
        val total = last.info.total
        val first = rows.minBy { it.info.number }
        val informed = rows.firstNotNullOfOrNull { it.info.purchaseCents }
        val value = -last.amountCents
        val importedCents = rows.sumOf { -it.amountCents }
        val missing = (1..total).filter { number -> rows.none { it.info.number == number } }
        val purchase = informed ?: (importedCents + value * missing.size)
        val lastMonth = YearMonth.from(last.date)
        // With the purchase total known, the cents left over go to the last installment to come.
        val left = purchase - importedCents
        val projected = missing.mapIndexed { index, number ->
            val cents = if (informed != null && index == missing.lastIndex) left - value * (missing.size - 1) else value
            ProjectedInstallment(number, lastMonth.plusMonths((number - last.info.number).toLong()), cents)
        }
        return InstallmentPlan(
            merchant = first.merchant, total = total, purchaseDate = purchaseDate(first), imported = rows.sortedBy { it.info.number },
            installmentCents = value, purchaseCents = purchase, purchaseIsEstimate = informed == null, projected = projected, ambiguous = false,
        )
    }

    private fun purchaseDate(row: InstallmentRow): LocalDate = row.info.purchaseDate ?: row.date.minusMonths(row.info.number - 1L)

    private fun samePurchase(a: InstallmentRow, b: InstallmentRow): Boolean {
        if (a.info.total != b.info.total || merchantKey(a.merchant) != merchantKey(b.merchant)) return false
        // Banks put the odd cents of the division on one installment.
        if (abs(a.amountCents - b.amountCents) > a.info.total) return false
        val dateA = a.info.purchaseDate
        val dateB = b.info.purchaseDate
        if (dateA != null && dateB != null) return dateA == dateB
        return YearMonth.from(purchaseDate(a)) == YearMonth.from(purchaseDate(b))
    }

    /** The merchant without the installment count banks append ("LOJA 03/12", "Loja parc 3 de 12"). */
    internal fun merchantKey(merchant: String): String =
        StatementReader.words(merchant.replace(COUNT, " ")).ifEmpty { StatementReader.words(merchant) }

    private val COUNT = Regex("(?i)(parc(ela)?\\.? *)?\\b\\d{1,2} *(/|de) *\\d{1,2}\\b")
}
