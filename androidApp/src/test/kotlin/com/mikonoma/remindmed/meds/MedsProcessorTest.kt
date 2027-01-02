package com.mikonoma.remindmed.meds

import com.mikonoma.remindmed.TestApp
import com.mikonoma.remindmed.TestApp.Companion.DAY
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.reminder.Schedule
import kotlinx.serialization.json.Json
import org.junit.Rule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MedsProcessorTest {
    @get:Rule
    val app = TestApp()

    private val iron = MedId("Iron")
    private val processor by lazy { MedsProcessor(app.reminders, app.accounts).apply { dispatch(MedsIntent.Show) } }

    @Test
    fun `it is known that there are no meds`() {
        assertEquals(DAY, processor.state.today)
        assertEquals(emptyList(), processor.state.meds)
    }

    @Test
    fun `a med is paused until the chosen day, and resumed`() {
        app.add("Iron", "08:00")
        processor.dispatch(MedsIntent.Ask(MedQuestion.Pause(iron, "Iron")))
        assertEquals(Schedule.UNTIL_FURTHER_NOTICE, (processor.state.question as MedQuestion.Pause).until)
        processor.dispatch(MedsIntent.Ask(MedQuestion.Pause(iron, "Iron", until = DAY.plusDays(3))))
        processor.dispatch(MedsIntent.Confirm)
        assertNull(processor.state.question)
        assertEquals(DAY.plusDays(3).atTime(8, 0), processor.state.meds.single().next)

        processor.dispatch(MedsIntent.Resume(iron))
        assertEquals(DAY.atTime(8, 0), processor.state.meds.single().next)
    }

    @Test
    fun `a med is only deleted once that is confirmed`() {
        app.add("Iron", "08:00")
        processor.dispatch(MedsIntent.Ask(MedQuestion.Delete(iron, "Iron")))
        processor.dispatch(MedsIntent.Cancel)
        processor.dispatch(MedsIntent.Confirm)
        assertEquals(listOf("Iron"), processor.state.meds.map { it.med.name })

        processor.dispatch(MedsIntent.Ask(MedQuestion.Delete(iron, "Iron")))
        processor.dispatch(MedsIntent.Confirm)
        assertEquals(emptyList(), processor.state.meds)
    }

    @Test
    fun `a question is kept when Android ends the process`() {
        app.add("Iron", "08:00")
        for (question in listOf(MedQuestion.Pause(iron, "Iron", until = DAY.plusDays(3)), MedQuestion.Pause(iron, "Iron"), MedQuestion.Delete(iron, "Iron"))) {
            processor.dispatch(MedsIntent.Ask(question))
            val saved = Json.encodeToString(MedsState.serializer(), processor.state)
            val restored = MedsProcessor(app.reminders, app.accounts)
            restored.restoreState(Json.decodeFromString(MedsState.serializer(), saved))
            restored.dispatch(MedsIntent.Show)
            assertEquals(question, restored.state.question)
            assertEquals(processor.state.copy(meds = emptyList()), restored.state.copy(meds = emptyList()))
            assertEquals(listOf("Iron"), restored.state.meds.map { it.med.name })
        }
    }

    @Test
    fun `it opens the form of a med, and of a new one`() {
        val effects = app.effectsOf(processor)
        processor.dispatch(MedsIntent.Open(iron))
        processor.dispatch(MedsIntent.Add)
        assertEquals(listOf<MedsEffect>(MedsEffect.ShowForm(iron), MedsEffect.ShowForm(null)), effects)
    }
}
