package com.azimulkabir.actua

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BuildIdentityTest {
    @Test
    fun applicationIdIsGroschen() {
        assertTrue(BuildConfig.APPLICATION_ID, BuildConfig.APPLICATION_ID.startsWith("io.github.cmasterzinart.groschen"))
    }

    @Test
    fun versionIsGroschen060() {
        // Groschen restarted at 0.1.0 (versionCode 1); 0.6.0 is versionCode 8.
        assertEquals("0.6.0", BuildConfig.VERSION_NAME)
        assertEquals(8, BuildConfig.VERSION_CODE)
    }
}
