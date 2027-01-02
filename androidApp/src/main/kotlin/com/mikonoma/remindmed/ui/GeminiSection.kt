package com.mikonoma.remindmed.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mikonoma.noteparser.FailureKind
import com.mikonoma.noteparser.Place
import com.mikonoma.noteparser.engines.GoogleGemini
import com.mikonoma.noteparser.engines.PhoneModelStatus
import com.mikonoma.remindmed.R
import com.mikonoma.remindmed.notes.EngineItem
import com.mikonoma.remindmed.settings.SettingsIntent
import com.mikonoma.remindmed.settings.SettingsState
import com.mikonoma.remindmed.sync.AccountState

/** Google Gemini in the settings: how it reads notes, and what it still needs for that. */
@Composable
internal fun GeminiSection(service: EngineItem, state: SettingsState, onIntent: (SettingsIntent) -> Unit) =
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val way = service.model ?: return@Column AboutGemini { onIntent(SettingsIntent.ChooseModel) }
        Text(stringResource(R.string.reads_with_gemini, way.name))
        wayText(way.id)?.let { Small(it) }
        FilledTonalButton(onClick = { onIntent(SettingsIntent.ChooseModel) }, Modifier.testTag("choose-model")) { Text(stringResource(R.string.change_way)) }
        if (way.id == GoogleGemini.AUTOMATIC.id && state.account !is AccountState.SignedIn) Text(stringResource(R.string.gemini_signed_out))
        PhoneModelSection(state.phoneModel, onIntent)
        TextButton(onClick = { onIntent(SettingsIntent.Disconnect) }, Modifier.testTag("disconnect")) { Text(stringResource(R.string.stop_using)) }
    }

/** What is sent and to whom, before it is used. */
@Composable
internal fun AboutGemini(onChooseWay: () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Text(stringResource(R.string.gemini_text))
    FilledTonalButton(onChooseWay, Modifier.testTag("choose-way")) { Text(stringResource(R.string.choose_way)) }
}

@Composable
private fun PhoneModelSection(status: PhoneModelStatus, onIntent: (SettingsIntent) -> Unit) = when (status) {
    PhoneModelStatus.Unknown -> Unit

    PhoneModelStatus.NotPossible -> Small(stringResource(R.string.phone_model_not_possible))

    PhoneModelStatus.Ready -> Small(stringResource(R.string.phone_model_ready))

    is PhoneModelStatus.CanBeDownloaded -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (status.hasFailed) Text(stringResource(R.string.phone_model_failed), color = MaterialTheme.colorScheme.error)
        Text(stringResource(R.string.phone_model_missing))
        FilledTonalButton(onClick = {
            onIntent(SettingsIntent.DownloadModel)
        }, Modifier.testTag("download-phone-model")) { Text(stringResource(R.string.download_phone_model)) }
    }

    is PhoneModelStatus.Downloading -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.phone_model_downloading))
        when (val percent = status.percent) {
            null -> LinearProgressIndicator(Modifier.fillMaxWidth())
            else -> LinearProgressIndicator({ percent / WHOLE }, Modifier.fillMaxWidth())
        }
    }
}

private const val WHOLE = 100f

@Composable
private fun Small(text: String) = Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** What a way of reading means, or null if [id] is a model instead. */
@Composable
internal fun wayText(id: String): String? = when (id) {
    GoogleGemini.AUTOMATIC.id -> stringResource(R.string.way_automatic)
    GoogleGemini.ONLY_ON_PHONE.id -> stringResource(R.string.way_only_on_phone)
    else -> null
}

/** What happens to the note when the user fills in from it. */
@Composable
internal fun goesTo(service: EngineItem): String = when (service.model?.id) {
    GoogleGemini.AUTOMATIC.id -> stringResource(R.string.fill_in_goes_to_gemini)
    GoogleGemini.ONLY_ON_PHONE.id -> stringResource(R.string.fill_in_stays)
    else -> stringResource(R.string.fill_in_goes_to, service.name)
}

@Composable
internal fun placeText(place: Place): String = when (place) {
    Place.Online -> stringResource(R.string.read_online)

    is Place.Phone -> stringResource(
        when (place.onlineFailed) {
            null -> R.string.read_on_phone
            FailureKind.NO_CONNECTION -> R.string.read_on_phone_offline
            else -> R.string.read_on_phone_unusable
        },
    )
}
