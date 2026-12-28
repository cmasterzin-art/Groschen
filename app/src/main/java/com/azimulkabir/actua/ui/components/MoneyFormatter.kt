package com.azimulkabir.actua.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import kotlin.math.absoluteValue

/** One device preference for app UI, read even inside ordinary formatter calls. Snapshot state
 * invalidates already-visible rows when privacy is toggled. Widgets resolve their own preference.
 * Production writes come only from the navigation composition on the main thread. */
object BalanceVisibility {
    var hidden by mutableStateOf(false)
}

internal const val HIDDEN_AMOUNT = "••••"

object CurrencyDisplay {
    @Volatile var code: String = "USD"
    @Volatile var symbolOnly: Boolean = true

    /**
     * Fraction digits the open budget's synced currency shows (`CurrencyDecimals`): 0 for JPY, KRW and
     * IRR, otherwise 2. This only changes how an amount is shown and typed. Stored amounts always keep
     * [STORED_DECIMALS] implied decimals, so ¥1,500 is stored as 150000.
     */
    @Volatile var decimalPlaces: Int = 2

    /** Actual's `currencySymbolPosition` `after`: `1,000.00€` instead of `€1,000.00`. */
    @Volatile var symbolAfterAmount: Boolean = false

    /** Actual's `currencySpaceBetweenAmountAndSymbol`: a narrow no-break space between them. */
    @Volatile var spaceBetweenAmountAndSymbol: Boolean = false
}

/**
 * Implied decimals of every stored amount, whatever the currency (Actual stores ¥1,500 as 150000, as it
 * does $1,500.00 as 150000).
 */
const val STORED_DECIMALS = 2

/** 10^[decimalPlaces]: stored integer units per whole currency unit when left at the default. */
internal fun minorUnitsPerWhole(decimalPlaces: Int = STORED_DECIMALS): Long {
    var scale = 1L
    repeat(decimalPlaces) { scale *= 10 }
    return scale
}

object NumberDisplay {
    @Volatile var format: String = "System default"
}

fun formatMoneyCents(
    cents: Long,
    hideDecimalPlaces: Boolean,
    showPositiveSign: Boolean = false,
    respectBalanceVisibility: Boolean = true,
): String {
    if (respectBalanceVisibility && BalanceVisibility.hidden) return HIDDEN_AMOUNT
    val magnitude = cents.absoluteValue
    val scale = minorUnitsPerWhole()
    val showsFraction = !hideDecimalPlaces && CurrencyDisplay.decimalPlaces > 0
    val roundsToWhole = !showsFraction
    // Hidden decimals round half away from zero, like Actual's Intl.NumberFormat with no fraction digits.
    val roundsUp = roundsToWhole && magnitude % scale * 2 >= scale
    val wholeUnits = magnitude / scale + (if (roundsUp) 1L else 0L)
    val sign = when {
        // Actual shows an amount that rounds to zero as "0", never "-0".
        cents < 0 && !(roundsToWhole && wholeUnits == 0L) -> "−"
        cents > 0 && showPositiveSign -> "+"
        else -> ""
    }
    val whole = formatWholeNumber(wholeUnits, NumberDisplay.format)
    val decimalSeparator = when (NumberDisplay.format) {
        "1.234,56", "1 234,56" -> ","
        "1,234.56", "1’234.56", "1234.56", "1,23,456.78" -> "."
        // Grouping follows the locale here, so the decimals must too: 1.234,56, never 1.234.56.
        else -> java.text.DecimalFormatSymbols.getInstance(Locale.getDefault()).decimalSeparator.toString()
    }
    val decimals = if (!showsFraction) "" else
        "$decimalSeparator${(magnitude % scale).toString().padStart(STORED_DECIMALS, '0')}"
    return sign + withCurrencySymbol("$whole$decimals")
}

/**
 * [amount] with the display currency [symbol] on the side Actual's `currencySymbolPosition` puts it,
 * separated by a narrow no-break space when `currencySpaceBetweenAmountAndSymbol` is on.
 * Amount entry fields use this too, so typed and displayed amounts match.
 */
fun withCurrencySymbol(amount: String, symbol: String = currencyInputPrefix()): String {
    if (symbol.isEmpty()) return amount
    val space = if (CurrencyDisplay.spaceBetweenAmountAndSymbol) "\u202F" else ""
    return if (CurrencyDisplay.symbolAfterAmount) "$amount$space$symbol" else "$symbol$space$amount"
}

