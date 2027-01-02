package com.mikonoma.remindmed

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.mikonoma.remindmed.notes.Connecting
import com.mikonoma.remindmed.ui.RemindMedTheme
import com.mikonoma.remindmed.ui.TodayNavKey
import kotlinx.coroutines.launch
import org.fuusio.kide.navigation.AppNavigation
import org.fuusio.kide.navigation.rememberAppNavBackStack

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) applyTestControls(this, graph, intent)
        graph.onOpened(isAnew = savedInstanceState == null)
        onLink(intent)
        lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.STARTED) { graph.followAccount() } }
        setContent {
            // Today is always the first screen, so that going back leads there.
            RemindMedTheme { AppNavigation(rememberAppNavBackStack(TodayNavKey(graph))) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        onLink(intent)
    }

    /** The same one again, as after a rotation, does nothing: a sign-in is finished once. */
    private fun onLink(intent: Intent) {
        val link = intent.data ?: return
        if ("${link.scheme}://${link.host}${link.path}" ==
            Connecting.RETURN_TO
        ) {
            graph.onSignedIn(link.getQueryParameter("state"), link.getQueryParameter("code"))
        }
    }
}
