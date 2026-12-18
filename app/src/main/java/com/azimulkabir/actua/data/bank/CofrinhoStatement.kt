package com.azimulkabir.actua.data.bank

import org.json.JSONArray

/**
 * Groschen only: recognizes cofrinho movements in a checking account's statement by words in the
 * payee, imported payee or notes, for banks whose cofrinhos Pluggy does not list. The words live in
 * the synced preference [PREFERENCE_ID] (JSON array); absent means [DEFAULT_KEYWORDS], `[]` means off.
 */
object CofrinhoStatement {
    const val PREFERENCE_ID = "groschen-cofrinho-keywords"
    val DEFAULT_KEYWORDS = listOf("cofrinho", "reserva", "reservado", "caixinha", "dinheiro guardado")

    fun keywords(preference: String?): List<String> {
        if (preference == null) return DEFAULT_KEYWORDS
        val array = runCatching { JSONArray(preference) }.getOrNull() ?: return DEFAULT_KEYWORDS
        return clean((0 until array.length()).map { array.optString(it) })
    }

    fun serialize(keywords: List<String>): String = JSONArray(clean(keywords)).toString()

    /** Whether any of [texts] contains one of [keywords], ignoring case and accents. */
    fun matches(texts: List<String?>, keywords: List<String>): Boolean {
        if (keywords.isEmpty()) return false
        val words = keywords.map(BankCategorySuggestions::normalize)
        return texts.filterNotNull().map(BankCategorySuggestions::normalize).any { text -> words.any(text::contains) }
    }

    private fun clean(keywords: List<String>): List<String> =
        keywords.map(String::trim).filter(String::isNotEmpty).distinctBy(BankCategorySuggestions::normalize)
}
