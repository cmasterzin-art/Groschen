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
    /** The greeting strip and card; offered to everyone. */
    GREETING("Greeting", R.string.home_greeting),
    FAVORITE_CATEGORIES("Favorite Categories", R.string.home_favorite_categories),
    FAVORITE_ACCOUNTS("Favorite Accounts", R.string.home_favorite_accounts),
    UPCOMING("Upcoming", R.string.home_upcoming),
    THIS_MONTH("This Month", R.string.home_this_month),
    TOP_SPENDING("Top Spending", R.string.home_top_spending),
    SPENDING_PACE("Spending Pace", R.string.home_spending_pace),
    REPORTS("Reports", R.string.home_reports),
    RECENT_ACTIVITY("Recent Activity", R.string.home_recent_activity),

    // Groschen's tracking-mode sections. Declared after Actua's so an envelope budget keeps Actua's order.
    DAILY_FORECAST("What can I spend today?", R.string.forecast_section),
    ACTION_CENTER("Action center", R.string.g090_actions_title),
    OVERALL_BALANCE("Overall balance", R.string.home_overall_balance),
    MONTH_INCOME_EXPENSES("Month's income and expenses", R.string.home_month_income_expenses),
    ACCOUNTS("Accounts", R.string.home_accounts),
    CARDS("Cards", R.string.home_cards),
    SPENDING_LIMITS("Spending limits", R.string.home_spending_limits),

    // From the linked banks. They draw nothing without cofrinhos or contracts.
    NET_WORTH("Net worth", R.string.home_net_worth),
    MY_COFRINHOS("My pots", R.string.home_my_pots),
    COMMITMENTS("Upcoming commitments", R.string.home_dues),
    ;

    companion object {
        /** Groschen's own sections, in their default order: the whole default Home of a tracking budget. */
        val GROSCHEN: List<HomeSection> = listOf(DAILY_FORECAST, ACTION_CENTER, OVERALL_BALANCE, MONTH_INCOME_EXPENSES, ACCOUNTS, MY_COFRINHOS, CARDS, COMMITMENTS, SPENDING_LIMITS, NET_WORTH)
    }
}

/** Device-only Home presentation. It never changes the budget type or disables any destination. */
enum class HomeDisplayMode {
    COMPLETE, ESSENTIAL;

    companion object {
        /** Existing installations (and unknown future preference values) keep their customized Home. */
        fun fromStoredName(value: String?): HomeDisplayMode = entries.firstOrNull { it.name == value } ?: COMPLETE
    }
}

/**
 * A user's customized Home layout: section order plus the optional sections they hid. This is
 * device-local UI preference, not budget financial data, so it never touches the Actual schema.
 */
data class HomeLayout(val order: List<HomeSection>, val hidden: Set<HomeSection>) {
    /** Sections to render, in display order, with hidden ones already filtered out. */
    val visibleSections: List<HomeSection> get() = order.filterNot { it in hidden }

    /** Essential is a read-only projection: switching back reveals the original order and visibility. */
    fun sectionsFor(mode: HomeDisplayMode, tracking: Boolean): List<HomeSection> =
        when (mode) {
            HomeDisplayMode.COMPLETE -> visibleSections
            HomeDisplayMode.ESSENTIAL ->
                if (tracking) essentialTrackingSections else essentialEnvelopeSections
        }

    companion object {
        private val essentialTrackingSections = listOf(
            HomeSection.ACTION_CENTER, HomeSection.OVERALL_BALANCE, HomeSection.DAILY_FORECAST,
        )
        // In envelope budgets the amount to assign stays pinned, just as in the full dashboard.
        private val essentialEnvelopeSections = listOf(HomeSection.READY_TO_BUDGET) + essentialTrackingSections

        /**
         * The layout before the user customizes it. An envelope budget gets Actua's sections in Actua's order,
         * with Groschen's sections at the end and hidden. A tracking budget gets Groschen's sections first and
         * every other section after them, hidden (Ready to Budget included, as tracking has nothing to assign).
         */
        fun default(tracking: Boolean): HomeLayout =
            if (tracking) {
                val rest = HomeSection.entries.filterNot { it in HomeSection.GROSCHEN }
                HomeLayout(HomeSection.GROSCHEN + rest, rest.toSet())
            } else {
                HomeLayout(HomeSection.entries.toList(), HomeSection.GROSCHEN.toSet())
            }
    }
}

