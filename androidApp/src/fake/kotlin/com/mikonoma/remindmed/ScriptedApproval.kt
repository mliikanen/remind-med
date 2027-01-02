package com.mikonoma.remindmed

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.core.net.toUri
import com.mikonoma.remindmed.notes.Connecting
import com.mikonoma.remindmed.ui.RemindMedTheme

/** Stands in for the page that a service opens in the browser, and returns to the app as Android does from there. */
class ScriptedApproval : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RemindMedTheme {
                Column(Modifier.safeDrawingPadding()) {
                    Text("Scripted sign-in")
                    Button(onClick = ::approve, Modifier.testTag("scripted-approve")) { Text("Approve") }
                }
            }
        }
    }

    private fun approve() {
        val link = Connecting.RETURN_TO.toUri().buildUpon()
            .appendQueryParameter("state", intent.data?.getQueryParameter("state"))
            .appendQueryParameter("code", "scripted")
            .build()
        val flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        startActivity(Intent(Intent.ACTION_VIEW, link, this, MainActivity::class.java).addFlags(flags))
        finish()
    }

    companion object {
        const val ADDRESS = "remindmed-scripted://approve"
    }
}
