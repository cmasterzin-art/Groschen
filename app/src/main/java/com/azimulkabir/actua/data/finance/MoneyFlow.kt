package com.azimulkabir.actua.data.finance

import com.azimulkabir.actua.data.bank.institution.OperationKind
import com.azimulkabir.actua.model.Transaction
import com.azimulkabir.actua.model.Type

/** What a movement is for the user's finances. Every movement has exactly one, so no cent is counted twice or lost. */
enum class MoneyNature {
    /** Money earned: an income category, or a salary the bank names. */
    INCOME,

    /** Money the invested balance earned. */
    YIELD,

    /** Consumption: a spending category. A refund in the same category lowers it. */
    EXPENSE,

    /** Bank fees, interest and taxes on credit without a category. */
    FEE,

    /** Money back without a category: it lowers the spending. */
    REFUND,

    /** Between the user's own accounts, card payments included. */
    OWN_TRANSFER,

    /** Put into, and taken out of, a cofrinho or an investment. */
    APPLICATION,
    REDEMPTION,

    /** A loan received, and what is paid back. Neither income nor consumption. */
    LOAN_RECEIVED,
    LOAN_PAYMENT,

    /** Nothing says what it is: shown apart until the user classifies it. */
    PENDING,

    /** An account's opening balance. */
    OPENING,

    /** A movement of an account kept outside the budget, which never needs a category. */
    OFF_BUDGET,
}

/**
 * The one place that says what a movement is. Home, Accounts, Budget and the reports all follow it, and differ
 * only in the period and the accounts they look at.
 *
 * The user's category always wins. Without one, a transfer link, then what the bank said, decide; a row neither
 * explains is [MoneyNature.PENDING] and never becomes income or spending by its sign alone.
 */
object MoneyClassifier {
    fun classify(
        amountCents: Long, categoryIsIncome: Boolean?, transfer: Boolean = false, startingBalance: Boolean = false,
        offBudget: Boolean = false, bankKind: OperationKind? = null, cofrinho: Boolean = false, yieldRow: Boolean = false,
    ): MoneyNature = when {
        startingBalance -> MoneyNature.OPENING
        categoryIsIncome == true -> if (yieldRow || bankKind == OperationKind.YIELD) MoneyNature.YIELD else MoneyNature.INCOME
        categoryIsIncome == false -> MoneyNature.EXPENSE
        transfer -> MoneyNature.OWN_TRANSFER
        yieldRow || (bankKind == OperationKind.YIELD && amountCents > 0) -> MoneyNature.YIELD
        offBudget -> MoneyNature.OFF_BUDGET
        cofrinho -> if (amountCents > 0) MoneyNature.REDEMPTION else MoneyNature.APPLICATION
        else -> when (bankKind) {
            OperationKind.OWN_TRANSFER -> MoneyNature.OWN_TRANSFER
            OperationKind.APPLICATION, OperationKind.REDEMPTION -> if (amountCents > 0) MoneyNature.REDEMPTION else MoneyNature.APPLICATION
            OperationKind.REFUND, OperationKind.CASHBACK -> if (amountCents > 0) MoneyNature.REFUND else MoneyNature.PENDING
            OperationKind.FEE -> MoneyNature.FEE
            OperationKind.LOAN -> if (amountCents > 0) MoneyNature.LOAN_RECEIVED else MoneyNature.LOAN_PAYMENT
            OperationKind.SALARY -> if (amountCents > 0) MoneyNature.INCOME else MoneyNature.PENDING
            // A card bill with no linked card side may be the only trace of that spending: the user decides.
            else -> MoneyNature.PENDING
        }
    }

    /** Money that only changed place, as far as the bank says; reports of income and spending leave it out. */
    fun onlyMoved(categoryId: String?, bankKind: OperationKind?): Boolean = categoryId == null &&
        (bankKind == OperationKind.OWN_TRANSFER || bankKind == OperationKind.APPLICATION || bankKind == OperationKind.REDEMPTION)
}

