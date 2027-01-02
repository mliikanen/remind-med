package com.mikonoma.remindmed.meds

import com.mikonoma.noteparser.FailureKind
import com.mikonoma.noteparser.Place
import com.mikonoma.noteparser.Suggestion
import com.mikonoma.remindmed.labels.ScannedLabel
import com.mikonoma.remindmed.notes.Connecting
import com.mikonoma.remindmed.notes.DraftChange
import com.mikonoma.remindmed.notes.EngineItem
import com.mikonoma.remindmed.notes.changesFrom
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import org.fuusio.kide.presentation.SideEffect
import org.fuusio.kide.presentation.ViewIntent
import org.fuusio.kide.presentation.ViewState
import java.io.File
import java.time.LocalDate

/** Kept when Android ends the process, except for what is worked out from the other meds. */
@Serializable
data class MedFormState(
    /** What the user has entered. Null until the med is known. */
    val draft: MedDraft? = null,
    /** What it was when the form opened. */
    val original: MedDraft? = null,
    val isAskingToDiscard: Boolean = false,
    val hasTriedToSave: Boolean = false,
    /** How filling in from the note went, until the user changes the form. */
    val fillIn: FillIn? = null,
    /** What was read from a label, until the user changes the form. */
    val scan: Scan? = null,
    /** What the user is shown to check, until they turn to it. */
    val highlights: Highlights = Highlights(),
    /** The user asked to fill in and is connecting or choosing a model first. Filling in goes on by itself when that is done. */
    val settingUp: SettingUp? = null,
    /** Waiting for the engine. A request isn't repeated by itself, so this isn't kept. */
    @Transient val isFillingIn: Boolean = false,
    /** Reading the photo of a label. */
    @Transient val isScanning: Boolean = false,
    /** The service that the note would go to, or null if the user has to choose one first. */
    @Transient val service: EngineItem? = null,
    /** All that the user can choose from. */
    @Transient val services: List<EngineItem> = emptyList(),
    @Transient val connecting: Connecting.Progress = Connecting.Progress.None,
    @Transient val today: LocalDate? = null,
    /** It can't be saved, as the account has a newer version of it than this app can read. */
    @Transient val needsUpdate: Boolean = false,
    /** When each time would ring, by its ID. Null while the days or times don't make sense yet. */
    @Transient val proposals: Map<String, Proposal>? = null,
) : ViewState {
    val hasEdits get() = draft != original

    /** What was filled in, or null if nothing was. */
    val changes: List<DraftChange>? get() = (fillIn as? FillIn.Done)?.let { draft?.changesFrom(it.before, it.hadOwnTimes) }

    /** What is missing shows once the user tries to save. */
    val problems get() = if (hasTriedToSave) draft?.problems.orEmpty() else emptySet()
}

/**
 * What has to happen before filling in goes on. It is compared with what was there, as Android can end the process meanwhile: the note must
 * not go to the model that the user is replacing.
 */
@Serializable
sealed interface SettingUp {
    fun isDone(service: EngineItem): Boolean

    /** A key, or another one than [before], of which this is the ending. */
    @Serializable
    data class Connection(val before: String?) : SettingUp {
        override fun isDone(service: EngineItem) = service.isConnected && service.keyEnding != before
    }

    /** A model, or another one than [before], of which this is the ID. */
    @Serializable
    data class Model(val before: String?) : SettingUp {
        override fun isDone(service: EngineItem) = service.isConnected && service.model != null && service.model.id != before
    }
}

@Serializable
sealed interface FillIn {
    /** [before] and its [highlights] are what undoing returns to. [place] is null if the service reads in only one. */
    @Serializable
    data class Done(val before: MedDraft, val hadOwnTimes: Boolean, val highlights: Highlights, val place: Place? = null) : FillIn

    /** The note describes something that the app can't set up. */
    @Serializable
    data class NotPossible(val reason: Suggestion.None) : FillIn

    @Serializable
    data class Failed(val kind: FailureKind) : FillIn

    /** There is no service, or several and none is chosen. */
    @Serializable
    data object NoService : FillIn

    /** Says what will be sent and to whom before the user connects. */
    @Serializable
    data object NeedsConnecting : FillIn
}

@Serializable
sealed interface Scan {
    /** [before] and its [highlights] are what undoing returns to. */
    @Serializable
    data class Done(val before: MedDraft, val highlights: Highlights, val label: ScannedLabel) : Scan {
        val isNameFilledIn get() = label.med != null && before.name.isBlank()

        val hasChanges get() = isNameFilledIn || (label.instructions ?: before.note) != before.note

        /** The label is for this med, and the form is called something else. */
        val otherMed get() = label.med?.takeIf { before.name.isNotBlank() && !before.name.trim().equals(it, ignoreCase = true) }
    }

    /** Neither instructions nor a med. */
    @Serializable
    data object NothingFound : Scan
}

sealed interface MedFormIntent : ViewIntent {
    /** The screen is shown, and what Android kept of it is restored. */
    data object Show : MedFormIntent
    data class Change(val draft: MedDraft) : MedFormIntent
    data object Save : MedFormIntent

    /** Takes a photo of a pharmacy's sticker or a package. */
    data object ScanLabel : MedFormIntent

    /** The camera is done, and [isTaken] if it has a photo. */
    data class Photographed(val isTaken: Boolean) : MedFormIntent

    /** The photo is read. Null if nothing on it was of use. */
    data class Scanned(val label: ScannedLabel?) : MedFormIntent
    data object UndoScan : MedFormIntent

    /** The user has seen what was read. */
    data object CloseScan : MedFormIntent

    /** Sends the note to the service, or first helps to set that up. */
    data object FillInFromNote : MedFormIntent

    /** Something about the service changed, which may be what filling in was waiting for. */
    data object ContinueFillIn : MedFormIntent
    data object Connect : MedFormIntent

    /** Between several services. Filling in then goes on with that one. */
    data class ChooseService(val id: String) : MedFormIntent
    data object ChooseModel : MedFormIntent
    data object CancelFillIn : MedFormIntent
    data object UndoFillIn : MedFormIntent

    /** The user tapped these [values], or moved the focus there. */
    data class TurnTo(val values: Highlights) : MedFormIntent

    /** The user has seen what was filled in. */
    data object GotIt : MedFormIntent
    data object OpenSettings : MedFormIntent

    /** Asks first if there are edits. */
    data object Leave : MedFormIntent
    data object KeepEditing : MedFormIntent
    data object Discard : MedFormIntent
}

sealed interface MedFormEffect : SideEffect {
    data object Close : MedFormEffect
    data object ShowSettings : MedFormEffect
    data object ShowModels : MedFormEffect

    /** With the phone's camera app, into [file]. */
    data class TakePhoto(val file: File) : MedFormEffect

    /** In the browser. */
    data class OpenPage(val url: String) : MedFormEffect {
        // The address has the sign-in's state.
        override fun toString() = "OpenPage"
    }
}
