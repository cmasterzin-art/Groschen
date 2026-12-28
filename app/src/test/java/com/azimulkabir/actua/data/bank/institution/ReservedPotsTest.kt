package com.azimulkabir.actua.data.bank.institution

import com.azimulkabir.actua.data.bank.pluggy.PluggySnapshots
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import com.azimulkabir.actua.data.bank.institution.SyntheticMercadoPago as Bank

class ReservedPotsTest {
    /** A budget's preferences, updated as the app does after each sync. */
    private val stored = mutableMapOf<String, String>()

    private fun records() = stored.filterKeys { it.startsWith(PotRecord.PREFERENCE_PREFIX) }.mapKeys { it.key.removePrefix(PotRecord.PREFERENCE_PREFIX) }.mapValues { PotRecord.parse(it.value)!! }
    private fun history() = PotHistory.parse(stored.filterKeys { it.startsWith(PotHistory.PREFERENCE_PREFIX) })

    private fun snapshot(day: LocalDate, reserves: List<JSONObject>, says: Boolean? = true, stale: List<String> = emptyList(), status: String = "UPDATED") = BankAccountSnapshot(
        SnapshotKind.BANK, millis(day, 12), millis(day, 9), itemStatus = status, hasReserved = says, staleProducts = stale, pots = PluggySnapshots.reserved(reserves))

    private fun millis(day: LocalDate, hour: Int) = day.atTime(hour, 0).toInstant(ZoneOffset.UTC).toEpochMilli()

    private fun sync(day: LocalDate, reserves: List<JSONObject>, says: Boolean? = true, stale: List<String> = emptyList(), status: String = "UPDATED"): Map<String, String> =
        PotTracker.changes("conta", snapshot(day, reserves, says, stale, status), records(), history()).also { stored += it }

    private val d1 = LocalDate.of(2026, 12, 1)
    private fun five() = Bank.NAMES.indices.map { Bank.reserve(it) }
    private fun key(index: Int) = "reserved:conta:${Bank.uuid(index)}"

    @Test fun everyReserveBecomesItsOwnCofrinho() {
        val pots = PluggySnapshots.reserved(five())
        assertEquals(Bank.NAMES, pots.map { it.name })
        assertEquals(Bank.CENTS, pots.map { it.cents })
        assertTrue(pots.all { it.amount == PotAmount.KNOWN && it.currency == "BRL" && !it.provisional })
        assertEquals(105.0, pots.first().rate!!.indexerPercent!!, 0.0001)
        // The code follows the listing, whatever its size.
        assertEquals(6, PluggySnapshots.reserved(five() + Bank.reserve(0, "Sexto", 1, Bank.uuid(9))).size)
    }

    @Test fun bandsAddUpAndUnreadableAmountsStayUnknown() {
        fun pot(vararg bands: JSONObject) = PluggySnapshots.reserved(listOf(JSONObject().put("name", "X").put("identification", "i").put("availableAmounts", JSONArray(bands.toList())))).single()
        fun band(amount: Any?, currency: String = "BRL") = JSONObject().put("amount", amount ?: JSONObject.NULL).put("currencyCode", currency)
        assertEquals(30_005L to PotAmount.KNOWN, pot(band(100.02), band("200.0300")).let { it.cents to it.amount })
        assertEquals(PotAmount.MISSING, pot(band(100), band(null)).amount)
        assertEquals(PotAmount.MISSING, pot().amount)
        assertEquals(PotAmount.MISSING, pot(band(100), JSONObject().put("amount", 10)).amount)
        assertEquals(PotAmount.MISSING, pot(JSONObject().put("amount", 10)).amount)
        assertEquals(PotAmount.MISSING, pot(band("92233720368547758.07"), band("0.01")).amount)
        assertEquals(1000L to PotAmount.KNOWN, pot(band(10, "brl")).let { it.cents to it.amount })
        assertEquals(PotAmount.OTHER_CURRENCY, pot(band(100), band(10, "USD")).amount)
        assertEquals(0L to PotAmount.KNOWN, pot(band(0)).let { it.cents to it.amount })
    }

