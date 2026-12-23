package com.azimulkabir.actua.util

/**
 * Keeps CPF and CNPJ numbers off the screen. Banks send them inside account and payee names; what is stored does
 * not change (rules and matching depend on it), only what is shown.
 */
object PrivacyText {
    private const val DOCUMENT = "\\d{3}\\.\\d{3}\\.\\d{3}-\\d{2}|[0-9A-Z]{2}\\.[0-9A-Z]{3}\\.[0-9A-Z]{3}/[0-9A-Z]{4}-\\d{2}|\\d{14}|\\d{11}"
    private val ANY = Regex("(?<![0-9A-Za-z])(?:$DOCUMENT)(?![0-9A-Za-z])")

    /** " - 123.456.789-09" after a name: the name says enough, so the number goes away altogether. */
    private val SUFFIX = Regex("(?<=[^\\s\\-–·:])\\s+[-–]\\s+(?<![0-9A-Za-z])($DOCUMENT)(?![0-9A-Za-z])")

    /** [text] with every document hidden: dropped after a name, otherwise reduced to its middle digits. */
    fun mask(text: String): String {
        if (text.length < 11 || !mayHoldDocument(text)) return text
        val named = SUFFIX.replace(text) { if (isDocument(it.groupValues[1])) "" else it.value }
        return ANY.replace(named) { if (isDocument(it.value)) short(it.value) else it.value }
    }

    /** Whether [text] is nothing but a CPF or a CNPJ. */
    fun isDocument(text: String): Boolean {
        val trimmed = text.trim()
        val digits = trimmed.filter(Char::isLetterOrDigit)
        // Bare digits may be a phone or an order number: only valid check digits make them a document.
        return ANY.matches(trimmed) && (trimmed.length != digits.length || (if (digits.length == 11) validCpf(digits) else validCnpj(digits)))
    }

    /** The name to show for a counterparty: a bare document gives way to [description], what the bank called the operation. */
    fun title(party: String, description: String?): String =
        if (isDocument(party) && !description.isNullOrBlank()) mask(description) else mask(party)

    private fun short(document: String): String {
        val chars = document.filter(Char::isLetterOrDigit)
        return if (chars.length == 11) "***.${chars.substring(3, 6)}.${chars.substring(6, 9)}-**"
        else "**.${chars.substring(2, 5)}.${chars.substring(5, 8)}/****-**"
    }

    private fun mayHoldDocument(text: String): Boolean {
        var digits = 0
        for (char in text) if (char in '0'..'9' && ++digits >= 11) return true
        // From July 2026 a CNPJ may hold letters, but its shape stays.
        return '/' in text && '-' in text && '.' in text
    }

    private fun validCpf(digits: String): Boolean = digits.toSet().size > 1 && (9..10).all { size ->
        val sum = (0 until size).sumOf { (digits[it] - '0') * (size + 1 - it) }
        (sum * 10 % 11) % 10 == digits[size] - '0'
    }

    private fun validCnpj(digits: String): Boolean = digits.toSet().size > 1 && (12..13).all { size ->
        val sum = (0 until size).sumOf { (digits[it] - '0') * ((size - 1 - it) % 8 + 2) }
        (if (sum % 11 < 2) 0 else 11 - sum % 11) == digits[size] - '0'
    }
}
