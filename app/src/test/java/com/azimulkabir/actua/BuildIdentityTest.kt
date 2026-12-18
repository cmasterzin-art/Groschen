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
    fun versionIsGroschen020() {
        // Groschen restarted at 0.1.0 (versionCode 1); 0.2.0 is versionCode 2.
        assertEquals("0.2.0", BuildConfig.VERSION_NAME)
        assertEquals(2, BuildConfig.VERSION_CODE)
    }
}
