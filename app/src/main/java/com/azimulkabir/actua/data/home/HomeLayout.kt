package com.azimulkabir.actua.data.home

import androidx.annotation.StringRes
import com.azimulkabir.actua.R
import org.json.JSONArray
import org.json.JSONObject

/**
 * Stable section keys and the agreed V1 display order for the Home dashboard. [title] keeps the
 * English default for callers that have not localized yet; composables resolve [titleRes].
 */
enum class HomeSection(val title: String, @StringRes val titleRes: Int) {
    READY_TO_BUDGET("Ready to Budget", R.string.home_ready_to_budget),
    /** The supporter greeting; offered to supporters on the Play build only (see [HomeLayoutPlanner.offered]). */
    GREETING("Greeting", R.string.home_greeting),
    FAVORITE_CATEGORIES("Favorite Categories", R.string.home_favorite_categories),
    FAVORITE_ACCOUNTS("Favorite Accounts", R.string.home_favorite_accounts),
    UPCOMING("Upcoming", R.string.home_upcoming),
    THIS_MONTH("This Month", R.string.home_this_month),
    TOP_SPENDING("Top Spending", R.string.home_top_spending),
    SPENDING_PACE("Spending Pace", R.string.home_spending_pace),
    REPORTS("Reports", R.string.home_reports),
    RECENT_ACTIVITY("Recent Activity", R.string.home_recent_activity),
}

/**
 * A user's customized Home layout: section order plus the optional sections they hid. This is
 * device-local UI preference, not budget financial data, so it never touches the Actual schema.
 */
data class HomeLayout(val order: List<HomeSection>, val hidden: Set<HomeSection>) {
    /** Sections to render, in display order, with hidden ones already filtered out. */
    val visibleSections: List<HomeSection> get() = order.filterNot { it in hidden }

    companion object {
        fun default(): HomeLayout = HomeLayout(HomeSection.entries.toList(), emptySet())
    }
}

/**
 * Pure reordering/visibility logic for [HomeLayout], mirroring [com.azimulkabir.actua.data.budget.CategoryReorderPlanner]:
 * no I/O here, so drag gestures can mutate an in-memory copy on every step and persist only once, on drop.
 *
 * Ready to Budget is pinned first and cannot be hidden: hiding Home's primary purpose would undermine
 * the screen, so it is treated as fixed/required rather than an optional section like the rest.
 */
object HomeLayoutPlanner {
    private val PINNED = HomeSection.READY_TO_BUDGET

    /**
     * Repairs a layout against the current [HomeSection] entries: unknown/removed sections are
     * dropped, newly introduced sections are appended in their declared (default) order rather than
     * corrupting the user's saved arrangement, and [PINNED] is always first and never hidden.
     */
    fun sanitize(layout: HomeLayout): HomeLayout {
        val known = HomeSection.entries
        val existing = layout.order.filter { it in known }.distinct()
        val missing = known.filterNot { it in existing }
        // A layout saved before the greeting existed gets it at the top, not appended at the bottom.
        val newGreeting = missing.filter { it == HomeSection.GREETING }
        val reorderable = (newGreeting + existing + (missing - newGreeting.toSet())).filterNot { it == PINNED }
        val order = listOf(PINNED) + reorderable
        val hidden = layout.hidden.filterNot { it == PINNED }.toSet()
        return HomeLayout(order, hidden)
    }

    /** The sections that exist for this user: everything, minus the supporter-only ones for a non-supporter. */
    fun offered(supporter: Boolean): Set<HomeSection> =
        if (supporter) HomeSection.entries.toSet() else HomeSection.entries.toSet() - HomeSection.GREETING

    /** [layout] without the sections that aren't [offered], for screens that list only what the user has. */
    fun restrict(layout: HomeLayout, offered: Set<HomeSection>): HomeLayout =
        HomeLayout(layout.order.filter { it in offered }, layout.hidden.filter { it in offered }.toSet())

