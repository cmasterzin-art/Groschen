package com.azimulkabir.actua.data.ai

import com.azimulkabir.actua.data.receipts.ReceiptAiConfig
import com.azimulkabir.actua.data.receipts.ReceiptAiProvider
import com.azimulkabir.actua.model.PickerChoices
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionTextDraftTest {
    @Test
    fun parsesExactStoredCentsAndAnExplicitDate() {
        val draft = requireNotNull(TransactionTextDraftClient.parse(
            """{"amount":"1500","currency":"JPY","direction":"outflow","date":"2026-12-05","payee":"Market"}""",
            "JPY",
        ))

        assertEquals(150000L, draft.amountCents)
        assertEquals(false, draft.incoming)
        assertEquals(LocalDate.of(2026, 12, 5), draft.date)
        assertEquals("Market", draft.payee)
        assertNull(draft.account)
    }

    @Test
    fun ignoresInvalidFieldsAndKeepsThePayeeHintForLocalResolution() {
        val draft = requireNotNull(TransactionTextDraftClient.parse(
            """{"amount":"42.501","direction":"transfer","date":"2026-02-30","payee":"Transfer: Checking","notes":"Gift"}""",
            "USD",
        ))

        assertNull(draft.amountCents)
        assertNull(draft.incoming)
        assertNull(draft.date)
        assertEquals("Transfer: Checking", draft.payee)
        assertEquals("Gift", draft.notes)
        assertNull(TransactionTextDraftClient.parse("""{"amount":"42.50","currency":"EUR"}""", "USD"))
        assertNull(TransactionTextDraftClient.parse("""{"date":"tomorrow"}""", "USD"))
        assertNull(TransactionTextDraftClient.parse("""{"amount":"42.50"} more text""", "USD"))
    }

    @Test
    fun matchesVisibleChoicesLocallyWithoutGuessingDuplicateNames() {
        val accounts = PickerChoices.accounts(listOf("one" to "Visa", "two" to "Visa"))
        assertNull(resolveTransactionDraftChoice("visa", accounts, accounts.labels))
        assertEquals("Visa (2)", resolveTransactionDraftChoice("visa (2)", accounts, accounts.labels))

        val categories = PickerChoices.categories(
            listOf("Food" to ("food" to "Groceries"), "Other" to ("hidden" to "Other")),
            hiddenIds = setOf("hidden"),
        )
        assertEquals("Groceries", resolveTransactionDraftChoice("groceries", categories, categories.labels))
        assertNull(resolveTransactionDraftChoice("Other", categories, categories.labels))
        assertNull(resolveTransactionDraftChoice("Grocer", categories, categories.labels))
    }

    @Test
    fun prefersExactThenNormalizedThenUniqueWholeWords() {
        val choices = PickerChoices.accounts(
            listOf("wallet" to "Vïsa", "long" to "Chase Visa", "regular" to "Debit Card", "extra" to "Debit Gold Card"),
        )
        assertEquals("Vïsa", resolveTransactionDraftChoice("VISA", choices, choices.labels))
        assertEquals("Debit Card", resolveTransactionDraftChoice("  debit— cards  ", choices, choices.labels))
        assertEquals("Chase Visa", resolveTransactionDraftChoice("chase", choices, choices.labels))
        assertNull(resolveTransactionDraftChoice("card", choices, choices.labels))
        assertNull(resolveTransactionDraftChoice("vis", choices, choices.labels))
    }

    @Test
    fun categoryGroupQualifiersDisambiguateAndSingularsMatchPlurals() {
        val choices = PickerChoices.categories(listOf(
            "Food" to ("food" to "Groceries"),
            "Holiday" to ("holiday" to "Groceries"),
            "Health" to ("health" to "Pharmacies"),
            "Hidden" to ("hidden" to "Pharmacy"),
        ), hiddenIds = setOf("hidden"))
        assertNull(resolveTransactionDraftChoice("grocery", choices, choices.labels))
        assertEquals("Groceries (Food)", resolveTransactionDraftChoice("FOOD : grocery", choices, choices.labels))
        assertEquals("Pharmacies", resolveTransactionDraftChoice("pharmacy", choices, choices.labels))
    }

    @Test
    fun normalizesNonLatinWordsWithoutRemovingMeaningfulMarks() {
        val choices = PickerChoices.accounts(listOf(
            "jp" to "ガス", "cn" to "中国银行", "ru" to "Счёт Банк",
        ))
        assertEquals("ガス", resolveTransactionDraftChoice("カ\u3099ス", choices, choices.labels))
        assertNull(resolveTransactionDraftChoice("カス", choices, choices.labels))
        assertEquals("中国银行", resolveTransactionDraftChoice("中国银行", choices, choices.labels))
        assertEquals("Счёт Банк", resolveTransactionDraftChoice("счёт　банк！", choices, choices.labels))
    }

    @Test
    fun reusesPayeesOnlyWhenTheBestMatchIsUnique() {
        val options = listOf("Costco Wholesale", "Chase Market", "Chase Pharmacy", "Transfer: Chase Visa")
        fun match(hint: String) = resolveTransactionDraftPayee(hint, options, "Transfer: ")
        assertEquals("Costco Wholesale", match("costco"))
        assertNull(match("chase"))
        assertEquals("VISA", match("VISA"))
        assertEquals("Transfer: Chase Visa", match("transfer:visa"))
        assertNull(match("Transfer: Unknown"))
        assertNull(match("Transfer: Old Chase Visa"))
        assertEquals("New shop", match("New shop"))
        assertNull(resolveTransactionDraftPayee("Market", listOf("Market", "Market"), "Transfer: "))
    }

    @Test
    fun sendsDescriptionAndReferenceDateAsTextAndCanRetryAfterFailure() = runBlocking {
        MockWebServer().use { server ->
            val config = ReceiptAiConfig(ReceiptAiProvider.CUSTOM, server.url("/v1").toString(), "test-model", "", true)
            val today = LocalDate.of(2026, 12, 8)
            val input = "Paid 42.50 at the market yesterday"
            server.enqueue(MockResponse().setResponseCode(503))
            server.enqueue(MockResponse().setBody(
                """{"choices":[{"message":{"content":${JSONObject.quote(
                    """{"amount":"42.50","direction":"outflow","date":"2026-12-07","payee":"Market"}""",
                )}}}]}""",
            ))

            assertNull(TransactionTextDraftClient.generate(config, input, today, "USD"))
            val draft = requireNotNull(TransactionTextDraftClient.generate(config, input, today, "USD"))
            assertEquals(4250L, draft.amountCents)
            assertEquals(LocalDate.of(2026, 12, 7), draft.date)
            val failed = requireNotNull(server.takeRequest(5, TimeUnit.SECONDS)).body.readUtf8()
            val retried = requireNotNull(server.takeRequest(5, TimeUnit.SECONDS)).body.readUtf8()
            assertEquals(failed, retried)
            val content = JSONObject(retried).getJSONArray("messages").getJSONObject(0).getJSONArray("content")
            assertEquals(1, content.length())
            val prompt = content.getJSONObject(0).getString("text")
            assertTrue(prompt.contains(input))
            assertTrue(prompt.contains(today.toString()))
            assertFalse(prompt.contains("USD"))
        }
    }
}
