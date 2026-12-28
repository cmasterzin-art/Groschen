package com.azimulkabir.actua.data.bank.pluggy

import com.azimulkabir.actua.data.bank.institution.DataState
import com.azimulkabir.actua.data.bank.institution.Institutions
import com.azimulkabir.actua.data.bank.institution.PotAmount
import com.azimulkabir.actua.data.bank.institution.SnapshotKind
import com.azimulkabir.actua.data.network.BankSyncFeedParsing
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/** Fabricated records only. Zero is a reported fact; a missing fact must never become zero. */
class PluggySnapshotEvidenceTest {
    private val start = "2026-11-01"
    private fun position() = JSONObject("""{"id":"example","name":"CDB","issuer":"Nubank","currencyCode":"BRL"}""")
    private fun bank(kind: String) = JSONObject().put("type", kind).put("updatedAt", "2026-12-01T12:00:00Z")
    private fun positionData(json: JSONObject) =
        PluggyInvestmentFeed.transactionsResponse(json, emptyList(), start).getJSONObject("data")

    @Test fun absentOrInvalidInvestmentBalanceIsNotAZeroInDiscoverySyncOrSnapshot() {
        for (raw in listOf(null, JSONObject.NULL, "not a balance")) {
            val input = position().apply { if (raw != null) put("balance", raw) }
            assertFalse(PluggyInvestmentFeed.asAccount(input).has("balance"))
            assertFalse(positionData(input).has("startingBalance"))
            assertEquals(0, positionData(input).getJSONArray("balances").length())
            val snap = PluggySnapshots.investment(input, null, 42)
            assertEquals(PotAmount.MISSING, snap.pots.single().amount)
            assertEquals(SnapshotKind.INVESTMENT, snap.kind)
            assertNull(snap.institutionId) // issuer is not the connected institution
            assertEquals("CDB", snap.pots.single().name) // generic CDB is not relabelled a Caixinha
        }
    }

    @Test fun realZeroIsReportedAndNotConfusedWithUnknownOrForeignCurrency() {
        val zero = position().put("balance", 0)
        assertEquals(0L, positionData(zero).getLong("startingBalance"))
        assertEquals(PotAmount.KNOWN, PluggySnapshots.investment(zero, null, 1).pots.single().amount)
        val foreign = position().put("balance", 75).put("currencyCode", "USD")
        val pot = PluggySnapshots.investment(foreign, null, 1).pots.single()
        assertEquals(PotAmount.OTHER_CURRENCY, pot.amount)
        assertEquals("USD", pot.currency)
        foreign.remove("currencyCode")
        assertEquals(PotAmount.MISSING, PluggySnapshots.investment(foreign, null, 1).pots.single().amount)
    }

    @Test fun bankAndCardWithNoBalanceDoNotInventAnOpeningEntry() {
        for (kind in listOf("BANK", "CREDIT")) {
            val input = bank(kind)
            val response = PluggyFeed.transactionsResponse(input, emptyList(), start)
            assertNull(BankSyncFeedParsing.singleDownload(response, "synthetic").balanceCents)
            assertEquals(0, response.getJSONObject("data").getJSONArray("balances").length())
            input.put("balance", 0)
            assertEquals(0L, PluggyFeed.accountTotalCents(input))
        }
        val itau = bank("BANK").put("balance", 150).put("bankData", JSONObject().put("automaticallyInvestedBalance", 130))
        assertEquals(15000L, PluggyFeed.accountTotalCents(itau, Institutions.ITAU))
    }

    @Test fun missingInvoiceIsNotInferredFromCardUsedCredit() {
        val card = bank("CREDIT").put("balance", 180).put("creditData", JSONObject().put("creditLimit", 900))
        val snap = PluggySnapshots.account(card, null, Institutions.NUBANK, null, null, 1)
        assertEquals(18000L, snap.card?.usedCents)
        assertEquals(DataState.NOT_REPORTED, snap.billsState)
        assertEquals(0, snap.bills.size)
    }

    @Test fun unavailableDirectionsOrAmountsAreNotInventedAndPendingIsSeparate() {
        fun row(id: String) = JSONObject().put("id", id).put("type", "SELL")
            .put("date", "2026-12-01T12:00:00Z").put("amount", 10)
        val rows = listOf(
            row("settled"),
            row("pending").put("movementType", "CREDIT").put("status", "PENDING"),
            row("invalid").put("movementType", "SIDEWAYS"),
            row("none").apply { remove("amount") },
            row("no-id").apply { remove("id") },
        )
        val result = PluggyInvestmentFeed.transactionsResponse(position(), rows, start)
        val streams = result.getJSONObject("data").getJSONObject("transactions")
        assertEquals(1, streams.getJSONArray("booked").length())
        assertEquals(1, streams.getJSONArray("pending").length())
        val downloaded = BankSyncFeedParsing.singleDownload(result, "investment:example").transactions.associateBy { it.financialId }
        assertEquals(setOf("settled", "pending"), downloaded.keys)
        assertEquals(-1000L, downloaded.getValue("settled").amountCents)
        assertFalse(downloaded.getValue("pending").booked)
    }
}
