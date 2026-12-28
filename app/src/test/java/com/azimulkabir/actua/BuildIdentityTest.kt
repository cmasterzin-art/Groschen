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
    fun versionIsGroschen090() {
        // The 0.9.0 candidate must upgrade 0.8.0 (code 10), not install as a downgrade.
        assertEquals("0.9.0", BuildConfig.VERSION_NAME)
        assertEquals(11, BuildConfig.VERSION_CODE)
    }
}
