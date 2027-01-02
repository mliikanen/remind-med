# Test strategy

A check goes in the lowest level that can make it, and the levels may overlap. Maestro is responsible for two things: flows from start to
end, and what only a real Android does. **If a flow fails because of the app's own logic, a test below it should fail too.** If none does,
add one with the fix. This is a guideline, not a strict rule. A long flow may repeat what lower tests check in parts. A flow that only
repeats them, without a whole way through the app or anything of a real Android, isn't needed.

| Level | Covers | Run |
|---|---|---|
| Unit tests | Schedules, grouping, waiting, answers, snooze, recovery, storage and its migrations | `./gradlew testFakeDebugUnitTest` |
| Processor tests | The logic of each screen, without a UI: intents go to the real Kide processor, and its state and effects are checked. `TestApp` has the real app below it, with a clock the test moves | `./gradlew testFakeDebugUnitTest` |
| Screen tests | What the user sees and taps, in the whole `fake` app with Robolectric: `ScreenTest` | `./gradlew testFakeDebugUnitTest` |
| Screenshot tests | How each main screen looks, light and dark: Compose previews compared with their pictures | `./gradlew testFakeDebugUnitTest` |
| `noteparser` tests | The engines' requests and replies, the checks on their answers, and the saved eval results | `./gradlew :noteparser:test` |
| Firestore tests | The access rules, and the app's use of Firestore: `FirestoreCloudTest` runs the same `CloudTest` as the `FakeCloud` of the other tests. In Firebase's emulators, which need Java and the Firebase CLI | `scripts/test-firestore.sh` |
| Evals | How well a real model reads notes. By hand, with a key (`docs/adding-an-engine.md`) | `./gradlew :noteparser:eval --engine=<id> --model=<id>` |
| Maestro flows | The main path of each feature from start to end, and ringing, the lock screen, buttons and permissions, in the `fake` release, which R8 has shrunk like the real one | `maestro/run.sh <area>` |
| The flow of the real app | That the real app works when R8 has shrunk it, with the phone's camera app, ML Kit and Google's sign-in window. Without an account (`README.md`) | `maestro/run.sh real` |
| `adb` scripts beside the flows | Restart, process kill, update, force stop, clock and time zone, denied permissions | `maestro/run.sh <area>` |
| By hand on the Pixel | Real sound, overnight idle, physical buttons, real labels, signing in with Google | `docs/pixel-checklist.md` |

Every feature has processor tests for its logic and screen tests for what the user sees. It isn't done until they pass.

## When to run Maestro

The tests in CI have to be enough to notice that something broke. Maestro is slow, so running it is a judgement call. Run the areas that a
change affects when

- it is significant enough to test a whole flow, such as a new feature or a new way through the app, or
- it depends on the real platform: alarms, restarts, the lock screen, buttons, permissions, the camera, or a new Android version.

Otherwise, and after small fixes, the tests below it are enough. If they don't cover the change, add one there first. Run every area only when
a change can affect them all, such as one to the alarm's engine or to how the app starts.

## Maestro in CI

`.github/workflows/maestro.yml` runs the flows on GitHub's machines, with the same scripts as here. Each area has a machine and an emulator
of its own. There are two ways to start it:

- **The label `maestro` on a pull request** runs every area, and `real`. Commits pushed later don't run it again: remove the label and
  add it back.
- **By hand**, with the areas to run: `gh workflow run maestro.yml --ref <branch> -f areas="alarm restarts"`, or
  *Run workflow* on the Actions page.

An area takes 3 to 7 minutes and `restarts` 12, after 5 minutes of building. When one fails, the run's page has its logs, screenshots and
logcat as `failure-<area>`. It isn't a required check.

GitHub's machines have no graphics card, and can be slow. Two things to know when writing flows:

- After Android has started, its queue of broadcasts is long, and alarms wait in it too. The workflow waits until the queue is empty. A script
  that restarts the device has to allow a minute before the app knows of it.
- ML Kit can take over 20 seconds for a photo.

## Writing screen tests

