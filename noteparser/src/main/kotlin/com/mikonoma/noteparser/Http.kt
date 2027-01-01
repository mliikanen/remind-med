package com.mikonoma.noteparser

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Sends a request, or throws an [IOException]. */
fun interface Http {
    suspend fun send(request: HttpRequest): HttpResponse
}

/** Only encrypted, and without following redirects, so that a key can't end up anywhere else. */
class EncryptedHttp internal constructor(private val isAllowed: (URL) -> Boolean) : Http {
    constructor() : this({ it.protocol == "https" })

    override suspend fun send(request: HttpRequest): HttpResponse {
        val url = URL(request.url)
        require(isAllowed(url)) { "Not encrypted: ${url.host}" }
        // A blocked thread can't be cancelled, so cancelling leaves it behind and closes its connection.
        return suspendCancellableCoroutine { waiting ->
            val connection = url.openConnection() as HttpURLConnection
            val background = CoroutineScope(Dispatchers.IO)
            waiting.invokeOnCancellation { background.launch { connection.disconnect() } }
            background.launch {
                try {
                    val response = connection.exchange(request)
                    waiting.resume(response)
                } catch (e: IOException) {
                    waiting.resumeWithException(e)
                } finally {
                    connection.disconnect()
                }
            }
        }
    }

    private fun HttpURLConnection.exchange(request: HttpRequest): HttpResponse {
        instanceFollowRedirects = false
        connectTimeout = TIMEOUT_MS
        readTimeout = TIMEOUT_MS
        useCaches = false
        request.headers.forEach { (name, value) -> setRequestProperty(name, value) }
        request.body?.toByteArray()?.let { body ->
            requestMethod = "POST"
            doOutput = true
            // Also keeps Java from sending the request again by itself.
            setFixedLengthStreamingMode(body.size)
            setRequestProperty("Content-Type", "application/json")
            outputStream.use { it.write(body) }
        }
        val status = responseCode
        val stream = if (status < HttpURLConnection.HTTP_BAD_REQUEST) inputStream else errorStream
        return HttpResponse(status, stream?.use { it.readLimited(request.maxBytes) }.orEmpty())
    }

    private fun InputStream.readLimited(maxBytes: Int): String {
        val bytes = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val count = read(buffer)
            if (count < 0) return bytes.toString("UTF-8")
            bytes.write(buffer, 0, count)
            if (bytes.size() > maxBytes) throw IOException("The response is too long")
        }
    }

    private companion object {
        const val TIMEOUT_MS = 30_000
    }
}
