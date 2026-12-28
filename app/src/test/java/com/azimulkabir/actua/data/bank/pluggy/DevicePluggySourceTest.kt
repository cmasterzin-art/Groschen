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
                // Pluggy answers a connection without investments or bills with an empty list, not with an error.
                val empty = """{"page":1,"totalPages":1,"results":[]}"""
                val (code, body) = routes[path] ?: if (path.startsWith("/investments?") || path.startsWith("/bills?") || path.startsWith("/loans?") || path.startsWith("/consents?")) 200 to empty else 404 to "{}"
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

    @Test fun aReachableAccountOutsideConfiguredItemsIsNeverDownloaded() {
        routes["/accounts/acc-1"] = 200 to bankAccount("acc-1", "unlisted-item")
        val result = source("allowed-item").download("acc-1", "2026-12-01")
        assertEquals("attention-required", result.status)
        assertTrue(result.transactions.isEmpty())
        assertEquals(2, server.requestCount) // /auth and the requested account metadata only
    }

    @Test fun aReachableInvestmentOutsideConfiguredItemsIsNeverDownloaded() {
        routes["/investments/fund"] = 200 to investment("fund", "unlisted-item")
        val result = source("allowed-item").download("investment:fund", "2026-12-01")
        assertEquals("attention-required", result.status)
        assertTrue(result.transactions.isEmpty())
        assertEquals(2, server.requestCount)
    }

    @Test fun discoveryIgnoresRowsExplicitlyBelongingToADifferentItem() {
        item("item-1", "UPDATED", "Itaú")
        routes["/accounts?itemId=item-1"] = 200 to """{"results":[${bankAccount("a1", "item-1")},${bankAccount("unexpected", "other")}]}"""
        routes["/investments?itemId=item-1&page=1"] = 200 to """{"results":[${investment("fund", "other")}]}"""
        val result = source("item-1").accounts() as ProviderAccountsResult.Available
        assertEquals(listOf("a1"), result.accounts.map { it.id })
        assertTrue(result.problems.isNotEmpty())
    }

    @Test fun downloadCarriesInvestedCents() {
        item("item-1", "UPDATED", "Mercado Pago")
        routes["/accounts/acc-1"] = 200 to bankAccount("acc-1", "item-1").replace(
            """"bankData":{"closingBalance":100.5}""", """"bankData":{"closingBalance":100.5,"automaticallyInvestedBalance":10.5}""",
        )
        routes["/v2/transactions?accountId=acc-1&dateFrom=2026-12-01"] = 200 to """{"results":[],"next":null}"""

        assertEquals(1050L, source("item-1").download("acc-1", "2026-12-01").investedCents)
    }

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

    @Test fun cannotReplaceAbsentAvailableBalanceWithZeroOrWithTheClosingBalance() {
        item("item-1", "UPDATED", "Banco sem saldo")
        val noBalance = org.json.JSONObject(bankAccount("a1", "item-1")).apply { remove("balance") }
        // The closing figure includes blocked amounts; it is not the amount the customer can spend.
        routes["/accounts?itemId=item-1"] = 200 to """{"results":[$noBalance]}"""
        val accounts = source("item-1").accounts() as ProviderAccountsResult.Available
        org.junit.Assert.assertNull(accounts.accounts.single().balance)
    }

    @Test fun unknownItemIdDoesNotBlockOtherBanks() {
        item("item-2", "UPDATED", "Banco B")
        routes["/accounts?itemId=item-2"] = 200 to """{"results":[${bankAccount("b1", "item-2")}]}"""

        val result = source("item-x", "item-2").accounts() as ProviderAccountsResult.Available

        assertEquals(listOf("b1"), result.accounts.map { it.id })
        assertEquals(listOf("Item ID item-x não encontrado no Meu Pluggy"), result.problems)
    }

    private fun investment(id: String, itemId: String, status: String = "ACTIVE") =
        """{"id":"$id","itemId":"$itemId","name":"Cofrinho $id","type":"FIXED_INCOME","balance":250.0,""" +
            """"currencyCode":"BRL","status":"$status"}"""

    @Test fun investmentsAreListedAsAccounts() {
        item("item-1", "UPDATED", "Mercado Pago")
        routes["/accounts?itemId=item-1"] = 200 to """{"results":[${bankAccount("a1", "item-1")}]}"""
        routes["/investments?itemId=item-1&page=1"] = 200 to
            """{"page":1,"totalPages":1,"results":[${investment("inv-1", "item-1")}]}"""

        val result = source("item-1").accounts() as ProviderAccountsResult.Available

        assertEquals(listOf("a1", "investment:inv-1"), result.accounts.map { it.id })
        assertEquals("Cofrinho inv-1", result.accounts[1].name)
        assertEquals(250.0, result.accounts[1].balance!!, 0.0)
        assertEquals(emptyList<String>(), result.notes)
    }

    /** Spec 1b.7: the first real Mercado Pago test must say when the connector lists no cofrinho. */
    @Test fun noInvestmentAnywhereIsANoteNamingTheBank() {
        item("item-1", "UPDATED", "Mercado Pago")
        routes["/accounts?itemId=item-1"] = 200 to """{"results":[${bankAccount("a1", "item-1")}]}"""
        routes["/investments?itemId=item-1&page=1"] = 200 to """{"page":1,"totalPages":1,"results":[]}"""

        val result = source("item-1").accounts() as ProviderAccountsResult.Available

        assertEquals(listOf("Nenhum cofrinho encontrado para Mercado Pago"), result.notes)
        assertEquals(emptyList<String>(), result.problems)
    }

    @Test fun withdrawnInvestmentIsHidden() {
        item("item-1", "UPDATED", "Mercado Pago")
        routes["/accounts?itemId=item-1"] = 200 to """{"results":[]}"""
        routes["/investments?itemId=item-1&page=1"] = 200 to
            """{"page":1,"totalPages":1,"results":[${investment("inv-1", "item-1", "TOTAL_WITHDRAWAL")},${investment("inv-2", "item-1")}]}"""

        val result = source("item-1").accounts() as ProviderAccountsResult.Available

        assertEquals(listOf("investment:inv-2"), result.accounts.map { it.id })
    }

    @Test fun investmentsRefusedKeepsBankAccounts() {
        item("item-1", "UPDATED", "Mercado Pago")
        routes["/accounts?itemId=item-1"] = 200 to """{"results":[${bankAccount("a1", "item-1")}]}"""
        routes["/investments?itemId=item-1&page=1"] = 403 to "{}"

        val result = source("item-1").accounts() as ProviderAccountsResult.Available

        assertEquals(listOf("a1"), result.accounts.map { it.id })
        // A refusal is reported as one; up to 0.3.0 it read as "no cofrinho found".
        assertEquals(listOf("Não foi possível consultar os investimentos de Mercado Pago (HTTP 403). Isso não quer dizer que não existam"), result.problems)
        assertEquals(emptyList<String>(), result.notes)
    }

    @Test fun investmentDownloadUsesMovements() {
        item("item-1", "UPDATED", "Mercado Pago")
        routes["/investments/inv-1"] = 200 to investment("inv-1", "item-1")
        routes["/investments/inv-1/transactions?page=1"] = 200 to
            """{"page":1,"totalPages":1,"results":[{"id":"m1","amount":100.0,"movementType":"CREDIT","type":"BUY","date":"2026-12-05T10:00:00.000Z"}]}"""

        val download = source("item-1").download("investment:inv-1", "2026-12-01")

        assertEquals("ok", download.status)
        assertEquals(25000L, download.balanceCents)
        assertEquals(10000L, download.transactions.single().amountCents)
        assertEquals("Aplicação", download.transactions.single().payeeName)
    }

    @Test fun investmentDownloadAsksToRenewExpiredItem() {
        item("item-1", "LOGIN_ERROR", "Mercado Pago")
        routes["/investments/inv-1"] = 200 to investment("inv-1", "item-1")

        val download = source("item-1").download("investment:inv-1", "2026-12-01")

        assertEquals("reauth-required", download.status)
    }

    private val movements = "/v2/transactions?accountId=acc-1&dateFrom=2026-12-01"
    private val noRows = 200 to """{"results":[],"next":null}"""

    @Test fun partialUpdateDownloadsWithANote() {
        routes["/items/item-1"] = 200 to """{"id":"item-1","status":"UPDATED","executionStatus":"PARTIAL_SUCCESS","connector":{"id":606,"name":"Mercado Pago"},
            "statusDetail":{"accounts":{"isUpdated":true},"investments":{"isUpdated":false}}}"""
        routes["/accounts/acc-1"] = 200 to bankAccount("acc-1", "item-1")
        routes[movements] = noRows

        val download = source("item-1").download("acc-1", "2026-12-01")

        assertEquals("ok", download.status)
        assertEquals("O Pluggy só conseguiu atualizar parte dos dados de Mercado Pago", download.problem)
        assertEquals("mercado-pago", download.snapshot?.institutionId)
        assertEquals(listOf("investments"), download.snapshot?.staleProducts)
    }

    @Test fun goneAccountOfAnEndedConsentAsksToRenew() {
        routes["/items/item-1"] = 200 to
            """{"id":"item-1","status":"UPDATED","consentExpiresAt":"2020-01-01T00:00:00.000Z","connector":{"name":"Mercado Pago"}}"""

        val download = source("item-1").download("acc-1", "2026-12-01")

        assertEquals("reauth-required", download.status)
        assertEquals("Renove a conexão com Mercado Pago no Meu Pluggy", download.problem)
    }

    @Test fun userChoiceDecidesTheTotal() {
        item("item-1", "UPDATED", "Mercado Pago")
        routes["/accounts/acc-1"] = 200 to bankAccount("acc-1", "item-1").replace(
            """"bankData":{"closingBalance":100.5}""", """"bankData":{"closingBalance":100.5,"automaticallyInvestedBalance":10.5}""")
        routes[movements] = noRows
        fun total(relation: com.azimulkabir.actua.data.bank.institution.InvestedRelation?) = DevicePluggySource(
            PluggyApiClient("id", "secret", OkHttpClient(), server.url("/")), listOf("item-1"), investedRelation = { relation },
        ).download("acc-1", "2026-12-01").balanceCents

        assertEquals(10050L, total(null))
        assertEquals(11100L, total(com.azimulkabir.actua.data.bank.institution.InvestedRelation.SEPARATE))
        assertEquals(1050L, total(com.azimulkabir.actua.data.bank.institution.InvestedRelation.CONTAINS_BALANCE))
    }

    @Test fun liveBalanceReplacesTheStoredOneOnlyWhenAsked() {
        item("item-1", "UPDATED", "Mercado Pago")
        routes["/accounts/acc-1"] = 200 to bankAccount("acc-1", "item-1")
        routes["/accounts/acc-1/balance"] = 200 to """{"balance":80.25,"updateDateTime":"2026-12-20T10:00:00.000Z"}"""
        routes[movements] = noRows
        fun read(live: Boolean) = DevicePluggySource(PluggyApiClient("id", "secret", OkHttpClient(), server.url("/")), listOf("item-1"), liveBalances = live)
            .download("acc-1", "2026-12-01")

        assertEquals(10050L, read(false).balanceCents)
        assertEquals(null, read(false).snapshot?.balanceReadAt)
        assertEquals(8025L, read(true).balanceCents)
        assertEquals(java.time.Instant.parse("2026-12-20T10:00:00Z").toEpochMilli(), read(true).snapshot?.balanceReadAt)
        routes["/accounts/acc-1/balance"] = 404 to "{}"
        assertEquals(10050L, read(true).balanceCents)
    }

    @Test fun cardBringsLimitAndBillsAndSurvivesRefusedBills() {
        item("item-1", "UPDATED", "Mercado Pago")
        routes["/accounts/card-1"] = 200 to """{"id":"card-1","type":"CREDIT","name":"Cartão","balance":900.0,"currencyCode":"BRL","itemId":"item-1","updatedAt":"2026-12-10T12:00:00.000Z",
            "creditData":{"creditLimit":5000,"availableCreditLimit":4100,"brand":"VISA","balanceDueDate":null}}"""
        routes["/v2/transactions?accountId=card-1&dateFrom=2026-12-01"] = noRows
        routes["/bills?accountId=card-1&page=1"] = 200 to """{"page":1,"totalPages":1,"results":[{"id":"b1","dueDate":"2026-12-10T00:00:00.000Z",
            "billClosingDate":"2026-12-03T00:00:00.000Z","totalAmount":321.09,"payments":[{"amount":100}],"financeCharges":[{"type":"IOF","amount":1.5},{"type":"OTHER","amount":9}]}]}"""

        val snapshot = requireNotNull(source("item-1").download("card-1", "2026-12-01").snapshot)
        assertEquals(500000L, snapshot.card?.limitCents)
        assertEquals(90000L, snapshot.card?.usedCents)
        assertEquals(null, snapshot.card?.dueDay)
        val bill = snapshot.bills.single()
        assertEquals(listOf(32109L, 10000L, 150L), listOf(bill.totalCents, bill.paymentsCents, bill.chargesCents))
        assertEquals(20261203 to 20261210, bill.closeDay to bill.dueDay)

        routes["/bills?accountId=card-1&page=1"] = 403 to "{}"
        val refused = source("item-1").download("card-1", "2026-12-01")
        assertEquals("ok", refused.status)
        assertEquals(com.azimulkabir.actua.data.bank.institution.DataState.ERROR, refused.snapshot?.billsState)
    }

    @Test fun syntheticMercadoPagoDownloadsEveryCofrinhoAndContract() {
        val bank = com.azimulkabir.actua.data.bank.institution.SyntheticMercadoPago
        bank.routes().forEach { (path, body) -> routes[when (path) {
            "/v2/transactions" -> "/v2/transactions?accountId=acc-mp&dateFrom=2026-10-01"
            "/loans" -> "/loans?itemId=item-mp&page=1"
            "/consents" -> "/consents?itemId=item-mp&page=1"
            else -> path
        }] = 200 to body }
        val source = source("item-mp")
        val download = source.download("acc-mp", "2026-10-01")
        assertEquals("ok" to null, download.status to download.problem)
        assertEquals(219, download.transactions.size)
        // Balance and invested money are the same R$ 1.000,00.
        assertEquals(100_000L, download.balanceCents)
        val snapshot = download.snapshot!!
        assertEquals(bank.NAMES, snapshot.pots.map { it.name })
        assertEquals(5, snapshot.loans.size)
        assertEquals(null, snapshot.consentExpiresAt)
        assertEquals(false, snapshot.cardsAuthorized)
        assertEquals(snapshot, com.azimulkabir.actua.data.bank.institution.BankAccountSnapshot.fromJson(snapshot.toJson().toString()))
        // Contracts that cannot be read never stop the account.
        routes["/loans?itemId=item-mp&page=1"] = 403 to "{}"
        val refused = source("item-mp").download("acc-mp", "2026-10-01")
        assertEquals("ok", refused.status)
        assertEquals(com.azimulkabir.actua.data.bank.institution.DataState.ERROR, refused.snapshot!!.loansState)
    }
    @Test fun mixedOptionalProductsDoNotPolluteOrBlockTheCheckedAccountsLedger() {
        item("item-1", "UPDATED", "Nubank")
        routes["/accounts/acc-1"] = 200 to bankAccount("acc-1", "item-1")
        routes[movements] = 200 to """{"results":[{"id":"mine","accountId":"acc-1","date":"2026-12-05","amount":5}],"next":null}"""
        routes["/loans?itemId=item-1&page=1"] = 200 to """{"results":[{"id":"l1","itemId":"other","productName":"Synthetic"}]}"""
        routes["/consents?itemId=item-1&page=1"] = 200 to """{"results":[{"itemId":"other","openFinancePermissionsGranted":["CREDIT_CARDS_READ"]}]}"""
        val result = source("item-1").download("acc-1", "2026-12-01")
        assertEquals("ok", result.status)
        assertEquals("mine", result.transactions.single().financialId)
        val snapshot = requireNotNull(result.snapshot)
        assertTrue(snapshot.loans.isEmpty())
        assertEquals(com.azimulkabir.actua.data.bank.institution.DataState.ERROR, snapshot.loansState)
        org.junit.Assert.assertNull(snapshot.cardsAuthorized)
    }

    @Test fun foreignBillIsUnavailableNotAPaidOrEmptyInvoice() {
        item("item-1", "UPDATED", "Itaú")
        routes["/accounts/acc-1"] = 200 to bankAccount("acc-1", "item-1").replace("BANK", "CREDIT")
        routes[movements] = noRows
        routes["/bills?accountId=acc-1&page=1"] = 200 to """{"results":[{"id":"b1","accountId":"other","dueDate":"2026-12-22","totalAmount":100}]}"""
        val result = source("item-1").download("acc-1", "2026-12-01")
        assertEquals("ok", result.status)
        val snapshot = requireNotNull(result.snapshot)
        assertTrue(snapshot.bills.isEmpty())
        assertEquals(com.azimulkabir.actua.data.bank.institution.DataState.ERROR, snapshot.billsState)
    }

    @Test fun unqualifiedPartialSuccessDoesNotReportDisappearedTransactionsOrCofrinhosAsConfirmed() {
        routes["/items/item-1"] = 200 to """{"id":"item-1","status":"UPDATED","executionStatus":"PARTIAL_SUCCESS","connector":{"name":"Nubank"}}"""
        routes["/accounts/acc-1"] = 200 to bankAccount("acc-1", "item-1")
        routes[movements] = noRows
        val download = source("item-1").download("acc-1", "2026-12-01")
        assertEquals("ok", download.status) // cached rows are still usable
        assertEquals("O Pluggy só conseguiu atualizar parte dos dados de Nubank", download.problem)
        val snapshot = download.snapshot!!.copy(hasReserved = false)
        val now = java.time.Instant.ofEpochMilli(snapshot.fetchedAt)
        val panels = com.azimulkabir.actua.data.bank.institution.BankPanels
        val tracker = com.azimulkabir.actua.data.bank.institution.PotTracker
        assertTrue(panels.isStale(snapshot, now))
        assertTrue(panels.isBalanceStale(snapshot, now))
        org.junit.Assert.assertFalse(tracker.isComplete(snapshot))
        val earlier = com.azimulkabir.actua.data.bank.institution.PotRecord("Viagem", java.time.LocalDate.parse("2026-12-01"))
        val record = mapOf("reserved:acc-1:r1" to earlier)
        assertTrue(tracker.changes("acc-1", snapshot, record, emptyMap()).isEmpty())
        val next = snapshot.copy(executionStatus = "SUCCESS")
        assertTrue(tracker.isComplete(next))
        assertTrue(tracker.changes("acc-1", next, record, emptyMap()).isNotEmpty())
        // An explicitly unrelated stale product need not invalidate the checking account's pot listing.
        assertTrue(tracker.isComplete(snapshot.copy(staleProducts = listOf("loans"))))
    }

}
