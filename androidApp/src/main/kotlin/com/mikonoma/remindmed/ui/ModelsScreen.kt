package com.mikonoma.remindmed.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mikonoma.noteparser.Model
import com.mikonoma.noteparser.Price
import com.mikonoma.remindmed.R
import com.mikonoma.remindmed.settings.ModelsEffect
import com.mikonoma.remindmed.settings.ModelsIntent
import com.mikonoma.remindmed.settings.ModelsProcessor
import com.mikonoma.remindmed.settings.ModelsState
import org.fuusio.kide.navigation.CollectSideEffects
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
    state.asksAbout?.let { model ->
        AlertDialog(
            onDismissRequest = { processor.dispatch(ModelsIntent.DontConfirm) },
            title = { Text(stringResource(R.string.use_anyway_title, model.name)) },
            text = { Text(stringResource(R.string.use_anyway_text)) },
            confirmButton = { TextButton(onClick = { processor.dispatch(ModelsIntent.Confirm) }) { Text(stringResource(R.string.use_anyway)) } },
            dismissButton = { TextButton(onClick = { processor.dispatch(ModelsIntent.DontConfirm) }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Models(state: ModelsState, onIntent: (ModelsIntent) -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.choose_model)) },
                navigationIcon = {
                    IconButton(onClick = { onIntent(ModelsIntent.Close) }) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.close)) }
                },
            )
        },
    ) { insets ->
        val service = state.service ?: return@Scaffold
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(insets).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Text(stringResource(R.string.choose_model_text, service.name))
            for ((title, models) in listOf(R.string.models_tested to state.tested, R.string.models_not_recommended to state.notRecommended)) {
                if (models.isEmpty()) continue
                FormSection(title, problem = null) {
                    models.forEach { model -> ModelRow(model, model.id == service.model?.id) { onIntent(ModelsIntent.Choose(model)) } }
                }
            }
        }
    }
}

@Composable
private fun ModelRow(model: Model, isChosen: Boolean, onChoose: () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 56.dp).selectable(isChosen, role = Role.RadioButton, onClick = onChoose),
    verticalAlignment = Alignment.CenterVertically,
) {
    RadioButton(isChosen, onClick = null)
    Column(Modifier.padding(start = 16.dp)) {
        Text(model.name)
        Text(costText(model.price), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun costText(price: Price?): String = when {
    price == null -> stringResource(R.string.cost_unknown)
    price.isFree -> stringResource(R.string.cost_free)
    price.centsForNote < 1 -> stringResource(R.string.cost_below_cent)
    else -> ceil(price.centsForNote).toInt().let { pluralStringResource(R.plurals.cost_cents, it, it) }
}
