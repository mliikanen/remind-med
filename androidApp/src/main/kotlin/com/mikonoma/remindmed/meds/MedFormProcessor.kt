package com.mikonoma.remindmed.meds

import com.mikonoma.noteparser.FailureKind
import com.mikonoma.noteparser.Reading
import com.mikonoma.noteparser.Suggestion
import com.mikonoma.remindmed.Reminders
import com.mikonoma.remindmed.notes.NoteReader
import com.mikonoma.remindmed.notes.filledIn
import com.mikonoma.remindmed.reminder.MedId
import org.fuusio.kide.presentation.Action
import org.fuusio.kide.presentation.PresentationProcessor
import org.fuusio.kide.presentation.async
import org.fuusio.kide.presentation.composite
import org.fuusio.kide.presentation.reduce
import org.fuusio.kide.presentation.sideEffect

/** The form of [med], or of a new one if it is null. */
class MedFormProcessor(private val med: MedId?, private val reminders: Reminders, private val notes: NoteReader) :
    PresentationProcessor<MedFormIntent, MedFormState, MedFormEffect>(MedFormState()) {

    private var latest: Overview? = null

    override suspend fun map(intent: MedFormIntent): Action<MedFormState, MedFormEffect>? = when (intent) {
        MedFormIntent.Show -> {
            // Not earlier: a restored state would replace what was observed by then.
            if (!isObserving(OVERVIEW)) observeOverview()
            if (!isObserving(ENGINE)) observe(ENGINE, notes.engine) { reduce { copy(engine = it) } }
            null
        }

        is MedFormIntent.Change -> change(intent.draft)

        MedFormIntent.Save -> save()

        MedFormIntent.FillInFromNote -> fillIn()

        MedFormIntent.CancelFillIn -> cancelFillIn

        MedFormIntent.UndoFillIn -> reduce { (fillIn as? FillIn.Done)?.let { copy(draft = it.before, fillIn = null).proposing() } ?: this }

        MedFormIntent.OpenSettings -> sideEffect { MedFormEffect.ShowSettings }

        MedFormIntent.Leave -> if (state.hasEdits) reduce { copy(isAskingToDiscard = true) } else close

        MedFormIntent.KeepEditing -> reduce { copy(isAskingToDiscard = false) }

        MedFormIntent.Discard -> composite(reduce { copy(isAskingToDiscard = false) }, close)
    }

    private val close = sideEffect<MedFormState, MedFormEffect> { MedFormEffect.Close }

    /** Takes the place of the request, which cancels it. */
    private val cancelFillIn = async<MedFormState>(FILL_IN) { reduce { copy(isFillingIn = false) } }

    private suspend fun change(draft: MedDraft): Action<MedFormState, MedFormEffect> {
        // What is asked about would be another note.
        val isOutOfDate = state.isFillingIn && state.draft?.note != draft.note
        val change = reduce<MedFormState> { copy(draft = draft, fillIn = null).proposing() }
        return if (isOutOfDate) composite(change, cancelFillIn, cancellationKey = FILL_IN) else change
    }

    private fun fillIn(): Action<MedFormState, MedFormEffect>? {
        val note = state.draft?.note?.takeIf { it.isNotBlank() } ?: return null
        return async(FILL_IN) {
            reduce { copy(isFillingIn = true, fillIn = null) }
            val reading = notes.read(note)
            reduce { filledIn(reading).copy(isFillingIn = false).proposing() }
        }
    }

    private fun MedFormState.filledIn(reading: Reading?): MedFormState = when (reading) {
        null -> copy(fillIn = FillIn.NoEngine)

        is Reading.Failed -> copy(fillIn = FillIn.Failed(reading.kind))

        is Reading.Read -> when (val suggestion = reading.suggestion) {
            is Suggestion.None -> copy(fillIn = FillIn.NotPossible(suggestion))
            is Suggestion.Schedule -> filledIn(suggestion)
        }
    }

    private fun MedFormState.filledIn(suggestion: Suggestion.Schedule): MedFormState {
        val (before, today) = (draft ?: return this) to (today ?: return this)
        val hasOwnTimes = med != null || before.times.map { it.time } != original?.times?.map { it.time }
        val filled = before.filledIn(suggestion, today, hasOwnTimes) ?: return copy(fillIn = FillIn.Failed(FailureKind.UNREADABLE))
        return copy(draft = filled, fillIn = FillIn.Done(before, hasOwnTimes))
    }

    private fun observeOverview() = observe(OVERVIEW, reminders.overview) { overview ->
        latest = overview
        reduce { (if (draft == null) opened(overview) else this).copy(today = overview.day).proposing() }
    }

    private fun save(): Action<MedFormState, MedFormEffect>? {
        val draft = state.draft ?: return null
        if (draft.problems.isNotEmpty()) return reduce { copy(hasTriedToSave = true) }
        reminders.edit { save(draft.toMed(), draft.toSchedule()) }
        return close
    }

    private fun MedFormState.opened(overview: Overview): MedFormState {
        val item = overview.meds.find { it.med.id == med }
        val draft = item?.let { MedDraft.of(it.med, it.schedule) } ?: MedDraft(start = overview.day)
        return copy(draft = draft, original = draft)
    }

    private fun MedFormState.proposing(): MedFormState {
        val schedule = draft?.takeIf { (it.problems - DraftProblem.NO_NAME).isEmpty() }?.toSchedule()
        return copy(proposals = schedule?.let { latest?.proposals(it) })
    }

    private companion object {
        const val OVERVIEW = "overview"
        const val ENGINE = "engine"
        const val FILL_IN = "fill-in"
    }
}
