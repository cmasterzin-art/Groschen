package com.azimulkabir.actua.data.bank.institution

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

/** One balance the bank reported for a cofrinho. */
data class PotObservation(
    /** When Groschen read it, in epoch milliseconds. */
    val observedAt: Long,
    /** When Pluggy last got it from the bank; null when it does not say. */
    val bankAt: Long?,
    val cents: Long,
    val currency: String?,
    val source: PotSource,
    /** False when the bank sent no identifier, so the cofrinho was recognized by name. */
    val identified: Boolean = true,
) {
    /** The day the figure belongs to, in UTC as the bank's rows. */
    val day: LocalDate get() = Instant.ofEpochMilli(bankAt ?: observedAt).atOffset(ZoneOffset.UTC).toLocalDate()
}

/**
 * What the bank said about a cofrinho over time: its own name, since when it is known and whether it
 * is still listed. Synced preference [PREFERENCE_PREFIX]`<key>`, written only when something changes.
 */
data class PotRecord(
    val bankName: String?,
    val firstDay: LocalDate,
    /** The name before the last change the bank made, and when Groschen saw the change. */
    val formerName: String? = null,
    val renamedOn: LocalDate? = null,
    /** The first complete listing without it. It may have been closed; Groschen never deletes it. */
    val missingSince: LocalDate? = null,
) {
    fun toJson(): String = JSONObject().putOpt("name", bankName).put("first", firstDay.toString()).putOpt("former", formerName)
        .putOpt("renamed", renamedOn?.toString()).putOpt("missing", missingSince?.toString()).toString()

    companion object {
        const val PREFERENCE_PREFIX = "groschen-cofrinho-seen-"

        fun parse(value: String?): PotRecord? = runCatching {
            val json = JSONObject(requireNotNull(value))
            fun text(key: String) = if (json.has(key)) json.getString(key) else null
            PotRecord(text("name"), LocalDate.parse(json.getString("first")), text("former"), text("renamed")?.let(LocalDate::parse), text("missing")?.let(LocalDate::parse))
        }.getOrNull()
    }
}

/**
 * The balances of each cofrinho, kept in the budget as synced preferences, one per cofrinho and month
 * (`groschen-cofrinho-history-<key>@<YYYYMM>`). Actual ignores them, no table is added, and they follow
 * the budget's backups and sync. Nothing is written for a balance that did not change, and a day keeps
 * its last figure only, so a month holds at most 31 short entries.
 */
object PotHistory {
    const val PREFERENCE_PREFIX = "groschen-cofrinho-history-"

    fun preference(key: String, day: LocalDate) = "%s%s@%04d%02d".format(java.util.Locale.ROOT, PREFERENCE_PREFIX, key, day.year, day.monthValue)

    /** Preferences to write so [observation] is kept, or empty when it adds nothing. [stored] is the cofrinho's whole history, oldest first. */
    fun record(key: String, stored: List<PotObservation>, observation: PotObservation): Map<String, String> {
        val last = stored.lastOrNull()
        if (last != null && (observation.day < last.day || (observation.cents == last.cents && observation.currency == last.currency && observation.source == last.source))) return emptyMap()
        val month = stored.filter { it.day.year == observation.day.year && it.day.month == observation.day.month && it.day != observation.day } + observation
        return mapOf(preference(key, observation.day) to encode(month))
    }

    /** Preference id → value, as stored, to cofrinho key → observations, oldest first. */
    fun parse(preferences: Map<String, String>): Map<String, List<PotObservation>> = preferences.entries
        .groupBy({ it.key.removePrefix(PREFERENCE_PREFIX).substringBeforeLast('@') }, { decode(it.value) })
        .mapValues { (_, months) -> months.flatten().sortedWith(compareBy({ it.day }, { it.observedAt })) }

    private fun encode(list: List<PotObservation>): String = JSONArray(list.sortedBy { it.day }.map {
        JSONArray().put(it.observedAt / 1000).put(it.bankAt?.div(1000) ?: 0).put(it.cents).put(it.currency ?: "").put(it.source.name.take(1)).put(if (it.identified) 1 else 0)
    }).toString()

    private fun decode(value: String): List<PotObservation> {
        val array = runCatching { JSONArray(value) }.getOrNull() ?: return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            runCatching {
                val row = array.getJSONArray(index)
                PotObservation(
                    row.getLong(0) * 1000, row.getLong(1).takeIf { it > 0 }?.times(1000), row.getLong(2), row.getString(3).ifEmpty { null },
                    PotSource.entries.first { it.name.take(1) == row.getString(4) }, row.getInt(5) == 1,
                )
            }.getOrNull()
        }
    }
}

