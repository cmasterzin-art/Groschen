package com.azimulkabir.actua.data.network

import java.io.File
import java.net.InetAddress
import java.security.KeyStore
import java.security.cert.X509Certificate
import java.util.concurrent.atomic.AtomicReference
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLServerSocket
import javax.net.ssl.SSLSocket
import javax.net.ssl.TrustManager
import javax.net.ssl.TrustManagerFactory
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Uses real `keytool`-generated PKCS#12 identities and a real mutual-TLS handshake on loopback. */
class ClientCertificateTest {
    private val servers = mutableListOf<SSLServerSocket>()
    private val tempFiles = mutableListOf<File>()

    @After
    fun tearDown() {
        servers.forEach { runCatching { it.close() } }
        tempFiles.forEach { it.delete() }
    }

    private fun generateKeystore(alias: String, commonName: String, validityDays: Int = 3650, startDate: String? = null): File {
        val file = File.createTempFile("actua-test-$alias", ".p12").apply { deleteOnExit() }
        tempFiles += file
        file.delete()
        val keytool = File(System.getProperty("java.home"), "bin/keytool").absolutePath
        val command = mutableListOf(
            keytool, "-genkeypair", "-alias", alias,
            "-keyalg", "EC", "-keysize", "256", "-sigalg", "SHA256withECDSA",
            "-validity", validityDays.toString(),
            "-keystore", file.absolutePath, "-storetype", "PKCS12",
            "-storepass", PASSWORD, "-keypass", PASSWORD,
            "-dname", "CN=$commonName", "-ext", "SAN=dns:localhost",
        )
        startDate?.let { command += listOf("-startdate", it) }
        val process = ProcessBuilder(command).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().readText()
        require(process.waitFor() == 0) { "keytool failed: $output" }
        return file
    }

    private fun load(file: File): KeyStore =
        KeyStore.getInstance("PKCS12").apply { file.inputStream().use { load(it, PASSWORD.toCharArray()) } }

    /** A TLS server that demands a client certificate and trusts only [clientKeystore]'s certificate. */
    private fun startMutualTlsServer(serverKeystore: File, clientKeystore: File, clientSubject: AtomicReference<String?>): Int {
        val keyManagers = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
            .apply { init(load(serverKeystore), PASSWORD.toCharArray()) }.keyManagers
        val trusted = KeyStore.getInstance("PKCS12").apply {
            load(null, null)
            setCertificateEntry("client", load(clientKeystore).getCertificate("client"))
        }
        val trustManagers = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
            .apply { init(trusted) }.trustManagers
        val context = SSLContext.getInstance("TLS").apply { init(keyManagers, trustManagers, null) }
        val server = context.serverSocketFactory.createServerSocket(0, 1, InetAddress.getLoopbackAddress()) as SSLServerSocket
        server.needClientAuth = true
        servers += server
        Thread {
            runCatching {
                (server.accept() as SSLSocket).use { socket ->
                    socket.startHandshake()
                    clientSubject.set((socket.session.peerCertificates.first() as X509Certificate).subjectX500Principal.name)
                    socket.inputStream.read()
                    socket.outputStream.write(1)
                    socket.outputStream.flush()
                }
            }
        }.apply { isDaemon = true; start() }
        return server.localPort
    }

    /** Connects to the server, trusting its certificate, and returns true when the server answered. */
    private fun connect(port: Int, serverKeystore: File, identity: ClientIdentity?): Boolean {
        val trusted = KeyStore.getInstance("PKCS12").apply {
            load(null, null)
            setCertificateEntry("server", load(serverKeystore).getCertificate("server"))
        }
        val trustManagers: Array<TrustManager> = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
            .apply { init(trusted) }.trustManagers
        val context = SSLContext.getInstance("TLS").apply { init(identity?.keyManagers(), trustManagers, null) }
        return runCatching {
            (context.socketFactory.createSocket("localhost", port) as SSLSocket).use { socket ->
                socket.soTimeout = 5_000
                socket.startHandshake()
                socket.outputStream.write(1)
                socket.outputStream.flush()
                socket.inputStream.read() == 1
            }
        }.getOrDefault(false)
    }

    @Test
    fun clientCertificate_isPresentedToAServerThatRequiresMutualTls() {
        val serverKeystore = generateKeystore("server", "localhost")
        val clientKeystore = generateKeystore("client", "Actua Test Client")
        val subject = AtomicReference<String?>()
        val port = startMutualTlsServer(serverKeystore, clientKeystore, subject)
        val identity = loadClientIdentity(clientKeystore.readBytes(), PASSWORD.toCharArray())

        assertTrue(connect(port, serverKeystore, identity))
        assertEquals("CN=Actua Test Client", subject.get())
    }

    @Test
    fun withoutAClientCertificate_aMutualTlsServerRejectsTheConnection() {
        val serverKeystore = generateKeystore("server", "localhost")
        val clientKeystore = generateKeystore("client", "Actua Test Client")
        val port = startMutualTlsServer(serverKeystore, clientKeystore, AtomicReference())

        assertEquals(false, connect(port, serverKeystore, identity = null))
    }

    @Test
    fun loadClientIdentity_describesTheCertificateWithoutExposingTheKey() {
        val identity = loadClientIdentity(generateKeystore("client", "Actua Test Client").readBytes(), PASSWORD.toCharArray())

        assertEquals("CN=Actua Test Client", identity.info.subject)
        assertEquals("CN=Actua Test Client", identity.info.issuer)
        assertNotNull(identity.info.validUntil)
    }

    @Test
    fun loadClientIdentity_rejectsAWrongPassword() {
        val archive = generateKeystore("client", "Actua Test Client").readBytes()

        val failure = assertThrows(ClientCertificateException::class.java) {
            loadClientIdentity(archive, "not-the-password".toCharArray())
        }
        assertEquals(ClientCertificateProblem.WrongPassword, failure.problem)
    }

    @Test
    fun loadClientIdentity_rejectsAFileThatIsNotPkcs12() {
        val failure = assertThrows(ClientCertificateException::class.java) {
            loadClientIdentity("just some text".toByteArray(), PASSWORD.toCharArray())
        }
        assertEquals(ClientCertificateProblem.Unreadable, failure.problem)
    }

    @Test
    fun loadClientIdentity_rejectsAnArchiveWithoutAPrivateKey() {
        val keystore = load(generateKeystore("client", "Actua Test Client"))
        val certificatesOnly = KeyStore.getInstance("PKCS12").apply {
            load(null, null)
            setCertificateEntry("client", keystore.getCertificate("client"))
        }
        val archive = java.io.ByteArrayOutputStream().also { certificatesOnly.store(it, PASSWORD.toCharArray()) }.toByteArray()

        val failure = assertThrows(ClientCertificateException::class.java) {
            loadClientIdentity(archive, PASSWORD.toCharArray())
        }
        assertEquals(ClientCertificateProblem.NoPrivateKey, failure.problem)
    }

    @Test
    fun loadClientIdentity_rejectsAnExpiredCertificate() {
        val archive = generateKeystore("client", "Old Client", validityDays = 1, startDate = "2020/01/01 00:00:00").readBytes()

        val failure = assertThrows(ClientCertificateException::class.java) {
            loadClientIdentity(archive, PASSWORD.toCharArray())
        }
        assertEquals(ClientCertificateProblem.Expired, failure.problem)
        assertNull(failure.cause?.takeIf { it !is java.security.cert.CertificateExpiredException })
    }

    private companion object {
        const val PASSWORD = "changeit"
    }
}
