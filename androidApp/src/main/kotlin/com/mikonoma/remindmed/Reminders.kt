package com.mikonoma.remindmed

import com.mikonoma.remindmed.alarm.ReminderEngine
import com.mikonoma.remindmed.meds.Overview
import com.mikonoma.remindmed.reminder.AlarmState
import com.mikonoma.remindmed.reminder.Answer
import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.reminder.Phase
import com.mikonoma.remindmed.reminder.Timing
import com.mikonoma.remindmed.reminder.local
import com.mikonoma.remindmed.store.MedStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId

/**
 * What the screens and the notification show, and what the user can do from them. It joins the engine's state with the names in
 * [meds], which is null until the phone is first unlocked after a restart.
 */
class Reminders(
    private val engine: ReminderEngine,
    private val meds: StateFlow<MedStore?>,
    private val timing: () -> Timing,
    private val scope: CoroutineScope,
    val now: () -> Instant,
    private val zone: () -> ZoneId,
    /** Those that can only be changed with a newer version of the app. */
    private val newerMeds: StateFlow<Set<MedId>>,
    /** Runs one thing at a time. */
    private val edits: CoroutineDispatcher = Dispatchers.Default.limitedParallelism(1),
) {
    private val edited = MutableStateFlow(0)

    /**
     * What the active reminder is doing. It comes straight from the engine, as [reminder] takes a moment to follow: a ringing screen that
     * opened on an older phase would close at once.
     */
    val phases: Flow<Phase> = engine.state.map { it.phase }.distinctUntilChanged()

    val phase: Phase get() = engine.state.value.phase

    val reminder: StateFlow<ReminderView> = combine(engine.state, meds, ::view)
        .stateIn(scope, SharingStarted.Eagerly, view(engine.state.value, meds.value))

    private val latestOverview = combine(engine.state, meds, newerMeds, edited, minutes()) { state, meds, newer, _, _ ->
        meds?.let { overview(state, it, newer) }
    }
        .stateIn(scope, SharingStarted.WhileSubscribed(), null)

    /** What the day and the meds look like, from when that is known, kept up to date. */
    val overview: Flow<Overview> = latestOverview.filterNotNull()

    /** [at] is when the user chose it. Between phones, the answer that was chosen last counts. */
    fun answer(doses: Set<DoseId>, answer: Answer, at: Instant = now()) = engine.answer(doses, answer, at)

    /** Does what [intent] asks for. [choice] is what the selector showed. */
    fun snooze(intent: SnoozeIntent, choice: SnoozeChoice?) = when (intent) {
        is SnoozeIntent.Press -> engine.press(intent.isUp)

        is SnoozeIntent.For -> engine.snooze(intent.length)

        // Quiet while choosing, and a reminder that returns even if nothing is chosen.
        SnoozeIntent.Choose -> engine.snooze()

        SnoozeIntent.Confirm -> if (choice != null) engine.snooze(choice.length) else Unit

        is SnoozeIntent.PickHours, is SnoozeIntent.PickMinutes, SnoozeIntent.Cancel -> Unit
    }

    /** Changes meds, one change at a time, even if the screen that asked for it is left. */
    fun edit(change: MedEditor.() -> Unit) {
        scope.launch(edits) {
            MedEditor(engine, meds.value ?: return@launch).change()
            edited.update { it + 1 }
        }
    }

    /** The same, and waits until it is done. */
    suspend fun editNow(change: MedEditor.() -> Unit) {
        withContext(edits) {
            MedEditor(engine, meds.value ?: return@withContext).change()
            edited.update { it + 1 }
        }
    }

    private fun view(state: AlarmState, meds: MedStore?) = state.toView(
        meds?.detailsOf(state),
        meds?.meds(state.schedules).orEmpty().associate { it.id to it.note },
        timing().snoozeStep,
        now().local(zone()).toLocalDate(),
    )

    private fun overview(state: AlarmState, meds: MedStore, newer: Set<MedId>): Overview {
        val details = meds.detailsOf(state)
        return Overview(state, meds.meds(state.schedules), details, timing().group, now(), zone(), newer)
    }

    /** Now, and at the start of each minute, so that a screen left open follows the clock into the next day. */
    private fun minutes() = flow {
        while (true) {
            emit(Unit)
            delay(MINUTE - now().toEpochMilli() % MINUTE)
        }
    }

    private companion object {
        const val MINUTE = 60_000L
    }
}

private fun MedStore.detailsOf(state: AlarmState) = detailsOf(state.doses.map { it.id }, state.schedules)
