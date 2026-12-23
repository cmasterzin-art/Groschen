package com.azimulkabir.actua.model

data class Transaction(
    val id: String,
    val date: String,
    val payee: String,
    val category: String,
    val account: String,
    val amount: Int,
    val cleared: Boolean,
    val reconciled: Boolean = false,
    val amountCents: Long = amount.toLong() * 100,
    val type: Type = if (amountCents >= 0) Type.INCOME else Type.EXPENSE,
    val transferAccount: String? = null,
    val notes: String = "",
    val splits: List<SplitLine> = emptyList(),
    val categoryIsIncome: Boolean? = null,
    val rulesApplied: Boolean = false,
    val scheduleId: String? = null,
    /** True when [category] was explicitly picked by the user, so a matching rule must not overwrite it. */
    val categoryIsExplicit: Boolean = false,
    /** True for a synthetic row projecting a schedule's next occurrence — not a posted transaction. */
    val isUpcoming: Boolean = false,
    /** True for an [isUpcoming] row whose scheduled date has passed without a posted transaction. */
    val isMissed: Boolean = false,
    /** True when [account] is an off-budget account, which Actual never requires a category for. */
    val accountOffBudget: Boolean = false,
    /**
     * Ids behind [account], [transferAccount] and [category]. Actual allows duplicate account names
     * and the same category name in different groups, so saving prefers these over the names.
     */
    val accountId: String? = null,
    val transferAccountId: String? = null,
    val categoryId: String? = null,
    /** True when this is a transfer whose other leg is reconciled in its own account. */
    val transferReconciled: Boolean = false,
    /** The paired transaction of a transfer (Actual's `transfer_id`): the other account's row, or a split line there. */
    val transferTransactionId: String? = null,
    /** Actual's `starting_balance_flag`: the account's opening balance, not income or spending. */
    val startingBalance: Boolean = false,
    /** Groschen only: the daily yield row bank sync adds to a cofrinho. */
    val isYield: Boolean = false,
    /** Groschen only: a checking-account row recognized as money moved to or from a cofrinho (statement words). */
    val isCofrinhoStatement: Boolean = false,
    /** Groschen only: what the bank (or the user, answering for it) says the row is; null when nothing says. */
    val bankKind: com.azimulkabir.actua.data.bank.institution.OperationKind? = null,
)

data class SplitLine(
    val category: String = "",
    val amountCents: Long = 0,
    val notes: String = "",
    val payee: String = "",
    val isOpposite: Boolean = false,
    val childId: String? = null,
    val categoryIsIncome: Boolean? = null,
    val categoryId: String? = null,
)

enum class Type { EXPENSE, INCOME, TRANSFER }

/**
 * A list row as a save draft. A transfer form's `account` is the sending account, so an incoming
 * leg (`amountCents >= 0`, the rule the editor and `ActualTransactionFormService` share) swaps its
 * accounts; saving the raw row would reverse the transfer.
 */
fun Transaction.asTransferDraft(): Transaction =
    if (type == Type.TRANSFER && amountCents >= 0 && transferAccount != null) {
        copy(
            account = transferAccount, transferAccount = account,
            accountId = transferAccountId, transferAccountId = accountId,
            amountCents = -amountCents, amount = -amount,
        )
    } else this

/**
 * A copy of this transaction, uncleared and unreconciled like Actual's Duplicate, detached from its
 * schedule link and split children and ready to be saved as a new one.
 */
fun Transaction.asDuplicate(): Transaction = copy(
    id = "",
    cleared = false,
    reconciled = false,
    rulesApplied = true,
    scheduleId = null,
    splits = splits.map { it.copy(childId = null) },
)
