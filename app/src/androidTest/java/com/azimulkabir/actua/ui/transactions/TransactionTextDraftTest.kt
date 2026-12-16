package com.azimulkabir.actua.ui.transactions

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.compose.ui.test.waitUntilDoesNotExist
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.receipts.ReceiptAiConfig
import com.azimulkabir.actua.data.receipts.ReceiptAiProvider
import com.azimulkabir.actua.data.security.CredentialStore
import com.azimulkabir.actua.model.Transaction
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
class TransactionTextDraftTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun retryKeepsTheDescriptionAndDraftRequiresSave() {
        val credentials = CredentialStore(compose.activity)
        val previous = credentials.receiptAiConfig()
        val previouslyEnabled = credentials.receiptAiEnabled
        var saved: Transaction? = null
        val input = "Paid 42.50 at the market with Visa on Dec 7, 2026"
        MockWebServer().use { server ->
            val result = """{"amount":"42.50","direction":"outflow","date":"2026-12-07","payee":"Market","account":"visa","category":"groceries"}"""
            server.enqueue(MockResponse().setResponseCode(503))
            server.enqueue(MockResponse().setBody("""{"choices":[{"message":{"content":${JSONObject.quote(result)}}}]}"""))
            try {
                credentials.enableReceiptAi(ReceiptAiConfig(
                    ReceiptAiProvider.CUSTOM, server.url("/v1").toString(), "test-model", "", false,
                ))
                compose.setContent {
                    MaterialTheme {
                        AddTransactionScreen(
                            editing = null,
                            onBack = {},
                            onSave = { saved = it },
                            accountOptions = listOf("Checking", "Visa"),
                            categoryOptions = listOf("Groceries"),
                        )
                    }
                }

                pressBack()
                compose.onNodeWithText(compose.activity.getString(R.string.transaction_ai_draft_title)).performScrollTo().performClick()
                val field = compose.onNode(hasSetTextAction() and hasAnyAncestor(isDialog()))
                field.performTextInput(input)
                val send = compose.onNodeWithText(compose.activity.getString(R.string.transaction_ai_draft_send))
                compose.waitUntilAtLeastOneExists(hasText(server.url("/v1/chat/completions").toString(), substring = true), 10_000)
                assertEquals(0, server.requestCount)

                send.performClick()
                compose.waitUntilAtLeastOneExists(hasText(compose.activity.getString(R.string.transaction_ai_draft_failure)), 10_000)
                field.assertTextContains(input)
                send.performClick()
                compose.waitUntilDoesNotExist(isDialog(), 10_000)

                assertNull(saved)
                compose.onNodeWithText("Market").assertExists()
                compose.onNodeWithText("Visa").assertExists()
                compose.onNodeWithText("Groceries").assertExists()
                compose.onNodeWithText(compose.activity.getString(R.string.action_save)).performClick()
                assertEquals(-4250L, saved?.amountCents)
                assertEquals("20261207", saved?.date)
                assertEquals("Visa", saved?.account)
                assertEquals("Groceries", saved?.category)
                assertEquals(2, server.requestCount)
            } finally {
                if (previous == null) credentials.removeReceiptAi()
                else {
                    credentials.enableReceiptAi(previous)
                    if (!previouslyEnabled) credentials.disableReceiptAi()
                }
            }
        }
    }
}
