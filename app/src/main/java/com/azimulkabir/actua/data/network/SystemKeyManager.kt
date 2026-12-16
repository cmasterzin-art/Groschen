package com.azimulkabir.actua.data.network

import java.net.Socket
import java.security.Principal
import java.security.PrivateKey
import java.security.cert.X509Certificate
import javax.net.ssl.X509KeyManager

/** Where a system-keystore identity's private key and chain come from (Android's `KeyChain`). */
interface SystemKeySource {
    fun privateKey(alias: String): PrivateKey?
    fun certificateChain(alias: String): Array<X509Certificate>?
}

/**
 * Presents one identity chosen from the Android system keystore to TLS. The private key stays in
 * the system keystore; it is only looked up when a server asks for a client certificate.
 */
class SystemKeyManager(private val alias: String, private val source: SystemKeySource) : X509KeyManager {
    override fun chooseClientAlias(keyType: Array<out String>?, issuers: Array<out Principal>?, socket: Socket?): String? = alias
    override fun getClientAliases(keyType: String?, issuers: Array<out Principal>?): Array<String> = arrayOf(alias)
    override fun getCertificateChain(alias: String?): Array<X509Certificate>? =
        if (alias == this.alias) runCatching { source.certificateChain(this.alias) }.getOrNull() else null
    override fun getPrivateKey(alias: String?): PrivateKey? =
        if (alias == this.alias) runCatching { source.privateKey(this.alias) }.getOrNull() else null
    override fun chooseServerAlias(keyType: String?, issuers: Array<out Principal>?, socket: Socket?): String? = null
    override fun getServerAliases(keyType: String?, issuers: Array<out Principal>?): Array<String>? = null
}