    @Test fun equalNamesAndMissingIdentifiersNeverMerge() {
        val same = PluggySnapshots.reserved(listOf(Bank.reserve(0, "Igual", 100), Bank.reserve(1, "Igual", 200)))
        assertEquals(2, same.map { it.id }.distinct().size)
        val without = PluggySnapshots.reserved(listOf(Bank.reserve(0, "Igual", 100, null), Bank.reserve(1, "Igual", 200, null), Bank.reserve(2, "Repetido", 1, "x"), Bank.reserve(3, "Outro", 2, "x")))
        assertEquals(4, without.map { it.id }.distinct().size)
        assertEquals(listOf(true, true, false, true), without.map { it.provisional })
        assertEquals(303L, without.sumOf { it.cents })
    }

    @Test fun repeatedSyncsWriteNothing() {
        assertEquals(10, sync(d1, five()).size)
        assertTrue(sync(d1, five()).isEmpty())
        assertTrue(sync(d1.plusDays(3), five()).isEmpty())
        assertEquals(5, history().size)
        assertTrue(history().values.all { it.size == 1 })
    }

    @Test fun balanceChangesAreKeptOncePerDay() {
        sync(d1, five())
        sync(d1.plusDays(1), listOf(Bank.reserve(0, cents = 1)) + five().drop(1))
        sync(d1.plusDays(1), listOf(Bank.reserve(0, cents = 2)) + five().drop(1))
        sync(LocalDate.of(2027, 1, 2), listOf(Bank.reserve(0, cents = 3)) + five().drop(1))
        assertEquals(listOf(425_000L, 2, 3), history().getValue(key(0)).map { it.cents })
        assertEquals(listOf("202612", "202701"), stored.keys.filter { it.startsWith(PotHistory.PREFERENCE_PREFIX + key(0)) }.map { it.takeLast(6) }.sorted())
        // An answer older than what is known does not rewrite the past.
        assertTrue(sync(d1.minusDays(5), listOf(Bank.reserve(0, cents = 9)) + five().drop(1)).keys.none { "history" in it })
    }

    @Test fun renameKeepsTheCofrinho() {
        sync(d1, five())
        sync(d1.plusDays(1), listOf(Bank.reserve(0, "Nome novo")) + five().drop(1))
        val record = records().getValue(key(0))
        assertEquals("Nome novo" to "Reserva de teste", record.bankName to record.formerName)
        assertEquals(5, records().size)
        // A listing without the name is not a rename.
        assertTrue(sync(d1.plusDays(2), listOf(Bank.reserve(0, null)) + five().drop(1)).isEmpty())
    }

    @Test fun absenceCountsOnlyInACompleteListing() {
        sync(d1, five())
        val four = five().drop(1)
        assertTrue(sync(d1.plusDays(1), four, stale = listOf("accounts")).isEmpty())
        assertTrue(sync(d1.plusDays(1), four, status = "OUTDATED").isEmpty())
        assertTrue(sync(d1.plusDays(1), emptyList(), says = null).isEmpty())
        // "It has reserves" without a list is an incomplete answer.
        assertTrue(sync(d1.plusDays(1), emptyList(), says = true).isEmpty())
        sync(d1.plusDays(2), four)
        assertEquals(d1.plusDays(2), records().getValue(key(0)).missingSince)
        assertEquals(listOf(425_000L), history().getValue(key(0)).map { it.cents })
        // It was temporary.
        sync(d1.plusDays(3), five())
        assertNull(records().getValue(key(0)).missingSince)
        sync(d1.plusDays(4), emptyList(), says = false)
        assertTrue(records().values.all { it.missingSince == d1.plusDays(4) })
    }

    private fun observed(vararg points: Pair<Int, Long>) = points.map { (day, cents) -> PotObservation(millis(d1.plusDays(day.toLong()), 12), null, cents, "BRL", PotSource.RESERVED) }