    /**
     * Folds a layout edited through [restrict] back into [previous]: sections that weren't offered keep
     * their place and visibility, so a lapsed supporter who returns finds the greeting where they left it.
     */
    fun restore(previous: HomeLayout, edited: HomeLayout, offered: Set<HomeSection>): HomeLayout {
        val order = edited.order.filter { it in offered }.toMutableList()
        previous.order.forEachIndexed { index, section ->
            if (section !in offered) order.add(index.coerceAtMost(order.size), section)
        }
        val hidden = edited.hidden.filter { it in offered }.toSet() + previous.hidden.filter { it !in offered }
        return sanitize(HomeLayout(order, hidden))
    }

    /** Moves [sectionId] to just before [targetId] (end of the reorderable sections when null). */
    fun moveSection(order: List<HomeSection>, sectionId: HomeSection, targetId: HomeSection?): List<HomeSection>? {
        if (sectionId == PINNED || targetId == PINNED) return null
        if (sectionId == targetId) return null
        if (sectionId !in order) return null
        val rest = order.filterNot { it == sectionId }
        val insertAt = targetId?.let { id -> rest.indexOf(id) }?.takeIf { it >= 0 } ?: rest.size
        return rest.toMutableList().apply { add(insertAt, sectionId) }
    }

    /** Moves [sectionId] one place up its reorderable order (Ready to Budget excluded). */
    fun moveSectionUp(order: List<HomeSection>, sectionId: HomeSection): List<HomeSection>? {
        val reorderable = order.filterNot { it == PINNED }
        val index = reorderable.indexOf(sectionId)
        if (index <= 0) return null
        return moveSection(order, sectionId, reorderable[index - 1])
    }

    /** Moves [sectionId] one place down its reorderable order (Ready to Budget excluded). */
    fun moveSectionDown(order: List<HomeSection>, sectionId: HomeSection): List<HomeSection>? {
        val reorderable = order.filterNot { it == PINNED }
        val index = reorderable.indexOf(sectionId)
        if (index < 0 || index >= reorderable.size - 1) return null
        return moveSection(order, sectionId, reorderable.getOrNull(index + 2))
    }

    /** Whether [sectionId] sits at a different index in [current] than in [original]. */
    fun hasMoved(original: List<HomeSection>, current: List<HomeSection>, sectionId: HomeSection): Boolean =
        original.indexOf(sectionId) != current.indexOf(sectionId)

    fun setHidden(layout: HomeLayout, sectionId: HomeSection, hidden: Boolean): HomeLayout {
        if (sectionId == PINNED) return layout
        val updated = layout.hidden.toMutableSet().apply { if (hidden) add(sectionId) else remove(sectionId) }
        return layout.copy(hidden = updated)
    }
}

/**
 * JSON encoding for [HomeLayout], stored as a single SharedPreferences string. [SCHEMA_VERSION] is
 * carried in the payload so a future schema change can migrate explicitly instead of guessing from
 * shape; today every payload is read through [HomeLayoutPlanner.sanitize], which already handles the
 * one migration this feature needs (section definitions changing) without a version bump.
 */
object HomeLayoutCodec {
    private const val SCHEMA_VERSION = 1

    fun encode(layout: HomeLayout): String {
        val sanitized = HomeLayoutPlanner.sanitize(layout)
        return JSONObject()
            .put("version", SCHEMA_VERSION)
            .put("order", JSONArray(sanitized.order.map { it.name }))
            .put("hidden", JSONArray(sanitized.hidden.map { it.name }))
            .toString()
    }

    fun decode(raw: String?): HomeLayout {
        if (raw == null) return HomeLayout.default()
        val decoded = runCatching {
            val json = JSONObject(raw)
            val order = json.getJSONArray("order").toSectionList()
            val hidden = json.optJSONArray("hidden")?.toSectionList()?.toSet() ?: emptySet()
            HomeLayout(order, hidden)
        }.getOrDefault(HomeLayout.default())
        return HomeLayoutPlanner.sanitize(decoded)
    }

    private fun JSONArray.toSectionList(): List<HomeSection> =
        (0 until length()).mapNotNull { index -> runCatching { HomeSection.valueOf(getString(index)) }.getOrNull() }
}
