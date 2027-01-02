package com.mikonoma.remindmed.ringing

import com.mikonoma.remindmed.Reminders
import com.mikonoma.remindmed.SnoozeChoice
import com.mikonoma.remindmed.SnoozeIntent
import com.mikonoma.remindmed.TestApp
import com.mikonoma.remindmed.TestApp.Companion.DAY
import com.mikonoma.remindmed.TestApp.Companion.dose
import com.mikonoma.remindmed.reminder.Answer
import com.mikonoma.remindmed.reminder.Dose
import com.mikonoma.remindmed.reminder.DoseStatus
import com.mikonoma.remindmed.reminder.Phase
import com.mikonoma.remindmed.reminder.Timing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import org.junit.Rule
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RingingProcessorTest {
    @get:Rule
    val app = TestApp()

    private var isLocked = false
    private val processor by lazy {
        app.add("Iron", "08:00")
        app.moveTo("08:00")
        RingingProcessor(app.reminders) { isLocked }
    }
    private val iron = RingingIntent.AnswerDoses(setOf(dose("Iron", "08:00")), Answer.TAKEN)

    @Test
    fun `it opens with the ringing reminder`() {
        assertIs<Phase.Ringing>(processor.state.phase)
        assertEquals(listOf("Iron"), processor.state.reminder.meds?.map { it.name })
    }

    @Test
    fun `it opens ringing even if what the screens show is still behind`() {
        app.add("Iron", "08:00")
        // Nothing that runs in the background gets its turn.
        val behind =
            Reminders(app.engine, MutableStateFlow(null), {
                Timing()
            }, CoroutineScope(StandardTestDispatcher(TestCoroutineScheduler())), { Instant.EPOCH }, { ZoneOffset.UTC }, app.syncStore.newerMeds)
        app.moveTo("08:00")
        assertTrue(behind.reminder.value.doses.isEmpty())
        assertIs<Phase.Ringing>(RingingProcessor(behind) { false }.state.phase)
    }

    @Test
    fun `further presses make the snooze longer or shorter`() {
        listOf(false, true, true, true, false).forEach { snooze(SnoozeIntent.Press(isUp = it)) }
        assertEquals(Duration.ofMinutes(20), assertIs<Phase.Snoozed>(processor.state.phase).length)
    }

    @Test
    fun `a med that comes due meanwhile joins it`() {
        app.add("Zinc", "08:31")
        processor
        app.moveTo("08:31")
        assertEquals(setOf("Iron", "Zinc"), processor.state.reminder.meds?.map { it.name }?.toSet())
    }

    @Test
    fun `unanswered it goes quiet and returns, asking only for what is unanswered`() {
        app.add("Zinc", "08:00")
        processor.dispatch(RingingIntent.AnswerDoses(setOf(dose("Iron", "08:00")), Answer.TAKEN))
        repeat(2) {
            val quiet = assertIs<Phase.Ringing>(processor.state.phase).since + Timing().ring
            app.moveTo(quiet)
            app.moveTo(assertIs<Phase.Paused>(processor.state.phase).until)
            assertEquals(listOf("Zinc"), processor.state.reminder.meds?.map { it.name })
        }
    }

    @Test
    fun `snoozed it returns`() {
        snooze(SnoozeIntent.Press(isUp = true))
        app.moveTo(assertIs<Phase.Snoozed>(processor.state.phase).until)
        assertIs<Phase.Ringing>(processor.state.phase)
    }

    @Test
    fun `during a call it waits, and rings after it`() {
        app.isInCall = true
        assertEquals(Phase.Held, processor.state.phase)
        assertEquals(Phase.Held, processor.state.reminder.phase)
        app.isInCall = false
        app.moveTo("08:20")
        assertIs<Phase.Ringing>(processor.state.phase)
    }

    @Test
    fun `during a call it can be answered`() {
        app.isInCall = true
        processor.dispatch(iron)
        assertEquals(Phase.Idle, processor.state.phase)
        assertEquals(DoseStatus.TAKEN, statusOfIron())
    }

    @Test
    fun `an answer ends it`() {
        processor.dispatch(RingingIntent.AnswerDoses(setOf(dose("Iron", "08:00")), Answer.TAKEN))
        assertEquals(Phase.Idle, processor.state.phase)
    }

    @Test
    fun `an unlocked phone isn't asked to unlock`() {
        val effects = app.effectsOf(processor)
        processor.dispatch(iron)
        assertEquals(emptyList(), effects)
        assertEquals(DoseStatus.TAKEN, statusOfIron())
    }

    @Test
    fun `on a locked phone an answer is recorded once it is unlocked`() {
        isLocked = true
        val effects = app.effectsOf(processor)
        processor.dispatch(iron)
        assertEquals(listOf<RingingEffect>(RingingEffect.AskToUnlock), effects)
        assertEquals(DoseStatus.UNANSWERED, statusOfIron())
        assertIs<Phase.Ringing>(processor.state.phase)

        isLocked = false
        processor.dispatch(RingingIntent.Unlocked)
        assertEquals(DoseStatus.TAKEN, statusOfIron())
        assertNull(processor.state.pending)
        assertEquals(1, effects.size)
    }

    @Test
    fun `an answer also waits while the reminder goes quiet`() {
        isLocked = true
        processor.dispatch(iron)
        app.moveTo(assertIs<Phase.Ringing>(processor.state.phase).since + Timing().ring)
        assertIs<Phase.Paused>(processor.state.phase)
        isLocked = false
        processor.dispatch(RingingIntent.Unlocked)
        assertEquals(DoseStatus.TAKEN, statusOfIron())
    }

    @Test
    fun `nothing is recorded while the phone is still locked`() {
        isLocked = true
        processor.dispatch(iron)
        processor.dispatch(RingingIntent.Unlocked)
        app.moveTo("08:01")
        assertEquals(DoseStatus.UNANSWERED, statusOfIron())
        assertNull(processor.state.pending)
        isLocked = false
        app.moveTo("08:02")
        assertEquals(DoseStatus.UNANSWERED, statusOfIron())
    }

    @Test
    fun `an answer is kept if Android says that the phone is unlocked a moment before it is`() {
        isLocked = true
        processor.dispatch(iron)
        processor.dispatch(RingingIntent.Unlocked)
        app.moveTo(DAY.atTime(8, 0, 1).toInstant(ZoneOffset.UTC))
        assertEquals(iron.doses, processor.state.pending?.doses)
        assertEquals(DoseStatus.UNANSWERED, statusOfIron())
        isLocked = false
        app.moveTo(DAY.atTime(8, 0, 2).toInstant(ZoneOffset.UTC))
        assertEquals(DoseStatus.TAKEN, statusOfIron())
        assertNull(processor.state.pending)
    }

    @Test
    fun `another answer replaces the one that waits, also if the phone is unlocked by then`() {
        isLocked = true
        processor.dispatch(iron)
        processor.dispatch(RingingIntent.Unlocked)
        isLocked = false
        processor.dispatch(iron.copy(answer = Answer.SKIPPED))
        app.moveTo("08:01")
        assertEquals(DoseStatus.SKIPPED, statusOfIron())
        assertNull(processor.state.pending)
    }

    @Test
    fun `while the unlocking goes on, the user can still cancel, or choose another answer`() {
        isLocked = true
        processor.dispatch(iron)
        processor.dispatch(RingingIntent.Unlocked)
        processor.dispatch(RingingIntent.UnlockCancelled)
        processor.dispatch(iron.copy(answer = Answer.SKIPPED))
        isLocked = false
        app.moveTo("08:01")
        assertEquals(DoseStatus.UNANSWERED, statusOfIron())
        processor.dispatch(RingingIntent.Unlocked)
        assertEquals(DoseStatus.SKIPPED, statusOfIron())
    }

    @Test
    fun `a cancelled answer isn't recorded at the next unlocking`() {
        isLocked = true
        processor.dispatch(iron)
        processor.dispatch(RingingIntent.UnlockCancelled)
        isLocked = false
        processor.dispatch(RingingIntent.Unlocked)
        assertEquals(DoseStatus.UNANSWERED, statusOfIron())
    }

    @Test
    fun `snoozing needs no unlocking`() {
        isLocked = true
        val effects = app.effectsOf(processor)
        snooze(SnoozeIntent.Press(isUp = true))
        assertIs<Phase.Snoozed>(processor.state.phase)
        assertEquals(emptyList(), effects)
    }

    @Test
    fun `one tap snoozes for its length`() {
        snooze(SnoozeIntent.For(Duration.ofHours(1)))
        app.moveTo("08:59")
        assertIs<Phase.Snoozed>(processor.state.phase)
        app.moveTo("09:00")
        assertIs<Phase.Ringing>(processor.state.phase)
    }

    @Test
    fun `choosing another length is quiet, and needs no unlocking`() {
        isLocked = true
        snooze(SnoozeIntent.Choose)
        assertEquals(SnoozeChoice(), processor.state.choosing)
        assertEquals(Duration.ofMinutes(10), assertIs<Phase.Snoozed>(processor.state.phase).length)
        app.moveTo("08:05")
        snooze(SnoozeIntent.PickHours(3))
        snooze(SnoozeIntent.PickMinutes(15))
        snooze(SnoozeIntent.Confirm)
        assertNull(processor.state.choosing)
        assertEquals(at("11:20"), assertIs<Phase.Snoozed>(processor.state.phase).until)
    }

    @Test
    fun `a cancelled choice leaves the 10 minutes`() {
        snooze(SnoozeIntent.Choose)
        snooze(SnoozeIntent.PickHours(3))
        snooze(SnoozeIntent.PickMinutes(15))
        snooze(SnoozeIntent.Cancel)
        assertNull(processor.state.choosing)
        assertEquals(at("08:10"), assertIs<Phase.Snoozed>(processor.state.phase).until)
    }

    @Test
    fun `each pick builds on the one before`() {
        snooze(SnoozeIntent.Choose)
        snooze(SnoozeIntent.PickMinutes(45))
        assertEquals(SnoozeChoice(2, 45), processor.state.choosing)
        snooze(SnoozeIntent.PickHours(4))
        assertEquals(SnoozeChoice(4, 0), processor.state.choosing)
        snooze(SnoozeIntent.PickMinutes(5))
        assertEquals(SnoozeChoice(4, 0), processor.state.choosing)
    }

    @Test
    fun `opening the selector doesn't shorten a snooze that was just set`() {
        snooze(SnoozeIntent.For(Duration.ofHours(1)))
        snooze(SnoozeIntent.Choose)
        assertEquals(Duration.ofHours(1), assertIs<Phase.Snoozed>(processor.state.phase).length)
    }

    @Test
    fun `the selector closes when the reminder rings again, or is answered elsewhere`() {
        snooze(SnoozeIntent.Choose)
        app.moveTo("08:10")
        assertIs<Phase.Ringing>(processor.state.phase)
        assertNull(processor.state.choosing)
        snooze(SnoozeIntent.Choose)
        app.reminders.answer(iron.doses, Answer.TAKEN)
        assertEquals(Phase.Idle, processor.state.phase)
        assertNull(processor.state.choosing)
    }

    @Test
    fun `an answer counts from when it was chosen, not from the unlocking`() {
        chooseThenUnlock {}
        assertEquals(DoseStatus.TAKEN to at("08:02"), answerOfIron())
    }

    @Test
    fun `while the phone is being unlocked, only an answer chosen later on another phone counts`() {
        chooseThenUnlock { app.engine.edit { state, now, zone -> takeIn(state, listOf(skippedElsewhere("08:01")), now, zone) } }
        assertEquals(DoseStatus.TAKEN to at("08:02"), answerOfIron())
    }

    @Test
    fun `an answer chosen on another phone after the one that waits for unlocking counts`() {
        chooseThenUnlock { app.engine.edit { state, now, zone -> takeIn(state, listOf(skippedElsewhere("08:03")), now, zone) } }
        assertEquals(DoseStatus.SKIPPED to at("08:03"), answerOfIron())
    }

    @Test
    fun `taking or skipping all leaves what was answered before`() {
        for ((one, rest) in listOf(Answer.SKIPPED to Answer.TAKEN, Answer.TAKEN to Answer.SKIPPED)) {
            val meds = listOf("A $one", "B $one", "C $one")
            meds.forEach { app.add(it, "08:00") }
            app.moveTo("08:00")
            val processor = RingingProcessor(app.reminders) { false }
            processor.dispatch(RingingIntent.AnswerDoses(setOf(dose(meds.first(), "08:00")), one))
            assertEquals(meds.drop(1).toSet(), processor.state.reminder.meds?.map { it.name }?.toSet())
            processor.dispatch(RingingIntent.AnswerDoses(processor.state.reminder.doses, rest))
            val statuses = app.engine.state.value.doses.associate { it.id.med.value to it.status }
            assertEquals(listOf(one.status, rest.status, rest.status), meds.map { statuses[it] })
            assertEquals(Phase.Idle, processor.state.phase)
        }
    }

    /** Takes iron at 08:02 on a locked phone, and unlocks it at 08:04. */
    private fun chooseThenUnlock(meanwhile: () -> Unit) {
        isLocked = true
        processor
        app.moveTo("08:02")
        processor.dispatch(iron)
        app.moveTo("08:04")
        meanwhile()
        isLocked = false
        processor.dispatch(RingingIntent.Unlocked)
    }

    private fun skippedElsewhere(time: String) = Dose(dose("Iron", "08:00"), DoseStatus.SKIPPED, at(time))

    private fun answerOfIron() = app.engine.state.value.doses.single { it.id == dose("Iron", "08:00") }.let { it.status to it.answeredAt }

    private fun at(time: String) = TestApp.DAY.atTime(LocalTime.parse(time)).toInstant(ZoneOffset.UTC)

    private fun snooze(intent: SnoozeIntent) = processor.dispatch(RingingIntent.Snooze(intent))

    private fun statusOfIron() = app.engine.state.value.doses.single { it.id == dose("Iron", "08:00") }.status
}
