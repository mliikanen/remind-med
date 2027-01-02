# Design

## Context

See proposal.md for why. `ReminderRules.reconcile` decides what a reminder is doing (`Phase`: idle, ringing, paused or snoozed). `ReminderEngine` saves that and schedules the next wake-up, and `RingingService` plays the sound for as long as the phase is ringing. While it rings, the engine is woken once a minute, so that a reminder survives a crash.

Checked on 2027-01-02, in Android's source for 37.2 and with pretend calls on the emulator:

| What | Result |
|---|---|
| `AudioManager.getMode()` and `addOnModeChangedListener` | Need no permission |
| Incoming call, not answered | `MODE_RINGTONE` |
| Answered phone call | `MODE_IN_CALL` |
| Call ended | `MODE_NORMAL` |
| Call in an app | `MODE_IN_COMMUNICATION` by the documentation. Not tried yet with the apps themselves |

## Goals / Non-Goals

**Goals:** the rules decide about calls too, so that it can be tested without Android or a real call.

**Non-Goals:**

- Noticing calls of apps that don't tell Android about them, or meetings on another device.
- A setting for it. The user can answer or snooze during the call.
- Changing what happens when nobody answers a reminder on a phone that is on: it goes on returning, however old it gets.

## Decisions

### 1. A new phase: held

`Phase.Held` means that the reminder would ring, but waits for a call to end. `reconcile` is told whether the phone is in a call, and turns ringing into held and back. Going back starts the 5 minutes of ringing anew.

`AlarmDevice` gets `isInCall`, beside `isRinging`. It is true for `MODE_IN_CALL`, `MODE_IN_COMMUNICATION` and their two `REDIRECT` variants, where the call's sound is on another device. Ringing, call screening and a talk with the phone's assistant don't count.

*Alternative:* leave the phase as ringing and only mute the service. Then the 5 minutes would run out during the call, the reminder would pause, and the end of the call could fall in a pause of up to 5 minutes.

### 2. The service runs while held

It is started by the scheduled alarm as now, and shows the same notification, but without opening the ringing screen or playing anything. It listens to the audio mode while it runs, ringing or held, and wakes the engine when the mode changes. So nothing listens when no reminder is due.

After a call ends it waits 3 seconds first. The alarm then doesn't start at the user's ear, and a quick change from one call to the next doesn't set it off.

The wake-up once a minute goes on while held. If the process dies, it brings the reminder back, and a call ends by itself when the phone restarts.

### 3. The limit of 2 hours

`AlarmState` gets `heldSince`: when a reminder first had to wait for the call that is going on. It is forgotten when the phone isn't in a call. Nobody notices the end of a call while no reminder is active, so it is also forgotten when the reminder is answered before the 2 hours are over. Otherwise the next call could inherit it. Once it is 2 hours old, nothing is held any more until the call ends. It is saved in a new column beside the phase, with a migration. `Timing` gets the length, so that the `fake` app can shorten it.

The 12-hour rule of decision 4 also applies when a call stops keeping a reminder quiet. Nothing waits 12 hours for a call, but one from much earlier may still have been unanswered when it began.

*Alternative:* no limit. Android has its own clean-up for apps that forget to end a call, but I haven't verified when it works, and a silent app for reminders is the worst outcome here.

### 4. Ringing for the last 12 hours

`withDueDoses` already tells doses that came due just now from those of when the app couldn't run. Of the latter, it now rings for the newest and those at most 12 hours old, counted from when they would have rung, which for meds held back by another is the end of their wait. Unanswered doses from before the phone was turned off follow the same limit, also if nothing came due meanwhile. That the app didn't run shows then from the phase: it should have changed more than 3 minutes ago. A med taken on its own still goes first, and the others wait for it as usual.

`missedReminders` counts the earlier reminders with a dose that became missed in this, including one that gave way to a later dose of the same med.

### 5. The ringing screen and the home screen

- **State:** `RingingState.phase` can be held. `DueMed` gets its planned time.
- **Intents and side effects:** none new.
- **Repository:** `Reminders`, as now.

Both screens show "Waits for your call to end" where they now show when the reminder rings again. The ringing screen stays open while held, and lets the volume buttons through to the call. Each med's card has a line with when it was due, such as "Due 08:00" or "Due yesterday at 22:00". It replaces the one line for the whole reminder, which stays for a phone that hasn't been unlocked yet and so has no cards. Without the ringing screen's hint about the buttons during a call, as they are the call's then.

## Risks / Trade-offs

- [An app doesn't tell Android about its call] → the alarm sounds, as it does today. The Pixel checklist gets Google Meet, Teams, Slack and WhatsApp.
- [An app tells Android about a call too long] → reminders are late by 2 hours at most, once.
- [After a call of more than 2 hours, nobody notices its end if the reminder was answered before it] → a reminder in the next call can ring during it, once. Any wake-up of the app in between prevents it.
- [The user doesn't notice the notification during the call] → it rings right after.
- [After a night with the phone off, several meds ring at once] → each shows when it was due and can be skipped by itself. "Take all" takes them all, as now.