    @Test fun nothingIsDrawnBeforeTheFirstObservation() {
        val history = observed(0 to 100, 10 to 300)
        val today = d1.plusDays(12)
        assertEquals(listOf(d1 to 100L, d1.plusDays(10) to 300L, today to 300L), PotEvolution.points(history, emptyList(), EvolutionRange.ALL, today).map { it.date to it.cents })
        // The balance in force opens a shorter period.
        assertEquals(100L, PotEvolution.points(history, emptyList(), EvolutionRange.WEEK, today).first().cents)
        assertTrue(PotEvolution.points(emptyList(), listOf(d1 to 5L), EvolutionRange.ALL, today).isEmpty())
        // Confirmed rows allow an estimate, marked as one, until it would go below zero.
        val estimated = PotEvolution.points(history, listOf(d1.minusDays(3) to 60L, d1.minusDays(6) to 40L, d1.minusDays(9) to 500L), EvolutionRange.ALL, today).filter { it.estimated }
        assertEquals(listOf(d1.minusDays(9) to 0L, d1.minusDays(6) to 40L, d1.minusDays(3) to 100L), estimated.map { it.date to it.cents })
        val total = PotEvolution.total(mapOf("a" to history, "b" to observed(5 to 50)), { "conta" }, EvolutionRange.ALL, today)
        assertEquals(listOf(100L, 150L, 350L, 350L), total.map { it.cents })
    }

    private fun move(id: String, day: Int, cents: Long, text: String = "RESGATE") = PotMovement(id, "conta", d1.plusDays(day.toLong()), cents, text)
    private fun candidate(key: String, name: String, vararg points: Pair<Int, Long>) = PotSuggestions.Candidate(key, listOf(name), observed(*points))

    @Test fun aRowIsSuggestedOnlyWithoutRivals() {
        val a = candidate("a", "Viagem", 0 to 100_000, 5 to 75_000)
        val b = candidate("b", "Carro", 0 to 50_000, 5 to 50_000)
        assertEquals(PotSuggestion("r", "a", SuggestionReason.BALANCE), PotSuggestions.of(listOf(move("r", 3, 25_000)), listOf(a, b))["r"])
        // Two equal withdrawals, or two cofrinhos that fell by the same value: the user decides.
        assertTrue(PotSuggestions.of(listOf(move("r", 3, 25_000), move("s", 4, 25_000)), listOf(a, b)).isEmpty())
        assertTrue(PotSuggestions.of(listOf(move("r", 3, 25_000)), listOf(a, candidate("c", "Curso", 0 to 30_000, 5 to 5_000))).isEmpty())
        assertTrue(PotSuggestions.of(listOf(move("r", 20, 25_000)), listOf(a, b)).isEmpty())
        assertEquals("b", PotSuggestions.of(listOf(move("r", 20, 1, "Dinheiro retirado Carro")), listOf(a, b)).getValue("r").potKey)
        assertTrue(PotSuggestions.of(listOf(move("r", 20, 1, "Carro e viagem")), listOf(a, b)).isEmpty())
    }

    @Test fun growthIsNeverTakenForYieldByDefault() {
        fun gaps(history: List<PotObservation>, own: List<PotMovement> = emptyList(), open: List<PotMovement> = emptyList()) = PotSuggestions.gaps(history, own, open).map { it.cents to it.yieldLike }
        assertEquals(listOf(40L to true), gaps(observed(0 to 100_000, 1 to 100_040)))
        assertEquals(listOf(5_000L to false), gaps(observed(0 to 100_000, 1 to 105_000)))
        assertEquals(listOf(-10L to false), gaps(observed(0 to 100_000, 1 to 99_990)))
        // With a doubtful row around, a small gain could be anything.
        assertEquals(listOf(40L to false), gaps(observed(0 to 100_000, 1 to 100_040), open = listOf(move("x", 1, -40))))
        assertEquals(listOf(40L to true), gaps(observed(0 to 100_000, 1 to 105_040), own = listOf(move("x", 1, -5_000))))
    }

    @Test fun farConsentEndIsNoTerm() {
        assertFalse(ConsentDates.isReal(Instant.parse("9999-12-31T23:59:59Z")))
        assertTrue(ConsentDates.isReal(Instant.parse("2027-10-01T00:00:00Z")))
        val old = BankAccountSnapshot(SnapshotKind.BANK, 1, consentExpiresAt = Instant.parse("9999-12-31T00:00:00Z").toEpochMilli())
        assertNull(BankAccountSnapshot.fromJson(old.toJson().toString())!!.consentExpiresAt)
    }
}