/** What one sync changes about the known cofrinhos of an account. Applied through the preferences writer. */
object PotTracker {
    fun key(accountId: String, pot: ReservedPot) = "reserved:$accountId:${pot.id}"

    /**
     * Whether the listing can say that a cofrinho is gone: the bank answered, nothing was stale, and it
     * either listed cofrinhos or said it holds none. "It has some" without a list says nothing.
     */
    fun isComplete(snapshot: BankAccountSnapshot): Boolean = !accountsStale(snapshot) &&
        (if (snapshot.pots.isEmpty()) snapshot.hasReserved == false else true)

    private fun accountsStale(snapshot: BankAccountSnapshot): Boolean =
        snapshot.itemStatus == "OUTDATED" || snapshot.unspecifiedPartialRefresh || "accounts" in snapshot.staleProducts

    /** Preference id → value to write after a successful download of [accountId]. */
    fun changes(
        accountId: String, snapshot: BankAccountSnapshot, records: Map<String, PotRecord>, history: Map<String, List<PotObservation>>,
    ): Map<String, String> = buildMap {
        // A stale copy is an old balance with a new reading date: it would draw a false flat line.
        if (accountsStale(snapshot)) return@buildMap
        val today = Instant.ofEpochMilli(snapshot.fetchedAt).atOffset(ZoneOffset.UTC).toLocalDate()
        val bankAt = snapshot.balanceReadAt ?: snapshot.bankUpdatedAt
        val listed = snapshot.pots.associateBy { key(accountId, it) }
        listed.forEach { (key, pot) ->
            val known = records[key]
            val record = when {
                known == null -> PotRecord(pot.name, today)
                // A name that did not come this time is not a rename.
                pot.name != null && pot.name != known.bankName ->
                    known.copy(bankName = pot.name, formerName = known.bankName, renamedOn = today, missingSince = null)
                else -> known.copy(missingSince = null)
            }
            if (record != known) put(PotRecord.PREFERENCE_PREFIX + key, record.toJson())
            if (pot.amount == PotAmount.KNOWN) putAll(PotHistory.record(key, history[key].orEmpty(),
                PotObservation(snapshot.fetchedAt, snapshot.bankUpdatedAt ?: bankAt, pot.cents, pot.currency, PotSource.RESERVED, !pot.provisional)))
        }
        if (isComplete(snapshot)) records.filter { (key, record) -> key.startsWith("reserved:$accountId:") && key !in listed && record.missingSince == null }
            .forEach { (key, record) -> put(PotRecord.PREFERENCE_PREFIX + key, record.copy(missingSince = today).toJson()) }
    }
}

/** The periods of the evolution chart. */
enum class EvolutionRange(val days: Long?) {
    WEEK(7), MONTH(30), QUARTER(91), HALF_YEAR(182), YEAR(365), ALL(null);

    fun start(today: LocalDate): LocalDate? = days?.let(today::minusDays)
}

/** A point of the chart. [estimated] ones come from the statement, before the first balance Groschen saw. */
data class EvolutionPoint(val date: LocalDate, val cents: Long, val estimated: Boolean)

object PotEvolution {
    /**
     * The balance over [range]. Before the first observation there is nothing, unless [movements] (the
     * cofrinho's own confirmed rows, positive when money came in) allow walking back from it; those points
     * are marked estimated.
     */
    fun points(history: List<PotObservation>, movements: List<Pair<LocalDate, Long>>, range: EvolutionRange, today: LocalDate): List<EvolutionPoint> {
        val first = history.firstOrNull() ?: return emptyList()
        val before = movements.filter { it.first < first.day }.groupBy({ it.first }, { it.second }).toSortedMap(compareByDescending { it })
        val estimated = ArrayDeque<EvolutionPoint>()
        // Rows on the first day are already in that day's balance.
        var balance = first.cents - movements.filter { it.first == first.day }.sumOf { it.second }
        before.forEach { (date, cents) ->
            estimated.addFirst(EvolutionPoint(date, balance, true))
            balance -= cents.sum()
        }
        // Going below zero means rows are missing: nothing honest can be drawn that far back.
        val known = estimated.takeLastWhile { it.cents >= 0 } + history.map { EvolutionPoint(it.day, it.cents, false) }
        return window(known, range, today)
    }

