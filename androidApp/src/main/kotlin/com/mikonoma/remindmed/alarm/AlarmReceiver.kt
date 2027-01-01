package com.mikonoma.remindmed.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.mikonoma.remindmed.graph

/** Receives the scheduled wake-up, the only thing that starts the sound. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = context.graph.engine.wake(fromAlarm = true)
}

/** Restores the alarm after a restart or app update, and moves it when the clock or time zone changes. */
class RecoveryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action in ACTIONS) context.graph.engine.wake()
    }

    private companion object {
        val ACTIONS = setOf(
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
        )
    }
}

/** The snooze button of the notification. */
class SnoozeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = context.graph.engine.snooze()
}