/** Money in and out, both positive, and how many movements made it. */
data class MoneyFlow(val inCents: Long = 0, val outCents: Long = 0, val count: Int = 0) {
    val netCents: Long get() = inCents - outCents
    operator fun plus(cents: Long) = if (cents >= 0) copy(inCents = inCents + cents, count = count + 1) else copy(outCents = outCents - cents, count = count + 1)
}

/**
 * A set of movements added up by [MoneyNature]. Three different questions have three different answers here:
 * [resultCents] (earned minus consumed), [cashFlowCents] (everything that came in minus everything that went out)
 * and, elsewhere, the net worth. The parts always add up to the cash flow.
 */
data class MoneySummary(val flows: Map<MoneyNature, MoneyFlow> = emptyMap()) {
    fun flow(nature: MoneyNature): MoneyFlow = flows[nature] ?: MoneyFlow()

    val incomeCents: Long get() = flow(MoneyNature.INCOME).netCents + flow(MoneyNature.YIELD).netCents
    val expenseCents: Long get() = -(flow(MoneyNature.EXPENSE).netCents + flow(MoneyNature.FEE).netCents + flow(MoneyNature.REFUND).netCents)

    /** Income minus consumption. What waits for a category is not in it. */
    val resultCents: Long get() = incomeCents - expenseCents

    /** Movements waiting to be classified. */
    val pending: MoneyFlow get() = flow(MoneyNature.PENDING)

    /** Put into cofrinhos and investments minus what was taken out; negative when more came out. */
    val savedCents: Long get() = -(flow(MoneyNature.APPLICATION).netCents + flow(MoneyNature.REDEMPTION).netCents)

    /** Loans received minus paid back. */
    val loansCents: Long get() = flow(MoneyNature.LOAN_RECEIVED).netCents + flow(MoneyNature.LOAN_PAYMENT).netCents
    val transfersCents: Long get() = flow(MoneyNature.OWN_TRANSFER).netCents

    /** Everything that moved the accounts: result + pending + loans + transfers − saved. */
    val cashFlowCents: Long get() = flows.filterKeys { it != MoneyNature.OPENING && it != MoneyNature.OFF_BUDGET }.values.sumOf { it.netCents }

    companion object {
        /** Adds up [transactions]; projected (upcoming) rows are left out, and a split counts line by line. */
        fun of(transactions: Iterable<Transaction>): MoneySummary {
            val flows = java.util.EnumMap<MoneyNature, MoneyFlow>(MoneyNature::class.java)
            transactions.forEach { transaction ->
                transaction.moneyParts().forEach { (nature, cents) -> flows[nature] = (flows[nature] ?: MoneyFlow()) + cents }
            }
            return MoneySummary(flows)
        }
    }
}

/** The movement's nature, or null for a split, whose lines each have their own. */
val Transaction.moneyNature: MoneyNature? get() = if (splits.isEmpty()) nature(amountCents, categoryIsIncome) else null

/** The signed parts of a movement: itself, or its split lines. A projected row has none. */
fun Transaction.moneyParts(): List<Pair<MoneyNature, Long>> = when {
    isUpcoming -> emptyList()
    splits.isEmpty() -> listOf(nature(amountCents, categoryIsIncome) to amountCents)
    // Split lines hold absolute amounts; isOpposite flips the parent's direction.
    else -> splits.map { line ->
        val signed = if ((amountCents < 0) xor line.isOpposite) -line.amountCents else line.amountCents
        nature(signed, line.categoryIsIncome) to signed
    }
}

private fun Transaction.nature(cents: Long, categoryIsIncome: Boolean?) = MoneyClassifier.classify(
    cents, categoryIsIncome, transfer = type == Type.TRANSFER || transferAccountId != null || transferAccount != null,
    startingBalance = startingBalance, offBudget = accountOffBudget, bankKind = bankKind, cofrinho = isCofrinhoStatement, yieldRow = isYield,
)
