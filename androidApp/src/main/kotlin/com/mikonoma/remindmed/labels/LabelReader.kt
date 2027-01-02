package com.mikonoma.remindmed.labels

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** What a label says: its [instructions], and the [med] that its pack number means. Null is what couldn't be told. */
@Serializable
data class ScannedLabel(val instructions: String?, val med: String?)

/** Reads the text on a photo, on the phone. */
fun interface TextRecognizer {
    /** @throws IOException if the photo can't be read. */
    suspend fun read(photo: File): List<TextLine>
}

/** Reads labels from photos, which are in [directory] only until they are read. Nothing else of a label's text leaves it. */
class LabelReader(
    private val directory: File,
    private val recognizer: TextRecognizer,
    private val register: MedRegister,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /** Always the same, so that a photo is found also if Android ended the process while it was taken. */
    private val taken = File(directory, "label.jpg")

    private val reading: MutableSet<File> = ConcurrentHashMap.newKeySet()

    /** Where the camera is to save the photo. */
    suspend fun newPhoto(): File = withContext(dispatcher) {
        directory.mkdirs()
        taken.apply { delete() }
    }

    /** Reads the photo that was taken and deletes it. Null if it has neither instructions nor a med that is known. */
    suspend fun read(): ScannedLabel? = withContext(dispatcher) {
        // Otherwise deleting it could hit a newer one.
        val photo = File(directory, "${UUID.randomUUID()}.jpg")
        reading += photo
        try {
            if (taken.renameTo(photo)) toLabel(recognizer.read(photo)) else null
        } catch (_: IOException) {
            null
        } finally {
            photo.delete()
            reading -= photo
        }
    }

    /**
     * Deletes the photos that nobody needs, such as one that was being read when Android ended the process. One that the camera has just
     * taken is kept if a form [isWaiting] for it.
     */
    suspend fun discardPhotos(isWaiting: Boolean = false) {
        withContext(dispatcher) { directory.listFiles()?.filter { it !in reading && !(isWaiting && it == taken) }?.forEach { it.delete() } }
    }

    suspend fun registerDate(): LocalDate = withContext(dispatcher) { register.asOf() }

    private fun toLabel(lines: List<TextLine>): ScannedLabel? {
        val text = parseLabel(lines)
        val med = text.packs.firstNotNullOfOrNull { pack -> register.find(pack, text.words) }
        return ScannedLabel(text.instructions, med?.fullName).takeIf { it.instructions != null || it.med != null }
    }
}
