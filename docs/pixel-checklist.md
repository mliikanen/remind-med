# Pixel checklist

What an emulator can't prove. Record the date, phone, Android version and result.

Install the app on the phone connected by USB, with USB debugging on:

```
./gradlew :androidApp:assembleProductionDebug
~/Android/Sdk/platform-tools/adb -d install -r androidApp/build/outputs/apk/production/debug/androidApp-production-debug.apk
```

These builds are signed with this computer's debug key, and testers' builds with the release key. Android doesn't install one
over the other: uninstall the app first when switching, which deletes its data.

## Part 1: before building further

Open the app, allow notifications, tap **Ring in 1 minute**, swipe the app away from recent apps and lock the phone.

Result, 2027-01-01, Pixel 11 Pro, Android 17 (37.2):

| # | Check | Result |
|---|---|---|
| 1 | After about a minute the screen turns on, showing "Time for your meds" over the lock screen | Passed |
| 2 | The alarm is audible and the phone vibrates | Passed |
| 3 | Pressing volume up or down raises "Volume presses" by one each, without unlocking | Passed, 5 of 5 |
| 4 | Holding a volume key counts once, and the volume doesn't change | Volume unchanged: passed. Long hold: not tried, see part 2 |
| 5 | Pressing power: the sound continues, and the screen returns within 5 seconds | Passed, 0.4 s |
| 6 | After 5, volume presses are still counted | Not tried, see part 2 |
| 7 | **Stop** ends the sound without unlocking | Passed |

Emulator result, 2027-01-01, Android 17 with a PIN: 1 and 3 to 7 passed. The ringing screen appeared 0.4 s after the
alarm and returned 0.8 s after power.

## Part 2: with the released app

Still open from `add-reliable-alarm-core`, which was archived without waiting for it. If a check fails, the fix is a new change.

Install the released build from Firebase App Distribution and use **Ring in 1 minute**. For check 3, restart right after tapping it.

Check 2 is the exception: only the `fake` app can plan a reminder hours ahead. It has the same alarm code, but is a local debug
build, so uninstall the released one first. Swipe the app away before planning, because it reads the reminders only when it opens;
they are added to any already planned. The number is the seconds from now, here 8 hours.

```
./gradlew :androidApp:assembleFakeDebug
~/Android/Sdk/platform-tools/adb -d install -r androidApp/build/outputs/apk/fake/debug/androidApp-fake-debug.apk
~/Android/Sdk/platform-tools/adb -d shell "am start -n com.mikonoma.remindmed/.MainActivity --es reminders '28800: Vitamin D, Magnesium'"
```

| # | Check | Result |
|---|---|---|
| 1 | Audible with the app closed, on Android 17 | |
| 2 | Rings on time after a night idle | |
| 3 | Rings after a restart, before the first unlock | |
| 4 | Three volume presses snooze for 30 minutes | |
| 5 | Power snoozes for 10 minutes, and the screen stays off | |
| 6 | Holding a volume key counts as one press | |
