package com.mikonoma.remindmed.meds

import com.mikonoma.noteparser.FailureKind
import com.mikonoma.noteparser.Place
import com.mikonoma.noteparser.Reading
import com.mikonoma.noteparser.Suggestion
import com.mikonoma.remindmed.Reminders
import com.mikonoma.remindmed.labels.LabelReader
import com.mikonoma.remindmed.labels.ScannedLabel
import com.mikonoma.remindmed.notes.Connecting
import com.mikonoma.remindmed.notes.EngineSettings
import com.mikonoma.remindmed.notes.NoteReader
import com.mikonoma.remindmed.notes.filledIn
import com.mikonoma.remindmed.notes.hasOtherTimesThan
import com.mikonoma.remindmed.reminder.MedId
import org.fuusio.kide.presentation.Action
import org.fuusio.kide.presentation.PresentationProcessor
import org.fuusio.kide.presentation.async
import org.fuusio.kide.presentation.composite
import org.fuusio.kide.presentation.reduce
import org.fuusio.kide.presentation.sideEffect

/** The form of [med], or of a new one if it is null. */
class MedFormProcessor(
    private val med: MedId?,
    private val reminders: Reminders,
    private val notes: NoteReader,
    private val settings: EngineSettings,
    private val connecting: Connecting,
    private val labels: LabelReader,
) : PresentationProcessor<MedFormIntent, MedFormState, MedFormEffect>(MedFormState()) {

    private var latest: Overview? = null

    override suspend fun map(intent: MedFormIntent): Action<MedFormState, MedFormEffect>? = when (intent) {
        MedFormIntent.Show -> {
            // Not earlier: a restored state would replace what was observed by then.
            if (!isObserving(OVERVIEW)) observeAll()
            null
        }

        // Tapping the choice that is chosen already changes nothing, and filling in can still be undone.
        is MedFormIntent.Change -> if (intent.draft == state.draft) null else change(intent.draft)

        MedFormIntent.Save -> save()

        MedFormIntent.ScanLabel -> labels.newPhoto().let { file -> sideEffect { MedFormEffect.TakePhoto(file) } }

        is MedFormIntent.Photographed -> if (intent.isTaken) {
            readPhoto
        } else {
            labels.discardPhotos()
            null
        }

        is MedFormIntent.Scanned -> scanned(intent.label)

        MedFormIntent.UndoScan -> undoScan

        MedFormIntent.CloseScan -> reduce { copy(scan = null) }

        MedFormIntent.FillInFromNote -> fillIn()

        MedFormIntent.ContinueFillIn -> if (state.service?.let { state.settingUp?.isDone(it) } == true) fillIn() else null

        MedFormIntent.Connect -> connect()

        is MedFormIntent.ChooseService -> {
            settings.choose(intent.id)
            fillIn()
        }

        MedFormIntent.ChooseModel -> chooseModel

        MedFormIntent.CancelFillIn -> cancelFillIn

        MedFormIntent.UndoFillIn -> undoFillIn

        is MedFormIntent.TurnTo -> reduce { copy(highlights = highlights - intent.values) }

        MedFormIntent.GotIt -> reduce { copy(highlights = Highlights(), fillIn = null) }

        MedFormIntent.OpenSettings -> composite(reduce { copy(settingUp = null) }, sideEffect { MedFormEffect.ShowSettings })

        MedFormIntent.Leave -> if (state.hasEdits) reduce { copy(isAskingToDiscard = true) } else close

        MedFormIntent.KeepEditing -> reduce { copy(isAskingToDiscard = false) }

        MedFormIntent.Discard -> composite(reduce { copy(isAskingToDiscard = false) }, close)
    }

    private val close = sideEffect<MedFormState, MedFormEffect> { MedFormEffect.Close }

    private val chooseModel =
        composite(
            reduce {
                copy(settingUp = SettingUp.Model(service?.model?.id), fillIn = null)
            },
            sideEffect<MedFormState, MedFormEffect> { MedFormEffect.ShowModels },
        )

    private val undoFillIn = reduce<MedFormState> {
        (fillIn as? FillIn.Done)?.let { copy(draft = it.before, highlights = it.highlights, fillIn = null).proposing() } ?: this
    }

    /** Takes the place of the request, which cancels it. */
    private val cancelFillIn = async<MedFormState>(FILL_IN) { reduce { copy(isFillingIn = false) } }

    private val readPhoto = async<MedFormState>(SCAN) {
        reduce { copy(isScanning = true, scan = null) }
        dispatch(MedFormIntent.Scanned(labels.read()))
    }

    /** Like a change by the user, but it can be undone. */
    private suspend fun scanned(label: ScannedLabel?): Action<MedFormState, MedFormEffect> {
        val (before, highlights) = state.draft to state.highlights
        if (label == null || before == null) return reduce { copy(isScanning = false, scan = Scan.NothingFound) }
        val draft = before.copy(name = before.name.ifBlank { label.med.orEmpty() }, note = label.instructions ?: before.note)
        return change(draft) { copy(isScanning = false, scan = Scan.Done(before, highlights, label)) }
    }

    private val undoScan = reduce<MedFormState> {
        (scan as? Scan.Done)?.let { copy(draft = it.before, highlights = it.highlights, scan = null, fillIn = null, settingUp = null).proposing() } ?: this
    }

    private suspend fun change(draft: MedDraft, then: MedFormState.() -> MedFormState = { this }): Action<MedFormState, MedFormEffect> {
        // What is asked about would be another note.
        val isOutOfDate = state.isFillingIn && state.draft?.note != draft.note
        val change = reduce<MedFormState> {
            val highlights = this.draft?.let { highlights.changed(before = it, after = draft) } ?: highlights
            copy(draft = draft, highlights = highlights, fillIn = null, settingUp = null, scan = null).proposing().then()
        }
        return if (isOutOfDate) composite(change, cancelFillIn, cancellationKey = FILL_IN) else change
    }

    private suspend fun fillIn(): Action<MedFormState, MedFormEffect>? {
        val note = state.draft?.note?.takeIf { it.isNotBlank() } ?: return null
        val service = settings.current().current
        return when {
            service == null -> reduce { copy(fillIn = FillIn.NoService) }
            !service.isConnected -> reduce { copy(fillIn = FillIn.NeedsConnecting) }
            service.model == null -> chooseModel
            else -> read(note)
        }
    }

    /** What comes of it arrives through the settings, as the user is in the browser meanwhile. */
    private suspend fun connect(): Action<MedFormState, MedFormEffect>? {
        val service = settings.current().current ?: return null
        if (service.usesAppAccount) return chooseModel
        val page = connecting.start(service) ?: return sideEffect { MedFormEffect.ShowSettings }
        return composite(reduce { copy(settingUp = SettingUp.Connection(service.keyEnding)) }, sideEffect { MedFormEffect.OpenPage(page) })
    }

    private fun observeAll() {
        observe(OVERVIEW, reminders.overview) { overview ->
            latest = overview
            reduce {
                (
                    if (draft ==
                        null
                    ) {
                        opened(med, overview)
                    } else {
                        this
                    }
                    ).copy(today = overview.day, needsUpdate = overview.meds.any { it.med.id == med && it.needsUpdate }).proposing()
            }
        }
        observe(SERVICE, settings.choice) { choice ->
            reduce { copy(service = choice.current, services = choice.engines) }
            dispatch(MedFormIntent.ContinueFillIn)
        }
        observe(CONNECTING, connecting.progress) { reduce { copy(connecting = it) } }
    }

    private fun read(note: String): Action<MedFormState, MedFormEffect> = async(FILL_IN) {
        reduce { copy(isFillingIn = true, fillIn = null, settingUp = null, scan = null) }
        val reading = notes.read(note)
        reduce { filledIn(reading).copy(isFillingIn = false).proposing() }
    }

    private fun MedFormState.filledIn(reading: Reading?): MedFormState = when (reading) {
        null -> copy(fillIn = FillIn.NeedsConnecting)

        is Reading.Failed -> copy(fillIn = FillIn.Failed(reading.kind))

        is Reading.Read -> when (val suggestion = reading.suggestion) {
            is Suggestion.None -> copy(fillIn = FillIn.NotPossible(suggestion))
            is Suggestion.Schedule -> filledIn(suggestion, reading.place)
        }
    }

    private fun MedFormState.filledIn(suggestion: Suggestion.Schedule, place: Place?): MedFormState {
        val (before, today) = (draft ?: return this) to (today ?: return this)
        val hasOwnTimes = med != null || before.hasOtherTimesThan(original)
        val filled = before.filledIn(suggestion, today, hasOwnTimes) ?: return copy(fillIn = FillIn.Failed(FailureKind.UNREADABLE))
        return copy(
            draft = filled,
            highlights = highlights.filledIn(before, filled, hasOwnTimes),
            fillIn = FillIn.Done(before, hasOwnTimes, highlights, place),
        )
    }

    private fun save(): Action<MedFormState, MedFormEffect>? {
        val draft = state.draft?.takeIf { !state.needsUpdate } ?: return null
        if (draft.problems.isNotEmpty()) return reduce { copy(hasTriedToSave = true) }
        reminders.edit { save(draft.toMed(), draft.toSchedule()) }
        return close
    }

    private fun MedFormState.proposing(): MedFormState {
        val schedule = draft?.takeIf { (it.problems - DraftProblem.NO_NAME).isEmpty() }?.toSchedule()
        return copy(proposals = schedule?.let { latest?.proposals(it) })
    }

    private companion object {
        const val OVERVIEW = "overview"
        const val SERVICE = "service"
        const val CONNECTING = "connecting"
        const val FILL_IN = "fill-in"
        const val SCAN = "scan"
    }
}

private fun MedFormState.opened(med: MedId?, overview: Overview): MedFormState {
    val item = overview.meds.find { it.med.id == med }
    val draft = item?.let { MedDraft.of(it.med, it.schedule) } ?: MedDraft(start = overview.day)
    return copy(draft = draft, original = draft)
}
