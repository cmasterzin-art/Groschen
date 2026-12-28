package com.azimulkabir.actua.data.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class EssentialHomeModeTest {
    @Test fun unknownOrMissingModePreservesTheExistingDashboard() {
        assertEquals(HomeDisplayMode.COMPLETE, HomeDisplayMode.fromStoredName(null))
        assertEquals(HomeDisplayMode.COMPLETE, HomeDisplayMode.fromStoredName("Other"))
        assertEquals(HomeDisplayMode.ESSENTIAL, HomeDisplayMode.fromStoredName("ESSENTIAL"))
    }

    @Test fun essentialTrackingShowsOnlyTheDailyCoreWithActionCenterFirst() {
        val full = HomeLayout.default(true)
        assertEquals(listOf(HomeSection.ACTION_CENTER, HomeSection.OVERALL_BALANCE, HomeSection.DAILY_FORECAST),
            full.sectionsFor(HomeDisplayMode.ESSENTIAL, true))
        assertFalse(HomeSection.READY_TO_BUDGET in full.sectionsFor(HomeDisplayMode.ESSENTIAL, true))
    }

    @Test fun essentialEnvelopeKeepsItsAssignmentHeroWithoutChangingBudgetType() {
        val full = HomeLayout.default(false)
        val essential = full.sectionsFor(HomeDisplayMode.ESSENTIAL, false)
        assertEquals(HomeSection.READY_TO_BUDGET, essential.first())
        assertEquals(listOf(HomeSection.ACTION_CENTER, HomeSection.OVERALL_BALANCE, HomeSection.DAILY_FORECAST), essential.drop(1))
        assertFalse(HomeSection.ACTION_CENTER in full.sectionsFor(HomeDisplayMode.COMPLETE, false))
    }

    @Test fun completeRestoresOrderAndHidingEvenWhenTheyDifferFromEssential() {
        val original = HomeLayout(
            listOf(HomeSection.REPORTS, HomeSection.OVERALL_BALANCE, HomeSection.ACTION_CENTER, HomeSection.DAILY_FORECAST),
            setOf(HomeSection.ACTION_CENTER, HomeSection.OVERALL_BALANCE),
        )
        val stored = HomeLayoutCodec.encode(original)
        val decoded = HomeLayoutCodec.decode(stored, true)
        val before = decoded.visibleSections.toList()
        assertFalse(HomeSection.ACTION_CENTER in before)
        repeat(3) {
            assertEquals(HomeSection.ACTION_CENTER, decoded.sectionsFor(HomeDisplayMode.ESSENTIAL, true).first())
            assertEquals(before, decoded.sectionsFor(HomeDisplayMode.COMPLETE, true))
        }
        assertEquals(stored, HomeLayoutCodec.encode(original))
    }
}
