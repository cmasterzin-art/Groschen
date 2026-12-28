package com.azimulkabir.actua.data.bank.pluggy

import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONException
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

/** Synthetic answers only; the shapes follow Pluggy's official SDK (pluggy-sdk 0.98). */
class PluggyApiClientTest {
    private val server = MockWebServer().apply { start() }
    private val secret = "s3cr3t-value"
    private val client = PluggyApiClient("client-id", secret, OkHttpClient(), server.url("/"))

    @After fun stop() = server.shutdown()

    private fun json(body: String, code: Int = 200) = MockResponse().setResponseCode(code).setBody(body)
    private fun auth(key: String = "key-1") = json("""{"apiKey":"$key"}""")

    @Test fun authenticatesOnceAndSendsApiKey() {
        server.enqueue(auth())
        server.enqueue(json("""{"results":[{"id":"a1"}]}"""))
        server.enqueue(json("""{"id":"a1","type":"BANK"}"""))
        assertEquals(listOf("a1"), client.accounts("item-1").map { it.getString("id") })
        assertEquals("BANK", client.account("a1").getString("type"))

        val authRequest = server.takeRequest()
        assertEquals("/auth", authRequest.path)
        val body = JSONObject(authRequest.body.readUtf8())
        assertEquals("client-id", body.getString("clientId"))
        assertEquals(false, body.getBoolean("nonExpiring"))
        val list = server.takeRequest()
        assertEquals("/accounts?itemId=item-1", list.path)
        assertEquals("key-1", list.getHeader("X-API-KEY"))
        assertEquals("key-1", server.takeRequest().getHeader("X-API-KEY"))
        assertEquals(3, server.requestCount)
    }

    @Test fun reauthenticatesOnceAfter401() {
        server.enqueue(auth("old"))
        server.enqueue(json("{}", 401))
        server.enqueue(auth("new"))
        server.enqueue(json("""{"id":"a1"}"""))
        assertEquals("a1", client.account("a1").getString("id"))
        server.takeRequest(); server.takeRequest(); server.takeRequest()
        assertEquals("new", server.takeRequest().getHeader("X-API-KEY"))
    }

    @Test fun secondUnauthorizedAnswerFails() {
        server.enqueue(auth("old"))
        server.enqueue(json("{}", 401))
        server.enqueue(auth("new"))
        server.enqueue(json("{}", 401))
        val error = assertThrows(PluggyHttpException::class.java) { client.account("a1") }
        assertEquals(401, error.status)
    }

    @Test fun rejectedCredentialsThrow() {
        server.enqueue(json("""{"message":"Invalid credentials"}""", 401))
        assertThrows(PluggyCredentialsRejected::class.java) { client.accounts("item-1") }
    }

    @Test fun transactionsFollowTheCursor() {
        server.enqueue(auth())
        server.enqueue(json("""{"results":[{"id":"t1"}],"next":"/v2/transactions?accountId=a1&after=cur%3D2"}"""))
        server.enqueue(json("""{"results":[{"id":"t2"}],"next":null}"""))
        assertEquals(listOf("t1", "t2"), client.transactions("a1", "2026-11-01").map { it.getString("id") })
        server.takeRequest()
        val first = server.takeRequest().requestUrl!!
        assertEquals("/v2/transactions", first.encodedPath)
        assertEquals("a1", first.queryParameter("accountId"))
        assertEquals("2026-11-01", first.queryParameter("dateFrom"))
        val second = server.takeRequest().requestUrl!!
        assertEquals("cur=2", second.queryParameter("after"))
        assertEquals("2026-11-01", second.queryParameter("dateFrom"))
    }

    @Test fun investmentsFollowPages() {
        server.enqueue(auth())
        server.enqueue(json("""{"page":1,"totalPages":2,"results":[{"id":"i1"}]}"""))
        server.enqueue(json("""{"page":2,"totalPages":2,"results":[{"id":"i2"}]}"""))
        assertEquals(listOf("i1", "i2"), client.investments("item-1").map { it.getString("id") })
        server.takeRequest()
        val first = server.takeRequest().requestUrl!!
        assertEquals("/investments", first.encodedPath)
        assertEquals("item-1", first.queryParameter("itemId"))
        assertEquals("1", first.queryParameter("page"))
        assertEquals("2", server.takeRequest().requestUrl!!.queryParameter("page"))
    }

