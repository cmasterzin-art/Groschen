package com.azimulkabir.actua.data.bank

import java.text.Normalizer

/**
 * Groschen only: a first guess for which budget category fits a Pluggy category name. Only a
 * suggestion; nothing is saved until the user confirms it.
 */
object BankCategorySuggestions {
    /** Pluggy name words (English) → words found in budget category names (Portuguese and English). Order matters. */
    private val TABLE: List<Pair<List<String>, List<String>>> = listOf(
        listOf("grocer", "supermarket") to listOf("supermercado", "mercado", "grocer"),
        listOf("restaurant", "food", "drink", "delivery") to listOf("alimentacao", "restaurante", "comida", "food", "dining"),
        listOf("pharmac", "drugstore") to listOf("farmacia", "saude", "health", "pharmac"),
        listOf("health", "hospital", "doctor", "dentist") to listOf("saude", "health", "medic"),
        listOf("taxi", "ride", "transport", "fuel", "gas station", "parking", "toll", "public transport") to
            listOf("transporte", "combustivel", "uber", "transport", "car"),
        listOf("education", "school", "course", "university") to listOf("educacao", "escola", "curso", "education"),
        listOf("rent", "housing", "mortgage") to listOf("moradia", "aluguel", "casa", "housing", "rent"),
        listOf("electricity", "water", "utilities", "telecom", "internet", "phone", "mobile") to
            listOf("contas", "luz", "agua", "internet", "telefone", "celular", "utilities", "bills"),
        listOf("streaming", "entertainment", "leisure", "cinema", "games", "sport") to listOf("lazer", "entretenimento", "leisure", "fun"),
        listOf("travel", "hotel", "airline", "flight") to listOf("viagem", "viagens", "travel"),
        listOf("clothing", "shopping", "electronics", "online shopping") to listOf("compras", "roupa", "vestuario", "shopping"),
        listOf("pet") to listOf("pet", "animais", "animal"),
        listOf("insurance") to listOf("seguro", "insurance"),
        listOf("tax") to listOf("imposto", "taxa", "tax"),
        listOf("bank fee", "fees", "interest") to listOf("tarifa", "banco", "juros", "fees"),
        listOf("salary", "wage", "payroll") to listOf("salario", "renda", "salary", "income"),
        listOf("income", "earning", "refund") to listOf("renda", "receita", "salario", "income"),
    )

    /** The id of the first budget category (id, name) that fits [pluggyLabel], or null. */
    fun suggest(pluggyLabel: String, categories: List<Pair<String, String>>): String? {
        val label = normalize(pluggyLabel)
        val tokens = TABLE.firstOrNull { (keys, _) -> keys.any(label::contains) }?.second ?: return null
        return categories.firstOrNull { (_, name) -> normalize(name).let { n -> tokens.any(n::contains) } }?.first
    }

    internal fun normalize(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase()
}
