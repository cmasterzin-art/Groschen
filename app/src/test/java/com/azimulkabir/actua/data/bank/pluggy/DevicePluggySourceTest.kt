package com.azimulkabir.actua.data.bank.pluggy

import com.azimulkabir.actua.data.network.ProviderAccountsResult
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Synthetic Pluggy answers only. */
class DevicePluggySourceTest {
    private val routes = mutableMapOf<String, Pair<Int, String>>()
    private val server = MockWebServer().apply {
        dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path!!
                if (path == "/auth") return MockResponse().setBody("""{"apiKey":"k"}""")
                val (code, body) = routes[path] ?: (404 to "{}")
                return MockResponse().setResponseCode(code).setBody(body)
            }
        }
        start()
    }

    private fun source(vararg items: String) =
        DevicePluggySource(PluggyApiClient("id", "secret", OkHttpClient(), server.url("/")), items.toList())

    @After fun stop() = server.shutdown()

    private fun item(id: String, status: String, bank: String) {
        routes["/items/$id"] = 200 to """{"id":"$id","status":"$status","connector":{"name":"$bank"}}"""
    }

    private fun bankAccount(id: String, itemId: String) =
        """{"id":"$id","type":"BANK","name":"Conta $id","balance":100.5,"currencyCode":"BRL","taxNumber":"000",""" +
            """"itemId":"$itemId","updatedAt":"2026-12-10T12:00:00.000Z","bankData":{"closingBalance":100.5}}"""

    @Test fun downloadConvertsThroughFeed() {
        item("item-1", "UPDATED", "Banco Teste")
        routes["/accounts/acc-1"] = 200 to bankAccount("acc-1", "item-1")
        routes["/v2/transactions?accountId=acc-1&dateFrom=2026-12-01"] = 200 to
            """{"results":[{"id":"t1","date":"2026-12-05T10:00:00.000Z","amount":-12.34,"description":"Padaria","status":"POSTED","currencyCode":"BRL"}],"next":null}"""

        val download = source("item-1").download("acc-1", "2026-12-01")

        assertEquals("ok", download.status)
        assertEquals(10050L, download.balanceCents)
        val row = download.transactions.single()
        assertEquals(-1234L, row.amountCents)
        assertEquals(20261205, row.date)
        assertEquals("t1", row.financialId)
    }

    @Test fun consentExpiredReportsRenewWithBankName() {
        item("item-1", "LOGIN_ERROR", "Banco Teste")
        routes["/accounts/acc-1"] = 200 to bankAccount("acc-1", "item-1")

        val download = source("item-1").download("acc-1", "2026-12-01")

        assertEquals("reauth-required", download.status)
        assertEquals("Renove a conexão com Banco Teste no Meu Pluggy", download.problem)
        assertTrue(download.transactions.isEmpty())
        assertTrue(server.requestCount < 5)
    }

    @Test fun accountsMergeAllItems() {
        item("item-1", "UPDATED", "Banco A")
        item("item-2", "UPDATED", "Banco B")
        routes["/accounts?itemId=item-1"] = 200 to """{"results":[${bankAccount("a1", "item-1")}]}"""
        routes["/accounts?itemId=item-2"] = 200 to """{"results":[${bankAccount("b1", "item-2")}]}"""

        val result = source("item-1", "item-2").accounts() as ProviderAccountsResult.Available

        assertEquals(listOf("a1", "b1"), result.accounts.map { it.id })
        assertEquals(emptyList<String>(), result.problems)
    }

    @Test fun oneBrokenItemDoesNotHideOthers() {
        item("item-1", "LOGIN_ERROR", "Banco A")
        item("item-2", "UPDATED", "Banco B")
        routes["/accounts?itemId=item-2"] = 200 to """{"results":[${bankAccount("b1", "item-2")}]}"""

        val result = source("item-1", "item-2").accounts() as ProviderAccountsResult.Available

        assertEquals(listOf("b1"), result.accounts.map { it.id })
        assertEquals(listOf("Renove a conexão com Banco A no Meu Pluggy"), result.problems)
    }

    @Test fun everyItemBrokenIsAnError() {
        item("item-1", "LOGIN_ERROR", "Banco A")

        val result = source("item-1").accounts()

        assertEquals(ProviderAccountsResult.Error("Renove a conexão com Banco A no Meu Pluggy"), result)
    }

    @Test fun waitingUserActionAsksToRenew() {
        item("item-1", "WAITING_USER_ACTION", "Banco Teste")
        routes["/accounts/acc-1"] = 200 to bankAccount("acc-1", "item-1")

        val download = source("item-1").download("acc-1", "2026-12-01")

        assertEquals("reauth-required", download.status)
    }

    @Test fun outdatedItemStillDownloadsWithANote() {
        item("item-1", "OUTDATED", "Banco Teste")
        routes["/accounts/acc-1"] = 200 to bankAccount("acc-1", "item-1")
        routes["/v2/transactions?accountId=acc-1&dateFrom=2026-12-01"] = 200 to
            """{"results":[{"id":"t1","date":"2026-12-05T10:00:00.000Z","amount":-1,"status":"POSTED"}],"next":null}"""

        val download = source("item-1").download("acc-1", "2026-12-01")

        assertEquals("ok", download.status)
        assertEquals(1, download.transactions.size)
        assertEquals("O Pluggy não conseguiu atualizar Banco Teste na última tentativa", download.problem)
    }

    @Test fun outdatedItemStillListsItsAccounts() {
        item("item-1", "OUTDATED", "Banco A")
        routes["/accounts?itemId=item-1"] = 200 to """{"results":[${bankAccount("a1", "item-1")}]}"""

        val result = source("item-1").accounts() as ProviderAccountsResult.Available

        assertEquals(listOf("a1"), result.accounts.map { it.id })
    }

    @Test fun unknownItemIdDoesNotBlockOtherBanks() {
        item("item-2", "UPDATED", "Banco B")
        routes["/accounts?itemId=item-2"] = 200 to """{"results":[${bankAccount("b1", "item-2")}]}"""

        val result = source("item-x", "item-2").accounts() as ProviderAccountsResult.Available

        assertEquals(listOf("b1"), result.accounts.map { it.id })
        assertEquals(listOf("Item ID item-x não encontrado no Meu Pluggy"), result.problems)
    }
}
