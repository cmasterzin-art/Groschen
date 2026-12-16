package com.azimulkabir.actua.data.budget

import com.azimulkabir.actua.data.budget.model.ActualAccount
import java.text.Collator
import java.util.Locale

/**
 * Quick sorts for one section or group of accounts on the Reorder accounts screen (#1969).
 *
 * The sorted accounts take over the places the same accounts held in the full account order, so accounts
 * outside the sorted set keep their positions. The new order is replayed as a sequence of single
 * `moveAccount` placements with [SortOrder.shove], like [CategorySort], and only the rows whose `sort_order`
 * changes are returned, so the whole sort can be written as one batch.
 */
object AccountSort {
    enum class Key { NAME, BALANCE }

    /** [accounts] in the order a quick sort by [key] gives: names A to Z, or balances highest first. */
    fun sorted(accounts: List<ActualAccount>, key: Key, locale: Locale = Locale.getDefault()): List<ActualAccount> {
        val collator = Collator.getInstance(locale)
        val byName = Comparator<ActualAccount> { a, b -> collator.compare(a.name, b.name) }
        return when (key) {
            Key.NAME -> accounts.sortedWith(byName)
            Key.BALANCE -> accounts.sortedWith(compareByDescending<ActualAccount> { it.balanceCents }.then(byName))
        }
    }

    /**
     * New `sort_order` per account id for the rows that change when the accounts in [orderedIds] are put
     * in that order. [all] is every account; ids missing from it are ignored.
     */
    fun plan(all: List<ActualAccount>, orderedIds: List<String>): LinkedHashMap<String, Double> {
        val current = LinkedHashMap<String, Double>()
        all.sortedWith(compareBy({ it.sortOrder }, { it.id })).forEach { current[it.id] = it.sortOrder }
        val subset = orderedIds.distinct().filter { it in current }
        if (subset.size < 2) return LinkedHashMap()
        val members = subset.toSet()
        // The target full order: the sorted accounts fill the slots the same accounts hold now.
        val sortedQueue = ArrayDeque(subset)
        val target = current.keys.map { id -> if (id in members) sortedQueue.removeFirst() else id }
        val changed = LinkedHashMap<String, Double>()
        // From last to first, each account goes before whatever follows it in the target order. Everything
        // after it is already in its final relative place, so one placement per account is enough.
        for (index in target.indices.reversed()) {
            val id = target[index]
            if (id !in members) continue
            val before = target.getOrNull(index + 1)
            val ordered = current.entries.sortedWith(compareBy({ it.value }, { it.key })).map { it.key }
            // Already directly before its successor (or already last): nothing to write for this account.
            if (ordered.getOrNull(ordered.indexOf(id) + 1) == before) continue
            val positions = current.entries.filter { it.key != id }
                .sortedWith(compareBy({ it.value }, { it.key }))
                .map { SortOrder.Position(it.key, it.value) }
            val placement = SortOrder.shove(positions, before)
            placement.moved.forEach { current[it.id] = it.sortOrder; changed[it.id] = it.sortOrder }
            current[id] = placement.sortOrder
            changed[id] = placement.sortOrder
        }
        val original = all.associate { it.id to it.sortOrder }
        return LinkedHashMap(changed.filter { (id, order) -> original[id] != order })
    }
}
