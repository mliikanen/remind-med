package com.mikonoma.noteparser.engines

import com.mikonoma.noteparser.Connection
import com.mikonoma.noteparser.DirectEngine
import com.mikonoma.noteparser.EngineReply
import com.mikonoma.noteparser.FailureKind
import com.mikonoma.noteparser.Flaw
import com.mikonoma.noteparser.Model
import com.mikonoma.noteparser.Place
import com.mikonoma.noteparser.Price
import com.mikonoma.noteparser.Question
import com.mikonoma.noteparser.Verdict
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withTimeoutOrNull

/** Gemini online, with the app's own account. Returns every failure as a reply. */
fun interface OnlineModel {
    suspend fun ask(question: Question): EngineReply
}

/** The phone's own language model. What it is asked never leaves the phone. */
interface PhoneModel {
    val status: StateFlow<PhoneModelStatus>

    /** Looks up the [status], which can change outside the app. */
    suspend fun refresh()

    /** Until it ends. Only when the user has asked for it, as it is big. */
    suspend fun download()

    /** Returns every failure as a reply. */
    suspend fun ask(question: Question): EngineReply
}

sealed interface PhoneModelStatus {
    /** Not looked up yet. */
    data object Unknown : PhoneModelStatus

    /** This phone can't have it. */
    data object NotPossible : PhoneModelStatus

    data class CanBeDownloaded(val hasFailed: Boolean = false) : PhoneModelStatus

    /** [percent] is null until it is known. */
    data class Downloading(val percent: Int? = null) : PhoneModelStatus

    data object Ready : PhoneModelStatus
}

/**
 * Google's Gemini, online through Firebase AI Logic or on the phone. Its "models" are the two ways of reading, of which the user chooses one.
 * Online comes first when it is allowed, because the phone's model makes more mistakes.
 */
class GoogleGemini(private val online: OnlineModel, private val phone: PhoneModel, private val isSignedIn: () -> Boolean) : DirectEngine {
    override val id = ID
    override val name = "Google Gemini"
    override val models = listOf(AUTOMATIC, ONLY_ON_PHONE)
    override val connection = Connection.AppAccount

    override suspend fun ask(question: Question, model: Model): EngineReply {
        // Anything but this very choice keeps the note on the phone.
        if (model.id != AUTOMATIC.id) return askPhone(question) ?: EngineReply.Failure(FailureKind.NO_PHONE_MODEL)
        if (!isSignedIn()) return askPhone(question) ?: EngineReply.Failure(FailureKind.NOT_SIGNED_IN)
        return when (val reply = withTimeoutOrNull(ONLINE_MS) { online.ask(question) } ?: EngineReply.Failure(FailureKind.TIMED_OUT)) {
            is EngineReply.Text -> reply.copy(place = Place.Online)

            // A weaker model is more likely to get past the checks by luck than to be right.
            is EngineReply.Failure -> if (reply.kind == FailureKind.UNREADABLE) reply else askPhone(question, reply.kind) as? EngineReply.Text ?: reply
        }
    }

    /** Null if the phone has no model. */
    private suspend fun askPhone(question: Question, onlineFailed: FailureKind? = null): EngineReply? {
        if (phone.status.value != PhoneModelStatus.Ready) phone.refresh()
        if (phone.status.value != PhoneModelStatus.Ready) return null
        val reply = phone.ask(question)
        return if (reply is EngineReply.Text) reply.copy(place = Place.Phone(onlineFailed)) else reply
    }

    companion object {
        const val ID = "google-gemini"

        /** So that the phone has time for it too. */
        private const val ONLINE_MS = 20_000L

        /** What our evals say of the two models. The ways of reading below follow from them. */
        val ONLINE_MODEL = Model("gemini-3.8-flash", "Gemini 3.8 Flash", Verdict.TESTED)
        val PHONE_MODEL = Model("gemini-nano", "Gemini Nano", Verdict.NOT_RECOMMENDED, flaw = Flaw.WRONG_DAYS)
        private val FREE = Price(0.0, 0.0)

        /** It can use the phone's model too, so it is only as good as the worse one. */
        val AUTOMATIC = listOf(ONLINE_MODEL, PHONE_MODEL).maxBy { it.verdict }.run { Model("automatic", "Automatic", verdict, FREE, flaw = flaw) }
        val ONLY_ON_PHONE = Model("phone", "Only on this phone", PHONE_MODEL.verdict, FREE, flaw = PHONE_MODEL.flaw)

        /** The phone's model gets the answer's format as text. What doesn't follow it is refused by the same checks as every answer. */
        fun promptForPhone(question: Question) = """${question.instructions}

Answer with one JSON object and nothing else, by this schema. It always has every field:
${question.schema}

The text to read:
"""
    }
}
