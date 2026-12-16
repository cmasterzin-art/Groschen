package com.azimulkabir.actua.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import com.azimulkabir.actua.data.preferences.DisplayPreferences

/**
 * Haptic taps for the calculator keypad and pull to refresh (upstream #9382). Each tap is skipped when the
 * in-app switch (Settings, Display) is off; Android's own touch feedback setting is honoured by the platform
 * on top of that.
 */
class ActuaHaptics(private val feedback: HapticFeedback, private val enabled: () -> Boolean) {
    /** A keypad key press. */
    fun keyPress() {
        if (enabled()) feedback.performHapticFeedback(HapticFeedbackType.VirtualKey)
    }

    /** An item has moved past another item during a drag. */
    fun reorder() {
        if (enabled()) feedback.performHapticFeedback(HapticFeedbackType.SegmentTick)
    }

    /** A long press has picked a row up to drag it. */
    fun pickUp() {
        if (enabled()) feedback.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    /** A pull to refresh that has triggered a refresh. */
    fun refresh() {
        if (enabled()) feedback.performHapticFeedback(HapticFeedbackType.LongPress)
    }
}

@Composable
fun rememberActuaHaptics(): ActuaHaptics {
    val feedback = LocalHapticFeedback.current
    val preferences = DisplayPreferences(LocalContext.current)
    return remember(feedback) { ActuaHaptics(feedback) { preferences.hapticsEnabled } }
}
