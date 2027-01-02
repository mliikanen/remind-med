package com.mikonoma.remindmed.labels

import android.graphics.ImageDecoder
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File
import java.io.IOException
import java.util.concurrent.ExecutionException

/** With Google's ML Kit, whose model for Latin letters is in the app. It sends statistics about its use, which the settings tell. */
class MlKitRecognizer : TextRecognizer {
    override suspend fun read(photo: File): List<TextLine> {
        // Turned the right way up, and small enough for the memory also from a camera with the most pixels.
        val image = ImageDecoder.decodeBitmap(ImageDecoder.createSource(photo)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetSampleSize(Math.ceilDiv(maxOf(info.size.width, info.size.height), LONGEST_SIDE))
        }
        return TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).use { client ->
            try {
                Tasks.await(client.process(InputImage.fromBitmap(image, 0))).textBlocks.flatMap { it.lines }.mapNotNull { it.toLine() }
            } catch (e: ExecutionException) {
                throw IOException(e)
            }
        }
    }

    private fun Text.Line.toLine() = cornerPoints?.let { corners -> TextLine(text, corners.map { Corner(it.x.toFloat(), it.y.toFloat()) }) }

    private companion object {
        const val LONGEST_SIDE = 4200
    }
}
