package com.azimulkabir.actua.data.location

import org.junit.Assert.assertEquals
import org.junit.Test

class PayeeLocationAccessPolicyTest {
    @Test
    fun olderAndroidCanReuseEitherForegroundPermission() {
        assertAccess(28, fine = true, coarse = false, automatic = true, skipPrompt = true)
        assertAccess(36, fine = false, coarse = true, automatic = true, skipPrompt = true)
        assertAccess(36, fine = false, coarse = false, automatic = false, skipPrompt = false)
    }

    @Test
    fun oldPreciseGrantDoesNotSubstituteForLocationButton() {
        assertAccess(37, fine = true, coarse = true, automatic = false, skipPrompt = false)
    }

    @Test
    fun sessionGrantCanBeReusedOnlyWhileAndroidStillGrantsIt() {
        assertAccess(37, fine = true, coarse = true, session = true, automatic = true, skipPrompt = true)
        assertAccess(37, fine = false, coarse = false, session = true, automatic = false, skipPrompt = false)
    }

    @Test
    fun approximateOnlyGrantPermitsAutomaticRequestsButDoesNotReplaceTheButton() {
        assertAccess(37, fine = false, coarse = true, automatic = true, skipPrompt = false)
        assertAccess(38, fine = false, coarse = true, session = true, automatic = true, skipPrompt = false)
    }

    private fun assertAccess(
        sdk: Int,
        fine: Boolean,
        coarse: Boolean,
        session: Boolean = false,
        automatic: Boolean,
        skipPrompt: Boolean,
    ) {
        assertEquals(automatic, PayeeLocationAccessPolicy.canUseLocation(sdk, fine, coarse, session))
        assertEquals(skipPrompt, PayeeLocationAccessPolicy.canSkipExplicitPrompt(sdk, fine, coarse, session))
    }
}
