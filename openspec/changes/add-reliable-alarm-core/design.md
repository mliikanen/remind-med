# Design

## Context

See proposal.md for motivation. The repository has no code yet. Toolchain versions, flavors and Maestro conventions follow driving-log where they fit. Later changes add schedules, history and multi-phone sync, so dose identity and answering must not assume a single phone.

Platform constraints that shape the approach:

- Exact-alarm apps may use a `systemExempted` foreground service to continue alarms ([service types](https://developer.android.com/develop/background-work/services/fgs/service-types)).
- A full-screen intent opens the activity only when the phone is locked or its screen is off; otherwise it is a heads-up notification ([FSI limits](https://source.android.com/docs/core/permissions/fsi-limits)).
- Android 17 restricts background audio, with an exemption for alarm audio from apps with exact-alarm permission ([background audio](https://developer.android.com/about/versions/17/changes/bg-audio)).
- A force-stopped or newly installed app can't run until it is opened.

## Goals / Non-Goals

**Goals:**
- One code path decides what rings, whatever woke the app.
- All time rules are testable on the JVM without Android.
- Losing the process at any moment loses no reminder.

**Non-Goals:**
- iOS or Kotlin Multiplatform.
- Volume-key snooze while the phone is unlocked and another app is in front. The notification button covers it.
- Any production setting for ring or snooze lengths.

## Decisions

### 1. A pure reconcile function at the centre

Every trigger (alarm, boot, update, app start, clock change, answer, snooze) calls `reconcile(state, now, zone)`. It returns the new state plus what to do: ring or be quiet, and when to wake next. A thin Android layer saves the state, then schedules, then starts or stops sound, always in that order. Calls are serialized.

Why: recovery and normal operation can't drift apart, and repeatability is a property of one function. Alternative: a handler per event. Rejected, because each would need its own version of the "missed" and "most recent" rules.

How it tells a missed reminder from an overlapping one: a reminder first seen more than 3 minutes after its due time came due while the app couldn't run. Then everything older that is unanswered becomes missed. Otherwise reminders overlap and ring as one.

### 2. One scheduled alarm: the next moment anything must happen

Only the earliest wake-up (due time, snooze end, next ring, watchdog) is scheduled, with `AlarmManager.setAlarmClock`, which is exact and works in Doze. Permission: `USE_EXACT_ALARM`, granted without a prompt.

Why: one alarm can't get out of step with the stored state. Trade-off: a failed wake-up breaks the chain, so every start of the process also reconciles.

### 3. A watchdog while ringing

Before the sound starts the next wake-up is set to 1 minute ahead, and each such wake-up sets the next. If the process dies, that alarm restarts the ringing. The service's own restart is a bonus, not relied on.

### 4. Ringing runs in a foreground service

The spec allows 3 minutes of delay; exact alarms normally ring within seconds, and no extra work is spent on precision beyond that. The notification asks to be shown immediately, because Android otherwise holds it, and with it the ringing screen, back for 10 seconds.

A `systemExempted` service owns sound and vibration; the activity only displays state. Sound uses `USAGE_ALARM`, so it follows the alarm volume. Before first unlock the chosen alarm sound may be unreadable, so a bundled sound is the fallback.

Only the alarm starts the service. Any other trigger (boot, update, opening the app) that finds something must ring schedules the alarm a moment ahead. Ringing therefore always starts the same way, and doesn't depend on rules about starting services at boot or from the background. The service watches the state and stops itself when it should be quiet.

### 5. Volume keys are handled by the ringing activity

The activity uses `showWhenLocked` and `turnScreenOn`, and consumes volume key-down events, ignoring repeats. The snooze is saved on the first press and extended by later ones, so a crash between presses keeps it. The activity stays up for the 3-second window, then lets the screen turn off.

When the screen turns off during ringing, the service checks whether the ringing screen was in front. That screen keeps the display on, so only the power button can have turned it off, and the reminder is snoozed. Otherwise the display timed out in another app, and the service posts the full-screen notification again.

Alternatives: an accessibility service (excessive access, fragile) and a media session with remote volume (a workaround with unclear behavior next to alarm audio). Both rejected for now.

### 6. Dose identity and answers

- Dose ID: med ID plus planned local date and time. Every phone derives the same ID, and changing time zone doesn't create a second dose.
- `answer(doseId, answer, answeredAt, source)` is the only way to answer. The screen, notification and home screen use it now, and sync will later.
- States: unanswered, taken, skipped, missed. `missed` is weak: a real answer may replace it, but it never replaces a real answer.
- `cancelAll()` ends ringing and removes the scheduled alarm. Sign-out will use it.

### 7. Two stores, split by sensitivity

Alarm state (dose IDs, times, answers, snooze) is in device-protected storage, readable before first unlock. Med names and doses are in normal credential-encrypted storage. Before unlock the screen shows only a count. Med IDs are random, so the readable store reveals no names.

Both are SQLDelight databases, as in driving-log. Alternative: everything in device-protected storage. Simpler, but exposes health data on a locked, restarted phone.

The name and dose snapshot is written when the dose comes due, or at the first unlock after that. The sample meds can't change, so nothing is lost by waiting; the schedules change must keep this true when editing is added.

### 8. Android-only, one app module

Kotlin, Compose and Material 3. The time rules are in a package without Android imports, covered by JVM tests. `minSdk` 34 (where the `systemExempted` service type starts), `targetSdk` 36 as in driving-log, `compileSdk` 37.2 (current Compose needs at least 37.1). Alternative: driving-log's multiplatform split, rejected because alarms are almost entirely platform code.

### 9. Test controls only in the `fake` flavor

`fake` reads `launchApp` arguments to set ring, pause and snooze lengths, and to seed reminders relative to now. The values are stored, so they survive process death and restarts. The code lives in the `fake` source set, so `production` can't contain it.

`production` has only a temporary button that starts the sample reminder in one minute. The schedules change removes it.

### 10. Three levels of testing

| Level | Covers |
|---|---|
| JVM unit tests | All rules of `reconcile`, snooze totals, time zones and clock changes |
| Maestro flows | Each feature end to end, on an emulator |
| `adb` scripts around Maestro | Restart, process kill, update, force stop; volume keys if Maestro can't press them |

Audibility, overnight Doze and Android 17 audio are checked by hand on the Pixel.

## Risks / Trade-offs

- [The activity doesn't get volume keys on some lock-screen states] → Prove it on the Pixel in task group 2, before building the ringing screen (group 5). If it fails, stop and revisit decision 5.
- [Showing the screen again after it turned off is blocked or flickers] → Same early check. The sound continues regardless.
- [Android 17 silences the alarm in some state] → Manual check with the app closed and the phone idle.
- [Raising `targetSdk` to 37 brings a stricter background audio rule, and Android already logs `AudioHardening ... would be muted ... level: full` for the alarm] → Alarm audio with exact-alarm permission is documented as exempt, and the alarm was heard on the Pixel with the app closed. Check both again with that change.
- [Android 18 may enforce `systemExempted` more strictly] → Recheck when targeting a newer SDK.
- [Alarm volume is too low or Do Not Disturb blocks alarms] → The lowest volume gives a warning (Pixels don't allow zero). Do Not Disturb is respected, not bypassed.
- [Volume keys pressed in a pocket] → They can only snooze, never answer, and at most 60 minutes at a time.
- [The next-alarm icon shows wake-ups during pauses and ringing] → Accepted as the price of reliable alarms.
