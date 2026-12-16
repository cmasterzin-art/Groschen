package com.azimulkabir.actua.data.receipts

import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptAiClientTest {
    @Test
    fun customEndpointAcceptsLocalHttpAndRejectsPublicHttpAndUrlCredentials() {
        assertEquals(
            "http://192.168.1.10:11434/v1/chat/completions",
            custom("http://192.168.1.10:11434").endpoint().toString(),
        )
        assertEquals(
            "/api/v1/chat/completions",
            custom("https://example.com/api/v1/").endpoint().encodedPath,
        )
        for (url in listOf("http://example.com/v1", "https://user:key@example.com/v1", "https://example.com/?key=fake")) {
            assertThrows(IllegalArgumentException::class.java) { custom(url).endpoint() }
        }
    }

    @Test
    fun namedProvidersUseTheirOwnEndpointsAndAuthorization() {
        val expected = mapOf(
            ReceiptAiProvider.OPENAI to ("api.openai.com" to "Authorization"),
            ReceiptAiProvider.ANTHROPIC to ("api.anthropic.com" to "x-api-key"),
            ReceiptAiProvider.GEMINI to ("generativelanguage.googleapis.com" to "x-goog-api-key"),
            ReceiptAiProvider.OPENROUTER to ("openrouter.ai" to "Authorization"),
        )
        for ((provider, destination) in expected) {
            val config = ReceiptAiConfig(provider, "", provider.defaultModel, "test-key", false)
            val request = ReceiptAiClient.request(config, "Test prompt", "TESTJPEG")
            assertEquals(destination.first, request.url.host)
            assertEquals(if (provider == ReceiptAiProvider.OPENAI || provider == ReceiptAiProvider.OPENROUTER) "Bearer test-key" else "test-key", request.header(destination.second))
            val buffer = Buffer()
            requireNotNull(request.body).writeTo(buffer)
            assertTrue(buffer.readUtf8().contains("TESTJPEG"))
        }
    }

    @Test
    fun parsesExactAmountsAndRejectsInvalidFields() {
        val parsed = requireNotNull(ReceiptAiClient.parseFields(fields, 2))
        assertEquals(1613L, parsed.totalCents)
        assertFalse(parsed.incoming)
        assertEquals(LocalDate.of(2026, 12, 5), parsed.date)
        assertEquals("Tea", parsed.itemName)
        assertEquals("Credit card", parsed.paymentMethod)
        assertNull(ReceiptAiClient.parseFields(fields.replace("16.13", "16.131"), 2))
        assertNull(ReceiptAiClient.parseFields(fields.replace("16.13", "-16.13"), 2))
        assertNull(ReceiptAiClient.parseFields(fields.replace("2026-12-05", "2026-02-30"), 2))
        assertNull(ReceiptAiClient.parseFields(fields.replace("outflow", "transfer"), 2))
        assertNull(ReceiptAiClient.parseFields(fields + " trailing", 2))
    }

    @Test
    fun validTextOnlyResultReturnsFieldsAndInvalidResponseReturnsFallbackSignal() = runBlocking {
        MockWebServer().use { server ->
            val config = custom(server.url("/v1").toString(), textOnly = true)
            server.enqueue(MockResponse().setBody(chatResponse(fields)))
            val parsed = ReceiptAiClient.parse(config, "Paid 16.13", null, 2)
            assertEquals(1613L, parsed?.totalCents)
            val sent = server.takeRequest()
            assertEquals("/v1/chat/completions", sent.path)
            assertNull(sent.getHeader("Authorization"))
            val body = sent.body.readUtf8()
            assertTrue(body.contains("Paid 16.13"))
            assertFalse(body.contains("image_url"))

            server.enqueue(MockResponse().setBody(chatResponse("invalid")))
            assertNull(ReceiptAiClient.parse(config, "Paid 16.13", null, 2))
            server.enqueue(MockResponse().setResponseCode(401))
            assertNull(ReceiptAiClient.parse(config, "Paid 16.13", null, 2))
        }
    }

    @Test
    fun noReceiptPayloadMakesNoRequestAndRedirectsAreNeverFollowed() = runBlocking {
        MockWebServer().use { server ->
            val config = custom(server.url("/v1").toString())
            assertNull(ReceiptAiClient.parse(config, null, null, 2))
            assertEquals(0, server.requestCount)
            server.enqueue(MockResponse().setResponseCode(307).setHeader("Location", server.url("/redirect")))
            assertNull(ReceiptAiClient.parse(config, null, "TESTJPEG", 2))
            assertEquals(1, server.requestCount)
        }
    }

    @Test
    fun openRouterUsesFixedEndpointRequiredKeyAndOpenAiStyleBody() {
        val config = ReceiptAiConfig(ReceiptAiProvider.OPENROUTER, "http://ignored.example", "anthropic/claude-haiku-5-5:online", "test-key", false)
        val request = ReceiptAiClient.request(config, "Test prompt", "TESTJPEG")
        assertEquals("https://openrouter.ai/api/v1/chat/completions", request.url.toString())
        assertEquals("Bearer test-key", request.header("Authorization"))
        assertNull(request.header("HTTP-Referer"))
        assertNull(request.header("X-Title"))
        val buffer = Buffer()
        requireNotNull(request.body).writeTo(buffer)
        val body = JSONObject(buffer.readUtf8())
        assertEquals("anthropic/claude-haiku-5-5:online", body.getString("model"))
        assertEquals(1024, body.getInt("max_tokens"))
        val content = body.getJSONArray("messages").getJSONObject(0).getJSONArray("content")
        assertEquals("data:image/jpeg;base64,TESTJPEG", content.getJSONObject(1).getJSONObject("image_url").getString("url"))
        assertEquals("ok", ReceiptAiClient.responseText(ReceiptAiProvider.OPENROUTER, JSONObject(chatResponse("ok"))))
    }

    @Test
    fun openRouterRequiresAKey() {
        val config = ReceiptAiConfig(ReceiptAiProvider.OPENROUTER, "", "openai/gpt-4.1-mini", "", false)
        assertNull(runCatching { ReceiptAiClient.request(config, "Test prompt", null) }.getOrNull())
    }

    private fun custom(url: String, textOnly: Boolean = false) =
        ReceiptAiConfig(ReceiptAiProvider.CUSTOM, url, "test-model", "", textOnly)

    private fun chatResponse(content: String): String =
        """{"choices":[{"message":{"content":${JSONObject.quote(content)}}}]}"""

    private val fields = """
        {"amount":"16.13","direction":"outflow","date":"2026-12-05","payee":"Market",
         "payment_method":"Credit card","item_name":"Tea","category_hint":"Groceries"}
    """.trimIndent()
}
