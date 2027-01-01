package com.mikonoma.remindmed.ringing

import com.mikonoma.remindmed.Reminders
import com.mikonoma.remindmed.TestApp
import com.mikonoma.remindmed.TestApp.Companion.dose
import com.mikonoma.remindmed.reminder.Answer
import com.mikonoma.remindmed.reminder.Phase
import com.mikonoma.remindmed.reminder.Timing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import org.junit.Rule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class RingingProcessorTest {
    @get:Rule
    val app = TestApp()

    private val processor by lazy {
        app.add("Iron", "08:00")
        app.moveTo("08:00")
        RingingProcessor(app.reminders)
    }

    @Test
    fun `it opens with the ringing reminder`() {
        assertIs<Phase.Ringing>(processor.state.phase)
        assertEquals(listOf("Iron"), processor.state.reminder.meds?.map { it.name })
    }

    @Test
    fun `it opens ringing even if what the screens show is still behind`() {
        app.add("Iron", "08:00")
        // Nothing that runs in the background gets its turn.
        val behind = Reminders(app.engine, MutableStateFlow(null), { Timing() }, CoroutineScope(StandardTestDispatcher(TestCoroutineScheduler())))
        app.moveTo("08:00")
        assertTrue(behind.reminder.value.doses.isEmpty())
        assertIs<Phase.Ringing>(RingingProcessor(behind).state.phase)
    }

    @Test
    fun `every press adds to the snooze`() {
        repeat(3) { processor.dispatch(RingingIntent.Snooze) }
        assertEquals(3, assertIs<Phase.Snoozed>(processor.state.phase).presses)
    }

    @Test
    fun `an answer ends it`() {
        processor.dispatch(RingingIntent.AnswerDoses(setOf(dose("Iron", "08:00")), Answer.TAKEN))
        assertEquals(Phase.Idle, processor.state.phase)
    }
}
