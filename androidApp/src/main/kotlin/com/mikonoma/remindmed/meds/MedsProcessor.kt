package com.mikonoma.remindmed.meds

import com.mikonoma.remindmed.Reminders
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.sync.Accounts
import org.fuusio.kide.presentation.Action
import org.fuusio.kide.presentation.PresentationProcessor
import org.fuusio.kide.presentation.reduce
import org.fuusio.kide.presentation.sideEffect

class MedsProcessor(private val reminders: Reminders, private val accounts: Accounts) :
    PresentationProcessor<MedsIntent, MedsState, MedsEffect>(MedsState()) {

    override suspend fun map(intent: MedsIntent): Action<MedsState, MedsEffect>? = when (intent) {
        MedsIntent.Show -> {
            // Not earlier: a restored state would replace what was observed by then.
            if (!isObserving(OVERVIEW)) {
                observe(OVERVIEW, reminders.overview) { reduce { copy(today = it.day, meds = it.meds) } }
                observe("account", accounts.state) { account -> reduce { copy(account = account) } }
            }
            null
        }

        MedsIntent.Add -> sideEffect { MedsEffect.ShowForm(null) }

        is MedsIntent.Open -> sideEffect { MedsEffect.ShowForm(intent.med) }

        MedsIntent.OpenSettings -> sideEffect { MedsEffect.ShowSettings }

        is MedsIntent.Resume -> {
            if (canChange(intent.med)) reminders.edit { resume(intent.med) }
            null
        }

        is MedsIntent.Ask -> reduce { copy(question = intent.question) }

        MedsIntent.Confirm -> {
            when (val question = state.question?.takeIf { canChange(it.med) }) {
                is MedQuestion.Pause -> reminders.edit { pause(question.med, question.until) }
                is MedQuestion.Delete -> reminders.edit { delete(question.med) }
                null -> Unit
            }
            reduce { copy(question = null) }
        }

        MedsIntent.Cancel -> reduce { copy(question = null) }
    }

    /** What is asked about may have become one that needs an update meanwhile. */
    private fun canChange(med: MedId) = state.meds.none { it.med.id == med && it.needsUpdate }

    private companion object {
        const val OVERVIEW = "overview"
    }
}
