# Tasks

## 1. Project setup

- [x] 1.1 Create the Gradle project with `production` and `fake` flavors (design decision 8) and a `.gitignore`; verify `./gradlew assembleDebug` builds both
- [x] 1.2 Add ktlint, detekt and Android lint behind a `codeQuality` task, following driving-log; verify `./gradlew codeQuality` passes
- [x] 1.3 Add `maestro/run.sh` with per-area manifests and a launch flow, and document the commands in `README.md`; verify `maestro/run.sh launch` passes on an emulator
- [x] 1.4 Add `scripts/validate-specs.sh` (strict OpenSpec validation); verify it passes

## 2. Prove the risky parts on the Pixel

- [x] 2.1 Build a minimal alarm: `setAlarmClock`, `systemExempted` service, alarm sound and full-screen activity; verify on the Pixel that it rings over the lock screen with the app swiped away
- [x] 2.2 Handle volume keys in the activity; verify on the locked Pixel that a press is received, doesn't change the volume and needs no unlock
- [x] 2.3 Show the activity again after the power button; verify on the locked Pixel that it returns within 5 seconds while the sound continues
- [x] 2.4 Verify on an emulator whether Maestro can press volume keys and lock the phone; record the result, and the `adb` fallback if needed, in `docs/test-strategy.md`
- [x] 2.5 Record the Pixel results in `docs/pixel-checklist.md`; if 2.1, 2.2 or 2.3 failed, stop and revise the design. Groups 3 and 4 may go ahead of this, group 5 may not

## 3. Reminder rules

- [x] 3.1 Implement dose IDs, dose states and `answer`, including that missed never replaces a real answer; verify with unit tests
- [x] 3.2 Implement `reconcile` for ring, pause and return, overlapping reminders and the same med coming due again; verify with a unit test per `reminder-alarm` scenario it covers
- [x] 3.3 Implement snooze totals, the 3-second window and the 60-minute maximum; verify with unit tests per `reminder-snooze` scenario
- [x] 3.4 Implement recovery: most recent unhandled reminder, older ones missed, running snooze kept, repeatable; verify with unit tests per `alarm-recovery` scenario
- [x] 3.5 Implement time zone, daylight saving and clock changes; verify with unit tests, including a due time that daylight saving skips or repeats

## 4. Storage and scheduling

- [x] 4.1 Add the device-protected alarm store and the encrypted med store (design decision 7); verify with tests that state survives reopening and that the alarm store contains no med names
- [x] 4.2 Add the Android layer that saves, schedules, then rings, with serialized calls and `cancelAll()`; verify the order and that two simultaneous triggers cause one ring with tests
- [x] 4.3 Add the sample reminder with two meds and the temporary production button; verify on an emulator that it rings after one minute
- [x] 4.4 Add the `fake` launch arguments for lengths and seeded reminders; verify a Maestro flow rings a seeded reminder, and that the production APK has none of these classes

## 5. Ringing and answering

- [x] 5.1 Move sound, vibration, bundled fallback sound and watchdog into the ringing service; verify ringing starts and stops with the state on an emulator
- [x] 5.2 Build the ringing screen: due time, meds, taken and skipped per med, take all, missed count, and the version without names; verify with Compose previews and the flows in 5.4
- [x] 5.3 Build the ringing notification and a home screen that shows and answers the active reminder; verify that answering on the home screen stops the alarm
- [x] 5.4 Add Maestro flows for take all, mixed answers, unanswered reminder returning, overlapping reminders and answering on the home screen; verify `maestro/run.sh alarm` passes

## 6. Snooze

- [x] 6.1 Connect volume keys, confirmation vibration and the snooze display to the rules; verify held keys count once and the volume stays unchanged
- [x] 6.2 Add snooze buttons to the ringing screen and notification, and show the running snooze on the home screen; verify by hand on an emulator
- [x] 6.3 Add Maestro flows (or `adb` scripts, per 2.4) for one press, added presses, the notification button and answering during a snooze; verify `maestro/run.sh snooze` passes

- [x] 6.4 Snooze with the power button while the ringing screen shows, keeping a longer snooze set with the volume keys; verify with Maestro flows in `maestro/run.sh snooze`

## 7. Recovery

- [x] 7.1 Reconcile after boot (before and after first unlock), app update, app start, and clock or time zone change; verify each trigger on an emulator
- [x] 7.2 Add scripts for a restart with several missed reminders, a restart during a snooze, and ringing before first unlock with a PIN set; verify `maestro/run.sh recovery` passes
- [x] 7.3 Add scripts for killing the process while ringing, installing an update, and force stop then open; verify each rings the right reminder once

## 8. Readiness

- [x] 8.1 Add the first-use explanation and the notification permission request; verify with a Maestro flow on a fresh install
- [x] 8.2 Add home screen warnings for notifications, full-screen alarms and lowest alarm volume, each with a link; verify each appears and clears when fixed
- [x] 8.3 Verify a reminder still sounds and can be answered in the app with notifications and full-screen alarms denied; add a Maestro flow to `maestro/run.sh readiness`

## 9. Integration checks

- [x] 9.1 Run all unit tests, `codeQuality`, spec validation and `maestro/run.sh --all`; verify everything passes
- [ ] 9.2 Complete `docs/pixel-checklist.md` on the Pixel: audible with the app closed, overnight idle ring on time, Android 17 audio, restart before unlock, three volume presses; verify each result is recorded
