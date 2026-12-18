package com.azimulkabir.actua.data.bank.pluggy

import com.azimulkabir.actua.data.network.BankSyncDownload
import com.azimulkabir.actua.data.network.BankSyncFeedParsing
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

/** Synthetic Pluggy investments only. */
class PluggyInvestmentFeedTest {
    private val investment = JSONObject(
        """{"id":"inv-1","itemId":"item","name":"Cofrinho Viagem","type":"FIXED_INCOME","balance":1234.56,
        "currencyCode":"BRL","status":"ACTIVE"}""",
    )

    private fun movement(id: String, amount: Double, kind: String, type: String = "BUY", description: String? = "Mov $id", date: String = "2026-12-10T12:00:00.000Z") =
        JSONObject("""{"id":"$id","amount":$amount,"movementType":"$kind","type":"$type","date":"$date"}""")
            .apply { if (description != null) put("description", description) }

    private fun download(vararg rows: JSONObject, start: String = "2026-11-01"): BankSyncDownload =
        BankSyncFeedParsing.singleDownload(PluggyInvestmentFeed.transactionsResponse(investment, rows.toList(), start), "investment:inv-1")

    @Test fun creditIsMoneyIn() = assertEquals(20000L, download(movement("m1", 200.0, "CREDIT")).transactions.single().amountCents)

    @Test fun debitIsMoneyOut() = assertEquals(-5000L, download(movement("m1", 50.0, "DEBIT", "SELL")).transactions.single().amountCents)

    @Test fun negativeAmountKeepsMovementSign() =
        assertEquals(-5000L, download(movement("m1", -50.0, "DEBIT", "SELL")).transactions.single().amountCents)

    @Test fun payeeFallsBackToType() {
        val rows = download(
            movement("b", 10.0, "CREDIT", "BUY", description = null),
            movement("s", 10.0, "DEBIT", "SELL", description = null),
            movement("t", 1.0, "DEBIT", "TAX", description = null),
        ).transactions.associate { it.financialId to it.payeeName }
        assertEquals("Aplicação", rows["b"])
        assertEquals("Resgate", rows["s"])
        assertEquals("Imposto", rows["t"])
    }

    @Test fun startingBalanceIsCurrentValue() {
        val data = PluggyInvestmentFeed.transactionsResponse(investment, emptyList(), "2026-11-01").getJSONObject("data")
        assertEquals(123456L, data.getLong("startingBalance"))
        assertEquals(123456L, download().balanceCents)
    }

    @Test fun rowsBeforeStartDateAreDropped() {
        val rows = download(movement("old", 5.0, "CREDIT", date = "2026-10-31T12:00:00.000Z"), movement("new", 5.0, "CREDIT"))
        assertEquals(listOf("new"), rows.transactions.map { it.financialId })
    }

    @Test fun asAccountUsesPrefixedId() {
        val account = PluggyInvestmentFeed.asAccount(investment)
        assertEquals("investment:inv-1", account.getString("id"))
        assertEquals("Cofrinho Viagem", account.getString("name"))
        assertEquals(1234.56, account.getDouble("balance"), 0.0)
    }
}
