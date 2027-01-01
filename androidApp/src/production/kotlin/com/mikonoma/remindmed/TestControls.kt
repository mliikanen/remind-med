package com.mikonoma.remindmed

import android.content.Context
import android.content.Intent
import com.mikonoma.remindmed.reminder.Timing

// The real app has no test controls. These signatures are shared with the `fake` flavor, which does.

@Suppress("UnusedParameter")
fun applyTestControls(context: Context, graph: AppGraph, intent: Intent) = Unit

@Suppress("UnusedParameter")
fun alarmTiming(context: Context) = Timing()
