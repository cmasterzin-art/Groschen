package com.azimulkabir.actua.data.budget

import com.azimulkabir.actua.data.budget.model.ActualCategory
import java.text.Collator
import java.util.Locale

/**
 * Port of Actual's `categories-sort` (`sortCategories` in loot-core `server/budget/sort-categories.ts`).
 *
 * Upstream sorts one group's categories by name (`localeCompare`, ascending or descending), then walks
 * the sorted list from last to first calling `db.moveCategory(id, group, next)` (the last row goes to
 * the end). This replays that same sequence in memory with [SortOrder.shove], so the final `sort_order`
 * values match a sequence of single moves, and returns only the rows whose value changed so they can be
 * written as one batch.
 */
object CategorySort {
    /** Name comparison used by the sort: the platform [Collator] for [locale], like JavaScript's `localeCompare`. */
    fun comparator(locale: Locale = Locale.getDefault(), descending: Boolean = false): Comparator<ActualCategory> {
        val collator = Collator.getInstance(locale)
        return Comparator { a, b -> if (descending) collator.compare(b.name, a.name) else collator.compare(a.name, b.name) }
    }

    /** New `sort_order` per category id for the rows that change, in the order they are written. */
    fun plan(
        categories: List<ActualCategory>,
        descending: Boolean = false,
        locale: Locale = Locale.getDefault(),
    ): LinkedHashMap<String, Double> {
        val sorted = categories.sortedWith(comparator(locale, descending)) // stable, like Array.prototype.sort
        val current = LinkedHashMap<String, Double>()
        categories.forEach { current[it.id] = it.sortOrder }
        val changed = LinkedHashMap<String, Double>()
        for (i in sorted.indices.reversed()) {
            val id = sorted[i].id
            val before = if (i == sorted.lastIndex) null else sorted[i + 1].id
            val positions = current.entries.filter { it.key != id }
                .sortedWith(compareBy({ it.value }, { it.key }))
                .map { SortOrder.Position(it.key, it.value) }
            val placement = SortOrder.shove(positions, before)
            placement.moved.forEach { current[it.id] = it.sortOrder; changed[it.id] = it.sortOrder }
            current[id] = placement.sortOrder
            changed[id] = placement.sortOrder
        }
        return LinkedHashMap(changed.filter { (id, order) -> categories.first { it.id == id }.sortOrder != order })
    }
}
