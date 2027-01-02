package com.mikonoma.remindmed.previews

import androidx.compose.runtime.Composable
import com.mikonoma.noteparser.ApiKey
import com.mikonoma.noteparser.Connection
import com.mikonoma.noteparser.HttpRequest
import com.mikonoma.noteparser.HttpResponse
import com.mikonoma.noteparser.Model
import com.mikonoma.noteparser.Price
import com.mikonoma.noteparser.Verdict
import com.mikonoma.remindmed.notes.ChosenModel
import com.mikonoma.remindmed.notes.EngineChoice
import com.mikonoma.remindmed.notes.EngineItem
import com.mikonoma.remindmed.settings.SettingsState
import com.mikonoma.remindmed.ui.RemindMedTheme
import com.mikonoma.remindmed.ui.Settings

private object SignInPreview : Connection.SignIn {
    override val keysPage = ""

    override fun page(challenge: String, state: String, returnTo: String) = ""

    override fun exchange(code: String, verifier: String) = HttpRequest("", emptyMap(), body = null)

    override fun key(response: HttpResponse): ApiKey? = null
}

private val price = Price(0.1, 0.5)

internal val service = EngineItem(
    id = "service",
    name = "Note Service",
    connection = SignInPreview,
    catalogue = null,
    models = listOf(Model("model", "Reader 1", Verdict.TESTED, price)),
    keyEnding = "1234",
    model = ChosenModel("model", "Reader 1", price = price),
    problem = null,
)

@ScreenshotTest
@LightAndDark
@Composable
fun SettingsConnected() = Settings(service)

@ScreenshotTest
@LongLightAndDark
@Composable
fun SettingsNotConnected() = Settings(service.copy(keyEnding = null, model = null))

@Composable
private fun Settings(service: EngineItem) = RemindMedTheme { Settings(SettingsState(EngineChoice(listOf(service), service.id), registerDate = monday), {}) }
