package com.mikonoma.remindmed.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mikonoma.noteparser.ApiKey
import com.mikonoma.noteparser.FailureKind
import com.mikonoma.remindmed.R
import com.mikonoma.remindmed.notes.EngineChoice
import com.mikonoma.remindmed.notes.EngineItem
import com.mikonoma.remindmed.settings.EngineTest
import com.mikonoma.remindmed.settings.SettingsEffect
import com.mikonoma.remindmed.settings.SettingsIntent
import com.mikonoma.remindmed.settings.SettingsProcessor
import com.mikonoma.remindmed.settings.SettingsState
import org.fuusio.kide.navigation.CollectSideEffects

@Composable
fun SettingsScreen(processor: SettingsProcessor, onClose: () -> Unit) {
    val state by processor.states.collectAsStateWithLifecycle()
    CollectSideEffects(processor) { effect ->
        when (effect) {
            SettingsEffect.Close -> onClose()
        }
    }
    LaunchedEffect(processor) { processor.dispatch(SettingsIntent.Show) }
    Settings(state, processor::dispatch)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Settings(state: SettingsState, onIntent: (SettingsIntent) -> Unit) {
    Scaffold(
        Modifier.imePadding(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                navigationIcon = {
                    IconButton(onClick = { onIntent(SettingsIntent.Close) }) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.close)) }
                },
            )
        },
    ) { insets ->
        val choice = state.choice ?: return@Scaffold
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(insets).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Engines(choice, onIntent)
            choice.engines.find { it.id == choice.chosen }?.let { Engine(it, state.test, onIntent) }
        }
    }
}

@Composable
private fun Engines(choice: EngineChoice, onIntent: (SettingsIntent) -> Unit) = FormSection(R.string.reading_notes, problem = null) {
    Text(stringResource(R.string.reading_notes_text))
    if (choice.engines.isEmpty()) {
        Text(stringResource(R.string.no_engines))
    } else {
        Choice(stringResource(R.string.no_engine_chosen), choice.chosen == null) { onIntent(SettingsIntent.Choose(null)) }
        choice.engines.forEach { engine -> Choice(engine.name, choice.chosen == engine.id) { onIntent(SettingsIntent.Choose(engine.id)) } }
    }
}

@Composable
private fun Engine(engine: EngineItem, test: EngineTest?, onIntent: (SettingsIntent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.engine_sends, engine.name))
        Text(stringResource(R.string.engine_key_from, engine.keyHint.page))
        engine.keyHint.advice?.let { Text(it) }
        KeyField(engine, onSave = { onIntent(SettingsIntent.SaveKey(it)) })
        if (engine.keyEnding != null) {
            Text(if (engine.keyEnding.isEmpty()) stringResource(R.string.key_saved) else stringResource(R.string.key_saved_ending, engine.keyEnding))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = {
                    onIntent(SettingsIntent.Test)
                }, enabled = test != EngineTest.Running) { Text(stringResource(R.string.test_engine)) }
                TextButton(onClick = { onIntent(SettingsIntent.RemoveKey) }) { Text(stringResource(R.string.remove_key)) }
            }
            TestResult(engine, test)
        }
    }
}

/** What is typed stays here until it is saved: not in the screen's state, and not in what Android keeps of the screen. */
@Composable
private fun KeyField(engine: EngineItem, onSave: (ApiKey) -> Unit) {
    // Not rememberTextFieldState, which Android would keep.
    val text = remember(engine.id) { TextFieldState() }
    val key = ApiKey.of(text.text.toString())
    OutlinedSecureTextField(
        text,
        Modifier.fillMaxWidth(),
        label = { Text(stringResource(if (engine.hasKey) R.string.new_api_key else R.string.api_key)) },
    )
    FilledTonalButton(
        onClick = {
            key?.let(onSave)
            text.clearText()
        },
        enabled = key != null,
    ) { Text(stringResource(R.string.save_key)) }
}

@Composable
private fun TestResult(engine: EngineItem, test: EngineTest?) {
    val modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    when (test) {
        null -> Unit

        EngineTest.Running -> CircularProgressIndicator(Modifier.size(24.dp))

        EngineTest.Works -> Text(stringResource(R.string.test_works), modifier)

        is EngineTest.Failed -> {
            val text = if (test.kind == FailureKind.UNREADABLE) stringResource(R.string.test_unreadable, engine.name) else failureText(test.kind, engine.name)
            Text(text, modifier, color = MaterialTheme.colorScheme.error)
        }
    }
}
