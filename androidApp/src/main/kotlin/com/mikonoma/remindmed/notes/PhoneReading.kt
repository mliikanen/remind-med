package com.mikonoma.remindmed.notes

import com.mikonoma.noteparser.engines.PhoneModel
import com.mikonoma.noteparser.engines.PhoneModelStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** The phone's own language model, for the screens. [scope] lives longer than they do, as the model is big. */
class PhoneReading(private val model: PhoneModel, private val scope: CoroutineScope) {
    val status: StateFlow<PhoneModelStatus> get() = model.status

    suspend fun refresh() = model.refresh()

    /** Only when the user asks for it. */
    fun download() {
        if (status.value is PhoneModelStatus.CanBeDownloaded) scope.launch { model.download() }
    }
}
