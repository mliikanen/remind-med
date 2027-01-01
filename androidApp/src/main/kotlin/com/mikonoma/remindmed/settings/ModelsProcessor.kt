package com.mikonoma.remindmed.settings

import com.mikonoma.noteparser.Model
import com.mikonoma.noteparser.Verdict
import com.mikonoma.remindmed.notes.ChosenModel
import com.mikonoma.remindmed.notes.EngineSettings
import org.fuusio.kide.presentation.Action
import org.fuusio.kide.presentation.PresentationProcessor
import org.fuusio.kide.presentation.reduce
import org.fuusio.kide.presentation.sideEffect

/** The only place where a model is chosen, and only when the user does so. [EngineSettings] says why. */
class ModelsProcessor(private val settings: EngineSettings) : PresentationProcessor<ModelsIntent, ModelsState, ModelsEffect>(ModelsState()) {

    override suspend fun map(intent: ModelsIntent): Action<ModelsState, ModelsEffect>? = when (intent) {
        ModelsIntent.Show -> {
            if (!isObserving(CHOICE)) observe(CHOICE, settings.choice) { reduce { copy(service = it.current) } }
            null
        }

        is ModelsIntent.Choose -> if (intent.model.verdict == Verdict.NOT_RECOMMENDED) reduce { copy(asksAbout = intent.model) } else choose(intent.model)

        ModelsIntent.Confirm -> state.asksAbout?.let { choose(it) }

        ModelsIntent.DontConfirm -> reduce { copy(asksAbout = null) }

        ModelsIntent.Close -> sideEffect { ModelsEffect.Close }
    }

    private suspend fun choose(model: Model): Action<ModelsState, ModelsEffect>? {
        val service = state.service ?: return null
        settings.chooseModel(service.id, ChosenModel(model.id, model.name, model.canLimitThinking))
        return sideEffect { ModelsEffect.Close }
    }

    private companion object {
        const val CHOICE = "choice"
    }
}
