package com.mikonoma.remindmed.settings

import com.mikonoma.noteparser.Model
import com.mikonoma.noteparser.Verdict
import com.mikonoma.remindmed.notes.EngineItem
import org.fuusio.kide.presentation.SideEffect
import org.fuusio.kide.presentation.ViewIntent
import org.fuusio.kide.presentation.ViewState

data class ModelsState(
    val service: EngineItem? = null,
    /** One that isn't recommended, which the user has to confirm. */
    val asksAbout: Model? = null,
) : ViewState {
    val tested get() = service?.models.orEmpty().filter { it.verdict == Verdict.TESTED }
    val notRecommended get() = service?.models.orEmpty().filter { it.verdict == Verdict.NOT_RECOMMENDED }
}

sealed interface ModelsIntent : ViewIntent {
    data object Show : ModelsIntent
    data class Choose(val model: Model) : ModelsIntent
    data object Confirm : ModelsIntent
    data object DontConfirm : ModelsIntent
    data object Close : ModelsIntent
}

sealed interface ModelsEffect : SideEffect {
    data object Close : ModelsEffect
}
