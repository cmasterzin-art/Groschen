package com.azimulkabir.actua.data.rules

import com.azimulkabir.actua.model.Transaction
import com.azimulkabir.actua.model.Type
import kotlin.math.abs

internal data class RulePreviewChoices(
    val accountNames: Map<String, String>,
    val offBudgetAccountIds: Set<String>,
    val categoryNames: Map<String, String>,
    val payeeNames: Map<String, String>,
)

/** Fields supplied by the text draft that a rule preview should keep. */
data class DraftRuleFields(
    val account: Boolean,
    val amount: Boolean,
    val date: Boolean,
    val direction: Boolean,
    val notes: Boolean,
)

internal object TransactionRulePreview {
    fun map(
        draft: Transaction,
        result: RuleRunResult,
        choices: RulePreviewChoices,
        keepAccount: Boolean = false,
    ): Transaction {
        val changed = result.changedFields
        val preview = result.transaction
        val validAccountId = if (keepAccount) draft.accountId else preview.accountId.takeIf(choices.accountNames::containsKey)
        val newAccountId = validAccountId?.takeIf { !keepAccount && "account" in changed }
        val account = newAccountId?.let(choices.accountNames::getValue) ?: draft.account
        val offBudget = validAccountId?.let { it in choices.offBudgetAccountIds } == true
        // The id follows the same branches as the name, so the editor can label the exact row.
        val categoryId = when {
            draft.type == Type.TRANSFER || offBudget -> null
            "category" !in changed -> draft.categoryId
            preview.categoryId == null -> null
            preview.categoryId in choices.categoryNames -> preview.categoryId
            else -> draft.categoryId
        }
        val category = when {
            draft.type == Type.TRANSFER -> ""
            offBudget -> ""
            "category" !in changed -> draft.category
            preview.categoryId == null -> ""
            else -> choices.categoryNames[preview.categoryId] ?: draft.category
        }
        val payee = when {
            draft.type == Type.TRANSFER -> draft.payee
            "payee_name" in changed -> result.pendingPayeeName?.trim().orEmpty()
            "payee" !in changed -> draft.payee
            preview.payeeId == null -> ""
            else -> choices.payeeNames[preview.payeeId] ?: draft.payee
        }
        val amount = if ("amount" in changed) abs(preview.amountCents) else abs(draft.amountCents)
        val type = when {
            draft.type == Type.TRANSFER -> Type.TRANSFER
            "amount" !in changed || preview.amountCents == 0L -> draft.type
            preview.amountCents > 0 -> Type.INCOME
            else -> Type.EXPENSE
        }
        return draft.copy(
            account = account,
            accountId = newAccountId ?: draft.accountId,
            category = category,
            categoryId = categoryId,
            payee = payee,
            amount = (amount / 100L).coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt(),
            amountCents = amount,
            type = type,
            transferAccount = draft.transferAccount,
            date = if ("date" in changed) preview.date.toString() else draft.date,
            notes = if ("notes" in changed) preview.notes.orEmpty() else draft.notes,
            cleared = if ("cleared" in changed) preview.cleared else draft.cleared,
            rulesApplied = changed.isNotEmpty(),
        )
    }

    fun mapDraft(
        draft: Transaction,
        result: RuleRunResult,
        choices: RulePreviewChoices,
        fields: DraftRuleFields,
        historyCategory: () -> String?,
    ): Transaction {
        val wouldLoseExplicitCategory = draft.categoryIsExplicit && draft.category.isNotBlank() &&
            draft.accountId !in choices.offBudgetAccountIds &&
            result.transaction.accountId in choices.offBudgetAccountIds
        val preview = map(draft, result, choices,
            keepAccount = fields.account || draft.type == Type.TRANSFER || wouldLoseExplicitCategory)
        val type = if (fields.direction) draft.type else preview.type
        val magnitude = abs(if (fields.amount) draft.amountCents else preview.amountCents)
        val cents = if (type == Type.INCOME) magnitude else -magnitude
        val offBudget = preview.accountId in choices.offBudgetAccountIds
        val keepCategory = draft.type == Type.TRANSFER || (draft.categoryIsExplicit && !offBudget)
        val suggested = if (!keepCategory && !offBudget && preview.category.isBlank() &&
            "category" !in result.changedFields
        ) historyCategory()?.takeIf { it in choices.categoryNames } else null
        return preview.copy(
            amount = (cents / 100L).coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt(),
            amountCents = cents,
            type = type,
            date = if (fields.date) draft.date else preview.date,
            notes = if (fields.notes) draft.notes else preview.notes,
            category = if (keepCategory) draft.category else suggested?.let(choices.categoryNames::getValue) ?: preview.category,
            categoryId = if (keepCategory) draft.categoryId else suggested ?: preview.categoryId,
            categoryIsExplicit = keepCategory && draft.categoryIsExplicit,
        )
    }
}
