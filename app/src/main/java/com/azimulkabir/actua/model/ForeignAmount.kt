package com.azimulkabir.actua.model

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * A purchase made in another currency, converted to the budget currency with a rate the user enters
 * (issue #1377). Nothing about it is stored except the converted amount and, in the notes, a record
 * such as `EUR 45.00 @ 1.08`.
 *
 * [rate] is how much one unit of [currency] is worth in the budget currency, so the budget amount is
 * [amount] × [rate].
 */
data class ForeignAmount(val currency: String, val amount: BigDecimal, val rate: BigDecimal) {

    /**
     * The budget-currency amount in stored integer units (cents), or null when it is zero after rounding
     * or larger than the keypad accepts (9 whole digits).
     *
     * The product is exact; it is rounded once, half up, to [STORED_DECIMALS] places. Half up matches
     * Actual's `amountToInteger` (`Math.round(amount * 100)`) for the positive sizes entered here, and
     * the budget's display decimals or hidden decimal places never change it.
     */
    fun budgetCents(): Long? {
        val cents = amount.multiply(rate).setScale(STORED_DECIMALS, RoundingMode.HALF_UP).unscaledValue()
        return cents.takeIf { it.signum() > 0 && it <= MAX_CENTS }?.toLong()
    }

    /** The note recording the original purchase, e.g. `EUR 45.00 @ 1.08`, with the numbers as typed. */
    fun noteSuffix(): String = "$currency ${amount.toPlainString()} @ ${rate.toPlainString()}"

    companion object {
        /** Stored amounts always carry two implied decimals, whatever the budget currency shows. */
        private const val STORED_DECIMALS = 2

        /** 999,999,999.99: the largest amount the keypad accepts. */
        private val MAX_CENTS = java.math.BigInteger.valueOf(99_999_999_999L)

        /**
         * Reads the three fields of the foreign amount form, or null when any is invalid: [currency] must be
         * a three-letter code, and [amount] and [rate] positive decimals.
         */
        fun parse(currency: String, amount: String, rate: String): ForeignAmount? {
            val code = normalizeCurrency(currency) ?: return null
            val foreign = parseDecimal(amount)?.takeIf { it.signum() > 0 } ?: return null
            val perUnit = parseDecimal(rate)?.takeIf { it.signum() > 0 } ?: return null
            return ForeignAmount(code, foreign, perUnit)
        }

        /** An ISO 4217-shaped code in upper case, e.g. `eur` → `EUR`, or null when it is not three letters. */
        fun normalizeCurrency(input: String): String? =
            input.trim().uppercase(java.util.Locale.ROOT).takeIf { CURRENCY_CODE.matches(it) }

        /**
         * A plain decimal typed with either `.` or `,` as the decimal separator and no grouping, e.g. `45`,
         * `45.5` or `1,08`. Returns null for anything else, including exponents and signs.
         */
        fun parseDecimal(input: String): BigDecimal? {
            val text = input.trim().replace(',', '.')
            if (!DECIMAL.matches(text)) return null
            return BigDecimal(text)
        }

        /**
         * [notes] with [suffix] appended after a space. When [previousSuffix] (the record added by an earlier
         * conversion in the same form) still ends the notes, it is replaced rather than repeated.
         */
        fun appendToNotes(notes: String, suffix: String, previousSuffix: String? = null): String {
            val base = previousSuffix
                ?.takeIf { it.isNotEmpty() && notes.trimEnd().endsWith(it) }
                ?.let { notes.trimEnd().removeSuffix(it) }
                ?: notes
            val trimmed = base.trimEnd()
            return if (trimmed.isEmpty()) suffix else "$trimmed $suffix"
        }

        /** [notes] without [suffix] when it ends them, e.g. after foreign entry is turned off again. */
        fun removeFromNotes(notes: String, suffix: String?): String {
            if (suffix.isNullOrEmpty() || !notes.trimEnd().endsWith(suffix)) return notes
            return notes.trimEnd().removeSuffix(suffix).trimEnd()
        }

        /** A keypad entry of [typedCents] (two implied decimals) in [currency] at [rate]. */
        fun fromKeypad(currency: String, typedCents: Long, rate: BigDecimal) =
            ForeignAmount(currency, BigDecimal.valueOf(typedCents, STORED_DECIMALS), rate)

        private val CURRENCY_CODE = Regex("[A-Z]{3}")
        private val DECIMAL = Regex("""\d+(\.\d*)?|\.\d+""")
    }
}
