package com.azimulkabir.actua.data.network

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BankSyncFeedParsingTest {
    @Test fun singleDownloadReadsPluggyShape() {
        val root = JSONObject(
            """{"status":"ok","data":{"startingBalance":-12345,"transactions":{"all":[{"booked":true,"date":"2026-12-10",
            "payeeName":"Padaria","notes":"PADARIA X","transactionAmount":{"amount":-12.5,"currency":"BRL"},"transactionId":"t1"}]}}}""",
        )
        val download = BankSyncFeedParsing.singleDownload(root, "acc")
        assertEquals("acc", download.externalAccountId)
        assertEquals("ok", download.status)
        assertEquals(-12345L, download.balanceCents)
        val row = download.transactions.single()
        assertEquals("t1", row.financialId)
        assertEquals(20261210, row.date)
        assertEquals(-1250L, row.amountCents)
        assertEquals("Padaria", row.payeeName)
        assertEquals("PADARIA X", row.notes)
        assertTrue(row.booked)
        assertNotNull(row.rawJson)
    }

    @Test fun singleDownloadReportsDataError() {
        val download = BankSyncFeedParsing.singleDownload(JSONObject("""{"data":{"error":"boom"}}"""), "acc")
        assertEquals("failed", download.status)
        assertEquals("boom", download.problem)
        assertTrue(download.transactions.isEmpty())
    }

    @Test fun pluggyAccountsLabelsBankAndCard() {
        val root = JSONObject(
            """{"status":"ok","data":{"accounts":[
            {"id":"b1","name":"Conta Corrente","type":"BANK","taxNumber":"123","bankData":{"closingBalance":10.5}},
            {"id":"c1","name":"Cartão","type":"CREDIT","owner":"Fulano","balance":99.0}]}}""",
        )
        val accounts = (BankSyncFeedParsing.pluggyAccounts(root) as ProviderAccountsResult.Available).accounts
        assertEquals(listOf("Conta Corrente - 123", "Cartão - Fulano"), accounts.map { it.name })
        assertEquals(listOf("b1", "c1"), accounts.map { it.bankId })
        assertEquals(10.5, accounts[0].balance!!, 0.0001)
        assertEquals(99.0, accounts[1].balance!!, 0.0001)
    }
}
