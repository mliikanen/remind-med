package com.mikonoma.remindmed.ringing

import com.mikonoma.remindmed.Reminders
import com.mikonoma.remindmed.TestApp
import com.mikonoma.remindmed.TestApp.Companion.dose
import com.mikonoma.remindmed.reminder.Answer
import com.mikonoma.remindmed.reminder.DoseStatus
import com.mikonoma.remindmed.reminder.Phase
import com.mikonoma.remindmed.reminder.Timing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import org.junit.Rule
import java.time.Instant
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
    fun `every press adds to the snooze`() {
        repeat(3) { processor.dispatch(RingingIntent.Snooze) }
        assertEquals(3, assertIs<Phase.Snoozed>(processor.state.phase).presses)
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
        processor.dispatch(RingingIntent.Snooze)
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
        assertEquals(DoseStatus.UNANSWERED, statusOfIron())
        assertNull(processor.state.pending)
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
        processor.dispatch(RingingIntent.Snooze)
        assertIs<Phase.Snoozed>(processor.state.phase)
        assertEquals(emptyList(), effects)
    }

    private fun statusOfIron() = app.engine.state.value.doses.single { it.id == dose("Iron", "08:00") }.status
}
