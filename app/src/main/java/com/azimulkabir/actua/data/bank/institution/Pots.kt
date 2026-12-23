package com.azimulkabir.actua.data.bank.institution

import com.azimulkabir.actua.data.bank.BankCategorySuggestions.normalize
import com.azimulkabir.actua.data.bank.CofrinhoStatement
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** Where a cofrinho's balance comes from, most reliable first. */
enum class PotSource {
    /** An investment the bank lists, linked as an account with its own movements. */
    INVESTMENT,

    /** A reserved balance the bank names, without movements. */
    RESERVED,

    /** A cofrinho kept only in Groschen, fed by statement rows. */
    LOCAL,
}

/**
 * What the user set for a cofrinho: name, look, goal and, for a [PotSource.LOCAL] one, its opening
 * balance and the descriptions that belong to it. Stored as the synced preference
 * [PREFERENCE_PREFIX]`<key>`, which Actual ignores, so it follows the budget's backups and sync.
 */
data class PotSettings(
    /** `investment:<account id>`, `reserved:<account id>:<bank id>` or `local:<uuid>`. */
    val key: String,
    val name: String? = null,
    /** An icon name from [ICONS]. */
    val icon: String? = null,
    /** An index into the theme's cofrinho colors. */
    val color: Int = 0,
    val goalCents: Long? = null,
    /** Local cofrinhos only: the checking account whose statement feeds it, and what it held before. */
    val accountId: String? = null,
    val openingCents: Long = 0,
    /** Normalized descriptions the user said belong here. */
    val remembered: List<String> = emptyList(),
) {
    val isLocal: Boolean get() = key.startsWith(LOCAL_PREFIX)

    fun toJson(): String = JSONObject().putOpt("name", name).putOpt("icon", icon).put("color", color).putOpt("goal", goalCents)
        .putOpt("account", accountId).put("opening", openingCents).put("remembered", JSONArray(remembered)).toString()

    companion object {
        const val PREFERENCE_PREFIX = "groschen-cofrinho-pot-"
        const val LOCAL_PREFIX = "local:"
        val ICONS = listOf("savings", "travel", "home", "car", "health", "school", "gift", "emergency")
        const val COLORS = 6

        fun parse(key: String, value: String?): PotSettings? {
            val json = value?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return null
            fun text(name: String) = if (json.has(name) && !json.isNull(name)) json.optString(name).takeIf(String::isNotBlank) else null
            return PotSettings(
                key = key, name = text("name"), icon = text("icon")?.takeIf { it in ICONS }, color = json.optInt("color").coerceIn(0, COLORS - 1),
                goalCents = json.optLong("goal").takeIf { it > 0 }, accountId = text("account"), openingCents = json.optLong("opening"),
                remembered = json.optJSONArray("remembered")?.let { a -> (0 until a.length()).map(a::optString).filter(String::isNotBlank) }.orEmpty(),
            )
        }
    }
}

/**
 * Which statement rows of one account are cofrinho movements. Synced preference
 * [PREFERENCE_PREFIX]`<account id>`; without it the account follows the budget-wide words.
 */
data class PotRules(val include: List<String>, val exclude: List<String> = emptyList()) {
    /** An excluded word always wins over an included one. */
    fun matches(texts: List<String?>): Boolean = !CofrinhoStatement.matches(texts, exclude) && CofrinhoStatement.matches(texts, include)

    fun toJson(): String = JSONObject().put("include", JSONArray(clean(include))).put("exclude", JSONArray(clean(exclude))).toString()

    companion object {
        const val PREFERENCE_PREFIX = "groschen-cofrinho-rules-"

        fun parse(value: String?): PotRules? {
            val json = value?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return null
            fun list(name: String) = json.optJSONArray(name)?.let { a -> (0 until a.length()).map(a::optString) }.orEmpty()
            return PotRules(clean(list("include")), clean(list("exclude")))
        }

        private fun clean(words: List<String>) = words.map(String::trim).filter(String::isNotEmpty).distinctBy(::normalize)
    }
}

/** A statement row that may belong to a cofrinho. Money going out of checking is negative here. */
data class PotMovement(val transactionId: String, val accountId: String, val date: LocalDate, val amountCents: Long, val text: String)

