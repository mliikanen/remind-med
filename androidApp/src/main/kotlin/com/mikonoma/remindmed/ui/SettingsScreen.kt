package com.mikonoma.remindmed.ui

import android.app.Activity
import androidx.activity.compose.LocalActivity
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mikonoma.noteparser.ApiKey
import com.mikonoma.noteparser.Connection
import com.mikonoma.remindmed.R
import com.mikonoma.remindmed.notes.Connecting
import com.mikonoma.remindmed.notes.EngineChoice
import com.mikonoma.remindmed.notes.EngineItem
import com.mikonoma.remindmed.settings.SettingsEffect
import com.mikonoma.remindmed.settings.SettingsIntent
import com.mikonoma.remindmed.settings.SettingsProcessor
import com.mikonoma.remindmed.settings.SettingsState
import com.mikonoma.remindmed.sync.AccountState
import org.fuusio.kide.navigation.CollectSideEffects
import java.time.LocalDate

@Composable
fun SettingsScreen(processor: SettingsProcessor, onClose: () -> Unit, onShowModels: () -> Unit, onSignIn: (Activity) -> Unit) {
    val activity = LocalActivity.current
    val context = LocalContext.current
    val state by processor.states.collectAsStateWithLifecycle()
    CollectSideEffects(processor) { effect ->
        when (effect) {
            SettingsEffect.Close -> onClose()
            SettingsEffect.ShowModels -> onShowModels()
            SettingsEffect.AskGoogle -> activity?.let(onSignIn)
            is SettingsEffect.OpenPage -> context.openPage(effect.url)
        }
    }
    LaunchedEffect(processor) { processor.dispatch(SettingsIntent.Show) }
    Settings(state, processor::dispatch)
    val losesChanges = (state.account as? AccountState.SignedIn)?.wouldLoseChanges == true
    if (state.isSigningOut || losesChanges) SignOutDialog(losesChanges, processor::dispatch)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Settings(state: SettingsState, onIntent: (SettingsIntent) -> Unit) {
    Scaffold(
        Modifier.imePadding().screenTag("settings-screen"),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                navigationIcon = {
                    IconButton(onClick = {
                        onIntent(SettingsIntent.Close)
                    }, Modifier.testTag("settings-close")) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.close)) }
                },
            )
        },
    ) { insets ->
        val choice = state.choice ?: return@Scaffold
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(insets).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            state.account?.let { AccountSection(it, onIntent) }
            Services(choice, onIntent)
            choice.current?.let { if (it.usesAppAccount) GeminiSection(it, state, onIntent) else Service(it, state.connecting, onIntent) }
            Scanning(state.registerDate)
        }
    }
}

@Composable
private fun Services(choice: EngineChoice, onIntent: (SettingsIntent) -> Unit) = FormSection(R.string.reading_notes, problem = null) {
    Text(stringResource(R.string.reading_notes_text))
    if (choice.engines.isEmpty()) Text(stringResource(R.string.no_engines))
    // One service is nothing to choose.
    if (choice.engines.size > 1) {
        choice.engines.forEach { engine -> Choice(engine.name, "service", choice.chosen == engine.id) { onIntent(SettingsIntent.Choose(engine.id)) } }
    }
}

@Composable
private fun Scanning(registerDate: LocalDate?) = FormSection(R.string.scanning, problem = null) {
    Text(stringResource(R.string.scanning_text))
    if (registerDate != null) Text(stringResource(R.string.scanning_register, dateWithYear(registerDate)))
}

@Composable
private fun Service(service: EngineItem, connecting: Connecting.Progress, onIntent: (SettingsIntent) -> Unit) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when (val connection = service.connection) {
            is Connection.PastedKey -> {
                Text(connection.advice)
                TextButton(onClick = { context.openPage(connection.keysPage) }, Modifier.testTag("get-key")) { Text(stringResource(R.string.get_key)) }
                KeyField(service, onSave = { onIntent(SettingsIntent.SaveKey(it)) })
            }

            is Connection.SignIn -> if (!service.isConnected) SignIn(service, connecting, onIntent)

            // It has a section of its own.
            Connection.AppAccount -> Unit
        }
        if (!service.isConnected) return@Column
        service.problem?.let { problem ->
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.errorContainer)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.service_unusable, service.name), style = MaterialTheme.typography.titleSmall)
                    Text(failureText(problem.kind, service))
                    WaysOn(
                        problem.kind,
                        service,
                        connecting,
                        onConnect = { onIntent(SettingsIntent.Connect) },
                        onChooseModel = { onIntent(SettingsIntent.ChooseModel) },
                    )
                }
            }
        }
        ChosenModel(service, onIntent)
        Text(stringResource(R.string.disconnect_text, service.name))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { onIntent(SettingsIntent.Disconnect) }, Modifier.testTag("disconnect")) { Text(stringResource(R.string.disconnect)) }
            service.connection.keysPage?.let { page ->
                TextButton(onClick = { context.openPage(page) }, Modifier.testTag("manage-keys")) { Text(stringResource(R.string.manage_keys)) }
            }
        }
    }
}

@Composable
private fun SignIn(service: EngineItem, connecting: Connecting.Progress, onIntent: (SettingsIntent) -> Unit) {
    Text(stringResource(R.string.connect_text, service.name))
    ConnectButton(service, connecting, stringResource(R.string.connect, service.name)) { onIntent(SettingsIntent.Connect) }
}

/** Also says how connecting goes once the browser has come back. */
@Composable
fun ConnectButton(service: EngineItem, connecting: Connecting.Progress, label: String, onConnect: () -> Unit) {
    if (connecting is Connecting.Progress.Failed) {
        Text(stringResource(R.string.connecting_failed, service.name), color = MaterialTheme.colorScheme.error)
    }
    if (connecting == Connecting.Progress.Finishing) {
        CircularProgressIndicator(Modifier.size(24.dp))
    } else {
        FilledTonalButton(onConnect, Modifier.testTag("connect")) { Text(label) }
    }
}

@Composable
private fun ChosenModel(service: EngineItem, onIntent: (SettingsIntent) -> Unit) {
    val model = service.model
    if (model == null) {
        Text(stringResource(R.string.connected_no_model, service.name))
    } else {
        Text(stringResource(R.string.connected_with_model, model.name, service.name))
        Text(costText(model.price), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ModelWarning(service)
    }
    FilledTonalButton(onClick = { onIntent(SettingsIntent.ChooseModel) }, Modifier.testTag("choose-model")) {
        Text(stringResource(if (model == null) R.string.choose_model else R.string.change_model))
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
        Modifier.fillMaxWidth().testTag("api-key"),
        label = { Text(stringResource(if (engine.isConnected) R.string.new_api_key else R.string.api_key)) },
    )
    FilledTonalButton(
        onClick = {
            key?.let(onSave)
            text.clearText()
        },
        Modifier.testTag("save-key"),
        enabled = key != null,
    ) { Text(stringResource(R.string.save_key)) }
}
