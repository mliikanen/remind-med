package com.mikonoma.remindmed.settings

import com.mikonoma.noteparser.Offer
import com.mikonoma.noteparser.Suitability
import com.mikonoma.remindmed.notes.EngineItem
import org.fuusio.kide.presentation.SideEffect
import org.fuusio.kide.presentation.ViewIntent
import org.fuusio.kide.presentation.ViewState

data class ModelsState(
    val service: EngineItem? = null,
    val offers: List<Offer> = emptyList(),
    val list: LiveList = LiveList.Loading,
    val isShowingMore: Boolean = false,
    val search: String = "",
    /** One that isn't recommended, which the user has to confirm. */
    val asksAbout: Offer? = null,
) : ViewState {
    /** What is shown, in order. Searching looks through everything. */
    val groups: Map<Suitability, List<Offer>> get() = offers
        .filter { offer -> isShowingMore || offer.suitability == Suitability.TESTED }
        .filter { offer -> listOfNotNull(offer.model.name, offer.maker).any { it.contains(search.trim(), ignoreCase = true) } }
        .groupBy { it.suitability }

    val more: Int get() = offers.count { it.suitability != Suitability.TESTED }
}

/** The service's own list, which has the prices and the models that we haven't tested. */
sealed interface LiveList {
    data object Loading : LiveList

    data object Failed : LiveList

    /** [leftOut] don't meet the app's demands. */
    data class Loaded(val leftOut: Int) : LiveList
}

sealed interface ModelsIntent : ViewIntent {
    data object Show : ModelsIntent
    data object ShowMore : ModelsIntent
    data class Search(val text: String) : ModelsIntent
    data class Choose(val offer: Offer) : ModelsIntent
    data object Confirm : ModelsIntent
    data object DontConfirm : ModelsIntent
    data object Close : ModelsIntent
}

sealed interface ModelsEffect : SideEffect {
    data object Close : ModelsEffect
}
