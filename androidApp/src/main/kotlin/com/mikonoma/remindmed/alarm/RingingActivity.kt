package com.mikonoma.remindmed.alarm

import android.os.Bundle
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibratorManager
import android.util.Log
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.mikonoma.remindmed.app
import com.mikonoma.remindmed.reminder.Phase
import com.mikonoma.remindmed.reminder.SNOOZE_WINDOW
import com.mikonoma.remindmed.ui.RemindMedTheme
import com.mikonoma.remindmed.ui.RingingScreen
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** Shown over the lock screen while a reminder rings, and for a moment after a snooze so that more presses can add to it. */
class RingingActivity : ComponentActivity() {
    private val scope = MainScope()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        scope.launch {
            app.engine.state.collectLatest { state ->
                when (state.phase) {
                    is Phase.Ringing -> return@collectLatest
                    is Phase.Snoozed -> confirmSnooze()
                    Phase.Idle, is Phase.Paused -> Unit
                }
                finishAndRemoveTask()
            }
        }
        setContent {
            val reminder by app.reminder.collectAsState()
            RemindMedTheme { RingingScreen(reminder, onAnswer = app.engine::answer, onSnooze = app.engine::snooze) }
        }
    }

    override fun onResume() {
        super.onResume()
        isInFront = true
    }

    override fun onStop() {
        super.onStop()
        // Stopped with the display off means it was in front until then.
        if (getSystemService(PowerManager::class.java).isInteractive) isInFront = false
    }

    override fun onDestroy() {
        isInFront = false
        scope.cancel()
        super.onDestroy()
    }

    // Both events of a volume key are taken, so the system never changes the volume. A held key counts once.
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (!isVolumeKey(keyCode)) return super.onKeyDown(keyCode, event)
        if (event.repeatCount == 0) {
            app.engine.snooze()
            Log.i("RemindMed", "volume press: ${app.engine.state.value.phase}")
        }
        return true
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean = isVolumeKey(keyCode) || super.onKeyUp(keyCode, event)

    private fun isVolumeKey(keyCode: Int) = keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN

    /** Vibrates once per press, then waits for more. Each new press starts this again. */
    private suspend fun confirmSnooze() {
        // The service ends the alarm's vibration at the same time, which would end this one too.
        delay(CONFIRM_DELAY_MS)
        getSystemService(VibratorManager::class.java).defaultVibrator.vibrate(
            VibrationEffect.createOneShot(CONFIRM_MS, VibrationEffect.DEFAULT_AMPLITUDE),
            VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM),
        )
        delay(SNOOZE_WINDOW.toMillis() - CONFIRM_DELAY_MS)
    }

    companion object {
        /** Whether this is what the display shows, or showed when it turned off. */
        @Volatile
        var isInFront = false
            private set

        private const val CONFIRM_DELAY_MS = 150L
        private const val CONFIRM_MS = 80L
    }
}
