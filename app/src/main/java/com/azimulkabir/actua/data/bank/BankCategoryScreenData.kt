package com.azimulkabir.actua.data.bank

import com.azimulkabir.actua.data.bank.institution.OperationKind

/** One Pluggy category seen in the budget, how often, and what the user saved or may pick. */
data class BankCategoryRow(
    val category: BankCategory,
    val count: Int,
    val savedCategoryId: String?,
    val suggestedCategoryId: String?,
)

/** "Categorias do banco": the Pluggy categories seen and the budget categories (id, name) to pick from. */
data class BankCategoriesState(val rows: List<BankCategoryRow>, val budgetCategories: List<Pair<String, String>>)

/** A stored row as the bulk apply sees it. */
data class ApplyRow(
    val id: String,
    val source: String?,
    val offBudget: Boolean,
    val categoryId: String?,
    val transferId: String?,
    val isParent: Boolean,
    val parentId: String?,
    val raw: String?,
    /** The kind of operation the bank's fields name; null when nothing says. */
    val operation: OperationKind? = null,
)

/** Groschen only: pure assembly for the bank categories screen and its bulk apply. */
object BankCategoryScreenData {
    /** Pluggy categories found in [raws], most used first; a saved choice replaces the suggestion. */
    fun rows(raws: List<String?>, saved: Map<String, String>, budgetCategories: List<Pair<String, String>>): List<BankCategoryRow> {
        val read = raws.mapNotNull(BankCategories::fromRaw)
        // The same category may come with its id in one row and only by name in another.
        val ids = read.filterNot { it.id.startsWith("name:") }.associate { BankCategories.nameKey(it.label) to it.id }
        val found = read.map { if (it.id in ids) it.copy(id = ids.getValue(it.id)) else it }
        val labels = found.associate { it.id to it.label }
        return found.groupingBy { it.id }.eachCount().entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { labels.getValue(it.key) })
            .map { (id, count) ->
                val label = labels.getValue(id)
                val savedId = saved[id] ?: saved[BankCategories.nameKey(label)]
                BankCategoryRow(
                    BankCategory(id, label), count, savedId,
                    if (savedId != null) null else BankCategorySuggestions.suggest(label, budgetCategories),
                )
            }
    }

    /** Kinds of operation found in the statement, most used first, as rows after the Pluggy categories. */
    fun operationRows(operations: List<OperationKind>, saved: Map<String, String>): List<BankCategoryRow> =
        operations.filter { it in BankCategoryMap.CATEGORIZABLE }.groupingBy { it }.eachCount().entries
            .sortedWith(compareByDescending<Map.Entry<OperationKind, Int>> { it.value }.thenBy { it.key })
            .map { (kind, count) ->
                val key = BankCategoryMap.operationKey(kind)
                BankCategoryRow(BankCategory(key, kind.name), count, saved[key], suggestedCategoryId = null)
            }

    /** Row id → budget category for every stored row the map may categorize now. */
    fun applyCandidates(rows: List<ApplyRow>, map: Map<String, String>, liveCategoryIds: Set<String>): Map<String, String> =
        rows.mapNotNull { row ->
            if (!BankCategoryMap.shouldApply(row.source, row.offBudget, row.categoryId, row.transferId, row.isParent, row.parentId)) {
                return@mapNotNull null
            }
            BankCategoryMap.categoryFor(row.raw, map, liveCategoryIds, row.operation)?.let { row.id to it }
        }.toMap()
}
