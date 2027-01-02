package com.mikonoma.remindmed.notes

import com.mikonoma.noteparser.EngineReply
import com.mikonoma.noteparser.FailureKind
import com.mikonoma.noteparser.Question
import com.mikonoma.noteparser.engines.OnlineModel
import com.mikonoma.noteparser.engines.PhoneModel
import com.mikonoma.noteparser.engines.PhoneModelStatus
import com.mikonoma.remindmed.scriptedAnswer
import kotlinx.coroutines.flow.MutableStateFlow

/** Has no connection for a note with "offline" in it. */
fun onlineModel() = OnlineModel {
    if ("offline" in it.note) EngineReply.Failure(FailureKind.NO_CONNECTION) else EngineReply.Text(scriptedAnswer(it.note))
}

fun phoneModel(): PhoneModel = ScriptedPhoneModel()

/** Has to be downloaded first, which takes no time. */
private class ScriptedPhoneModel : PhoneModel {
    override val status = MutableStateFlow<PhoneModelStatus>(PhoneModelStatus.Unknown)

    override suspend fun refresh() {
        if (status.value == PhoneModelStatus.Unknown) status.value = PhoneModelStatus.CanBeDownloaded()
    }

    override suspend fun download() {
        status.value = PhoneModelStatus.Ready
    }

    override suspend fun ask(question: Question) = EngineReply.Text(scriptedAnswer(question.note))
}
