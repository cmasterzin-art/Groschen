package com.azimulkabir.actua.data.receipts

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/**
 * A model's standard list price in US cents per million tokens. Estimates only: providers change prices, bill
 * thinking as output, and count image tokens their own way. Prices were checked on [ReceiptAiCost.PRICES_CHECKED].
 */
internal data class ReceiptAiModelPrice(
    val provider: ReceiptAiProvider,
    val model: String,
    val inputCentsPerMillion: Long,
    val outputCentsPerMillion: Long,
)

internal object ReceiptAiCost {
    const val PRICES_CHECKED = "2026-12"

    /** One receipt photo at the 1,600 px limit (about 1,600 image tokens) plus the extraction prompt. */
    const val PHOTO_INPUT_TOKENS = 2_200L

    /** The prompt plus typical on-device OCR text of one receipt. */
    const val TEXT_INPUT_TOKENS = 1_200L

    /** The JSON reply plus the thinking current models do by default. */
    const val OUTPUT_TOKENS = 500L

    /** Mainstream models shown on the settings page, cheapest first within each provider. */
    val listed: List<ReceiptAiModelPrice> = listOf(
        ReceiptAiModelPrice(ReceiptAiProvider.ANTHROPIC, "claude-haiku-5-5", 10, 50),
        ReceiptAiModelPrice(ReceiptAiProvider.ANTHROPIC, "claude-sonnet-5-5", 200, 1_000),
        ReceiptAiModelPrice(ReceiptAiProvider.ANTHROPIC, "claude-opus-5-5", 400, 2_000),
        ReceiptAiModelPrice(ReceiptAiProvider.OPENAI, "gpt-6-luna", 10, 50),
        ReceiptAiModelPrice(ReceiptAiProvider.OPENAI, "gpt-4.1-mini", 40, 160),
        ReceiptAiModelPrice(ReceiptAiProvider.OPENAI, "gpt-6.2-sol", 200, 1_000),
        ReceiptAiModelPrice(ReceiptAiProvider.GEMINI, "gemini-3.5-flash-lite", 30, 250),
        // Google's price from 2027-01-01; it is half that until the end of 2026.
        ReceiptAiModelPrice(ReceiptAiProvider.GEMINI, "gemini-3.8-flash", 150, 750),
        // OpenRouter passes the model provider's list price through; its own fee is on credit purchases.
        ReceiptAiModelPrice(ReceiptAiProvider.OPENROUTER, "anthropic/claude-haiku-5-5", 10, 50),
        ReceiptAiModelPrice(ReceiptAiProvider.OPENROUTER, "openai/gpt-4.1-mini", 40, 160),
    )

    /** Models with a known price that are not worth listing, such as earlier defaults a saved setup may still use. */
    private val unlisted = listOf(
        ReceiptAiModelPrice(ReceiptAiProvider.ANTHROPIC, "claude-haiku-4-5", 100, 500),
    )

    /** The listed model IDs for [provider], offered as choices for the Model field; empty for a custom server. */
    fun modelsFor(provider: ReceiptAiProvider): List<String> = listed.filter { it.provider == provider }.map { it.model }

    fun priceFor(provider: ReceiptAiProvider, model: String): ReceiptAiModelPrice? {
        val id = model.trim().lowercase(Locale.ROOT).removePrefix("models/")
        return (listed + unlisted).firstOrNull { it.provider == provider && it.model == id }
    }

    /** The estimated cost of one scan in millionths of a US cent. */
    fun perScanMicroCents(price: ReceiptAiModelPrice, textOnly: Boolean): Long {
        val input = if (textOnly) TEXT_INPUT_TOKENS else PHOTO_INPUT_TOKENS
        return input * price.inputCentsPerMillion + OUTPUT_TOKENS * price.outputCentsPerMillion
    }

    /** [microCents] as US dollars rounded to two significant digits, for example "$0.00047". */
    fun formatUsd(microCents: Long, locale: Locale): String {
        val dollars = BigDecimal.valueOf(microCents).movePointLeft(8).round(MathContext(2, RoundingMode.HALF_UP))
        val format = NumberFormat.getCurrencyInstance(locale).apply {
            currency = Currency.getInstance("USD")
            minimumFractionDigits = maxOf(2, dollars.scale())
            maximumFractionDigits = maxOf(2, dollars.scale())
        }
        return format.format(dollars)
    }
}
