package com.azimulkabir.actua.data.bank.pluggy

import com.azimulkabir.actua.data.bank.institution.BankAccountSnapshot
import com.azimulkabir.actua.data.bank.institution.BillStatus
import com.azimulkabir.actua.data.bank.institution.DataState
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

/** Synthetic records. Never join caches on only a bank name, display label or provider account ID. */
class PluggyOptionalProductIntegrityTest {
    private fun bill(month: String) = JSONObject().put("id", month).put("dueDate", "2026-$month-10").put("totalAmount", 100)
    private fun card(rows: List<JSONObject>) = PluggySnapshots.account(
        JSONObject().put("type", "CREDIT"), null, null, null, Result.success(rows), 1L,
    )
    private fun loans(rows: List<JSONObject>) = PluggySnapshots.account(
        JSONObject().put("type", "BANK"), null, null, null, null, 1L, Result.success(rows),
    )
    private fun scope(app: String = "app-A", item: String = "item", account: String = "Account") =
        PluggyApiClient(app, "synthetic-unused").productScope(item, account)

    @Test fun invalidMiddleInvoiceCannotMakeJulyPaymentSettleMay() {
        val may = bill("05")
        val june = bill("06").apply { remove("totalAmount") }
        val july = bill("07").put("payments", JSONArray().put(JSONObject().put("amount", 100)))
        val partial = card(listOf(may, june, july))
        assertEquals(DataState.ERROR, partial.billsState)
        assertTrue(partial.bills.isEmpty())
        val lastKnown = card(listOf(may, bill("06"), july)).copy(productScope = scope())
        val cached = partial.copy(productScope = scope()).retainingUnavailableProducts(lastKnown)
        assertEquals(lastKnown.bills, cached.bills)
        assertEquals(DataState.ERROR, cached.billsState)
        assertTrue(cached.billViews().all { it.status == BillStatus.UNKNOWN && it.paidCents == null })
    }

    @Test fun badAmountsAndRepeatedBillIdsAreNotACompleteProductButGenuineEmptyCanClearIt() {
        val valid = bill("05")
        val previous = card(listOf(valid)).copy(productScope = scope())
        val malformed = bill("06").put("payments", JSONArray().put(JSONObject().put("amount", "missing")))
        for (rows in listOf(listOf(valid, malformed), listOf(valid, valid))) {
            val current = card(rows).copy(productScope = scope()).retainingUnavailableProducts(previous)
            assertEquals(DataState.ERROR, current.billsState)
            assertEquals(previous.bills, current.bills)
        }
        val empty = card(emptyList()).copy(productScope = scope()).retainingUnavailableProducts(previous)
        assertEquals(DataState.EMPTY, empty.billsState)
        assertTrue(empty.bills.isEmpty())
    }

    @Test fun loanWithoutIdentityDoesNotAssertZeroContractsAndMixedBatchCannotErasePrevious() {
        val known = JSONObject().put("id", "loan-1")
        val missingId = JSONObject().put("productName", "example")
        val before = loans(listOf(known)).copy(productScope = scope())
        for (rows in listOf(listOf(missingId), listOf(known, missingId), listOf(known, known))) {
            val fresh = loans(rows).copy(productScope = scope())
            assertEquals(DataState.ERROR, fresh.loansState)
            assertTrue(fresh.loans.isEmpty())
            assertEquals(before.loans, fresh.retainingUnavailableProducts(before).loans)
        }
        val empty = loans(emptyList()).copy(productScope = scope()).retainingUnavailableProducts(before)
        assertEquals(DataState.EMPTY, empty.loansState)
        assertTrue(empty.loans.isEmpty())
    }

    @Test fun cacheRequiresProvenApplicationItemAccountAndKindAndIsCompatibleWithLegacyJson() {
        val origin = scope()
        val previous = loans(listOf(JSONObject().put("id", "earlier"))).copy(productScope = origin)
        val failed = loans(listOf(JSONObject())).copy(productScope = origin)
        val roundTrip = BankAccountSnapshot.fromJson(previous.toJson().toString())!!
        assertEquals(previous.loans, failed.retainingUnavailableProducts(roundTrip).loans)
        for (different in listOf(scope(app = "app-B"), scope(item = "other-item"), scope(account = "account"))) {
            assertNotEquals(origin, different)
            assertTrue(failed.copy(productScope = different).retainingUnavailableProducts(roundTrip).loans.isEmpty())
        }
        val legacy = BankAccountSnapshot.fromJson(previous.toJson().apply { remove("productScope") }.toString())!!
        assertNull(legacy.productScope)
        assertTrue(failed.retainingUnavailableProducts(legacy).loans.isEmpty())
        assertTrue(failed.retainingUnavailableProducts(roundTrip.copy(kind = com.azimulkabir.actua.data.bank.institution.SnapshotKind.CARD)).loans.isEmpty())
        assertFalse(origin.contains("app-A")); assertFalse(origin.contains("Account"))
    }
}
