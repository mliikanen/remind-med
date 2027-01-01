# Proposal

## Why

A medication reminder is only useful if it always rings and can't be lost by accident. That is the riskiest part of the app (lock screen, Doze, reboots, crashes, volume keys), so it is built and proven on a real Pixel before anything is built on top of it.

## What Changes

- Create the Android app project (Kotlin, Jetpack Compose, Material 3), with a `production` and a `fake` flavor. Only `fake` has test controls.
- A due reminder rings with sound and vibration over the lock screen, and keeps coming back until every med in it is marked taken or skipped.
- Volume keys snooze from the lock screen without unlocking: 10 minutes per press.
- After any start (reboot, crash, app update, opening the app), alarms are rescheduled and only the most recent unhandled reminder rings. Older ones are recorded as missed.
- The app says when a setting would stop reminders from working, and links to the fix.
- Maestro flows for each feature, `adb` scripts for what Maestro can't do, and a manual checklist for the Pixel.

Until schedules exist, the app uses a built-in sample reminder with two meds. This is scaffolding, not specified behavior.

**Out of scope, each a later change:** GitHub and App Distribution; entering meds, schedules and grouping; history and calendar; Google sign-in and sync.

### Assumptions to confirm

These defaults were proposed, not explicitly confirmed:

| Assumption | Value |
|---|---|
| Ring, then pause, then ring again | 5 min, 5 min |
| Snooze presses add up, to a maximum | 60 min (6 presses) |
| Further presses are accepted after the latest one for | 3 s |
| A new reminder comes due while an older one is unanswered | They ring as one, but an earlier dose of the same med becomes missed |
| Med names on the lock screen | Shown, except before the first unlock after a restart |
| Application ID | `com.mikonoma.remindmed` (follows driving-log) |

## Capabilities

### New Capabilities

- `reminder-alarm`: how a due reminder rings, returns, is answered and ends.
- `reminder-snooze`: postponing a ringing reminder with the volume keys or a button.
- `alarm-recovery`: getting back to correct alarms after the app or phone was not running.
- `alarm-readiness`: telling the user when phone settings would prevent reminders.

### Modified Capabilities

None.

## Impact

- New Gradle project in an empty repository: app, unit tests, `maestro/`, `scripts/` and `docs/`.
- Permissions: exact alarms, full-screen intent, notifications, foreground service, boot completed, vibrate. No internet permission in this change; sync adds it later.
- Medication data is stored only on the phone.
