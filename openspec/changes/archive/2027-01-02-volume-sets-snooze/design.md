# Design

## Context

See proposal.md for why. After `snooze-for-longer` a snooze has a length, and a press without one adds 10 minutes if it comes within 3 seconds of the previous press. `RingingActivity` gets the presses, and closes 3 seconds after the last one.

## Goals / Non-Goals

**Goals:** the length can be set by feel, without looking at the phone or unlocking it.

**Non-Goals:** volume buttons outside the ringing screen, or during a call, where they belong to the call.

## Decisions

### 1. The first press already snoozes

It sets and saves 10 minutes at once, and later presses change the length. So the alarm is silent from the first press, and the reminder returns even if the app is stopped before the length is settled. "Settled" means only that further presses no longer count.

Each press counts the length anew from its own time. That differs from counting from the settled moment by 2 seconds at most, which nobody notices.

*Alternative:* start the snooze only after the 2 seconds of quiet. Then a stopped process in between would lose the snooze or ring at once, for no gain.

### 2. Steps and limits

After the first press, up adds 5 minutes and down takes off 5, kept between 5 minutes and 4 hours. Down never ends the snooze or brings the sound back. A held key counts once, as now.

*Alternative:* let the first press down give 5 minutes. Then the two buttons differ when the user only wants silence and doesn't look which one they press.

### 3. Two seconds

`SNOOZE_WINDOW` becomes 2 seconds. One second, as first planned in #46, felt too short on the Pixel. It is the time for the next press, for the screen to stay, and for the power button to keep a longer snooze. After it the screen closes and the display may turn off.

The buttons on the screen set a length of their own, and a volume press within the 2 seconds after that changes it by 5 minutes.

### 4. Confirmation

Each press vibrates briefly, as now. At the shortest and longest length a press that changes nothing vibrates twice, so that it can be felt. A bar above the snooze buttons, of their size and shape, shows the length and when the reminder rings again. The length slides up or down as it changes. The fill of the bar runs out in those 2 seconds and is full again with each press, so it shows how long the next one still counts. It uses the accent colour, as the main colour is almost grey in Android's muted themes.

### 5. The ringing screen

- **State:** unchanged.
- **Intents:** `SnoozeIntent.Press` says which key: `Press(isUp)`.
- **Side effects:** none new.
- **Repository:** `Reminders.snooze(intent, choice)`, as before.

The hint says: "Or press the volume or power button for 10 minutes. Then volume up adds 5 minutes, and volume down takes off 5."

## Risks / Trade-offs

- [2 seconds are short for slow fingers] → a late press does nothing, as the screen has closed, and the reminder is snoozed anyway. The length is one number, easy to change after trying it on the Pixel.
- [The phone's volume changes if a press comes after the screen closed] → the system's volume, not the alarm's. It is the same today after 3 seconds.
- [4 hours take 46 presses] → that is what the screen's selector is for.
