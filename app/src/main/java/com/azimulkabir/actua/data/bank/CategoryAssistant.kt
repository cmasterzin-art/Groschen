package com.azimulkabir.actua.data.bank

import com.azimulkabir.actua.data.bank.BankCategorySuggestions.normalize
import com.azimulkabir.actua.data.bank.institution.OperationKind

/** Why a category is proposed, strongest first. */
enum class ProposalSource { RULE, BANK_MAP, HISTORY, HEURISTIC }

/** An uncategorized movement, as the assistant sees it. */
data class AssistantRow(
    val id: String,
    val date: Int,
    val amountCents: Long,
    /** The name to show for the other party. */
    val party: String,
    /** Tells one party from another: the bank's digest, or the payee. Null when nothing does. */
    val partyKey: String?,
    val bankCategory: BankCategory? = null,
    val kind: OperationKind? = null,
    /** The category the budget's own rules give the row today. */
    val ruleCategoryId: String? = null,
)

/** One category to offer: expense categories for money out, income ones for money in. */
data class AssistantCategory(val id: String, val name: String, val isIncome: Boolean)

/** A movement the user already categorized, for learning. */
data class LearnedRow(val partyKey: String, val categoryId: String, val incoming: Boolean)

/** Movements of the same party and direction with the same proposal, reviewed as one. */
data class ProposalGroup(val key: String, val party: String, val rows: List<AssistantRow>, val categoryId: String?, val source: ProposalSource?) {
    val totalCents: Long get() = rows.sumOf { it.amountCents }
}

/** What the review screen shows. */
data class CategoryReview(val groups: List<ProposalGroup> = emptyList(), val categories: List<AssistantCategory> = emptyList())

/**
 * Proposes categories for uncategorized movements. Order: the budget's rules, the bank-category map, what the
 * user did before with the same party, then a guess from the bank's words. It only proposes: the user reviews a
 * batch, and a movement that has a category is never touched. What it learns stays in the budget's own rows.
 */
object CategoryAssistant {
    /** Times the same party must have gone to the same category, and how dominant it must be, in percent. */
    private const val LEARN_AFTER = 2
    private const val DOMINANT = 75

    fun propose(
        rows: List<AssistantRow>, categories: List<AssistantCategory>, map: Map<String, String>, learned: List<LearnedRow>,
    ): List<ProposalGroup> {
        val live = categories.associateBy { it.id }
        val habits = habits(learned)
        return rows.groupBy { row ->
            val incoming = row.amountCents > 0
            val (category, source) = proposal(row, categories, live, map, habits)
            listOf(row.partyKey ?: normalize(row.party), incoming, category, source)
        }.map { (key, list) ->
            ProposalGroup(key.joinToString("|"), list.first().party, list.sortedByDescending { it.date }, key[2] as String?, key[3] as ProposalSource?)
        }.sortedWith(compareBy<ProposalGroup> { it.source?.ordinal ?: Int.MAX_VALUE }.thenByDescending { it.rows.size }.thenByDescending { kotlin.math.abs(it.totalCents) }.thenBy { it.key })
    }

    private fun proposal(
        row: AssistantRow, categories: List<AssistantCategory>, live: Map<String, AssistantCategory>, map: Map<String, String>,
        habits: Map<Pair<String, Boolean>, String>,
    ): Pair<String?, ProposalSource?> {
        row.ruleCategoryId?.takeIf { it in live }?.let { return it to ProposalSource.RULE }
        (row.bankCategory?.let { map[it.id] ?: map[BankCategories.nameKey(it.label)] } ?: row.kind?.let { map[BankCategoryMap.operationKey(it)] })
            ?.takeIf { it in live }?.let { return it to ProposalSource.BANK_MAP }
        val incoming = row.amountCents > 0
        row.partyKey?.let { habits[it to incoming] }?.takeIf { it in live }?.let { return it to ProposalSource.HISTORY }
        // A refund belongs to the spending it undoes, so only that direction is free to cross.
        val fitting = categories.filter { it.isIncome == incoming || (incoming && row.kind == OperationKind.REFUND) }.map { it.id to it.name }
        val guess = kindWords(row.kind, incoming).firstNotNullOfOrNull { word -> fitting.firstOrNull { word in normalize(it.second) } }?.first
            ?: row.bankCategory?.let { BankCategorySuggestions.suggest(it.label, fitting) }
        return if (guess == null) null to null else guess to ProposalSource.HEURISTIC
    }

    private fun kindWords(kind: OperationKind?, incoming: Boolean): List<String> = when (kind) {
        OperationKind.YIELD -> listOf("rendimento", "interest", "yield")
        OperationKind.SALARY -> listOf("salario", "salary")
        OperationKind.SUBSCRIPTION -> listOf("assinatura", "subscription")
        OperationKind.LOAN -> if (incoming) emptyList() else listOf("divida", "emprestimo", "debt", "loan")
        OperationKind.BOLETO -> listOf("contas", "bills")
        else -> emptyList()
    }

    /** Party and direction → the category the user keeps choosing for it. */
    private fun habits(learned: List<LearnedRow>): Map<Pair<String, Boolean>, String> = learned.groupBy { it.partyKey to it.incoming }.mapNotNull { (key, rows) ->
        val (category, count) = rows.groupingBy { it.categoryId }.eachCount().maxBy { it.value }
        if (count >= LEARN_AFTER && count * 100 >= rows.size * DOMINANT) key to category else null
    }.toMap()
}
