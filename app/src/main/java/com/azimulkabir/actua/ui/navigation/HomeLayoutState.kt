package com.azimulkabir.actua.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import com.azimulkabir.actua.data.home.HomeDisplayMode
import com.azimulkabir.actua.data.home.HomeLayout
import com.azimulkabir.actua.data.home.HomeSection
import com.azimulkabir.actua.data.preferences.HomePreferences

internal class HomeLayoutState(
    val homeLayout: MutableState<HomeLayout>,
    val displayMode: MutableState<HomeDisplayMode>,
    val homeCollapsed: MutableState<Set<HomeSection>>,
    private val preferences: HomePreferences,
) {
    fun selectMode(mode: HomeDisplayMode) {
        preferences.setDisplayMode(mode)
        displayMode.value = mode
        homeCollapsed.value = preferences.collapsed(mode)
    }

    fun toggle(section: HomeSection) {
        val mode = displayMode.value
        preferences.setCollapsed(section, section !in homeCollapsed.value, mode)
        homeCollapsed.value = preferences.collapsed(mode)
    }
}

@Composable
internal fun rememberHomeLayoutState(homePreferences: HomePreferences, tracking: Boolean): HomeLayoutState {
    val mode = remember(homePreferences) { mutableStateOf(homePreferences.displayMode()) }
    return HomeLayoutState(
        homeLayout = remember(homePreferences, tracking) { mutableStateOf(homePreferences.layout(tracking)) },
        displayMode = mode,
        homeCollapsed = remember(homePreferences) { mutableStateOf(homePreferences.collapsed(mode.value)) },
        preferences = homePreferences,
    )
}
