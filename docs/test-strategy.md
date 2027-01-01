# Test strategy

A check goes in the lowest level that can make it.

| Level | Covers | Run |
|---|---|---|
| Unit tests | Schedules, grouping, waiting, answers, snooze, recovery, storage and its migrations | `./gradlew testFakeDebugUnitTest` |
| Processor tests | What each screen shows and does, without Android: `TestApp` has the real app below it, with a clock the test moves | `./gradlew testFakeDebugUnitTest` |
| `noteparser` tests | The engines' requests and replies, the checks on their answers, and the saved eval results | `./gradlew :noteparser:test` |
| Evals | How well a real model reads notes. By hand, with a key (`docs/adding-an-engine.md`) | `./gradlew :noteparser:eval --engine=<id> --model=<id>` |
| Maestro flows | Each feature end to end, in the `fake` app | `maestro/run.sh <area>` |
| `adb` scripts beside the flows | Restart, process kill, update, force stop, clock and time zone, denied permissions | `maestro/run.sh <area>` |
| By hand on the Pixel | Real sound, overnight idle, physical buttons | `docs/pixel-checklist.md` |

Every feature has Maestro flows, and isn't done until they pass.

## What Maestro can do on a locked phone

Checked on 2027-01-01 with Maestro 2.10.0 and the Android 17 (37.2) emulator, with a PIN set:

- `pressKey: volume down` and `volume up` reach the ringing screen. No `adb` fallback is needed.
- `pressKey: power` locks the phone, and turns the screen off while ringing.
- **`pressKey: lock` reports success but does nothing.** Use `power`.
- Text on the ringing screen can be read and tapped over the lock screen.
- A held key can't be sent. `adb shell input keyevent --longpress VOLUME_UP` can.

## Writing flows

- Start from an unlocked phone. If it is locked, the app opens behind the lock screen and nothing is found.
- Every `launchApp` has `permissions: { all: unset }`, followed by the permissions the flow needs. Otherwise Maestro
  grants all of them, and a missing request goes unnoticed.
- To check that the ringing screen closed, look for its hint "Or press the volume...". The home screen behind it has the
  same title.
- `reminders` adds real meds that are due once. They appear in Today and Meds like any other, also after they are answered.
- The `fake` app's only engine is Scripted, which answers a few notes without a network (`NoteEngines.kt`). `ScriptedApproval` stands in
  for the browser, and one of the models is withdrawn. `notes/steps/set-up.yaml` connects and chooses a model.
- Don't type into the emulator from the computer: Android then hides the on-screen keyboard, and `hideKeyboard` goes back instead.
  `run.sh` undoes that before the flows.
- `run.sh` sets the 24-hour clock, so flows can look for times such as 08:00.
- Android doesn't fire an alarm less than 5 seconds ahead on time, so keep pauses and snoozes longer than that.

## Writing `adb` scripts

- Source `maestro/device.sh`. It refuses to run on a phone, because the scripts clear the app and restart the device.
- Undo settings in an `EXIT` trap, so that a failed check doesn't leave a PIN or a denied permission behind.
- Before the first unlock `/sdcard` isn't available. Use `/data/local/tmp`.
