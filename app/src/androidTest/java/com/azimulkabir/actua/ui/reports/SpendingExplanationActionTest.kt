package com.azimulkabir.actua.ui.reports

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.receipts.ReceiptAiConfig
import com.azimulkabir.actua.data.receipts.ReceiptAiProvider
import com.azimulkabir.actua.data.security.CredentialStore
import com.azimulkabir.actua.model.DrillDownQuery
import com.azimulkabir.actua.model.ReportCategory
import com.azimulkabir.actua.model.ReportWidget
import com.azimulkabir.actua.model.ReportWidgetKind
import com.azimulkabir.actua.model.SpendingCategoryChange
import com.azimulkabir.actua.ui.components.BalanceVisibility
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
class SpendingExplanationActionTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun sendsOnlyAfterConfirmationAndOpensTheSelectedPeriodTransactions() {
        val credentials = CredentialStore(compose.activity)
        val previous = credentials.receiptAiConfig()
        val previouslyEnabled = credentials.receiptAiEnabled
        val balancesWereHidden = BalanceVisibility.hidden
        val current = ReportCategory("Groceries", 4500, listOf("selected"))
        val widget = ReportWidget(
            id = "widget", kind = ReportWidgetKind.SPENDING, name = "Spending",
            valueCents = 4500, comparisonCents = 2500,
            valueDrillDownQuery = DrillDownQuery(startDate = 20261201, endDate = 20261209),
            comparisonDrillDownQuery = DrillDownQuery(startDate = 20261101, endDate = 20261109),
            spendingChanges = listOf(SpendingCategoryChange("Groceries", current, ReportCategory("Groceries", 2500))),
        )
        var drill: ReportCategory? = null

        MockWebServer().use { server ->
            server.enqueue(MockResponse().setBody("""{"choices":[{"message":{"content":"[1]"}}]}"""))
            try {
                BalanceVisibility.hidden = false
                credentials.enableReceiptAi(ReceiptAiConfig(
                    ReceiptAiProvider.CUSTOM, server.url("/v1").toString(), "test-model", "", true,
                ))
                compose.setContent {
                    MaterialTheme {
                        SpendingExplanationAction(widget) { drill = it }
                    }
                }
                compose.onNodeWithText(compose.activity.getString(R.string.spending_ai_title)).performClick()
                compose.waitUntilAtLeastOneExists(hasText(server.url("/v1/chat/completions").toString(), substring = true), 10_000)
                assertEquals(0, server.requestCount)
                compose.onNodeWithText(compose.activity.getString(R.string.spending_ai_send)).performClick()
                val link = compose.activity.getString(R.string.spending_ai_drill, "2026-12-01 – 2026-12-09")
                compose.waitUntilAtLeastOneExists(hasText(link), 10_000)
                compose.onNodeWithText(link).performScrollTo().performClick()
                assertEquals(listOf("selected"), drill?.transactionIds)
                assertEquals(4500L, drill?.spentCents)
                assertEquals(1, server.requestCount)
            } finally {
                BalanceVisibility.hidden = balancesWereHidden
                if (previous == null) credentials.removeReceiptAi()
                else {
                    credentials.enableReceiptAi(previous)
                    if (!previouslyEnabled) credentials.disableReceiptAi()
                }
            }
        }
    }
}
