package com.azimulkabir.actua.ui.components

// A lone separator is decimal. Do not guess whether "1.234" is a rounded fraction or a thousand.
private val plainBalance = Regex("""-?(?:[0-9]+(?:[.,][0-9]{0,2})?|[.,][0-9]{1,2})""")
private val groupedBalance = Regex("""-?[0-9]{1,3}(?:\.[0-9]{3})+,[0-9]{1,2}""")
private val groupedBalanceUS = Regex("""-?[0-9]{1,3}(?:,[0-9]{3})+\.[0-9]{1,2}""")

/** Keep the sign and every cent. Reject malformed input instead of deleting digits or rounding. */
internal fun normalizeStartingBalance(input: String): String? {
    val text = input.trim().replace('−', '-')
    val normalized = when {
        text.isEmpty() -> "0"
        plainBalance.matches(text) -> text.replace(',', '.')
        groupedBalance.matches(text) -> text.replace(".", "").replace(',', '.')
        groupedBalanceUS.matches(text) -> text.replace(",", "")
        else -> return null
    }
    return normalized.takeIf { parseInputCents(it) != null }
}
