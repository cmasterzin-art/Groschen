package com.azimulkabir.actua.data.bank

import java.text.Normalizer

/**
 * Groschen only: a first guess for which budget category fits a Pluggy category name. Only a
 * suggestion; nothing is saved until the user confirms it.
 */
object BankCategorySuggestions {
    /** Pluggy name words (English) → words found in budget category names (Portuguese and English). Order matters. */
    private val TABLE: List<Pair<List<String>, List<String>>> = listOf(
        // Before "interest" and "income", which also name what a balance earns.
        listOf("proceeds", "dividend", "rendimento", "investment income") to listOf("rendimento", "interest", "dividend"),
        listOf("streaming", "subscription", "digital services", "assinatura") to listOf("assinatura", "subscription", "lazer", "entretenimento", "leisure", "fun"),
        listOf("loan", "financing", "emprestimo", "debt", "financiamento") to listOf("divida", "emprestimo", "debt", "loan"),
        listOf("grocer", "supermarket", "supermercado", "mercearia") to listOf("supermercado", "mercado", "grocer"),
        listOf("restaurant", "food", "drink", "delivery", "restaurante", "alimentacao", "eating out") to listOf("alimentacao", "restaurante", "comida", "food", "dining"),
        listOf("pharmac", "drugstore", "farmacia") to listOf("farmacia", "saude", "health", "pharmac"),
        listOf("health", "hospital", "doctor", "dentist", "saude", "medic") to listOf("saude", "health", "medic"),
        listOf("taxi", "ride", "transport", "fuel", "gas station", "parking", "toll", "public transport", "transporte", "combustivel", "pedagio", "estacionamento", "automotive") to
            listOf("transporte", "combustivel", "uber", "transport", "car"),
        listOf("education", "school", "course", "university", "educacao", "escola") to listOf("educacao", "escola", "curso", "education"),
        listOf("rent", "housing", "mortgage", "aluguel", "moradia", "condominio", "houseware") to listOf("moradia", "aluguel", "casa", "housing", "rent"),
        listOf("electricity", "water", "utilities", "telecom", "internet", "phone", "mobile", "energia", "telefon") to
            listOf("contas", "luz", "agua", "internet", "telefone", "celular", "utilities", "bills"),
        listOf("entertainment", "leisure", "cinema", "games", "gaming", "sport", "lazer", "tickets") to listOf("lazer", "entretenimento", "leisure", "fun"),
        listOf("travel", "hotel", "airline", "flight") to listOf("viagem", "viagens", "travel"),
        listOf("clothing", "shopping", "electronics", "online shopping", "compras", "vestuario") to listOf("compras", "roupa", "vestuario", "shopping"),
        listOf("pet") to listOf("pet", "animais", "animal"),
        listOf("insurance") to listOf("seguro", "insurance"),
        listOf("tax", "imposto") to listOf("imposto", "taxa", "tax"),
        listOf("bank fee", "fees", "interest") to listOf("tarifa", "banco", "juros", "fees"),
        listOf("salary", "wage", "payroll", "salario") to listOf("salario", "renda", "salary", "income"),
        listOf("income", "earning", "refund") to listOf("renda", "receita", "salario", "income"),
    )

    /** The id of the first budget category (id, name) that fits [pluggyLabel], or null. */
    fun suggest(pluggyLabel: String, categories: List<Pair<String, String>>): String? {
        val label = normalize(pluggyLabel)
        val tokens = TABLE.firstOrNull { (keys, _) -> keys.any(label::contains) }?.second ?: return null
        val names = categories.map { (id, name) -> id to normalize(name) }
        // The words are in order of preference, whatever the order of the budget's categories.
        return tokens.firstNotNullOfOrNull { token -> names.firstOrNull { token in it.second } }?.first
    }

    internal fun normalize(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase()
}
