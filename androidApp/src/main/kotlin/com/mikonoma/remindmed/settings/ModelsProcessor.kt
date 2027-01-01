package com.mikonoma.remindmed.settings

import com.mikonoma.noteparser.Model
import com.mikonoma.noteparser.NoteParser
import com.mikonoma.noteparser.Suitability
import com.mikonoma.noteparser.offers
import com.mikonoma.remindmed.notes.ChosenModel
import com.mikonoma.remindmed.notes.EngineSettings
import org.fuusio.kide.presentation.Action
import org.fuusio.kide.presentation.PresentationProcessor
import org.fuusio.kide.presentation.async
import org.fuusio.kide.presentation.reduce
import org.fuusio.kide.presentation.sideEffect
import java.time.LocalDate

/** The only place where a model is chosen, and only when the user does so. [EngineSettings] says why. */
class ModelsProcessor(private val settings: EngineSettings, private val parser: NoteParser, private val today: () -> LocalDate = LocalDate::now) :
    PresentationProcessor<ModelsIntent, ModelsState, ModelsEffect>(ModelsState()) {

    override suspend fun map(intent: ModelsIntent): Action<ModelsState, ModelsEffect>? = when (intent) {
        ModelsIntent.Show -> if (isObserving(CHOICE)) null else show()

        ModelsIntent.ShowMore -> reduce { copy(isShowingMore = true) }

        is ModelsIntent.Search -> reduce { copy(search = intent.text) }

        is ModelsIntent.Choose ->
            if (intent.offer.suitability == Suitability.NOT_RECOMMENDED) reduce { copy(asksAbout = intent.offer) } else choose(intent.offer.model)

        ModelsIntent.Confirm -> state.asksAbout?.let { choose(it.model) }

        ModelsIntent.DontConfirm -> reduce { copy(asksAbout = null) }

        ModelsIntent.Close -> sideEffect { ModelsEffect.Close }
    }

    /** The service is asked only here, where the user chooses, and never while filling in. */
    private fun show(): Action<ModelsState, ModelsEffect> {
        observe(CHOICE, settings.choice) { reduce { copy(service = it.current) } }
        return async(LIST) {
            val service = settings.current().current ?: return@async
            val own = service.models
            val listing = service.catalogue?.let { parser.list(it) }
            reduce { copy(offers = offers(own, listing, today()), list = listing?.let { LiveList.Loaded(it.leftOut) } ?: LiveList.Failed) }
        }
    }

    private suspend fun choose(model: Model): Action<ModelsState, ModelsEffect>? {
        val service = state.service ?: return null
        settings.chooseModel(service.id, ChosenModel(model.id, model.name, model.canLimitThinking, model.price))
        return sideEffect { ModelsEffect.Close }
    }

    private companion object {
        const val CHOICE = "choice"
        const val LIST = "list"
    }
}
