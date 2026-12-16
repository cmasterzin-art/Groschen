package com.azimulkabir.actua.data.receipts

import java.util.Locale
import okio.Buffer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptAiCostTest {
    @Test
    fun `claude haiku 5_5 is the default and has an estimate`() {
        assertEquals(ReceiptAiProvider.ANTHROPIC, ReceiptAiProvider.entries.first())
        assertEquals("claude-haiku-5-5", ReceiptAiProvider.ANTHROPIC.defaultModel)
        assertNotNull(ReceiptAiCost.priceFor(ReceiptAiProvider.ANTHROPIC, ReceiptAiProvider.ANTHROPIC.defaultModel))
    }

    @Test
    fun `photo scan with haiku 5_5 costs about five hundredths of a cent`() {
        val price = requireNotNull(ReceiptAiCost.priceFor(ReceiptAiProvider.ANTHROPIC, "claude-haiku-5-5"))
        // 2,200 input tokens at $0.10/M plus 500 output tokens at $0.50/M = $0.00047.
        val photo = ReceiptAiCost.perScanMicroCents(price, textOnly = false)
        assertEquals(47_000L, photo)
        assertEquals("$0.00047", ReceiptAiCost.formatUsd(photo, Locale.US))
        assertEquals("$0.047", ReceiptAiCost.formatUsd(photo * 100, Locale.US))
        assertTrue(ReceiptAiCost.perScanMicroCents(price, textOnly = true) < photo)
    }

    @Test
    fun `larger amounts keep two decimal places`() {
        val opus = requireNotNull(ReceiptAiCost.priceFor(ReceiptAiProvider.ANTHROPIC, "claude-opus-5-5"))
        // 2,200 × $4/M + 500 × $20/M = $0.0188 per scan, $1.88 per 100.
        assertEquals("$0.019", ReceiptAiCost.formatUsd(ReceiptAiCost.perScanMicroCents(opus, false), Locale.US))
        assertEquals("$1.90", ReceiptAiCost.formatUsd(ReceiptAiCost.perScanMicroCents(opus, false) * 100, Locale.US))
    }

    @Test
    fun `lookup ignores case, spaces and the gemini models prefix but not the provider`() {
        assertNotNull(ReceiptAiCost.priceFor(ReceiptAiProvider.GEMINI, " models/Gemini-3.8-Flash "))
        assertNull(ReceiptAiCost.priceFor(ReceiptAiProvider.OPENAI, "claude-haiku-5-5"))
        assertNull(ReceiptAiCost.priceFor(ReceiptAiProvider.CUSTOM, "claude-haiku-5-5"))
        assertNotNull(ReceiptAiCost.priceFor(ReceiptAiProvider.OPENROUTER, ReceiptAiProvider.OPENROUTER.defaultModel))
        assertNull(ReceiptAiCost.priceFor(ReceiptAiProvider.ANTHROPIC, "claude-unknown"))
    }

    @Test
    fun `model choices are the provider's listed models, with none for a custom server`() {
        assertEquals(
            listOf("claude-haiku-5-5", "claude-sonnet-5-5", "claude-opus-5-5"),
            ReceiptAiCost.modelsFor(ReceiptAiProvider.ANTHROPIC),
        )
        assertTrue(ReceiptAiCost.modelsFor(ReceiptAiProvider.CUSTOM).isEmpty())
        ReceiptAiProvider.entries.filter { it != ReceiptAiProvider.CUSTOM }.forEach { provider ->
            assertTrue(provider.name, ReceiptAiCost.modelsFor(provider).all { ReceiptAiCost.priceFor(provider, it) != null })
        }
    }

    @Test
    fun `every listed model is a valid model ID for its provider`() {
        ReceiptAiCost.listed.forEach { price ->
            ReceiptAiConfig(price.provider, "", price.model, "test-key", false).endpoint()
        }
    }

    @Test
    fun `claude requests leave room for thinking before the answer`() {
        val config = ReceiptAiConfig(ReceiptAiProvider.ANTHROPIC, "", "claude-haiku-5-5", "test-key", false)
        val body = Buffer().also { requireNotNull(ReceiptAiClient.request(config, "Prompt", null).body).writeTo(it) }
        assertEquals(4096, JSONObject(body.readUtf8()).getInt("max_tokens"))
    }
}
