package com.mikonoma.remindmed.alarm

import android.app.KeyguardManager
import android.os.Bundle
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibratorManager
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mikonoma.remindmed.SnoozeIntent
import com.mikonoma.remindmed.graph
import com.mikonoma.remindmed.reminder.LONGEST_SNOOZE
import com.mikonoma.remindmed.reminder.Phase
import com.mikonoma.remindmed.reminder.SHORTEST_SNOOZE
import com.mikonoma.remindmed.reminder.SNOOZE_WINDOW
import com.mikonoma.remindmed.ringing.RingingEffect
import com.mikonoma.remindmed.ringing.RingingIntent
import com.mikonoma.remindmed.ringing.RingingProcessor
import com.mikonoma.remindmed.ui.RemindMedTheme
import com.mikonoma.remindmed.ui.RingingScreen
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.fuusio.kide.navigation.CollectSideEffects
import java.time.Duration

/** Shown over the lock screen while a reminder rings, and for a moment after a snooze so that more presses can change it. */
class RingingActivity : ComponentActivity() {
    private val scope = MainScope()
    private val processor by lazy { kept.processor }
    private val kept by viewModels<Kept> { viewModelFactory { initializer { Kept(RingingProcessor(graph.reminders, graph.lock)) } } }

    /** Keeps the answer that waits for the PIN when the activity is built again, as when the phone is turned. */
    private class Kept(val processor: RingingProcessor) : ViewModel() {
        override fun onCleared() = processor.close()
    }

    /** Android tells only the activity that asked, so a new one asks again. */
    private var mustAskAgain = false

    /** The length that the last vibration was for. */
    private var confirmed: Duration? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        mustAskAgain = processor.states.value.pending != null
        scope.launch {
            processor.states.map { it.phase to (it.choosing != null) }.distinctUntilChanged().collectLatest { (phase, isChoosing) ->
                keepScreenOn(phase != Phase.Held)
                if (isChoosing) return@collectLatest
                when (phase) {
                    is Phase.Ringing, Phase.Held -> return@collectLatest
                    is Phase.Snoozed -> confirmSnooze(phase)
                    Phase.Idle, is Phase.Paused -> Unit
                }
                // An answer that waits for the PIN is still to be recorded.
                processor.states.first { it.pending == null }
                finishAndRemoveTask()
            }
        }
        setContent {
            CollectSideEffects(processor) { effect ->
                when (effect) {
                    RingingEffect.AskToUnlock -> askToUnlock()
                }
            }
            val state by processor.states.collectAsState()
            RemindMedTheme {
                RingingScreen(
                    state.reminder,
                    state.choosing,
                    onAnswer = { doses, answer -> processor.dispatch(RingingIntent.AnswerDoses(doses, answer)) },
                    onSnooze = { processor.dispatch(RingingIntent.Snooze(it)) },
                )
            }
        }
    }

    /** Not during a call, which may be long. */
    private fun keepScreenOn(isOn: Boolean) {
        val flag = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        if (isOn) window.addFlags(flag) else window.clearFlags(flag)
    }

    private fun askToUnlock() {
        val callback = object : KeyguardManager.KeyguardDismissCallback() {
            override fun onDismissSucceeded() = processor.dispatch(RingingIntent.Unlocked)

            override fun onDismissCancelled() = processor.dispatch(RingingIntent.UnlockCancelled)

            // There was nothing to unlock. The processor looks for itself.
            override fun onDismissError() = processor.dispatch(RingingIntent.Unlocked)
        }
        getSystemService(KeyguardManager::class.java).requestDismissKeyguard(this, callback)
    }

    override fun onResume() {
        super.onResume()
        isInFront = true
        if (mustAskAgain) askToUnlock()
        mustAskAgain = false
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
    // During a call they change its volume.
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (!snoozes(keyCode)) return super.onKeyDown(keyCode, event)
        if (event.repeatCount == 0) processor.dispatch(RingingIntent.Snooze(SnoozeIntent.Press(isUp = keyCode == KeyEvent.KEYCODE_VOLUME_UP)))
        return true
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean = snoozes(keyCode) || super.onKeyUp(keyCode, event)

    private fun snoozes(keyCode: Int) =
        (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) && processor.states.value.phase != Phase.Held

    /** Vibrates once per press, or twice if it couldn't change the length, then waits for more. Each new press starts this again. */
    private suspend fun confirmSnooze(snooze: Phase.Snoozed) {
        val isAtLimit = snooze.length == confirmed && (confirmed == SHORTEST_SNOOZE || confirmed == LONGEST_SNOOZE)
        confirmed = snooze.length
        // The service ends the alarm's vibration at the same time, which would end this one too.
        delay(CONFIRM_DELAY_MS)
        getSystemService(VibratorManager::class.java).defaultVibrator.vibrate(
            if (isAtLimit) {
                VibrationEffect.createWaveform(
                    TWICE_MS,
                    NO_REPEAT,
                )
            } else {
                VibrationEffect.createOneShot(CONFIRM_MS, VibrationEffect.DEFAULT_AMPLITUDE)
            },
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
        private val TWICE_MS = longArrayOf(0, CONFIRM_MS, CONFIRM_MS, CONFIRM_MS)
        private const val NO_REPEAT = -1
    }
}
