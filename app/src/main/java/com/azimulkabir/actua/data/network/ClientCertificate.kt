package com.azimulkabir.actua.data.network

import java.io.ByteArrayInputStream
import java.io.IOException
import java.security.KeyStore
import java.security.UnrecoverableKeyException
import java.security.cert.CertificateExpiredException
import java.security.cert.CertificateNotYetValidException
import java.security.cert.X509Certificate
import java.util.Date
import javax.net.ssl.KeyManager
import javax.net.ssl.KeyManagerFactory

/** What the user sees about an imported client certificate. The private key is never exposed. */
data class ClientCertificateInfo(val subject: String, val issuer: String, val validUntil: Date)

enum class ClientCertificateProblem { Unreadable, WrongPassword, NoPrivateKey, Expired, NotYetValid }

class ClientCertificateException(val problem: ClientCertificateProblem, cause: Throwable? = null) :
    Exception(problem.name, cause)

/** A PKCS#12 client identity ready to be handed to TLS as [KeyManager]s. */
class ClientIdentity internal constructor(private val keyStore: KeyStore, private val password: CharArray, val info: ClientCertificateInfo) {
    fun keyManagers(): Array<KeyManager> =
        KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
            .apply { init(keyStore, password) }
            .keyManagers
}

/**
 * Opens a PKCS#12 (`.p12`/`.pfx`) archive and checks it holds a usable, currently valid client
 * identity (a private key with its certificate). Nothing about the file or password is logged.
 */
fun loadClientIdentity(pkcs12: ByteArray, password: CharArray): ClientIdentity {
    val keyStore = try {
        KeyStore.getInstance("PKCS12").apply { load(ByteArrayInputStream(pkcs12), password) }
    } catch (failure: IOException) {
        // The PKCS#12 MAC/decryption failure surfaces as an IOException caused by an
        // UnrecoverableKeyException ("wrong password"); anything else is a malformed file.
        val wrongPassword = generateSequence<Throwable>(failure) { it.cause }.any { it is UnrecoverableKeyException }
        throw ClientCertificateException(
            if (wrongPassword) ClientCertificateProblem.WrongPassword else ClientCertificateProblem.Unreadable,
            failure,
        )
    } catch (failure: Exception) {
        throw ClientCertificateException(ClientCertificateProblem.Unreadable, failure)
    }

    val alias = keyStore.aliases().asSequence().firstOrNull(keyStore::isKeyEntry)
        ?: throw ClientCertificateException(ClientCertificateProblem.NoPrivateKey)
    val certificate = keyStore.getCertificate(alias) as? X509Certificate
        ?: throw ClientCertificateException(ClientCertificateProblem.NoPrivateKey)
    try {
        certificate.checkValidity()
    } catch (failure: CertificateExpiredException) {
        throw ClientCertificateException(ClientCertificateProblem.Expired, failure)
    } catch (failure: CertificateNotYetValidException) {
        throw ClientCertificateException(ClientCertificateProblem.NotYetValid, failure)
    }
    return ClientIdentity(
        keyStore,
        password.copyOf(),
        ClientCertificateInfo(
            subject = certificate.subjectX500Principal.name,
            issuer = certificate.issuerX500Principal.name,
            validUntil = certificate.notAfter,
        ),
    )
}
