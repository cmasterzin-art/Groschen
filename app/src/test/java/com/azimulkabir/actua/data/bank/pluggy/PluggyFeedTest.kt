package com.azimulkabir.actua.data.bank.pluggy

import com.azimulkabir.actua.data.network.BankSyncDownload
import com.azimulkabir.actua.data.network.BankSyncFeedParsing
import com.azimulkabir.actua.data.network.ProviderAccountsResult
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Synthetic Pluggy rows only. Expected values follow Actual's app-pluggyai.ts. */
class PluggyFeedTest {
    private fun account(type: String = "BANK", balance: Double = 100.0) = JSONObject(
        """{"id":"acc","type":"$type","balance":$balance,"currencyCode":"BRL","owner":"Fulano",
        "updatedAt":"2026-12-12T15:00:00.000Z","itemId":"item"}""",
    )

    private fun tx(id: String, amount: Double, date: String = "2026-12-10T12:00:00.000Z", extra: String = "") = JSONObject(
        """{"id":"$id","date":"$date","amount":$amount,"status":"POSTED","description":"DESC $id",
        "currencyCode":"BRL","type":"${if (amount < 0) "DEBIT" else "CREDIT"}"$extra}""",
    )

    private fun download(account: JSONObject, vararg rows: JSONObject, start: String = "2026-11-01"): BankSyncDownload =
        BankSyncFeedParsing.singleDownload(PluggyFeed.transactionsResponse(account, rows.toList(), start), "acc")

    private fun withInvested(account: JSONObject, invested: Any?) =
        account.put("bankData", JSONObject().put("automaticallyInvestedBalance", invested ?: JSONObject.NULL))

    private fun startingBalance(account: JSONObject): Long =
        PluggyFeed.transactionsResponse(account, emptyList(), "2026-11-01").getJSONObject("data").getLong("startingBalance")

    @Test fun mercadoPagoInvestedMoneyCounts() {
        val account = withInvested(account(balance = 0.0), 1523.45)
        assertEquals(152345L, startingBalance(account))
        assertEquals(152345L, download(account).balanceCents)
    }

    /**
     * Up to 0.3.0 this was the sum, 150.10. Pluggy documents banks whose balance already holds the
     * invested money, and Open Finance Brasil defines the invested field as including the available
     * one, so a sum counts the same money twice. The larger figure is used until the user confirms.
     */
    @Test fun investedNeverCountsTwice() {
        assertEquals(10010L, startingBalance(withInvested(account(balance = 100.10), 50.0)))
        assertEquals(15000L, startingBalance(withInvested(account(balance = 100.10), 150.0)))
    }

    @Test fun missingInvestedIsZero() {
        assertEquals(10000L, startingBalance(account(balance = 100.0)))
        assertEquals(10000L, startingBalance(withInvested(account(balance = 100.0), null)))
    }

    @Test fun investedCentsIsTheRendendoFigure() =
        assertEquals(152345L, PluggyFeed.investedCents(withInvested(account(balance = 0.0), 1523.45)))

    @Test fun investedCentsAbsentIsNull() {
        assertNull(PluggyFeed.investedCents(account(balance = 100.0)))
        assertNull(PluggyFeed.investedCents(withInvested(account(balance = 100.0), null)))
    }

    @Test fun creditAccountHasNoInvested() =
        assertNull(PluggyFeed.investedCents(withInvested(account(type = "CREDIT", balance = 300.0), 10.0)))

    @Test fun creditCardIgnoresInvested() {
        assertEquals(-30000L, startingBalance(withInvested(account(type = "CREDIT", balance = 300.0), 10.0)))
    }

    @Test fun bankDebitIsOutflow() {
        val row = download(account(), tx("t1", -50.0)).transactions.single()
        assertEquals(-5000L, row.amountCents)
        assertEquals("t1", row.financialId)
        assertEquals("DESC t1", row.notes)
        assertTrue(row.booked)
    }

    @Test fun creditCardPurchaseBecomesOutflowAndBalanceNegative() {
        val result = download(account(type = "CREDIT", balance = 800.0), tx("c1", 120.0))
        assertEquals(-12000L, result.transactions.single().amountCents)
        assertEquals(-80000L, result.balanceCents)
    }

    @Test fun pendingIsNotBooked() {
        val pending = JSONObject(tx("p1", -10.0).toString()).put("status", "PENDING")
        assertFalse(download(account(), pending).transactions.single().booked)
    }

    @Test fun prefersAmountInAccountCurrency() {
        val row = download(account(), tx("x1", -10.0, extra = ""","amountInAccountCurrency":-52.34""")).transactions.single()
        assertEquals(-5234L, row.amountCents)
    }

