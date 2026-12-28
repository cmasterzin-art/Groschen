package com.azimulkabir.actua.data.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeLayoutTest {
    /** Groschen's tracking-mode sections, in their default order. */
    private val groschen = listOf(
        HomeSection.DAILY_FORECAST, HomeSection.ACTION_CENTER, HomeSection.OVERALL_BALANCE, HomeSection.MONTH_INCOME_EXPENSES, HomeSection.ACCOUNTS, HomeSection.MY_COFRINHOS,
        HomeSection.CARDS, HomeSection.COMMITMENTS, HomeSection.SPENDING_LIMITS, HomeSection.NET_WORTH,
    )

    /** Actua's sections, in Actua's order. */
    private val actua = HomeSection.entries.filterNot { it in groschen }

    /** Actua's section order from before the greeting existed. */
    private val withoutGreeting = actua.filterNot { it == HomeSection.GREETING }

    @Test fun default_layout_matches_the_agreed_v1_order_with_nothing_of_actua_hidden() {
        val default = HomeLayout.default(tracking = false)
        assertEquals(HomeSection.entries.toList(), default.order)
        assertEquals(groschen.toSet(), default.hidden)
        assertEquals(actua, default.visibleSections)
    }

    @Test fun envelopeDefaultUnchanged() {
        assertEquals(
            listOf(
                HomeSection.READY_TO_BUDGET, HomeSection.GREETING, HomeSection.FAVORITE_CATEGORIES,
                HomeSection.FAVORITE_ACCOUNTS, HomeSection.UPCOMING, HomeSection.THIS_MONTH, HomeSection.TOP_SPENDING,
                HomeSection.SPENDING_PACE, HomeSection.REPORTS, HomeSection.RECENT_ACTIVITY,
            ),
            HomeLayout.default(tracking = false).visibleSections,
        )
    }

    @Test fun trackingDefaultShowsFiveBlocksInOrder() {
        val default = HomeLayout.default(tracking = true)
        assertEquals(groschen, default.visibleSections)
        assertEquals(groschen, default.order.take(groschen.size))
        assertEquals(HomeSection.entries.toSet(), default.order.toSet())
        assertTrue(HomeSection.READY_TO_BUDGET in default.hidden)
    }

    @Test fun trackingKeepsSavedLayoutButHidesReadyToBudget() {
        val saved = HomeLayout(
            order = listOf(HomeSection.READY_TO_BUDGET, HomeSection.REPORTS, HomeSection.CARDS) +
                HomeSection.entries.filterNot { it == HomeSection.READY_TO_BUDGET || it == HomeSection.REPORTS || it == HomeSection.CARDS },
            hidden = setOf(HomeSection.UPCOMING, HomeSection.ACCOUNTS),
        )
        val decoded = HomeLayoutCodec.decode(HomeLayoutCodec.encode(saved), tracking = true)
        assertEquals(saved.order, decoded.order)
        assertEquals(saved.hidden + HomeSection.READY_TO_BUDGET, decoded.hidden)
        assertFalse(HomeSection.READY_TO_BUDGET in decoded.visibleSections)
    }

    @Test fun trackingCannotUnhideReadyToBudget() {
        val layout = HomeLayout.default(tracking = true)
        assertEquals(layout, HomeLayoutPlanner.setHidden(layout, HomeSection.READY_TO_BUDGET, false, tracking = true))
    }

    @Test fun trackingDoesNotOfferReadyToBudget() {
        assertFalse(HomeSection.READY_TO_BUDGET in HomeLayoutPlanner.offered(tracking = true))
        assertEquals(HomeSection.entries.toSet(), HomeLayoutPlanner.offered(tracking = false))
        assertEquals(HomeLayout.default(tracking = true), HomeLayoutCodec.decode(null, tracking = true))
    }

    @Test fun envelopePinsReadyToBudget() {
        val sanitized = HomeLayoutPlanner.sanitize(
            HomeLayout(listOf(HomeSection.REPORTS, HomeSection.READY_TO_BUDGET), hidden = setOf(HomeSection.READY_TO_BUDGET)),
            tracking = false,
        )
        assertEquals(HomeSection.READY_TO_BUDGET, sanitized.order.first())
        assertFalse(HomeSection.READY_TO_BUDGET in sanitized.hidden)
    }

    @Test fun move_section_reorders_and_leaves_ready_to_budget_untouched() {
        val moved = HomeLayoutPlanner.moveSection(
            withoutGreeting,
            HomeSection.RECENT_ACTIVITY,
            HomeSection.FAVORITE_CATEGORIES,
            tracking = false,
        )
        assertEquals(
            listOf(
                HomeSection.READY_TO_BUDGET,
                HomeSection.RECENT_ACTIVITY,
                HomeSection.FAVORITE_CATEGORIES,
                HomeSection.FAVORITE_ACCOUNTS,
                HomeSection.UPCOMING,
                HomeSection.THIS_MONTH,
                HomeSection.TOP_SPENDING,
                HomeSection.SPENDING_PACE,
                HomeSection.REPORTS,
            ),
            moved,
        )
    }

    @Test fun ready_to_budget_cannot_be_moved_or_targeted() {
        val order = HomeSection.entries.toList()
        assertNull(HomeLayoutPlanner.moveSection(order, HomeSection.READY_TO_BUDGET, HomeSection.REPORTS, tracking = false))
        assertNull(HomeLayoutPlanner.moveSection(order, HomeSection.REPORTS, HomeSection.READY_TO_BUDGET, tracking = false))
        assertNull(HomeLayoutPlanner.moveSectionUp(order, HomeSection.GREETING, tracking = false)) // already first reorderable
    }

    @Test fun move_up_and_down_step_one_position_at_a_time() {
        val order = withoutGreeting
        val down = HomeLayoutPlanner.moveSectionDown(order, HomeSection.FAVORITE_CATEGORIES, tracking = false)
        assertEquals(HomeSection.FAVORITE_ACCOUNTS, down?.get(1))
        assertEquals(HomeSection.FAVORITE_CATEGORIES, down?.get(2))

        val up = HomeLayoutPlanner.moveSectionUp(down!!, HomeSection.FAVORITE_CATEGORIES, tracking = false)
        assertEquals(order, up)
    }

    @Test fun move_down_from_the_last_position_is_a_no_op() {
        assertNull(HomeLayoutPlanner.moveSectionDown(HomeSection.entries.toList(), HomeSection.entries.last(), tracking = false))
    }

    @Test fun set_hidden_never_hides_ready_to_budget() {
        val layout = HomeLayout.default(tracking = false)
        val attempt = HomeLayoutPlanner.setHidden(layout, HomeSection.READY_TO_BUDGET, true, tracking = false)
        assertEquals(layout.hidden, attempt.hidden)

        val hiddenReports = HomeLayoutPlanner.setHidden(layout, HomeSection.REPORTS, true, tracking = false)
        assertTrue(HomeSection.REPORTS in hiddenReports.hidden)
        assertFalse(HomeSection.REPORTS in hiddenReports.visibleSections)
        assertTrue(HomeSection.READY_TO_BUDGET in hiddenReports.visibleSections)
    }

    @Test fun sanitize_appends_newly_introduced_sections_deterministically_without_disturbing_saved_order() {
        // Simulates an existing saved layout from before a new section shipped: it only knows about
        // a subset of today's HomeSection entries.
        val savedOrder = listOf(HomeSection.READY_TO_BUDGET, HomeSection.RECENT_ACTIVITY, HomeSection.FAVORITE_CATEGORIES)
        val sanitized = HomeLayoutPlanner.sanitize(HomeLayout(savedOrder, hidden = setOf(HomeSection.FAVORITE_CATEGORIES)), tracking = false)

        assertEquals(HomeSection.READY_TO_BUDGET, sanitized.order.first())
        assertEquals(savedOrder.drop(1), sanitized.order.drop(2).take(2))
        // Missing sections land at the end, in their declared (default) order.
        assertEquals(
            HomeSection.entries.filterNot { it in savedOrder || it == HomeSection.GREETING },
            sanitized.order.drop(savedOrder.size + 1),
        )
        assertEquals(HomeSection.entries.size, sanitized.order.size)
        assertEquals(HomeSection.entries.toSet(), sanitized.order.toSet())
        assertEquals(setOf(HomeSection.FAVORITE_CATEGORIES), sanitized.hidden)
    }

    @Test fun sanitize_drops_unknown_sections_and_never_hides_ready_to_budget() {
        val sanitized = HomeLayoutPlanner.sanitize(
            HomeLayout(listOf(HomeSection.REPORTS, HomeSection.READY_TO_BUDGET), hidden = setOf(HomeSection.READY_TO_BUDGET)),
            tracking = false,
        )
        assertEquals(HomeSection.READY_TO_BUDGET, sanitized.order.first())
        assertTrue(sanitized.hidden.isEmpty())
        assertEquals(HomeSection.entries.toSet(), sanitized.order.toSet())
    }

    @Test fun codec_round_trips_a_customized_layout() {
        val layout = HomeLayout(
            order = listOf(
                HomeSection.READY_TO_BUDGET,
                HomeSection.GREETING,
                HomeSection.RECENT_ACTIVITY,
                HomeSection.FAVORITE_CATEGORIES,
                HomeSection.FAVORITE_ACCOUNTS,
                HomeSection.UPCOMING,
                HomeSection.THIS_MONTH,
                HomeSection.TOP_SPENDING,
                HomeSection.SPENDING_PACE,
                HomeSection.REPORTS,
            ) + groschen,
            hidden = setOf(HomeSection.REPORTS),
        )
        val encoded = HomeLayoutCodec.encode(layout)
        assertEquals(layout, HomeLayoutCodec.decode(encoded, tracking = false))
    }

    @Test fun codec_falls_back_to_defaults_for_missing_or_corrupt_data() {
        assertEquals(HomeLayout.default(tracking = false), HomeLayoutCodec.decode(null, tracking = false))
        assertEquals(HomeLayout.default(tracking = false), HomeLayoutCodec.decode("not json", tracking = false))
        assertEquals(HomeLayout.default(tracking = true), HomeLayoutCodec.decode("not json", tracking = true))
    }

    @Test fun codec_migrates_a_layout_saved_before_a_section_was_renamed_or_removed() {
        val legacy = """{"version":1,"order":["READY_TO_BUDGET","SOME_RETIRED_SECTION","REPORTS"],"hidden":["SOME_RETIRED_SECTION"]}"""
        val decoded = HomeLayoutCodec.decode(legacy, tracking = false)
        assertEquals(HomeSection.entries.toSet(), decoded.order.toSet())
        assertTrue(decoded.hidden.none { it.name == "SOME_RETIRED_SECTION" })
        assertEquals(HomeSection.READY_TO_BUDGET, decoded.order.first())
    }

    @Test fun a_layout_saved_before_the_greeting_gets_it_at_the_top_of_the_reorderable_sections() {
        val saved = HomeLayoutCodec.encode(HomeLayout(withoutGreeting.reversed(), emptySet()))
            .replace("\"GREETING\",", "").replace(",\"GREETING\"", "")
        val decoded = HomeLayoutCodec.decode(saved, tracking = false)
        assertEquals(HomeSection.READY_TO_BUDGET, decoded.order[0])
        assertEquals(HomeSection.GREETING, decoded.order[1])
        // The rest keeps the user's saved arrangement.
        assertEquals(withoutGreeting.drop(1).reversed().filterNot { it == HomeSection.READY_TO_BUDGET }, decoded.order.drop(2).take(withoutGreeting.size - 1))
    }

    private val beforeTheForecast = HomeLayout(HomeSection.GROSCHEN - HomeSection.DAILY_FORECAST - HomeSection.ACTION_CENTER + actua, actua.toSet())

    @Test fun aTrackingLayoutSavedBeforeTheForecastShowsItAboveGroschensSections() {
        val saved = beforeTheForecast.copy(order = listOf(HomeSection.REPORTS) + (beforeTheForecast.order - HomeSection.REPORTS))
        val decoded = HomeLayoutCodec.decode(HomeLayoutCodec.encode(saved), tracking = true)
        assertEquals(listOf(HomeSection.REPORTS, HomeSection.DAILY_FORECAST, HomeSection.ACTION_CENTER, HomeSection.OVERALL_BALANCE), decoded.order.take(4))
        assertTrue(HomeSection.DAILY_FORECAST in decoded.visibleSections)
        assertEquals(saved.hidden, decoded.hidden)
    }

    @Test fun anEnvelopeLayoutSavedBeforeTheForecastKeepsItHiddenUntilTurnedOn() {
        val decoded = HomeLayoutCodec.decode(HomeLayoutCodec.encode(beforeTheForecast), tracking = false)
        assertFalse(HomeSection.DAILY_FORECAST in decoded.visibleSections)
        assertTrue(HomeSection.DAILY_FORECAST in HomeLayoutPlanner.offered(tracking = false))
        val shown = HomeLayoutPlanner.setHidden(decoded, HomeSection.DAILY_FORECAST, false, tracking = false)
        assertEquals(shown, HomeLayoutCodec.decode(HomeLayoutCodec.encode(shown), tracking = false))
        assertTrue(HomeSection.DAILY_FORECAST in shown.visibleSections)
    }

    @Test fun oldTrackingLayoutInsertsActionCenterWithoutReorderingExistingSections() {
        val order = HomeLayout.default(tracking = true).order.reversed() - HomeSection.ACTION_CENTER
        val hidden = setOf(HomeSection.READY_TO_BUDGET, HomeSection.MY_COFRINHOS)
        val migrated = HomeLayoutCodec.decode(HomeLayoutCodec.encode(HomeLayout(order, hidden)), tracking = true)
        assertEquals(order, migrated.order - HomeSection.ACTION_CENTER)
        assertEquals(migrated.order.indexOf(HomeSection.DAILY_FORECAST) + 1, migrated.order.indexOf(HomeSection.ACTION_CENTER))
        assertEquals(hidden, migrated.hidden)
        assertEquals(migrated, HomeLayoutCodec.decode(HomeLayoutCodec.encode(migrated), tracking = true))
    }

    @Test fun oldLayoutWithHiddenDailySignalsDoesNotForceThemBackOn() {
        val old = HomeLayout.default(tracking = true).let { it.copy(
            order = it.order - HomeSection.ACTION_CENTER, hidden = it.hidden + HomeSection.DAILY_FORECAST,
        ) }
        val migrated = HomeLayoutCodec.decode(HomeLayoutCodec.encode(old), tracking = true)
        assertFalse(HomeSection.ACTION_CENTER in migrated.visibleSections)
        assertTrue(HomeSection.ACTION_CENTER in HomeLayoutPlanner.offered(tracking = true))
    }

    @Test fun the_greeting_is_offered_to_everyone() {
        assertTrue(HomeSection.GREETING in HomeLayoutPlanner.offered(tracking = false))
        assertTrue(HomeSection.GREETING in HomeLayoutPlanner.offered(tracking = true))
    }

    @Test fun editing_in_tracking_mode_keeps_ready_to_budget_in_place_and_hidden() {
        val previous = HomeLayout.default(tracking = false)
        val edited = HomeLayoutPlanner.restrict(previous, tracking = true).let {
            it.copy(order = HomeLayoutPlanner.moveSection(it.order, HomeSection.REPORTS, HomeSection.GREETING, tracking = true)!!)
        }
        assertFalse(HomeSection.READY_TO_BUDGET in edited.order)
        val restored = HomeLayoutPlanner.restore(previous, edited, tracking = true)
        assertEquals(HomeSection.READY_TO_BUDGET, restored.order[0])
        assertEquals(HomeSection.REPORTS, restored.order[1])
        assertEquals(previous.hidden + HomeSection.READY_TO_BUDGET, restored.hidden)
    }
}