/** The user's answer for one row, stored as the synced preference [PREFERENCE_PREFIX]`<transaction id>`. */
object PotAssignments {
    const val PREFERENCE_PREFIX = "groschen-cofrinho-row-"

    /** "This row is not a cofrinho movement." */
    const val NOT_A_POT = "none"

    /** The text remembered for a row, so the next equal description follows the same answer. */
    fun rememberedText(text: String): String = StatementReader.words(text)

    /**
     * Row id → key of the local cofrinho it feeds. The user's own answer wins, then a remembered
     * description, then the only local cofrinho of the account. With several and no answer, the row
     * stays unassigned rather than guessed.
     */
    fun resolve(movements: List<PotMovement>, pots: List<PotSettings>, answers: Map<String, String>): Map<String, String> {
        val local = pots.filter { it.isLocal }
        val keys = local.mapTo(HashSet()) { it.key }
        return movements.mapNotNull { row ->
            val answer = answers[row.transactionId]
            if (answer != null) return@mapNotNull if (answer in keys) row.transactionId to answer else null
            val here = local.filter { it.accountId == row.accountId }
            val text = rememberedText(row.text)
            val pot = here.filter { text in it.remembered }.singleOrNull() ?: here.singleOrNull()
            pot?.let { row.transactionId to it.key }
        }.toMap()
    }
}

/** One cofrinho ready to show. */
data class PotView(
    val key: String,
    val source: PotSource,
    val name: String,
    val balanceCents: Long,
    val settings: PotSettings,
    /** The account behind it: the investment account, or the checking account. */
    val accountId: String?,
    val rate: PotRate? = null,
    val depositedCents: Long = 0,
    val withdrawnCents: Long = 0,
    val yield: YieldAmount = YieldAmount(),
    /** When the figure is from, in epoch milliseconds; null when unknown. */
    val updatedAt: Long? = null,
    val movements: List<PotMovement> = emptyList(),
    val yields: List<YieldRow> = emptyList(),
) {
    /** Balance at the end of each month, from today's figure and the movements Groschen knows. */
    fun monthlyBalances(today: LocalDate): List<Pair<java.time.YearMonth, Long>> =
        Pots.monthlyBalances(balanceCents, movements.map { it.date to -it.amountCents } + yields.map { it.date to it.cents }, today)

    val goalCents: Long? get() = settings.goalCents
    val remainingCents: Long? get() = goalCents?.let { maxOf(0, it - balanceCents) }

    /** Whole percent of the goal, rounded down, from 0 to 100. */
    val goalPercent: Int? get() = goalCents?.let { goal -> (maxOf(0, balanceCents) * 100 / goal).coerceIn(0, 100).toInt() }
}

object Pots {
    /** [opening] plus what the rows moved in, minus what they took out. */
    fun localBalance(opening: Long, movements: List<PotMovement>): Long = opening - movements.sumOf { it.amountCents }

    /**
     * Reserved balances already shown as a linked investment: same name and same value. The bank may
     * list one cofrinho both ways, and counting both would double it.
     */
    fun withoutListed(reserved: List<ReservedPot>, listed: List<Pair<String, Long>>): List<ReservedPot> {
        val left = listed.map { (name, cents) -> normalize(name) to cents }.toMutableList()
        return reserved.filterNot { pot -> pot.name != null && left.remove(normalize(pot.name) to pot.cents) }
    }

    /** Balance at the end of each of the last [months] months, oldest first, walking back from today's. */
    fun monthlyBalances(balanceCents: Long, changes: List<Pair<LocalDate, Long>>, today: LocalDate, months: Int = 12): List<Pair<java.time.YearMonth, Long>> {
        val first = changes.minOfOrNull { java.time.YearMonth.from(it.first) } ?: return emptyList()
        val current = java.time.YearMonth.from(today)
        return generateSequence(maxOf(first, current.minusMonths(months - 1L))) { it.plusMonths(1) }.takeWhile { it <= current }
            .map { month -> month to balanceCents - changes.filter { java.time.YearMonth.from(it.first) > month }.sumOf { it.second } }.toList()
    }
}
