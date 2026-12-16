package com.azimulkabir.actua.data.network

import java.io.Closeable
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/**
 * Localized text for the one-shot browser page shown after Actual's OpenID callback. Injected by
 * the caller from string resources; values are escaped before being written into the HTML.
 */
data class OidcCallbackPageText(
    val languageTag: String,
    val completionTitle: String,
    val completionMessage: String,
    val returnToApp: String,
    val callbackErrorTitle: String,
    val callbackErrorMessage: String,
) {
    companion object {
        fun english() = OidcCallbackPageText(
            languageTag = "en",
            completionTitle = "Sign-in complete",
            completionMessage = "You are signed in to Groschen.",
            returnToApp = "Return to Groschen",
            callbackErrorTitle = "Sign-in could not be completed",
            callbackErrorMessage = "The callback did not contain an Actual session token. Return to Groschen and try again.",
        )
    }
}

/**
 * Small one-shot loopback HTTP listener used only while the user completes Actual's OpenID flow.
 *
 * Actual accepts localhost as a return URL and redirects to /openid-cb?token=... after the provider
 * callback. Binding only to the loopback interface keeps the callback unreachable from the LAN.
 */
class OidcCallbackServer(
    private val pageText: OidcCallbackPageText = OidcCallbackPageText.english(),
    private val onEvent: (String) -> Unit = {},
) : Closeable {
    private val serverSocket = ServerSocket().apply {
        reuseAddress = true
        bind(InetSocketAddress(InetAddress.getLoopbackAddress(), 0))
    }

    private val startedAt = System.currentTimeMillis()

    // Diagnostics (#1919): fixed step names and elapsed times only, never the port, path or token.
    private fun emit(step: String) {
        runCatching { onEvent(step) }
    }

    private fun elapsed(): String = "${System.currentTimeMillis() - startedAt} ms"

    init {
        emit("callback listener started")
    }

    val returnUrl: String
        get() = "http://localhost:${serverSocket.localPort}"

    val isClosed: Boolean
        get() = serverSocket.isClosed

    fun awaitToken(timeoutMillis: Int = DEFAULT_TIMEOUT_MILLIS): String {
        val deadline = System.currentTimeMillis() + timeoutMillis
        while (!serverSocket.isClosed) {
            val remaining = (deadline - System.currentTimeMillis()).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            if (remaining <= 0) {
                emit("timed out waiting for callback after ${elapsed()}")
                throw SocketTimeoutException("OpenID sign-in timed out.")
            }
            serverSocket.soTimeout = remaining

            val socket = try {
                serverSocket.accept()
            } catch (timeout: SocketTimeoutException) {
                emit("timed out waiting for callback after ${elapsed()}")
                throw timeout
            }
            emit("connection accepted after ${elapsed()}")
            // Browsers open speculative sockets that never send a request; without a read timeout
            // one of them would block this single-threaded loop and starve the real callback.
            socket.soTimeout = CLIENT_READ_TIMEOUT_MILLIS
            val token = try {
                socket.use { client -> handleClient(client) }
            } catch (ignored: IOException) {
                emit(
                    if (ignored is SocketTimeoutException) "connection sent no request"
                    else "connection reset before request",
                )
                null
            }
            if (token != null) return token
        }
        throw IllegalStateException("OpenID callback listener was closed.")
    }

    private fun handleClient(client: Socket): String? {
        val reader = client.getInputStream().bufferedReader()
        val requestLine = reader.readLine().orEmpty()
        while (true) {
            val line = reader.readLine() ?: break
            if (line.isEmpty()) break
        }

        val target = requestLine.split(' ').getOrNull(1).orEmpty()
        val token = tokenFromTarget(target)
        if (token != null) {
            emit("token received after ${elapsed()}")
            writeAppRedirect(client)
            emit("redirect to app sent")
            return token
        }

        emit(
            if (target.substringBefore('?').trimEnd('/').endsWith("/openid-cb")) "callback had no token"
            else "request for another path",
        )
        writeResponse(client, 400, pageText.callbackErrorTitle, pageText.callbackErrorMessage)
        return null
    }

    override fun close() {
        runCatching { serverSocket.close() }
    }

    private fun tokenFromTarget(target: String): String? {
        if (!target.substringBefore('?').trimEnd('/').endsWith("/openid-cb")) return null
        val rawQuery = target.substringAfter('?', "")
        return rawQuery.split('&')
            .mapNotNull { part ->
                val pieces = part.split('=', limit = 2)
                if (pieces.size == 2) {
                    URLDecoder.decode(pieces[0], StandardCharsets.UTF_8.name()) to
                        URLDecoder.decode(pieces[1], StandardCharsets.UTF_8.name())
                } else null
            }
            .firstOrNull { it.first == "token" }
            ?.second
            ?.takeIf(String::isNotBlank)
    }

    private fun writeResponse(
        socket: Socket,
        status: Int,
        title: String,
        message: String,
    ) {
        val reason = if (status == 200) "OK" else "Bad Request"
        val escapedLanguageTag = pageText.languageTag.escapeHtml()
        val escapedTitle = title.escapeHtml()
        val escapedMessage = message.escapeHtml()
        val body = """
            <!doctype html>
            <html lang="$escapedLanguageTag">
              <head>
                <meta charset="utf-8">
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <title>$escapedTitle</title>
              </head>
              <body style="font-family:sans-serif;max-width:36rem;margin:4rem auto;padding:0 1.25rem;line-height:1.5">
                <h2>$escapedTitle</h2>
                <p>$escapedMessage</p>
              </body>
            </html>
        """.trimIndent()
        val bytes = body.toByteArray(StandardCharsets.UTF_8)
        socket.getOutputStream().bufferedWriter(StandardCharsets.UTF_8).use { writer ->
            writer.write("HTTP/1.1 $status $reason\r\n")
            writer.write("Content-Type: text/html; charset=utf-8\r\n")
            writer.write("Content-Length: ${bytes.size}\r\n")
            writer.write("Connection: close\r\n")
            writer.write("Cache-Control: no-store\r\n")
            writer.write("\r\n")
            writer.write(body)
            writer.flush()
        }
    }

    private fun writeAppRedirect(socket: Socket) {
        val escapedLanguageTag = pageText.languageTag.escapeHtml()
        val escapedTitle = pageText.completionTitle.escapeHtml()
        val escapedMessage = pageText.completionMessage.escapeHtml()
        val escapedReturnToApp = pageText.returnToApp.escapeHtml()
        val body = """
            <!doctype html>
            <html lang="$escapedLanguageTag">
              <head>
                <meta charset="utf-8">
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <title>$escapedTitle</title>
              </head>
              <body style="font-family:sans-serif;max-width:36rem;margin:4rem auto;padding:0 1.25rem;line-height:1.5">
                <h2>$escapedTitle</h2>
                <p>$escapedMessage</p>
                <p><a href="$APP_RETURN_URL">$escapedReturnToApp</a></p>
              </body>
            </html>
        """.trimIndent()
        val bytes = body.toByteArray(StandardCharsets.UTF_8)
        socket.getOutputStream().use { output ->
            output.write("HTTP/1.1 302 Found\r\n".toByteArray(StandardCharsets.US_ASCII))
            output.write("Location: $APP_RETURN_URL\r\n".toByteArray(StandardCharsets.US_ASCII))
            output.write("Content-Type: text/html; charset=utf-8\r\n".toByteArray(StandardCharsets.US_ASCII))
            output.write("Content-Length: ${bytes.size}\r\n".toByteArray(StandardCharsets.US_ASCII))
            output.write("Connection: close\r\n".toByteArray(StandardCharsets.US_ASCII))
            output.write("Cache-Control: no-store\r\n\r\n".toByteArray(StandardCharsets.US_ASCII))
            output.write(bytes)
            output.flush()
        }
    }

    companion object {
        private const val APP_RETURN_URL = "groschen://oidc-complete"
        private const val CLIENT_READ_TIMEOUT_MILLIS = 1_500
        private const val DEFAULT_TIMEOUT_MILLIS = 5 * 60 * 1000
    }
}

private fun String.escapeHtml(): String = buildString(length) {
    this@escapeHtml.forEach { character ->
        append(when (character) {
            '&' -> "&amp;"
            '<' -> "&lt;"
            '>' -> "&gt;"
            '"' -> "&quot;"
            '\'' -> "&#39;"
            else -> character
        })
    }
}
