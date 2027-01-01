package com.mikonoma.remindmed

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mikonoma.remindmed.ui.AppNavigation
import com.mikonoma.remindmed.ui.NotificationsNeededDialog
import com.mikonoma.remindmed.ui.RemindMedTheme

class MainActivity : ComponentActivity() {
    private val preferences by lazy { getSharedPreferences("first-use", MODE_PRIVATE) }
    private val askForNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { findProblems() }
    private var explainNotifications by mutableStateOf(false)
    private var problems by mutableStateOf(emptyList<Problem>())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) applyTestControls(app, intent)
        explainNotifications = !preferences.getBoolean(ASKED, false) &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        setContent {
            val reminder by app.reminder.collectAsStateWithLifecycle()
            val overview by app.overview.collectAsStateWithLifecycle()
            RemindMedTheme {
                AppNavigation(
                    reminder = reminder,
                    overview = overview,
                    // Not while Android is still to ask: the answer may solve it.
                    problems = if (explainNotifications) emptyList() else problems,
                    onFix = { startActivity(it.settings(this)) },
                    onAnswer = app.engine::answer,
                    onSnooze = app.engine::snooze,
                    onEdit = app::edit,
                )
                if (explainNotifications) NotificationsNeededDialog(onContinue = ::requestNotifications)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        findProblems()
    }

    private fun findProblems() {
        problems = Problem.entries.filter { it.exists(this) }
    }

    private fun requestNotifications() {
        preferences.edit { putBoolean(ASKED, true) }
        explainNotifications = false
        askForNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private companion object {
        const val ASKED = "asked-for-notifications"
    }
}
