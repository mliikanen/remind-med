package com.mikonoma.remindmed

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.core.content.IntentCompat
import com.mikonoma.remindmed.ui.RemindMedTheme

/** In place of the phone's camera app. */
fun photoIntent(context: Context, camera: Intent): Intent = camera.setClass(context, ScriptedCamera::class.java)

/** "Takes" a photo of one of a few made-up labels, which `scripts/draw-scripted-labels.py` draws. */
class ScriptedCamera : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RemindMedTheme {
                Column(Modifier.safeDrawingPadding()) {
                    Text("Scripted camera")
                    LABELS.forEach { label -> Button(onClick = { take(label) }, Modifier.testTag("scripted-label")) { Text(label) } }
                }
            }
        }
    }

    private fun take(label: String) {
        val target = checkNotNull(IntentCompat.getParcelableExtra(intent, MediaStore.EXTRA_OUTPUT, Uri::class.java))
        assets.open("labels/$label.jpg").use { photo -> checkNotNull(contentResolver.openOutputStream(target)).use(photo::copyTo) }
        setResult(RESULT_OK)
        finish()
    }

    private companion object {
        val LABELS = listOf("sticker", "new sticker", "package", "blurred")
    }
}
