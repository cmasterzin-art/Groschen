package com.azimulkabir.actua.data.location

internal object PayeeLocationAccessPolicy {
    const val SESSION_LOCATION_MIN_SDK = 37

    // An existing precise grant from before the upgrade must not stand in for a button grant.
    fun canUseLocation(
        sdkInt: Int,
        fineGranted: Boolean,
        coarseGranted: Boolean,
        preciseSessionGranted: Boolean,
    ): Boolean = when {
        sdkInt < SESSION_LOCATION_MIN_SDK -> fineGranted || coarseGranted
        fineGranted -> preciseSessionGranted
        else -> coarseGranted
    }

    fun canSkipExplicitPrompt(
        sdkInt: Int,
        fineGranted: Boolean,
        coarseGranted: Boolean,
        preciseSessionGranted: Boolean,
    ): Boolean = if (sdkInt < SESSION_LOCATION_MIN_SDK) {
        fineGranted || coarseGranted
    } else {
        fineGranted && preciseSessionGranted
    }
}
