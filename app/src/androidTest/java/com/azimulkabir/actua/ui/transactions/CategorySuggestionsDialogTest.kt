package com.azimulkabir.actua.ui.transactions

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.ai.CategorySuggestions
import com.azimulkabir.actua.data.receipts.ReceiptAiConfig
import com.azimulkabir.actua.data.receipts.ReceiptAiProvider
import com.azimulkabir.actua.data.security.CredentialStore
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
class CategorySuggestionsDialogTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun sendsAfterConsentAndAppliesOnlyCheckedSuggestions() {
        val credentials = CredentialStore(compose.activity)
        val previous = credentials.receiptAiConfig()
        val previouslyEnabled = credentials.receiptAiEnabled
        val market = CategorySuggestions.Entry("market", "Fresh Market", 20261209, -700)
        val cafe = CategorySuggestions.Entry("cafe", "Cafe", 20261209, -800)
        val category = CategorySuggestions.Category("food", "Food", "Essentials", false)
        val request = CategorySuggestions.Request("budget", listOf(market, cafe), listOf(category))
        var applied = emptyList<CategorySuggestions.Suggestion>()

        MockWebServer().use { server ->
            server.enqueue(MockResponse().setBody(
                """{"choices":[{"message":{"content":"[{\"transaction\":1,\"category\":1},{\"transaction\":2,\"category\":1}]"}}]}""",
            ))
            try {
                credentials.enableReceiptAi(ReceiptAiConfig(
                    ReceiptAiProvider.CUSTOM, server.url("/v1").toString(), "test-model", "", true,
                ))
                compose.setContent {
                    MaterialTheme {
                        CategorySuggestionsDialog(
                            load = { request },
                            apply = { _, approved -> approved.size.also { applied = approved } },
                            onDismiss = {},
                        )
                    }
                }
                val send = compose.activity.getString(R.string.receipt_ai_send)
                val apply = compose.activity.getString(R.string.category_ai_apply)
                compose.waitUntilAtLeastOneExists(hasText(send), 10_000)
                assertEquals(0, server.requestCount)
                compose.onNodeWithText(send).performClick()
                compose.waitUntilAtLeastOneExists(hasText("Fresh Market"), 10_000)
                compose.onNodeWithText(apply).assertDoesNotExist()
                compose.onNodeWithText("Fresh Market").performClick()
                compose.onNodeWithText(apply).performClick()
                val outcome = compose.activity.getString(R.string.category_ai_outcome, 1, 0)
                compose.waitUntilAtLeastOneExists(hasText(outcome), 10_000)
                assertEquals(listOf(CategorySuggestions.Suggestion(market, category)), applied)
                assertEquals(1, server.requestCount)
            } finally {
                if (previous == null) credentials.removeReceiptAi() else {
                    credentials.enableReceiptAi(previous)
                    if (!previouslyEnabled) credentials.disableReceiptAi()
                }
            }
        }
    }
}
