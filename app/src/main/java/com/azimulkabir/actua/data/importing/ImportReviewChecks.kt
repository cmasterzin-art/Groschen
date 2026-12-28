package com.azimulkabir.actua.data.importing

/**
 * Mark later occurrences only within the same destination. Distinct bank IDs are stronger
 * evidence than matching date, amount and payee (e.g. two coffees on the same day).
 * For captures without an assigned account, callers use the source/account hint as the scope.
 */
internal fun repeatedReviewIndexes(rows: List<Pair<ImportCandidate?, String?>>): Set<Int> {
    val seen = mutableSetOf<Pair<String?, String>>()
    return buildSet {
        rows.forEachIndexed { index, (candidate, destination) ->
            if (candidate != null) {
                val key = candidate.financialId?.takeIf(String::isNotBlank)?.let { "id:$it" }
                    ?: ImportDuplicateDetector.key(candidate.date, candidate.amountCents, candidate.payee)
                if (!seen.add(destination to key)) add(index)
            }
        }
    }
}

/** A failed or truncated match preview is not evidence that the statement contains only new rows. */
internal fun checkedReviewMatches(
    rows: List<Triple<Int, ImportCandidate, String?>>,
    find: (String, List<ImportCandidate>) -> List<ImportMatch?>,
): Map<Int, ImportMatch> = buildMap {
    rows.filter { it.third != null }.groupBy { requireNotNull(it.third) }.forEach { (account, entries) ->
        val results = find(account, entries.map { it.second })
        check(results.size == entries.size) { "Incomplete import preview" }
        entries.forEachIndexed { i, row -> results[i]?.let { put(row.first, it) } }
    }
}

/** Main-thread gate around one reviewed batch. A double tap or stale callback cannot submit it twice. */
internal class ReviewSubmission {
    private var active: Any? = null

    fun submit(
        busy: (Boolean) -> Unit,
        completed: (Boolean) -> Unit,
        write: ((Boolean) -> Unit) -> Unit,
    ) {
        if (active != null) return
        val token = Any()
        active = token
        busy(true)
        fun finish(ok: Boolean) {
            if (active !== token) return
            active = null
            busy(false)
            completed(ok)
        }
        try {
            write(::finish)
        } catch (e: java.util.concurrent.CancellationException) {
            finish(false)
            throw e
        } catch (_: Exception) {
            finish(false)
        }
    }
}
