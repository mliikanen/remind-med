package com.mikonoma.remindmed.meds

import com.mikonoma.remindmed.Reminders
import com.mikonoma.remindmed.reminder.MedId
import org.fuusio.kide.presentation.Action
import org.fuusio.kide.presentation.PresentationProcessor
import org.fuusio.kide.presentation.composite
import org.fuusio.kide.presentation.reduce
import org.fuusio.kide.presentation.sideEffect

/** The form of [med], or of a new one if it is null. */
class MedFormProcessor(private val med: MedId?, private val reminders: Reminders) :
    PresentationProcessor<MedFormIntent, MedFormState, MedFormEffect>(MedFormState()) {

    private var latest: Overview? = null

    override suspend fun map(intent: MedFormIntent): Action<MedFormState, MedFormEffect>? = when (intent) {
        MedFormIntent.Show -> {
            // Not earlier: a restored state would replace what was observed by then.
            if (!isObserving(OVERVIEW)) observeOverview()
            null
        }

        is MedFormIntent.Change -> reduce { copy(draft = intent.draft).proposing() }

        MedFormIntent.Save -> save()

        MedFormIntent.Leave -> if (state.hasEdits) reduce { copy(isAskingToDiscard = true) } else close

        MedFormIntent.KeepEditing -> reduce { copy(isAskingToDiscard = false) }

        MedFormIntent.Discard -> composite(reduce { copy(isAskingToDiscard = false) }, close)
    }

    private val close = sideEffect<MedFormState, MedFormEffect> { MedFormEffect.Close }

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
    }
}
