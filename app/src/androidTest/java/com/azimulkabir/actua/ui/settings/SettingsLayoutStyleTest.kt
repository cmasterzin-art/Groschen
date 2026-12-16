package com.azimulkabir.actua.ui.settings

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.preferences.DisplayPreferences
import com.azimulkabir.actua.ui.theme.LayoutStyle
import com.azimulkabir.actua.ui.theme.LayoutStyleState
import com.azimulkabir.actua.ui.theme.LocalLayoutStyle
import com.azimulkabir.actua.ui.theme.LocalLayoutStyleState
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** #1966: the free Card / Flat choice on Manage → Appearance. */
@RunWith(AndroidJUnit4::class)
class SettingsLayoutStyleTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val activity get() = composeRule.activity

    @Before @After fun clearPreferences() {
        activity.getSharedPreferences("display_preferences", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun layoutStyleIsOnAppearanceAndAppliesImmediately() {
        val state = LayoutStyleState(activity)
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutStyleState provides state, LocalLayoutStyle provides state.style) {
                SettingsScreen()
            }
        }

        composeRule.onNodeWithText(activity.getString(R.string.settings_appearance)).performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(activity.getString(R.string.settings_layout_style)).assertExists()
        composeRule.onNodeWithTag(layoutStyleOptionTag(LayoutStyle.Card)).assertIsSelected()

        composeRule.onNodeWithTag(layoutStyleOptionTag(LayoutStyle.Flat)).performClick()

        composeRule.onNodeWithTag(layoutStyleOptionTag(LayoutStyle.Flat)).assertIsSelected()
        composeRule.onNodeWithTag(layoutStyleOptionTag(LayoutStyle.Card)).assertIsNotSelected()
        assertEquals(LayoutStyle.Flat, state.style)
        assertEquals(LayoutStyle.Flat, DisplayPreferences(activity).layoutStyle)
        // Still on Appearance, now drawn flat: the theme control stays reachable.
        composeRule.onNodeWithText(activity.getString(R.string.settings_theme_mode)).performScrollTo().assertExists()
    }
}