    /** The sum of several cofrinhos. A day counts only once every account in it had been read. */
    fun total(histories: Map<String, List<PotObservation>>, accountOf: (key: String) -> String, range: EvolutionRange, today: LocalDate): List<EvolutionPoint> {
        val filled = histories.filterValues { it.isNotEmpty() }
        val start = filled.entries.groupBy { accountOf(it.key) }.values.map { list -> list.minOf { it.value.first().day } }.maxOrNull() ?: return emptyList()
        val days = filled.values.flatten().map { it.day }.filter { it >= start }.toSortedSet() + start
        return window(days.sorted().map { day ->
            // One the bank had not listed yet held nothing Groschen knows of.
            EvolutionPoint(day, filled.values.sumOf { list -> list.lastOrNull { it.day <= day }?.cents ?: 0 }, false)
        }, range, today)
    }

    private fun window(points: List<EvolutionPoint>, range: EvolutionRange, today: LocalDate): List<EvolutionPoint> {
        val start = range.start(today)
        val inside = points.filter { start == null || it.date >= start }
        // The balance only changes at a point, so the one in force at the start opens the period.
        val opening = start?.let { points.lastOrNull { point -> point.date < it } }?.let { it.copy(date = start) }
        val list = listOfNotNull(opening) + inside
        return if (list.isEmpty() || list.last().date >= today) list else list + list.last().copy(date = today)
    }
}

/** Why a cofrinho is suggested for a statement row. */
enum class SuggestionReason { NAME, BALANCE }

data class PotSuggestion(val transactionId: String, val potKey: String, val reason: SuggestionReason)

/** What the movements and the balances of one cofrinho leave unexplained. */
data class PotGap(val day: LocalDate, val cents: Long, val yieldLike: Boolean)

/** Relates statement rows to cofrinhos. It only suggests: the user confirms, and an answer is never overwritten. */
object PotSuggestions {
    /** Highest daily gain taken for yield, as for listed investments: 0.1% a day. */
    private const val YIELD_DIVISOR = 1_000L

    data class Candidate(val key: String, val names: List<String>, val history: List<PotObservation>)

    /**
     * The one cofrinho each row can belong to. A row that fits several, or that competes with another row
     * for the same change of balance, gets none.
     */
    fun of(rows: List<PotMovement>, pots: List<Candidate>): Map<String, PotSuggestion> {
        val byBalance = rows.associateWith { row -> pots.filter { pot -> changes(pot.history).any { fits(row, it) } } }
        return rows.mapNotNull { row ->
            val text = " " + StatementReader.words(row.text) + " "
            val named = pots.filter { pot -> pot.names.map(StatementReader::words).any { it.length >= 4 && " $it " in text } }
            val fitting = byBalance.getValue(row)
            when {
                named.size == 1 -> PotSuggestion(row.transactionId, named.single().key, SuggestionReason.NAME)
                named.isEmpty() && fitting.size == 1 -> {
                    val pot = fitting.single()
                    val change = changes(pot.history).filter { fits(row, it) }
                    val rival = rows.any { other -> other !== row && change.any { fits(other, it) } }
                    if (rival || change.size != 1) null else PotSuggestion(row.transactionId, pot.key, SuggestionReason.BALANCE)
                }
                else -> null
            }
        }.associateBy { it.transactionId }
    }

    /**
     * Balance changes that the cofrinho's confirmed rows do not explain. A small gain with no doubtful
     * row around ([open]) looks like yield; it is an estimate and is never booked.
     */
    fun gaps(history: List<PotObservation>, own: List<PotMovement>, open: List<PotMovement>): List<PotGap> = changes(history).mapNotNull { change ->
        val rest = change.cents + own.filter { it.date > change.from && it.date <= change.to }.sumOf { it.amountCents }
        if (rest == 0L) null else PotGap(change.to, rest, rest in 1..change.yieldLimit && open.none { it.date > change.from.minusDays(1) && it.date <= change.to.plusDays(1) })
    }

    private class Change(val from: LocalDate, val to: LocalDate, val cents: Long, val yieldLimit: Long)

    private fun changes(history: List<PotObservation>): List<Change> = history.zipWithNext { a, b ->
        val days = ChronoUnit.DAYS.between(a.day, b.day).coerceAtLeast(1)
        Change(a.day, b.day, b.cents - a.cents, maxOf(1, a.cents * minOf(days, 10) / YIELD_DIVISOR))
    }

    /** The same value within the period, give or take a day, allowing for the yield of those days. */
    private fun fits(row: PotMovement, change: Change): Boolean =
        row.date >= change.from.minusDays(1) && row.date <= change.to.plusDays(1) && change.cents + row.amountCents in 0..change.yieldLimit
}
