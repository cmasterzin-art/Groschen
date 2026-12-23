package com.azimulkabir.actua.data.bank.institution

import com.azimulkabir.actua.data.bank.pluggy.PluggyApiClient
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class BankDiagnosticsTest {
    private val routes = mutableMapOf<String, Pair<Int, String>>()
    private val requests = mutableListOf<RecordedRequest>()
    private val server = MockWebServer().apply {
        dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                synchronized(requests) { requests += request }
                val path = request.path!!.substringBefore('?')
                if (path == "/auth") return MockResponse().setBody("""{"apiKey":"$SECRET_KEY"}""")
                val (code, body) = routes[path] ?: (200 to """{"page":1,"totalPages":1,"results":[]}""")
                return MockResponse().setResponseCode(code).setBody(body)
            }
        }
        start()
    }

    @After fun stop() = server.shutdown()

    private fun run() = BankDiagnostics(PluggyApiClient("client-9f", "secret-9f", OkHttpClient(), server.url("/"), sleep = {})) { Instant.parse("2026-12-20T12:00:00Z") }
        .run(listOf("item-9f"))

    private fun item(extra: String = "") {
        routes["/items/item-9f"] = 200 to
            """{"id":"item-9f","status":"UPDATED","executionStatus":"SUCCESS","lastUpdatedAt":"2026-12-20T10:00:00.000Z","connector":{"id":606,"name":"Mercado Pago"}$extra}"""
    }

    private fun states() = run().connections.single().resources.associate { it.resource to it.state }

    @Test fun failureEmptyAndMissingAreDifferentStates() {
        item()
        routes["/accounts"] = 200 to """{"results":[{"id":"a","type":"BANK","balance":10}]}"""
        routes["/investments"] = 500 to "{}"
        routes["/loans"] = 403 to "{}"
        val states = states()
        assertEquals(DataState.AVAILABLE, states[BankResource.ACCOUNTS])
        assertEquals(DataState.NOT_REPORTED, states[BankResource.INVESTED_BALANCE])
        assertEquals(DataState.EMPTY, states[BankResource.TRANSACTIONS])
        assertEquals(DataState.ERROR, states[BankResource.INVESTMENTS])
        assertEquals(DataState.ERROR, states[BankResource.INVESTMENT_MOVEMENTS])
        assertEquals(DataState.UNAVAILABLE, states[BankResource.LOANS])
    }

    @Test fun endedConsentIsNeverReadAsEmpty() {
        item(""","consentExpiresAt":"2026-12-01T00:00:00.000Z"""")
        assertEquals(setOf(DataState.CONSENT_EXPIRED), states().values.toSet())
        assertTrue(requests.none { it.path!!.startsWith("/accounts") })
    }

    @Test fun ambiguousInvestedFigureAwaitsValidation() {
        item()
        routes["/accounts"] = 200 to """{"results":[{"id":"a","type":"BANK","balance":10,"bankData":{"automaticallyInvestedBalance":7}}]}"""
        val connection = run().connections.single()
        assertEquals(DataState.AWAITING_VALIDATION, connection.resources.single { it.resource == BankResource.INVESTED_BALANCE }.state)
        assertEquals(listOf("INVESTED_BELOW_AVAILABLE"), connection.balanceShape)
    }

    /** Every personal value below is unique, so any of them reaching the file fails the test. */
    @Test fun exportHoldsNothingPersonal() {
        item()
        routes["/accounts"] = 200 to """{"results":[
            {"id":"acc-9f","type":"BANK","name":"Conta da Fulana","taxNumber":"11144477735","number":"98765-4","owner":"Fulana de Tal","balance":4321.98,
             "bankData":{"transferNumber":"323/0001/98765-4","closingBalance":4321.98,"automaticallyInvestedBalance":4321.98,
               "hasReservedBalance":true,"reservedBalances":[{"name":"Viagem Secreta","identification":"res-9f","availableAmounts":[{"amount":77.31}]}]},"campoFulana":"x"},
            {"id":"card-9f","type":"CREDIT","name":"Cartao Fulana","number":"4444","balance":555.55,"creditData":{"creditLimit":8765.43,"brand":"MARCA9F"}}]}"""
        routes["/v2/transactions"] = 200 to """{"next":null,"results":[{"id":"tx-9f","description":"Pix para Beltrano","descriptionRaw":"PIX BELTRANO","amount":-123.45,
            "operationType":"PIX","providerId":"prov-9f","paymentData":{"receiver":{"name":"Beltrano","documentNumber":{"value":"52998224725"}},"receiverReferenceId":"chave@pix.example"}},
            {"id":"tx-8f","amount":-1,"operationType":"OPERACAO DA FULANA"}]}"""
        routes["/investments"] = 200 to """{"page":1,"totalPages":1,"results":[{"id":"inv-9f","name":"Cofrinho Casa Nova","balance":999.01,"number":"n-9f"}]}"""
        val text = DiagnosticsExport.toJson(run(), "0.4.0").toString()
        listOf(
            "client-9f", "secret-9f", SECRET_KEY, "item-9f", "acc-9f", "card-9f", "tx-9f", "prov-9f", "inv-9f", "res-9f", "n-9f", "Fulana", "FULANA", "Beltrano", "BELTRANO",
            "11144477735", "52998224725", "98765", "4444", "chave@pix", "Viagem", "Casa Nova", "MARCA9F", "4321", "123.45", "77.31", "555.55", "8765", "999.01", "2026-12",
        ).forEach { assertFalse("the export leaks \"$it\"", text.contains(it)) }
        assertTrue(text.contains("\"mercado-pago\""))
        assertTrue(text.contains("\"providerId\""))
        // Both accounts answered the same two rows; the unknown type is counted, never named.
        assertTrue(text.contains("\"UNLISTED\":2"))
    }

    @Test fun diagnosticsOnlyRead() {
        item()
        routes["/accounts"] = 200 to """{"results":[{"id":"a","type":"BANK","balance":10}]}"""
        run()
        assertTrue(requests.filter { it.path != "/auth" }.all { it.method == "GET" })
    }

    /** The shape of a real file from 0.4.0, read again by 0.4.1. */
    @Test fun syntheticConnectionExplainsItsStructure() {
        SyntheticMercadoPago.routes().forEach { (path, body) -> routes[path] = 200 to body }
        val report = BankDiagnostics(PluggyApiClient("client-9f", "secret-9f", OkHttpClient(), server.url("/"), sleep = {})) { Instant.parse("2026-12-20T12:00:00Z") }.run(listOf("item-mp"))
        val json = DiagnosticsExport.toJson(report, "0.4.1")
        val one = json.getJSONArray("connections").getJSONObject(0)
        assertEquals(2, json.getInt("version"))
        assertEquals("NO_END_SENTINEL", one.getString("consentEnd"))
        assertFalse(one.has("daysToConsentEnd"))
        assertEquals(mapOf("PIX" to 105, "RESGATE_APLIC_FINANCEIRA" to 18, "OUTROS" to 33, "TRANSFERENCIA_SALDO_RESERVADO" to 63), report.connections.single().operations)
        val reserves = one.getJSONObject("reserves")
        assertEquals(listOf(5, 5, 5, 5, 1), listOf("count", "named", "identified", "recognized", "zero").map(reserves::getInt))
        assertTrue(reserves.getBoolean("uniqueIds"))
        assertEquals("[1,1,1,1,1]", reserves.getJSONArray("amountEntries").toString())
        assertEquals(2, one.getJSONObject("loans").getJSONObject("status").getInt("ACTIVE"))
        assertEquals(105, one.getJSONObject("pix").getInt("identified"))
        assertTrue(one.getJSONArray("balanceShape").toString().contains("EQUAL"))
        val text = json.toString()
        (SyntheticMercadoPago.NAMES + listOf("Pessoa", "exemplo", "EXEMPLO", "9000000000", "0000-4000", "loan-", "row-", "acc-mp", "item-mp", "4250", "2000.5", "751.25", "1200", "230", "2026-"))
            .forEach { assertFalse("the export leaks \"$it\"", text.contains(it)) }
    }

    @Test fun unknownTypesAreNumberedAndNeverNamed() {
        item()
        routes["/accounts"] = 200 to """{"results":[{"id":"a","type":"BANK","balance":10}]}"""
        routes["/v2/transactions"] = 200 to """{"next":null,"results":[{"id":"1","amount":-1,"operationType":"SEGREDO UM"},{"id":"2","amount":2,"operationType":"SEGREDO UM"},{"id":"3","amount":2,"operationType":"OUTRO SEGREDO"}]}"""
        val one = DiagnosticsExport.toJson(run(), "0.4.1").getJSONArray("connections").getJSONObject(0)
        assertEquals("""[{"id":"T1","rows":2,"incoming":1,"withAdditionalInfo":0},{"id":"T2","rows":1,"incoming":1,"withAdditionalInfo":0}]""".length, one.getJSONArray("unknownOperations").toString().length)
        assertFalse(one.toString().contains("SEGREDO"))
    }

    @Test fun olderFilesAreStillReadAndCompared() {
        val old = """{"format":"groschen-diagnostics","version":1,"app":"0.4.0","connections":[{"institution":"mercado-pago","state":"AVAILABLE","operationTypes":{"PIX":105,"UNLISTED":63},
            "resources":[{"resource":"RESERVED_BALANCES","state":"AWAITING_VALIDATION","count":5},{"resource":"LOANS","state":"AVAILABLE","count":5},{"resource":"NEW_THING","state":"AVAILABLE"}]}]}"""
        val first = DiagnosticsFile.parse(old)!!
        assertEquals(1 to 63, first.version to first.connections.single().operations["UNLISTED"])
        val second = DiagnosticsFile.parse(old.replace("\"version\":1", "\"version\":2").replace("\"count\":5},{\"resource\":\"LOANS\"", "\"count\":6},{\"resource\":\"LOANS\""))!!
        assertEquals(listOf(BankResource.RESERVED_BALANCES), first.changesTo(second).map { it.resource })
        assertTrue(first.changesTo(first).isEmpty())
        assertEquals(null, DiagnosticsFile.parse("{}"))
        assertEquals(null, DiagnosticsFile.parse(old.replace("\"version\":1", "\"version\":99")))
    }

    private companion object { const val SECRET_KEY = "api-key-9f" }
}
