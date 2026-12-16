package com.azimulkabir.actua.data.network

import java.security.PrivateKey
import java.security.cert.X509Certificate
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SystemKeyManagerTest {
    private val failing = object : SystemKeySource {
        override fun privateKey(alias: String): PrivateKey? = throw IllegalStateException("revoked")
        override fun certificateChain(alias: String): Array<X509Certificate>? = throw IllegalStateException("revoked")
    }
    private val empty = object : SystemKeySource {
        override fun privateKey(alias: String): PrivateKey? = null
        override fun certificateChain(alias: String): Array<X509Certificate>? = null
    }

    @Test
    fun offersOnlyTheChosenAlias() {
        val manager = SystemKeyManager("work", empty)
        assertEquals("work", manager.chooseClientAlias(arrayOf("EC"), null, null))
        assertArrayEquals(arrayOf("work"), manager.getClientAliases("EC", null))
        assertNull(manager.getPrivateKey("other"))
        assertNull(manager.getCertificateChain("other"))
    }

    @Test
    fun revokedAccessYieldsNoCredentialsInsteadOfCrashing() {
        val manager = SystemKeyManager("work", failing)
        assertNull(manager.getPrivateKey("work"))
        assertNull(manager.getCertificateChain("work"))
    }
}
