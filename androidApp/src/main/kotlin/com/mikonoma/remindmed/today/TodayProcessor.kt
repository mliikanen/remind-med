package com.mikonoma.remindmed.today

import com.mikonoma.remindmed.Phone
import com.mikonoma.remindmed.Reminders
import com.mikonoma.remindmed.after
import com.mikonoma.remindmed.during
import com.mikonoma.remindmed.meds.DoseState
import com.mikonoma.remindmed.meds.Overview
import com.mikonoma.remindmed.sync.Accounts
import com.mikonoma.remindmed.toggled
import org.fuusio.kide.presentation.Action
import org.fuusio.kide.presentation.PresentationProcessor
import org.fuusio.kide.presentation.async
import org.fuusio.kide.presentation.composite
import org.fuusio.kide.presentation.reduce
import org.fuusio.kide.presentation.sideEffect

class TodayProcessor(private val reminders: Reminders, private val phone: Phone, accounts: Accounts) :
    PresentationProcessor<TodayIntent, TodayState, TodayEffect>(TodayState(reminders.reminder.value, account = accounts.state.value)) {

    init {
        observe("reminder", reminders.reminder) { reminder ->
            reduce { copy(reminder = reminder, openNotes = openNotes.intersect(reminder.doses)) }
        }
        observe("phase", reminders.phases) { phase -> reduce { copy(choosing = choosing.during(phase)) } }
        observe("overview", reminders.overview) { overview -> reduce { copy(day = overview.toDay()) } }
        observe("account", accounts.state) { account -> reduce { copy(account = account) } }
    }

    override suspend fun map(intent: TodayIntent): Action<TodayState, TodayEffect>? = when (intent) {
        TodayIntent.CheckPhone -> {
            val isExplaining = phone.isNotificationQuestionAhead()
            // Not while Android is still to ask: the answer may solve it.
            val problems = if (isExplaining) emptyList() else phone.problems()
            reduce { copy(problems = problems, isExplainingNotifications = isExplaining) }
        }

        TodayIntent.AllowNotifications -> {
            phone.onNotificationsExplained()
            composite(reduce { copy(isExplainingNotifications = false) }, sideEffect { TodayEffect.AskForNotifications })
        }

        is TodayIntent.Fix -> sideEffect { TodayEffect.ShowSettings(intent.problem) }

        is TodayIntent.AnswerDoses -> async { reminders.answer(intent.doses, intent.answer) }

        is TodayIntent.ToggleNote -> reduce { copy(openNotes = openNotes.toggled(intent.dose)) }

        is TodayIntent.Snooze -> {
            val choice = state.choosing
            composite(reduce { copy(choosing = choosing.after(intent.intent)) }, async { reminders.snooze(intent.intent, choice) })
        }

        TodayIntent.AddMed -> sideEffect { TodayEffect.ShowMedForm }

        TodayIntent.OpenAccount -> sideEffect { TodayEffect.ShowAccount }
    }

    private fun Overview.toDay() = Day(
        date = day,
        hasMeds = meds.isNotEmpty(),
        groups = today.map { group -> group.copy(doses = group.doses.filter { it.state != DoseState.DUE }) }.filter { it.doses.isNotEmpty() },
        hasMore = today.any { group -> group.doses.any { it.state == DoseState.UPCOMING || it.state == DoseState.WAITING } },
        next = next,
    )
}
