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
    fun versionIsGroschen040() {
        // Groschen restarted at 0.1.0 (versionCode 1); 0.4.0 is versionCode 4.
        assertEquals("0.4.0", BuildConfig.VERSION_NAME)
        assertEquals(4, BuildConfig.VERSION_CODE)
    }
}