/**
 * Pure reordering/visibility logic for [HomeLayout], mirroring [com.azimulkabir.actua.data.budget.CategoryReorderPlanner]:
 * no I/O here, so drag gestures can mutate an in-memory copy on every step and persist only once, on drop.
 *
 * In an envelope budget Ready to Budget is pinned first and cannot be hidden: hiding Home's primary
 * purpose would undermine the screen. A tracking budget has nothing to assign, so there it is neither
 * pinned nor offered, and always hidden. Every function takes the budget's mode as `tracking`.
 */
object HomeLayoutPlanner {
    private val READY = HomeSection.READY_TO_BUDGET

    private fun pinned(tracking: Boolean): HomeSection? = if (tracking) null else READY

    /**
     * Repairs a layout against the current [HomeSection] entries: unknown/removed sections are
     * dropped and newly introduced sections are appended in their declared (default) order rather than
     * corrupting the user's saved arrangement. In an envelope budget Ready to Budget is always first and
     * never hidden; in a tracking budget it keeps its place and is always hidden.
     */
    fun sanitize(layout: HomeLayout, tracking: Boolean): HomeLayout {
        val known = HomeSection.entries
        val existing = layout.order.filter { it in known }.distinct()
        val missing = known.filterNot { it in existing }
        // A layout saved before the greeting existed gets it at the top, not appended at the bottom.
        val newGreeting = missing.filter { it == HomeSection.GREETING }
        val arranged = newGreeting + existing + (missing - newGreeting.toSet())
        return if (tracking) {
            HomeLayout(arranged, layout.hidden + READY)
        } else {
            HomeLayout(listOf(READY) + arranged.filterNot { it == READY }, layout.hidden - READY)
        }
    }

    /** The sections the user can show, hide and move: all of them, less Ready to Budget in a tracking budget. */
    fun offered(tracking: Boolean): Set<HomeSection> =
        if (tracking) HomeSection.entries.toSet() - READY else HomeSection.entries.toSet()

    /** [layout] without the sections that aren't [offered], for screens that list only what the user can change. */
    fun restrict(layout: HomeLayout, tracking: Boolean): HomeLayout {
        val offered = offered(tracking)
        return HomeLayout(layout.order.filter { it in offered }, layout.hidden.filter { it in offered }.toSet())
    }

    /**
     * Folds a layout edited through [restrict] back into [previous]: sections that weren't offered keep
     * their place and visibility, so Ready to Budget is where the user left it if the budget goes back to envelopes.
     */
    fun restore(previous: HomeLayout, edited: HomeLayout, tracking: Boolean): HomeLayout {
        val offered = offered(tracking)
        val order = edited.order.filter { it in offered }.toMutableList()
        previous.order.forEachIndexed { index, section ->
            if (section !in offered) order.add(index.coerceAtMost(order.size), section)
        }
        val hidden = edited.hidden.filter { it in offered }.toSet() + previous.hidden.filter { it !in offered }
        return sanitize(HomeLayout(order, hidden), tracking)
    }

    /** Moves [sectionId] to just before [targetId] (end of the reorderable sections when null). */
    fun moveSection(order: List<HomeSection>, sectionId: HomeSection, targetId: HomeSection?, tracking: Boolean): List<HomeSection>? {
        val pinned = pinned(tracking)
        if (pinned != null && (sectionId == pinned || targetId == pinned)) return null
        if (sectionId == targetId) return null
        if (sectionId !in order) return null
        val rest = order.filterNot { it == sectionId }
        val insertAt = targetId?.let { id -> rest.indexOf(id) }?.takeIf { it >= 0 } ?: rest.size
        return rest.toMutableList().apply { add(insertAt, sectionId) }
    }

    /** Moves [sectionId] one place up its reorderable order (a pinned Ready to Budget excluded). */
    fun moveSectionUp(order: List<HomeSection>, sectionId: HomeSection, tracking: Boolean): List<HomeSection>? {
        val pinned = pinned(tracking)
        val reorderable = order.filterNot { it == pinned }
        val index = reorderable.indexOf(sectionId)
        if (index <= 0) return null
        return moveSection(order, sectionId, reorderable[index - 1], tracking)
    }

