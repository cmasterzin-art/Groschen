package com.azimulkabir.actua.data.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.Socket
import java.net.URI
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class OidcCallbackServerTest {
    @Test
    fun capturesTokenFromActualOpenIdCallback() {
        OidcCallbackServer().use { server ->
            val executor = Executors.newSingleThreadExecutor()
            try {
                val tokenFuture = executor.submit<String> { server.awaitToken(5_000) }
                val callback = URI(server.returnUrl)

                Socket("localhost", callback.port).use { socket ->
                    val writer = socket.getOutputStream().bufferedWriter()
                    writer.write("GET /openid-cb?token=session-token-123 HTTP/1.1\r\n")
                    writer.write("Host: localhost:${callback.port}\r\n")
                    writer.write("Connection: close\r\n\r\n")
                    writer.flush()

                    val response = socket.getInputStream().bufferedReader().readText()
                    assertTrue(response.startsWith("HTTP/1.1 302 Found"))
                    assertTrue(response.contains("Location: groschen://oidc-complete"))
                    assertTrue(!response.contains("session-token-123"))
                    assertTrue(response.contains("Sign-in complete"))
                }

                assertEquals("session-token-123", tokenFuture.get(5, TimeUnit.SECONDS))
            } finally {
                executor.shutdownNow()
            }
        }
    }

    @Test
    fun ignoresIdleConnectionOpenedBeforeCallback() {
        OidcCallbackServer().use { server ->
            val executor = Executors.newSingleThreadExecutor()
            try {
                val tokenFuture = executor.submit<String> { server.awaitToken(15_000) }
                val port = URI(server.returnUrl).port

                // Speculative browser socket: connects first and never sends a request.
                Socket("localhost", port).use {
                    Socket("localhost", port).use { socket ->
                        val writer = socket.getOutputStream().bufferedWriter()
                        writer.write("GET /openid-cb?token=after-idle HTTP/1.1\r\n")
                        writer.write("Host: localhost:$port\r\n")
                        writer.write("Connection: close\r\n\r\n")
                        writer.flush()
                        socket.soTimeout = 10_000
                        assertTrue(socket.getInputStream().bufferedReader().readText().startsWith("HTTP/1.1 302 Found"))
                    }
                }

                assertEquals("after-idle", tokenFuture.get(10, TimeUnit.SECONDS))
            } finally {
                executor.shutdownNow()
            }
        }
    }

    @Test
    fun reportsIsClosedWhenClosed() {
        val server = OidcCallbackServer()
        assertFalse(server.isClosed)
        server.close()
        assertTrue(server.isClosed)
    }

    @Test
    fun reportsSafeStepsForIdleAndCallbackConnections() {
        val steps = java.util.Collections.synchronizedList(mutableListOf<String>())
        OidcCallbackServer(onEvent = { steps.add(it) }).use { server ->
            val executor = Executors.newSingleThreadExecutor()
            try {
                val tokenFuture = executor.submit<String> { server.awaitToken(15_000) }
                val port = URI(server.returnUrl).port

                Socket("localhost", port).use {
                    Socket("localhost", port).use { socket ->
                        val writer = socket.getOutputStream().bufferedWriter()
                        writer.write("GET /openid-cb?token=secret-token-9 HTTP/1.1\r\n")
                        writer.write("Host: localhost:$port\r\n")
                        writer.write("Connection: close\r\n\r\n")
                        writer.flush()
                        socket.soTimeout = 10_000
                        socket.getInputStream().bufferedReader().readText()
                    }
                }
                tokenFuture.get(10, TimeUnit.SECONDS)
            } finally {
                executor.shutdownNow()
            }
        }

        val joined = steps.joinToString("\n")
        assertEquals("callback listener started", steps.first())
        assertTrue(joined, steps.any { it.startsWith("connection accepted after ") })
        assertTrue(joined, steps.contains("connection sent no request"))
        assertTrue(joined, steps.any { it.startsWith("token received after ") })
        assertTrue(joined, steps.contains("redirect to app sent"))
        assertFalse(joined, joined.contains("secret-token-9"))
        assertFalse(joined, Regex("\\b\\d{4,5}\\b").containsMatchIn(joined.replace(Regex("after \\d+ ms"), "")))
    }

    @Test
    fun reportsTimeoutWhenNoCallbackArrives() {
        val steps = java.util.Collections.synchronizedList(mutableListOf<String>())
        OidcCallbackServer(onEvent = { steps.add(it) }).use { server ->
            try {
                server.awaitToken(200)
            } catch (_: java.net.SocketTimeoutException) {
            }
        }
        assertTrue(steps.toString(), steps.any { it.startsWith("timed out waiting for callback after ") })
    }
}