- Test logic in a processor test. A screen test shows that the screen, its processor and the rest of the app work together.
- They are in `src/testFake`, as they use the `fake` app's test controls and Scripted engine, like the flows.
- A failed test saves a screenshot. `androidApp/build/reports/roborazzi/fakeDebug/index.html` shows it, and the test's own report says where it is.
  CI keeps both as `test-report`, on the run's page.
- It is always noon on a Monday: `RemindMedApp` gives every class the function that tells the time, and the tests give another. Our own
  lint check (`lint/`) fails the build if other code reads the clock. Waiting is Android's part: check that the alarm is set to the right
  time (`seeAlarmAt`), and in a test of its own what happens when Android lets it go off (`ring`).
- Robolectric isn't a phone. `ScreenTest` does what Android does between the app's parts, such as opening the ringing screen, and replaces the
  secure hardware that encrypts a key. Only Maestro covers those, and the keyboard.

## Writing screenshot tests

- Annotate a preview in `src/debug/.../previews` with `@ScreenshotTest` and `@LightAndDark`, or `@LongLightAndDark` for a screen that
  scrolls. Roborazzi makes a test of it. Previews there are never in a release.
- Use made-up meds and fixed dates. A moment (`Instant`) has to give the same local time in every time zone.
- `./gradlew :androidApp:recordRoborazziFakeDebug` takes the pictures in `src/testFake/screenshots`. Look at them before committing. Delete
  the picture of a preview that is gone or renamed: no test misses it.
- When one fails, `androidApp/build/outputs/roborazzi/` has a `_compare.png` with the difference. In CI it is in `test-report`.
- The colors are Android's defaults, as Robolectric has no wallpaper. Some wallpapers give highlights that are light in a dark theme, which
  has a preview of its own.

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
- To tell which screen or dialog is open, look for its test tag, as in `id: "ringing-screen"`, and in screen tests `seeScreen`. Texts
  change, and screens share many. Look for texts to check what the user reads.
- **Test tags:** every screen, dialog and menu has one (`screenTag`), and so has whatever the user can tap or type in. Screen tests fail at
  the first thing without one.
- In a list, every item has the same tags: `due-med`, and in it `due-med-taken`. Choose the item by what it shows, as in `tapIn("due-med",
  "Iron", "due-med-taken")`, or in a flow with `childOf` and `containsDescendants` (`alarm/returns.yaml`). Tags never have IDs, names of
  meds or positions in them.
- `reminders` adds real meds that are due once. They appear in Today and Meds like any other, also after they are answered.
- The `fake` app's only engine is Scripted, which answers a few notes without a network (`NoteEngines.kt`). `ScriptedApproval` stands in
  for the browser, and one of the models is withdrawn.
- `ScriptedCamera` stands in for the phone's camera app, and "takes" photos of made-up labels that `scripts/draw-scripted-labels.py` draws.
  ML Kit and the medicine register are the real ones. Screen tests can't run ML Kit: they set the lines it would read (`AppAtNoon.onLabel`).
- The `fake` app's account is in its process, without Google or a network: signing in works at once, and the account is empty again after the
  process ends. `otherPhone` says what another phone does (`TestControls.kt`), and screen tests use `OtherPhone` directly.
- Maestro counts a `timeout` from the last tap or key, not from the step that has it.
- **Real labels have names and illnesses on them. Never put a photo of one, or its text, in the repository.**
- Don't type into the emulator from the computer: Android then hides the on-screen keyboard, and `hideKeyboard` goes back instead.
  `run.sh` undoes that before the flows.
- `run.sh` sets the 24-hour clock, so flows can look for times such as 08:00.
- Android doesn't fire an alarm less than 5 seconds ahead on time, so keep pauses and snoozes longer than that.

## Writing `adb` scripts

- Source `maestro/device.sh`. It refuses to run on a phone, because the scripts clear the app and restart the device.
- Undo settings in an `EXIT` trap, so that a failed check doesn't leave a PIN or a denied permission behind.
- With a PIN set, an answer on the ringing screen opens Android's PIN screen, which can't be read or captured. `enter_pin` fills it in, and
  `BACK` cancels it. The flows run without a screen lock, so no answer asks there.
- Before the first unlock `/sdcard` isn't available. Use `/data/local/tmp`.
