package com.mikonoma.remindmed.labels

import com.mikonoma.remindmed.TestApp
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import java.io.File
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LabelReaderTest {
    @get:Rule
    val app = TestApp()

    private val photos get() = app.photos.list().orEmpty().toList()

    private fun read(lines: List<TextLine>) = runBlocking {
        app.labels.newPhoto().writeText("photo")
        app.onPhoto = { lines }
        app.labels.read()
    }

    @Test
    fun `the pack number gives the name, if the label has it or the ingredient too`() {
        val known = ScannedLabel("1 tabletti", "Testamed 20 mg")
        assertEquals(known, read(sticker("1 tabletti")))
        assertEquals(known, read(sticker("1 tabletti", ingredient = "TÉSTAMED")))
        // As text recognition misreads a letter.
        assertEquals(known, read(sticker("1 tabletti", ingredient = "Tcstamiini")))
        assertEquals(ScannedLabel(null, "Testamed 20 mg"), read(packageOfTestamed))
    }

    @Test
    fun `a misread or unknown number names no med`() {
        // The number is Otherol's.
        assertEquals(ScannedLabel("1 tabletti", null), read(sticker("1 tabletti", number = "12 34 57")))
        assertEquals(ScannedLabel("1 tabletti", null), read(sticker("1 tabletti", number = "99 99 99")))
        assertEquals(ScannedLabel("1 tabletti", null), read(sticker("1 tabletti", ingredient = "")))
    }

    @Test
    fun `a photo without anything of use gives nothing`() {
        assertNull(read(emptyList()))
        assertNull(read(listOf(line("Esimerkkikatu 1", 0, 0))))
    }

    @Test
    fun `the photo is deleted once it is read, also when that fails or is cancelled`() = runBlocking {
        read(sticker("1 tabletti"))
        assertEquals(emptyList(), photos)

        app.labels.newPhoto().writeText("photo")
        app.onPhoto = { throw IOException("Not a photo") }
        assertNull(app.labels.read())
        assertEquals(emptyList(), photos)

        app.labels.newPhoto().writeText("photo")
        app.onPhoto = { CompletableDeferred<List<TextLine>>().await() }
        val reading = launch(start = CoroutineStart.UNDISPATCHED) { app.labels.read() }
        assertEquals(1, photos.size)
        reading.cancel()
        reading.join()
        assertEquals(emptyList(), photos)
    }

    @Test
    fun `a photo that nothing waits for is deleted, and one that is missing gives nothing`() = runBlocking {
        app.labels.newPhoto().writeText("photo")
        app.labels.discardPhotos()
        assertEquals(emptyList(), photos)
        assertNull(app.labels.read())
    }

    @Test
    fun `the app's own register can be read`() {
        val register = MedRegister { File("src/main/assets/med-register.tsv").inputStream() }
        assertEquals("Kefalex 500 mg", register.find("163048")?.fullName)
        assertNull(register.find("16304"))
        assertNull(register.find(""))
        assertNull(register.find("000000"))
        assertEquals(true, register.asOf().year >= 2027)
    }
}