    /** Moves [sectionId] one place down its reorderable order (a pinned Ready to Budget excluded). */
    fun moveSectionDown(order: List<HomeSection>, sectionId: HomeSection, tracking: Boolean): List<HomeSection>? {
        val pinned = pinned(tracking)
        val reorderable = order.filterNot { it == pinned }
        val index = reorderable.indexOf(sectionId)
        if (index < 0 || index >= reorderable.size - 1) return null
        return moveSection(order, sectionId, reorderable.getOrNull(index + 2), tracking)
    }

    /** Whether [sectionId] sits at a different index in [current] than in [original]. */
    fun hasMoved(original: List<HomeSection>, current: List<HomeSection>, sectionId: HomeSection): Boolean =
        original.indexOf(sectionId) != current.indexOf(sectionId)

    /** Hides or shows [sectionId]. Ready to Budget never changes: pinned visible in envelopes, always hidden in tracking. */
    fun setHidden(layout: HomeLayout, sectionId: HomeSection, hidden: Boolean, tracking: Boolean): HomeLayout {
        if (sectionId == READY) return layout
        val updated = layout.hidden.toMutableSet().apply { if (hidden) add(sectionId) else remove(sectionId) }
        return layout.copy(hidden = updated)
    }
}

/**
 * JSON encoding for [HomeLayout], stored as a single SharedPreferences string. [SCHEMA_VERSION] is
 * carried in the payload so a future schema change can migrate explicitly instead of guessing from
 * shape; today every payload is read through [HomeLayoutPlanner.sanitize], which already handles the
 * one migration this feature needs (section definitions changing) without a version bump. The layout is
 * stored as the user arranged it; the budget's mode is applied when it is read, so switching a budget
 * between envelopes and tracking never rewrites the saved arrangement.
 */
object HomeLayoutCodec {
    private const val SCHEMA_VERSION = 1

    fun encode(layout: HomeLayout): String =
        JSONObject()
            .put("version", SCHEMA_VERSION)
            .put("order", JSONArray(layout.order.distinct().map { it.name }))
            .put("hidden", JSONArray(layout.hidden.map { it.name }))
            .toString()

    /** The saved layout for a budget in [tracking] mode; that mode's default when nothing (readable) is saved. */
    fun decode(raw: String?, tracking: Boolean): HomeLayout {
        if (raw == null) return HomeLayout.default(tracking)
        val decoded = runCatching {
            val json = JSONObject(raw)
            val order = json.getJSONArray("order").toSectionList()
            val hidden = json.optJSONArray("hidden")?.toSectionList()?.toSet() ?: emptySet()
            withActionCenter(withDailyForecast(HomeLayout(order, hidden), tracking), tracking)
        }.getOrNull() ?: return HomeLayout.default(tracking)
        return HomeLayoutPlanner.sanitize(decoded, tracking)
    }

    /**
     * A layout saved before the daily forecast existed: a tracking budget gets it above Groschen's other sections,
     * an envelope budget gets it hidden, to be turned on in Customize Home.
     */
    private fun withDailyForecast(layout: HomeLayout, tracking: Boolean): HomeLayout {
        val section = HomeSection.DAILY_FORECAST
        if (section in layout.order) return layout
        val index = layout.order.indexOfFirst { it in HomeSection.GROSCHEN }.takeIf { it >= 0 } ?: layout.order.size
        return HomeLayout(layout.order.toMutableList().apply { add(index, section) }, if (tracking) layout.hidden else layout.hidden + section)
    }

    /** Insert just the new block. Respect both custom ordering and the choice to hide the daily forecast.
     * Envelopes keep their dashboard unchanged unless the user enables this block explicitly. */
    private fun withActionCenter(layout: HomeLayout, tracking: Boolean): HomeLayout {
        val section = HomeSection.ACTION_CENTER
        if (section in layout.order) return layout
        val at = layout.order.indexOf(HomeSection.DAILY_FORECAST).let { if (it >= 0) it + 1 else layout.order.size }
        val hidden = if (tracking && HomeSection.DAILY_FORECAST !in layout.hidden) layout.hidden else layout.hidden + section
        return HomeLayout(layout.order.toMutableList().apply { add(at, section) }, hidden)
    }

    private fun JSONArray.toSectionList(): List<HomeSection> =
        (0 until length()).mapNotNull { index -> runCatching { HomeSection.valueOf(getString(index)) }.getOrNull() }
}
