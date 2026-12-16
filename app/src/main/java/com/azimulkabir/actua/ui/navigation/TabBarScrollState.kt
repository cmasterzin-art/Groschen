package com.azimulkabir.actua.ui.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.azimulkabir.actua.data.preferences.DisplayPreferences

/**
 * Whether the floating tab bar is showing, and the "hide while scrolling" preference that drives
 * it. Kept out of [AppNavigation], whose composable is already near the JVM method size limit.
 */
class TabBarScrollState(private val preferences: DisplayPreferences) {
    var visible by mutableStateOf(true)
        private set
    var hideOnScroll by mutableStateOf(preferences.hideTabBarOnScroll)
        private set

    var useRegularBar by mutableStateOf(preferences.useRegularBottomBar)
        private set

    fun updateUseRegularBar(enabled: Boolean) {
        preferences.useRegularBottomBar = enabled
        useRegularBar = enabled
        show()
    }

    /** Scrolling down (negative [deltaY]) hides the bar when enabled; scrolling up always shows it. */
    fun onScroll(deltaY: Float) {
        if (useRegularBar) return
        if (deltaY < -2f && hideOnScroll) visible = false
        if (deltaY > 2f) visible = true
    }

    /** Whether the bar's tabs show names under their icons. */
    var showLabels by mutableStateOf(preferences.showBottomNavigationLabels)
        private set

    fun updateShowLabels(enabled: Boolean) {
        preferences.showBottomNavigationLabels = enabled
        showLabels = enabled
    }

    fun show() { visible = true }

    /** Whether the bar and the Transaction button blur what scrolls under them; see [BackdropBlurSupported]. */
    var blur by mutableStateOf(preferences.blurTabBar)
        private set

    fun updateBlur(enabled: Boolean) {
        preferences.blurTabBar = enabled
        blur = enabled
    }

    /** Whether the floating Transaction button sits on the left instead of the right. */
    var buttonOnLeft by mutableStateOf(preferences.transactionButtonOnLeft)
        private set

    fun updateButtonOnLeft(left: Boolean) {
        preferences.transactionButtonOnLeft = left
        buttonOnLeft = left
    }

    fun updateHideOnScroll(enabled: Boolean) {
        preferences.hideTabBarOnScroll = enabled
        hideOnScroll = enabled
        if (!enabled) visible = true
    }
}
