package com.azimulkabir.actua.data.preferences

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import com.azimulkabir.actua.data.home.Holiday
import com.azimulkabir.actua.data.home.HomeDisplayMode
import com.azimulkabir.actua.data.home.HomeLayout
import com.azimulkabir.actua.data.home.HomeSection
import com.azimulkabir.actua.data.home.MonthStartRule
import com.azimulkabir.actua.data.home.StartDayAdjustment
import java.time.DayOfWeek
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class HomePreferencesTest {
    @Test
    fun savedLayoutSurvivesRestartAndRestoreDefaultsResetsIt() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.getSharedPreferences("home_preferences", Context.MODE_PRIVATE).edit().clear().commit()

        val fresh = HomePreferences(context)
        assertEquals(HomeLayout.default(tracking = false), fresh.layout(tracking = false))

        val customized = HomeLayout(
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
            ) + HomeSection.GROSCHEN,
            hidden = setOf(HomeSection.REPORTS, HomeSection.SPENDING_LIMITS),
        )
        // The screen saves every section, so the layout has to come back exactly as it was arranged.
        assertEquals(HomeSection.entries.toSet(), customized.order.toSet())
        fresh.save(customized)

        // Simulate a restart by reading the layout back through a new instance over the same store.
        val reloaded = HomePreferences(context)
        assertEquals(customized, reloaded.layout(tracking = false))

        assertEquals(HomeLayout.default(tracking = false), reloaded.restoreDefaults(tracking = false))
        assertEquals(HomeLayout.default(tracking = false), reloaded.layout(tracking = false))
    }

    @Test
    fun summaryStartDayDefaultsToTheCalendarMonthPersistsAndIsPerBudget() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.getSharedPreferences("home_preferences", Context.MODE_PRIVATE).edit().clear().commit()

        val fresh = HomePreferences(context)
        assertEquals(1, fresh.summaryStartDay("budget-a"))

        fresh.setSummaryStartDay("budget-a", 27)
        assertEquals(27, HomePreferences(context).summaryStartDay("budget-a"))
        assertEquals(1, HomePreferences(context).summaryStartDay("budget-b"))

        fresh.setSummaryStartDay("budget-a", 99)
        assertEquals(31, fresh.summaryStartDay("budget-a"))
        fresh.setSummaryStartDay("budget-a", 0)
        assertEquals(1, fresh.summaryStartDay("budget-a"))
    }

    @Test
    fun adjustmentAndWeekendDaysDefaultPersistAndArePerBudget() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.getSharedPreferences("home_preferences", Context.MODE_PRIVATE).edit().clear().commit()

        val fresh = HomePreferences(context)
        assertEquals(StartDayAdjustment.NONE, fresh.startDayAdjustment("budget-a"))
        assertEquals(MonthStartRule.DEFAULT_WEEKEND_DAYS, fresh.weekendDays("budget-a"))
        assertEquals(MonthStartRule.CALENDAR_MONTH, fresh.monthStartRule("budget-a"))

        fresh.setSummaryStartDay("budget-a", 25)
        fresh.setStartDayAdjustment("budget-a", StartDayAdjustment.PREVIOUS_WORKING_DAY)
        fresh.setWeekendDays("budget-a", setOf(DayOfWeek.FRIDAY, DayOfWeek.SATURDAY))
        assertEquals(
            MonthStartRule(25, StartDayAdjustment.PREVIOUS_WORKING_DAY, setOf(DayOfWeek.FRIDAY, DayOfWeek.SATURDAY)),
            HomePreferences(context).monthStartRule("budget-a"),
        )
        assertEquals(MonthStartRule.CALENDAR_MONTH, HomePreferences(context).monthStartRule("budget-b"))

        // An empty weekend (every day is a working day) is a real choice and survives a restart.
        fresh.setWeekendDays("budget-a", emptySet())
        assertEquals(emptySet<DayOfWeek>(), HomePreferences(context).weekendDays("budget-a"))
    }

    @Test
    fun holidaysDefaultToNoneRoundTripSortedAndArePerBudget() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.getSharedPreferences("home_preferences", Context.MODE_PRIVATE).edit().clear().commit()

        val fresh = HomePreferences(context)
        assertEquals(emptyList<Holiday>(), fresh.holidays("budget-a"))

        fresh.setHolidays("budget-a", listOf(Holiday(LocalDate.of(2026, 6, 1), "Eid"), Holiday(LocalDate.of(2026, 2, 21))))
        assertEquals(
            listOf(Holiday(LocalDate.of(2026, 2, 21), ""), Holiday(LocalDate.of(2026, 6, 1), "Eid")),
            HomePreferences(context).holidays("budget-a"),
        )
        assertEquals(emptyList<Holiday>(), HomePreferences(context).holidays("budget-b"))
        assertEquals(
            setOf(LocalDate.of(2026, 2, 21), LocalDate.of(2026, 6, 1)),
            HomePreferences(context).monthStartRule("budget-a").holidays,
        )
        assertEquals(emptySet<LocalDate>(), HomePreferences(context).monthStartRule("budget-b").holidays)

        fresh.setHolidays("budget-a", emptyList())
        assertEquals(emptyList<Holiday>(), HomePreferences(context).holidays("budget-a"))
    }

    @Test
    fun collapsedSectionsArePersistedAndCanBeExpandedAgain() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.getSharedPreferences("home_preferences", Context.MODE_PRIVATE).edit().clear().commit()

        val preferences = HomePreferences(context)
        assertEquals(emptySet<HomeSection>(), preferences.collapsed())

        preferences.setCollapsed(HomeSection.REPORTS, true)
        preferences.setCollapsed(HomeSection.UPCOMING, true)
        assertEquals(setOf(HomeSection.REPORTS, HomeSection.UPCOMING), HomePreferences(context).collapsed())

        preferences.setCollapsed(HomeSection.REPORTS, false)
        assertEquals(setOf(HomeSection.UPCOMING), HomePreferences(context).collapsed())
    }

    @Test fun legacyCustomLayoutAndCollapsedHeadersSurviveACompleteEssentialRoundTrip() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = context.getSharedPreferences("home_preferences", Context.MODE_PRIVATE)
        store.edit().clear().commit()
        val prefs = HomePreferences(context)
        val complete = HomeLayout.default(true).let { it.copy(order = it.order.reversed(), hidden = it.hidden + HomeSection.DAILY_FORECAST) }
        prefs.save(complete)
        prefs.setCollapsed(HomeSection.REPORTS, true)
        val savedLayout = store.getString("layout", null)
        assertEquals(HomeDisplayMode.COMPLETE, prefs.displayMode())

        prefs.setDisplayMode(HomeDisplayMode.ESSENTIAL)
        val restarted = HomePreferences(context)
        assertEquals(HomeDisplayMode.ESSENTIAL, restarted.displayMode())
        assertEquals(emptySet<HomeSection>(), restarted.collapsed(restarted.displayMode()))
        restarted.setCollapsed(HomeSection.DAILY_FORECAST, true, restarted.displayMode())
        restarted.setDisplayMode(HomeDisplayMode.COMPLETE)

        val completeAgain = HomePreferences(context)
        assertEquals(setOf(HomeSection.REPORTS), completeAgain.collapsed(completeAgain.displayMode()))
        assertEquals(setOf(HomeSection.DAILY_FORECAST), completeAgain.collapsed(HomeDisplayMode.ESSENTIAL))
        assertEquals(savedLayout, store.getString("layout", null))
        assertEquals(complete, completeAgain.layout(true))
    }
}
