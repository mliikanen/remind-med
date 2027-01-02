# Pixel checklist

What an emulator can't prove. Record the date, phone, Android version and result.

Install the app on the phone connected by USB, with USB debugging on:

```
./gradlew :androidApp:assembleProductionDebug
~/Android/Sdk/platform-tools/adb -d install -r androidApp/build/outputs/apk/production/debug/androidApp-production-debug.apk
```

It is called Remind Med Debug, and has data of its own beside the released app. Both can ring, so keep real meds in only one.
Debug builds from before they had their own ID are called Remind Med too. Android doesn't install the released app over such a
build: uninstall it first, which deletes its data.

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

Install the released build from Firebase App Distribution. For each check, add a med with a time one or two minutes ahead, swipe
the app away from recent apps and lock the phone. For check 2, give it a time in the morning. For check 3, restart right after saving.

| # | Check | Result |
|---|---|---|
| 1 | Audible with the app closed, on Android 17 | |
| 2 | Rings on time after a night idle | |
| 3 | Rings after a restart, before the first unlock | |
| 4 | Three presses of volume up snooze for 20 minutes, and one of volume down after them makes it 15 | |
| 5 | Power snoozes for 10 minutes, and the screen stays off | |
| 6 | Holding a volume key counts as one press | |
| 7 | With five meds due together, the meds scroll under the panel with **Take all**, **Skip all** and the snoozes, and its buttons don't move when a volume press snoozes | |
| 8 | With three meds due together, tap **Skip** on one and then hold **Take all** | The skipped med disappears at once. Today shows it as skipped, and the other two as taken | |
| 9 | While it rings for two meds, tap **Take all**, then hold it for a moment and let go, and then hold it until it is full | The tap and the short hold answer nothing. The button empties from where it was. Once full it answers both, and you feel a short vibration, also while the alarm vibrates | |
| 10 | The same with TalkBack: move to **Take all** and double-tap | It says "double-tap to mark 2 meds as taken", and answers at once | |

## Part 3: real schedules, with the released app

From `add-med-schedules`. Do check 1 first: it needs the previous version on the phone.

| # | Do | Expect | Result |
|---|---|---|---|
| 1 | Update from the previous version, and open the app | It opens with "No meds yet". Vitamin D and Magnesium from **Ring in 1 minute** are not among the meds | |
| 2 | Add your own meds | The list says in words when you take each, and when the next dose is | |
| 3 | Look at the clock app or the lock screen's next alarm | It shows the time of the next reminder | |
| 4 | Give two meds times 10 minutes apart | The form of the second says it rings with the first. Both ring once, at the earlier time | |
| 5 | Set a med to be taken on its own with a wait of 15 minutes, and another for 5 minutes later. Mark the first as taken | The other rings 15 minutes after that | |
| 6 | Pause a med until tomorrow | It doesn't ring today, and does tomorrow | |
| 7 | Use the app for a week | Every dose rings, and none rings twice | |

## Part 4: notes, with the released app

From `add-note-fill-in`. Needs an OpenRouter account, with credit for a paid model.

| # | Do | Expect | Result |
|---|---|---|---|
| 1 | Add a med, type a real label as its note, **Fill in from note**, connect, and approve in the browser | The app comes back by itself, with the form as it was and a list of models, none of them chosen | |
| 2 | Choose a model | The form has what the label says, and the list shows each change | |
| 3 | Fill in another med from its note | It works at once, without signing in | |
| 4 | The same in flight mode | It says there is no connection, and the med can be saved | |
| 5 | Restart the phone, unlock it, and fill in again | It works, without signing in | |
| 6 | Delete the key at openrouter.ai/keys, and fill in again | It says that the key is no longer accepted, and **Connect again** works. The model is still chosen | |
| 7 | In the settings, **Disconnect** | Filling in asks to connect | |

## Part 5: without full-screen alarms, with the released app

From `ring-without-full-screen`. In the phone's settings, turn off full-screen notifications for the app. Turn them on again afterwards.

| # | Do | Expect | Result |
|---|---|---|---|
| 1 | Open the app | It warns that the screen stays dark and that the buttons don't snooze, in a softer color than an error | |
| 2 | Add a med for a minute or two ahead, and lock the phone | It sounds and vibrates. The notification is on the lock screen, or on the always-on display | |
| 3 | Tap the notification | The ringing screen opens without unlocking, and a volume press snoozes | |

## Part 6: answering on a locked phone, with the released app

From `unlock-to-answer`. Needs a PIN, a fingerprint and, if the phone has it, face unlock. For each check, add a med for a minute or two
ahead, and lock the phone.

