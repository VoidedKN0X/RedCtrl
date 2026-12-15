package com.vknxworks.redctrl.data.reddit

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.SocketException
import kotlin.coroutines.resume

/**
 * Waits for the browser to come back to [Reddit.REDIRECT_URI] on this phone (127.0.0.1 only, the same address
 * as RedCtrl for Linux, so one Reddit app works for both) and returns the address it asked for. The page it
 * answers with says to go back to the app. Cancelling the coroutine closes the socket.
 */
object RedirectListener {
    /**
     * The page the browser shows. With [back] (an intent: address for this app), it also brings the app to the
     * front by itself and has a button for it: the sign-in finishes there, in the foreground, where Android lets
     * the app use the network.
     */
    private fun page(app: String, msg: String, back: String?) =
        "<!doctype html><meta charset=utf-8><meta name=viewport content='width=device-width'><title>$app</title>" +
            (if (back != null) "<meta http-equiv=refresh content=\"0;url=$back\">" else "") +
            "<body style='font-family:sans-serif;background:#120a10;color:#f6e9f2;display:flex;align-items:center;justify-content:center;height:90vh;text-align:center'>" +
            "<div><h2>$app</h2><p>$msg</p>" +
            (if (back != null) "<p><a href=\"$back\" style='display:inline-block;padding:12px 22px;border-radius:24px;background:#f06cd8;color:#120a10;text-decoration:none;font-weight:600'>$app</a></p>" else "") +
            "</div>"

    /** The redirect address; throws [Problem.PortInUse] or [Problem.TookTooLong]. */
    suspend fun await(app: String, doneMessage: String, port: Int = Reddit.REDIRECT_PORT, timeoutMs: Long = 600_000, back: String? = null): String = withContext(Dispatchers.IO) {
        val server = try {
            ServerSocket(port, 4, InetAddress.getByName("127.0.0.1")).apply { reuseAddress = true }
        } catch (e: IOException) {
            throw Problem.PortInUse()
        }
        server.use { s ->
            withTimeoutOrNull(timeoutMs) {
                suspendCancellableCoroutine { cont ->
                    cont.invokeOnCancellation { runCatching { s.close() } }
                    try {
                        while (true) {
                            val sock = s.accept()
                            sock.use { c ->
                                c.soTimeout = 10_000
                                val buf = ByteArray(8192)
                                val n = runCatching { c.getInputStream().read(buf) }.getOrDefault(0).coerceAtLeast(0)
                                val first = String(buf, 0, n, Charsets.UTF_8).lineSequence().firstOrNull() ?: ""
                                val path = first.split(' ').getOrNull(1) ?: ""
                                val out = c.getOutputStream()
                                if (!path.startsWith("/authorize_callback")) {
                                    out.write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
                                } else {
                                    val body = page(app, doneMessage, back).toByteArray(Charsets.UTF_8)
                                    out.write("HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n".toByteArray())
                                    out.write(body)
                                    out.flush()
                                    cont.resume("http://127.0.0.1:$port" + path)
                                    return@suspendCancellableCoroutine
                                }
                            }
                        }
                    } catch (e: SocketException) {
                        // Closed: cancelled.
                    }
                }
            } ?: throw Problem.TookTooLong()
        }
    }
}