    @Test fun investmentTransactionsFollowPages() {
        server.enqueue(auth())
        server.enqueue(json("""{"page":1,"totalPages":1,"results":[{"id":"m1"}]}"""))
        assertEquals(listOf("m1"), client.investmentTransactions("inv-1").map { it.getString("id") })
        server.takeRequest()
        assertEquals("/investments/inv-1/transactions", server.takeRequest().requestUrl!!.encodedPath)
    }

    @Test fun itemReadsStatusAndConnector() {
        server.enqueue(auth())
        server.enqueue(json("""{"id":"item-1","status":"LOGIN_ERROR","connector":{"name":"Banco Exemplo"}}"""))
        assertEquals(PluggyItem("item-1", "LOGIN_ERROR", "Banco Exemplo"), client.item("item-1"))
    }

    @Test fun secretNeverInUrl() {
        server.enqueue(auth())
        server.enqueue(json("""{"results":[]}"""))
        client.accounts("item-1")
        repeat(server.requestCount) { assertFalse(server.takeRequest().requestUrl.toString().contains(secret)) }
    }

    @Test fun grantDoesNotFollowRedirects() {
        server.enqueue(MockResponse().setResponseCode(307).setHeader("Location", "/other"))
        server.enqueue(json("{}", 400))
        assertEquals(307, assertThrows(PluggyHttpException::class.java) { client.accounts("i") }.status)
        assertEquals(1, server.requestCount)
    }

    @Test fun dataDoesNotFollowRedirects() {
        server.enqueue(auth())
        server.enqueue(MockResponse().setResponseCode(302).setHeader("Location", "/other"))
        server.enqueue(json("{}", 400))
        assertEquals(302, assertThrows(PluggyHttpException::class.java) { client.account("a") }.status)
        assertEquals(2, server.requestCount)
    }

    @Test fun forbiddenDataDoesNotRefreshOrSwitchCredentials() {
        server.enqueue(auth())
        server.enqueue(json("{}", 403))
        server.enqueue(json("{}", 401))
        assertEquals(403, assertThrows(PluggyHttpException::class.java) { client.account("a") }.status)
        assertEquals(2, server.requestCount)
    }

    @Test fun repeatedCursorIsAnErrorNotAPartialResult() {
        server.enqueue(auth())
        repeat(2) { server.enqueue(json("""{"results":[{"id":"t"}],"next":"?after=same"}""")) }
        server.enqueue(json("""{"results":[],"next":null}"""))
        assertThrows(JSONException::class.java) { client.transactions("a", "2026-01-01") }
        assertEquals(3, server.requestCount)
    }

    @Test fun nextWithoutASingleCursorDoesNotSignalCompletion() {
        server.enqueue(auth())
        server.enqueue(json("""{"results":[],"next":"?page=2"}"""))
        assertThrows(JSONException::class.java) { client.transactions("a", "2026-01-01") }
        assertEquals(2, server.requestCount)
    }

    @Test fun oversizedOrMalformedPagesDoNotProduceAPartialBalance() {
        server.enqueue(auth())
        server.enqueue(json("""{"page":1,"totalPages":101,"results":[{"id":"i"}]}"""))
        server.enqueue(json("""{"page":1,"totalPages":1,"results":[null]}"""))
        assertThrows(JSONException::class.java) { client.investments("i") }
        assertThrows(JSONException::class.java) { client.investments("i") }
    }

    @Test fun anAdvertisedFinalPageCannotBeEmptyButSingleEmptyCollectionsRemainValid() {
        server.enqueue(auth())
        server.enqueue(json("""{"page":1,"totalPages":2,"results":[{"id":"first"}]}"""))
        server.enqueue(json("""{"page":2,"results":[]}"""))
        assertThrows(JSONException::class.java) { client.bills("card") }
        server.enqueue(json("""{"page":1,"totalPages":1,"results":[]}"""))
        server.enqueue(json("""{"page":1,"totalPages":0,"results":[]}"""))
        assertEquals(emptyList<JSONObject>(), client.bills("card"))
        assertEquals(emptyList<JSONObject>(), client.bills("card"))
    }

    @Test fun invalidPayloadTextIsNotInTheError() {
        server.enqueue(auth())
        server.enqueue(json("synthetic-private-payload"))
        val error = assertThrows(JSONException::class.java) { client.account("a") }
        assertEquals("Invalid response from Pluggy", error.message)
    }

    @Test fun malformedGrantIsSanitized() {
        server.enqueue(json("""{"apiKey":{"value":"synthetic-private-payload"}}"""))
        val error = assertThrows(JSONException::class.java) { client.account("a") }
        assertEquals("Invalid response from Pluggy", error.message)
        assertEquals(1, server.requestCount)
    }

