package com.azimulkabir.actua.data.budget

import com.azimulkabir.actua.data.bank.BankCategorySuggestions.normalize
import com.azimulkabir.actua.data.budget.model.ActualCategoryGroup

/**
 * The categories a budget created in Portuguese starts with, and the optional change of an existing budget's
 * untouched English defaults to them. Ids never change, so rules, history and sync keep working; a name the user
 * gave, or a default the user deleted, is left alone.
 */
object BrazilianCategories {
    const val EXPENSES_GROUP = "Despesas do dia a dia"
    const val INCOME_GROUP = "Receitas"

    /** Actual's default ids → its English name and the Portuguese one. */
    internal val GROUPS = mapOf(
        "fc3825fd-b982-4b72-b768-5b30844cf832" to ("Usual Expenses" to EXPENSES_GROUP),
        "2E1F5BDB-209B-43F9-AF2C-3CE28E380C00" to ("Income" to INCOME_GROUP),
        "a137772f-cf2f-4089-9432-822d2ddc1466" to ("Investments and Savings" to "Investimentos e reservas"),
    )
    internal val CATEGORIES = mapOf(
        "541836f1-e756-4473-a5d0-6c1d3f06c7fa" to ("Food" to "Alimentação"),
        "af375fd4-d759-46b3-bffe-74a856151d57" to ("General" to "Outras despesas"),
        "d4b0f075-3343-4408-91ed-fae94f74e5bf" to ("Bills" to "Contas"),
        "29ec2c58-8cd3-42fe-9187-7b5dfe0f70a6" to ("Bills (Flexible)" to "Contas variáveis"),
        "3c1699a5-522a-435e-86dc-93d900a14f0e" to ("Income" to "Outras receitas"),
        "506e8d9d-7ed0-4397-84e4-07a9185dc6b2" to ("Starting Balances" to "Saldos iniciais"),
        "6bbd8472-25d4-4cee-8a11-5bd9f7e83d61" to ("Savings" to "Reservas"),
    )
    val EXPENSES = listOf("Alimentação", "Mercado", "Moradia", "Transporte", "Saúde", "Educação", "Lazer", "Assinaturas", "Compras", "Contas",
        "Dívidas", "Impostos", "Outras despesas")
    val INCOME = listOf("Salário", "Rendimentos", "Outras receitas")

    /** One change to make. [id] is null for a category to create in [group]. */
    data class Change(val id: String?, val isGroup: Boolean, val from: String?, val to: String, val group: String? = null)

    /** What would change in [groups], in order; empty when there is nothing left to do. */
    fun plan(groups: List<ActualCategoryGroup>): List<Change> {
        fun taken(names: List<String>, name: String) = names.any { normalize(it) == normalize(name) }
        val renamedGroups = groups.mapNotNull { group ->
            GROUPS[group.id]?.takeIf { (english, portuguese) -> group.name == english && !taken(groups.map { it.name } - group.name, portuguese) }
                ?.let { Change(group.id, true, group.name, it.second) }
        }
        val renamed = groups.flatMap { group ->
            group.categories.mapNotNull { category ->
                CATEGORIES[category.id]?.takeIf { (english, portuguese) -> category.name == english && !taken(group.categories.map { it.name } - category.name, portuguese) }
                    ?.let { Change(category.id, false, category.name, it.second, group.id) }
            }
        }
        // Offered only to a budget still on the English defaults, not to one the user already shaped.
        if (renamedGroups.isEmpty() && renamed.isEmpty()) return emptyList()
        val names = groups.flatMap { it.categories }.map { it.name } + renamed.map { it.to }
        fun missing(list: List<String>, group: ActualCategoryGroup?) = if (group == null) emptyList() else
            list.filterNot { taken(names, it) }.map { Change(null, false, null, it, group.id) }
        val expenses = groups.firstOrNull { it.id == "fc3825fd-b982-4b72-b768-5b30844cf832" } ?: groups.firstOrNull { !it.isIncome && !it.hidden }
        return renamedGroups + renamed + missing(EXPENSES, expenses) + missing(INCOME, groups.firstOrNull { it.isIncome })
    }
}
