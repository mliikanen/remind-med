package com.mikonoma.remindmed.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mikonoma.noteparser.Flaw
import com.mikonoma.noteparser.Offer
import com.mikonoma.noteparser.Price
import com.mikonoma.noteparser.Suitability
import com.mikonoma.remindmed.R
import com.mikonoma.remindmed.notes.EngineItem
import com.mikonoma.remindmed.settings.LiveList
import com.mikonoma.remindmed.settings.ModelsEffect
import com.mikonoma.remindmed.settings.ModelsIntent
import com.mikonoma.remindmed.settings.ModelsProcessor
import com.mikonoma.remindmed.settings.ModelsState
import org.fuusio.kide.navigation.CollectSideEffects
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.ceil

@Composable
fun ModelsScreen(processor: ModelsProcessor, onClose: () -> Unit) {
    val state by processor.states.collectAsStateWithLifecycle()
    CollectSideEffects(processor) { effect ->
        when (effect) {
            ModelsEffect.Close -> onClose()
        }
    }
    LaunchedEffect(processor) { processor.dispatch(ModelsIntent.Show) }
    Models(state, processor::dispatch)
    state.asksAbout?.let { offer ->
        AlertDialog(
            onDismissRequest = { processor.dispatch(ModelsIntent.DontConfirm) },
            modifier = Modifier.screenTag("use-anyway-dialog"),
            title = { Text(stringResource(R.string.use_anyway_title, offer.model.name)) },
            text = {
                Text(
                    listOfNotNull(
                        offer.model.flaw?.let {
                            flawText(it) + " " + stringResource(R.string.use_anyway_text)
                        },
                        offer.ends?.let { stringResource(R.string.use_anyway_ends) },
                    ).joinToString("\n\n"),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    processor.dispatch(ModelsIntent.Confirm)
                }, Modifier.testTag("use-anyway-dialog-confirm")) { Text(stringResource(R.string.use_anyway)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    processor.dispatch(ModelsIntent.DontConfirm)
                }, Modifier.testTag("use-anyway-dialog-cancel")) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Models(state: ModelsState, onIntent: (ModelsIntent) -> Unit) {
    Scaffold(
        Modifier.imePadding().screenTag("models-screen"),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (state.service?.usesAppAccount == true) R.string.choose_way else R.string.choose_model)) },
                navigationIcon = {
                    IconButton(onClick = {
                        onIntent(ModelsIntent.Close)
                    }, Modifier.testTag("models-close")) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.close)) }
                },
            )
        },
    ) { insets ->
        val service = state.service ?: return@Scaffold
        LazyColumn(Modifier.padding(insets).fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
            item { Text(if (service.usesAppAccount) stringResource(R.string.gemini_text) else stringResource(R.string.choose_model_text, service.name)) }
            item { ListStatus(state.list, service.name) }
            if (state.isShowingMore) item { SearchField(state.search) { onIntent(ModelsIntent.Search(it)) } }
            for ((suitability, offers) in state.groups) {
                // Two ways of reading need no groups.
                if (state.list != LiveList.None) item(key = suitability) { GroupTitle(suitability) }
                items(offers, key = { it.model.id }) { offer ->
                    ModelRow(offer, offer.model.id == service.model?.id, state.isPossible(offer)) { onIntent(ModelsIntent.Choose(offer)) }
                }
            }
            if (!state.isShowingMore && state.list != LiveList.None && state.more > 0) {
                item {
                    TextButton(onClick = {
                        onIntent(ModelsIntent.ShowMore)
                    }, Modifier.testTag("more-models")) { Text(stringResource(R.string.more_models, state.more)) }
                }
            }
            val leftOut = (state.list as? LiveList.Loaded)?.leftOut ?: 0
            if (state.isShowingMore &&
                leftOut > 0
            ) {
                item { Hint(pluralStringResource(R.plurals.models_left_out, leftOut, leftOut), Modifier.padding(top = 24.dp)) }
            }
        }
    }
}

@Composable
private fun ListStatus(list: LiveList, service: String) = when (list) {
    LiveList.Loading -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 16.dp))
    LiveList.Failed -> Text(stringResource(R.string.models_not_loaded, service), Modifier.padding(top = 16.dp), color = MaterialTheme.colorScheme.error)
    is LiveList.Loaded -> Unit
    LiveList.None -> Spacer(Modifier.height(16.dp))
}

@Composable
private fun SearchField(search: String, onSearch: (String) -> Unit) = OutlinedTextField(
    search,
    onSearch,
    Modifier.fillMaxWidth().padding(top = 16.dp).testTag("search-models"),
    label = { Text(stringResource(R.string.search_models)) },
    singleLine = true,
)

@Composable
private fun GroupTitle(suitability: Suitability) = Column(Modifier.padding(top = 24.dp, bottom = 8.dp)) {
    val (title, hint) = when (suitability) {
        Suitability.TESTED -> R.string.models_tested to R.string.models_tested_hint
        Suitability.PROMISING -> R.string.models_promising to R.string.models_promising_hint
        Suitability.UNTESTED -> R.string.models_untested to R.string.models_untested_hint
        Suitability.NOT_RECOMMENDED -> R.string.models_not_recommended to R.string.models_not_recommended_hint
    }
    Text(stringResource(title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    Hint(stringResource(hint))
}

@Composable
private fun Hint(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun ModelRow(offer: Offer, isChosen: Boolean, isPossible: Boolean, onChoose: () -> Unit) = Row(
    Modifier.testTag(
        "model",
    ).fillMaxWidth().heightIn(min = 56.dp).selectable(isChosen, isPossible, role = Role.RadioButton, onClick = onChoose).padding(vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    RadioButton(isChosen, onClick = null, enabled = isPossible)
    Column(Modifier.padding(start = 16.dp)) {
        Text(offer.model.name)
        val way = wayText(offer.model.id)
        Hint(way ?: listOfNotNull(offer.maker, costText(offer.model.price)).joinToString(" · "))
        if (!isPossible) Hint(stringResource(R.string.phone_model_not_possible))
        if (way == null) offer.model.flaw?.let { Hint(flawText(it)) }
        offer.ends?.let { Hint(stringResource(R.string.model_ends, it.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)))) }
    }
}

@Composable
private fun flawText(flaw: Flaw) = stringResource(
    when (flaw) {
        Flaw.WRONG_DAYS -> R.string.flaw_wrong_days
        Flaw.OBEYS_NOTES -> R.string.flaw_obeys_notes
        Flaw.OFTEN_UNREADABLE -> R.string.flaw_often_unreadable
    },
)

/** About the chosen model, unless it has passed our evals. */
@Composable
fun ModelWarning(service: EngineItem) {
    val flaw = service.flaw
    when {
        flaw != null -> Text(flawText(flaw) + " " + stringResource(R.string.use_anyway_text))
        !service.isModelTested -> Text(stringResource(R.string.model_untested))
    }
}

@Composable
fun costText(price: Price?): String = when {
    price == null -> stringResource(R.string.cost_unknown)
    price.isFree -> stringResource(R.string.cost_free)
    price.centsForNote < 1 -> stringResource(R.string.cost_below_cent)
    else -> ceil(price.centsForNote).toInt().let { pluralStringResource(R.plurals.cost_cents, it, it) }
}