    private val waits = mutableListOf<Long>()
    private val patient = PluggyApiClient("client-id", secret, OkHttpClient(), server.url("/"), sleep = { waits += it })

    @Test fun limitedRequestWaitsAsLongAsAsked() {
        server.enqueue(auth())
        server.enqueue(json("{}", 429).setHeader("RateLimit-Reset", "7"))
        server.enqueue(json("""{"id":"a1"}"""))
        assertEquals("a1", patient.account("a1").getString("id"))
        assertEquals(listOf(7_000L), waits)
    }

    @Test fun failuresBackOffAndThenAreReported() {
        server.enqueue(auth())
        repeat(3) { server.enqueue(json("{}", 503)) }
        assertEquals(503, assertThrows(PluggyHttpException::class.java) { patient.account("a1") }.status)
        assertEquals(listOf(1_000L, 2_000L), waits)
        assertEquals(4, server.requestCount)
    }

    @Test fun aLongLimitIsReportedInsteadOfWaited() {
        server.enqueue(auth())
        server.enqueue(json("{}", 429).setHeader("Retry-After", "600"))
        assertEquals(429, assertThrows(PluggyHttpException::class.java) { patient.account("a1") }.status)
        assertEquals(emptyList<Long>(), waits)
    }

    @Test fun veryLargeLimitDoesNotOverflowIntoAnImmediateRetry() {
        server.enqueue(auth())
        server.enqueue(json("{}", 429).setHeader("Retry-After", Long.MAX_VALUE))
        server.enqueue(json("{}"))
        assertEquals(429, assertThrows(PluggyHttpException::class.java) { patient.account("a") }.status)
        assertEquals(emptyList<Long>(), waits)
        assertEquals(2, server.requestCount)
    }

    @Test fun aRefusalIsNotRepeated() {
        server.enqueue(auth())
        server.enqueue(json("{}", 404))
        assertEquals(404, assertThrows(PluggyHttpException::class.java) { patient.bills("card") }.status)
        assertEquals(2, server.requestCount)
    }
    @Test fun bankDiscoveryFollowsAllAdvertisedPagesAndKeepsTheItemFilter() {
        server.enqueue(auth())
        server.enqueue(json("""{"results":[{"id":"a"}],"page":1,"totalPages":3}"""))
        server.enqueue(json("""{"results":[{"id":"b"}],"page":2}"""))
        server.enqueue(json("""{"results":[{"id":"c"}],"page":3}"""))
        assertEquals(listOf("a", "b", "c"), client.accounts("item-1").map { it.getString("id") })
        server.takeRequest()
        assertEquals("/accounts?itemId=item-1", server.takeRequest().path)
        assertEquals("/accounts?itemId=item-1&page=2", server.takeRequest().path)
        assertEquals("/accounts?itemId=item-1&page=3", server.takeRequest().path)
    }

    @Test fun changingPageBoundaryDoesNotTurnPartialDiscoveryIntoSuccess() {
        server.enqueue(auth())
        server.enqueue(json("""{"results":[{"id":"a"}],"totalPages":3}"""))
        server.enqueue(json("""{"results":[{"id":"b"}],"totalPages":1}"""))
        assertThrows(JSONException::class.java) { client.accounts("item-1") }
    }

    @Test fun lateTransactionFromAnotherAccountInvalidatesTheEntireCursorWindow() {
        server.enqueue(auth())
        server.enqueue(json("""{"results":[{"id":"t1","accountId":"a1"}],"next":"?after=c2"}"""))
        server.enqueue(json("""{"results":[{"id":"t2","accountId":"different"}],"next":null}"""))
        val error = assertThrows(JSONException::class.java) { client.transactions("a1", "2026-11-01") }
        assertEquals("Invalid response from Pluggy", error.message)
        assertEquals(3, server.requestCount)
    }

    @Test fun scopedMovementCannotComeFromAnUnrelatedInvestment() {
        server.enqueue(auth())
        server.enqueue(json("""{"results":[{"id":"m1","investmentId":"other"}]}"""))
        assertThrows(JSONException::class.java) { client.investmentTransactions("my-fund") }
        server.enqueue(json("""{"results":[{"id":"m1","investmentId":"my-fund"},{"id":"m2"}]}"""))
        assertEquals(listOf("m1","m2"), client.investmentTransactions("my-fund").map { it.getString("id") })
    }

}
