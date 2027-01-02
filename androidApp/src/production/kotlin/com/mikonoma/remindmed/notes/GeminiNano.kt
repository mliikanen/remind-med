package com.mikonoma.remindmed.notes

import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.GenAiException
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import com.mikonoma.noteparser.EngineReply
import com.mikonoma.noteparser.FailureKind
import com.mikonoma.noteparser.Question
import com.mikonoma.noteparser.engines.GoogleGemini
import com.mikonoma.noteparser.engines.PhoneModel
import com.mikonoma.noteparser.engines.PhoneModelStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch

fun phoneModel(): PhoneModel = GeminiNano()

/** Gemini Nano, which Android has for all apps on phones that can run it. It answers only while the app is open. */
private class GeminiNano : PhoneModel {
    private val client by lazy { Generation.getClient() }
    override val status = MutableStateFlow<PhoneModelStatus>(PhoneModelStatus.Unknown)

    /** This app's own download, which shows how it goes. */
    private var isDownloading = false

    override suspend fun refresh() {
        if (isDownloading) return
        status.value = try {
            when (client.checkStatus()) {
                FeatureStatus.AVAILABLE -> PhoneModelStatus.Ready
                FeatureStatus.DOWNLOADING -> PhoneModelStatus.Downloading()
                FeatureStatus.DOWNLOADABLE -> PhoneModelStatus.CanBeDownloaded()
                else -> PhoneModelStatus.NotPossible
            }
        } catch (_: GenAiException) {
            PhoneModelStatus.NotPossible
        }
    }

    override suspend fun download() {
        var size = 0L
        isDownloading = true
        status.value = PhoneModelStatus.Downloading()
        try {
            client.download().catch { emit(DownloadStatus.DownloadFailed(it as? GenAiException ?: throw it)) }.collect { progress ->
                if (progress is DownloadStatus.DownloadStarted) size = progress.bytesToDownload
                status.value = progress.toStatus(size)
            }
        } finally {
            isDownloading = false
        }
    }

    private fun DownloadStatus.toStatus(size: Long) = when (this) {
        is DownloadStatus.DownloadStarted -> PhoneModelStatus.Downloading()

        is DownloadStatus.DownloadProgress ->
            PhoneModelStatus.Downloading(if (size > 0) (totalBytesDownloaded * PERCENT / size).toInt().coerceIn(0, PERCENT) else null)

        is DownloadStatus.DownloadFailed -> PhoneModelStatus.CanBeDownloaded(hasFailed = true)

        is DownloadStatus.DownloadCompleted -> PhoneModelStatus.Ready
    }

    override suspend fun ask(question: Question): EngineReply = try {
        val request = generateContentRequest(TextPart(GoogleGemini.promptForPhone(question) + question.note)) {
            temperature = 0f
            maxOutputTokens = MAX_TOKENS
        }
        val text = client.generateContent(request).candidates.firstOrNull()?.text.orEmpty()
        jsonIn(text)?.let { EngineReply.Text(it) } ?: EngineReply.Failure(FailureKind.UNREADABLE)
    } catch (e: GenAiException) {
        EngineReply.Failure(if (e.errorCode == GenAiException.ErrorCode.BUSY) FailureKind.TOO_MANY_REQUESTS else FailureKind.OTHER)
    }

    private companion object {
        const val PERCENT = 100

        /** Room for the answer, which is at most about half of this. */
        const val MAX_TOKENS = 1000
    }
}

/** The model may put its answer in a block of code. Null if there is none, or it was cut off. */
internal fun jsonIn(text: String): String? {
    val (start, end) = text.indexOf('{') to text.lastIndexOf('}')
    return if (start in 0..<end) text.substring(start, end + 1) else null
}
