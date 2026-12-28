package com.azimulkabir.actua.ui.home

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import com.azimulkabir.actua.data.home.HomeDisplayMode
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.home.HomeLayout
import com.azimulkabir.actua.data.home.HomeLayoutPlanner
import com.azimulkabir.actua.data.home.HomeSection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CustomizeHomeScreenTest {
    @get:Rule val compose = createComposeRule()

    /** Row labels and content descriptions come from resources, following the app language. */
    private fun label(resId: Int, vararg args: Any) =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(resId, *args)

    private fun sectionTitle(section: HomeSection) =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(section.titleRes)

    @Test fun greeting_has_controls_and_no_lock() {
        compose.setContent {
            MaterialTheme {
                CustomizeHomeScreen(layout = HomeLayout.default(tracking = false), onBack = {}, onLayoutChange = {})
            }
        }
        compose.onNodeWithText(sectionTitle(HomeSection.GREETING)).assertExists()
        compose.onNodeWithText(label(R.string.settings_supporter_extras_marker)).assertDoesNotExist()
        compose.onNodeWithContentDescription(label(R.string.home_show_section, sectionTitle(HomeSection.GREETING))).assertExists()
    }

    @Test fun greeting_can_be_hidden() {
        var latest: HomeLayout? = null
        compose.setContent {
            MaterialTheme {
                CustomizeHomeScreen(layout = HomeLayout.default(tracking = false), onBack = {}, onLayoutChange = { latest = it })
            }
        }
        compose.onNodeWithContentDescription(label(R.string.home_show_section, sectionTitle(HomeSection.GREETING))).performClick()
        assertTrue(HomeSection.GREETING in requireNotNull(latest).hidden)
    }

    // A section near the top, so its switch is on screen even on a short emulator window.
    @Test fun toggling_a_switch_hides_the_section_and_reports_the_change() {
        var latest: HomeLayout? = null
        compose.setContent {
            MaterialTheme {
                CustomizeHomeScreen(layout = HomeLayout.default(tracking = false), onBack = {}, onLayoutChange = { latest = it })
            }
        }

        val showUpcoming = label(R.string.home_show_section, sectionTitle(HomeSection.UPCOMING))
        compose.onNodeWithTag("customizeHomeList").performScrollToNode(hasAnyDescendant(hasContentDescription(showUpcoming)))
        compose.onNodeWithContentDescription(showUpcoming).performClick()

        assertTrue(HomeSection.UPCOMING in requireNotNull(latest).hidden)
        compose.onNodeWithContentDescription(label(R.string.home_show_section, sectionTitle(HomeSection.UPCOMING))).assertExists()
    }

    @Test fun ready_to_budget_has_no_switch_and_is_labeled_required() {
        compose.setContent {
            MaterialTheme {
                CustomizeHomeScreen(layout = HomeLayout.default(tracking = false), onBack = {}, onLayoutChange = {})
            }
        }

        compose.onNodeWithText(label(R.string.home_required)).assertExists()
        compose.onNodeWithContentDescription(
            label(R.string.home_show_section, sectionTitle(HomeSection.READY_TO_BUDGET)),
        ).assertDoesNotExist()
    }

    @Test fun move_down_arrow_reorders_and_reports_the_new_order() {
        var latest: HomeLayout? = null
        compose.setContent {
            MaterialTheme {
                CustomizeHomeScreen(layout = HomeLayout.default(tracking = false), onBack = {}, onLayoutChange = { latest = it })
            }
        }

        compose.onNodeWithContentDescription(
            label(R.string.home_move_down, sectionTitle(HomeSection.FAVORITE_CATEGORIES)),
        ).performClick()

        val expected = HomeLayoutPlanner.moveSectionDown(HomeSection.entries.toList(), HomeSection.FAVORITE_CATEGORIES, tracking = false)
        assertEquals(expected, requireNotNull(latest).order)
    }

    @Test fun restore_defaults_resets_a_customized_layout() {
        var latest: HomeLayout? = null
        val customized = HomeLayoutPlanner.setHidden(HomeLayout.default(tracking = false), HomeSection.REPORTS, true, tracking = false)
        compose.setContent {
            MaterialTheme {
                CustomizeHomeScreen(layout = customized, onBack = {}, onLayoutChange = { latest = it })
            }
        }

        compose.onNodeWithContentDescription(label(R.string.home_restore_layout)).performClick()

        assertEquals(HomeLayout.default(tracking = false), latest)
        assertFalse(HomeSection.REPORTS in requireNotNull(latest).hidden)
    }

    @Test fun tracking_lists_groschen_sections_and_not_ready_to_budget() {
        compose.setContent {
            MaterialTheme {
                CustomizeHomeScreen(layout = HomeLayout.default(tracking = true), onBack = {}, onLayoutChange = {}, tracking = true)
            }
        }
        compose.onNodeWithText(sectionTitle(HomeSection.READY_TO_BUDGET)).assertDoesNotExist()
        compose.onNodeWithText(label(R.string.home_required)).assertDoesNotExist()
        compose.onNodeWithContentDescription(label(R.string.home_show_section, sectionTitle(HomeSection.OVERALL_BALANCE))).assertExists()
    }

    @Test fun switchingOnlyChangesThePresentationAndRestoresCompleteControls() {
        val saved = HomeLayout.default(tracking = true)
        val mode = mutableStateOf(HomeDisplayMode.COMPLETE)
        var layoutWrites = 0
        compose.setContent {
            MaterialTheme {
                CustomizeHomeScreen(layout = saved, onBack = {}, onLayoutChange = { layoutWrites++ },
                    tracking = true, displayMode = mode.value, onDisplayModeChange = { mode.value = it })
            }
        }
        compose.onNodeWithText(label(R.string.g090_essential)).performClick()
        compose.onNodeWithText(label(R.string.g090_essential_hint)).assertExists()
        compose.onNodeWithText(sectionTitle(HomeSection.ACTION_CENTER)).assertExists()
        compose.onNodeWithContentDescription(label(R.string.home_restore_layout)).assertDoesNotExist()
        compose.onNodeWithText(label(R.string.g090_complete)).performClick()
        compose.onNodeWithContentDescription(label(R.string.home_restore_layout)).assertExists()
        compose.runOnIdle { assertEquals(0, layoutWrites) }
    }
}
