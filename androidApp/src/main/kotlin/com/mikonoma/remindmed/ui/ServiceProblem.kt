package com.mikonoma.remindmed.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import com.mikonoma.noteparser.FailureKind
import com.mikonoma.remindmed.R
import com.mikonoma.remindmed.notes.Connecting
import com.mikonoma.remindmed.notes.EngineItem

/** What went wrong with [service], in words that the user can act on. */
@Composable
fun failureText(kind: FailureKind, service: EngineItem?): String {
    val (name, model) = service?.name.orEmpty() to service.readerName
    return when (kind) {
        FailureKind.NO_CONNECTION -> stringResource(R.string.failed_no_connection)
        FailureKind.KEY_REFUSED -> stringResource(R.string.failed_key, name)
        FailureKind.NO_CREDIT -> stringResource(R.string.failed_credit, name)
        FailureKind.TOO_MANY_REQUESTS -> stringResource(R.string.failed_too_many, model)
        FailureKind.MODEL_GONE -> stringResource(R.string.failed_model_gone, model, name)
        FailureKind.NOT_PRIVATE -> stringResource(R.string.failed_not_private, model)
        FailureKind.TIMED_OUT -> stringResource(R.string.failed_timeout, model)
        FailureKind.UNREADABLE -> stringResource(R.string.failed_unreadable)
        FailureKind.NOT_SIGNED_IN -> stringResource(R.string.failed_not_signed_in)
        FailureKind.NO_PHONE_MODEL -> stringResource(R.string.failed_no_phone_model)
        FailureKind.OTHER -> stringResource(R.string.failed_other, name)
    }
}

/** Who reads the notes, for the user. A way of reading has no name of its own that would say it. */
val EngineItem?.readerName: String get() = (if (this?.usesAppAccount == true) name else this?.model?.name).orEmpty()

/** What the user can do about it. The app does none of it by itself, least of all change the model. */
@Composable
fun WaysOn(
    kind: FailureKind,
    service: EngineItem?,
    connecting: Connecting.Progress,
    onConnect: () -> Unit,
    onChooseModel: () -> Unit,
    onOpenSettings: () -> Unit = {},
) {
    val context = LocalContext.current
    if (kind == FailureKind.KEY_REFUSED && service != null) ConnectButton(service, connecting, stringResource(R.string.connect_again), onConnect)
    FlowRow {
        if (kind == FailureKind.NO_CREDIT) {
            service?.connection?.creditPage?.let { page ->
                TextButton(onClick = { context.openPage(page) }, Modifier.testTag("add-credit")) { Text(stringResource(R.string.add_credit)) }
            }
            service?.connection?.keysPage?.let { page ->
                TextButton(onClick = { context.openPage(page) }, Modifier.testTag("key-limit")) { Text(stringResource(R.string.key_limit)) }
            }
        }
        if (kind in SETTINGS_HELP) TextButton(onOpenSettings, Modifier.testTag("open-settings")) { Text(stringResource(R.string.open_settings)) }
        if (kind in ANOTHER_MODEL_HELPS &&
            service?.usesAppAccount != true
        ) {
            TextButton(onChooseModel, Modifier.testTag("choose-another-model")) { Text(stringResource(R.string.choose_another_model)) }
        }
    }
}

private val SETTINGS_HELP = setOf(FailureKind.NOT_SIGNED_IN, FailureKind.NO_PHONE_MODEL)

private val ANOTHER_MODEL_HELPS =
    setOf(FailureKind.NO_CREDIT, FailureKind.TOO_MANY_REQUESTS, FailureKind.MODEL_GONE, FailureKind.NOT_PRIVATE, FailureKind.TIMED_OUT)

/** In a browser tab on top of the app, so that going back returns here. */
fun Context.openPage(url: String) {
    // All that a custom tab needs. Without it, the page would open in the browser's own window.
    val tab = Bundle().apply { putBinder("android.support.customtabs.extra.SESSION", null) }
    try {
        startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).putExtras(tab))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, R.string.no_browser, Toast.LENGTH_LONG).show()
    }
}
