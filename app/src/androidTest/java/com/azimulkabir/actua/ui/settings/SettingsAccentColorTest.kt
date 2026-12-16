package com.azimulkabir.actua.ui.settings

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.azimulkabir.actua.R
import com.azimulkabir.actua.ui.theme.CategoryStatusColorState
import com.azimulkabir.actua.ui.theme.LocalCategoryStatusColors
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsAccentColorTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val strings get() = composeRule.activity

    @Test
    fun useAccentColorSwitchLivesInDisplaySettingsAndUpdatesTheSharedSetting() {
        val state = CategoryStatusColorState(strings)
        val before = state.colorBudgetedAmounts
        try {
            state.updateColorBudgetedAmounts(false)
            composeRule.setContent {
                CompositionLocalProvider(LocalCategoryStatusColors provides state) { SettingsScreen() }
            }

            composeRule.onNodeWithText(strings.getString(R.string.settings_appearance)).performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithText(strings.getString(R.string.settings_color_balances)).performScrollTo().performClick()

            assertTrue(state.colorBudgetedAmounts)
        } finally {
            state.updateColorBudgetedAmounts(before)
        }
    }
}
