package com.mikonoma.remindmed.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import kotlin.time.Duration.Companion.seconds

/** Keeps the picture of whoever is signed in, so that it is fetched only once. */
class AccountPhotos(private val folder: File, private val fetch: suspend (String) -> ByteArray) {
    /** Null until it has been fetched. */
    fun saved(address: String?): File? = address?.let(::file)?.takeIf { it.exists() }

    /** Fetches the picture at [address] if it isn't here yet, and deletes any other. Without a connection it is fetched at the next start. */
    suspend fun keepOnly(address: String?) {
        val photo = address?.let(::file)
        folder.listFiles()?.filter { it != photo }?.forEach { it.delete() }
        if (photo == null || photo.exists()) return
        try {
            val bytes = fetch(address)
            folder.mkdirs()
            // Never half written under its own name.
            val part = File(folder, "part")
            part.writeBytes(bytes)
            part.renameTo(photo)
        } catch (_: IOException) {
            // The initial is shown instead.
        }
    }

    private fun file(address: String) = File(folder, address.hashCode().toUInt().toString())
}

private const val LARGEST = 1_000_000
private val PATIENCE = 10.seconds

suspend fun fetchPhoto(address: String): ByteArray = withContext(Dispatchers.IO) {
    val connection = URI(address).toURL().openConnection() as HttpURLConnection
    connection.connectTimeout = PATIENCE.inWholeMilliseconds.toInt()
    connection.readTimeout = PATIENCE.inWholeMilliseconds.toInt()
    try {
        if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IOException("The picture's server answered ${connection.responseCode}")
        connection.inputStream.use { it.readNBytes(LARGEST) }
    } finally {
        connection.disconnect()
    }
}