| # | Do | Expect | Result |
|---|---|---|---|
| 1 | Hold the phone so that it can't see your face, and tap **Taken** | It asks to unlock and goes on ringing. After your fingerprint it stops, without another tap, and Today shows the med as taken | |
| 2 | Tap **Taken**, and go back | The ringing screen is back, still ringing. Nothing is recorded | |
| 3 | Look at the phone so that it unlocks by face, and tap **Taken** | It is recorded at once | |
| 4 | Snooze with the volume button, without unlocking | It snoozes | |
| 5 | Give the med a note, and tap its card on the locked phone | It asks to unlock and goes on ringing. After your fingerprint the note shows, and nothing is recorded | |

## Part 7: scanning labels, with the released app

From `scan-med-labels`. Use real stickers, from more than one pharmacy if you can. Don't write here what they say.

| # | Do | Expect | Result |
|---|---|---|---|
| 1 | In flight mode, add a med and **Scan label** | The camera opens without asking for a permission. The note has all the instructions on the sticker and nothing else, and the name is right | |
| 2 | Scan a package with its pack number (Vnr) | The name is right, and the note stays | |
| 3 | Scan the new sticker of a med that is there already, and **Undo** | The note changes, and then is as before | |
| 4 | Look in Google Photos, also in the camera's own folder | The photos of the labels aren't there | |
| 5 | Scan a sticker on a round bottle, and one in poor light | It is right, or the app says that it couldn't be read. Nothing is half there | |

## Part 8: the account, on two phones

From `sync-between-phones`. Needs a Google account on the Pixel, and the same app on a second phone or an emulator with that account. An
emulator needs an image with Google Play. Use made-up meds.

| # | Do | Expect | Result |
|---|---|---|---|
| 1 | In the settings, **Sign in with Google**, and close Google's dialog | Nothing changes, and no error shows | |
| 2 | Sign in, with a med on the phone | The settings show your address and when the phone was last up to date. The med is there as before | |
| 3 | Open the app on the second phone, which has no meds, and sign in from the start screen | The med appears there | |
| 4 | Let a dose ring on both, and answer it on one | The other goes quiet within seconds | |
| 5 | Put one phone in flight mode, answer a dose on it, and turn flight mode off | The answer shows on the other phone within a few minutes | |
| 6 | Leave the Pixel idle for two hours, and then change a time on the other phone | The Pixel rings at the new time if it was online for about an hour before it | |
| 7 | Restart the Pixel, and let a dose ring before the first unlock | It rings, and after unlocking the answer gets to the other phone | |
| 8 | Sign out on the Pixel, and sign in again | No reminder is scheduled in between (the clock app or lock screen shows no next alarm), and then everything is back | |

## Part 9: Google Gemini, with the released app

From `read-notes-with-firebase-ai`. In the settings, choose Google Gemini and **Automatic**. Use a made-up note, such as
"1 tabletti aamulla ja 2 tablettia illalla". Only 20 notes a day can be read online.

| # | Do | Expect | Result |
|---|---|---|---|
| 1 | Signed in, fill in from the note | It is filled in and says "Read online" | |
| 2 | The same in flight mode | It is read on the phone, because there was no connection | |
| 3 | Signed out, with a connection | It is read on the phone | |
| 4 | Signed in, with **Only on this phone** | It is read on the phone | |

## Part 10: shrunk with R8

From #34, before merging it, and again when Firebase, Google sign-in or Gemini gets a new version. Install Remind Med Debug with
`./gradlew :androidApp:installProductionDebug -PshrinkDebug`. Use made-up notes and meds.

Result, 2027-01-02, Pixel 11 Pro, version 21-074d896:

| # | Do | Expect | Result |
|---|---|---|---|
| 1 | Open the app over the one that isn't shrunk | The meds are there, and it is still signed in | Passed |
| 2 | Sign out, and sign in again | The meds come back from the account | Passed |
| 3 | Fill in from a note with Google Gemini, **Automatic** | It says "Read online" | Passed |
| 4 | The same in flight mode | It is read on the phone | Passed |
| 5 | Fill in from a note with OpenRouter | It is filled in | Passed |
| 6 | Scan a label | The name and instructions are right | Passed |
| 7 | Add a med for a minute or two ahead, and lock the phone | It rings, and a volume press snoozes it | Passed |

## Part 11: calls

From `wait-for-calls`. Best effort: other apps' calls and phone calls aren't tried one by one, as unit tests and the emulator cover the rest.

| # | Do | Expect | Result |
|---|---|---|---|
| 1 | Be in a Google Meet call when a reminder is due, and then leave it | No sound or vibration during it, only a notification. It rings a few seconds after | Passed, 2027-01-02, Pixel 11 Pro, Remind Med Debug 24-526537c |

## Part 12: the history

From `history-calendar`.

| # | Do | Expect | Result |
|---|---|---|---|
| 1 | Update from the previous version, and open **History** | Earlier doses are there. The days have circles as full as their doses were taken, and the week starts as in Google Calendar | |
| 2 | Take a dose, and open **History** | Today's circle is fuller, and the list says when you took it | |
| 3 | With TalkBack, touch a few days | It says the date and how many doses were taken | |
| 4 | Go back a month, and switch to **List** | The list has the same month, with missed and skipped doses first | |