// NumberFormat construction does a locale resource lookup and isn't cheap; this path is hit
// once or more per budget/transaction row, per recomposition, so a fresh instance per call adds
// up while scrolling. Cached per-thread (NumberFormat instances aren't thread-safe to share)
// rather than per-call.
private val integerFormatCache = ThreadLocal.withInitial { mutableMapOf<Locale, NumberFormat>() }

internal fun formatWholeNumber(value: Long, format: String, locale: Locale = Locale.getDefault()): String = when (format) {
    "1,234.56" -> grouped(value, 3, ",")
    "1.234,56" -> grouped(value, 3, ".")
    "1 234,56" -> grouped(value, 3, " ")
    "1’234.56" -> grouped(value, 3, "’")
    "1234.56" -> value.toString()
    "1,23,456.78" -> grouped(value, 3, ",", secondarySize = 2)
    else -> integerFormatCache.get().getOrPut(locale) { NumberFormat.getIntegerInstance(locale) }.format(value)
}

private fun grouped(value: Long, primarySize: Int, separator: String, secondarySize: Int = primarySize): String {
    val digits = value.toString()
    if (digits.length <= primarySize) return digits
    val tail = digits.takeLast(primarySize)
    val head = digits.dropLast(primarySize)
    val groups = mutableListOf<String>()
    var end = head.length
    while (end > 0) {
        val start = (end - secondarySize).coerceAtLeast(0)
        groups += head.substring(start, end)
        end = start
    }
    return groups.asReversed().plus(tail).joinToString(separator)
}

/** Currency prefix used by editable amount fields so they match the selected display currency. */
fun currencyInputPrefix(): String {
    val currency = CurrencyDisplay.code
    if (currency.isBlank()) return ""
    return if (CurrencyDisplay.symbolOnly) narrowCurrencySymbol(currency)
    else if (currency == "BDT") "৳"
    else runCatching { Currency.getInstance(currency).getSymbol(Locale.getDefault()) }.getOrDefault(currency)
}

private fun narrowCurrencySymbol(code: String): String = when (code) {
    "BDT" -> "৳"
    "USD", "CAD", "AUD", "NZD", "SGD", "MXN" -> "$"
    "EUR" -> "€"
    "GBP" -> "£"
    "JPY", "CNY" -> "¥"
    "INR" -> "₹"
    "AED" -> "د.إ"
    "SAR" -> "ر.س"
    "ARS" -> "Arg$"
    "BRL" -> "R$"
    "BYN" -> "Br"
    "CHF" -> "CHF"
    "CLP" -> "CLP$"
    "COP" -> "Col$"
    "CRC" -> "₡"
    "CZK" -> "Kč"
    "DKK", "NOK", "SEK" -> "kr"
    "DOP" -> "RD$"
    "EGP" -> "ج.م"
    "GTQ" -> "Q"
    "HKD" -> "HK$"
    "HUF" -> "Ft"
    "IDR" -> "Rp"
    "ILS" -> "₪"
    "IRR" -> "﷼"
    "JMD" -> "J$"
    "KRW" -> "₩"
    "LKR", "PKR" -> "Rs."
    "MDL" -> "L"
    "MKD" -> "ден"
    "MYR" -> "RM"
    "PEN" -> "S/"
    "PHP" -> "₱"
    "PLN" -> "zł"
    "QAR" -> "ر.ق"
    "RON" -> "lei"
    "RSD" -> "дин"
    "RUB" -> "₽"
    "THB" -> "฿"
    "TRY" -> "₺"
    "TWD" -> "NT$"
    "UAH" -> "₴"
    "UYU" -> "\$U"
    "TZS" -> "TSh"
    "UZS" -> "UZS"
    "ZAR" -> "R"
    else -> runCatching { Currency.getInstance(code).symbol }.getOrDefault(code)
}

/**
 * An amount for an edit field. Whole units for a currency without decimals (¥1,500 is typed as 1500), but
 * a stored fraction is kept (1500.50) so saving the text unedited cannot round it away.
 */
fun centsToInput(cents: Long): String {
    val magnitude = cents.absoluteValue
    val scale = minorUnitsPerWhole()
    if (CurrencyDisplay.decimalPlaces == 0 && magnitude % scale == 0L) return (magnitude / scale).toString()
    val decimal = (magnitude % scale).toString().padStart(STORED_DECIMALS, '0')
    return "${magnitude / scale}.$decimal"
}

/** Typed amount → stored integer ([STORED_DECIMALS] implied decimals); more than two decimals are rejected. */
fun parseInputCents(value: String): Long? = runCatching {
    value.trim().toBigDecimal().movePointRight(STORED_DECIMALS).longValueExact()
}.getOrNull()