    @Test fun installmentDateClampsToMonthEnd() {
        fun installment(n: Int) = tx(
            "i$n", -100.0, date = "2026-0${n}-05T12:00:00.000Z",
            extra = ""","creditCardMetadata":{"installmentNumber":$n,"purchaseDate":"2026-01-31T12:00:00.000Z"}""",
        )
        val dates = download(account(type = "CREDIT"), installment(2), installment(3), start = "2026-01-01")
            .transactions.associate { it.financialId to it.date }
        assertEquals(20260228, dates["i2"])
        assertEquals(20260331, dates["i3"])
    }

    @Test fun payeeFromMerchantThenPaymentData() {
        val rows = listOf(
            tx("m1", -1.0, extra = ""","merchant":{"name":"Padaria","businessName":"Padaria LTDA"}"""),
            tx("m2", -1.0, extra = ""","merchant":{"businessName":"Mercado SA"}"""),
            tx("d1", -1.0, extra = ""","paymentData":{"receiver":{"name":"Maria"}}"""),
            tx("k1", 1.0, extra = ""","paymentData":{"payer":{"documentNumber":{"value":"123.456"}}}"""),
            tx("n1", -1.0),
        )
        val payees = download(account(), *rows.toTypedArray()).transactions.associate { it.financialId to it.payeeName }
        assertEquals(mapOf("m1" to "Padaria", "m2" to "Mercado SA", "d1" to "Maria", "k1" to "123.456", "n1" to ""), payees)
    }

    @Test fun skipsRowsBeforeStartDate() {
        val rows = download(account(), tx("old", -1.0, date = "2026-10-31T12:00:00.000Z"), tx("new", -1.0)).transactions
        assertEquals(listOf("new"), rows.map { it.financialId })
    }

    @Test fun utcDayIsUsed() {
        assertEquals(20261210, download(account(), tx("u1", -1.0, date = "2026-12-10T02:00:00.000Z")).transactions.single().date)
    }

    @Test fun rawRowIsFlattenedWithoutAmount() {
        val raw = JSONObject(download(account(), tx("r1", -1.0, extra = ""","merchant":{"name":"Loja"}""")).transactions.single().rawJson!!)
        assertEquals("Loja", raw.getString("merchant.name"))
        assertFalse(raw.has("amount"))
    }

    @Test fun accountsResponseFeedsPluggyAccountsParser() {
        val parsed = BankSyncFeedParsing.pluggyAccounts(PluggyFeed.accountsResponse(listOf(account(type = "CREDIT"))))
        assertEquals(listOf("acc"), (parsed as ProviderAccountsResult.Available).accounts.map { it.id })
    }
    @Test fun malformedBankAmountsAreNotZeroAndADownloadWithOneBadRowCannotLookComplete() {
        for (bad in listOf(null, "abc", "NaN", "1e30")) {
            val wrong = tx("bad", 1.0).apply { if (bad == null) remove("amount") else put("amount", bad) }
            org.junit.Assert.assertThrows(org.json.JSONException::class.java) { download(account(), tx("good", 2.0), wrong) }
        }
        assertEquals(0L, download(account(), tx("zero", 0.0)).transactions.single().amountCents)
        val noBase = tx("converted", 1.0).put("amountInAccountCurrency", 0).apply { remove("amount") }
        assertEquals(0L, download(account(), noBase).transactions.single().amountCents)
    }

    @Test fun foreignPurchaseRequiresTheConvertedAmountAndRetainsItsOriginalCurrency() {
        val foreign = tx("foreign", 10.00).put("currencyCode", "USD")
        org.junit.Assert.assertThrows(org.json.JSONException::class.java) { download(account("CREDIT"), foreign) }
        foreign.put("amountInAccountCurrency", "unavailable")
        org.junit.Assert.assertThrows(org.json.JSONException::class.java) { download(account("CREDIT"), foreign) }
        foreign.put("amountInAccountCurrency", "53.02")
        val row = download(account("CREDIT"), foreign).transactions.single()
        assertEquals(-5302L, row.amountCents)
        val raw = JSONObject(row.rawJson!!)
        assertEquals("USD", raw.getString("currencyCode"))
        assertEquals("BRL", raw.getJSONObject("transactionAmount").getString("currency"))
    }

    @Test fun automaticInvestmentUsesItsReportedDecimalCents() {
        assertEquals(101L, PluggyFeed.investedCents(withInvested(account(), "1.005")))
        assertNull(PluggyFeed.investedCents(withInvested(account(), "1e30")))
    }

}
