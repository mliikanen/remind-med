package com.mikonoma.remindmed

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.mikonoma.remindmed.ui.RemindMedTheme
import com.mikonoma.remindmed.ui.TodayNavKey
import org.fuusio.kide.navigation.AppNavigation
import org.fuusio.kide.navigation.rememberAppNavBackStack

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) applyTestControls(this, graph, intent)
        setContent {
            // Today is always the first screen, so that going back leads there.
            RemindMedTheme { AppNavigation(rememberAppNavBackStack(TodayNavKey(graph))) }
        }
    }
}
